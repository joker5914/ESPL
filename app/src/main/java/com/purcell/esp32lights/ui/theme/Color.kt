package com.purcell.esp32lights.ui.theme

import androidx.compose.ui.graphics.Color
import com.purcell.esp32lights.model.Rgb

object Esp {
    val Ground = Color(0xFF06070C)
    val Panel = Color(0xFF0D1019)
    val Raised = Color(0xFF141927)
    val Border = Color(0xFF1C2233)
    val BorderStrong = Color(0xFF283048)
    val Text = Color(0xFFE8ECF5)
    val TextSecondary = Color(0xFF9AA3B8)
    val TextTertiary = Color(0xFFC9D2E3)
    val Accent = Color(0xFF5EE7FF)
    val Online = Color(0xFF3DFFA2)
    /** Visible outline for interactive controls: text fields, slider tracks, off switches (≥ 3:1). */
    val Control = Color(0xFF606B88)
    val Danger = Color(0xFFFF8A8A)
    val Warning = Color(0xFFFFD60A)
    /** Drawn instead of pure black so an "off" pixel still reads as a pixel. */
    val PixelOff = Color(0xFF1A1F2E)

    val AccentSoft = Accent.copy(alpha = 0.12f)
    val AccentBorder = Accent.copy(alpha = 0.5f)
}

fun Rgb.toColor(): Color = Color(r, g, b)

/** Very dark colours render as an "off" pixel rather than invisible black. */
fun Rgb.isDark(): Boolean = r + g + b < 24
