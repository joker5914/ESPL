package com.purcell.esp32lights.data

import com.purcell.esp32lights.model.DEFAULT_PALETTE
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.DeviceStatus
import com.purcell.esp32lights.model.Direction
import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.Schedule
import com.purcell.esp32lights.model.ScheduleAction
import com.purcell.esp32lights.model.ShowState
import com.purcell.esp32lights.model.Trigger
import com.purcell.esp32lights.model.parseHex
import com.purcell.esp32lights.model.toHex

// RTDB hands back Long/Double for numbers, List or Map for arrays, and anything
// at all if someone edits the console by hand. Every reader here tolerates that.

private fun Any?.asLong(): Long? = when (this) {
    is Long -> this
    is Int -> toLong()
    is Double -> if (isFinite()) toLong() else null
    is Float -> if (isFinite()) toLong() else null
    else -> null
}

private fun Any?.asInt(): Int? =
    asLong()?.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())?.toInt()

private fun Any?.asDouble(): Double? = (this as? Number)?.toDouble()?.takeIf { it.isFinite() }
private fun Any?.asBool(): Boolean? = this as? Boolean
private fun Any?.asStr(): String? = this as? String

@Suppress("UNCHECKED_CAST")
private fun Any?.asMap(): Map<String, Any?>? = this as? Map<String, Any?>

/** RTDB arrays arrive as List, or as Map with numeric keys when sparse. */
private fun Any?.asList(): List<Any?>? = when (this) {
    is List<*> -> this
    is Map<*, *> -> entries
        .mapNotNull { (k, v) -> (k as? String)?.toIntOrNull()?.let { it to v } }
        .sortedBy { it.first }
        .map { it.second }
    else -> null
}

fun paletteFromAny(v: Any?): List<Rgb> {
    val parsed = v.asList()?.mapNotNull { parseHex(it.asStr()) }?.take(6).orEmpty()
    return parsed.ifEmpty { DEFAULT_PALETTE }
}

fun paletteToList(p: List<Rgb>): List<String> = p.map { it.toHex() }

fun showFromMap(m: Map<String, Any?>?): ShowState {
    val d = ShowState()
    if (m == null) return d
    return ShowState(
        power = m["power"].asBool() ?: d.power,
        brightness = m["brightness"].asInt()?.coerceIn(0, 255) ?: d.brightness,
        effect = Effect.fromKey(m["effect"].asStr()),
        palette = paletteFromAny(m["palette"]),
        speed = m["speed"].asInt()?.coerceIn(1, 10) ?: d.speed,
        direction = Direction.fromKey(m["direction"].asStr()),
        sceneId = m["sceneId"].asStr(),
        startedAt = m["startedAt"].asLong() ?: d.startedAt,
        fadeMs = m["fadeMs"].asInt()?.coerceIn(0, 600_000) ?: d.fadeMs,
    )
}

fun showToMap(s: ShowState): Map<String, Any?> = mapOf(
    "power" to s.power,
    "brightness" to s.brightness,
    "effect" to s.effect.key,
    "palette" to paletteToList(s.palette),
    "speed" to s.speed,
    "direction" to s.direction.key,
    "sceneId" to s.sceneId,
    "startedAt" to s.startedAt,
    "fadeMs" to s.fadeMs,
)

fun sceneFromMap(id: String, m: Map<String, Any?>?): Scene {
    val mm = m.orEmpty()
    return Scene(
        id = id,
        name = mm["name"].asStr()?.takeIf { it.isNotBlank() } ?: id,
        tag = mm["tag"].asStr() ?: "custom",
        effect = Effect.fromKey(mm["effect"].asStr()),
        palette = paletteFromAny(mm["palette"]),
        speed = mm["speed"].asInt()?.coerceIn(1, 10) ?: 5,
        direction = Direction.fromKey(mm["direction"].asStr()),
        brightness = mm["brightness"].asInt()?.coerceIn(0, 255) ?: 180,
        builtIn = mm["builtIn"].asBool() ?: false,
    )
}

fun sceneToMap(s: Scene): Map<String, Any?> = mapOf(
    "name" to s.name,
    "tag" to s.tag,
    "effect" to s.effect.key,
    "palette" to paletteToList(s.palette),
    "speed" to s.speed,
    "direction" to s.direction.key,
    "brightness" to s.brightness,
    "builtIn" to s.builtIn,
)

private val TIME_RE = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

fun scheduleFromMap(id: String, m: Map<String, Any?>?): Schedule {
    val mm = m.orEmpty()
    val tm = mm["trigger"].asMap().orEmpty()
    val trigger = when (val type = tm["type"].asStr()) {
        "sunset", "sunrise" -> Trigger.Sun(type, tm["offsetMin"].asInt()?.coerceIn(-180, 180) ?: 0)
        else -> Trigger.Time(tm["time"].asStr()?.takeIf { TIME_RE.matches(it) } ?: "20:00")
    }
    val am = mm["action"].asMap().orEmpty()
    val sceneId = am["sceneId"].asStr()
    val action = if (am["type"].asStr() == "scene" && !sceneId.isNullOrBlank()) {
        ScheduleAction.ApplyScene(sceneId)
    } else {
        ScheduleAction.Off
    }
    val days = mm["days"].asList()?.mapNotNull { it.asInt() }?.filter { it in 0..6 }?.toSet()
        ?: (0..6).toSet()
    return Schedule(
        id = id,
        enabled = mm["enabled"].asBool() ?: false,
        trigger = trigger,
        days = days,
        action = action,
        fadeMs = mm["fadeMs"].asInt()?.coerceIn(0, 600_000) ?: 0,
    )
}

fun scheduleToMap(s: Schedule): Map<String, Any?> = mapOf(
    "enabled" to s.enabled,
    "trigger" to when (val t = s.trigger) {
        is Trigger.Time -> mapOf("type" to "time", "time" to t.time)
        is Trigger.Sun -> mapOf("type" to t.event, "offsetMin" to t.offsetMin)
    },
    "days" to s.days.sorted(),
    "action" to when (val a = s.action) {
        is ScheduleAction.ApplyScene -> mapOf("type" to "scene", "sceneId" to a.sceneId)
        ScheduleAction.Off -> mapOf("type" to "off")
    },
    "fadeMs" to s.fadeMs,
)

private val SIDES = setOf("left", "back", "right", "front")

fun deviceFromMap(chipId: String, m: Map<String, Any?>?): Device {
    val mm = m.orEmpty()
    val st = mm["status"].asMap().orEmpty()
    return Device(
        chipId = chipId,
        name = mm["name"].asStr()?.takeIf { it.isNotBlank() } ?: chipId,
        side = mm["side"].asStr()?.takeIf { it in SIDES } ?: "back",
        pixelCount = mm["pixelCount"].asInt()?.coerceIn(0, 1000) ?: 0,
        gapBefore = mm["gapBefore"].asInt()?.coerceIn(0, 10_000) ?: 0,
        reversed = mm["reversed"].asBool() ?: false,
        maxMilliamps = mm["maxMilliamps"].asInt()?.coerceIn(100, 60_000) ?: 3000,
        uid = mm["uid"].asStr() ?: "",
        demo = mm["demo"].asBool() ?: false,
        status = DeviceStatus(
            online = st["online"].asBool() ?: false,
            lastSeen = st["lastSeen"].asLong() ?: 0,
            rssi = st["rssi"].asInt() ?: 0,
            ip = st["ip"].asStr() ?: "",
            fw = st["fw"].asStr() ?: "",
            uptimeS = st["uptimeS"].asLong() ?: 0,
            freeHeap = st["freeHeap"].asInt() ?: 0,
        ),
    )
}

/** Config fields only — status is written by the device, never by the app. */
fun deviceConfigToMap(d: Device): Map<String, Any?> = mapOf(
    "name" to d.name,
    "side" to d.side,
    "pixelCount" to d.pixelCount,
    "gapBefore" to d.gapBefore,
    "reversed" to d.reversed,
    "maxMilliamps" to d.maxMilliamps,
    "uid" to d.uid,
    "demo" to d.demo,
)

fun locationFromMap(m: Map<String, Any?>?): Pair<Double, Double>? {
    if (m == null) return null
    val lat = m["lat"].asDouble() ?: return null
    val lon = m["lon"].asDouble() ?: return null
    return lat to lon
}

fun stringListFromAny(v: Any?): List<String> = v.asList()?.mapNotNull { it.asStr() }.orEmpty()
