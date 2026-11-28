package com.purcell.esp32lights.ui.fence

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceFormatTest {
    @Test
    fun agoText() {
        assertEquals("never", ago(0, 1_000_000))
        assertEquals("just now", ago(1_000_000, 1_003_000))
        assertEquals("45 s ago", ago(1_000_000, 1_045_000))
        assertEquals("3 min ago", ago(1_000_000, 1_000_000 + 3 * 60_000 + 10_000))
        assertEquals("2 h ago", ago(1_000_000, 1_000_000 + 2 * 3_600_000))
        assertEquals("4 d ago", ago(1_000_000, 1_000_000 + 4 * 86_400_000L))
        assertEquals("just now", ago(2_000_000, 1_000_000)) // device clock ahead
    }

    @Test
    fun uptimeText() {
        assertEquals("3 d 7 h", uptime(3 * 86_400L + 7 * 3_600L + 59))
        assertEquals("5 h 12 min", uptime(5 * 3_600L + 12 * 60L))
        assertEquals("12 min", uptime(12 * 60L + 5))
        assertEquals("—", uptime(0))
    }

    @Test
    fun ampsText() {
        assertEquals("4.2", amps(4200))
        assertEquals("0.5", amps(500))
    }
}
