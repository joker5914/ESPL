package com.purcell.esp32lights.ui.yard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.GlowDot
import com.purcell.esp32lights.ui.components.Icons24
import com.purcell.esp32lights.ui.components.LineIcon
import com.purcell.esp32lights.ui.components.Panel
import com.purcell.esp32lights.ui.components.YardMap
import com.purcell.esp32lights.ui.components.rememberServerNow
import com.purcell.esp32lights.ui.effectLabel
import com.purcell.esp32lights.ui.espViewModel
import com.purcell.esp32lights.ui.theme.Esp
import java.time.LocalTime
import kotlin.math.roundToInt

fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
fun YardScreen(onOpenScenes: () -> Unit, onOpenFence: () -> Unit) {
    val vm = espViewModel { YardViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 28.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Eyebrow("ESPL · Backyard")
                Text(greeting(LocalTime.now().hour), style = MaterialTheme.typography.headlineLarge)
            }
            if (ui.devices.isNotEmpty()) OnlinePill(ui.onlineCount, ui.devices.size)
        }

        if (!ui.loaded) {
            YardMapPlaceholder()
        } else if (ui.devices.isEmpty()) {
            EmptyYard(onAddDemo = vm::addDemo, onSetUp = onOpenFence)
        } else {
            LiveYard(ui)
        }

        PowerAndBrightness(
            on = ui.show.power,
            brightness = ui.show.brightness,
            onPower = { vm.setPower(!ui.show.power) },
            onBrightness = vm::setBrightness,
        )

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Quick scenes", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "See all",
                style = MaterialTheme.typography.bodyMedium,
                color = Esp.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onOpenScenes)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ui.quickScenes.forEach { s ->
                QuickScene(s, selected = ui.show.sceneId == s.id, onClick = { vm.applyScene(s) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun OnlinePill(online: Int, total: Int) {
    val all = online == total
    val c = if (all) Esp.Online else if (online == 0) Esp.Danger else Esp.Warning
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.1f))
            .border(1.dp, c.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(c))
        Text("$online of $total online", style = MaterialTheme.typography.bodySmall, color = c)
    }
}

@Composable
private fun LiveYard(ui: YardUi) {
    val now = rememberServerNow(ui.serverOffsetMs)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Eyebrow("Live · top-down", Modifier.weight(1f))
            Eyebrow("${ui.layout.placed.sumOf { it.device.pixelCount }} px")
        }
        YardMap(ui.layout, ui.show, { now.value }, ui.paint) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val name = when {
                    !ui.show.power -> "Lights off"
                    ui.sceneName != null -> ui.sceneName
                    else -> "Custom look"
                }
                Text(name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    if (ui.show.power) effectLabel(ui.show) else "Tap power to restore",
                    style = MaterialTheme.typography.labelMedium,
                    color = Esp.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun YardMapPlaceholder() {
    Panel(Modifier.fillMaxWidth().height(300.dp), corner = 28.dp) {}
}

@Composable
private fun EmptyYard(onAddDemo: () -> Unit, onSetUp: () -> Unit) {
    Panel(Modifier.fillMaxWidth(), corner = 28.dp, padding = 24.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(7) { i -> GlowDot(com.purcell.esp32lights.model.Rgb(0x5E, 0xE7, 0xFF).let { if (i % 2 == 0) it else com.purcell.esp32lights.model.Rgb.BLACK }, 7.dp) }
        }
        Text("No controllers yet", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Add a demo controller to try every screen now, or set up a real one when your boards are flashed.",
            style = MaterialTheme.typography.bodyMedium,
            color = Esp.TextSecondary,
        )
        EspButton("Add demo controller", onAddDemo, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
        EspButton("Set up a controller", onSetUp, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PowerAndBrightness(on: Boolean, brightness: Int, onPower: () -> Unit, onBrightness: (Int) -> Unit) {
    // Local slider value while dragging; written to Firebase on release.
    var dragging by remember { mutableStateOf(false) }
    var local by remember { mutableFloatStateOf(brightness / 255f) }
    LaunchedEffect(brightness) { if (!dragging) local = brightness / 255f }
    val pct = (local * 100).roundToInt()

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(if (on) Esp.AccentSoft else Esp.Panel)
                .border(1.dp, if (on) Esp.AccentBorder else Esp.Border, RoundedCornerShape(24.dp))
                .semantics {
                    contentDescription = "Lights power"
                    stateDescription = if (on) "On" else "Off"
                }
                .clickable(role = Role.Switch, onClick = onPower),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(Icons24.POWER, if (on) Esp.Accent else Esp.TextSecondary, size = 28.dp, strokeWidth = 2.2f)
        }
        Panel(Modifier.weight(1f), padding = 14.dp, corner = 24.dp) {
            Row {
                Text("Brightness", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("$pct%", style = MaterialTheme.typography.labelLarge, color = Esp.Accent)
            }
            Slider(
                value = local,
                onValueChange = { dragging = true; local = it },
                onValueChangeFinished = { dragging = false; onBrightness((local * 255).roundToInt()) },
                colors = SliderDefaults.colors(
                    thumbColor = Esp.Accent,
                    activeTrackColor = Esp.Accent,
                    inactiveTrackColor = Esp.BorderStrong,
                ),
                modifier = Modifier.height(28.dp).semantics { contentDescription = "Brightness" },
            )
        }
    }
}

@Composable
private fun QuickScene(scene: Scene, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) Esp.Accent.copy(alpha = 0.10f) else Esp.Panel)
            .border(1.dp, if (selected) Esp.Accent.copy(alpha = 0.55f) else Esp.Border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            scene.palette.take(4).forEach { GlowDot(it, 7.dp) }
        }
        Text(scene.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, textAlign = TextAlign.Center)
        Spacer(Modifier.width(0.dp))
    }
}
