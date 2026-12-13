package com.thiravo.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ThiravoMonochromeScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = OledBlack,
    secondary = OffWhite,
    onSecondary = OledBlack,
    tertiary = MutedGray,
    background = OledBlack,
    onBackground = PureWhite,
    surface = SurfaceDark,
    onSurface = PureWhite,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = OffWhite,
    outline = HairlineBorder,
    outlineVariant = SubtleGray
)

@Composable
fun ThiravoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ThiravoMonochromeScheme,
        typography = ThiravoTypography,
        content = content
    )
}