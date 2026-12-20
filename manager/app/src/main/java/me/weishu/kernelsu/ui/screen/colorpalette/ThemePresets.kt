package me.weishu.kernelsu.ui.screen.colorpalette

import androidx.compose.foundation.background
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
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("主题商店", color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        storeThemes.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { theme ->
                    val selected = uiState.keyColor == theme.color.toInt()
                    val c = Color(theme.color)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable {
                                actions.onSetMiuixMonet(false)
                                actions.onSetColorMode(theme.mode)
                                actions.onSetKeyColor(theme.color.toInt())
                                actions.onSetColorStyle(theme.style.name)
                            }
                            .padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(c.copy(alpha = 0.95f), c.copy(alpha = 0.45f), Color(0xFF10131C)))),
                        ) {
                            Row(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf(c, c.copy(alpha = 0.55f), Color.White).forEach { dot ->
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(dot))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(theme.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(theme.note, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text(if (selected) "已应用" else "套用", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
