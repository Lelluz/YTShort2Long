package com.ytshort2long.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFFBAF36B),
    onPrimary = Color(0xFF173400),
    primaryContainer = Color(0xFF233C16),
    onPrimaryContainer = Color(0xFFD1FBA7),
    secondary = Color(0xFFA4C9C0),
    background = Color(0xFF0C1010),
    onBackground = Color(0xFFE5EBE7),
    surface = Color(0xFF131918),
    surfaceContainer = Color(0xFF1C2421),
    surfaceVariant = Color(0xFF28332C),
    onSurfaceVariant = Color(0xFFAFBCAF),
    outline = Color(0xFF566255),
)

@Composable
fun YTShort2LongTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
