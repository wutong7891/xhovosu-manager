package me.weishu.kernelsu.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

/**
 * XhovoSU 统一外观组件。
 *
 * 这一套只依赖 MaterialTheme 的 colorScheme，不写死颜色，
 * 所以在动态取色、暗色、AMOLED 下都能自适应。
 *
 * 三个原则：
 *   1. 卡片带一道顶部高光，模拟薄玻璃的上沿，比纯色块有质感
 *   2. 按钮按下去有轻微缩放，给出物理反馈
 *   3. 开关是自绘胶囊，和卡片同一套圆角语言
 */

/** 是否暗色。用 surface 的亮度判断，避免各处重复写 isSystemInDarkTheme。 */
@Composable
private fun isDarkScheme(): Boolean {
    val s = MaterialTheme.colorScheme.surface
    // 亮度低于 0.5 认为是暗色
    return (0.299f * s.red + 0.587f * s.green + 0.114f * s.blue) < 0.5f
}

/**
 * 带高光的卡片。
 *
 * 相比直接 Card，多做了两件事：
 *   - 顶部 1dp 的水平高光，从透明到半白再回透明
 *   - 一圈极淡的描边，把卡片从背景里「托」起来
 */
@Composable
fun XhovoCard(
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(18.dp),
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val dark = isDarkScheme()
    val highlight = if (dark) Color(0x33FFFFFF) else Color(0xCCFFFFFF)
    val borderColor = if (dark) Color(0x1FFFFFFF) else Color(0x14000000)

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(110),
        label = "cardPress",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayerScale(scale)
            .shadow(elevation = 10.dp, shape = shape, clip = false)
            .clip(shape)
            .background(cs.surface.copy(alpha = LocalUiOpacity.current))
            .border(1.dp, borderColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
    ) {
        // 顶部高光
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, highlight, Color.Transparent),
                    ),
                ),
        )
        Column(Modifier.padding(contentPadding)) {
            content()
        }
    }
}

/** 按压缩放。直接走 ui.draw.scale，比手写 graphicsLayer 稳。 */
private fun Modifier.graphicsLayerScale(s: Float): Modifier =
    this.then(Modifier.scale(s))

/**
 * 主按钮。
 *
 * 渐变底 + 按压回弹 + 可选的持续流光。
 * 禁用态用低透明度的 surfaceVariant，不会突然变成一块灰。
 */
@Composable
fun XhovoPrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val dark = isDarkScheme()

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = tween(110),
        label = "btnPress",
    )

    val startColor = if (dark) cs.primary.copy(alpha = 0.92f) else cs.primary
    val endColor = if (dark) cs.primaryContainer.copy(alpha = 0.95f) else cs.primary.copy(alpha = 0.86f)
    val fg = if (dark) cs.onPrimary else cs.onPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .graphicsLayerScale(scale)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (enabled) {
                    Brush.linearGradient(listOf(startColor, endColor))
                } else {
                    Brush.linearGradient(
                        listOf(
                            cs.surfaceVariant.copy(alpha = 0.6f),
                            cs.surfaceVariant.copy(alpha = 0.6f),
                        ),
                    )
                },
            )
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 按钮上沿高光
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (enabled) 0.28f else 0.08f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Text(
            text = if (loading) "处理中…" else text,
            color = if (enabled) fg else cs.onSurfaceVariant.copy(alpha = 0.6f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
    }
}

/** 次级按钮：描边风格，没有填充。 */
@Composable
fun XhovoOutlineButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = tween(110),
        label = "outlinePress",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayerScale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceVariant.copy(alpha = if (enabled) 0.5f else 0.25f))
            .border(
                1.dp,
                cs.outlineVariant.copy(alpha = if (enabled) 0.5f else 0.2f),
                RoundedCornerShape(16.dp),
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.6f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
        )
    }
}

/**
 * 开关。
 *
 * 比 Material3 默认的更宽一点，滑块带一层柔和阴影，
 * 关闭态用 outline 而不是灰，看起来更干净。
 */
@Composable
fun XhovoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme

    val knobPos by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(180),
        label = "switchKnob",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) cs.primary else cs.surfaceVariant,
        animationSpec = tween(180),
        label = "switchTrack",
    )

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                1.dp,
                if (checked) Color.Transparent else cs.outlineVariant.copy(alpha = 0.6f),
                CircleShape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 3.dp)
                .offset(x = (knobPos * 20f).dp)
                .size(22.dp)
                .shadow(elevation = 3.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(if (checked) cs.onPrimary else cs.surface),
        )
    }
}

/**
 * 带标题、副标题和右侧控件的一行。
 *
 * 统一了所有设置项的文字排布：标题在上，说明在下，右侧控件垂直居中。
 * 原来各处手写 Row + Column，间距和字号都不一致。
 */
@Composable
fun XhovoSettingRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = cs.onSurface,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            )
            if (!summary.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = summary,
                    color = cs.onSurfaceVariant.copy(alpha = 0.8f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        trailing?.let {
            Spacer(Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, content = it)
        }
    }
}

/**
 * 分段式细进度条，用于表示持续运行的状态。
 *
 * 循环的光带在固定轨道上滑过，只是视觉反馈，不代表真实进度。
 */
@Composable
fun XhovoPulseBar(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val clock = rememberInfiniteTransition(label = "pulse")
    val flow by clock.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1900,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseFlow",
    )

    Canvas(modifier = modifier) {
        val h = size.height
        drawRoundRect(
            color = color.copy(alpha = 0.18f),
            size = Size(size.width, h),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f),
        )
        val bandW = size.width * 0.45f
        val x = (size.width + bandW) * flow - bandW
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, color.copy(alpha = 0.9f), Color.Transparent),
                startX = x,
                endX = x + bandW,
            ),
            topLeft = Offset(x, 0f),
            size = Size(bandW, h),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f),
        )
    }
}
