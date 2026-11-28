package com.purcell.esp32lights.ui.schedule

import com.purcell.esp32lights.model.Trigger

/** 0 = Sunday … 6 = Saturday. */
val DAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

fun describeDays(days: Set<Int>): String {
    val d = days.filter { it in 0..6 }.toSortedSet()
    return when {
        d.isEmpty() -> "Never"
        d.size == 7 -> "Every day"
        d == setOf(1, 2, 3, 4, 5) -> "Weekdays"
        d == setOf(0, 6) -> "Weekends"
        d.size == 2 -> d.joinToString(" & ") { DAY_NAMES[it] }
        else -> d.joinToString(", ") { DAY_NAMES[it] }
    }
}

/** (big text, small text): Time("20:00") → ("8:00", "PM"); Sun("sunset", -15) → ("Sunset", "−15 MIN"). */
fun describeTrigger(t: Trigger): Pair<String, String> = when (t) {
    is Trigger.Time -> {
        val (h, m) = parseHm(t.time)
        val h12 = if (h % 12 == 0) 12 else h % 12
        "%d:%02d".format(h12, m) to if (h < 12) "AM" else "PM"
    }
    is Trigger.Sun -> {
        val name = if (t.event == "sunrise") "Sunrise" else "Sunset"
        val off = when {
            t.offsetMin == 0 -> ""
            t.offsetMin < 0 -> "−${-t.offsetMin} MIN"
            else -> "+${t.offsetMin} MIN"
        }
        name to off
    }
}

fun describeFade(ms: Int): String = if (ms <= 0) "Instant" else "Fade ${(ms + 30_000) / 60_000} min"

/** Minute of day the trigger fires, given today's sunset/sunrise minutes. */
fun triggerMinutes(t: Trigger, sunsetMin: Int, sunriseMin: Int): Int = when (t) {
    is Trigger.Time -> parseHm(t.time).let { (h, m) -> h * 60 + m }
    is Trigger.Sun -> (if (t.event == "sunrise") sunriseMin else sunsetMin) + t.offsetMin
}

private fun parseHm(s: String): Pair<Int, Int> {
    val parts = s.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 20
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    return h to m
}
