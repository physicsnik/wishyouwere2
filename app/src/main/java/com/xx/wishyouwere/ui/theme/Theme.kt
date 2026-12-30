package com.xx.wishyouwere.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val ParchmentBg = Color(0xFFF6EFE2)
val CardPaper = Color(0xFFFBF6EC)
val CardBorder = Color(0xFFD9CBB2)
val InkDark = Color(0xFF231E1A)
val InkMuted = Color(0xFF6B6054)
val StampTerracotta = Color(0xFFB94B38)
val ForestGreen = Color(0xFF2D5A52)
val AmberGold = Color(0xFFC58A2B)
val OceanSlate = Color(0xFF4F7A8A)
val SoftErrorBg = Color(0xFFF4DFDA)
val OnAccentLight = Color(0xFFFFFBF4)

enum class AppThemeStyle(
    val key: String,
    val label: String,
    val iconEmoji: String,
    val isDark: Boolean,
    val bgColor: Color,
    val cardColor: Color,
    val surfaceVariantColor: Color,
    val cardBorderColor: Color,
    val inkDarkColor: Color,
    val inkMutedColor: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val softErrorBgColor: Color,
) {
    PARCHMENT(
        key = "parchment",
        label = "Parchment Light",
        iconEmoji = "📜",
        isDark = false,
        bgColor = Color(0xFFF6EFE2),
        cardColor = Color(0xFFFBF6EC),
        surfaceVariantColor = Color(0xFFE9DFCE),
        cardBorderColor = Color(0xFFD9CBB2),
        inkDarkColor = Color(0xFF231E1A),
        inkMutedColor = Color(0xFF6B6054),
        primaryAccent = Color(0xFFB94B38),
        secondaryAccent = Color(0xFF2D5A52),
        softErrorBgColor = Color(0xFFF4DFDA),
    ),
    MIDNIGHT(
        key = "midnight",
        label = "Midnight Dark",
        iconEmoji = "🌙",
        isDark = true,
        bgColor = Color(0xFF121721),
        cardColor = Color(0xFF1D2433),
        surfaceVariantColor = Color(0xFF273146),
        cardBorderColor = Color(0xFF334059),
        inkDarkColor = Color(0xFFF4F6F8),
        inkMutedColor = Color(0xFFA0AEC0),
        primaryAccent = Color(0xFFE67761),
        secondaryAccent = Color(0xFF56C4B0),
        softErrorBgColor = Color(0xFF352025),
    ),
    OCEAN(
        key = "ocean",
        label = "Ocean Lagoon",
        iconEmoji = "🌊",
        isDark = true,
        bgColor = Color(0xFF0D2534),
        cardColor = Color(0xFF17374A),
        surfaceVariantColor = Color(0xFF214A62),
        cardBorderColor = Color(0xFF2E5E78),
        inkDarkColor = Color(0xFFEBF5FA),
        inkMutedColor = Color(0xFF93B8CA),
        primaryAccent = Color(0xFFEA7D62),
        secondaryAccent = Color(0xFF5CD0BE),
        softErrorBgColor = Color(0xFF36242A),
    ),
    TERRACOTTA(
        key = "terracotta",
        label = "Warm Desert",
        iconEmoji = "🏜️",
        isDark = true,
        bgColor = Color(0xFF2D1C1B),
        cardColor = Color(0xFF422A29),
        surfaceVariantColor = Color(0xFF543634),
        cardBorderColor = Color(0xFF6B4745),
        inkDarkColor = Color(0xFFFDF6F5),
        inkMutedColor = Color(0xFFD6ADA7),
        primaryAccent = Color(0xFFF0866B),
        secondaryAccent = Color(0xFF6AC6B2),
        softErrorBgColor = Color(0xFF4D2524),
    );

    companion object {
        fun fromKey(key: String?): AppThemeStyle = entries.firstOrNull { it.key == key } ?: PARCHMENT
    }
}

val LocalAppThemeStyle = staticCompositionLocalOf { AppThemeStyle.PARCHMENT }

private val VintageTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
    ),
)

@Composable
fun WishYouWereTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.PARCHMENT,
    content: @Composable () -> Unit,
) {
    val dynamicColorScheme = if (themeStyle.isDark) {
        darkColorScheme(
            primary = themeStyle.primaryAccent,
            onPrimary = OnAccentLight,
            secondary = themeStyle.secondaryAccent,
            onSecondary = OnAccentLight,
            tertiary = AmberGold,
            background = themeStyle.bgColor,
            onBackground = themeStyle.inkDarkColor,
            surface = themeStyle.cardColor,
            onSurface = themeStyle.inkDarkColor,
            surfaceVariant = themeStyle.surfaceVariantColor,
            onSurfaceVariant = themeStyle.inkMutedColor,
            surfaceContainerHigh = themeStyle.cardColor,
            surfaceContainer = themeStyle.cardColor,
            outline = themeStyle.cardBorderColor,
            errorContainer = themeStyle.softErrorBgColor,
        )
    } else {
        lightColorScheme(
            primary = themeStyle.primaryAccent,
            onPrimary = OnAccentLight,
            secondary = themeStyle.secondaryAccent,
            onSecondary = OnAccentLight,
            tertiary = AmberGold,
            background = themeStyle.bgColor,
            onBackground = themeStyle.inkDarkColor,
            surface = themeStyle.cardColor,
            onSurface = themeStyle.inkDarkColor,
            surfaceVariant = themeStyle.surfaceVariantColor,
            onSurfaceVariant = themeStyle.inkMutedColor,
            surfaceContainerHigh = themeStyle.cardColor,
            surfaceContainer = themeStyle.cardColor,
            outline = themeStyle.cardBorderColor,
            errorContainer = themeStyle.softErrorBgColor,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !themeStyle.isDark
            insetsController.isAppearanceLightNavigationBars = !themeStyle.isDark
            window.decorView.setBackgroundColor(themeStyle.bgColor.toArgb())
        }
    }

    CompositionLocalProvider(LocalAppThemeStyle provides themeStyle) {
        MaterialTheme(
            colorScheme = dynamicColorScheme,
            typography = VintageTypography,
            content = content,
        )
    }
}
