package com.purcell.esp32lights

import androidx.compose.ui.graphics.Color
import com.google.firebase.database.PropertyName

/**
 * One addressable LED, stored at /lights/{espDeviceId}/pixel_{pixelIndex}.
 *
 * All properties are `var` with defaults so Firebase RTDB can deserialize via the
 * implicit no-arg constructor. `isOn` needs explicit @PropertyName annotations: Firebase
 * would otherwise derive the JSON key "on" from the Kotlin getter `isOn()`.
 */
data class AddressableLight(
    var id: String = "",
    var name: String = "Unnamed Light",
    var espDeviceId: String = "esp01-01",
    var pixelIndex: Int = 0,
    @get:PropertyName("isOn") @set:PropertyName("isOn")
    var isOn: Boolean = true,
    var red: Int = 255,
    var green: Int = 255,
    var blue: Int = 255,
    var brightness: Int = 255
) {
    fun toComposeColor(): Color = Color(
        red = red.coerceIn(0, 255),
        green = green.coerceIn(0, 255),
        blue = blue.coerceIn(0, 255)
    )
}
