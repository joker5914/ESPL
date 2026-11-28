package com.purcell.esp32lights.fence

import com.purcell.esp32lights.effects.EffectEngine
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.DeviceStatus
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.ShowState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FenceLayoutTest {
    private val l = Device("l", "Left", side = "left", pixelCount = 40)
    private val b = Device("b", "Back", side = "back", pixelCount = 70)
    private val r = Device("r", "Right", side = "right", pixelCount = 40)

    private fun starts(f: FenceLayout) = f.placed.map { it.device.chipId to it.startIndex }

    @Test
    fun continuousRun() {
        val f = layoutFence(listOf(r, l, b), listOf("l", "b", "r"))
        assertEquals(listOf("l" to 0, "b" to 40, "r" to 110), starts(f))
        assertEquals(150, f.totalLength)
    }

    @Test
    fun gateAddsVirtualPixels() {
        val f = layoutFence(listOf(l, b.copy(gapBefore = 30), r), listOf("l", "b", "r"))
        assertEquals(listOf("l" to 0, "b" to 70, "r" to 140), starts(f))
        assertEquals(180, f.totalLength)
    }

    @Test
    fun gapBeforeFirstSection() {
        val f = layoutFence(listOf(l.copy(gapBefore = 5)), listOf("l"))
        assertEquals(5, f.placed.single().startIndex)
        assertEquals(45, f.totalLength)
    }

    @Test
    fun reversedSection() {
        val f = layoutFence(listOf(l, b.copy(reversed = true), r), listOf("l", "b", "r"))
        assertEquals(109, f.globalIndex("b", 0))
        assertEquals(40, f.globalIndex("b", 69))
        assertEquals(5, f.globalIndex("l", 5))
        assertEquals(-1, f.globalIndex("nope", 0))
    }

    @Test
    fun missingFromOrderAppended() {
        val f = layoutFence(listOf(r, l, b), listOf("b"))
        assertEquals(listOf("b" to 0, "l" to 70, "r" to 110), starts(f))
    }

    @Test
    fun unknownIdSkipped() {
        val f = layoutFence(listOf(l), listOf("x", "l", "l"))
        assertEquals(listOf("l" to 0), starts(f))
    }

    @Test
    fun emptyFence() {
        val f = layoutFence(emptyList(), emptyList())
        assertEquals(0, f.totalLength)
        assertTrue(f.placed.isEmpty())
        assertTrue(f.bySide().values.all { it.isEmpty() })
        EffectEngine.colorAt(0, 0, 0, ShowState())
    }

    @Test
    fun zeroPixelSection() {
        val f = layoutFence(listOf(l, b.copy(pixelCount = 0, gapBefore = 10), r), listOf("l", "b", "r"))
        assertEquals(listOf("l" to 0, "b" to 50, "r" to 50), starts(f))
        assertEquals(90, f.totalLength)
    }

    @Test
    fun bySideKeepsOrder() {
        val b2 = Device("a", "Back 2", side = "back", pixelCount = 10)
        val f = layoutFence(listOf(b2, b), listOf("b", "a"))
        assertEquals(listOf("b", "a"), f.bySide().getValue("back").map { it.device.chipId })
        assertEquals(setOf("left", "back", "right", "front"), f.bySide().keys)
    }

    @Test
    fun onlineThreshold() {
        val st = DeviceStatus(online = true, lastSeen = 1_000_000)
        assertTrue(isOnline(st, 1_090_000))
        assertFalse(isOnline(st, 1_090_001))
        assertFalse(isOnline(DeviceStatus(), 1_000))
    }

    @Test
    fun decodePaintPadsAndTruncates() {
        assertEquals(listOf(Rgb(255, 0, 0), null, null), decodePaint("FF0000GGGGGG", 3))
        assertEquals(2, decodePaint("FF0000FF0000FF0000FF0000", 2).size)
        assertEquals(listOf<Rgb?>(null, null), decodePaint(null, 2))
        assertEquals(emptyList<Rgb?>(), decodePaint("FF0000", 0))
    }

    @Test
    fun signalBarsFromRssi() {
        assertEquals(4, signalBars(-50))
        assertEquals(4, signalBars(-55))
        assertEquals(3, signalBars(-60))
        assertEquals(2, signalBars(-70))
        assertEquals(1, signalBars(-80))
        assertEquals(0, signalBars(0))
    }

    @Test
    fun gapPixelsFromMetres() {
        assertEquals(30, gapPixels(1.0, 30))
        assertEquals(0, gapPixels(0.0, 30))
        assertEquals(75, gapPixels(1.25, 60))
        assertEquals(0, gapPixels(-2.0, 30))
    }

    @Test
    fun powerCap() {
        assertEquals(71, maxBrightnessPercent(limitMa = 3000, pixels = 70))
        assertEquals(100, maxBrightnessPercent(limitMa = 5000, pixels = 70))
        assertEquals(100, maxBrightnessPercent(limitMa = 500, pixels = 0))
    }
}
