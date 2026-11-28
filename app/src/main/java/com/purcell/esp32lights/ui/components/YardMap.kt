package com.purcell.esp32lights.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.effects.EffectEngine
import com.purcell.esp32lights.fence.FenceLayout
import com.purcell.esp32lights.fence.bySide
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.ShowState
import com.purcell.esp32lights.ui.theme.Esp
import kotlin.math.ceil

private const val MAX_DOTS_PER_SIDE = 22

/**
 * Top-down yard: left fence runs bottom→top, back left→right, right top→bottom,
 * front right→left — so effects flow around the U in fence order. Gaps
 * (gapBefore) are drawn as a dashed break labelled "Gate".
 */
@Composable
fun YardMap(
    layout: FenceLayout,
    show: ShowState,
    nowMs: () -> Long,
    paint: Map<String, List<Rgb?>>,
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit = {},
) {
    val measurer = rememberTextMeasurer()
    val gateStyle = MaterialTheme.typography.labelSmall.copy(color = Esp.TextSecondary)
    val gateLabel = remember(gateStyle) { measurer.measure("GATE", gateStyle) }
    val sides = layout.bySide()
    val frontEmpty = sides["front"].isNullOrEmpty()
    val desc = buildString {
        append("Yard map, ${layout.placed.size} sections")
        layout.placed.count { it.device.gapBefore > 0 }.takeIf { it > 0 }?.let { append(", $it gaps") }
    }

    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f / 0.92f)
            .clip(RoundedCornerShape(28.dp))
            .background(Esp.Panel)
            .border(1.dp, Esp.Border, RoundedCornerShape(28.dp))
            .semantics { contentDescription = desc },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val m = 26.dp.toPx()
            val c = 12.dp.toPx()
            val w = size.width
            val h = size.height
            val tl = Offset(m, m)
            val tr = Offset(w - m, m)
            val bl = Offset(m, h - m)
            val br = Offset(w - m, h - m)
            // (start, end, inward normal)
            val edges = mapOf(
                "left" to Triple(bl + Offset(0f, -c), tl + Offset(0f, c), Offset(1f, 0f)),
                "back" to Triple(tl + Offset(c, 0f), tr + Offset(-c, 0f), Offset(0f, 1f)),
                "right" to Triple(tr + Offset(0f, c), br + Offset(0f, -c), Offset(-1f, 0f)),
                "front" to Triple(br + Offset(-c, 0f), bl + Offset(c, 0f), Offset(0f, -1f)),
            )
            val r = 3.6.dp.toPx()
            val t = nowMs() - show.startedAt
            val label = gateLabel
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))

            for ((side, placedOnSide) in sides) {
                if (placedOnSide.isEmpty()) continue
                val (start, end, normal) = edges.getValue(side)
                val units = placedOnSide.sumOf { it.device.gapBefore + it.device.pixelCount }.coerceAtLeast(1)
                val pixels = placedOnSide.sumOf { it.device.pixelCount }
                val step = ceil(pixels / MAX_DOTS_PER_SIDE.toDouble()).toInt().coerceAtLeast(1)
                fun at(u: Double) = start + (end - start) * (u / units).toFloat()

                drawLine(Esp.Border, start, end, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)

                var cursor = 0
                for (p in placedOnSide) {
                    val d = p.device
                    if (d.gapBefore > 0) {
                        val a = at(cursor.toDouble())
                        val b = at((cursor + d.gapBefore).toDouble())
                        // Erase the base line under the gap, then dash it.
                        drawLine(Esp.Panel, a, b, strokeWidth = 4.dp.toPx())
                        drawLine(Esp.BorderStrong, a, b, strokeWidth = 2.dp.toPx(), pathEffect = dash)
                        val mid = (a + b) / 2f + normal * 14.dp.toPx()
                        drawText(label, topLeft = mid - Offset(label.size.width / 2f, label.size.height / 2f))
                        cursor += d.gapBefore
                    }
                    val chipPaint = paint[d.chipId]
                    var k = 0
                    while (k < d.pixelCount) {
                        val local = if (d.reversed) d.pixelCount - 1 - k else k
                        val color = EffectEngine.colorAt(
                            p.startIndex + k, layout.totalLength, t, show, chipPaint?.getOrNull(local),
                        )
                        drawGlowDot(at(cursor + k + 0.5), color, r)
                        k += step
                    }
                    cursor += d.pixelCount
                }
            }
        }
        if (frontEmpty) {
            Tag("House", Esp.TextSecondary, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
        }
        Box(Modifier.matchParentSize().padding(48.dp), contentAlignment = Alignment.Center) {
            centerContent()
        }
    }
}

/** Plain caption used in empty yard states. */
@Composable
fun YardCaption(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Esp.TextSecondary)
}
