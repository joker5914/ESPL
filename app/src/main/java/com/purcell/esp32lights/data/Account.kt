package com.purcell.esp32lights.data

/** How this phone is signed in to Firebase. ANONYMOUS only exists on installs from before Google sign-in. */
enum class AccountKind { NONE, ANONYMOUS, GOOGLE }

data class Account(val kind: AccountKind, val uid: String?, val email: String?) {
    companion object {
        val NONE = Account(AccountKind.NONE, null, null)
    }
}

enum class RootScreen { SIGN_IN, LOADING, NOT_OWNER, APP }

/**
 * Ownership is tied to a Google account so it survives reinstalls. An old anonymous
 * session is sent to sign-in too: linking it to Google keeps its uid, so an
 * anonymous owner stays the owner.
 */
fun rootScreen(account: AccountKind, ownership: OwnershipState): RootScreen = when (account) {
    AccountKind.NONE, AccountKind.ANONYMOUS -> RootScreen.SIGN_IN
    AccountKind.GOOGLE -> when (ownership) {
        OwnershipState.LOADING, OwnershipState.CLAIMABLE -> RootScreen.LOADING
        OwnershipState.OWNER -> RootScreen.APP
        OwnershipState.NOT_OWNER -> RootScreen.NOT_OWNER
    }
}

fun shouldClaim(account: AccountKind, ownership: OwnershipState): Boolean =
    account == AccountKind.GOOGLE && ownership == OwnershipState.CLAIMABLE

enum class SignInFailure { CANCELLED, NO_ACCOUNT, FIREBASE, OTHER }

/** What to tell the person when Google sign-in fails; null when they just closed the picker. */
fun signInErrorText(failure: SignInFailure, message: String?): String? = when {
    failure == SignInFailure.CANCELLED -> null
    failure == SignInFailure.NO_ACCOUNT ->
        "No Google account found on this phone. Add a Google account in Android Settings → Passwords & accounts, then try again."
    message?.contains("Developer console", ignoreCase = true) == true || message?.contains("28444") == true ->
        "Google sign-in isn't set up for this app yet. Add the app's SHA-1 fingerprint in Firebase → Project settings → Your apps. ($message)"
    failure == SignInFailure.FIREBASE && (
        message?.contains("not allowed", ignoreCase = true) == true ||
            message?.contains("not enabled", ignoreCase = true) == true ||
            message?.contains("CONFIGURATION_NOT_FOUND") == true
        ) ->
        "Google sign-in is turned off for this project. Enable Google in Firebase → Authentication → Sign-in method. ($message)"
    else -> "Sign-in didn't work: ${message ?: "unknown error"}. Check your internet connection and try again."
}
