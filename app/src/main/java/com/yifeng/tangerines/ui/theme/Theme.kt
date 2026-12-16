package com.yifeng.tangerines.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TangerinesDotColorScheme = darkColorScheme(
    primary = DotAccent,
    onPrimary = DotTextPrimary,
    primaryContainer = DotAccentContainer,
    onPrimaryContainer = DotTextPrimary,
    secondary = DotPeriwinkle,
    onSecondary = DotCanvas,
    secondaryContainer = DotSurfaceInteractive,
    onSecondaryContainer = DotTextPrimary,
    tertiary = DotPeriwinkle,
    background = DotCanvas,
    onBackground = DotTextPrimary,
    surface = DotSurface,
    onSurface = DotTextPrimary,
    surfaceVariant = DotSurfaceRaised,
    onSurfaceVariant = DotTextSecondary,
    surfaceContainerLowest = DotCanvas,
    surfaceContainerLow = DotSurface,
    surfaceContainer = DotSurfaceRaised,
    surfaceContainerHigh = DotSurfaceElevated,
    surfaceContainerHighest = DotSurfaceInteractive,
    outline = DotOutline,
    outlineVariant = DotDivider,
    error = DotError,
    onError = DotTextPrimary,
    errorContainer = DotAccentContainer,
    onErrorContainer = DotTextPrimary,
)

private val TangerinesShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun TangerinesTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TangerinesDotColorScheme,
        typography = Typography,
        shapes = TangerinesShapes,
        content = content
    )
}
