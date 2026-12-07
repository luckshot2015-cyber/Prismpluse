package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PrismDarkColorScheme =
  darkColorScheme(
    primary = NeonCyan,
    onPrimary = MidnightVoid,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = NeonCyan,
    secondary = NeonMagenta,
    onSecondary = StarlightWhite,
    secondaryContainer = NeonMagentaContainer,
    onSecondaryContainer = NeonMagenta,
    tertiary = SolarGold,
    onTertiary = MidnightVoid,
    tertiaryContainer = SolarGoldContainer,
    onTertiaryContainer = SolarGold,
    background = MidnightVoid,
    onBackground = StarlightWhite,
    surface = CosmicSurface,
    onSurface = StarlightWhite,
    surfaceVariant = CosmicSurfaceHigh,
    onSurfaceVariant = NebulaLavender,
    surfaceContainerLow = CosmicSurface,
    surfaceContainer = CosmicSurfaceHigh,
    surfaceContainerHigh = CosmicSurfaceBright,
    outline = CosmicOutline,
    error = CoralAlert,
    onError = StarlightWhite,
  )

private val PrismShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
  )

@Composable
fun PrismPulseTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = PrismDarkColorScheme,
    typography = PrismTypography,
    shapes = PrismShapes,
    content = content,
  )
}
