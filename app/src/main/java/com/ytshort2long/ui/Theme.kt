package com.ytshort2long.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFFFFB4AB),
    onPrimary = Color(0xFF690005),
    primaryContainer = Color(0xFF93000A),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFA9C7EF),
    onSecondary = Color(0xFF0D3152),
    secondaryContainer = Color(0xFF1B3D5F),
    onSecondaryContainer = Color(0xFFD2E4FF),
    tertiary = Color(0xFFCAC0DC),
    onTertiary = Color(0xFF342B44),
    tertiaryContainer = Color(0xFF4B415C),
    onTertiaryContainer = Color(0xFFE7DCF8),
    background = Color(0xFF101116),
    onBackground = Color(0xFFF3F0F1),
    surface = Color(0xFF191B23),
    onSurface = Color(0xFFF3F0F1),
    surfaceContainerLowest = Color(0xFF0C0D12),
    surfaceContainerLow = Color(0xFF171921),
    surfaceContainer = Color(0xFF20222B),
    surfaceContainerHigh = Color(0xFF292B35),
    surfaceContainerHighest = Color(0xFF343640),
    surfaceVariant = Color(0xFF343640),
    onSurfaceVariant = Color(0xFFC9C4CD),
    outline = Color(0xFF938D98),
    outlineVariant = Color(0xFF4C4852),
    inverseSurface = Color(0xFFF3F0F1),
    inverseOnSurface = Color(0xFF292B35),
    inversePrimary = Color(0xFFA72C2B),
)

@Composable
fun YTShort2LongTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
