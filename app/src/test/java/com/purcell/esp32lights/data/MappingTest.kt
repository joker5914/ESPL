package com.purcell.esp32lights.data

import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.Direction
import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.Schedule
import com.purcell.esp32lights.model.ScheduleAction
import com.purcell.esp32lights.model.ShowState
import com.purcell.esp32lights.model.Trigger
import com.purcell.esp32lights.model.toShow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MappingTest {
    @Test
    fun nullMapGivesDefaults() {
        assertEquals(ShowState(), showFromMap(null))
    }

    @Test
    fun readsDoublesAndLongs() {
        val s = showFromMap(mapOf("brightness" to 200.0, "speed" to 7L))
        assertEquals(200, s.brightness)
        assertEquals(7, s.speed)
    }

    @Test
    fun clampsAndDropsBadPalette() {
        val s = showFromMap(mapOf("brightness" to 999L, "speed" to 0L, "palette" to listOf("#FF0000", "nope")))
        assertEquals(255, s.brightness)
        assertEquals(1, s.speed)
        assertEquals(listOf(Rgb(255, 0, 0)), s.palette)
    }

    @Test
    fun emptyPaletteFallsBack() {
        assertEquals(ShowState().palette, showFromMap(mapOf("palette" to emptyList<String>())).palette)
    }

    @Test
    fun paletteCappedAtSix() {
        val hex = List(8) { "#0000%02X".format(it) }
        assertEquals(6, showFromMap(mapOf("palette" to hex)).palette.size)
    }

    @Test
    fun unknownEffectIsSolid() {
        assertEquals(Effect.SOLID, showFromMap(mapOf("effect" to "laser")).effect)
    }

    @Test
    fun wrongTypesUseDefaults() {
        val s = showFromMap(mapOf("brightness" to "loud", "power" to "yes", "palette" to "#FF0000", "startedAt" to null))
        assertEquals(ShowState(), s)
    }

    @Test
    fun showRoundTrip() {
        val s = ShowState(
            power = false, brightness = 77, effect = Effect.WAVE,
            palette = listOf(Rgb(1, 2, 3), Rgb(250, 0, 9)), speed = 9,
            direction = Direction.CENTER, sceneId = "aurora", startedAt = 123456L, fadeMs = 5000,
        )
        assertEquals(s, showFromMap(showToMap(s)))
    }

    @Test
    fun scheduleSunsetRoundTrip() {
        val sch = Schedule("x1", true, Trigger.Sun("sunset", -15), setOf(5, 6), ScheduleAction.ApplyScene("party"), 600000)
        assertEquals(sch, scheduleFromMap("x1", scheduleToMap(sch)))
        val t = scheduleFromMap("x2", mapOf("trigger" to mapOf("type" to "time", "time" to "20:00")))
        assertEquals(Trigger.Time("20:00"), t.trigger)
    }

    @Test
    fun scheduleOffRoundTrip() {
        val sch = Schedule("o", false, Trigger.Time("23:30"), setOf(0, 1, 2, 3, 4, 5, 6), ScheduleAction.Off, 0)
        assertEquals(sch, scheduleFromMap("o", scheduleToMap(sch)))
    }

    @Test
    fun deviceMissingStatusIsOffline() {
        val d = deviceFromMap("a3f9c2", mapOf("name" to "Back fence", "pixelCount" to 70L))
        assertFalse(d.status.online)
        assertEquals(70, d.pixelCount)
        assertEquals("Back fence", d.name)
    }

    @Test
    fun deviceRoundTripConfig() {
        val d = Device("c1", "Left", side = "left", pixelCount = 40, gapBefore = 30, reversed = true, maxMilliamps = 2500, uid = "u1", demo = true)
        assertEquals(d, deviceFromMap("c1", deviceConfigToMap(d)))
        assertFalse(deviceConfigToMap(d).containsKey("status"))
    }

    @Test
    fun sceneRoundTrip() {
        val sc = com.purcell.esp32lights.model.Scene("s", "Mine", "custom", Effect.CHASE, listOf(Rgb(9, 9, 9)), 3, Direction.REVERSE, 100, false)
        assertEquals(sc, sceneFromMap("s", sceneToMap(sc)))
    }

    @Test
    fun sceneToShowCarriesId() {
        val c = BUILT_IN_SCENES.first()
        val s = c.toShow()
        assertEquals("campfire", s.sceneId)
        assertEquals(c.effect, s.effect)
        assertEquals(c.palette, s.palette)
        assertEquals(c.speed, s.speed)
        assertEquals(c.brightness, s.brightness)
        assertEquals(c.direction, s.direction)
        assertEquals(true, s.power)
    }
}
