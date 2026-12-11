package com.example.androidreal_timestockwatchlist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MarketPulseColors = darkColorScheme(
    primary = Accent,
    onPrimary = TextPrimary,
    secondary = Positive,
    tertiary = Negative,
    background = Background,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceVariant,
    outline = Border,
    outlineVariant = Border,
    error = Negative,
)

/** MarketPulse is a dark-only trading UI; dynamic colors are intentionally not used. */
@Composable
fun MarketPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MarketPulseColors,
        typography = Typography,
        content = content,
    )
}
