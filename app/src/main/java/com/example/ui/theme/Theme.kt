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
import com.example.data.preferences.ThemeMode

private val AlphaDarkColorScheme = darkColorScheme(
    primary = AlphaBlueBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF172C59),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = AlphaCyan,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF123244),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = AlphaBlueGlow,
    onTertiary = Color(0xFF08142B),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHighest,
    outline = DarkOutline,
    error = AlphaError,
    onError = Color.White
)

private val AlphaLightColorScheme = lightColorScheme(
    primary = AlphaBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = AlphaBlueBright,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerHigh = LightSurfaceHighest,
    outline = LightOutline,
    error = AlphaError,
    onError = Color.White
)

private val AlphaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AlphaTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDark) AlphaDarkColorScheme else AlphaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AlphaTypography,
        shapes = AlphaShapes,
        content = content
    )
}
