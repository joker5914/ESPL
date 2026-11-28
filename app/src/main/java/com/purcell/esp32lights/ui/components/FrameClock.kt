package com.purcell.esp32lights.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis

/** Server-time clock ticking once per frame (phone clock + /.info/serverTimeOffset). */
@Composable
fun rememberServerNow(offsetMs: Long): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis() + offsetMs) }
    LaunchedEffect(offsetMs) {
        while (true) {
            withFrameMillis { state.longValue = System.currentTimeMillis() + offsetMs }
        }
    }
    return state
}
