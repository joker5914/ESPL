package com.purcell.esp32lights.ui.fence

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purcell.esp32lights.model.Device
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.parseHex
import com.purcell.esp32lights.model.toHex
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.IconSquare
import com.purcell.esp32lights.ui.components.Icons24
import com.purcell.esp32lights.ui.components.LineIcon
import com.purcell.esp32lights.ui.components.Panel
import com.purcell.esp32lights.ui.components.Tag
import com.purcell.esp32lights.ui.espViewModel
import com.purcell.esp32lights.ui.isUp
import com.purcell.esp32lights.ui.theme.Esp
import com.purcell.esp32lights.ui.theme.isDark
import com.purcell.esp32lights.ui.theme.toColor
import com.purcell.esp32lights.ui.ticker

private val BRUSH_NAMES = listOf("Cyan", "Pink", "Yellow", "Green", "Warm white")
private val BRUSHES = listOf("#2EF2FF", "#FF2E88", "#FFD60A", "#3DFF6E", "#FFD8A8").map { parseHex(it)!! } + Rgb.BLACK

@Composable
fun FenceScreen(onOpenDevice: (String) -> Unit) {
    val vm = espViewModel { FenceViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val pixels by vm.paint.collectAsStateWithLifecycle()
    // Recompute online/last-seen every few seconds.
    val tick by remember { ticker(5_000) }.collectAsStateWithLifecycle(Unit)
    val now = tick.let { System.currentTimeMillis() + ui.serverOffsetMs }
    var brush by remember { mutableStateOf(BRUSHES.first()) }
    var addSheet by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val n = ui.devices.size
                Eyebrow("$n controller${if (n == 1) "" else "s"} · ${ui.devices.sumOf { it.pixelCount }} px")
                Text("Fence", style = MaterialTheme.typography.headlineLarge)
            }
            IconSquare(Icons24.PLUS, "Add controller", { addSheet = true }, active = true)
        }

        if (ui.loaded && ui.devices.isEmpty()) {
            Panel(Modifier.fillMaxWidth(), padding = 20.dp) {
                Text("No controllers yet", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Add a demo controller to try painting and placement before your boards are flashed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Esp.TextSecondary,
                )
                EspButton("Add demo controller", vm::addDemo, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ui.devices.forEachIndexed { i, d ->
                DeviceRow(
                    d = d,
                    selected = d.chipId == ui.selected,
                    nowMs = now,
                    canUp = i > 0,
                    canDown = i < ui.devices.lastIndex,
                    onClick = { vm.select(d.chipId) },
                    onMove = { vm.move(d.chipId, it) },
                )
            }
            ui.selectedDevice?.let { sel ->
                Text(
                    "Controller health →",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Esp.Accent,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) { onOpenDevice(sel.chipId) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }
        }

        ui.selectedDevice?.let { sel ->
            PaintPanel(sel, pixels, brush, onBrush = { brush = it }, onPaint = { vm.paintPixel(it, brush) }, onFill = { vm.fillAll(brush) })
        }
    }

    if (addSheet) {
        AddControllerSheet(onDismiss = { addSheet = false }, onDemo = { vm.addDemo(); addSheet = false })
    }
}

@Composable
private fun DeviceRow(
    d: Device,
    selected: Boolean,
    nowMs: Long,
    canUp: Boolean,
    canDown: Boolean,
    onClick: () -> Unit,
    onMove: (Int) -> Unit,
) {
    val up = d.isUp(nowMs)
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Esp.Accent.copy(alpha = 0.08f) else Esp.Panel)
            .border(1.dp, if (selected) Esp.Accent.copy(alpha = 0.55f) else Esp.Border, shape)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Esp.Raised),
            contentAlignment = Alignment.Center,
        ) { LineIcon(Icons24.CHIP, if (selected) Esp.Accent else Esp.TextSecondary) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(d.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (d.demo) Tag("Demo", Esp.TextSecondary)
            }
            Text("${d.chipId} · ${d.pixelCount} px", style = MaterialTheme.typography.labelSmall, color = Esp.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val c = if (up) Esp.Online else Esp.Danger
                Box(Modifier.size(7.dp).clip(CircleShape).background(c))
                Text(
                    if (up) "Online" else "Offline · last seen ${ago(d.status.lastSeen, nowMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Esp.TextTertiary,
                )
            }
        }
        Column {
            ReorderButton("▲", "Move ${d.name} earlier in the fence", canUp) { onMove(-1) }
            ReorderButton("▼", "Move ${d.name} later in the fence", canDown) { onMove(1) }
        }
    }
}

@Composable
private fun ReorderButton(glyph: String, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .semantics { contentDescription = desc }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, color = if (enabled) Esp.TextTertiary else Esp.TextSecondary.copy(alpha = 0.3f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PaintPanel(
    device: Device,
    pixels: List<Rgb?>,
    brush: Rgb,
    onBrush: (Rgb) -> Unit,
    onPaint: (Int) -> Unit,
    onFill: () -> Unit,
) {
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Paint · ${device.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            EspButton("Fill all", onFill)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BRUSHES.forEachIndexed { bi, c ->
                val on = c == brush
                val eraser = c == Rgb.BLACK
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(2.dp, if (on) Esp.Text else Color.Transparent, CircleShape)
                        .semantics { contentDescription = if (eraser) "Eraser (turns pixel off)" else "${BRUSH_NAMES[bi]} brush"; selected = on }
                        .clickable(role = Role.RadioButton) { onBrush(c) }
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(if (eraser) Esp.Raised else c.toColor()),
                    contentAlignment = Alignment.Center,
                ) {
                    if (eraser) LineIcon(Icons24.CLOSE, Esp.TextSecondary, size = 16.dp)
                }
            }
        }
        if (device.pixelCount == 0) {
            Text("This controller has 0 pixels. Set the pixel count in Controller health.", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
        }
        pixels.indices.chunked(10).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { i ->
                    val c = pixels[i]
                    val off = c == null || c.isDark()
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(if (off) Esp.PixelOff else c!!.toColor())
                            .border(1.dp, Esp.BorderStrong, CircleShape)
                            .semantics {
                                contentDescription = "Pixel ${i + 1}"
                                stateDescription = if (off) "Off" else c!!.toHex()
                            }
                            .clickable(role = Role.Button) { onPaint(i) },
                    )
                }
                repeat(10 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Tap pixels to paint. Painting switches the fence to Paint mode.", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddControllerSheet(onDismiss: () -> Unit, onDemo: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Esp.Panel) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Add controller", style = MaterialTheme.typography.headlineSmall)
            EspButton("Set up a controller", {}, Modifier.fillMaxWidth(), enabled = false)
            Text("Coming with firmware — next build", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
            EspButton("Add demo controller", onDemo, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
            Text(
                "A demo controller is a pretend section of fence, so you can try every screen without hardware. Remove it any time.",
                style = MaterialTheme.typography.bodySmall,
                color = Esp.TextSecondary,
            )
        }
    }
}
