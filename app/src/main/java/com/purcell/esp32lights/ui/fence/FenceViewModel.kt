package com.purcell.esp32lights.ui.fence

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.fence.FenceLayout
import com.purcell.esp32lights.fence.decodePaint
import com.purcell.esp32lights.fence.layoutFence
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.toHexBare
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FenceUi(
    val loaded: Boolean = false,
    val layout: FenceLayout = FenceLayout(emptyList(), 0),
    val selected: String? = null,
    val serverOffsetMs: Long = 0,
) {
    val devices: List<Device> get() = layout.placed.map { it.device }
    val selectedDevice: Device? get() = devices.firstOrNull { it.chipId == selected }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FenceViewModel(private val repo: LightsRepository) : ViewModel() {

    private val selectedId = MutableStateFlow<String?>(null)

    val ui: StateFlow<FenceUi> = combine(
        repo.devices,
        repo.fenceOrder.onStart { emit(emptyList()) },
        selectedId,
        repo.serverTimeOffsetMs.onStart { emit(0L) },
    ) { devices, order, sel, offset ->
        val layout = layoutFence(devices, order)
        val chosen = sel?.takeIf { id -> devices.any { it.chipId == id } } ?: layout.placed.firstOrNull()?.device?.chipId
        FenceUi(true, layout, chosen, offset)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FenceUi())

    /** Pixels of the selected device as shown in the paint grid (local edits win until written). */
    private val _paint = MutableStateFlow<List<Rgb?>>(emptyList())
    val paint: StateFlow<List<Rgb?>> = _paint

    private var pendingWrite: Job? = null

    init {
        ui.flatMapLatest { u ->
            val d = u.selectedDevice
            if (d == null) flowOf(d to null) else repo.paint(d.chipId).onStart { emit(null) }.let { f ->
                combine(flowOf(d), f) { dev, hex -> dev to hex }
            }
        }.onEach { (d, hex) ->
            // Don't clobber taps that haven't been written yet.
            if (pendingWrite?.isActive != true) _paint.value = if (d == null) emptyList() else decodePaint(hex, d.pixelCount)
        }.launchIn(viewModelScope)
    }

    fun select(chipId: String) {
        pendingWrite?.cancel()
        selectedId.value = chipId
    }

    fun paintPixel(index: Int, color: Rgb) {
        val cur = _paint.value
        if (index !in cur.indices) return
        _paint.value = cur.toMutableList().also { it[index] = color }
        scheduleWrite()
    }

    fun fillAll(color: Rgb) {
        _paint.value = List(_paint.value.size) { color }
        scheduleWrite()
    }

    private fun scheduleWrite() {
        val chip = ui.value.selected ?: return
        pendingWrite?.cancel()
        pendingWrite = viewModelScope.launch {
            delay(150)
            val hex = _paint.value.joinToString("") { (it ?: Rgb.BLACK).toHexBare() }
            runCatching { repo.setPaint(chip, hex) }
        }
    }

    fun move(chipId: String, delta: Int) = viewModelScope.launch {
        val ids = ui.value.devices.map { it.chipId }.toMutableList()
        val i = ids.indexOf(chipId)
        val j = i + delta
        if (i < 0 || j !in ids.indices) return@launch
        ids.add(j, ids.removeAt(i))
        runCatching { repo.setFenceOrder(ids) }
    }

    fun addDemo() = viewModelScope.launch {
        runCatching { repo.addDemoDevice() }.onSuccess { selectedId.value = it }
    }
}
