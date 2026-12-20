package me.weishu.kernelsu.ui.component.bottombar

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalMainPagerState
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun BottomBarMiuix(
    blurBackdrop: LayerBackdrop?,
    backdrop: Backdrop,
    navigationBadge: NavigationBadgeState,
    modifier: Modifier,
) {
    val fullFeatured = Natives.isFullFeatured()
    if (!fullFeatured) return
    val mainState = LocalMainPagerState.current
    val selectedColor = MiuixTheme.colorScheme.primary
    val idleColor = MiuixTheme.colorScheme.onSurfaceVariantSummary

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomBarDestination.entries.forEachIndexed { index, destination ->
                val selected = mainState.selectedPage == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { if (!selected) mainState.animateToPage(index) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(destination.iconRes),
                            contentDescription = stringResource(destination.label),
                            modifier = Modifier.size(28.dp).alpha(if (selected) 1f else 0.55f),
                        )
                        val badge = navigationBadgeFor(index, navigationBadge, floating = true)
                        if (badge != null && selected) {
                            Box(modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp)) {
                                badge()
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(destination.label),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                        color = if (selected) selectedColor else idleColor,
                    )
                }
            }
        }
    }
}

enum class BottomBarDestination(
    @get:StringRes val label: Int,
    val icon: ImageVector,
    @get:DrawableRes val iconRes: Int,
) {
    Home(R.string.home, Icons.Rounded.Cottage, R.drawable.fatfish_home),
    SuperUser(R.string.superuser, Icons.Rounded.Security, R.drawable.fatfish_user),
    Module(R.string.module, Icons.Rounded.Extension, R.drawable.fatfish_module),
    Setting(R.string.settings, Icons.Rounded.Settings, R.drawable.fatfish_settings)
}

@Composable
internal fun rememberNavigationBadge(index: Int, state: NavigationBadgeState): (@Composable () -> Unit)? {
    if (index != BottomBarDestination.SuperUser.ordinal && index != BottomBarDestination.Module.ordinal) return null
    val currentState by rememberUpdatedState(state)
    return remember(index) { { navigationBadgeFor(index, currentState)?.invoke() } }
}

internal fun navigationBadgeFor(
    index: Int,
    state: NavigationBadgeState,
    floating: Boolean = false,
): (@Composable () -> Unit)? {
    val badge = badgeFor(index, state) ?: return null
    return when (badge.tone) {
        BadgeTone.Alert -> {
            {
                top.yukonga.miuix.kmp.basic.Badge {
                    Text(badge.count.toString())
                }
            }
        }
        BadgeTone.Accent -> {
            {
                top.yukonga.miuix.kmp.basic.Badge(
                    containerColor = if (floating) MiuixTheme.colorScheme.primaryContainer else MiuixTheme.colorScheme.primary,
                    contentColor = if (floating) MiuixTheme.colorScheme.onPrimaryContainer else MiuixTheme.colorScheme.onPrimary,
                ) {
                    Text(badge.count.toString())
                }
            }
        }
    }
}
