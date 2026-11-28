package com.purcell.esp32lights.ui.schedule

import com.purcell.esp32lights.model.Trigger
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleFormatTest {
    @Test
    fun days() {
        assertEquals("Every day", describeDays((0..6).toSet()))
        assertEquals("Fri & Sat", describeDays(setOf(5, 6)))
        assertEquals("Weekdays", describeDays(setOf(1, 2, 3, 4, 5)))
        assertEquals("Weekends", describeDays(setOf(0, 6)))
        assertEquals("Mon, Wed, Fri", describeDays(setOf(5, 1, 3)))
        assertEquals("Sun", describeDays(setOf(0)))
        assertEquals("Never", describeDays(emptySet()))
    }

    @Test
    fun triggers() {
        assertEquals("8:00" to "PM", describeTrigger(Trigger.Time("20:00")))
        assertEquals("12:30" to "AM", describeTrigger(Trigger.Time("00:30")))
        assertEquals("12:00" to "PM", describeTrigger(Trigger.Time("12:00")))
        assertEquals("Sunset" to "", describeTrigger(Trigger.Sun("sunset", 0)))
        assertEquals("Sunset" to "−15 MIN", describeTrigger(Trigger.Sun("sunset", -15)))
        assertEquals("Sunrise" to "+30 MIN", describeTrigger(Trigger.Sun("sunrise", 30)))
    }

    @Test
    fun fades() {
        assertEquals("Instant", describeFade(0))
        assertEquals("Fade 10 min", describeFade(600000))
        assertEquals("Fade 5 min", describeFade(300000))
        assertEquals("Fade 1 min", describeFade(60000))
    }

    @Test
    fun minutesOfDay() {
        assertEquals(20 * 60, triggerMinutes(Trigger.Time("20:00"), sunsetMin = 17 * 60, sunriseMin = 7 * 60))
        assertEquals(17 * 60 - 15, triggerMinutes(Trigger.Sun("sunset", -15), sunsetMin = 17 * 60, sunriseMin = 7 * 60))
        assertEquals(7 * 60, triggerMinutes(Trigger.Sun("sunrise", 0), sunsetMin = 17 * 60, sunriseMin = 7 * 60))
    }
}
