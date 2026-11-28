package com.purcell.esp32lights.data

import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseUser
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.DeviceStatus
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.Schedule
import com.purcell.esp32lights.model.ShowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

private const val TAG = "ESPL"

private class DbCancelled(val error: DatabaseError) : Exception(error.message)

/**
 * RTDB-backed repository. Listeners attach only after anonymous sign-in, and
 * re-attach after a permission error (e.g. before this phone has claimed
 * ownership) so screens recover without a restart.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseLightsRepository(private val scope: CoroutineScope) : LightsRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseDatabase.getInstance()
    private val root: DatabaseReference = db.reference

    private val _myUid = MutableStateFlow(auth.currentUser?.uid)
    override val myUid: StateFlow<String?> = _myUid

    private val _account = MutableStateFlow(accountOf(auth.currentUser))
    override val account: StateFlow<Account> = _account

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError

    init {
        // Linking doesn't always fire this, so sign-in paths also call publish().
        auth.addAuthStateListener { publish(it.currentUser) }
    }

    private fun publish(user: FirebaseUser?) {
        _account.value = accountOf(user)
        _myUid.value = user?.uid
    }

    private fun accountOf(user: FirebaseUser?): Account = when {
        user == null -> Account.NONE
        user.isAnonymous -> Account(AccountKind.ANONYMOUS, user.uid, null)
        else -> Account(AccountKind.GOOGLE, user.uid, user.email ?: user.providerData.firstNotNullOfOrNull { it.email })
    }

    override suspend fun signInWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val current = auth.currentUser
        if (current != null && current.isAnonymous) {
            try {
                // Same uid afterwards, so an anonymous owner keeps ownership.
                current.linkWithCredential(credential).await()
                current.reload().await()
            } catch (e: FirebaseAuthUserCollisionException) {
                // This Google account already exists (e.g. after a reinstall): switch to it.
                auth.signInWithCredential(e.updatedCredential ?: credential).await()
            }
        } else {
            auth.signInWithCredential(credential).await()
        }
        publish(auth.currentUser)
    }

    override suspend fun signOut() {
        auth.signOut()
        publish(null)
    }

    /** Raw snapshot flow for [path]; null value when the node is missing. */
    private fun valueFlow(ref: DatabaseReference): Flow<DataSnapshot> = callbackFlow {
        val l = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                close(DbCancelled(error))
            }
        }
        ref.addValueEventListener(l)
        awaitClose { ref.removeEventListener(l) }
    }

    /** Authenticated, self-healing listener at [path], shared while observed. */
    private fun <T> authed(path: String, map: (DataSnapshot) -> T): Flow<T> =
        _myUid.filterNotNull()
            .flatMapLatest { valueFlow(root.child(path)) }
            .retryWhen { cause, _ ->
                Log.w(TAG, "Listener on /$path stopped: ${cause.message}; retrying")
                _lastError.value = cause.message
                delay(3_000)
                true
            }
            .map(map)
            .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    @Suppress("UNCHECKED_CAST")
    private fun DataSnapshot.asMap(): Map<String, Any?>? = value as? Map<String, Any?>

    private val ownerFlow: Flow<String?> = authed("owner") { _lastError.value = null; it.value as? String }

    override val ownership: Flow<OwnershipState> =
        combine(_myUid, ownerFlow) { me, owner -> ownershipState(owner, me, loaded = true) }

    override val connected: Flow<Boolean> =
        valueFlow(db.getReference(".info/connected"))
            .map { it.value as? Boolean ?: false }
            .retryWhen { _, _ -> delay(3_000); true }
            .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    override val serverTimeOffsetMs: Flow<Long> =
        valueFlow(db.getReference(".info/serverTimeOffset"))
            .map { (it.value as? Number)?.toLong() ?: 0L }
            .retryWhen { _, _ -> delay(3_000); true }
            .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    override val show: Flow<ShowState> = authed("show") { showFromMap(it.asMap()) }

    override val scenes: Flow<List<Scene>> = authed("scenes") { snap ->
        snap.children.mapNotNull { c ->
            val key = c.key ?: return@mapNotNull null
            @Suppress("UNCHECKED_CAST")
            sceneFromMap(key, c.value as? Map<String, Any?>)
        }.sortedWith(sceneOrder)
    }

    override val schedules: Flow<List<Schedule>> = authed("schedules") { snap ->
        snap.children.mapNotNull { c ->
            val key = c.key ?: return@mapNotNull null
            @Suppress("UNCHECKED_CAST")
            scheduleFromMap(key, c.value as? Map<String, Any?>)
        }
    }

    override val devices: Flow<List<Device>> = authed("devices") { snap ->
        snap.children.mapNotNull { c ->
            val key = c.key ?: return@mapNotNull null
            @Suppress("UNCHECKED_CAST")
            deviceFromMap(key, c.value as? Map<String, Any?>)
        }
    }

    override val fenceOrder: Flow<List<String>> = authed("config/fenceOrder") { stringListFromAny(it.value) }

    override val location: Flow<Pair<Double, Double>?> = authed("config/location") { locationFromMap(it.asMap()) }

    private val paintFlows = mutableMapOf<String, Flow<String?>>()

    override fun paint(chipId: String): Flow<String?> = synchronized(paintFlows) {
        paintFlows.getOrPut(chipId) { authed("paint/$chipId") { it.value as? String } }
    }

    private fun requireUid(): String = checkNotNull(_myUid.value) { "Not signed in yet" }

    override suspend fun claimOwnership() {
        try {
            root.child("owner").setValue(requireUid()).await()
        } catch (e: Exception) {
            _lastError.value = "claim: ${e.message}"
            throw e
        }
    }

    override suspend fun seedScenesIfNeeded() {
        val existing = root.child("scenes").get().await().children.mapNotNull { it.key }.toSet()
        if (!needsSeed(existing)) return
        val updates = BUILT_IN_SCENES.associate { "scenes/${it.id}" to sceneToMap(it) }
        root.updateChildren(updates).await()
    }

    override suspend fun applyShow(show: ShowState) {
        val m = showToMap(show).toMutableMap()
        m["startedAt"] = ServerValue.TIMESTAMP
        root.child("show").setValue(m).await()
    }

    override suspend fun setBrightness(value: Int) {
        root.child("show/brightness").setValue(value.coerceIn(0, 255)).await()
    }

    override suspend fun setPower(on: Boolean) {
        root.child("show/power").setValue(on).await()
    }

    override suspend fun saveScene(scene: Scene): String {
        val id = scene.id.ifBlank { root.child("scenes").push().key!! }
        root.child("scenes/$id").setValue(sceneToMap(scene.copy(id = id))).await()
        return id
    }

    override suspend fun deleteScene(id: String) {
        if (BUILT_IN_SCENES.any { it.id == id }) return
        val builtIn = root.child("scenes/$id/builtIn").get().await().value as? Boolean ?: false
        if (builtIn) return
        root.child("scenes/$id").removeValue().await()
    }

    override suspend fun saveSchedule(schedule: Schedule): String {
        val id = schedule.id.ifBlank { root.child("schedules").push().key!! }
        root.child("schedules/$id").setValue(scheduleToMap(schedule.copy(id = id))).await()
        return id
    }

    override suspend fun deleteSchedule(id: String) {
        root.child("schedules/$id").removeValue().await()
    }

    override suspend fun saveDevice(device: Device) {
        val updates = mutableMapOf<String, Any?>()
        deviceConfigToMap(device).forEach { (k, v) -> updates["devices/${device.chipId}/$k"] = v }
        if (device.uid.isNotBlank()) updates["deviceUids/${device.uid}"] = true
        root.updateChildren(updates).await()
    }

    override suspend fun removeDevice(chipId: String) {
        val uid = root.child("devices/$chipId/uid").get().await().value as? String
        val order = stringListFromAny(root.child("config/fenceOrder").get().await().value)
        val updates = mutableMapOf<String, Any?>(
            "devices/$chipId" to null,
            "paint/$chipId" to null,
            "config/fenceOrder" to order.filter { it != chipId },
        )
        if (!uid.isNullOrBlank()) updates["deviceUids/$uid"] = null
        root.updateChildren(updates).await()
    }

    override suspend fun setFenceOrder(order: List<String>) {
        root.child("config/fenceOrder").setValue(order.distinct()).await()
    }

    override suspend fun setPaint(chipId: String, hex: String) {
        root.updateChildren(
            mapOf(
                "paint/$chipId" to hex,
                "show/effect" to "paint",
                "show/sceneId" to null,
                "show/power" to true,
            ),
        ).await()
    }

    override suspend fun sendCommand(chipId: String, command: String) {
        require(command == "identify" || command == "restart") { "Unknown command $command" }
        root.child("devices/$chipId/commands/$command").setValue(ServerValue.TIMESTAMP).await()
    }

    override suspend fun addDemoDevice(): String {
        val devicesSnap = root.child("devices").get().await()
        val demoCount = devicesSnap.children.count { it.child("demo").value == true }
        val existing = devicesSnap.children.mapNotNull { it.key }.toSet()
        var id: String
        do {
            id = "demo-%04x".format(Random.nextInt(0x10000))
        } while (id in existing)
        val slot = DEMO_SLOTS[demoCount % DEMO_SLOTS.size]
        val device = Device(
            chipId = id,
            name = "Demo — ${slot.first}",
            side = slot.second,
            pixelCount = slot.third,
            demo = true,
            status = DeviceStatus(online = true, rssi = -58, fw = "demo"),
        )
        val order = stringListFromAny(root.child("config/fenceOrder").get().await().value)
        val updates = mutableMapOf<String, Any?>()
        deviceConfigToMap(device).forEach { (k, v) -> updates["devices/$id/$k"] = v }
        updates["devices/$id/status"] = mapOf(
            "online" to true,
            "lastSeen" to ServerValue.TIMESTAMP,
            "rssi" to -58,
            "ip" to "demo",
            "fw" to "demo",
            "uptimeS" to 0,
            "freeHeap" to 0,
        )
        updates["config/fenceOrder"] = order.filter { it in existing } + id
        root.updateChildren(updates).await()
        return id
    }

    override suspend fun setLocation(lat: Double, lon: Double) {
        root.child("config/location").setValue(mapOf("lat" to lat, "lon" to lon)).await()
    }

    private companion object {
        val DEMO_SLOTS = listOf(
            Triple("Left", "left", 40),
            Triple("Back", "back", 70),
            Triple("Right", "right", 40),
        )
        val BUILT_IN_ORDER = BUILT_IN_SCENES.map { it.id }
        val sceneOrder = compareBy<Scene>(
            { if (it.id in BUILT_IN_ORDER) BUILT_IN_ORDER.indexOf(it.id) else Int.MAX_VALUE },
            { it.name.lowercase() },
        )
    }
}
