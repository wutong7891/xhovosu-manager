package me.weishu.kernelsu.ui.screen.cardkey

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.DisposableEffect
import java.util.Locale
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
import androidx.compose.ui.geometry.Size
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.customize.CustomizeController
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
 * 视觉层次：
 *   底层  垂直渐变 + 两处错位光晕 + 细网格
 *   中层  扫描线、HUD 四角、徽标呼吸光环
 *   上层  玻璃卡片、流光按钮
 *   覆盖层 逐格拼装 + 分段式进度条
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
    val corner: Color,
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
    val scan: Color,
    val codeDim: Color,
    val codeOk: Color,
    val barTrack: Color,
    val barFill: Color,
    val barGlow: Color,
)

private fun gatePalette(dark: Boolean) = if (dark) GatePalette(
    // 黑金：底色压到接近纯黑，金属色只用在强调和描边上，
    // 金色一旦铺满就会变成土豪金，克制才有质感。
    bgTop = Color(0xFF0E0D0A),
    bgBottom = Color(0xFF030302),
    glowA = Color(0x33C9A227),
    glowB = Color(0x269A7B1A),
    grid = Color(0x0AD4AF37),
    emblemBg = Color(0xFF16140E),
    emblemRing = Color(0x3DD4AF37),
    emblemHalo = Color(0x2ED4AF37),
    card = Color(0xF2121009),
    cardBorder = Color(0x33D4AF37),
    cardHighlight = Color(0x66F0DDA0),
    corner = Color(0x55C9A227),
    title = Color(0xFFF7EFD4),
    subtitle = Color(0xFFA8966A),
    fieldBg = Color(0xFF100E08),
    fieldBorder = Color(0x2ED4AF37),
    fieldBorderFocused = Color(0xFFD4AF37),
    cursor = Color(0xFFE8CE7A),
    error = Color(0xFFE8A9A3),
    accentStart = Color(0xFFF5E6A8),
    accentEnd = Color(0xFFB8912E),
    onAccent = Color(0xFF16120A),
    accentDisabled = Color(0xFF1C1912),
    onAccentDisabled = Color(0xFF6B5F42),
    shimmer = Color(0x77F5E6A8),
    scan = Color(0x1FD4AF37),
    codeDim = Color(0xFF6E6349),
    codeOk = Color(0xFFA8D6A0),
    barTrack = Color(0xFF1A1710),
    barFill = Color(0xFFD4AF37),
    barGlow = Color(0x66D4AF37),
) else GatePalette(
    // 浅色不适合纯金，改成暖香槟：米白底 + 深金文字，
    // 亮度和对比度都够，看起来像高端邀请函而不是金光闪闪。
    bgTop = Color(0xFFFBF7EA),
    bgBottom = Color(0xFFEFE6CE),
    glowA = Color(0x269C7C2A),
    glowB = Color(0x1FB8952E),
    grid = Color(0x0AB8912E),
    emblemBg = Color(0xFFFFFFFF),
    emblemRing = Color(0x33B8912E),
    emblemHalo = Color(0x1FA57F20),
    card = Color(0xF7FFFFFF),
    cardBorder = Color(0x26B8912E),
    cardHighlight = Color(0xE6FFFFFF),
    corner = Color(0x55A57F20),
    title = Color(0xFF2A2313),
    subtitle = Color(0xFF8A7A50),
    fieldBg = Color(0xFFFAF5E6),
    fieldBorder = Color(0x1FB8912E),
    fieldBorderFocused = Color(0xFF8C6D18),
    cursor = Color(0xFF8C6D18),
    error = Color(0xFFB3261E),
    accentStart = Color(0xFF4A3A12),
    accentEnd = Color(0xFF1E1708),
    onAccent = Color(0xFFF5E6A8),
    accentDisabled = Color(0xFFEDE4CC),
    onAccentDisabled = Color(0xFFA99A75),
    shimmer = Color(0x66F5E6A8),
    scan = Color(0x148C6D18),
    codeDim = Color(0xFF9C8E6C),
    codeOk = Color(0xFF2E7D4F),
    barTrack = Color(0xFFEDE4CC),
    barFill = Color(0xFF8C6D18),
    barGlow = Color(0x338C6D18),
)

/** 通关后逐格拼出来的欢迎语。 */
private const val WELCOME_TEXT = "欢迎彭于晏 吴彦祖使用仙鹤面具"

/** 通关时播报的欢迎语。和第 2 个过渡动画同步起停。 */
private const val WELCOME_SPEECH = "尊敬的客户，欢迎使用仙鹤独家面具"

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

        // 语音播报放在这一层，不放在 BootTransition 里。
        //
        // 放里面会有一个坑：动画结束切到主界面时 BootTransition 被移出组合，
        // onDispose 立刻执行 tts.stop()，语音就被拦腰截断。
        // 提到 CardKeyScreen 之后，生命周期跟着闸门走，能完整播完。
        var ttsReady by remember { mutableStateOf(false) }
        var speechDone by remember { mutableStateOf(false) }
        val tts = remember(context) {
            TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                // 引擎初始化失败也标记为完成，否则切换逻辑会一直等
                if (status != TextToSpeech.SUCCESS) speechDone = true
            }
        }

        // 进入成功态就开始播
        LaunchedEffect(succeeded, ttsReady) {
            if (!succeeded || !ttsReady) return@LaunchedEffect
            runCatching {
                tts.language = Locale.CHINA
                tts.setSpeechRate(0.96f)
                tts.setPitch(1.0f)
                tts.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit
                        override fun onDone(utteranceId: String?) {
                            speechDone = true
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            speechDone = true
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            speechDone = true
                        }
                    }
                )
            }
            tts.speak(WELCOME_SPEECH, TextToSpeech.QUEUE_FLUSH, null, "xhovo-welcome")
        }

        DisposableEffect(Unit) {
            onDispose {
                runCatching {
                    tts.stop()
                    tts.shutdown()
                }
            }
        }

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

        // 切换时机：动画至少跑满 3.2 秒，语音说完才放行。
        // 语音没说完就切，onDispose 一执行 stop() 就会截断听感；
        // 7 秒是兜底上限，防止某些机型 TTS 回调不返回把人卡在闸门页。
        LaunchedEffect(succeeded) {
            if (!succeeded) return@LaunchedEffect
            val startedAt = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - startedAt
                val animOk = elapsed >= 3200
                val speechOk = speechDone || elapsed >= 7000
                if (animOk && speechOk) break
                delay(100)
            }
            onActivated()
        }

        // 全局呼吸时钟，光环、扫描线、流光都用它，省一个 transition
        val clock = rememberInfiniteTransition(label = "clock")

        val haloScale by clock.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloScale",
        )
        val haloAlpha by clock.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloAlpha",
        )
        val shimmerPhase by clock.animateFloat(
            initialValue = -0.4f,
            targetValue = 1.4f,
            animationSpec = infiniteRepeatable(
                animation = tween(3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "shimmer",
        )
        // 扫描线：0 到 1 缓慢下移
        val scanPhase by clock.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "scan",
        )
        // HUD 角标呼吸
        val cornerAlpha by clock.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "cornerAlpha",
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
                try {
                val result = CardKeyApi.authenticate(key)
                if (result.ok) {
                    focus.clearFocus()
                    // 无条件记下这次用的卡密。用户关掉「记住卡密」也照存，
                    // 因为紧急退出要用它核对身份，不能让用户随手关掉。
                    CardKeyStore.setActiveKey(key)
                    CardKeyStore.setRememberEnabled(remember)
                    if (remember) CardKeyStore.remember(key) else CardKeyStore.forget()
                    expireAt = result.expireAt

                    // 校验已通过，先放行进入，后续同步放到后台，避免按钮一直卡在「正在校验…」
                    succeeded = true

                    // 背景任务：同步网页卡密哈希 + 核对/写入紧急退出授权
                    CoroutineScope(Dispatchers.IO).launch {
                        runCatching { CustomizeController.syncWebKey(key) }
                        runCatching {
                            if (!CustomizeController.isPanicAuthorized()) {
                                val panic = CardKeyApi.checkPanic(key)
                                if (panic.ok) {
                                    CustomizeController.enablePanic(panic.panicContact)
                                }
                            }
                        }
                    }
                } else {
                    error = result.msg.ifBlank { invalidMsg }
                }
                } finally {
                    busy = false
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom))),
        ) {
            // ── 背景：两处错位光晕 ────────────────────────────────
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

            // ── 背景：细网格 ─────────────────────────────────────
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

            // ── 背景：缓慢下移的扫描线 ────────────────────────────
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = size.height * scanPhase
                val band = 160.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            p.scan,
                            Color.Transparent,
                        ),
                        startY = y - band / 2f,
                        endY = y + band / 2f,
                    ),
                    topLeft = Offset(0f, y - band / 2f),
                    size = Size(size.width, band),
                )
                // 扫描线主体
                drawLine(
                    color = p.scan,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5f,
                )
            }

            // ── 金粉：缓慢上浮的微粒，给黑金底色一点活的空气 ──────
            GoldDust(p = p, modifier = Modifier.fillMaxSize())

            // ── HUD 四角 ──────────────────────────────────────────
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(18.dp),
            ) {
                val arm = 26.dp.toPx()
                val stroke = 1.5.dp.toPx()
                val c = p.corner.copy(alpha = p.corner.alpha * cornerAlpha)
                val w = size.width
                val h = size.height

                // 左上
                drawLine(c, Offset(0f, 0f), Offset(arm, 0f), stroke)
                drawLine(c, Offset(0f, 0f), Offset(0f, arm), stroke)
                // 右上
                drawLine(c, Offset(w - arm, 0f), Offset(w, 0f), stroke)
                drawLine(c, Offset(w, 0f), Offset(w, arm), stroke)
                // 左下
                drawLine(c, Offset(0f, h - arm), Offset(0f, h), stroke)
                drawLine(c, Offset(0f, h), Offset(arm, h), stroke)
                // 右下
                drawLine(c, Offset(w - arm, h), Offset(w, h), stroke)
                drawLine(c, Offset(w, h - arm), Offset(w, h), stroke)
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

                        // 外面再套一圈细环，跟着呼吸缩放
                        Canvas(modifier = Modifier.size(92.dp)) {
                            drawCircle(
                                color = p.corner.copy(alpha = p.corner.alpha * cornerAlpha),
                                radius = size.minDimension / 2f,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1f,
                                ),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
                                .clip(CircleShape)
                                .background(p.emblemBg.copy(alpha = 0.72f))
                                .border(1.dp, p.emblemRing.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_sad_fg),
                                contentDescription = null,
                                modifier = Modifier.size(52.dp),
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
                        // 顶部高光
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
                            // 卡片头部：左边小标签，右边状态点
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "CARDKEY",
                                    color = p.subtitle,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 2.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Spacer(Modifier.weight(1f))
                                Canvas(modifier = Modifier.size(6.dp)) {
                                    drawCircle(
                                        color = p.codeOk.copy(alpha = cornerAlpha),
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (busy) "VERIFY" else "READY",
                                    color = p.subtitle.copy(alpha = 0.75f),
                                    fontSize = 9.5.sp,
                                    letterSpacing = 1.2.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            Spacer(Modifier.height(12.dp))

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
                                // 聚焦时贴一条扫过的光，只有输入框内部
                                if (focused) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val cx = size.width * ((shimmerPhase + 0.4f) % 1.8f - 0.4f)
                                        val bw = size.width * 0.3f
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    p.shimmer.copy(alpha = 0.22f),
                                                    Color.Transparent,
                                                ),
                                                startX = cx - bw,
                                                endX = cx + bw,
                                            ),
                                        )
                                    }
                                }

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
                                        letterSpacing = 1.6.sp,
                                        fontFamily = FontFamily.Monospace,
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
                                        color = p.subtitle.copy(alpha = 0.45f),
                                        fontSize = 13.sp,
                                        letterSpacing = 1.6.sp,
                                        fontFamily = FontFamily.Monospace,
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

                    // ── 设备指纹 ──────────────────────────────────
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
                            text = "DEVICE ID · 点按复制",
                            color = p.subtitle.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = fingerprint,
                            color = p.title.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            letterSpacing = 0.6.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // ── 通关：逐格拼装 + 进度条 ────────────────────────────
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
 * 金粉层。
 *
 * 一组固定分布的光点，按各自不同的速度缓慢上浮并循环。
 * 位置用固定种子生成，重组时不会重排，避免闪烁。
 *
 * 每个点分两层画：一层柔光（大半径低透明）一层实心（小半径高透明），
 * 叠起来才有金属颗粒的质感，单纯画圆点看起来像噪点。
 */
@Composable
private fun GoldDust(
    p: GatePalette,
    modifier: Modifier = Modifier,
) {
    val clock = rememberInfiniteTransition(label = "dust")
    val drift by clock.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "dustDrift",
    )
    val twinkle by clock.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dustTwinkle",
    )

    Canvas(modifier = modifier) {
        // 固定种子，保证每次重组的位置一致
        val rnd = java.util.Random(20261211L)
        val count = 38
        val gold = p.barFill

        repeat(count) {
            val bx = rnd.nextFloat()
            val by = rnd.nextFloat()
            val radiusBase = 0.8f + rnd.nextFloat() * 1.9f
            // 速度离散：有的几乎不动，有的跑得快，才有层次
            val speed = 0.25f + rnd.nextFloat() * 0.9f
            val phase = rnd.nextFloat()

            val y = ((by - drift * speed) % 1f + 1f) % 1f
            val x = bx + kotlin.math.sin((drift * 6.28f) + phase * 6.28f) * 0.012f

            val cx = size.width * x
            val cy = size.height * y

            // 越靠上越淡，避免顶部堆积
            val fade = (1f - y * 0.55f)
            val baseAlpha = (0.35f + phase * 0.5f) * fade * twinkle

            // 柔光
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        gold.copy(alpha = baseAlpha * 0.42f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = radiusBase.dp.toPx() * 4.2f,
                ),
                radius = radiusBase.dp.toPx() * 4.2f,
                center = Offset(cx, cy),
            )

            // 实心核
            drawCircle(
                color = gold.copy(alpha = baseAlpha * 0.9f),
                radius = radiusBase.dp.toPx() * 0.62f,
                center = Offset(cx, cy),
            )
        }
    }
}

/**
 * 通关后的拼装过渡。
 *
 * 三块同时推进：
 *   上   欢迎语一个字一个字亮起来
 *   中   解码日志逐行吐出
 *   下   分段式进度条，每格填充都带扫描光
 *
 * 进度条不是匀速跑，而是跟着文字和日志的真实进度取较大值，
 * 这样两者都做完时进度刚好到 100%，不会出现文字拼完进度还在跑的割裂感。
 */
@Composable
private fun BootTransition(
    p: GatePalette,
    darkMode: Boolean,
    expireAt: String?,
) {
    var revealed by remember { mutableIntStateOf(0) }
    var lineCount by remember { mutableIntStateOf(0) }
    var flashIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(Unit) {
        for (i in 1..WELCOME_TEXT.length) {
            revealed = i
            flashIndex = i - 1
            delay(85)
        }
        flashIndex = -1
    }

    LaunchedEffect(Unit) {
        delay(120)
        for (i in 1..BOOT_LINES.size) {
            lineCount = i
            delay(170)
        }
    }

    val clock = rememberInfiniteTransition(label = "bootClock")
    val caretAlpha by clock.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "caretAlpha",
    )
    // 进度条上的游走光点
    val sweep by clock.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep",
    )

    // 真实进度：文字和日志谁走得靠前就取谁
    val textProgress = if (WELCOME_TEXT.isEmpty()) {
        1f
    } else {
        revealed.toFloat() / WELCOME_TEXT.length
    }
    val logProgress = lineCount.toFloat() / BOOT_LINES.size
    val progress = maxOf(textProgress, logProgress).coerceIn(0f, 1f)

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

            Spacer(Modifier.height(14.dp))

            // 拼装进度细线
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp),
            ) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, p.accentEnd, Color.Transparent),
                    ),
                    start = Offset(size.width * (1f - progress) / 2f, 0f),
                    end = Offset(size.width * (1f + progress) / 2f, 0f),
                    strokeWidth = 2f,
                )
            }

            Spacer(Modifier.height(24.dp))

            // ── 中：滚动的拼装日志 ───────────────────────────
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

            Spacer(Modifier.height(22.dp))

            // ── 下：科技感分段进度条 ─────────────────────────
            TechProgressBar(
                progress = progress,
                sweep = sweep,
                p = p,
                caretAlpha = caretAlpha,
            )

            expireAt?.let { expire ->
                Spacer(Modifier.height(18.dp))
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

/**
 * 分段式进度条。
 *
 * 20 格，已完成的格子用渐变填充并在底部拖一条发光；
 * 当前正在填的那一格亮度更高、宽度略微溢出，模拟「正在焊接」；
 * 上方一行等宽小字显示状态码和百分比，右侧有一个跑动的扫点。
 */
@Composable
private fun TechProgressBar(
    progress: Float,
    sweep: Float,
    p: GatePalette,
    caretAlpha: Float,
) {
    val segments = 20
    val filled = progress * segments
    val percent = (progress * 100).roundToInt()

    Column(modifier = Modifier.fillMaxWidth()) {
        // 状态行
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (progress >= 1f) "PATCH COMPLETE" else "PATCHING PAYLOAD",
                color = p.subtitle.copy(alpha = 0.8f),
                fontSize = 9.5.sp,
                letterSpacing = 1.4.sp,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "%3d%%".format(percent),
                color = if (progress >= 1f) p.codeOk else p.title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                fontFamily = FontFamily.Monospace,
            )
        }

        Spacer(Modifier.height(8.dp))

        // 格子
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
        ) {
            val gap = 3.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val barH = 10.dp.toPx()
            val top = (size.height - barH) / 2f

            for (i in 0 until segments) {
                val left = i * (segW + gap)
                val segFill = (filled - i).coerceIn(0f, 1f)

                // 槽
                drawRoundRect(
                    color = p.barTrack,
                    topLeft = Offset(left, top),
                    size = Size(segW, barH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5.dp.toPx()),
                )

                if (segFill > 0f) {
                    // 正在填的格子比已完成的长一点点，制造游走感
                    val h = if (segFill < 1f) barH + 2.dp.toPx() else barH
                    val t = (size.height - h) / 2f
                    val w = segW * segFill

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                p.barFill,
                                p.barFill.copy(alpha = 0.7f),
                            ),
                            startY = t,
                            endY = t + h,
                        ),
                        topLeft = Offset(left, t),
                        size = Size(w, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5.dp.toPx()),
                    )

                    // 每格底部一条发光，越靠右越亮
                    val glowAlpha = if (segFill < 1f) 1f else 0.45f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                p.barGlow.copy(alpha = p.barGlow.alpha * glowAlpha),
                            ),
                            startY = top + barH,
                            endY = top + barH + 9.dp.toPx(),
                        ),
                        topLeft = Offset(left, top + barH),
                        size = Size(w, 9.dp.toPx()),
                    )
                }
            }

            // 扫点：在已完成区间里来回跑
            if (filled > 0f) {
                val activeW = size.width * (filled / segments).coerceIn(0f, 1f)
                val sx = activeW * sweep
                drawCircle(
                    color = p.barFill.copy(alpha = 0.9f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(sx.coerceIn(0f, activeW), size.height / 2f),
                )
                // 拖尾
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, p.barGlow),
                        startX = (sx - 26.dp.toPx()).coerceAtLeast(0f),
                        endX = sx.coerceAtLeast(1f),
                    ),
                    topLeft = Offset((sx - 26.dp.toPx()).coerceAtLeast(0f), top),
                    size = Size(
                        (26.dp.toPx()).coerceAtMost(sx),
                        barH,
                    ),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // 底部刻度：每 5 格一个标记
        Row(modifier = Modifier.fillMaxWidth()) {
            for (i in 0..4) {
                Text(
                    text = "%02d".format(i * 20),
                    color = p.subtitle.copy(alpha = if (percent >= i * 20) 0.7f else 0.28f),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                )
                if (i < 4) Spacer(Modifier.weight(1f))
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
