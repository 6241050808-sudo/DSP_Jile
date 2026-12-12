package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalDspPalette = staticCompositionLocalOf { paletteForTheme(DspThemeId.OBSIDIAN_AMBER) }

val DspShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp)
)

@Composable
fun JileDspTheme(
    themeId: DspThemeId = DspThemeId.OBSIDIAN_AMBER,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(themeId)
    val colorScheme = if (palette.id.isLight) {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = Color.White,
            primaryContainer = palette.primaryDim,
            onPrimaryContainer = palette.primaryBright,
            secondary = palette.secondary,
            onSecondary = Color.White,
            tertiary = palette.tertiary,
            onTertiary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.panel,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.panel,
            surfaceContainerHigh = palette.panelElevated,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.background,
            primaryContainer = palette.primaryDim,
            onPrimaryContainer = palette.primaryBright,
            secondary = palette.secondary,
            onSecondary = palette.background,
            tertiary = palette.tertiary,
            onTertiary = palette.background,
            tertiaryContainer = palette.tertiaryDim,
            onTertiaryContainer = palette.tertiary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.panel,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.panel,
            surfaceContainerHigh = palette.panelElevated,
            outline = palette.border,
            error = palette.danger,
            onError = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalDspPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DspTypography,
            shapes = DspShapes,
            content = content
        )
    }
}
