package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeAccent
import com.example.data.model.ThemeAppearanceMode

data class AccentPalette(
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondary: Color,
    val darkSecondaryContainer: Color,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color
)

fun AppThemeAccent.palette(): AccentPalette = when (this) {
    AppThemeAccent.CYAN -> AccentPalette(
        darkPrimary = TacticalCyan,
        darkOnPrimary = Color(0xFF00222B),
        darkPrimaryContainer = DeepCyanContainer,
        darkOnPrimaryContainer = BrightCyanText,
        darkSecondary = SkyTelemetry,
        darkSecondaryContainer = SlateSecondaryContainer,
        lightPrimary = Color(0xFF006782),
        lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFBDEEFF),
        lightOnPrimaryContainer = Color(0xFF001F29)
    )
    AppThemeAccent.EMERALD -> AccentPalette(
        darkPrimary = Color(0xFF00E676),
        darkOnPrimary = Color(0xFF002914),
        darkPrimaryContainer = Color(0xFF0A3D24),
        darkOnPrimaryContainer = Color(0xFF9EFFCA),
        darkSecondary = Color(0xFF4ADE80),
        darkSecondaryContainer = Color(0xFF143326),
        lightPrimary = Color(0xFF007A43),
        lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFA7F3D0),
        lightOnPrimaryContainer = Color(0xFF002110)
    )
    AppThemeAccent.AMBER -> AccentPalette(
        darkPrimary = Color(0xFFFFB300),
        darkOnPrimary = Color(0xFF2B1C00),
        darkPrimaryContainer = Color(0xFF4A3300),
        darkOnPrimaryContainer = Color(0xFFFFE08A),
        darkSecondary = Color(0xFFFBBF24),
        darkSecondaryContainer = Color(0xFF362A14),
        lightPrimary = Color(0xFF9A6000),
        lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFFFE4A8),
        lightOnPrimaryContainer = Color(0xFF2E1A00)
    )
    AppThemeAccent.COBALT -> AccentPalette(
        darkPrimary = Color(0xFF4F8CFF),
        darkOnPrimary = Color(0xFF051D4D),
        darkPrimaryContainer = Color(0xFF163266),
        darkOnPrimaryContainer = Color(0xFFC7DAFF),
        darkSecondary = Color(0xFF60A5FA),
        darkSecondaryContainer = Color(0xFF1B2B47),
        lightPrimary = Color(0xFF1D4ED8),
        lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFDBEAFE),
        lightOnPrimaryContainer = Color(0xFF0A1E5C)
    )
    AppThemeAccent.CRIMSON -> AccentPalette(
        darkPrimary = Color(0xFFFF4D6D),
        darkOnPrimary = Color(0xFF3D0011),
        darkPrimaryContainer = Color(0xFF591426),
        darkOnPrimaryContainer = Color(0xFFFFC2CD),
        darkSecondary = Color(0xFFFB7185),
        darkSecondaryContainer = Color(0xFF3D1D26),
        lightPrimary = Color(0xFFC81E42),
        lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFFFD9DF),
        lightOnPrimaryContainer = Color(0xFF3B0512)
    )
    AppThemeAccent.VIOLET -> AccentPalette(
        darkPrimary = Color(0xFFB37BFF),
        darkOnPrimary = Color(0xFF24004D),
        darkPrimaryContainer = Color(0xFF3E1C6B),
        darkOnPrimaryContainer = Color(0xFFE7D4FF),
        darkSecondary = Color(0xFFC084FC),
        darkSecondaryContainer = Color(0xFF2E2145),
        lightPrimary = Color(0xFF6D28D9),
        lightOnPrimary = Color.White,
        lightPrimaryContainer = Color(0xFFEDE9FE),
        lightOnPrimaryContainer = Color(0xFF230854)
    )
}

private fun buildDarkColorScheme(accent: AppThemeAccent): ColorScheme {
    val p = accent.palette()
    return darkColorScheme(
        primary = p.darkPrimary,
        onPrimary = p.darkOnPrimary,
        primaryContainer = p.darkPrimaryContainer,
        onPrimaryContainer = p.darkOnPrimaryContainer,
        secondary = p.darkSecondary,
        onSecondary = Color(0xFF062333),
        secondaryContainer = p.darkSecondaryContainer,
        onSecondaryContainer = TextPrimary,
        tertiary = LiveEmerald,
        onTertiary = Color(0xFF002914),
        tertiaryContainer = LiveEmeraldContainer,
        onTertiaryContainer = Color(0xFF99FFCC),
        error = RecordCrimson,
        onError = Color(0xFFFFFFFF),
        errorContainer = RecordCrimsonContainer,
        onErrorContainer = Color(0xFFFFB3C0),
        background = ObsidianBg,
        onBackground = TextPrimary,
        surface = CommandSurface,
        onSurface = TextPrimary,
        surfaceVariant = PanelSurface,
        onSurfaceVariant = TextSecondary,
        surfaceContainerLow = CommandSurface,
        surfaceContainer = PanelSurface,
        surfaceContainerHigh = ElevatedPanel,
        surfaceContainerHighest = HighestPanel,
        outline = BorderSubtle,
        outlineVariant = Color(0xFF1B2533)
    )
}

private fun buildLightColorScheme(accent: AppThemeAccent): ColorScheme {
    val p = accent.palette()
    return lightColorScheme(
        primary = p.lightPrimary,
        onPrimary = p.lightOnPrimary,
        primaryContainer = p.lightPrimaryContainer,
        onPrimaryContainer = p.lightOnPrimaryContainer,
        secondary = Color(0xFF33556B),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD6E5F0),
        onSecondaryContainer = Color(0xFF0B2332),
        tertiary = Color(0xFF007A43),
        onTertiary = Color.White,
        error = Color(0xFFD31E3E),
        onError = Color.White,
        background = LightBg,
        onBackground = LightTextPrimary,
        surface = LightSurface,
        onSurface = LightTextPrimary,
        surfaceVariant = LightPanel,
        onSurfaceVariant = LightTextSecondary,
        surfaceContainerLow = Color(0xFFF8FAFC),
        surfaceContainer = LightPanel,
        surfaceContainerHigh = Color(0xFFDCE4EE),
        surfaceContainerHighest = Color(0xFFD0DBE8),
        outline = LightBorder,
        outlineVariant = Color(0xFFE2E8F0)
    )
}

val SentraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SentraCamTheme(
    appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.DARK,
    themeAccent: AppThemeAccent = AppThemeAccent.CYAN,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appearanceMode) {
        ThemeAppearanceMode.DARK -> true
        ThemeAppearanceMode.LIGHT -> false
        ThemeAppearanceMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> buildDarkColorScheme(themeAccent)
        else -> buildLightColorScheme(themeAccent)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = SentraShapes,
        content = content
    )
}
