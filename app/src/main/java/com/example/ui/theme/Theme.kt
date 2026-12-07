package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

private val AlfaDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepObsidian,
    primaryContainer = CyanMuted,
    onPrimaryContainer = Color(0xFFB3F2FF),
    secondary = CobaltAccent,
    onSecondary = Color.White,
    secondaryContainer = CobaltContainerDark,
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = EmeraldSpeed,
    onTertiary = DeepObsidian,
    tertiaryContainer = Color(0xFF004D29),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = DeepObsidian,
    onBackground = DarkOnSurface,
    surface = SlateSurfaceDark,
    onSurface = DarkOnSurface,
    surfaceVariant = SlateCardDark,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = SlateSurfaceDark,
    surfaceContainer = SlateCardDark,
    surfaceContainerHigh = SlateElevatedDark,
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    error = CoralError,
    onError = Color.White
)

private val AlfaLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = Color(0xFF002952),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = Color(0xFF00363D),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurface,
    surfaceContainer = Color(0xFFEEF3FA),
    surfaceContainerHigh = LightSurfaceVariant,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val AlfaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AlfaUdmTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    MaterialTheme(
        colorScheme = if (isDark) AlfaDarkColorScheme else AlfaLightColorScheme,
        typography = AlfaTypography,
        shapes = AlfaShapes,
        content = content
    )
}
