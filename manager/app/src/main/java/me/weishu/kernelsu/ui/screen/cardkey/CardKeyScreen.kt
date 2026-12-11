package me.weishu.kernelsu.ui.screen.cardkey

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R

/**
 * XhovoSU 独家卡密闸门页。
 *
 * 这一页每次冷启动都会出现：「已通过」不落盘，只活在当前 Activity 的存档里。
 * 为了方便，它会把上次通过、且用户勾了「记住卡密」的那张卡密预填进输入框。
 *
 * 配色自带，不依赖外层主题：管理器同时存在 Material 与 Miuix 两套主题，
 * 直接读 MaterialTheme.colorScheme 在 Miuix 模式下会拿到默认亮色。
 *
 * 只用渐变、圆角、阴影和位移动画，不碰 blur backdrop（同节点叠两层 backdrop
 * 会让 hwui 的 RenderNode 自引用递归）。
 *
 * 通过后不是直接打勾，而是走一段「逐格拼装」过渡：主标题一个字一个字亮起来，
 * 下方同步滚动解码日志，拼完才放行进入管理器。
 */
private class GatePalette(
    val bgTop: Color,
    val bgBottom: Color,
    val glowA: Color,
    val glowB: Color,
    val grid: Color,
    val emblemBg: Color,
    val emblemRing: Color,
    val emblemHalo: Color,
    val card: Color,
    val cardBorder: Color,
    val cardHighlight: Color,
    val title: Color,
    val subtitle: Color,
    val fieldBg: Color,
    val fieldBorder: Color,
    val fieldBorderFocused: Color,
    val cursor: Color,
    val error: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val onAccent: Color,
    val accentDisabled: Color,
    val onAccentDisabled: Color,
    val shimmer: Color,
    val codeDim: Color,
    val codeOk: Color,
)

private fun gatePalette(dark: Boolean) = if (dark) GatePalette(
    bgTop = Color(0xFF14141A),
    bgBottom = Color(0xFF06060A),
    glowA = Color(0x2A7C8CB8),
    glowB = Color(0x1F6D5B8A),
    grid = Color(0x0AFFFFFF),
    emblemBg = Color(0xFF1E1E25),
    emblemRing = Color(0x26FFFFFF),
    emblemHalo = Color(0x1FB9C4DA),
    card = Color(0xEE1A1A20),
    cardBorder = Color(0x1FFFFFFF),
    cardHighlight = Color(0x3DFFFFFF),
    title = Color(0xFFF3F4F8),
    subtitle = Color(0xFF9AA0AD),
    fieldBg = Color(0xFF202027),
    fieldBorder = Color(0x1FFFFFFF),
    fieldBorderFocused = Color(0xFFD8DDE8),
    cursor = Color(0xFFD8DDE8),
    error = Color(0xFFF3B9B6),
    accentStart = Color(0xFFEDF1F9),
    accentEnd = Color(0xFFA6B0C7),
    onAccent = Color(0xFF0E1016),
    accentDisabled = Color(0xFF26262D),
    onAccentDisabled = Color(0xFF6A6A76),
    shimmer = Color(0x66FFFFFF),
    codeDim = Color(0xFF5E6472),
    codeOk = Color(0xFF8FD9A8),
) else GatePalette(
    bgTop = Color(0xFFFBFAFC),
    bgBottom = Color(0xFFE7E8EF),
    glowA = Color(0x1F8B7BA8),
    glowB = Color(0x14A88B6B),
    grid = Color(0x08000000),
    emblemBg = Color(0xFFFFFFFF),
    emblemRing = Color(0x14000000),
    emblemHalo = Color(0x14834B6B),
    card = Color(0xF2FFFFFF),
    cardBorder = Color(0x0F000000),
    cardHighlight = Color(0xCCFFFFFF),
    title = Color(0xFF16171B),
    subtitle = Color(0xFF6C717D),
    fieldBg = Color(0xFFF2F3F8),
    fieldBorder = Color(0x14000000),
    fieldBorderFocused = Color(0xFF262932),
    cursor = Color(0xFF262932),
    error = Color(0xFFB3261E),
    accentStart = Color(0xFF31353F),
    accentEnd = Color(0xFF12141A),
    onAccent = Color(0xFFF7F8FB),
    accentDisabled = Color(0xFFE2E4EB),
    onAccentDisabled = Color(0xFFA4A8B4),
    shimmer = Color(0x55FFFFFF),
    codeDim = Color(0xFF9BA0AC),
    codeOk = Color(0xFF2E7D4F),
)

/** 通关后逐格拼出来的欢迎语。 */
private const val WELCOME_TEXT = "欢迎彭于晏 吴彦祖使用仙鹤面具"

/** 通关后下方滚动的解码日志。 */
private val BOOT_LINES = listOf(
    "boot  xhovo.gate.engine",
    "load  signature.pub            ok",
    "verify  cardkey.seal           ok",
    "unseal  payload.bin            ok",
    "bind  device.fingerprint       ok",
    "mount  overlay.stage           ok",
    "grant  manager.access          ok",
    "ready.",
)

@Composable
fun CardKeyScreen(
    darkMode: Boolean,
    onActivated: () -> Unit,
) {
    val p = remember(darkMode) { gatePalette(darkMode) }
    MaterialTheme(colorScheme = if (darkMode) darkColorScheme() else lightColorScheme()) {
        val context = LocalContext.current
        val focus = LocalFocusManager.current
        var input by rememberSaveable { mutableStateOf(CardKeyStore.rememberedKey().orEmpty()) }
        var remember by rememberSaveable { mutableStateOf(CardKeyStore.isRememberEnabled()) }
        var error by rememberSaveable { mutableStateOf<String?>(null) }
        var succeeded by rememberSaveable { mutableStateOf(false) }
        var focused by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var expireAt by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()

        val emptyMsg = "请输入 XhovoSU 卡密"
        val invalidMsg = "卡密无效"
        val fingerprint = remember { CardKeyApi.deviceFingerprint }

        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            enter.animateTo(1f, tween(durationMillis = 560, easing = FastOutSlowInEasing))
        }

        val shake = remember { Animatable(0f) }
        LaunchedEffect(error) {
            if (error != null) {
                shake.snapTo(0f)
                shake.animateTo(
                    0f,
                    keyframes {
                        durationMillis = 340
                        0f at 0
                        -11f at 60
                        11f at 130
                        -7f at 200
                        4f at 270
                        0f at 340
                    },
                )
            }
        }

        // 通关动画结束后才放行。给逐格拼装留够时间。
        LaunchedEffect(succeeded) {
            if (succeeded) {
                delay(2600)
                onActivated()
            }
        }

        // 徽标光环的呼吸节奏
        val breath = rememberInfiniteTransition(label = "breath")
        val haloScale by breath.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloScale",
        )
        val haloAlpha by breath.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloAlpha",
        )

        // 按钮流光：用一个 0→1 的循环进度扫一条高光
        val shimmerPhase by breath.animateFloat(
            initialValue = -0.4f,
            targetValue = 1.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "shimmer",
        )

        fun submit() {
            val key = input.trim()
            if (key.isEmpty()) {
                error = emptyMsg
                return
            }
            if (busy) return
            busy = true
            error = null
            scope.launch {
                val result = CardKeyApi.authenticate(key)
                busy = false
                if (result.ok) {
                    focus.clearFocus()
                    CardKeyStore.setRememberEnabled(remember)
                    if (remember) CardKeyStore.remember(key) else CardKeyStore.forget()
                    expireAt = result.expireAt
                    succeeded = true
                } else {
                    error = result.msg.ifBlank { invalidMsg }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom))),
        ) {
            // ── 中层：两处错位光晕，拉开纵深 ──────────────────────
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(p.glowA, Color.Transparent),
                            center = Offset(0.18f, 0.12f),
                            radius = 900f,
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(p.glowB, Color.Transparent),
                            center = Offset(0.92f, 0.88f),
                            radius = 760f,
                        ),
                    ),
            )

            // 细网格，很淡，只是让背景不那么平
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 56.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = p.grid,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f,
                    )
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = p.grid,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                    )
                    y += step
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = enter.value
                            translationY = (1f - enter.value) * 44f
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // ── 徽标 + 呼吸光环 ────────────────────────────
                    Box(contentAlignment = Alignment.Center) {
                        Canvas(
                            modifier = Modifier
                                .size(150.dp)
                                .graphicsLayer {
                                    scaleX = haloScale
                                    scaleY = haloScale
                                    alpha = haloAlpha
                                },
                        ) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(p.emblemHalo, Color.Transparent),
                                ),
                                radius = size.minDimension / 2f,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .shadow(elevation = 20.dp, shape = CircleShape, clip = false)
                                .clip(CircleShape)
                                .background(p.emblemBg)
                                .border(1.dp, p.emblemRing, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_sad_fg),
                                contentDescription = null,
                                modifier = Modifier.size(76.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = stringResource(R.string.app_name),
                        color = p.title,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 3.2.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "独家卡密系统 · 联网校验",
                        color = p.subtitle,
                        fontSize = 13.sp,
                        letterSpacing = 0.4.sp,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(26.dp))

                    // ── 玻璃卡片 ──────────────────────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 24.dp,
                                shape = RoundedCornerShape(28.dp),
                                clip = false,
                            )
                            .clip(RoundedCornerShape(28.dp))
                            .background(p.card)
                            .border(1.dp, p.cardBorder, RoundedCornerShape(28.dp)),
                    ) {
                        // 顶部一道很细的高光，模拟玻璃上沿
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            p.cardHighlight,
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )

                        Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
                            Text(
                                text = "卡密",
                                color = p.subtitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.6.sp,
                            )
                            Spacer(Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(shake.value.roundToInt(), 0) }
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(p.fieldBg)
                                    .border(
                                        width = if (focused) 1.5.dp else 1.dp,
                                        color = when {
                                            error != null -> p.error
                                            focused -> p.fieldBorderFocused
                                            else -> p.fieldBorder
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicTextField(
                                    value = input,
                                    onValueChange = { raw ->
                                        input = raw.uppercase().take(20)
                                        error = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { focused = it.isFocused }
                                        .padding(horizontal = 16.dp),
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = p.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 1.sp,
                                        textAlign = TextAlign.Center,
                                    ),
                                    cursorBrush = SolidColor(p.cursor),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submit() }),
                                )
                                if (input.isEmpty()) {
                                    Text(
                                        text = "XXXX-XXXX-XXXX-XX",
                                        color = p.subtitle.copy(alpha = 0.55f),
                                        fontSize = 13.sp,
                                        letterSpacing = 1.sp,
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = error != null,
                                enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                                exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
                            ) {
                                Text(
                                    text = error.orEmpty(),
                                    color = p.error,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            RememberToggle(
                                checked = remember,
                                onCheckedChange = { remember = it },
                                label = "记住这张卡密",
                                p = p,
                            )

                            Spacer(Modifier.height(12.dp))

                            val enabled = input.isNotBlank() && !succeeded && !busy
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            val pressScale by animateFloatAsState(
                                targetValue = if (pressed) 0.975f else 1f,
                                animationSpec = tween(120),
                                label = "pressScale",
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .graphicsLayer {
                                        scaleX = pressScale
                                        scaleY = pressScale
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (enabled) {
                                            Brush.linearGradient(
                                                listOf(p.accentStart, p.accentEnd),
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                listOf(p.accentDisabled, p.accentDisabled),
                                            )
                                        },
                                    )
                                    .clickable(
                                        enabled = enabled,
                                        interactionSource = interaction,
                                        indication = null,
                                    ) { submit() },
                                contentAlignment = Alignment.Center,
                            ) {
                                // 流光：一条倾斜高光从左侧扫到右侧
                                if (enabled && !busy) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val bandW = size.width * 0.34f
                                        val cx = size.width * shimmerPhase
                                        drawRect(
                                            brush = Brush.linearGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    p.shimmer,
                                                    Color.Transparent,
                                                ),
                                                start = Offset(cx - bandW, 0f),
                                                end = Offset(cx + bandW, size.height),
                                            ),
                                        )
                                    }
                                }

                                if (busy) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = p.onAccentDisabled,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "正在校验…",
                                            color = p.onAccentDisabled,
                                            fontSize = 15.sp,
                                            letterSpacing = 1.4.sp,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "校验并进入",
                                        color = if (enabled) p.onAccent else p.onAccentDisabled,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.4.sp,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // ── 设备指纹：绑定卡要把它发给管理员 ──────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                context.getSystemService(ClipboardManager::class.java)
                                    .setPrimaryClip(
                                        ClipData.newPlainText(
                                            "XhovoSU device fingerprint",
                                            fingerprint,
                                        ),
                                    )
                                Toast.makeText(context, "设备指纹已复制", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "设备指纹（点按复制）",
                            color = p.subtitle.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = fingerprint,
                            color = p.title.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            letterSpacing = 0.4.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // ── 通关：逐格拼装过渡 ────────────────────────────────
            AnimatedVisibility(
                visible = succeeded,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.fillMaxSize(),
            ) {
                BootTransition(
                    p = p,
                    darkMode = darkMode,
                    expireAt = expireAt,
                )
            }
        }
    }
}

/**
 * 通关后的拼装过渡。
 *
 * 两层同时推进：
 *   上面  欢迎语一个字一个字亮起来，刚出现的那个字先闪一下高亮再落到常规色
 *   下面  解码日志逐行吐出，行尾的 ok 单独染色
 *
 * 总时长约 2.2 秒，之后 CardKeyScreen 的 delay 到点，放行进入管理器。
 */
@Composable
private fun BootTransition(
    p: GatePalette,
    darkMode: Boolean,
    expireAt: String?,
) {
    // 已亮起的字数
    var revealed by remember { mutableIntStateOf(0) }
    // 已吐出的日志行数
    var lineCount by remember { mutableIntStateOf(0) }
    // 刚亮起的那一格，用来闪高亮
    var flashIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(Unit) {
        // 欢迎语：每 85 毫秒出一个字
        for (i in 1..WELCOME_TEXT.length) {
            revealed = i
            flashIndex = i - 1
            delay(85)
        }
        flashIndex = -1
    }

    LaunchedEffect(Unit) {
        // 日志：每 170 毫秒一行，比文字稍慢，看起来像在跟着拼装做校验
        delay(120)
        for (i in 1..BOOT_LINES.size) {
            lineCount = i
            delay(170)
        }
    }

    // 光标闪烁
    val breath = rememberInfiniteTransition(label = "bootBreath")
    val caretAlpha by breath.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "caretAlpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgTop.copy(alpha = if (darkMode) 0.94f else 0.96f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ── 上：逐格拼出的欢迎语 ─────────────────────────
            val shown = WELCOME_TEXT.take(revealed)
            val rest = WELCOME_TEXT.drop(revealed)

            val styled = buildAnnotatedString {
                shown.forEachIndexed { idx, ch ->
                    val isNew = idx == flashIndex
                    withStyle(
                        SpanStyle(
                            color = if (isNew) p.accentEnd else p.title,
                            fontWeight = if (isNew) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                    ) {
                        append(ch)
                    }
                }
                // 未出现的部分占位但透明，避免整行字数变化导致抖动
                if (rest.isNotEmpty()) {
                    withStyle(SpanStyle(color = Color.Transparent)) {
                        append(rest)
                    }
                }
            }

            Text(
                text = styled,
                fontSize = 20.sp,
                lineHeight = 32.sp,
                letterSpacing = 1.2.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            // 拼装完成后加一条细线，作为「拼完」的视觉落点
            Spacer(Modifier.height(14.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp),
            ) {
                val progress = if (WELCOME_TEXT.isEmpty()) {
                    1f
                } else {
                    revealed.toFloat() / WELCOME_TEXT.length
                }
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, p.accentEnd, Color.Transparent),
                    ),
                    start = Offset(size.width * (1f - progress) / 2f, 0f),
                    end = Offset(size.width * (1f + progress) / 2f, 0f),
                    strokeWidth = 2f,
                )
            }

            Spacer(Modifier.height(26.dp))

            // ── 下：滚动的拼装日志 ───────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.fieldBg.copy(alpha = 0.72f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                BOOT_LINES.take(lineCount).forEachIndexed { idx, line ->
                    val isLast = idx == lineCount - 1
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = line,
                            color = p.codeDim,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.2.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (isLast && caretAlpha > 0.5f) {
                            Text(
                                text = "_",
                                color = p.codeOk,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }

            expireAt?.let { expire ->
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "有效期至 $expire",
                    color = p.subtitle,
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 「记住卡密」开关：自绘的小胶囊，配色跟着本页走。 */
@Composable
private fun RememberToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    p: GatePalette,
) {
    val knob by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(180),
        label = "knob",
    )
    val track by animateColorAsState(
        targetValue = if (checked) p.accentEnd else p.fieldBorder,
        animationSpec = tween(180),
        label = "track",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = p.subtitle,
            fontSize = 12.sp,
            letterSpacing = 0.6.sp,
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 24.dp)
                .clip(CircleShape)
                .background(track),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 2.dp)
                    .offset(x = (knob * 18f).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) p.bgTop else p.subtitle.copy(alpha = 0.75f)),
            )
        }
    }
}

/**
 * 把管理器内容整块挡在卡密后面。
 *
 * 每次冷启动都要过这道门：只用 rememberSaveable（Activity 存档），不往磁盘写任何
 * 「已通过」标记，所以重启一定回到验证页；旋转屏幕之类的重建不会重复拦人。
 *
 * 未通过时 content 根本不进入组合，管理器那套 ViewModel / NavDisplay 都不会被创建，
 * 也就没有「绕过某个页面直接进主页」的路径。
 *
 * onContentReady 两条分支都要调 —— 它负责收起启动图，只在管理器分支里调会让卡密页
 * 一直被启动图盖着。
 */
@Composable
fun CardKeyGate(
    darkMode: Boolean,
    onContentReady: () -> Unit,
    content: @Composable () -> Unit,
) {
    var passed by rememberSaveable { mutableStateOf(false) }

    SideEffect { onContentReady() }

    if (passed) {
        content()
    } else {
        CardKeyScreen(darkMode = darkMode, onActivated = { passed = true })
    }
}
