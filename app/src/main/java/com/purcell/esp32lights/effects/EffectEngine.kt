package com.purcell.esp32lights.effects

import com.purcell.esp32lights.model.Direction
import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.ShowState
import com.purcell.esp32lights.model.scale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Reference implementation of every fence effect. The M2 firmware ports this
 * file line for line; EffectEngineTest pins the values both must agree on.
 *
 * Conventions the port must keep:
 *  - all maths in double precision;
 *  - "floor to int" means floor() then keep the low 32 bits of the 64-bit result;
 *  - hash32 uses wrapping 32-bit multiplication and logical (unsigned) shifts;
 *  - colour channels are rounded half-up (Math.round) and clamped to 0..255.
 */
object EffectEngine {

    fun colorAt(globalIndex: Int, totalLength: Int, tMs: Long, show: ShowState, paint: Rgb? = null): Rgb {
        if (!show.power) return Rgb.BLACK
        val base = baseColor(globalIndex, totalLength, tMs, show, paint)
        return base.scale(show.brightness / 255.0)
    }

    private fun baseColor(i: Int, totalLength: Int, tMs: Long, show: ShowState, paint: Rgb?): Rgb {
        val p = show.palette.ifEmpty { listOf(Rgb.WHITE) }
        val n = p.size
        val t = tMs / 1000.0
        val s = show.speed / 5.0
        val len = max(totalLength, 1).toDouble()
        val x = when (show.direction) {
            Direction.FORWARD -> i.toDouble()
            Direction.REVERSE -> len - 1 - i
            Direction.CENTER -> abs(i - (len - 1) / 2.0)
        }
        return when (show.effect) {
            Effect.SOLID -> paletteAt(p, x / len)
            Effect.CHASE -> {
                val pos = x - t * s * 15
                val seg = floor(pos / 12)
                val d = pos - seg * 12
                val k = max(0.0, 1 - d / 4)
                p[Math.floorMod(floorToInt(seg), n)].scale(k)
            }
            Effect.BREATHE -> {
                val k = 0.5 - 0.5 * cos(2 * PI * t * s / 4)
                paletteAt(p, t * s / 20).scale(0.1 + 0.9 * k)
            }
            Effect.WAVE -> paletteAt(p, x / 40 - t * s / 8).scale(0.6 + 0.4 * sin(2 * PI * (x / 30 - t * s / 3)))
            Effect.SPARKLE -> {
                val k = floorToInt(floor(t * s * 4))
                val h = hash32(i, k) and 0x7FFFFFFF
                if (h % 100 < 8) p[(h / 100) % n] else paletteAt(p, x / len).scale(0.15)
            }
            Effect.FLICKER -> {
                val k = floorToInt(floor(t * s * 10))
                val h = hash32(i, k) and 0x7FFFFFFF
                paletteAt(p, ((h ushr 10) % 1000) / 1000.0).scale(0.55 + 0.45 * (h % 1000) / 1000.0)
            }
            Effect.STROBE -> {
                val ph = t * s * 2
                if (frac(ph) < 0.15) p[Math.floorMod(floorToInt(floor(ph)), n)] else Rgb.BLACK
            }
            Effect.RAINBOW -> hsvToRgb(frac(x / len - t * s / 10))
            Effect.PAINT -> paint ?: Rgb.BLACK
        }
    }

    /** Wrapping 32-bit integer hash. Callers mask with 0x7FFFFFFF. */
    fun hash32(a: Int, b: Int): Int {
        var h = a * 374761393 + b * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return h
    }

    /** Cyclic palette lookup with linear blending between neighbours. */
    fun paletteAt(palette: List<Rgb>, u: Double): Rgb {
        val p = palette.ifEmpty { listOf(Rgb.WHITE) }
        val n = p.size
        val up = frac(u) * n
        val idx = floor(up)
        val f = up - idx
        val a = p[Math.floorMod(floorToInt(idx), n)]
        val b = p[Math.floorMod(floorToInt(idx) + 1, n)]
        fun mix(x: Int, y: Int) = (x + (y - x) * f).roundToInt().coerceIn(0, 255)
        return Rgb(mix(a.r, b.r), mix(a.g, b.g), mix(a.b, b.b))
    }

    /** HSV with s = v = 1; [h] in [0, 1). */
    private fun hsvToRgb(h: Double): Rgb {
        val h6 = frac(h) * 6
        val sector = floorToInt(floor(h6))
        val f = h6 - floor(h6)
        val q = 1 - f
        val (r, g, b) = when (Math.floorMod(sector, 6)) {
            0 -> Triple(1.0, f, 0.0)
            1 -> Triple(q, 1.0, 0.0)
            2 -> Triple(0.0, 1.0, f)
            3 -> Triple(0.0, q, 1.0)
            4 -> Triple(f, 0.0, 1.0)
            else -> Triple(1.0, 0.0, q)
        }
        fun ch(v: Double) = (v * 255).roundToInt().coerceIn(0, 255)
        return Rgb(ch(r), ch(g), ch(b))
    }

    private fun frac(v: Double): Double = if (v.isFinite()) v - floor(v) else 0.0

    /** floor() result → low 32 bits of its 64-bit value (matches the C++ `(int32_t)(int64_t)` cast). */
    private fun floorToInt(v: Double): Int = if (v.isFinite()) v.toLong().toInt() else 0
}
