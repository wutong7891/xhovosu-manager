package me.weishu.kernelsu.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * 全局圆角规范。
 *
 * 原来的默认值偏紧（4/8/12/16/28），小卡片看起来像方盒子。
 * 这套往上抬了一档，让卡片和按钮更圆润，配合半透明背景更像悬浮面板。
 *
 * 用法：所有 Card / Surface / Button 只要走 MaterialTheme.shapes，
 * 就会自动拿到这里的值，不需要逐个改。
 */
val XhovoShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(40.dp),
),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)
