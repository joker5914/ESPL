package com.purcell.esp32lights.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG 2.1 contrast checks for the colour tokens on the surfaces they sit on. */
class ContrastTest {

    private fun ratio(fg: Color, bg: Color): Double {
        val a = fg.compositeOver(bg).luminance() + 0.05
        val b = bg.luminance() + 0.05
        return (maxOf(a, b) / minOf(a, b)).toDouble()
    }

    private fun assertAtLeast(min: Double, fg: Color, bg: Color, what: String) {
        val r = ratio(fg, bg)
        assertTrue("$what contrast %.2f < %.1f".format(r, min), r >= min)
    }

    private val surfaces = listOf("Ground" to Esp.Ground, "Panel" to Esp.Panel, "Raised" to Esp.Raised)

    @Test
    fun textTokensMeetAaOnEverySurface() {
        val text = listOf(
            "Text" to Esp.Text,
            "TextSecondary" to Esp.TextSecondary,
            "TextTertiary" to Esp.TextTertiary,
            "Accent" to Esp.Accent,
            "Online" to Esp.Online,
            "Danger" to Esp.Danger,
            "Warning" to Esp.Warning,
        )
        for ((sn, s) in surfaces) for ((tn, t) in text) assertAtLeast(4.5, t, s, "$tn on $sn")
    }

    @Test
    fun accentTextOnSelectedTintMeetsAa() {
        assertAtLeast(4.5, Esp.Accent, Esp.AccentSoft.compositeOver(Esp.Panel), "Accent on selected chip")
    }

    @Test
    fun primaryButtonLabelMeetsAa() {
        assertAtLeast(4.5, Esp.Ground, Esp.Accent, "Ground on Accent")
    }

    @Test
    fun controlBoundariesMeetNonTextContrast() {
        // Text-field borders, slider tracks and switch outlines must be visible (WCAG 1.4.11: 3:1).
        for ((sn, s) in surfaces) assertAtLeast(3.0, Esp.Control, s, "Control on $sn")
    }
}
