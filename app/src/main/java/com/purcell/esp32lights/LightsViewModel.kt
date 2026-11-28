package com.purcell.esp32lights

import android.util.Log
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.ktx.auth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.ktx.database
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * RTDB schema: /lights/{espDeviceId}/pixel_{pixelIndex} -> AddressableLight
 */
class LightsViewModel : ViewModel() {

    private val lightsRef: DatabaseReference = Firebase.database.reference.child("lights")

    private val _lights = MutableStateFlow<List<AddressableLight>>(emptyList())
    val lights: StateFlow<List<AddressableLight>> = _lights.asStateFlow()

    private val listener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
            val parsed = snapshot.children.flatMap { espNode ->
                espNode.children.mapNotNull { pixelNode ->
                    pixelNode.getValue(AddressableLight::class.java)
                }
            }
            _lights.value = parsed.sortedWith(
                compareBy<AddressableLight> { it.espDeviceId }.thenBy { it.pixelIndex }
            )
        }

        override fun onCancelled(error: DatabaseError) {
            Log.e(TAG, "Lights listener cancelled: ${error.message}")
        }
    }
    private var listening = false

    init {
        val auth = Firebase.auth
        if (auth.currentUser == null) {
            auth.signInAnonymously()
                .addOnSuccessListener { attachListener() }
                .addOnFailureListener { Log.e(TAG, "Anonymous sign-in failed", it) }
        } else {
            attachListener()
        }
    }

    private fun attachListener() {
        if (listening) return
        listening = true
        lightsRef.addValueEventListener(listener)
    }

    private fun pixelRef(light: AddressableLight): DatabaseReference =
        pixelRef(light.espDeviceId, light.pixelIndex)

    private fun pixelRef(espId: String, index: Int): DatabaseReference =
        lightsRef.child(espId).child("pixel_$index")

    fun toggleLight(light: AddressableLight, isOn: Boolean) {
        pixelRef(light).child("isOn").setValue(isOn)
    }

    fun updateColor(light: AddressableLight, r: Int, g: Int, b: Int) {
        val update = mapOf<String, Any>(
            "red" to r.coerceIn(0, 255),
            "green" to g.coerceIn(0, 255),
            "blue" to b.coerceIn(0, 255),
            "isOn" to true
        )
        pixelRef(light).updateChildren(update)
    }

    fun addSampleLight(name: String, espId: String, index: Int) {
        val safeEspId = espId.trim().replace(Regex("[.$#\\[\\]/]"), "-").ifEmpty { "esp01-01" }
        val safeIndex = index.coerceAtLeast(0)
        val light = AddressableLight(
            id = "${safeEspId}_pixel_$safeIndex",
            name = name.trim().ifEmpty { "Unnamed Light" },
            espDeviceId = safeEspId,
            pixelIndex = safeIndex
        )
        pixelRef(safeEspId, safeIndex).setValue(light)
    }

    override fun onCleared() {
        if (listening) lightsRef.removeEventListener(listener)
        super.onCleared()
    }

    private companion object {
        const val TAG = "LightsViewModel"
    }
}
