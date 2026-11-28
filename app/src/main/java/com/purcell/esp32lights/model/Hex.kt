package com.purcell.esp32lights.model

private val HEX6 = Regex("^#?([0-9a-fA-F]{6})$")

/** Parses `#RRGGBB` or `RRGGBB` (any case). Returns null for anything else. */
fun parseHex(s: String?): Rgb? {
    val m = HEX6.matchEntire(s?.trim() ?: return null) ?: return null
    val v = m.groupValues[1].toInt(16)
    return Rgb((v shr 16) and 0xFF, (v shr 8) and 0xFF, v and 0xFF)
}

/** `#RRGGBB`, uppercase. */
fun Rgb.toHex(): String = "#%02X%02X%02X".format(r, g, b)

/** `RRGGBB`, uppercase, no hash — the per-pixel format used in /paint. */
fun Rgb.toHexBare(): String = "%02X%02X%02X".format(r, g, b)
