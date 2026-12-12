package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val CinemaDarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = CinemaObsidian,
    primaryContainer = AmberDeep,
    onPrimaryContainer = AmberGlow,
    secondary = TealAccent,
    onSecondary = CinemaObsidian,
    secondaryContainer = TealDeep,
    onSecondaryContainer = TealAccent,
    tertiary = CinemaRed,
    onTertiary = TextPrimary,
    background = CinemaObsidian,
    onBackground = TextPrimary,
    surface = CinemaSlate,
    onSurface = TextPrimary,
    surfaceVariant = CinemaPanel,
    onSurfaceVariant = TextSecondary,
    outline = CinemaBorder,
    error = CinemaRed,
    onError = TextPrimary
)

private val CinemaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CineToonTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CinemaDarkColorScheme,
        typography = AppTypography,
        shapes = CinemaShapes,
        content = content
    )
}
