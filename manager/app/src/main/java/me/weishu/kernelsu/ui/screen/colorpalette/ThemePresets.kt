package me.weishu.kernelsu.ui.screen.colorpalette

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.PaletteStyle
import me.weishu.kernelsu.ui.theme.ColorMode

/** 精选主题。命名与设计参考 FinaSU 的主题商店：一键换色、换明暗。 */
data class ThemePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val keyColor: Int,
    val style: PaletteStyle,
    val mode: ColorMode,
)

val themePresets = listOf(
    ThemePreset("gold", "曜金黑", "黑金 · 经典默认", 0xFFD4AF37.toInt(), PaletteStyle.TonalSpot, ColorMode.DARK_AMOLED),
    ThemePreset("aurora", "极光蓝", "冷冽 · 科技感", 0xFF4FA8FF.toInt(), PaletteStyle.Vibrant, ColorMode.DARK_AMOLED),
    ThemePreset("sakura", "樱霞粉", "柔和 · 暗夜粉", 0xFFFF7EB6.toInt(), PaletteStyle.Expressive, ColorMode.DARK_AMOLED),
    ThemePreset("teal", "松石绿", "清爽 · 护眼", 0xFF2ED3B7.toInt(), PaletteStyle.TonalSpot, ColorMode.DARK_AMOLED),
    ThemePreset("coral", "珊瑚橙", "炽烈 · 高对比", 0xFFFF7A45.toInt(), PaletteStyle.Vibrant, ColorMode.DARK),
    ThemePreset("violet", "赛博紫", "霓虹 · 氛围", 0xFFB388FF.toInt(), PaletteStyle.Fidelity, ColorMode.DARK_AMOLED),
    ThemePreset("mono", "极简白", "素净 · 白天", 0xFF3B82F6.toInt(), PaletteStyle.Neutral, ColorMode.LIGHT),
    ThemePreset("jade", "墨玉青", "沉静 · 内敛", 0xFF7BD8C8.toInt(), PaletteStyle.Content, ColorMode.DARK_AMOLED),
)

private fun applyThemePreset(actions: ColorPaletteScreenActions, preset: ThemePreset) {
    actions.onSetMiuixMonet(false)
    actions.onSetColorMode(preset.mode)
    actions.onSetKeyColor(preset.keyColor)
    actions.onSetColorStyle(preset.style.name)
}

@Composable
fun ThemeStoreSection(
    currentKeyColor: Int,
    currentMode: Int,
    currentStyle: String,
    actions: ColorPaletteScreenActions,
    modifier: Modifier = Modifier,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("主题商店 · 精选", color = onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("一键套用", color = primary, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(themePresets) { preset ->
                val color = Color(preset.keyColor)
                val selected = currentKeyColor == preset.keyColor &&
                    currentMode == preset.mode.value &&
                    currentStyle == preset.style.name
                val borderColor = if (selected) primary else outline
                Column(
                    modifier = Modifier
                        .width(136.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
                        .clickable { applyThemePreset(actions, preset) }
                        .padding(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        color.copy(alpha = 0.95f),
                                        color.copy(alpha = 0.35f),
                                        Color.Black.copy(alpha = 0.85f),
                                    )
                                )
                            ),
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(color, color.copy(alpha = 0.6f), Color.White).forEach { c ->
                                Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(preset.name, color = onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(preset.subtitle, color = onSurfaceVariant, fontSize = 10.sp)
                }
            }
        }
    }
}
