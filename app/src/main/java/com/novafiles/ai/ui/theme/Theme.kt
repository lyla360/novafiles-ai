package com.novafiles.ai.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

private val OceanScheme = darkColorScheme(
    primary = Color(0xFF06B6D4),
    onPrimary = Color(0xFF022630),
    secondary = Color(0xFF0EA5E9),
    onSecondary = Color.White,
    tertiary = Color(0xFF2DD4BF),
    background = Color(0xFF04131E),
    onBackground = Color(0xFFE0F2FE),
    surface = Color(0xFF082032),
    onSurface = Color(0xFFE0F2FE),
    surfaceVariant = Color(0xFF0E2F47),
    onSurfaceVariant = Color(0xFF7DD3FC),
    outline = Color(0xFF164E63),
    error = NovaRose
)

private val CyberScheme = darkColorScheme(
    primary = Color(0xFFD946EF),
    onPrimary = Color(0xFF2E0238),
    secondary = Color(0xFF8B5CF6),
    onSecondary = Color.White,
    tertiary = Color(0xFF22D3EE),
    background = Color(0xFF0C0714),
    onBackground = Color(0xFFFAF5FF),
    surface = Color(0xFF160E24),
    onSurface = Color(0xFFFAF5FF),
    surfaceVariant = Color(0xFF23163B),
    onSurfaceVariant = Color(0xFFC4B5FD),
    outline = Color(0xFF3B2163),
    error = Color(0xFFFB7185)
)

private val ForestScheme = darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color(0xFF022C22),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    tertiary = Color(0xFFF59E0B),
    background = Color(0xFF06110D),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF0C1F18),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF143025),
    onSurfaceVariant = Color(0xFF6EE7B7),
    outline = Color(0xFF1E4738),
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
    isRtl: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scheme = when (themeMode) {
        ThemeMode.DARK -> GlassDarkScheme
        ThemeMode.OLED -> PureOledScheme
        ThemeMode.LIGHT -> CleanLightScheme
        ThemeMode.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicDarkColorScheme(context)
        } else GlassDarkScheme
        ThemeMode.OCEAN -> OceanScheme
        ThemeMode.CYBER -> CyberScheme
        ThemeMode.FOREST -> ForestScheme
    }
    val extras = when (themeMode) {
        ThemeMode.DARK -> NovaExtras(DarkGlass, DarkBorder, isDark = true)
        ThemeMode.OLED -> NovaExtras(Color(0xE60B0E14), OledBorder, isDark = true)
        ThemeMode.LIGHT -> NovaExtras(Color(0xE6FFFFFF), LightBorder, isDark = false)
        ThemeMode.DYNAMIC -> NovaExtras(scheme.surface.copy(alpha = 0.85f), scheme.outline.copy(alpha = 0.6f), isDark = true)
        ThemeMode.OCEAN -> NovaExtras(Color(0xCC0A253A), Color(0xFF164E63), isDark = true)
        ThemeMode.CYBER -> NovaExtras(Color(0xCC1A102B), Color(0xFF3B2163), isDark = true)
        ThemeMode.FOREST -> NovaExtras(Color(0xCC0E241C), Color(0xFF1E4738), isDark = true)
    }
    val layoutDir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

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
