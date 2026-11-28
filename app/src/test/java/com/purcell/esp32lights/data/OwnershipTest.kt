package com.purcell.esp32lights.data

import org.junit.Assert.assertEquals
import org.junit.Test

class OwnershipTest {
    @Test
    fun notLoadedIsLoading() {
        assertEquals(OwnershipState.LOADING, ownershipState(null, "me", loaded = false))
        assertEquals(OwnershipState.LOADING, ownershipState("me", "me", loaded = false))
    }

    @Test
    fun noOwnerIsClaimable() {
        assertEquals(OwnershipState.CLAIMABLE, ownershipState(null, "me", loaded = true))
        assertEquals(OwnershipState.CLAIMABLE, ownershipState("", "me", loaded = true))
    }

    @Test
    fun ownerIsMe() {
        assertEquals(OwnershipState.OWNER, ownershipState("me", "me", loaded = true))
    }

    @Test
    fun someoneElseOwns() {
        assertEquals(OwnershipState.NOT_OWNER, ownershipState("other", "me", loaded = true))
    }

    @Test
    fun notSignedInYetIsLoading() {
        assertEquals(OwnershipState.LOADING, ownershipState("other", null, loaded = true))
    }
}
