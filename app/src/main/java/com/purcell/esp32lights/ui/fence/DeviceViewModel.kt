package com.purcell.esp32lights.ui.fence

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.ui.ticker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DeviceUi(
    val loaded: Boolean = false,
    val device: Device? = null,
    val serverNowMs: Long = 0,
)

class DeviceViewModel(private val repo: LightsRepository, private val chipId: String) : ViewModel() {

    val ui: StateFlow<DeviceUi> = combine(
        repo.devices,
        repo.serverTimeOffsetMs.onStart { emit(0L) },
        ticker(2_000),
    ) { devices, offset, _ ->
        DeviceUi(true, devices.firstOrNull { it.chipId == chipId }, System.currentTimeMillis() + offset)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeviceUi())

    fun save(device: Device) = viewModelScope.launch { runCatching { repo.saveDevice(device) } }

    fun command(cmd: String) = viewModelScope.launch { runCatching { repo.sendCommand(chipId, cmd) } }

    fun remove(onDone: () -> Unit) = viewModelScope.launch {
        runCatching { repo.removeDevice(chipId) }
        onDone()
    }
}
