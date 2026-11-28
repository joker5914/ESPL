package com.purcell.esp32lights.data

import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.Rgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInScenesTest {
    @Test
    fun hasEightUniqueIds() {
        assertEquals(8, BUILT_IN_SCENES.size)
        assertEquals(8, BUILT_IN_SCENES.map { it.id }.toSet().size)
        assertTrue(BUILT_IN_SCENES.all { it.builtIn })
        assertEquals(
            listOf("campfire", "aurora", "ocean", "dinner", "party", "lightning", "candycane", "haunted"),
            BUILT_IN_SCENES.map { it.id },
        )
    }

    @Test
    fun campfireMatchesSpec() {
        val c = BUILT_IN_SCENES.first { it.id == "campfire" }
        assertEquals(Effect.FLICKER, c.effect)
        assertEquals(4, c.palette.size)
        assertEquals(Rgb(255, 78, 26), c.palette.first())
        assertEquals(4, c.speed)
        assertEquals(200, c.brightness)
    }

    @Test
    fun seedsOnlyWhenEmpty() {
        assertTrue(needsSeed(emptySet()))
        assertFalse(needsSeed(setOf("party")))
        assertTrue(needsSeed(setOf("my-custom")))
    }
}
