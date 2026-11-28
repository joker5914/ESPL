package com.purcell.esp32lights.ui.fence

import java.util.Locale

/** "45 s ago", "3 min ago"… [thenMs]/[nowMs] are server time; 0 means never. */
fun ago(thenMs: Long, nowMs: Long): String {
    if (thenMs <= 0) return "never"
    val s = ((nowMs - thenMs) / 1000).coerceAtLeast(0)
    return when {
        s < 10 -> "just now"
        s < 60 -> "$s s ago"
        s < 3_600 -> "${s / 60} min ago"
        s < 86_400 -> "${s / 3_600} h ago"
        else -> "${s / 86_400} d ago"
    }
}

/** "3 d 7 h", "5 h 12 min", "12 min". */
fun uptime(seconds: Long): String {
    if (seconds <= 0) return "—"
    val d = seconds / 86_400
    val h = (seconds % 86_400) / 3_600
    val m = (seconds % 3_600) / 60
    return when {
        d > 0 -> "$d d $h h"
        h > 0 -> "$h h $m min"
        else -> "$m min"
    }
}

/** Milliamps → amps with one decimal: 4200 → "4.2". */
fun amps(ma: Int): String = String.format(Locale.US, "%.1f", ma / 1000.0)
