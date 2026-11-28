package com.purcell.esp32lights.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectingHintTest {
    @Test
    fun quietForTheFirstTenSeconds() {
        assertNull(connectingHint(elapsedMs = 9_999, lastError = "Permission denied"))
    }

    @Test
    fun listsLikelyCausesAfterTenSeconds() {
        val h = connectingHint(elapsedMs = 10_000, lastError = null)!!
        assertTrue(h.contains("internet"))
        assertTrue(h.contains("rules"))
        assertTrue(h.contains("Anonymous"))
    }

    @Test
    fun permissionErrorPointsAtRules() {
        val h = connectingHint(elapsedMs = 12_000, lastError = "Permission denied")!!
        assertTrue(h.startsWith("The database refused access"))
    }

    @Test
    fun signInErrorPointsAtAnonymousAuth() {
        val h = connectingHint(elapsedMs = 12_000, lastError = "sign-in: This operation is restricted to administrators only.")!!
        assertTrue(h.startsWith("Sign-in failed"))
    }
}
