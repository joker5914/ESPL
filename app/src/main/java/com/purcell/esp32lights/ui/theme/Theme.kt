package com.purcell.esp32lights.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val scheme = darkColorScheme(
    primary = Esp.Accent,
    onPrimary = Esp.Ground,
    secondary = Esp.Online,
    onSecondary = Esp.Ground,
    background = Esp.Ground,
    onBackground = Esp.Text,
    surface = Esp.Panel,
    onSurface = Esp.Text,
    surfaceVariant = Esp.Raised,
    onSurfaceVariant = Esp.TextSecondary,
    surfaceContainer = Esp.Panel,
    surfaceContainerHigh = Esp.Raised,
    surfaceContainerHighest = Esp.Raised,
    surfaceContainerLow = Esp.Panel,
    outline = Esp.BorderStrong,
    outlineVariant = Esp.Border,
    error = Esp.Danger,
)

@Composable
fun EsplTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = EsplTypography, content = content)
}
