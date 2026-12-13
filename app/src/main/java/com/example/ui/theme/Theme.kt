package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WhisprDarkColorScheme = darkColorScheme(
    primary = WhisprAccent,
    onPrimary = WhisprInk,
    primaryContainer = WhisprAccentContainer,
    onPrimaryContainer = WhisprAccentSoft,
    secondary = WhisprAccentSoft,
    onSecondary = WhisprBg,
    secondaryContainer = WhisprSurfaceHigh,
    onSecondaryContainer = WhisprInk,
    tertiary = WhisprAqua,
    onTertiary = WhisprBg,
    background = WhisprBg,
    onBackground = WhisprInk,
    surface = WhisprSurface,
    onSurface = WhisprInk,
    surfaceVariant = WhisprSurfaceHigh,
    onSurfaceVariant = WhisprMuted,
    surfaceContainer = WhisprSurface,
    surfaceContainerHigh = WhisprSurfaceHigh,
    surfaceContainerHighest = WhisprSurfaceHigh,
    outline = WhisprLine,
    outlineVariant = WhisprBorder,
    error = WhisprError,
    onError = WhisprBg,
    errorContainer = WhisprErrorContainer,
    onErrorContainer = WhisprInk,
)

val WhisprShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun WhisprTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WhisprDarkColorScheme,
        typography = WhisprTypography,
        shapes = WhisprShapes,
        content = content
    )
}
