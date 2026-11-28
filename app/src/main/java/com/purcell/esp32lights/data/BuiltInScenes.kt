package com.purcell.esp32lights.data

import com.purcell.esp32lights.model.Direction
import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.parseHex

private fun scene(
    id: String, name: String, tag: String, effect: Effect, speed: Int,
    direction: Direction, brightness: Int, vararg hex: String,
) = Scene(id, name, tag, effect, hex.map { requireNotNull(parseHex(it)) }, speed, direction, brightness, builtIn = true)

/** Seeded into /scenes on first run. Order is the display order. */
val BUILT_IN_SCENES: List<Scene> = listOf(
    scene("campfire", "Campfire", "chill", Effect.FLICKER, 4, Direction.FORWARD, 200, "#FF4E1A", "#FF8A2B", "#FFB347", "#FF6B35"),
    scene("aurora", "Aurora", "chill", Effect.WAVE, 3, Direction.REVERSE, 190, "#3CFFB4", "#29D3FF", "#7A5CFF", "#B04CFF"),
    scene("ocean", "Ocean Drift", "chill", Effect.BREATHE, 2, Direction.FORWARD, 180, "#0A6CFF", "#19B5FF", "#5EF0FF", "#2A7BFF"),
    scene("dinner", "Dinner Glow", "chill", Effect.SOLID, 1, Direction.FORWARD, 160, "#FFC98A", "#FFD8A8"),
    scene("party", "Party", "party", Effect.CHASE, 8, Direction.FORWARD, 255, "#FF2E88", "#FFD60A", "#2EF2FF", "#8A2EFF"),
    scene("lightning", "Lightning", "party", Effect.STROBE, 9, Direction.FORWARD, 255, "#FFFFFF", "#9AD8FF"),
    scene("candycane", "Candy Cane", "holiday", Effect.CHASE, 5, Direction.FORWARD, 220, "#FF2B3A", "#FFFFFF", "#2BD96B"),
    scene("haunted", "Haunted", "holiday", Effect.SPARKLE, 4, Direction.FORWARD, 200, "#FF7A00", "#8A2EFF", "#3DFF6E"),
)

private val BUILT_IN_IDS = BUILT_IN_SCENES.map { it.id }.toSet()

/** True only when none of the built-in scenes exist yet (so seeding happens once). */
fun needsSeed(existingSceneIds: Set<String>): Boolean = existingSceneIds.none { it in BUILT_IN_IDS }
