package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorShiftHighest = androidx.compose.ui.graphics.Color(0xFF142D57)
private val ColorOutlineDim = androidx.compose.ui.graphics.Color(0xFF102A4B)
private val ColorErrorContainer = androidx.compose.ui.graphics.Color(0xFF3E0F19)
private val ColorOnErrorContainer = androidx.compose.ui.graphics.Color(0xFFFFB4BE)

private val JarvisColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = PanelElevated,
    onPrimaryContainer = IceBlue,
    secondary = NeonCyan,
    onSecondary = VoidBlack,
    secondaryContainer = MidnightPanel,
    onSecondaryContainer = NeonCyan,
    tertiary = SubtleViolet,
    onTertiary = PureWhite,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = DeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = MidnightPanel,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = MidnightPanel,
    surfaceContainerHigh = PanelElevated,
    surfaceContainerHighest = ColorShiftHighest,
    outline = PanelBorder,
    outlineVariant = ColorOutlineDim,
    error = StatusError,
    onError = PureWhite,
    errorContainer = ColorErrorContainer,
    onErrorContainer = ColorOnErrorContainer
)

val JarvisShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(8.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(14.dp),
    extraLarge = CutCornerShape(18.dp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
