package com.purcell.esp32lights.ui.fence

import com.purcell.esp32lights.ui.components.espSliderColors
import com.purcell.esp32lights.ui.components.espSwitchColors
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purcell.esp32lights.fence.MA_PER_PIXEL_FULL_WHITE
import com.purcell.esp32lights.fence.gapPixels
import com.purcell.esp32lights.fence.maxBrightnessPercent
import com.purcell.esp32lights.fence.signalBars
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.Chip
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.IconSquare
import com.purcell.esp32lights.ui.components.Icons24
import com.purcell.esp32lights.ui.components.LineIcon
import com.purcell.esp32lights.ui.components.Panel
import com.purcell.esp32lights.ui.espViewModel
import com.purcell.esp32lights.ui.isUp
import com.purcell.esp32lights.ui.scenes.espFieldColors
import com.purcell.esp32lights.ui.theme.Esp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private const val DEFAULT_LEDS_PER_M = 30

@Composable
fun DeviceScreen(chipId: String, onBack: () -> Unit) {
    val vm = espViewModel(key = "device-$chipId") { DeviceViewModel(it, chipId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val d = ui.device

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconSquare(Icons24.BACK, "Back to fence", onBack)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Eyebrow(if (d?.demo == true) "Demo controller" else "Controller")
                Text(d?.name ?: "Controller", style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            !ui.loaded -> Unit
            d == null -> {
                Text("This controller was removed.", style = MaterialTheme.typography.bodyLarge, color = Esp.TextSecondary)
                EspButton("Back to fence", onBack)
            }
            else -> DeviceBody(d, ui.serverNowMs, vm, onBack)
        }
    }
}

@Composable
private fun DeviceBody(d: Device, now: Long, vm: DeviceViewModel, onBack: () -> Unit) {
    val up = d.isUp(now)
    val rssi = if (d.demo) -58 else d.status.rssi
    val bars = signalBars(rssi)

    Panel(Modifier.fillMaxWidth(), padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val c = if (up) Esp.Online else Esp.Danger
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(c.copy(alpha = 0.1f)).border(1.dp, c.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) { LineIcon(Icons24.CHIP, c, size = 26.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (up) "Online" else "Offline", style = MaterialTheme.typography.titleSmall, color = c)
                Text(
                    if (d.demo) "Demo · always online" else "Last heartbeat ${ago(d.status.lastSeen, now)} · up ${uptime(d.status.uptimeS)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Esp.TextSecondary,
                )
            }
            Row(
                Modifier.height(22.dp).semantics { contentDescription = "Signal strength $bars of 4" },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                listOf(6, 11, 16, 22).forEachIndexed { i, h ->
                    Box(Modifier.width(5.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(if (i < bars) Esp.Online else Esp.BorderStrong))
                }
            }
        }
    }

    val tiles = listOf(
        "Chip ID" to d.chipId,
        "Firmware" to (if (d.demo) "demo" else d.status.fw.ifBlank { "—" }),
        "Wi-Fi" to (if (d.demo) "demo · −58 dBm" else "${d.status.ip.ifBlank { "—" }} · ${if (rssi != 0) "$rssi dBm" else "—"}"),
        "Pixels" to "${d.pixelCount} · WS2812B",
    )
    tiles.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (k, v) ->
                Panel(Modifier.weight(1f), corner = 18.dp, padding = 12.dp) {
                    Text(k, style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
                    Text(v, style = MaterialTheme.typography.labelLarge.copy(letterSpacing = MaterialTheme.typography.bodySmall.letterSpacing), color = Esp.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    PlacementEditor(d, onSave = vm::save)
    PowerLimit(d, onSave = vm::save)

    var identSent by remember { mutableIntStateOf(0) }
    var restartSent by remember { mutableIntStateOf(0) }
    LaunchedEffect(identSent) { if (identSent > 0) { delay(2500); identSent = 0 } }
    LaunchedEffect(restartSent) { if (restartSent > 0) { delay(2500); restartSent = 0 } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EspButton(if (identSent > 0) "Blink sent ✓" else "Identify (blink)", { vm.command("identify"); identSent++ }, Modifier.weight(1f))
        EspButton(if (restartSent > 0) "Restart sent ✓" else "Restart", { vm.command("restart"); restartSent++ }, Modifier.weight(1f))
    }
    EspButton("Change Wi-Fi", {}, Modifier.fillMaxWidth(), enabled = false)
    Text("Available with firmware", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)

    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(confirm) { if (confirm) { delay(4000); confirm = false } }
    EspButton(
        if (confirm) "Tap again to remove ${d.name}" else "Remove controller",
        { if (confirm) vm.remove(onBack) else confirm = true },
        Modifier.fillMaxWidth(),
        kind = ButtonKind.Danger,
    )
}

@Composable
private fun PlacementEditor(d: Device, onSave: (Device) -> Unit) {
    var name by remember(d.chipId) { mutableStateOf(d.name) }
    var side by remember(d.chipId) { mutableStateOf(d.side) }
    var count by remember(d.chipId) { mutableIntStateOf(d.pixelCount) }
    var reversed by remember(d.chipId) { mutableStateOf(d.reversed) }
    var hasGap by remember(d.chipId) { mutableStateOf(d.gapBefore > 0) }
    var ledsPerM by remember(d.chipId) { mutableIntStateOf(DEFAULT_LEDS_PER_M) }
    var metres by remember(d.chipId) { mutableDoubleStateOf(d.gapBefore / DEFAULT_LEDS_PER_M.toDouble()) }
    val gap = if (hasGap) gapPixels(metres, ledsPerM) else 0
    val edited = d.copy(name = name.trim().ifBlank { d.name }, side = side, pixelCount = count, reversed = reversed, gapBefore = gap)
    val dirty = edited != d

    Panel(Modifier.fillMaxWidth()) {
        Text("Placement", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(24) }, label = { Text("Name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), colors = espFieldColors(),
        )
        Eyebrow("Side of the yard")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("left" to "Left", "back" to "Back", "right" to "Right", "front" to "Front").forEach { (k, label) ->
                Chip(label, side == k, { side = k })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pixels", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Stepper(count, onChange = { count = it.coerceIn(1, 300) }, label = "pixel count")
        }
        Eyebrow("Pixel 1 is at the")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Left end", !reversed, { reversed = false })
            Chip("Right end", reversed, { reversed = true })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Gap before this section", style = MaterialTheme.typography.bodyMedium)
                Text("A gate or break between this and the previous section", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
            }
            Switch(
                checked = hasGap,
                onCheckedChange = { hasGap = it; if (it && metres <= 0.0) metres = 1.0 },
                colors = espSwitchColors(),
            )
        }
        if (hasGap) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Length", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                DecimalStepper(metres, step = 0.1, onChange = { metres = it.coerceIn(0.1, 30.0) }, suffix = " m", label = "gap length")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LEDs per metre", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Stepper(ledsPerM, onChange = { ledsPerM = it.coerceIn(10, 144) }, label = "LEDs per metre", step = 1, bigStep = 10)
            }
            Text("= $gap virtual pixels. Effects keep flowing through the gap on time.", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
        }
        EspButton("Save placement", { onSave(edited) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, enabled = dirty)
    }
}

@Composable
private fun PowerLimit(d: Device, onSave: (Device) -> Unit) {
    var tenths by remember(d.chipId, d.maxMilliamps) { mutableFloatStateOf((d.maxMilliamps / 100f).coerceIn(5f, 60f)) }
    val limitMa = (tenths.roundToInt() * 100)
    val fullMa = d.pixelCount * MA_PER_PIXEL_FULL_WHITE
    val cap = maxBrightnessPercent(limitMa, d.pixelCount)
    Panel(Modifier.fillMaxWidth()) {
        Row {
            Text("Power supply limit", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text("${amps(limitMa)} A", style = MaterialTheme.typography.labelLarge, color = Esp.Accent)
        }
        Slider(
            value = tenths,
            onValueChange = { tenths = it },
            onValueChangeFinished = { onSave(d.copy(maxMilliamps = tenths.roundToInt() * 100)) },
            valueRange = 5f..60f,
            steps = 54,
            colors = espSliderColors(),
            modifier = Modifier.semantics { contentDescription = "Power supply limit" },
        )
        Text(
            "Full white on ${d.pixelCount} pixels can draw up to ${amps(fullMa)} A. The controller dims automatically to stay under your supply's rating. " +
                if (cap < 100) "Max brightness capped at $cap% for full white." else "No cap needed.",
            style = MaterialTheme.typography.bodySmall,
            color = Esp.TextSecondary,
        )
    }
}

/** − value + ; tap ±[step]… long-press ±1 when step is 5 (plan: ±5, long-press ±1). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Stepper(value: Int, onChange: (Int) -> Unit, label: String, step: Int = 5, bigStep: Int? = null) {
    val tap = bigStep ?: step
    val long = if (bigStep != null) step else 1
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StepButton("−", "Decrease $label", { onChange(value - tap) }, { onChange(value - long) })
        Text("$value", style = MaterialTheme.typography.labelLarge, color = Esp.Text, modifier = Modifier.widthIn(min = 44.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StepButton("+", "Increase $label", { onChange(value + tap) }, { onChange(value + long) })
    }
}

@Composable
private fun DecimalStepper(value: Double, step: Double, onChange: (Double) -> Unit, suffix: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StepButton("−", "Decrease $label", { onChange(((value - step) * 10).roundToInt() / 10.0) }, null)
        Text(String.format(Locale.US, "%.1f", value) + suffix, style = MaterialTheme.typography.labelLarge, color = Esp.Text, modifier = Modifier.widthIn(min = 64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StepButton("+", "Increase $label", { onChange(((value + step) * 10).roundToInt() / 10.0) }, null)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StepButton(glyph: String, desc: String, onClick: () -> Unit, onLong: (() -> Unit)?) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(44.dp)
            .clip(shape)
            .background(Esp.Ground)
            .border(1.dp, Esp.Control, shape)
            .semantics { contentDescription = desc }
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLong),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, style = MaterialTheme.typography.titleLarge, color = Esp.TextTertiary)
    }
}
