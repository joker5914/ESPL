package com.purcell.esp32lights.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.purcell.esp32lights.EsplApp
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.fence.isOnline
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.Effect
import com.purcell.esp32lights.model.ShowState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay

@Composable
fun repository(): LightsRepository = (LocalContext.current.applicationContext as EsplApp).repository

/** ViewModel bound to the app's single repository. */
@Composable
inline fun <reified VM : ViewModel> espViewModel(key: String? = null, crossinline create: (LightsRepository) -> VM): VM {
    val repo = repository()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(repo) } })
}

/** Demo controllers never heartbeat, so they always count as online. */
fun Device.isUp(serverNowMs: Long): Boolean = demo || isOnline(status, serverNowMs)

fun speedWord(speed: Int): String = when {
    speed <= 3 -> "slow"
    speed <= 7 -> "medium"
    else -> "fast"
}

/** "Flicker · slow" */
fun effectLabel(show: ShowState): String =
    if (show.effect == Effect.PAINT) "Paint · custom pixels" else "${show.effect.label} · ${speedWord(show.speed)}"

/** Emits Unit now and then every [periodMs] — for recomputing time-based state like "online". */
fun ticker(periodMs: Long): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(periodMs)
    }
}
