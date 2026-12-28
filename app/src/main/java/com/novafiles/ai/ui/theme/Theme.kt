package com.novafiles.ai.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.novafiles.ai.data.ThemeMode

data class NovaExtras(
    val glassSurface: Color,
    val cardBorder: Color,
    val isDark: Boolean
)

val LocalNovaExtras = compositionLocalOf {
    NovaExtras(glassSurface = DarkGlass, cardBorder = DarkBorder, isDark = true)
}

private val GlassDarkScheme = darkColorScheme(
    primary = NovaCyan,
    onPrimary = Color(0xFF042F3B),
    secondary = NovaIndigo,
    onSecondary = Color.White,
    tertiary = NovaEmerald,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = NovaRose
)

private val PureOledScheme = darkColorScheme(
    primary = NovaCyan,
    onPrimary = Color(0xFF042F3B),
    secondary = NovaIndigo,
    onSecondary = Color.White,
    tertiary = NovaEmerald,
    background = OledBg,
    onBackground = DarkTextPrimary,
    surface = OledSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = OledSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = OledBorder,
    error = NovaRose
)

private val CleanLightScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    secondary = NovaIndigo,
    onSecondary = Color.White,
    tertiary = NovaEmerald,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = NovaRose
)

private val NovaTypography = Typography(
    headlineLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun NovaFilesTheme(
    themeMode: ThemeMode,
    isArabic: Boolean,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        ThemeMode.DARK -> GlassDarkScheme
        ThemeMode.OLED -> PureOledScheme
        ThemeMode.LIGHT -> CleanLightScheme
    }
    val extras = when (themeMode) {
        ThemeMode.DARK -> NovaExtras(DarkGlass, DarkBorder, isDark = true)
        ThemeMode.OLED -> NovaExtras(Color(0xE60B0E14), OledBorder, isDark = true)
        ThemeMode.LIGHT -> NovaExtras(Color(0xE6FFFFFF), LightBorder, isDark = false)
    }
    val layoutDir = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !extras.isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !extras.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalNovaExtras provides extras,
        LocalLayoutDirection provides layoutDir
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = NovaTypography,
            content = content
        )
    }
}
