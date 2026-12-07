package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BihanLightColorScheme = lightColorScheme(
    primary = BihanBlue,
    onPrimary = BihanWhite,
    primaryContainer = BihanBlueContainer,
    onPrimaryContainer = BihanOnBlueContainer,
    secondary = BihanSkyAccent,
    onSecondary = BihanWhite,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = BihanOnBlueContainer,
    tertiary = BihanSunriseAmber,
    onTertiary = BihanWhite,
    background = BihanWhite,
    onBackground = BihanTextPrimary,
    surface = BihanWhite,
    onSurface = BihanTextPrimary,
    surfaceVariant = BihanSurfaceSoft,
    onSurfaceVariant = BihanTextSecondary,
    outline = BihanSurfaceBorder,
    outlineVariant = BihanSurfaceBorder,
    error = BihanRed,
    onError = BihanWhite
)

private val BihanDarkColorScheme = darkColorScheme(
    primary = BihanDarkBlue,
    onPrimary = BihanDarkBg,
    primaryContainer = BihanBlue,
    onPrimaryContainer = BihanWhite,
    secondary = BihanSkyAccent,
    onSecondary = BihanWhite,
    tertiary = BihanSunriseAmber,
    onTertiary = BihanDarkBg,
    background = BihanDarkBg,
    onBackground = BihanWhite,
    surface = BihanDarkSurface,
    onSurface = BihanWhite,
    surfaceVariant = BihanDarkSurfaceVariant,
    onSurfaceVariant = ColorTokens.DarkTextSecondary,
    outline = ColorTokens.DarkBorder,
    error = BihanRed,
    onError = BihanWhite
)

private object ColorTokens {
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE0F2FE)
    val DarkTextSecondary = androidx.compose.ui.graphics.Color(0xFF94A3B8)
    val DarkBorder = androidx.compose.ui.graphics.Color(0xFF334155)
}

val BihanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BihanTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    // BIHAN uses a crisp white background for the entire home feed by default,
    // with blue primary branding.
    val colorScheme = if (darkTheme) BihanDarkColorScheme else BihanLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BihanTypography,
        shapes = BihanShapes,
        content = content
    )
}
