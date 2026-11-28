package com.purcell.esp32lights.data

enum class OwnershipState { LOADING, CLAIMABLE, OWNER, NOT_OWNER }

/**
 * [ownerUid] is the value at /owner (null/blank = unclaimed); [loaded] is
 * whether that value has been read at least once.
 */
fun ownershipState(ownerUid: String?, myUid: String?, loaded: Boolean): OwnershipState = when {
    myUid == null || !loaded -> OwnershipState.LOADING
    ownerUid.isNullOrBlank() -> OwnershipState.CLAIMABLE
    ownerUid == myUid -> OwnershipState.OWNER
    else -> OwnershipState.NOT_OWNER
}

/** Shown on the Connecting screen when it takes longer than 10 s; null before that. */
fun connectingHint(elapsedMs: Long, lastError: String?): String? {
    if (elapsedMs < 10_000) return null
    val causes = "Check that the phone has internet, that the database rules from the README are published, " +
        "and that Anonymous sign-in is enabled in Firebase Authentication."
    return when {
        lastError == null -> "Still connecting… $causes"
        lastError.startsWith("sign-in") -> "Sign-in failed ($lastError). Enable the Anonymous provider in Firebase Authentication → Sign-in method."
        lastError.contains("denied", ignoreCase = true) ->
            "The database refused access ($lastError). Publish database.rules.json in the Firebase console (README → One-time setup)."
        else -> "Still connecting… ($lastError) $causes"
    }
}
