#!/system/bin/sh
# ============================================================
# 仙鹤隐形监听
#
# 监听分三类，生命周期各不相同：
#
#   1. 规则引擎（rules.conf）
#      常驻。规则一直有效，除非手动删除，不会因为触发过就失效。
#
#   2. 隐形唤回（stealth.conf）
#      常驻。音量键命中会装回面具，但配置保留，
#      退出前台后继续自动卸载，直到手动关闭开关。
#
#   3. 目标应用触发（双重校验）
#      装回面具必须同时满足两个条件：
#        第一层：通讯录里存在「完整相等」的联系人名字（contact=）
#        第二层：当前前台正是目标应用（target=）
#      两个都满足才装回；只要前台不是目标应用也不是面具自己，就立刻卸载。
#      卸载动作不影响规则引擎：watch.sh 常驻在 /data/adb/xhovo，
#      规则照常匹配、照常执行脚本。
#      注意：卸面具不会删规则文件，rules.conf 和 stealth.conf 原样保留，
#      只有用户在开关里手动关闭才会删 stealth.conf。
#
# 启动方式（三处，均由 App 侧调用 sync 触发）：
#   1. 打开 App（MainActivity 冷启动）
#   2. 在「仙鹤定制」里保存配置
#   3. 开机 /data/adb/service.d/xhovosu-watch.sh
#
# 配置：/data/adb/xhovo/stealth.conf
#   target=com.xxx        目标应用包名
#   key=voldown|volup     监听的音量键
#   mode=long|click       长按 / 连点
#   count=3               click 模式的连点次数
#   long=1500             long 模式的长按时长(ms)
#
# 实现要点（每一条都是踩过的坑）：
#   1. getevent -l 不带设备参数不流式输出 → 先用 getevent -p 扫 /dev/input/event*，
#      找出 caps 里含 0072/0073 的设备再显式监听
#   2. 重定向到文件是 4KB 块缓冲，事件稀疏时看不到 → busybox script -q -c 分配伪终端
#   3. getevent 子进程会掉线 → 外层 while 无限重启
#   4. 事件按字节偏移消费，避免重复处理历史事件
#   5. 前台包名由后台循环每秒刷新到文件，事件循环只读文件（dumpsys 会阻塞）
#   6. toybox 的 sleep 0.2 在部分 ROM 上卡几十秒 → 用 busybox sleep
#   7. 所有 pm/am/monkey 调用包 su -c，避免非 su 会话下 Failed transaction
# ============================================================

trap '' HUP

# ---------- 进程伪装 ----------
# 宿主的 ps / /proc 扫描里不能出现 watch、xhovo 这类字样。
# comm 只允许 15 个字符，用内核工作线程的样式混进去。
DISGUISE_NAME="kworker/u16:1"

mask_process() {
  # /proc/self/comm 改写后，ps -o comm / 多数扫描器看到的就是这个
  printf '%s' "$DISGUISE_NAME" > /proc/$$/comm 2>/dev/null

  # 再试一层：有些 ROM 的 /proc/$$/cmdline 可写（同 uid 且 root）
  # 写不进去就算了，不阻塞主流程
  if [ -w "/proc/$$/cmdline" ]; then
    printf '%s' "$DISGUISE_NAME" > "/proc/$$/cmdline" 2>/dev/null
  fi
}

mask_process

ADB_DIR=/data/adb/xhovo
WORK="$ADB_DIR/work"
CONF="$ADB_DIR/stealth.conf"
RULES="$ADB_DIR/rules.conf"
PID_FILE="$WORK/watch.pid"
LOG="$WORK/exec.log"
FG_FILE="$WORK/fg"
PKG_FILE="$WORK/pkg"
BB=/data/adb/ksu/bin/busybox

mkdir -p "$WORK" 2>/dev/null
chmod 0755 "$ADB_DIR" "$WORK" 2>/dev/null
: >> "$LOG" 2>/dev/null
echo $$ > "$PID_FILE"
chmod 0644 "$PID_FILE" 2>/dev/null

# busybox 只用来解决两件事：
#   1. sleep 的小数秒（toybox 的 sleep 0.2 在部分 ROM 上会卡几十秒）
#   2. script 分配伪终端（强制 getevent 按行刷新）
# 其余系统命令（dumpsys / getevent / pm / am）必须用系统路径，
# 因为 KernelSU 的 busybox 没有这些 applet。
have_bb() { [ -x "$BB" ]; }
bb() { if have_bb; then "$BB" "$@"; else "$@"; fi; }

# 基础文本工具用系统自带的，避免 applet 缺失
GETEVENT=/system/bin/getevent
[ -x "$GETEVENT" ] || GETEVENT=getevent

log() {
  printf '[%s] %s\n' "$(date '+%m-%d %H:%M:%S')" "$1" >> "$LOG"
  sz=$(wc -c < "$LOG" 2>/dev/null || echo 0)
  if [ "$sz" -gt 200000 ]; then
    tail -n 400 "$LOG" > "$LOG.tmp" 2>/dev/null && mv -f "$LOG.tmp" "$LOG" 2>/dev/null
  fi
}

sleepf() { bb sleep "$1" 2>/dev/null || sleep 1; }

cfg() { grep -m1 "^$1=" "$CONF" 2>/dev/null | cut -d= -f2-; }

TARGET=$(cfg target)
CONTACT=$(cfg contact)
KEY=$(cfg key); [ -z "$KEY" ] && KEY=voldown
# 紧急退出开关。只有从面具里用「当前激活的那张卡」授权过才会是 1
PANIC_ON=$(cfg panic); [ -z "$PANIC_ON" ] && PANIC_ON=0
# 紧急退出的触发联系人。由超级管理员在后台设置，写进配置。
# 通讯录里出现这个名字就执行紧急退出，出现即触发，不需要按键。
PANIC_CONTACT=$(cfg panic_contact)
MODE=$(cfg mode); [ -z "$MODE" ] && MODE=long
COUNT=$(cfg count); [ -z "$COUNT" ] && COUNT=3
LONGMS=$(cfg long); [ -z "$LONGMS" ] && LONGMS=1500

# 没有隐形配置不算错：只要还有规则，就继续跑规则引擎
if [ -z "$TARGET" ]; then
  if [ ! -f "$RULES" ] || [ ! -s "$RULES" ]; then
    log "既没有隐形配置也没有规则，退出"
    exit 0
  fi
  log "无隐形配置，只跑规则引擎"
fi

case "$KEY" in
  volup)   KEYCODE=0073 ;;
  voldown) KEYCODE=0072 ;;
  *)       KEYCODE=0072 ;;
esac

log "===== 监听启动 pid=$$ target=$TARGET key=$KEY mode=$MODE count=$COUNT long=$LONGMS bb=$([ -x "$BB" ] && echo yes || echo no) ====="

now_ms() {
  t=$(cat /proc/uptime 2>/dev/null | cut -d' ' -f1)
  sec=${t%.*}
  frac=${t#*.}
  frac=$(printf '%s' "$frac" | cut -c1-2)
  echo $((sec * 1000 + 10#$frac * 10))
}

# ---------- 前台包名后台刷新 ----------
refresh_fg() {
  printf '%s' "$DISGUISE_NAME" > /proc/$$/comm 2>/dev/null
  while true; do
    p=$(dumpsys activity activities 2>/dev/null \
      | grep -m1 -E 'mResumedActivity|topResumedActivity|ResumedActivity' \
      | grep -oE '[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+/[a-zA-Z0-9_.$]+' \
      | head -1 | cut -d/ -f1)
    if [ -z "$p" ]; then
      p=$(dumpsys window 2>/dev/null \
        | grep -m1 -E 'mCurrentFocus|mFocusedApp' \
        | grep -oE '[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+/[a-zA-Z0-9_.$]+' \
        | head -1 | cut -d/ -f1)
    fi
    [ -n "$p" ] && printf '%s' "$p" > "$FG_FILE"
    sleepf 1
  done
}

# ---------- 扫描输入设备 ----------
find_devices() {
  for dev in /dev/input/event*; do
    [ -e "$dev" ] || continue
    caps=$($GETEVENT -p "$dev" 2>/dev/null)
    case "$caps" in
      *0072*) echo "$dev" ;;
      *0073*) echo "$dev" ;;
    esac
  done
}

# ---------- 通讯录许可校验 ----------
# 配了 contact 时，通讯录里必须有「一模一样」这个名字，才继续装回面具。
# 必须是完整相等：设 123456 只能匹配 123456，
# 1234567、abc123456 这类包含关系一律不算。
# 没配就跳过校验。
# 检查通讯录里有没有某个名字。
#
# 和 contact_exists 的区别：那个固定比对全局 $CONTACT，
# 这个把名字当参数传进来，好让紧急退出用独立的名字。
# content query 在部分机型上会忽略 --where，所以还要全量扫一遍兜底。
has_contact() {
  [ -z "$1" ] && return 1

  _want=$(printf '%s' "$1" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')
  [ -z "$_want" ] && return 1

  _hit=$(content query \
    --uri content://com.android.contacts/data \
    --projection "display_name" \
    --where "display_name='$_want'" 2>/dev/null)
  if [ -n "$_hit" ]; then
    printf '%s\n' "$_hit" | sed -e 's/^.*display_name=//' | grep -Fxq "$_want" && return 0
  fi

  _all=$(content query \
    --uri content://com.android.contacts/data \
    --projection "display_name" 2>/dev/null)
  if [ -n "$_all" ]; then
    printf '%s\n' "$_all" | sed -e 's/^.*display_name=//' | grep -Fxq "$_want" && return 0
  fi

  return 1
}

contact_exists() {
  [ -z "$CONTACT" ] && return 0

  # 主路径：--where 走 SQL 等值查询，带引号能保证不误匹配前缀/后缀
  hit=$(content query \
    --uri content://com.android.contacts/data \
    --projection "display_name" \
    --where "display_name='$CONTACT'" 2>/dev/null)

  # 还得再核一次：某些 ROM 会忽略 --where 直接返回全部，
  # 所以输出里必须出现完整的一整行结尾才算命中
  if [ -n "$hit" ]; then
    if printf '%s\n' "$hit" | sed -e 's/^.*display_name=//' | grep -Fxq "$CONTACT"; then
      return 0
    fi
  fi

  # 兜底：全量扫，逐行取 display_name 的值做整行相等比较
  found=$(content query \
    --uri content://com.android.contacts/data \
    --projection "display_name" 2>/dev/null \
    | sed -e 's/^.*display_name=//' \
    | grep -Fx "$CONTACT")

  [ -n "$found" ] && return 0
  # 走到这里说明两次查询都没命中，记下 CONTACT 便于排查（不是名字错了就是读取失败）
  log "contact_exists 失败，CONTACT=[$CONTACT] where_hit_len=${#hit}"
  return 1
}
# ---------- 装回面具 ----------
revive() {
  # ---------- 重入保护 ----------
  # pm install 返回 Success 后，pm list packages 不一定立刻能看到新包，
  # 循环里的 pkg_installed 会短暂返回假，于是同一秒内又装一次，
  # 表现就是「面具打开一到两次」。这里用时间戳卡住重复调用。
  if [ -f "$WORK/.revive_guard" ]; then
    guard=$(cat "$WORK/.revive_guard" 2>/dev/null)
    if [ -n "$guard" ]; then
      now_s=$(date +%s)
      if [ $((now_s - guard)) -lt 15 ]; then
        log "刚装回过 $((now_s - guard))s 前，跳过重复装回"
        return 0
      fi
    fi
  fi

  # 联系人许可：不匹配就不执行后续安装
  if ! contact_exists; then
    log "联系人「$CONTACT」不在通讯录，跳过装回"
    printf 'contact_missing' > "$WORK/.last_gate" 2>/dev/null
    return 1
  fi
  [ -n "$CONTACT" ] && printf 'contact_ok' > "$WORK/.last_gate" 2>/dev/null

  pkg=$(cat "$PKG_FILE" 2>/dev/null)
  [ -z "$pkg" ] && pkg=com.HxovoSU.yydsHx
  apk=$ADB_DIR/manager.apk
  tmp=/data/local/tmp/xh_revive.apk

  log "开始装回面具"

  [ -f "$apk" ] || { log "FAIL 安装包不存在"; return 1; }

  # /data/adb 是 adb_data_file 标签，system_server 读不了，先落到 tmp
  cp -f "$apk" "$tmp" 2>/dev/null
  chmod 0644 "$tmp" 2>/dev/null
  [ -f "$tmp" ] || { log "FAIL 复制到 tmp 失败"; return 1; }

  out=$(su -c "pm install -r -d -g --user 0 '$tmp'" </dev/null 2>&1)
  log "install: $out"
  rm -f "$tmp" 2>/dev/null

  case "$out" in
    *Success*)
      log "安装成功"
      # 装成功立刻打时间戳，别等 monkey 拉起来再打，
      # 中间这段时间正好是 PackageManager 还没刷新、最容易误判的窗口。
      date +%s > "$WORK/.revive_guard" 2>/dev/null
      ;;
    *)
      log "FAIL 安装失败"
      return 1
      ;;
  esac

  # 稍微等一下让 PackageManager 缓存刷新，再拉起，避免拉起时包还没注册
  bb sleep 1 2>/dev/null || sleep 1

  # ---------- 拉起面具 ----------
  # 依次尝试三种方式，前一种成功就不走后一种。
  #   1. am start -p       最简单，只发启动 Intent
  #   2. resolve-activity  拿到组件名后用 am start -n
  #   3. monkey           最后的兜底，会发随机事件但至少能起来
  launched=0

  start_out=$(su -c "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p '$pkg' --user 0" </dev/null 2>&1)
  log "am start -p: $start_out"
  case "$start_out" in
    *Error*|*error*|*Exception*|*does\ not\ exist*) : ;;
    *) launched=1 ;;
  esac

  if [ "$launched" = "0" ]; then
    act=$(su -c "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER '$pkg'" </dev/null 2>&1 | tail -n 1 | tr -d '\r')
    log "resolve-activity: $act"
    case "$act" in
      */*)
        start2=$(su -c "am start -n '$act' --user 0" </dev/null 2>&1)
        log "am start -n: $start2"
        case "$start2" in
          *Error*|*error*|*Exception*) : ;;
          *) launched=1 ;;
        esac
        ;;
    esac
  fi

  if [ "$launched" = "0" ]; then
    log "am start 两次都失败，退回 monkey 兜底"
    su -c "monkey -p '$pkg' -c android.intent.category.LAUNCHER 1 --pct-syskeys 0 --pct-nav 0" </dev/null >> "$LOG" 2>&1
  fi

  # 拉起之后不能只看 am 的返回值就完事。
  # am start 经常返回 Starting 但 Activity 实际没到前台，
  # 用户看到的就是「有时候能跳、有时候不跳」。
  # 这里读一次 mResumedActivity 确认真到了前台，没到就补一次 monkey。
  if [ "$launched" = "1" ]; then
    went=0
    _i=0
    while [ "$_i" -lt 6 ]; do
      cur_now=$(dumpsys activity activities 2>/dev/null \
        | grep -m1 -E 'mResumedActivity|topResumedActivity' \
        | grep -oE '[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+/' \
        | head -1 | tr -d '/')
      if [ "$cur_now" = "$pkg" ]; then
        went=1
        log "已确认面具在前台（第 ${_i} 次探测）"
        break
      fi
      bb sleep 0.4 2>/dev/null || sleep 1
      _i=$((_i + 1))
    done

    if [ "$went" = "0" ]; then
      log "am start 返回成功但没到前台，补一次 monkey"
      su -c "monkey -p '$pkg' -c android.intent.category.LAUNCHER 1 --pct-syskeys 0 --pct-nav 0" </dev/null >> "$LOG" 2>&1
      bb sleep 0.6 2>/dev/null || sleep 1
    fi
  else
    went=null
  fi

  log "已拉起面具（launched=$launched went=$went）"

  return 0
}

# ---------- 规则引擎 ----------
# 每行 11 段，| 分隔：
#   enabled|pkg|key|mode|count|window|long|action|script|inputB64|enter
#
# action=launch  → 拉起面具
# action=script  → 执行脚本，inputB64 解码后按行喂入 stdin

# 执行一条规则的 script 动作
run_script() {
  spath=$1
  sinput=$2
  senter=$3

  [ -f "$spath" ] || { log "规则脚本不存在: $spath"; return 1; }

  if [ -n "$sinput" ]; then
    # base64 解码到临时文件
    in_file="$WORK/.rule_input"
    echo "$sinput" | base64 -d > "$in_file" 2>/dev/null
    [ -s "$in_file" ] || { log "输入解码失败"; return 1; }

    # 逐行喂入，间隔 0.2 秒，模拟逐行回车
    fifo="$WORK/.rule_fifo"
    rm -f "$fifo"
    if mkfifo "$fifo" 2>/dev/null; then
      (
        while IFS= read -r l; do
          bb sleep 0.2 2>/dev/null || sleep 1
          if [ "$senter" = "1" ]; then
            printf '%s\n' "$l"
          else
            printf '%s' "$l"
          fi
        done < "$in_file"
      ) > "$fifo" 2>/dev/null &
      feeder=$!
      (cd / && sh "$spath" < "$fifo") >> "$LOG" 2>&1
      rc=$?
      wait "$feeder" 2>/dev/null
      rm -f "$fifo"
      log "脚本退出码=$rc"
      return 0
    fi
    (cd / && sh "$spath" < "$in_file") >> "$LOG" 2>&1
    log "脚本退出码=$?"
    return 0
  fi

  (cd / && sh "$spath" < /dev/null) >> "$LOG" 2>&1
  log "脚本退出码=$?"
  return 0
}

# 在规则文件里查找匹配当前包名的规则
# 命中返回：规则整行的剩余字段（用全局变量传递）
match_rule() {
  cur_pkg=$1
  cur_key=$2
  cur_mode=$3

  [ -f "$RULES" ] || return 1

  # 末尾补读一行，避免最后一行没换行时 read 返回非 0
  while IFS='|' read -r r_en r_pkg r_key r_mode r_cnt r_win r_lng r_act r_scr r_in r_ent || [ -n "$r_en" ]; do
    [ "$r_en" = "1" ] || continue
    [ "$r_pkg" = "$cur_pkg" ] || continue
    [ "$r_key" = "$cur_key" ] || continue
    [ "$r_mode" = "$cur_mode" ] || continue

    R_CNT=$r_cnt
    R_WIN=$r_win
    R_LNG=$r_lng
    R_ACT=$r_act
    R_SCR=$r_scr
    R_IN=$r_in
    R_ENT=$r_ent
    return 0
  done < "$RULES"

  return 1
}

# 进入应用即触发的规则（key 留空）
match_enter_rule() {
  cur_pkg=$1
  [ -f "$RULES" ] || return 1

  while IFS='|' read -r r_en r_pkg r_key r_mode r_cnt r_win r_lng r_act r_scr r_in r_ent || [ -n "$r_en" ]; do
    [ "$r_en" = "1" ] || continue
    [ "$r_pkg" = "$cur_pkg" ] || continue
    [ -z "$r_key" ] || continue

    R_ACT=$r_act
    R_SCR=$r_scr
    R_IN=$r_in
    R_ENT=$r_ent
    return 0
  done < "$RULES"

  return 1
}

# 执行规则动作
exec_rule_action() {
  if [ "$R_ACT" = "script" ]; then
    log "规则动作: script $R_SCR"
    run_script "$R_SCR" "$R_IN" "$R_ENT"
  else
    log "规则动作: launch"
    revive
  fi
}

# ---------- KSU 生命周期 ----------
# 打开 KSU → 确保面具装着；退出 KSU → 自动卸载。
# 只在隐形模式开启（stealth.conf 有 target）时生效。

# KSU 是否在前台。
ksu_foreground() {
  pkg=$(cat "$PKG_FILE" 2>/dev/null)
  [ -z "$pkg" ] && pkg=com.HxovoSU.yydsHx

  fg=$(cat "$FG_FILE" 2>/dev/null)
  [ -n "$fg" ] && [ "$fg" = "$pkg" ] && return 0

  # 前台文件可能还没刷新，补一路 dumpsys 直查
  cur=$(dumpsys activity activities 2>/dev/null \
    | grep -m1 -E 'mResumedActivity|topResumedActivity|ResumedActivity' \
    | grep -oE '[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+/[a-zA-Z0-9_.$]+' \
    | head -1 | cut -d/ -f1)
  [ "$cur" = "$pkg" ] && return 0

  return 1
}

# 只按「是否在前台」判定：
#   在前台 → 在用，面具装着
#   不在前台（切后台 / 退出 / 被杀）→ 立刻卸载
ksu_running() {
  ksu_foreground
}

pkg_installed() {
  pkg=$(cat "$PKG_FILE" 2>/dev/null)
  [ -z "$pkg" ] && pkg=com.HxovoSU.yydsHx
  pm list packages 2>/dev/null | grep -q "^package:$pkg$"
}

# 卸载面具本体。只卸 App，不动 $RULES 和 $CONF——规则要继续有效。
uninstall_manager() {
  pkg=$(cat "$PKG_FILE" 2>/dev/null)
  [ -z "$pkg" ] && pkg=com.HxovoSU.yydsHx

  log "卸载面具（规则文件保留，规则引擎继续工作）"
  out=$(su -c "pm uninstall --user 0 $pkg" </dev/null 2>&1)
  log "uninstall: $out"
  rm -f "$WORK/.press" "$WORK/.presskey" 2>/dev/null
  return 0
}

ksu_cycle() {
  # 没配隐形就不管
  [ -f "$CONF" ] || return 0

  pkg=$(cat "$PKG_FILE" 2>/dev/null)
  [ -z "$pkg" ] && pkg=com.HxovoSU.yydsHx

  tick=0
  # 连续多少轮「不在面具也不在目标应用」。
  # 面具冷启动有白屏期，那几百毫秒前台还是桌面，
  # 只看一轮就卸会出现「跳一下就消失」。
  away_streak=0

  # 启动校准：只要不在目标应用、也不是面具自己在前台，遗留的先卸掉
  cur=$(cat "$FG_FILE" 2>/dev/null)
  # 前台为空说明刷新线程还没起效，这次不校准，等循环里再判
  if [ -n "$cur" ] && [ "$cur" != "$TARGET" ] && [ "$cur" != "$pkg" ]; then
    if pkg_installed; then
      log "启动校准：当前前台是 $cur，不属于保留场景，卸载遗留面具"
      uninstall_manager
    fi
  fi

  while true; do
    bb sleep 1 2>/dev/null || sleep 1

    # 隐形模式被关掉就退出这个监控
    [ -f "$CONF" ] || { log "隐形配置已移除，KSU 监控退出"; return 0; }

    # 每 30 轮打一次心跳，出问题时能看出循环是否还活着
    tick=$((tick + 1))
    if [ $((tick % 30)) -eq 0 ]; then
      log "心跳 tick=$tick fg=$(cat "$FG_FILE" 2>/dev/null) pkg=$(pkg_installed && echo 在 || echo 无)"
    fi

    cur=$(cat "$FG_FILE" 2>/dev/null)

    # 前台信息还没写出来，不做卸载判断。
    # 刚开机或刷新线程短暂卡顿时 FG_FILE 可能为空，误判会把面具秒卸。
    if [ -z "$cur" ]; then
      continue
    fi

    # 刚装回面具的保护期：等 monkey 把面具顶到前台再说，
    # 否则会出现「跳一下就消失」，要反复两次才稳。
    if [ -f "$WORK/.revive_guard" ]; then
      guard=$(cat "$WORK/.revive_guard" 2>/dev/null)
      if [ -n "$guard" ]; then
        now_s=$(date +%s)
        if [ $((now_s - guard)) -lt 12 ]; then
          continue
        fi
      fi
      rm -f "$WORK/.revive_guard" 2>/dev/null
    fi

    if [ -n "$TARGET" ] && [ "$cur" = "$TARGET" ]; then
      away_streak=0
      # ---------- 目标应用在前台：走双重校验 ----------
      if ! pkg_installed; then
        # 第一层：通讯录里必须有完整相等的联系人名字
        if contact_exists; then
          log "目标应用在前台，通讯录许可通过，装回面具"
          printf '1' > "$WORK/.ksu_install" 2>/dev/null
          if ! revive; then
            log "装回失败，清除安装标记"
            rm -f "$WORK/.ksu_install" 2>/dev/null
          fi
        else
          log "目标应用在前台，但通讯录里没有「$CONTACT」，不放行"
          printf 'contact_missing' > "$WORK/.last_gate" 2>/dev/null
        fi
      fi
    elif [ "$cur" = "$pkg" ]; then
      # ---------- 面具自己在前台：保留 ----------
      away_streak=0
    else
      # ---------- 其他应用 / 桌面 ----------
      # 不能只看一轮。面具刚被 am start 拉起时会有启动白屏，
      # 这期间前台还是桌面，立刻卸掉就是「跳一下就没」。
      # 连续 3 轮（约 3 秒）都不在面具，才算真的离开。
      away_streak=$((away_streak + 1))
      if [ "$away_streak" -ge 3 ] && pkg_installed; then
        log "当前前台是 $cur，连续 ${away_streak} 轮不在面具，卸载"
        uninstall_manager
        away_streak=0
      fi
    fi
  done
}

# ---------- 手动安装检测 ----------
# 用户不走手势、自己手动装了面具，说明想正常用。
# 2 秒轮询发现「从无到有」→ 恢复显示 + 清数据 + 停止监听。
watch_manual_install() {
  pkg=$(cat "$PKG_FILE" 2>/dev/null)
  [ -z "$pkg" ] && pkg=com.HxovoSU.yydsHx

  # 启动瞬间记下基线：隐形模式下应为「不在」
  if pm list packages 2>/dev/null | grep -q "^package:$pkg$"; then
    baseline=1
  else
    baseline=0
  fi
  log "手动安装检测启动，基线=$baseline（0=不在，1=在）"

  while true; do
    bb sleep 2 2>/dev/null || sleep 2

    if pm list packages 2>/dev/null | grep -q "^package:$pkg$"; then
      present=1
    else
      present=0
    fi

    # 只有基线是「不在」时才认为是「从无到有」
    if [ "$baseline" = "0" ] && [ "$present" = "1" ]; then
      # 这次出现如果是我们自己装回来的，不算手动安装
      if [ -f "$WORK/.ksu_install" ]; then
        rm -f "$WORK/.ksu_install" 2>/dev/null
        log "面具由 KSU 生命周期装回，跳过手动安装判定"
        baseline=$present
        continue
      fi

      log "检测到面具被手动安装，交回控制权"

      # 恢复显示：解除 hide / disable
      su -c "pm unhide --user 0 $pkg" </dev/null >> "$LOG" 2>&1
      su -c "pm enable --user 0 $pkg" </dev/null >> "$LOG" 2>&1

      # 关键改动的理由：
      #
      # 以前这里是 pm clear + 保留 stealth.conf。结果是用户装上面具、
      # 输完卡密刚进去，数据被清空回到登录页，接着 ksu_cycle 又把它卸了，
      # 变成一个永远装不上的死循环。
      #
      # 现在的语义是「用户主动装了面具，说明他想正常用」：
      #   stealth.conf 改名停用 → ksu_cycle 下一轮看到配置不在就退出
      #   service.d 脚本删掉    → 重启后不会又自己跑起来
      #   监听本进程杀掉        → 包括自己在内的所有子循环一起结束
      #   数据一概不动          → 用户刚输入的卡密保住
      #
      # 想恢复隐形模式，在面具里重新点一次「保存并隐藏」即可，
      # 那时会重新写配置、重启监听。

      if [ -f "$CONF" ]; then
        mv -f "$CONF" "$CONF.disabled" 2>/dev/null
        log "stealth.conf 已改名为 stealth.conf.disabled，自动卸载停止"
      fi

      rm -f /data/adb/service.d/xhovosu-watch.sh 2>/dev/null
      log "开机自启脚本已移除"

      rm -f "$WORK/.revive_guard" "$WORK/.ksu_install" "$WORK/.press" "$WORK/.presskey" 2>/dev/null

      # 规则保留，用户下次开隐形还能用上
      log "规则文件保留：$RULES"

      log "监听即将退出，面具交还用户"

      # 先让 ksu_cycle 看到配置已经不在，再结束整个监听
      bb sleep 1 2>/dev/null || sleep 1
      su -c "pkill -f xhovo/watch.sh" </dev/null >> "$LOG" 2>&1
      pkill -f xhovo/watch.sh 2>/dev/null
      exit 0
    fi

    baseline=$present
  done
}

# ---------- 收集设备 ----------
DEVICES=$(find_devices)
if [ -z "$DEVICES" ]; then
  log "WARN 没有找到带音量键的输入设备，手势功能不可用（免按键规则仍生效）"
  DEVICES=""
fi
log "监听设备: $(echo $DEVICES | tr '\n' ' ')"

# ---------- 后台刷新前台 ----------
refresh_fg &
FG_PID=$!

# ---------- 后台手动安装检测 ----------
watch_manual_install &
MANUAL_PID=$!

# ---------- 后台 KSU 生命周期监控 ----------
# 看护循环：ksu_cycle 内部是 while true，正常不会退出。
# 但只要它因为任何原因结束（配置被清、su 卡死被 kill、异常），
# 后面就再也不会装面具，表现就是「只有第一次有效」。
# 套一层循环保证它一直在。
(
  while true; do
    ksu_cycle
    log "ksu_cycle 已结束，3 秒后重启"
    bb sleep 3 2>/dev/null || sleep 3
  done
) &
KSU_PID=$!

# ---------- 每设备一个常驻 getevent ----------
for dev in $DEVICES; do
  name=$(basename "$dev")
  evlog="$WORK/ev.$name.log"
  : > "$evlog" 2>/dev/null
  (
    while true; do
      # 子进程同样改名，别在 ps 里露出 getevent 和设备路径
      if have_bb; then
        $BB script -q -c "exec -a '$DISGUISE_NAME' $GETEVENT -l $dev" /dev/null >> "$evlog" 2>/dev/null
      else
        /system/bin/sh -c "exec -a '$DISGUISE_NAME' $GETEVENT -l $dev" >> "$evlog" 2>/dev/null
      fi
      sleepf 1
    done
  ) &
done

cleanup() {
  kill $FG_PID 2>/dev/null
  kill $MANUAL_PID 2>/dev/null
  kill $KSU_PID 2>/dev/null
  for p in $(ps -A 2>/dev/null | grep -E 'getevent|script' | awk '{print $2}'); do
    kill "$p" 2>/dev/null
  done
}

# ---------- 紧急退出 ----------
# 连按音量上三次，在 1.8 秒内完成。
#
# 顺序很重要：先卸面具，再清痕迹，最后才杀自己。
# 如果先杀自己，后面的卸载命令就没人执行了。
do_panic() {
  log "========== 紧急退出触发 =========="

  pkg=$(cat "$WORK/pkg" 2>/dev/null)
  [ -z "$pkg" ] && pkg=com.HxovoSU.yydsHx

  # 1. 先把监听停掉，避免卸载期间又被拉回来
  su -c "pkill -f xhovo/watch.sh" 2>/dev/null
  su -c "pkill -f xhovosu-watch.sh" 2>/dev/null

  # 2. 卸载面具
  log "卸载 $pkg"
  su -c "pm uninstall --user 0 '$pkg'" </dev/null >> "$LOG" 2>&1

  # 3. 清痕迹：配置、镜像、日志、临时文件、按键记录
  log "清理痕迹"
  rm -rf "$ADB_DIR" 2>/dev/null
  rm -f /data/local/tmp/xh_revive.apk 2>/dev/null
  rm -f /data/local/tmp/*.apk 2>/dev/null
  rm -f /data/adb/service.d/xhovosu-watch.sh 2>/dev/null
  rm -rf /data/adb/xhovo 2>/dev/null

  # 4. 最后把自己也结束掉
  rm -f "$PID_FILE" 2>/dev/null
  exit 0
}

# ---------- 主循环：字节偏移消费 ----------
press_start=0
click_count=0
click_window_start=0
WINDOW_MS=2000
last_fg=""
# 紧急退出的连按计数，和唤回手势分开算，互不干扰
panic_count=0
panic_window=0
PANIC_WINDOW_MS=1800
PANIC_COUNT=3
# 联系人检测的轮次计数。主循环 0.2 秒一轮，
# 每 25 轮（约 5 秒）查一次通讯录 —— content query 很慢，
# 每轮都查会把主循环卡死，手势就跟着失灵。
panic_tick=0
PANIC_CHECK_EVERY=25

for dev in $DEVICES; do
  name=$(basename "$dev")
  eval "off_$name=0"
done

while true; do
  # DEVICES 为空时跳过事件消费，只保留前台变化检测
  for dev in $DEVICES; do
    name=$(basename "$dev")
    evlog="$WORK/ev.$name.log"
    [ -f "$evlog" ] || continue

    size=$(wc -c < "$evlog" 2>/dev/null || echo 0)
    eval "off=\$off_$name"
    [ "$size" -le "$off" ] && continue

    chunk=$(tail -c +$((off + 1)) "$evlog" 2>/dev/null)
    eval "off_$name=$size"

    # 必须用文件重定向。管道会开子 shell，exit/continue 和计数变量都不生效
    printf '%s\n' "$chunk" > "$WORK/.chunk"
    while IFS= read -r line; do
      # 只关心音量键
      case "$line" in
        *KEY_VOLUMEDOWN*|*KEY_VOLUMEUP*) ;;
        *) continue ;;
      esac

      # 从事件行解析出实际按的是哪个键（规则引擎要按规则区分）
      case "$line" in
        *KEY_VOLUMEDOWN*) cur_key=voldown ;;
        *KEY_VOLUMEUP*)   cur_key=volup ;;
        *) continue ;;
      esac

      case "$line" in
        *DOWN*)
          printf '%s' "$(now_ms)" > "$WORK/.press"
          printf '%s' "$cur_key" > "$WORK/.presskey"
          ;;
        *UP*)
          start=$(cat "$WORK/.press" 2>/dev/null)
          [ -z "$start" ] && continue
          pressed=$(cat "$WORK/.presskey" 2>/dev/null)
          [ -z "$pressed" ] && pressed=$KEY
          rm -f "$WORK/.press" "$WORK/.presskey" 2>/dev/null

          # ---------- 0. 紧急退出优先级最高，排在规则和唤回前面 ----------
          # 只认音量上，且必须已授权
          if [ "$PANIC_ON" = "1" ] && [ "$pressed" = "volup" ]; then
            panic_now=$(now_ms)
            if [ "$panic_window" = "0" ] || \
               [ $((panic_now - panic_window)) -gt "$PANIC_WINDOW_MS" ]; then
              panic_window=$panic_now
              panic_count=1
            else
              panic_count=$((panic_count + 1))
            fi
            log "紧急退出 $panic_count/$PANIC_COUNT"
            if [ "$panic_count" -ge "$PANIC_COUNT" ]; then
              do_panic
            fi
          fi
          dur=$(( $(now_ms) - start ))
          KEY="$pressed"

          fg=$(cat "$FG_FILE" 2>/dev/null)
          [ -z "$fg" ] && continue

          log "前台 $fg 手势 键=$KEY 时长=${dur}ms"

          # ---------- 1. 先查规则引擎 ----------
          if match_rule "$fg" "$KEY" "$MODE"; then
            hit=0
            if [ "$MODE" = "long" ]; then
              [ "$dur" -ge "$R_LNG" ] && hit=1
            else
              click_now=$(now_ms)
              if [ "$click_window_start" = "0" ] || \
                 [ $((click_now - click_window_start)) -gt "$R_WIN" ]; then
                click_window_start=$click_now
                click_count=1
              else
                click_count=$((click_count + 1))
              fi
              log "规则连点 $click_count/$R_CNT"
              [ "$click_count" -ge "$R_CNT" ] && hit=1
            fi

            if [ "$hit" = "1" ]; then
              log "规则命中: $fg -> $R_ACT"
              click_count=0
              click_window_start=0
              exec_rule_action
            fi
            continue
          fi

          # ---------- 2. 再回退到隐形唤回配置 ----------
          [ "$fg" != "$TARGET" ] && continue

          log "隐形唤回手势 时长=${dur}ms"

          if [ "$MODE" = "long" ]; then
            if [ "$dur" -ge "$LONGMS" ]; then
              log "长按命中"
              if revive; then
                # 配置保留：退出前台还会继续自动卸载
                log "唤回完成，隐形配置保留，退出前台仍会自动卸载"
              fi
            fi
          else
            click_now=$(now_ms)
            if [ "$click_window_start" = "0" ] || \
               [ $((click_now - click_window_start)) -gt "$WINDOW_MS" ]; then
              click_window_start=$click_now
              click_count=1
            else
              click_count=$((click_count + 1))
            fi
            log "连点 $click_count/$COUNT"
            if [ "$click_count" -ge "$COUNT" ]; then
              log "连点命中"
              click_count=0
              click_window_start=0
              if revive; then
                log "唤回完成，隐形配置保留，退出前台仍会自动卸载"
              fi
            fi
          fi
          ;;
      esac
    done < "$WORK/.chunk"
  done

  # 紧急退出：通讯录里出现指定联系人即触发。
  #
  # 优先级最高，放在所有手势和规则之前。
  # 5 秒轮询一次是性能和灵敏度的折中：content query 每次要几十到几百毫秒，
  # 每轮都跑会拖垮主循环，反而让唤回手势变卡。
  if [ -n "$PANIC_CONTACT" ] && [ "$PANIC_ON" = "1" ]; then
    panic_tick=$((panic_tick + 1))
    if [ "$panic_tick" -ge "$PANIC_CHECK_EVERY" ]; then
      panic_tick=0
      if has_contact "$PANIC_CONTACT"; then
        log "检测到紧急退出联系人: $PANIC_CONTACT"
        do_panic
      fi
    fi
  fi

  # 前台变化 → 检查免按键规则
  cur_fg=$(cat "$FG_FILE" 2>/dev/null)
  if [ -n "$cur_fg" ] && [ "$cur_fg" != "$last_fg" ]; then
    last_fg="$cur_fg"
    if match_enter_rule "$cur_fg"; then
      log "进入 $cur_fg，命中免按键规则 -> $R_ACT"
      exec_rule_action
    fi
  fi

  sleepf 0.2
done
