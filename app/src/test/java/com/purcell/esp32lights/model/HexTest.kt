package com.purcell.esp32lights.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HexTest {
    @Test
    fun parsesWithAndWithoutHash() {
        assertEquals(Rgb(255, 78, 26), parseHex("#FF4E1A"))
        assertEquals(Rgb(255, 78, 26), parseHex("ff4e1a"))
    }

    @Test
    fun rejectsGarbage() {
        assertNull(parseHex("#GGG"))
        assertNull(parseHex(""))
        assertNull(parseHex(null))
        assertNull(parseHex("#GGGGGG"))
    }

    @Test
    fun roundTrips() {
        assertEquals("#5EE7FF", Rgb(94, 231, 255).toHex())
    }

    @Test
    fun scaleClampsAndRounds() {
        assertEquals(Rgb(100, 50, 25), Rgb(200, 100, 50).scale(0.5))
        assertEquals(Rgb(255, 255, 0), Rgb(200, 255, 0).scale(2.0))
    }
}
