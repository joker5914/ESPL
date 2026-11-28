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
