package com.purcell.esp32lights.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTest {
    @Test
    fun nobodySignedInSeesSignIn() {
        for (o in OwnershipState.entries) assertEquals(RootScreen.SIGN_IN, rootScreen(AccountKind.NONE, o))
    }

    @Test
    fun anonymousSessionMustLinkGoogleEvenWhenOwner() {
        // Linking keeps the same uid, so an anonymous owner stays owner after signing in.
        for (o in OwnershipState.entries) assertEquals(RootScreen.SIGN_IN, rootScreen(AccountKind.ANONYMOUS, o))
    }

    @Test
    fun googleAccountFollowsOwnership() {
        assertEquals(RootScreen.LOADING, rootScreen(AccountKind.GOOGLE, OwnershipState.LOADING))
        assertEquals(RootScreen.LOADING, rootScreen(AccountKind.GOOGLE, OwnershipState.CLAIMABLE))
        assertEquals(RootScreen.APP, rootScreen(AccountKind.GOOGLE, OwnershipState.OWNER))
        assertEquals(RootScreen.NOT_OWNER, rootScreen(AccountKind.GOOGLE, OwnershipState.NOT_OWNER))
    }

    @Test
    fun onlyAGoogleAccountClaimsOwnership() {
        assertTrue(shouldClaim(AccountKind.GOOGLE, OwnershipState.CLAIMABLE))
        assertEquals(false, shouldClaim(AccountKind.ANONYMOUS, OwnershipState.CLAIMABLE))
        assertEquals(false, shouldClaim(AccountKind.GOOGLE, OwnershipState.OWNER))
    }

    @Test
    fun cancellingTheGooglePickerIsSilent() {
        assertNull(signInErrorText(SignInFailure.CANCELLED, "User cancelled"))
    }

    @Test
    fun noAccountOnPhoneSaysSo() {
        assertTrue(signInErrorText(SignInFailure.NO_ACCOUNT, null)!!.contains("Add a Google account"))
    }

    @Test
    fun providerDisabledPointsAtFirebaseConsole() {
        val t = signInErrorText(SignInFailure.FIREBASE, "This operation is not allowed. You must enable this service in the console.")!!
        assertTrue(t.contains("Authentication → Sign-in method"))
    }

    @Test
    fun developerConsoleErrorPointsAtFingerprint() {
        val t = signInErrorText(SignInFailure.OTHER, "[28444] Developer console is not set up correctly.")!!
        assertTrue(t.contains("SHA-1"))
    }
}
