package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = NiRedPrimary,
    onPrimary = Color.White,
    primaryContainer = NiRedContainer,
    onPrimaryContainer = NiRedDark,
    secondary = NiPurpleAccent,
    onSecondary = Color.White,
    secondaryContainer = NiPurpleContainer,
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = NiWarningOrange,
    onTertiary = Color.White,
    tertiaryContainer = NiWarningContainer,
    onTertiaryContainer = Color(0xFF451A03),
    error = NiDangerRed,
    onError = Color.White,
    errorContainer = NiDangerContainer,
    onErrorContainer = Color(0xFF450A0A),
    background = NiBackground,
    onBackground = NiTextPrimary,
    surface = NiSurface,
    onSurface = NiTextPrimary,
    surfaceVariant = NiSurfaceVariant,
    onSurfaceVariant = NiTextSecondary,
    outline = NiBorder,
    outlineVariant = Color(0xFFF3E4E6)
)

private val DarkColorScheme = darkColorScheme(
    primary = NiDarkPrimary,
    onPrimary = NiRedDark,
    primaryContainer = NiRedDark,
    onPrimaryContainer = Color.White,
    secondary = NiDarkSecondary,
    onSecondary = Color(0xFF2E1065),
    secondaryContainer = Color(0xFF4C1D6B),
    onSecondaryContainer = NiPurpleContainer,
    tertiary = Color(0xFFFBBF24),
    error = Color(0xFFF87171),
    background = NiDarkBackground,
    onBackground = Color(0xFFF8FAFC),
    surface = NiDarkSurface,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = NiDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFE2E8F0),
    outline = Color(0xFF472B2E)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NIPerformanceTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
