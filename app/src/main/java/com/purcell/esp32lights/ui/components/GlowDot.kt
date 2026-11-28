package com.purcell.esp32lights.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.ui.theme.Esp
import com.purcell.esp32lights.ui.theme.isDark
import com.purcell.esp32lights.ui.theme.toColor

/** A light: solid dot with a soft halo of its own colour (2.5× its size). */
fun DrawScope.drawGlowDot(center: Offset, color: Rgb, radius: Float, halo: Boolean = true) {
    if (color.isDark()) {
        drawCircle(Esp.PixelOff, radius, center)
        return
    }
    val c = color.toColor()
    if (halo) {
        // Two translucent rings instead of a gradient: no allocation per dot per frame.
        drawCircle(c, radius * 2.5f, center, alpha = 0.10f)
        drawCircle(c, radius * 1.7f, center, alpha = 0.22f)
    }
    drawCircle(c, radius, center)
}

@Composable
fun GlowDot(color: Rgb, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    // Canvas covers the halo so it isn't clipped.
    Canvas(modifier.size(size * 2.5f)) {
        drawGlowDot(Offset(this.size.width / 2, this.size.height / 2), color, size.toPx() / 2)
    }
}
