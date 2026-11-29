package com.coinkeeper.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 暖金活力风（Warm Gold & Cream）色彩体系
 * 完整覆盖 Material 3 语义色，彻底杜绝默认紫色渗漏。
 */
object CoinColors {
    // 暖金 / 橙金主色
    val GoldPrimary = Color(0xFFD97706)      // 琥珀暖金（文字与主按钮高可读）
    val GoldBright = Color(0xFFF59E0B)       // 明亮太阳金
    val GoldDeep = Color(0xFFB45309)         // 焦糖深金
    val GoldOrange = Color(0xFFEA580C)       // 活力橙金
    val GoldContainer = Color(0xFFFEF3C7)    // 柔和浅金胶囊底
    val GoldSoft = Color(0xFFFFF7E0)         // 极浅暖金提示底
    val OnGoldContainer = Color(0xFF78350F)  // 深棕金文字

    // 奶白分层表面
    val CreamCanvas = Color(0xFFFFFBF4)      // 温润奶白页面底
    val CreamCard = Color(0xFFFFFFFF)        // 纯净乳白卡片
    val CreamSurface = Color(0xFFF7EFE2)     // 暖燕麦次级容器
    val CreamSurfaceHigh = Color(0xFFF1E5D3) // 暖米灰高亮底
    val CreamBorder = Color(0xFFEDE1CF)      // 细腻暖金灰描边
    val CreamDivider = Color(0xFFF3EAE0)     // 极轻分隔线

    // 温润文字色阶
    val InkPrimary = Color(0xFF23180E)       // 暖深咖主字
    val InkSecondary = Color(0xFF6B5B4D)     // 暖灰褐副字
    val InkMuted = Color(0xFFA09080)         // 弱提示字

    // 语义状态色
    val JadeSuccess = Color(0xFF15803D)      // 翡翠绿（已完成 / 已授权 / 到账）
    val JadeSoft = Color(0xFFECFDF5)
    val CoralDanger = Color(0xFFDC2626)      // 珊瑚红（删除 / 拉黑 / 缺失权限）
    val CoralSoft = Color(0xFFFEF2F2)
    val AmberWarn = Color(0xFFD97706)
    val AmberWarnSoft = Color(0xFFFFFBEB)

    // 暖金渐变
    val HeroGoldBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFF59E0B),
            Color(0xFFEA720C),
            Color(0xFFD95B06)
        )
    )

    val AssetGoldBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFE68A00),
            Color(0xFFD96B06),
            Color(0xFFB8470A)
        )
    )

    val BrandBadgeBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFBBE3B),
            Color(0xFFF58A07),
            Color(0xFFD95B06)
        )
    )
}

private val WarmGoldColorScheme = lightColorScheme(
    primary = CoinColors.GoldPrimary,
    onPrimary = Color.White,
    primaryContainer = CoinColors.GoldContainer,
    onPrimaryContainer = CoinColors.OnGoldContainer,
    secondary = CoinColors.GoldOrange,
    onSecondary = Color.White,
    secondaryContainer = CoinColors.GoldSoft,
    onSecondaryContainer = CoinColors.OnGoldContainer,
    tertiary = CoinColors.JadeSuccess,
    onTertiary = Color.White,
    tertiaryContainer = CoinColors.JadeSoft,
    onTertiaryContainer = CoinColors.JadeSuccess,
    error = CoinColors.CoralDanger,
    onError = Color.White,
    errorContainer = CoinColors.CoralSoft,
    onErrorContainer = CoinColors.CoralDanger,
    background = CoinColors.CreamCanvas,
    onBackground = CoinColors.InkPrimary,
    surface = CoinColors.CreamCard,
    onSurface = CoinColors.InkPrimary,
    surfaceVariant = CoinColors.CreamSurface,
    onSurfaceVariant = CoinColors.InkSecondary,
    surfaceContainerLowest = CoinColors.CreamCard,
    surfaceContainerLow = CoinColors.CreamCanvas,
    surfaceContainer = CoinColors.CreamSurface,
    surfaceContainerHigh = CoinColors.CreamSurfaceHigh,
    surfaceContainerHighest = CoinColors.CreamBorder,
    outline = CoinColors.CreamBorder,
    outlineVariant = CoinColors.CreamDivider,
)

private val CoinTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        color = CoinColors.InkPrimary
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = CoinColors.InkPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = CoinColors.InkPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = CoinColors.InkPrimary
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = CoinColors.InkSecondary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = CoinColors.InkSecondary
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = CoinColors.InkMuted
    )
)

private val CoinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun CoinKeeperTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WarmGoldColorScheme,
        typography = CoinTypography,
        shapes = CoinShapes,
        content = content
    )
}
