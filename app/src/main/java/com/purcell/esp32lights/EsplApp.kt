package com.purcell.esp32lights

import android.app.Application
import com.google.firebase.database.FirebaseDatabase
import com.purcell.esp32lights.data.FirebaseLightsRepository
import com.purcell.esp32lights.data.LightsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

class EsplApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var repository: LightsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        // Must happen before any other database use.
        FirebaseDatabase.getInstance().setPersistenceEnabled(true)
        repository = FirebaseLightsRepository(appScope)
    }
}
