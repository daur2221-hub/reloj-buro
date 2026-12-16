package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BuroDarkColorScheme = darkColorScheme(
    primary = BuroAmber,
    onPrimary = BuroObsidian,
    secondary = BuroIvory,
    onSecondary = BuroObsidian,
    tertiary = BuroNightRed,
    background = BuroObsidian,
    onBackground = BuroIvory,
    surface = BuroSurface,
    onSurface = BuroIvory,
    surfaceVariant = BuroSurfaceElevated,
    onSurfaceVariant = BuroMuted,
    outline = BuroCardBorder,
    error = BuroError,
    onError = BuroIvory
)

val BuroShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun BuroTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BuroDarkColorScheme,
        typography = BuroTypography,
        shapes = BuroShapes,
        content = content
    )
}
