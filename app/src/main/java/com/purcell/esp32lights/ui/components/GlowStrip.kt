package com.purcell.esp32lights.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.effects.EffectEngine
import com.purcell.esp32lights.model.ShowState

/** A row of [count] evenly spaced lights running [show], as if it were the whole fence.
 * [nowMs] is read only while drawing, so ticking it redraws without recomposing. */
@Composable
fun GlowStrip(
    count: Int,
    show: ShowState,
    nowMs: () -> Long,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
) {
    Canvas(modifier.fillMaxWidth().height(dotSize * 2.5f)) {
        if (count <= 0) return@Canvas
        val r = dotSize.toPx() / 2
        val pad = r * 1.6f
        val step = if (count == 1) 0f else (size.width - 2 * pad) / (count - 1)
        val t = nowMs() - show.startedAt
        for (i in 0 until count) {
            val x = if (count == 1) size.width / 2 else pad + i * step
            drawGlowDot(Offset(x, size.height / 2), EffectEngine.colorAt(i, count, t, show), r)
        }
    }
}
