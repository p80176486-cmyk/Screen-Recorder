package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StitchLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = StudioSurface,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = CoralRecord,
    onSecondary = StudioSurface,
    secondaryContainer = CoralSoftContainer,
    onSecondaryContainer = OnCoralContainer,
    tertiary = MintSuccess,
    onTertiary = StudioSurface,
    tertiaryContainer = MintSoftContainer,
    onTertiaryContainer = OnMintContainer,
    background = StudioCanvas,
    onBackground = InkPrimary,
    surface = StudioSurface,
    onSurface = InkPrimary,
    surfaceVariant = StudioSurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = StudioSurface,
    surfaceContainerLow = StudioSurfaceElevated,
    surfaceContainer = StudioSurfaceSubtle,
    surfaceContainerHigh = ColorTokens.SurfaceHigh,
    outline = StudioBorderStrong,
    outlineVariant = StudioBorder,
    error = DangerRed,
    onError = StudioSurface,
    errorContainer = DangerSoft,
)

private object ColorTokens {
    val SurfaceHigh = androidx.compose.ui.graphics.Color(0xFFE6EBF5)
}

val FrameFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FrameFlowTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = StitchLightColorScheme,
        typography = FrameFlowTypography,
        shapes = FrameFlowShapes,
        content = content,
    )
}
