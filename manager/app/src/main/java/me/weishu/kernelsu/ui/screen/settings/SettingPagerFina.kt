package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.R

@Composable
fun SettingPagerFina(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    val bg = MaterialTheme.colorScheme.background
    val fg = MaterialTheme.colorScheme.onBackground
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().background(bg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = bottomInnerPadding + 96.dp)) {
            Spacer(Modifier.height(34.dp))
            Text("设置", color = fg, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))

            GroupLabel("外观", sub)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(card)) {
                IosRow(R.drawable.fatfish_home, "主题与配色", value = "大肥鱼蓝", onClick = actions.onOpenTheme)
                DividerLine()
                IosRow(R.drawable.fatfish_user, "悬浮底栏 iOS 风", switch = uiState.enableFloatingBottomBar, onSwitch = actions.onSetEnableFloatingBottomBar)
                DividerLine()
                IosRow(R.drawable.fatfish_module, "毛玻璃模糊", switch = uiState.enableBlur, onSwitch = actions.onSetEnableBlur)
            }

            GroupLabel("安全", sub)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(card)) {
                IosRow(R.drawable.fatfish_terminal, "隐藏 SELinux", switch = uiState.isSelinuxHideEnabled, onSwitch = actions.onSetSelinuxHideEnabled)
                DividerLine()
                IosRow(R.drawable.fatfish_settings, "内核卸载", switch = uiState.isKernelUmountEnabled, onSwitch = actions.onSetKernelUmountEnabled)
                DividerLine()
                IosRow(R.drawable.fatfish_home, "SU 日志", switch = uiState.isSulogEnabled, onSwitch = actions.onSetSulogEnabled)
                DividerLine()
                IosRow(R.drawable.fatfish_user, "ADB Root", switch = uiState.isAdbRootEnabled, onSwitch = actions.onSetAdbRootEnabled)
            }

            GroupLabel("其他", sub)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(card)) {
                IosRow(R.drawable.fatfish_module, "检查更新", switch = uiState.checkUpdate, onSwitch = actions.onSetCheckUpdate)
                DividerLine()
                IosRow(R.drawable.fatfish_terminal, "模块仓库", value = "3 个模块", onClick = actions.onOpenModuleRepo)
                DividerLine()
                IosRow(R.drawable.fatfish_settings, "关于仙鹤", value = "2.0", onClick = actions.onOpenAbout)
            }
        }
    }
}

@Composable
private fun GroupLabel(title: String, color: Color) {
    Text(title, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 10.dp, top = 16.dp, bottom = 7.dp))
}

@Composable
private fun DividerLine() {
    Box(Modifier.fillMaxWidth().padding(start = 54.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)))
}

@Composable
private fun IosRow(
    iconRes: Int,
    title: String,
    value: String? = null,
    switch: Boolean? = null,
    onSwitch: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painter = painterResource(iconRes), contentDescription = title, modifier = Modifier.size(30.dp))
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (switch != null) {
            Switch(checked = switch, onCheckedChange = { onSwitch?.invoke(it) }, colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = MaterialTheme.colorScheme.primary))
        } else if (value != null) {
            Text(value + " ›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        }
    }
}
