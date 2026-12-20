package me.weishu.kernelsu.ui.screen.colorpalette

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.ui.LocalUiMode
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.theme.ColorMode
import me.weishu.kernelsu.ui.theme.PaletteStyle

data class StoreTheme(
    val name: String,
    val note: String,
    val color: Long,
    val style: PaletteStyle,
    val mode: ColorMode,
)

val storeThemes = listOf(
    StoreTheme("大肥鱼蓝", "默认 · 免费", 0xFF2E6BE6, PaletteStyle.TonalSpot, ColorMode.DARK),
    StoreTheme("樱霞粉", "FinaSU 风", 0xFFFF7EB6, PaletteStyle.Expressive, ColorMode.DARK),
    StoreTheme("松石绿", "护眼", 0xFF2ED3B7, PaletteStyle.TonalSpot, ColorMode.DARK),
    StoreTheme("珊瑚橙", "高对比", 0xFFFF8A45, PaletteStyle.Vibrant, ColorMode.DARK),
    StoreTheme("赛博紫", "暗夜", 0xFF7C5CFF, PaletteStyle.Fidelity, ColorMode.DARK),
    StoreTheme("极简白", "浅色", 0xFF8AA4D6, PaletteStyle.Neutral, ColorMode.LIGHT),
)

@Composable
fun ThemeStoreGrid(
    state: ColorPaletteUiState,
    actions: ColorPaletteScreenActions,
    modifier: Modifier = Modifier,
) {
    val uiState = state.uiState
    val uiMode = LocalUiMode.current
    var query by rememberSaveable { mutableStateOf("") }
    var modeFilter by rememberSaveable { mutableStateOf("全部") }
    val normalizedQuery = query.trim()
    val visibleThemes = storeThemes.filter { theme ->
        val matchesMode = when (modeFilter) {
            "深色" -> theme.mode.isDark
            "浅色" -> !theme.mode.isDark
            else -> true
        }
        matchesMode && (normalizedQuery.isEmpty() ||
            theme.name.contains(normalizedQuery, ignoreCase = true) ||
            theme.note.contains(normalizedQuery, ignoreCase = true))
    }

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "主题商店",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "一键换色与明暗",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
            Text(
                text = "${visibleThemes.size} 款",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(23.dp),
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "搜索主题",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { query = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空搜索",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("全部", "深色", "浅色").forEach { filter ->
                val selected = modeFilter == filter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { modeFilter = filter }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = filter,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (visibleThemes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "没有匹配的主题",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        } else {
            visibleThemes.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { theme ->
                        val selected = uiState.keyColor == theme.color.toInt() &&
                            state.currentColorMode == theme.mode &&
                            state.currentPaletteStyle == theme.style &&
                            (uiMode != UiMode.Miuix || !uiState.miuixMonet)
                        ThemeStoreCard(
                            theme = theme,
                            selected = selected,
                            onClick = {
                                actions.onSetMiuixMonet(false)
                                actions.onSetColorMode(theme.mode)
                                actions.onSetKeyColor(theme.color.toInt())
                                actions.onSetColorStyle(theme.style.name)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ThemeStoreCard(
    theme: StoreTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val accent = Color(theme.color)
    val isLight = !theme.mode.isDark
    val gradientStart = if (isLight) lerp(accent, Color.White, 0.58f) else accent.copy(alpha = 0.95f)
    val gradientEnd = if (isLight) Color.White else Color(0xFF10131C)
    val swatches = if (isLight) {
        listOf(gradientStart, accent.copy(alpha = 0.72f), Color(0xFF1B1F27))
    } else {
        listOf(accent, accent.copy(alpha = 0.5f), Color.White)
    }
    val swatchBorder = if (isLight) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.45f)

    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.surfaceContainer else colors.surfaceContainerLow)
            .then(if (selected) Modifier.border(1.5.dp, colors.primary, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(gradientStart, gradientEnd))),
        ) {
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                swatches.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, swatchBorder, CircleShape),
                    )
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "已应用",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = theme.name,
            color = colors.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = theme.note,
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Text(
                text = if (selected) "已应用" else "套用",
                color = colors.primary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}
