package com.purcell.esp32lights.data

import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.Schedule
import com.purcell.esp32lights.model.ShowState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface LightsRepository {
    val myUid: StateFlow<String?>
    /** Who is signed in; ownership is tied to a Google account so it survives reinstalls. */
    val account: StateFlow<Account>
    /** Most recent sign-in or listener error, cleared when /owner loads. Shown on a slow Connecting screen. */
    val lastError: StateFlow<String?>
    val ownership: Flow<OwnershipState>
    /** /.info/connected */
    val connected: Flow<Boolean>
    /** /.info/serverTimeOffset — add to System.currentTimeMillis() for server time. */
    val serverTimeOffsetMs: Flow<Long>
    val show: Flow<ShowState>
    val scenes: Flow<List<Scene>>
    val schedules: Flow<List<Schedule>>
    val devices: Flow<List<Device>>
    val fenceOrder: Flow<List<String>>
    /** /config/location as (lat, lon), or null when not set yet. */
    val location: Flow<Pair<Double, Double>?>
    fun paint(chipId: String): Flow<String?>

    /** Signs in with a Google ID token, upgrading an anonymous session in place (same uid). */
    suspend fun signInWithGoogle(idToken: String)
    suspend fun signOut()
    suspend fun claimOwnership()
    suspend fun seedScenesIfNeeded()
    /** Writes /show with startedAt = server time. */
    suspend fun applyShow(show: ShowState)
    suspend fun setBrightness(value: Int)
    suspend fun setPower(on: Boolean)
    /** A blank id gets a new push() id. */
    suspend fun saveScene(scene: Scene): String
    /** Refuses built-in scenes. */
    suspend fun deleteScene(id: String)
    /** A blank id gets a new push() id. */
    suspend fun saveSchedule(schedule: Schedule): String
    suspend fun deleteSchedule(id: String)
    /** Config fields only, never status. */
    suspend fun saveDevice(device: Device)
    /** Deletes /devices/{id} and /paint/{id}, and removes it from fenceOrder. */
    suspend fun removeDevice(chipId: String)
    suspend fun setFenceOrder(order: List<String>)
    /** Writes /paint/{chipId} and switches /show/effect to "paint". */
    suspend fun setPaint(chipId: String, hex: String)
    /** "identify" | "restart" — writes a server timestamp. */
    suspend fun sendCommand(chipId: String, command: String)
    /** Creates a fake controller for testing without hardware. Returns its chipId. */
    suspend fun addDemoDevice(): String
    suspend fun setLocation(lat: Double, lon: Double)
}
