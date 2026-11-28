package com.purcell.esp32lights.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purcell.esp32lights.data.BUILT_IN_SCENES
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.Schedule
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScheduleUi(
    val loaded: Boolean = false,
    val schedules: List<Schedule> = emptyList(),
    val scenes: List<Scene> = BUILT_IN_SCENES,
    val devices: List<Device> = emptyList(),
    val location: Pair<Double, Double>? = null,
) {
    val hasRealController: Boolean get() = devices.any { !it.demo }
}

class ScheduleViewModel(private val repo: LightsRepository) : ViewModel() {
    val ui: StateFlow<ScheduleUi> = combine(
        repo.schedules,
        repo.scenes.onStart { emit(BUILT_IN_SCENES) },
        repo.devices.onStart { emit(emptyList()) },
        repo.location.onStart { emit(null) },
    ) { schedules, scenes, devices, location ->
        ScheduleUi(true, schedules, scenes.ifEmpty { BUILT_IN_SCENES }, devices, location)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduleUi())

    fun save(s: Schedule) = viewModelScope.launch { runCatching { repo.saveSchedule(s) } }

    fun delete(id: String) = viewModelScope.launch { runCatching { repo.deleteSchedule(id) } }

    fun setEnabled(s: Schedule, on: Boolean) = save(s.copy(enabled = on))

    fun setLocation(lat: Double, lon: Double) = viewModelScope.launch { runCatching { repo.setLocation(lat, lon) } }
}
