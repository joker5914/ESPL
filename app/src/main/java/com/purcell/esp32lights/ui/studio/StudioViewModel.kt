package com.purcell.esp32lights.ui.studio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.model.Direction
import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.ShowState
import com.purcell.esp32lights.model.parseHex
import com.purcell.esp32lights.model.toShow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private fun pal(vararg hex: String) = hex.map { requireNotNull(parseHex(it)) }

val PALETTE_PRESETS: List<Pair<String, List<Rgb>>> = listOf(
    "Neon" to pal("#FF2E88", "#2EF2FF", "#8A2EFF"),
    "Ember" to pal("#FF4E1A", "#FFB347", "#FF8A2B"),
    "Tide" to pal("#0A6CFF", "#5EF0FF", "#19B5FF"),
    "Forest" to pal("#3DFF6E", "#3CFFB4", "#B6FF3D"),
)

val STUDIO_EFFECTS = Effect.entries.filter { it != Effect.PAINT }

class StudioViewModel(private val repo: LightsRepository) : ViewModel() {

    private val _draft = MutableStateFlow(ShowState(effect = Effect.CHASE, palette = PALETTE_PRESETS[0].second))
    val draft: StateFlow<ShowState> = _draft.asStateFlow()

    val serverOffsetMs: StateFlow<Long> = repo.serverTimeOffsetMs.onStart { emit(0L) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    init {
        // Start from whatever is on the fence now.
        viewModelScope.launch {
            runCatching { repo.show.first() }.getOrNull()?.let { s ->
                _draft.value = s.copy(effect = if (s.effect == Effect.PAINT) Effect.SOLID else s.effect, startedAt = 0)
            }
        }
    }

    fun setEffect(e: Effect) = _draft.update { it.copy(effect = e) }
    fun setPalette(p: List<Rgb>) = _draft.update { it.copy(palette = p.take(6).ifEmpty { it.palette }) }
    fun setSpeed(s: Int) = _draft.update { it.copy(speed = s.coerceIn(1, 10)) }
    fun setDirection(d: Direction) = _draft.update { it.copy(direction = d) }

    fun send() = viewModelScope.launch {
        runCatching { repo.applyShow(_draft.value.copy(sceneId = null, power = true)) }
    }

    fun saveAsScene(name: String) = viewModelScope.launch {
        val d = _draft.value
        val scene = Scene(
            id = "", name = name.trim(), tag = "custom", effect = d.effect, palette = d.palette,
            speed = d.speed, direction = d.direction, brightness = d.brightness, builtIn = false,
        )
        runCatching {
            val id = repo.saveScene(scene)
            repo.applyShow(scene.copy(id = id).toShow())
        }
    }

    private inline fun MutableStateFlow<ShowState>.update(f: (ShowState) -> ShowState) {
        value = f(value)
    }
}
