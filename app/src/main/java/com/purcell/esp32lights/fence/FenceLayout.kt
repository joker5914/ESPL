package com.purcell.esp32lights.fence

import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.DeviceStatus
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.parseHex

data class Placed(val device: Device, val startIndex: Int)

data class FenceLayout(val placed: List<Placed>, val totalLength: Int)

val SIDES_IN_DRAW_ORDER = listOf("left", "back", "right", "front")

/** Offline after this long without a heartbeat (spec §7). */
const val OFFLINE_AFTER_MS = 90_000L

/**
 * Puts devices in fence order. Devices missing from [fenceOrder] are appended
 * in chipId order; ids with no device (and duplicates) are skipped. Gaps are
 * virtual pixels: they advance the index but are never rendered.
 */
fun layoutFence(devices: List<Device>, fenceOrder: List<String>): FenceLayout {
    val byId = devices.associateBy { it.chipId }
    val ordered = LinkedHashSet<String>()
    fenceOrder.filter { it in byId }.forEach { ordered += it }
    devices.map { it.chipId }.sorted().forEach { ordered += it }
    var cursor = 0
    val placed = ordered.map { id ->
        val d = byId.getValue(id)
        val start = cursor + d.gapBefore
        cursor = start + d.pixelCount
        Placed(d, start)
    }
    return FenceLayout(placed, cursor)
}

/** Global effect index of a local pixel, or -1 if [chipId] isn't on the fence. */
fun FenceLayout.globalIndex(chipId: String, localIndex: Int): Int {
    val p = placed.firstOrNull { it.device.chipId == chipId } ?: return -1
    val d = p.device
    return p.startIndex + if (d.reversed) d.pixelCount - 1 - localIndex else localIndex
}

/** Sections grouped by where they're drawn, each list in fence order. Always has all four keys. */
fun FenceLayout.bySide(): Map<String, List<Placed>> =
    SIDES_IN_DRAW_ORDER.associateWith { side -> placed.filter { it.device.side == side } }

/** Uses server time (phone clock + /.info/serverTimeOffset) so a wrong phone clock doesn't matter. */
fun isOnline(status: DeviceStatus, serverNowMs: Long): Boolean =
    status.lastSeen > 0 && serverNowMs - status.lastSeen <= OFFLINE_AFTER_MS

/** /paint hex string → one colour per pixel (null = unpainted/bad chunk). Always [pixelCount] long. */
fun decodePaint(hex: String?, pixelCount: Int): List<Rgb?> = List(pixelCount.coerceAtLeast(0)) { i ->
    val from = i * 6
    if (hex == null || from + 6 > hex.length) null else parseHex(hex.substring(from, from + 6))
}

/** 0–4 bars. RSSI 0 means "no reading yet" and shows 0 bars. */
fun signalBars(rssi: Int): Int = when {
    rssi >= 0 -> 0
    rssi >= -55 -> 4
    rssi >= -65 -> 3
    rssi >= -75 -> 2
    else -> 1
}

/** Virtual pixels for a gap of [metres] on a strip with [ledsPerM] LEDs per metre. */
fun gapPixels(metres: Double, ledsPerM: Int): Int =
    Math.round(metres.coerceAtLeast(0.0) * ledsPerM.coerceAtLeast(0)).toInt()

/** Worst-case draw per WS2812B pixel at full white. */
const val MA_PER_PIXEL_FULL_WHITE = 60

/** Brightness cap (%) the controller applies for full white to stay under [limitMa]. */
fun maxBrightnessPercent(limitMa: Int, pixels: Int): Int {
    val full = pixels * MA_PER_PIXEL_FULL_WHITE
    if (full <= 0 || limitMa >= full) return 100
    return Math.round(limitMa * 100.0 / full).toInt().coerceIn(0, 100)
}
