package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LifeBeatDarkColorScheme = darkColorScheme(
    primary = BioCyan,
    onPrimary = VoidObsidian,
    primaryContainer = BioCyanDim.copy(alpha = 0.25f),
    onPrimaryContainer = BioCyan,
    secondary = ElectricMint,
    onSecondary = VoidObsidian,
    secondaryContainer = ElectricMintDim.copy(alpha = 0.25f),
    onSecondaryContainer = ElectricMint,
    tertiary = PulseMagenta,
    onTertiary = TextPrimary,
    tertiaryContainer = PulseMagenta.copy(alpha = 0.22f),
    onTertiaryContainer = PulseMagenta,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = DeepSlate,
    onSurface = TextPrimary,
    surfaceVariant = ConsoleSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = ElevatedPanel,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder.copy(alpha = 0.6f),
    error = CoralAlert,
    onError = TextPrimary
)

val LifeBeatShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LifeBeatTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LifeBeatDarkColorScheme,
        typography = LifeBeatTypography,
        shapes = LifeBeatShapes,
        content = content
    )
}
