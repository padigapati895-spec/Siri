package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorContainerCyan = androidx.compose.ui.graphics.Color(0xFF0E2B38)
private val ColorElevatedHighest = androidx.compose.ui.graphics.Color(0xFF232C4D)
private val ColorOutlineSoft = androidx.compose.ui.graphics.Color(0x18FFFFFF)

private val AuraDarkColorScheme = darkColorScheme(
    primary = AuraCyan,
    onPrimary = AuraObsidian,
    primaryContainer = ColorContainerCyan,
    onPrimaryContainer = AuraCyan,
    secondary = AuraViolet,
    onSecondary = AuraInkPrimary,
    secondaryContainer = AuraSurfaceHigh,
    onSecondaryContainer = AuraInkPrimary,
    tertiary = AuraRose,
    onTertiary = AuraObsidian,
    background = AuraObsidian,
    onBackground = AuraInkPrimary,
    surface = AuraMidnight,
    onSurface = AuraInkPrimary,
    surfaceVariant = AuraSurface,
    onSurfaceVariant = AuraInkSecondary,
    surfaceContainerLowest = AuraObsidian,
    surfaceContainerLow = AuraMidnight,
    surfaceContainer = AuraSurface,
    surfaceContainerHigh = AuraSurfaceHigh,
    surfaceContainerHighest = ColorElevatedHighest,
    outline = AuraBorderSubtle,
    outlineVariant = ColorOutlineSoft,
    error = AuraCoral,
    onError = AuraObsidian
)

val AuraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AuraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkColorScheme,
        typography = AuraTypography,
        shapes = AuraShapes,
        content = content
    )
}
