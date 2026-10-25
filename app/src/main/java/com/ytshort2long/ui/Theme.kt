package com.ytshort2long.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val YouTubeRed = Color(0xFFFF0033)

private val Colors = darkColorScheme(
    primary = YouTubeRed,
    // Black has better contrast than white on the brand red (5.3:1).
    onPrimary = Color.Black,
    primaryContainer = Color.Black,
    onPrimaryContainer = Color.White,
    secondary = YouTubeRed,
    onSecondary = Color.Black,
    secondaryContainer = Color.Black,
    onSecondaryContainer = Color.White,
    tertiary = YouTubeRed,
    onTertiary = Color.Black,
    tertiaryContainer = Color.Black,
    onTertiaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF242424),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
    surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF242424),
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFFCCCCCC),
    surfaceTint = Color.Black,
    outline = Color(0xFF999999),
    outlineVariant = Color(0xFF484848),
    error = YouTubeRed,
    onError = Color.Black,
    errorContainer = Color(0xFF242424),
    onErrorContainer = Color.White,
    inverseSurface = Color.White,
    inverseOnSurface = Color.Black,
    inversePrimary = YouTubeRed,
)

@Composable
fun YTShort2LongTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
