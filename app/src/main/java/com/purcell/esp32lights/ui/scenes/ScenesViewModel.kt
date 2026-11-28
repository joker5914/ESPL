package com.purcell.esp32lights.ui.scenes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purcell.esp32lights.data.BUILT_IN_SCENES
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.ShowState
import com.purcell.esp32lights.model.toShow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScenesUi(
    val scenes: List<Scene> = BUILT_IN_SCENES,
    val show: ShowState = ShowState(),
    val serverOffsetMs: Long = 0,
)

class ScenesViewModel(private val repo: LightsRepository) : ViewModel() {
    val ui: StateFlow<ScenesUi> = combine(
        repo.scenes.onStart { emit(BUILT_IN_SCENES) },
        repo.show.onStart { emit(ShowState()) },
        repo.serverTimeOffsetMs.onStart { emit(0L) },
    ) { scenes, show, offset ->
        ScenesUi(scenes.ifEmpty { BUILT_IN_SCENES }, show, offset)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScenesUi())

    fun apply(scene: Scene) = viewModelScope.launch { runCatching { repo.applyShow(scene.toShow()) } }

    fun rename(scene: Scene, name: String) = viewModelScope.launch {
        if (!scene.builtIn && name.isNotBlank()) runCatching { repo.saveScene(scene.copy(name = name.trim())) }
    }

    fun delete(scene: Scene) = viewModelScope.launch {
        if (!scene.builtIn) runCatching { repo.deleteScene(scene.id) }
    }
}
