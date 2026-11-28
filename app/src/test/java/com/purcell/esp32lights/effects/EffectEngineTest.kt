package com.purcell.esp32lights.effects

import com.purcell.esp32lights.model.Direction
import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.ShowState
import org.junit.Assert.assertEquals
import org.junit.Test

class EffectEngineTest {
    private val red = Rgb(255, 0, 0)
    private val blue = Rgb(0, 0, 255)
    private val chase = ShowState(effect = Effect.CHASE, speed = 5, brightness = 255, palette = listOf(red, blue))

    @Test
    fun powerOffIsBlack() {
        for (e in Effect.entries) {
            val s = ShowState(power = false, effect = e, brightness = 255, palette = listOf(Rgb.WHITE))
            assertEquals(e.name, Rgb.BLACK, EffectEngine.colorAt(0, 10, 0, s, Rgb.WHITE))
        }
    }

    @Test
    fun brightnessScales() {
        val s = ShowState(effect = Effect.SOLID, palette = listOf(Rgb(200, 100, 50)), brightness = 128)
        assertEquals(Rgb(100, 50, 25), EffectEngine.colorAt(0, 10, 0, s))
    }

    @Test
    fun solidSingleColourEverywhere() {
        val s = ShowState(effect = Effect.SOLID, palette = listOf(Rgb(10, 20, 30)), brightness = 255)
        assertEquals(Rgb(10, 20, 30), EffectEngine.colorAt(0, 100, 0, s))
        assertEquals(Rgb(10, 20, 30), EffectEngine.colorAt(99, 100, 0, s))
    }

    @Test
    fun paletteAtBlendsMidway() {
        assertEquals(Rgb(100, 100, 100), EffectEngine.paletteAt(listOf(Rgb.BLACK, Rgb(200, 200, 200)), 0.25))
    }

    @Test
    fun chaseHeadAtZero() {
        assertEquals(red, EffectEngine.colorAt(0, 50, 0, chase))
        assertEquals(Rgb(128, 0, 0), EffectEngine.colorAt(2, 50, 0, chase))
        assertEquals(Rgb.BLACK, EffectEngine.colorAt(5, 50, 0, chase))
        assertEquals(blue, EffectEngine.colorAt(12, 50, 0, chase))
    }

    @Test
    fun chaseMoves() {
        assertEquals(red, EffectEngine.colorAt(3, 50, 200, chase))
    }

    @Test
    fun chaseHandlesNegativeSegments() {
        // pos = 0 - 1*1*15 = -15 → seg = -2 → palette[0]; d = 9 → k = 0
        assertEquals(Rgb.BLACK, EffectEngine.colorAt(0, 50, 1000, chase))
        // pos = 9 - 15 = -6 → seg = -1 → palette[1] (blue); d = 6 → black; index 3 → pos -12, seg -1, d 0 → blue
        assertEquals(blue, EffectEngine.colorAt(3, 50, 1000, chase))
    }

    @Test
    fun reverseMirrors() {
        val rev = chase.copy(direction = Direction.REVERSE)
        assertEquals(EffectEngine.colorAt(0, 24, 0, chase), EffectEngine.colorAt(23, 24, 0, rev))
    }

    @Test
    fun strobeOnAndOff() {
        val s = ShowState(effect = Effect.STROBE, speed = 5, brightness = 255, palette = listOf(Rgb.WHITE))
        assertEquals(Rgb.WHITE, EffectEngine.colorAt(0, 10, 0, s))
        assertEquals(Rgb.BLACK, EffectEngine.colorAt(0, 10, 200, s))
    }

    @Test
    fun rainbowStartsRed() {
        val s = ShowState(effect = Effect.RAINBOW, brightness = 255)
        assertEquals(Rgb(255, 0, 0), EffectEngine.colorAt(0, 60, 0, s))
        // x/L = 1/3 → hue 120° → green
        assertEquals(Rgb(0, 255, 0), EffectEngine.colorAt(20, 60, 0, s))
    }

    @Test
    fun hashIsStable() {
        assertEquals(0, EffectEngine.hash32(0, 0))
        assertEquals(HASH_3_7, EffectEngine.hash32(3, 7))
    }

    @Test
    fun paintUsesProvidedColour() {
        val s = ShowState(effect = Effect.PAINT, brightness = 255)
        assertEquals(Rgb(1, 2, 3), EffectEngine.colorAt(0, 10, 0, s, Rgb(1, 2, 3)))
        assertEquals(Rgb.BLACK, EffectEngine.colorAt(0, 10, 0, s, null))
    }

    @Test
    fun everyEffectSurvivesOddInputs() {
        for (e in Effect.entries) {
            for (len in listOf(0, 1, 150)) {
                val s = ShowState(effect = e, palette = listOf(Rgb.WHITE), speed = 10)
                EffectEngine.colorAt(0, len, -5000, s)
                EffectEngine.colorAt(len + 10, len, Long.MAX_VALUE / 4, s)
            }
        }
    }

    companion object {
        /** Cross-check value for the firmware's hash32 port. */
        const val HASH_3_7 = 260807386
    }
}
