package com.purcell.esp32lights.model

import kotlin.math.roundToInt

data class Rgb(val r: Int, val g: Int, val b: Int) {
    companion object {
        val BLACK = Rgb(0, 0, 0)
        val WHITE = Rgb(255, 255, 255)
    }
}

/** Multiplies each channel by [f], rounding and clamping to 0..255. */
fun Rgb.scale(f: Double): Rgb {
    fun ch(v: Int) = (v * f).roundToInt().coerceIn(0, 255)
    return Rgb(ch(r), ch(g), ch(b))
}

enum class Effect(val key: String, val label: String) {
    CHASE("chase", "Chase"),
    BREATHE("breathe", "Breathe"),
    SPARKLE("sparkle", "Sparkle"),
    WAVE("wave", "Wave"),
    FLICKER("flicker", "Flicker"),
    STROBE("strobe", "Strobe"),
    RAINBOW("rainbow", "Rainbow"),
    SOLID("solid", "Solid"),
    PAINT("paint", "Paint");

    companion object {
        fun fromKey(key: String?): Effect = entries.firstOrNull { it.key == key } ?: SOLID
    }
}

enum class Direction(val key: String) {
    FORWARD("forward"),
    REVERSE("reverse"),
    CENTER("center");

    companion object {
        fun fromKey(key: String?): Direction = entries.firstOrNull { it.key == key } ?: FORWARD
    }
}

val DEFAULT_PALETTE = listOf(Rgb(255, 201, 138))

data class ShowState(
    val power: Boolean = true,
    val brightness: Int = 180,
    val effect: Effect = Effect.SOLID,
    val palette: List<Rgb> = DEFAULT_PALETTE,
    val speed: Int = 5,
    val direction: Direction = Direction.FORWARD,
    val sceneId: String? = null,
    val startedAt: Long = 0,
    val fadeMs: Int = 0,
)

data class Scene(
    val id: String,
    val name: String,
    val tag: String,
    val effect: Effect,
    val palette: List<Rgb>,
    val speed: Int,
    val direction: Direction,
    val brightness: Int,
    val builtIn: Boolean,
)

sealed interface Trigger {
    data class Time(val time: String) : Trigger
    data class Sun(val event: String /* "sunset" | "sunrise" */, val offsetMin: Int) : Trigger
}

sealed interface ScheduleAction {
    data class ApplyScene(val sceneId: String) : ScheduleAction
    data object Off : ScheduleAction
}

data class Schedule(
    val id: String,
    val enabled: Boolean,
    val trigger: Trigger,
    val days: Set<Int>,
    val action: ScheduleAction,
    val fadeMs: Int,
)

data class DeviceStatus(
    val online: Boolean = false,
    val lastSeen: Long = 0,
    val rssi: Int = 0,
    val ip: String = "",
    val fw: String = "",
    val uptimeS: Long = 0,
    val freeHeap: Int = 0,
)

data class Device(
    val chipId: String,
    val name: String,
    val side: String = "back",
    val pixelCount: Int = 0,
    val gapBefore: Int = 0,
    val reversed: Boolean = false,
    val maxMilliamps: Int = 3000,
    val uid: String = "",
    val demo: Boolean = false,
    val status: DeviceStatus = DeviceStatus(),
)

/** The show this scene plays; startedAt is filled in by the repository with server time. */
fun Scene.toShow(): ShowState = ShowState(
    power = true,
    brightness = brightness,
    effect = effect,
    palette = palette,
    speed = speed,
    direction = direction,
    sceneId = id,
)
