package com.purcell.esp32lights.ui.yard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purcell.esp32lights.data.BUILT_IN_SCENES
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.fence.FenceLayout
import com.purcell.esp32lights.fence.decodePaint
import com.purcell.esp32lights.fence.layoutFence
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.ShowState
import com.purcell.esp32lights.model.toShow
import com.purcell.esp32lights.ui.isUp
import com.purcell.esp32lights.ui.ticker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Quick scenes on the Yard, as in the mockup. */
val QUICK_SCENE_IDS = listOf("campfire", "aurora", "ocean", "party")

data class YardUi(
    val loaded: Boolean = false,
    val show: ShowState = ShowState(),
    val devices: List<Device> = emptyList(),
    val layout: FenceLayout = FenceLayout(emptyList(), 0),
    val paint: Map<String, List<Rgb?>> = emptyMap(),
    val onlineCount: Int = 0,
    val quickScenes: List<Scene> = BUILT_IN_SCENES.filter { it.id in QUICK_SCENE_IDS },
    val serverOffsetMs: Long = 0,
    val sceneName: String? = null,
)

/** /paint for every device, decoded to per-pixel colours. */
@OptIn(ExperimentalCoroutinesApi::class)
fun paintFor(repo: LightsRepository, devices: Flow<List<Device>>): Flow<Map<String, List<Rgb?>>> =
    devices.flatMapLatest { ds ->
        if (ds.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(ds.map { d -> repo.paint(d.chipId).onStart { emit(null) }.map { d.chipId to decodePaint(it, d.pixelCount) } }) {
                it.toMap()
            }
        }
    }

class YardViewModel(private val repo: LightsRepository) : ViewModel() {

    private val fence = combine(repo.devices, repo.fenceOrder.onStart { emit(emptyList()) }) { ds, order ->
        ds to layoutFence(ds, order)
    }

    val ui: StateFlow<YardUi> = combine(
        repo.show,
        fence,
        paintFor(repo, repo.devices),
        combine(repo.scenes.onStart { emit(emptyList()) }, repo.serverTimeOffsetMs.onStart { emit(0L) }, ticker(5_000)) { s, o, _ -> s to o },
    ) { show, (devices, layout), paint, (scenes, offset) ->
        val now = System.currentTimeMillis() + offset
        val byId = scenes.associateBy { it.id }
        YardUi(
            loaded = true,
            show = show,
            devices = devices,
            layout = layout,
            paint = paint,
            onlineCount = devices.count { it.isUp(now) },
            quickScenes = QUICK_SCENE_IDS.mapNotNull { id -> byId[id] ?: BUILT_IN_SCENES.firstOrNull { it.id == id } },
            serverOffsetMs = offset,
            sceneName = show.sceneId?.let { id -> byId[id]?.name ?: BUILT_IN_SCENES.firstOrNull { it.id == id }?.name },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YardUi())

    fun setPower(on: Boolean) = viewModelScope.launch { runCatching { repo.setPower(on) } }

    fun setBrightness(value: Int) = viewModelScope.launch { runCatching { repo.setBrightness(value) } }

    fun applyScene(scene: Scene) = viewModelScope.launch { runCatching { repo.applyShow(scene.toShow()) } }

    fun addDemo() = viewModelScope.launch { runCatching { repo.addDemoDevice() } }
}
