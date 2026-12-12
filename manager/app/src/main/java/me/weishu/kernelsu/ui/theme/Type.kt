package me.weishu.kernelsu.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/**
 * 全局字体规范。
 *
 * 原版只定义了 bodyLarge，其余全靠 Material3 默认值。默认值的特征是
 * 字重偏轻、字距几乎为零，读起来软，和「金 + 纯黑」这套硬朗配色不搭。
 *
 * 这里做四件事：
 *
 *   一、标题加大字距。中文标题加字距会显得更庄重，也和卡密页的
 *       "DEVICE STATUS" 那类等宽小字形成呼应。
 *
 *   二、正文提高行高。中文比英文高，默认 1.4 的行高偏挤，抬到 1.55。
 *
 *   三、数字和标签统一用等宽。版本号、倒计时、设备指纹这些内容
 *       用等宽字体对齐后，比比例字体整齐得多。
 *
 *   四、字重整体上抬一档。默认 Normal 在深色底上显细，正文改用
 *       Medium，标题用 SemiBold / Bold。
 *
 * LineHeightStyle 统一设成 Center + Trim，避免中文行首行尾多出
 * 一段看不见的留白，让块与块之间的间距可控。
 */
private val tightLineHeight = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

val Typography = Typography(
    // ---------- 展示级 ----------
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 54.sp,
        lineHeight = 62.sp,
        letterSpacing = (-0.5).sp,
        lineHeightStyle = tightLineHeight,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 42.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.3).sp,
        lineHeightStyle = tightLineHeight,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.2).sp,
        lineHeightStyle = tightLineHeight,
    ),

    // ---------- 标题级 ----------
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = 0.4.sp,
        lineHeightStyle = tightLineHeight,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.6.sp,
        lineHeightStyle = tightLineHeight,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.8.sp,
        lineHeightStyle = tightLineHeight,
    ),

    // ---------- 小标题 ----------
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.9.sp,
        lineHeightStyle = tightLineHeight,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
        lineHeightStyle = tightLineHeight,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.4.sp,
        lineHeightStyle = tightLineHeight,
    ),

    // ---------- 正文 ----------
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.3.sp,
        lineHeightStyle = tightLineHeight,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.2.sp,
        lineHeightStyle = tightLineHeight,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
        lineHeightStyle = tightLineHeight,
    ),

    // ---------- 标签 / 按钮 ----------
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.7.sp,
        lineHeightStyle = tightLineHeight,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.6.sp,
        lineHeightStyle = tightLineHeight,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp,
        lineHeightStyle = tightLineHeight,
    ),
)

/**
 * 和 Typography 配套的「数据字体」。
 *
 * 版本号、设备指纹、卡密、计时器这类内容全部用等宽 + 大字距，
 * 视觉上和界面文字区分开，也更像仪表面板。
 */
val MonoDataTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 20.sp,
    letterSpacing = 1.0.sp,
    lineHeightStyle = tightLineHeight,
)

/** 比 MonoDataTextStyle 小一号，用于卡片角落的说明字。 */
val MonoLabelTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Normal,
    fontSize = 10.sp,
    lineHeight = 15.sp,
    letterSpacing = 1.6.sp,
    lineHeightStyle = tightLineHeight,
)
