package me.weishu.kernelsu.ui.component.bottombar

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.component.FloatingBottomBar
import me.weishu.kernelsu.ui.component.FloatingBottomBarItem
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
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
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        .let { inset -> if (inset != 0.dp) 8.dp + inset else 28.dp }

    FloatingBottomBar(
        modifier = modifier
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(start = 28.dp, end = 28.dp, bottom = bottomPadding),
        selectedIndex = mainState.selectedPage,
        onSelected = { mainState.animateToPage(it) },
        backdrop = backdrop,
        tabsCount = BottomBarDestination.entries.size,
        isBlurEnabled = isRuntimeShaderSupported(),
    ) { activateTab ->
        BottomBarDestination.entries.forEachIndexed { index, destination ->
            FloatingBottomBarItem(
                selected = mainState.selectedPage == index,
                onClick = { activateTab(index) },
                modifier = Modifier.defaultMinSize(minWidth = 76.dp),
            ) {
                val badge = navigationBadgeFor(index, navigationBadge, floating = true)
                val icon: @Composable () -> Unit = {
                    Image(
                        painter = painterResource(destination.iconRes),
                        contentDescription = stringResource(destination.label),
                        modifier = Modifier.size(28.dp),
                    )
                }
                if (badge != null) BadgedBox(badge = { badge() }) { icon() } else icon()
                Text(
                    text = stringResource(destination.label),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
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
