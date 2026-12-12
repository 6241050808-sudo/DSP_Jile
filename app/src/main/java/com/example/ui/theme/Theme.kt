package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DspDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = ObsidianVoid,
    primaryContainer = AmberDim,
    onPrimaryContainer = AmberBright,
    secondary = PhosphorGreen,
    onSecondary = ObsidianVoid,
    secondaryContainer = PhosphorGreenDim,
    onSecondaryContainer = PhosphorGreen,
    tertiary = ElectricCyan,
    onTertiary = ObsidianVoid,
    tertiaryContainer = ElectricCyanDim,
    onTertiaryContainer = ElectricCyan,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ConsoleSurface,
    onSurface = TextPrimary,
    surfaceVariant = ConsolePanel,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ConsoleSurface,
    surfaceContainer = ConsolePanel,
    surfaceContainerHigh = ConsolePanelElevated,
    outline = ConsoleBorder,
    outlineVariant = ColorTokens.SubtleDivider,
    error = SignalRed,
    onError = TextPrimary,
    errorContainer = SignalRedDim,
    onErrorContainer = SignalRed
)

private object ColorTokens {
    val SubtleDivider = androidx.compose.ui.graphics.Color(0xFF232C38)
}

val DspShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp)
)

@Composable
fun JileDspTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DspDarkColorScheme,
        typography = DspTypography,
        shapes = DspShapes,
        content = content
    )
}
