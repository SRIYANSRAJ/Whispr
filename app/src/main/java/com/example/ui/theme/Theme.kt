package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorErrorContainer = androidx.compose.ui.graphics.Color(0xFF3E1324)

private val VoxaDarkColorScheme = darkColorScheme(
    primary = HotPink,
    onPrimary = WarmWhiteInk,
    primaryContainer = ActiveNavSurface,
    onPrimaryContainer = HotPink,
    secondary = SoftRose,
    onSecondary = ObsidianCanvas,
    secondaryContainer = ElevatedPlane,
    onSecondaryContainer = WarmWhiteInk,
    tertiary = BusyWavePink,
    onTertiary = ObsidianCanvas,
    background = ObsidianCanvas,
    onBackground = WarmWhiteInk,
    surface = StudioCard,
    onSurface = WarmWhiteInk,
    surfaceVariant = ElevatedPlane,
    onSurfaceVariant = MutedMauve,
    outline = PlumLine,
    outlineVariant = ConsoleBorder,
    error = SoftRose,
    onError = ObsidianCanvas,
    errorContainer = ColorErrorContainer,
    onErrorContainer = WarmWhiteInk,
)

val VoxaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun VoxaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VoxaDarkColorScheme,
        typography = VoxaTypography,
        shapes = VoxaShapes,
        content = content
    )
}
