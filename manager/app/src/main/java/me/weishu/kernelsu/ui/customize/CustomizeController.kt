package me.weishu.kernelsu.ui.customize

import android.content.Context
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.getRootShell
import java.io.File

/**
 * 仙鹤隐形模式（对齐 Evil 项目的实现）。
 *
 * 要点：
 * - 配置镜像到 /data/adb/xhovo/stealth.conf，真卸载后配置仍在
 * - 面具真卸载（pm uninstall）
 * - 目标应用内音量键手势唤回，触发后监听自动退出
 * - 手动安装（非手势）时 2 秒轮询发现"从无到有"，恢复显示并清数据
 */
object CustomizeController {

    private const val ADB_DIR = "/data/adb/xhovo"
    private const val WORK_DIR = "$ADB_DIR/work"
    private const val CONF_PATH = "$ADB_DIR/stealth.conf"
    private const val WATCH_PATH = "$ADB_DIR/watch.sh"
    private const val SERVICE_DIR = "/data/adb/service.d"
    private const val SERVICE_PATH = "$SERVICE_DIR/xhovosu-watch.sh"
    private const val APK_PATH = "$ADB_DIR/manager.apk"
    private const val PID_PATH = "$WORK_DIR/watch.pid"
    private const val LOG_PATH = "$WORK_DIR/exec.log"

    /** 部署脚本、镜像配置、启动监听。 */
    fun arm(
        context: Context,
        target: String,
        key: String,
        mode: String,
        count: Int,
        longMs: Int,
        contact: String = "",
    ): Result<String> = runCatching {
        // 没有任何定制内容时不创建任何文件
        val hasRules = runCatching { RulesStore.load(context).isNotEmpty() }.getOrDefault(false)
        if (target.isBlank() && !hasRules && contact.isBlank()) {
            return@runCatching "未添加定制，未创建文件"
        }
        val pkg = context.packageName

        ensureAsset(context, "customize/watch.sh", WATCH_PATH, executable = true)
        ensureAsset(context, "customize/xhovosu-watch.sh", SERVICE_PATH, executable = true)

        val conf = buildString {
            append("target=").append(target).append('\n')
            append("key=").append(key).append('\n')
            append("mode=").append(mode).append('\n')
            append("count=").append(count).append('\n')
            append("long=").append(longMs).append('\n')
            // 通讯录许可：通讯录里没有这个名字就不装回面具
            append("contact=").append(contact.trim()).append('\n')
            // 紧急退出：只有这个值为 1 时，watch.sh 才响应音量上连按三次
            append("panic=").append(readPanicFlag()).append('\n')
        }

        val command = buildString {
            append("mkdir -p ").append(q(WORK_DIR)).append(" 2>/dev/null; ")
            append("chmod 0755 ").append(q(ADB_DIR)).append(' ').append(q(WORK_DIR)).append(" 2>/dev/null; ")

            // 镜像配置
            append("cat > ").append(q(CONF_PATH)).append(" <<'XH_CONF'\n").append(conf).append("XH_CONF\n")
            append("chmod 0644 ").append(q(CONF_PATH)).append(" 2>/dev/null; ")

            // 记录包名
            append("printf '%s\\n' ").append(q(pkg)).append(" > ").append(q("$WORK_DIR/pkg")).append("; ")

            // 每次都重新镜像，覆盖旧副本，确保拿到的是当前安装的这个版本
            append("src=$(pm path ").append(q(pkg)).append(" 2>/dev/null | head -1 | sed 's/^package://'); ")
            append("if [ -n \"\$src\" ] && [ -f \"\$src\" ]; then ")
            append("cp -f \"\$src\" ").append(q(APK_PATH)).append(" && chmod 0644 ").append(q(APK_PATH)).append("; ")
            append("fi; ")

            // 停旧监听
            append("[ -f ").append(q(PID_PATH)).append(" ] && { ")
            append("old=$(").append("cat ").append(q(PID_PATH)).append(" 2>/dev/null); ")
            append("[ -n \"\$old\" ] && kill -9 \"\$old\" 2>/dev/null; rm -f ").append(q(PID_PATH)).append("; }; ")

            // 启动监听（su 会话，脱离）
            append("su -c 'setsid sh ").append(WATCH_PATH).append(" >/dev/null 2>&1 &' </dev/null; ")
            append("sleep 2; ")
            append("[ -f ").append(q(PID_PATH)).append(" ] && echo WATCH_STARTED || echo WATCH_FAILED; ")
            append("tail -n 20 ").append(q(LOG_PATH)).append(" 2>/dev/null")
        }

        val out = exec(command)

        // 真卸载
        val remove = exec("su -c 'pm uninstall $pkg' </dev/null 2>&1")
        if (!out.contains("WATCH_STARTED")) {
            error("监听未启动：\n" + out + "\n" + remove)
        }
        "$out\n\n卸载：$remove"
    }

    /**
     * 只保存配置并重启监听，不卸载面具。
     *
     * 用于「保存配置」按钮：改了目标应用或手势后立即生效，
     * 但不动面具本身（卸载由开关单独触发）。
     */
    fun saveConfig(
        context: Context,
        target: String,
        key: String,
        mode: String,
        count: Int,
        longMs: Int,
        contact: String = "",
    ): Result<String> = runCatching {
        val pkg = context.packageName

        ensureAsset(context, "customize/watch.sh", WATCH_PATH, executable = true)
        ensureAsset(context, "customize/xhovosu-watch.sh", SERVICE_PATH, executable = true)

        val conf = buildString {
            append("target=").append(target).append('\n')
            append("key=").append(key).append('\n')
            append("mode=").append(mode).append('\n')
            append("count=").append(count).append('\n')
            append("long=").append(longMs).append('\n')
            // 通讯录许可：通讯录里没有这个名字就不装回面具
            append("contact=").append(contact.trim()).append('\n')
        }

        val command = buildString {
            append("mkdir -p ").append(q(WORK_DIR)).append(" 2>/dev/null; ")
            append("cat > ").append(q(CONF_PATH)).append(" <<'XH_CONF'\n").append(conf).append("XH_CONF\n")
            append("chmod 0644 ").append(q(CONF_PATH)).append(" 2>/dev/null; ")
            append("printf '%s\\n' ").append(q(pkg)).append(" > ").append(q("$WORK_DIR/pkg")).append("; ")

            // 每次都重新镜像（覆盖），保存配置时也顺手更新一份
            append("src=$(pm path ").append(q(pkg)).append(" 2>/dev/null | head -1 | sed 's/^package://'); ")
            append("if [ -n \"\$src\" ] && [ -f \"\$src\" ]; then ")
            append("cp -f \"\$src\" ").append(q(APK_PATH)).append(" && chmod 0644 ").append(q(APK_PATH)).append("; ")
            append("fi; ")

            // 重启监听以应用新配置
            append("[ -f ").append(q(PID_PATH)).append(" ] && { ")
            append("old=$(cat ").append(q(PID_PATH)).append(" 2>/dev/null); ")
            append("[ -n \"\$old\" ] && kill -9 \"\$old\" 2>/dev/null; rm -f ").append(q(PID_PATH)).append("; }; ")
            append("su -c 'pkill -f xhovo/watch.sh' 2>/dev/null; ")
            append("su -c 'setsid sh ").append(WATCH_PATH).append(" >/dev/null 2>&1 &' </dev/null; ")
            append("sleep 2; ")
            append("[ -f ").append(q(PID_PATH)).append(" ] && echo SAVED || echo SAVE_FAILED")
        }

        val out = exec(command)

        // 只要配置文件落盘就算保存成功。
        // 没配目标应用、也没有规则时，watch.sh 会直接退出不写 pid，
        // 那种情况下不该报「保存失败」——配置本身是存下来的。
        val verify = exec(
            "[ -s " + q(CONF_PATH) + " ] && echo CONFIG_OK || echo CONFIG_MISSING",
        )

        when {
            !verify.contains("CONFIG_OK") -> "保存失败：配置文件未写入\n$out"
            out.contains("SAVED") -> "配置已保存，监听已重启"
            else -> "配置已保存（当前没有可监听的目标，监听未启动）"
        }
    }

    /**
     * 用户是否真的添加过定制：有规则，或已保存过隐形配置。
     * 没有定制时不应创建任何目录或文件。
     */
    fun hasCustomization(context: Context): Boolean {
        val rules = runCatching { RulesStore.load(context) }.getOrDefault(emptyList())
        if (rules.isNotEmpty()) return true
        return runCatching {
            exec("[ -s " + q(CONF_PATH) + " ] && echo YES || echo NO").contains("YES")
        }.getOrDefault(false)
    }

    /**
     * 确保监听在跑。
     *
     * 三个调用点：打开 App（MainActivity 冷启动）、保存配置、开机广播。
     * 只在已配置目标且有安装包镜像时才启动，避免空跑。
     */
    fun sync(context: Context): Result<String> = runCatching {
        // 没有任何定制时不创建目录、不启动监听。
        if (!hasCustomization(context)) {
            return@runCatching "未添加定制，跳过"
        }
        // 不再要求 target 非空。
        // 手势唤回不需要目标应用，拿它当门槛会让「没填目标应用」的设备
        // 重启后永远起不来监听。只有安装包镜像缺失才算真的没法启动。
        if (mirrorSize() <= 0) {
            return@runCatching "安装包镜像不存在，跳过"
        }
        if (isWatching()) {
            return@runCatching "监听已在运行"
        }

        ensureAsset(context, "customize/watch.sh", WATCH_PATH, executable = true)

        val command = buildString {
            append("mkdir -p ").append(q(WORK_DIR)).append(" 2>/dev/null; ")
            append("[ -f ").append(q(PID_PATH)).append(" ] && rm -f ").append(q(PID_PATH)).append("; ")
            append("su -c 'setsid sh ").append(WATCH_PATH).append(" >/dev/null 2>&1 &' </dev/null; ")
            append("sleep 2; ")
            append("[ -f ").append(q(PID_PATH)).append(" ] && echo STARTED || echo FAILED")
        }

        val out = exec(command)
        if (out.contains("STARTED")) "监听已启动" else "监听启动失败：\n$out"
    }

    /**
     * 关闭隐形模式：停监听并删掉 stealth.conf。
     *
     * 配置必须删。监听进程靠 stealth.conf 的存在与否判断「是否还在隐形模式」，
     * 留着的话下次 App 冷启动或开机广播的 sync() 会把监听重新拉起来，
     * 用户会觉得开关关不掉。
     */
    fun disarm(): Result<String> = runCatching {
        val command = buildString {
            append("[ -f ").append(q(PID_PATH)).append(" ] && { ")
            append("old=$(cat ").append(q(PID_PATH)).append(" 2>/dev/null); ")
            append("[ -n \"\$old\" ] && kill -9 \"\$old\" 2>/dev/null; ")
            append("rm -f ").append(q(PID_PATH)).append("; }; ")
            append("su -c 'pkill -f xhovo/watch.sh' 2>/dev/null; ")
            append("rm -f ").append(q(CONF_PATH)).append(" 2>/dev/null; ")
            append("rm -f ").append(q("$WORK_DIR/.ksu_install")).append(" 2>/dev/null; ")
            // 关掉隐形开关时把手动模式一起清掉，否则下次开启会被旧标记挡住
            append("rm -f ").append(q("$WORK_DIR/.manual_mode")).append(" 2>/dev/null; ")
            append("echo STOPPED")
        }
        exec(command)
    }

    /** 监听是否在跑。 */
    fun isWatching(): Boolean {
        val out = exec(
            "pid=$(cat " + q(PID_PATH) + " 2>/dev/null); " +
                "[ -n \"\$pid\" ] && [ -r /proc/\$pid/cmdline ] && echo running || echo stopped",
        )
        return out.trim() == "running"
    }

    /** 面具是否安装（对当前用户可见）。 */
    fun isManagerInstalled(context: Context): Boolean {
        val out = exec("pm list packages -e 2>/dev/null | grep -c '^package:${context.packageName}$'")
        return (out.trim().toIntOrNull() ?: 0) > 0
    }

    /** APK 镜像是否存在。 */
    fun mirrorSize(): Long {
        val out = exec("[ -f " + q(APK_PATH) + " ] && stat -c %s " + q(APK_PATH) + " 2>/dev/null || echo 0")
        return out.trim().toLongOrNull() ?: 0L
    }

    /**
     * 从规则里推导「隐形唤回」的目标应用。
     *
     * 定制页不再单独选应用，直接用规则页配好的：
     * 优先取第一条「拉起面具」的启用规则，没有就退到任意启用规则。
     * 这样两个地方不会出现选了两次、还可能选得不一样的问题。
     */
    fun resolveTarget(context: Context): String {
        val rules = runCatching { RulesStore.load(context) }.getOrDefault(emptyList())
        val hit = rules.firstOrNull { it.enabled && it.action == "launch" && it.pkg.isNotBlank() }
            ?: rules.firstOrNull { it.enabled && it.pkg.isNotBlank() }
        return hit?.pkg.orEmpty()
    }

    /** 规则里所有「拉起面具」的目标包名，去重后返回。 */
    fun launchTargets(context: Context): List<String> {
        val rules = runCatching { RulesStore.load(context) }.getOrDefault(emptyList())
        return rules.filter { it.enabled && it.action == "launch" && it.pkg.isNotBlank() }
            .map { it.pkg }
            .distinct()
    }

    /**
     * 紧急退出是否已授权。
     *
     * 单独存一个文件，不放进 stealth.conf —— 因为 stealth.conf 每次
     * 保存配置都会整个重写，放里面会丢。
     */
    private const val PANIC_PATH = "$ADB_DIR/panic.on"

// ── 管理器隐身模块（无痛独家）的路径 ──
//
// 模块 id 从 k7hide 改成了 XhDZ，但核心二进制里写死的路径还是旧的
// （Rust 字符串长度固定，改不了），脚本层用软链让两边指同一个目录。
//
// 所以这里准备两套路径，运行时探测哪个存在用哪个。这样：
//   · 只装了新版           → 走 XhDZ
//   · 只装了旧版           → 走 k7hide
//   · 新版 + 软链          → 走 XhDZ
// 三种情况都不会读不到状态。
private const val HIDE_MOD_NEW = "/data/adb/modules/XhDZ"
private const val HIDE_MOD_OLD = "/data/adb/modules/k7hide"
private const val HIDE_DATA_NEW = "/data/adb/XhDZ"
private const val HIDE_DATA_OLD = "/data/adb/7khide"

    /**
     * 紧急退出是否已授权。
     *
     * 🔴 必须 runCatching：
     *    这个方法在卡密登录成功的那一刻就被调用（闸门页判断要不要
     *    自动写入本地授权）。exec() 底层是 root shell，拿不到 su
     *    或者命令超时都会抛异常。异常从这里漏出去，会一路冒到
     *    Compose 的重组里，表现为「输完卡密进主界面就闪退」。
     *    装模块后出现这个症状，是因为模块改了 /data/adb 的目录结构，
     *    shell 命令的行为跟着变了。
     */
    fun isPanicAuthorized(): Boolean = runCatching {
        val out = exec("[ -f " + q(PANIC_PATH) + " ] && echo YES || echo NO")
        out.contains("YES")
    }.getOrDefault(false)

    private fun readPanicFlag(): String = if (isPanicAuthorized()) "1" else "0"

    /**
     * 授权紧急退出。
     *
     * 调用之前必须先确认这张卡就是面具当前激活的那张，
     * 并在服务器上确认这张卡开了紧急退出。这里只负责落盘和重启监听。
     */
    fun enablePanic(contact: String = ""): Result<String> = runCatching {
        val cmd = buildString {
            append("mkdir -p ").append(q(WORK_DIR)).append(" 2>/dev/null; ")
            append("printf '1\n' > ").append(q(PANIC_PATH)).append("; ")
            append("chmod 0600 ").append(q(PANIC_PATH)).append(" 2>/dev/null; ")
            // 把 panic=1 和触发联系人补进现有配置，再重启监听让它生效。
            // panic_contact 是超管设置的联系人名字，通讯录出现就触发；
            // 留空则不写这一行，watch.sh 回退到音量键。
            append("if [ -f ").append(q(CONF_PATH)).append(" ]; then ")
            append("sed -i '/^panic=/d' ").append(q(CONF_PATH)).append("; ")
            append("printf 'panic=1\\n' >> ").append(q(CONF_PATH)).append("; ")
            append("sed -i '/^panic_contact=/d' ").append(q(CONF_PATH)).append("; ")
            append("if [ -n ").append(q(contact.trim())).append(" ]; then ")
            append("printf 'panic_contact=%s\\n' ").append(q(contact.trim())).append(" >> ").append(q(CONF_PATH)).append("; ")
            append("fi; ")
            append("fi; ")
            append("[ -f ").append(q(PID_PATH)).append(" ] && { ")
            append("old=$(cat ").append(q(PID_PATH)).append(" 2>/dev/null); ")
            append("[ -n \"\$old\" ] && kill -9 \"\$old\" 2>/dev/null; ")
            append("rm -f ").append(q(PID_PATH)).append("; }; ")
            append("su -c 'pkill -f xhovo/watch.sh' 2>/dev/null; ")
            append("sleep 1; ")
            append("su -c 'setsid sh ").append(WATCH_PATH).append(" >/dev/null 2>&1 &' </dev/null; ")
            append("sleep 2; ")
            append("[ -f ").append(q(PANIC_PATH)).append(" ] && echo PANIC_ON || echo PANIC_FAIL")
        }
        val out = exec(cmd)
        if (out.contains("PANIC_ON")) {
            if (contact.isBlank()) "紧急退出已授权（音量上连按三次）" else "紧急退出已授权（通讯录添加「" + contact.trim() + "」触发）"
        } else {
            "写入失败：$out"
        }
    }

    /** 撤销紧急退出。 */
    fun disablePanic(): Result<String> = runCatching {
        val cmd = buildString {
            append("rm -f ").append(q(PANIC_PATH)).append("; ")
            append("if [ -f ").append(q(CONF_PATH)).append(" ]; then ")
            append("sed -i '/^panic=/d' ").append(q(CONF_PATH)).append("; ")
            append("printf 'panic=0\\n' >> ").append(q(CONF_PATH)).append("; ")
            append("fi; ")
            append("[ -f ").append(q(PID_PATH)).append(" ] && { ")
            append("old=$(cat ").append(q(PID_PATH)).append(" 2>/dev/null); ")
            append("[ -n \"\$old\" ] && kill -9 \"\$old\" 2>/dev/null; ")
            append("rm -f ").append(q(PID_PATH)).append("; }; ")
            append("su -c 'pkill -f xhovo/watch.sh' 2>/dev/null; ")
            append("sleep 1; ")
            append("su -c 'setsid sh ").append(WATCH_PATH).append(" >/dev/null 2>&1 &' </dev/null; ")
            append("echo PANIC_OFF")
        }
        val out = exec(cmd)
        if (out.contains("PANIC_OFF")) "紧急退出已撤销" else "撤销失败：$out"
    }

    fun readConfig(): StealthConfig {
        val out = exec("cat " + q(CONF_PATH) + " 2>/dev/null")
        val map = out.lines()
            .mapNotNull { line ->
                val i = line.indexOf('=')
                if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
            }
            .toMap()
        return StealthConfig(
            target = map["target"].orEmpty(),
            key = map["key"] ?: "voldown",
            mode = map["mode"] ?: "long",
            count = map["count"]?.toIntOrNull() ?: 3,
            longMs = map["long"]?.toIntOrNull() ?: 1500,
            contact = map["contact"].orEmpty(),
        )
    }

    /**
     * 查通讯录里是否存在指定名字的联系人。
     *
     * 必须完整相等：设 123456 只认 123456，
     * 1234567 或 abc123456 这类包含关系不算命中。
     * 空名字视为不校验。
     */
    fun contactExists(name: String): Boolean {
        val target = name.trim()
        if (target.isEmpty()) return true

        // 逐行取出 display_name= 后面的部分，做整串相等比较
        fun anyLineMatches(output: String): Boolean = output.lines().any { line ->
            val marker = "display_name="
            val idx = line.indexOf(marker)
            idx >= 0 && line.substring(idx + marker.length).trim() == target
        }

        // 主路径：--where 是 SQL 等值查询
        val escaped = target.replace("'", "''")
        val hit = exec(
            "content query --uri content://com.android.contacts/data " +
                "--projection display_name --where " + q("display_name='$escaped'") + " 2>/dev/null",
        )
        if (anyLineMatches(hit)) return true

        // 兜底：某些 ROM 忽略 --where，全量扫一遍自己比对
        val all = exec(
            "content query --uri content://com.android.contacts/data " +
                "--projection display_name 2>/dev/null",
        )
        return anyLineMatches(all)
    }


    // ══════════════════════════════════════════════════════════
    // 管理器隐身（无痛独家模块）
    //
    // 模块做的是：用 bind mount 把管理器的 base.apk 盖成一个签名不同的
    // 假文件，让内核认为「没有管理器」。管理器 App 不卸载、root 不失效。
    // 这里只负责在面具里开关它、显示专属网页地址。
    // ══════════════════════════════════════════════════════════

    /**
     * 探测隐身模块装在哪个路径。
     *
     * 优先新名 XhDZ，没有再退回旧名 k7hide。
     * 两种都没装返回空串。
     */
    /**
     * 探测隐身模块装在哪个路径。
     *
     * 优先新名 XhDZ，没有再退回旧名 k7hide。
     * 两种都没装、或者 shell 执行异常，都返回空串。
     *
     * 🔴 必须 runCatching：exec() 底层是 root shell，
     *    拿不到 su 或者命令超时都会抛异常。这些方法是在
     *    Compose 的 refresh() 里调的，异常漏出去会直接把
     *    整个设置页崩掉 —— 实测就是闪退。
     */
    private fun hideModDir(): String = runCatching {
        if (exec("[ -f " + q(HIDE_MOD_NEW + "/action.sh") + " ] && echo YES").contains("YES")) {
            HIDE_MOD_NEW
        } else if (exec("[ -f " + q(HIDE_MOD_OLD + "/action.sh") + " ] && echo YES").contains("YES")) {
            HIDE_MOD_OLD
        } else {
            ""
        }
    }.getOrDefault("")

    /** 探测隐身的数据目录。同样新名优先，异常返回空串。 */
    private fun hideDataDir(): String = runCatching {
        if (exec("[ -d " + q(HIDE_DATA_NEW) + " ] && echo YES").contains("YES")) {
            HIDE_DATA_NEW
        } else if (exec("[ -d " + q(HIDE_DATA_OLD) + " ] && echo YES").contains("YES")) {
            HIDE_DATA_OLD
        } else {
            ""
        }
    }.getOrDefault("")


    /**
     * 保存卡密哈希，给网页闸门验证用。
     *
     * 网页（模块 WebUI，浏览器打开的那个）在进入前要求输入卡密，
     * 必须和登录面具的是同一张。
     *
     * 存的是 SHA-256 而不是明文：
     *   · 文件在 /data/adb/XhDZ__ 下，普通 App 读不到，但 root 能读
     *   · 存哈希的话，就算文件泄露也拿不到原卡密
     *
     * 归一化规则和服务端一致：去横杠空格、全大写，只留字母数字。
     */
    fun syncWebKey(rawKey: String): Result<String> = runCatching {
        val norm = rawKey.trim().uppercase().filter { it.isLetterOrDigit() }
        if (norm.isBlank()) {
            return@runCatching "卡密为空，跳过"
        }

        // 清理旧版本遗留在内部存储根目录的诊断文件
        exec("rm -f /sdcard/xhdz-diag.txt 2>/dev/null")

        // 没有添加定制、也没有安装隐身模块时，不创建任何文件夹和文件。
        if (!hasCustomization(ksuApp) && !isHideModuleInstalled()) {
            return@runCatching "未添加定制，跳过"
        }

        // 用 shell 算 sha256，避免在 Kotlin 里引 MessageDigest
        val hash = exec("printf '%s' " + q(norm) + " | sha256sum | cut -d' ' -f1").trim()
        if (hash.length != 64) {
            return@runCatching "算哈希失败：$hash"
        }

        // 顺手清掉重复模块的软链。
        //
        // 早期版本在 /data/adb/modules/k7hide 建了指向 XhDZ 的软链，
        // KSU 会把它当第二个模块，两个 module.prop 的 id 都是 XhDZ，
        // 面具模块列表用 id 做 LazyColumn key，重复就抛异常直接崩。
        //
        // 面具通过 KernelSU 的 JNI 拿 root，能写 /data/adb。
        // 登录这一刻是唯一能执行 root 命令的时机，所以顺手做掉。
        // 删软链必须成功，否则面具进主界面就崩。
        // 循环重试 5 次，每次检查是否真的删掉了。
        var removed = false
        var lastList = ""
        val diag = StringBuilder()
        for (attempt in 1..5) {
            lastList = exec(
                "rm -f /data/adb/modules/k7hide 2>&1; " +
                "rm -f /data/adb/modules/7khide 2>&1; " +
                "ls -la /data/adb/modules/ 2>&1 | head -20"
            )
            diag.append("尝试 ").append(attempt).append(": ").append(lastList).append("\n")
            // 输出必须非空（shell 真的执行了），且不含 k7hide，且没有权限错误
            if (lastList.isNotBlank() &&
                !lastList.contains("k7hide") &&
                !lastList.contains("Permission denied") &&
                !lastList.contains("No such")) {
                removed = true
                break
            }
            Thread.sleep(300)
        }
        val suCheck = exec("id 2>&1")
        diag.append("id: ").append(suCheck).append("\n")

        // 写 web-hash
        exec(
            "mkdir -p " + q(HIDE_DATA_NEW) + " 2>/dev/null; " +
            "printf '%s' " + q(hash) + " > " + q(HIDE_DATA_NEW + "/web-hash") +
            " 2>/dev/null; " +
            "chmod 0600 " + q(HIDE_DATA_NEW + "/web-hash") + " 2>/dev/null"
        )

        // 诊断只写到 /data/adb，不写内部存储；清理成功时不落盘
        if (!removed) {
            val report = "时间: " + System.currentTimeMillis() + "\n" +
                "删除成功: " + removed + "\n" +
                "权限检查: " + suCheck.trim() + "\n\n" +
                diag.toString()
            exec(
                "mkdir -p " + q(HIDE_DATA_NEW) + " 2>/dev/null; " +
                    "printf '%s' " + q(report) + " > " + q(HIDE_DATA_NEW + "/diag.txt") + " 2>/dev/null; " +
                    "chmod 0600 " + q(HIDE_DATA_NEW + "/diag.txt") + " 2>/dev/null"
            )
        }

        if (removed) {
            "网页卡密已绑定，重复模块已清理"
        } else {
            "网页卡密已绑定，但重复模块没删掉"
        }
    }

    /** 隐身模块是否已装。 */
    fun isHideModuleInstalled(): Boolean = runCatching {
        hideModDir().isNotBlank()
    }.getOrDefault(false)

    /** 当前是否处于隐身状态。 */
    fun isHidden(): Boolean = runCatching {
        val dir = hideDataDir()
        if (dir.isBlank()) return@runCatching false
        exec("head -1 " + q(dir + "/state") + " 2>/dev/null").trim() == "hidden"
    }.getOrDefault(false)

    /**
     * 这条设备专属的网页地址，形如 /xh-3f7a9c21。
     *
     * 脚本把地址写在数据目录的 web-path 里，二进制自己也有一份
     * web-url（格式是完整 URL），两个都试。
     */
    fun hideWebPath(): String = runCatching {
        val dir = hideDataDir()
        if (dir.isBlank()) return@runCatching ""

        // 脚本写的：纯路径
        val p = exec("head -1 " + q(dir + "/web-path") + " 2>/dev/null").trim()
        if (p.startsWith("/")) return@runCatching p

        // 二进制写的：完整 URL，抽出路径部分
        val u = exec("head -1 " + q(dir + "/web-url") + " 2>/dev/null").trim()
        if (u.contains("://")) {
            val idx = u.indexOf("/", u.indexOf("://") + 3)
            if (idx > 0) return@runCatching u.substring(idx)
        }
        ""
    }.getOrDefault("")

    /** 完整网址，给用户复制用。 */
    fun hideWebUrl(port: Int = 18472): String = runCatching {
        val path = hideWebPath()
        if (path.isBlank()) return@runCatching ""
        "http://127.0.0.1:" + port + path
    }.getOrDefault("")

    /** 开启隐身。 */
    fun enableHide(): Result<String> = runCatching {
        val dir = hideModDir()
        if (dir.isBlank()) {
            return@runCatching "隐身模块未安装"
        }
        val out = exec("sh " + q(dir + "/action.sh") + " on 2>&1")
        if (isHidden()) {
            "隐身已开启\n" + out
        } else {
            "隐身开启失败：\n" + out
        }
    }

    /**
     * 解除隐身。
     *
     * 注意：模块自己会做 umount，但内核缓存了路径，管理器要等重启
     * 才会重新认出来。所以这里只负责摘挂载，不打重启。
     */
    fun disableHide(): Result<String> = runCatching {
        val dir = hideModDir()
        if (dir.isBlank()) {
            return@runCatching "隐身模块未安装"
        }
        val out = exec("sh " + q(dir + "/action.sh") + " off 2>&1")
        "已解除挂载。\n内核有路径缓存，管理器需重启一次才会重新认出来。\n\n" + out
    }

    /** 一键解除并重启。 */
    fun disableHideAndReboot(): Result<String> = runCatching {
        val dir = hideModDir()
        if (dir.isBlank()) {
            return@runCatching "隐身模块未安装"
        }
        exec("sh " + q(dir + "/action.sh") + " off 2>&1")
        exec("(sleep 2; su -c reboot) >/dev/null 2>&1 &")
        "已解除挂载，2 秒后重启"
    }

    /** 重置专属网页地址：删掉旧文件，下个动作会重新生成。 */
    fun resetHideWebPath(): Result<String> = runCatching {
        val dir = hideModDir()
        val data = hideDataDir()
        if (dir.isBlank() || data.isBlank()) {
            return@runCatching "隐身模块未安装"
        }
        exec("rm -f " + q(data + "/web-path") + " 2>/dev/null")
        // 让 serve 用新路径重启
        exec("pkill -f 'bin/7khide serve' 2>/dev/null; sleep 1")
        exec("sh " + q(dir + "/action.sh") + " on 2>&1")
        val p = hideWebPath()
        if (p.isBlank()) "地址重置失败，请重装模块" else "新地址：" + p
    }

    fun readLog(): String = runCatching {
        exec("tail -n 40 " + q(LOG_PATH) + " 2>/dev/null")
    }.getOrDefault("")

    fun apkPath(): String = APK_PATH

    /** 手动安装检测：装回面具后恢复显示并清数据。 */
    fun onManualInstall(context: Context): Result<String> = runCatching {
        val pkg = context.packageName
        exec("su -c 'pm clear $pkg' </dev/null 2>&1")
    }

    private fun ensureAsset(context: Context, asset: String, target: String, executable: Boolean) {
        val stage = File(context.cacheDir, "xh_stealth_stage").apply {
            deleteRecursively()
            mkdirs()
        }
        val local = File(stage, asset.substringAfterLast('/'))

        // 必须转成 LF，Android 的 sh 不认 \r
        val text = context.assets.open(asset)
            .bufferedReader()
            .use { it.readText() }
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        local.writeText(text)

        val command = buildString {
            append("mkdir -p ").append(q(ADB_DIR)).append(" 2>/dev/null; ")
            append("cp -f ").append(q(local.absolutePath)).append(' ')
            append(q(target)).append(" 2>/dev/null; ")
            if (executable) append("chmod 0755 ").append(q(target)).append(" 2>/dev/null")
        }
        exec(command)
        stage.deleteRecursively()
    }

    /**
     * 执行一条 root shell 命令，返回合并后的输出。
     *
     * 🔴 这里**吞掉所有异常**，失败返回空串，绝不向外抛。
     *
     * 理由：这个方法有三十多个调用点，全都是「跑命令、看输出里有没有
     * 某个关键字」这种模式。底层是 root shell，拿不到 su、命令超时、
     * SELinux 拒绝，任何一种都会抛异常。
     *
     * 以前不捕获，异常会沿调用栈冒到 Compose 的重组里，表现为闪退。
     * 修过三次都是同一个根因：某一处新加的调用忘了包 runCatching。
     *
     * 改成内捕获之后，调用方的判断逻辑天然安全：
     *   out.contains("YES")        空串 → false
     *   out.trim() == "running"    空串 → false
     *   out.toLongOrNull() ?: 0L   空串 → null → 0L
     *
     * 需要区分「命令失败」和「命令成功但没有输出」的地方，
     * 用 execResult() 拿 Result，不要用这个。
     */
    private fun exec(command: String): String = runCatching {
        val out = ArrayList<String>()
        val err = ArrayList<String>()
        getRootShell().newJob().add(command).to(out, err).exec()
        (out + err).joinToString("\n").trim()
    }.getOrDefault("")

    /**
     * 和 exec() 一样，但保留失败信息。
     *
     * 给那些「必须知道成没成功」的场景用，比如写配置之后要确认真的落盘了。
     */
    private fun execResult(command: String): Result<String> = runCatching {
        val out = ArrayList<String>()
        val err = ArrayList<String>()
        getRootShell().newJob().add(command).to(out, err).exec()
        (out + err).joinToString("\n").trim()
    }

    private fun q(value: String): String = "'" + value.replace("'", "'\\''") + "'"
}

data class StealthConfig(
    val target: String = "",
    val key: String = "voldown",
    val mode: String = "long",
    val count: Int = 3,
    val longMs: Int = 1500,
    /** 通讯录许可：通讯录里必须存在这个名字才会装回面具，留空表示不校验。 */
    val contact: String = "",
)
