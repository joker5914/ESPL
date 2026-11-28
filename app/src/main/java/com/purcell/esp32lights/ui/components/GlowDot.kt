package com.purcell.esp32lights.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
        val haloR = radius * 2.5f
        drawCircle(
            Brush.radialGradient(
                0f to c.copy(alpha = 0.55f),
                0.45f to c.copy(alpha = 0.18f),
                1f to Color.Transparent,
                center = center,
                radius = haloR,
            ),
            haloR,
            center,
        )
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
