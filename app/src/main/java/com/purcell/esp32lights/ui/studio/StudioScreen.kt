package com.purcell.esp32lights.ui.studio

import com.purcell.esp32lights.model.toHex
import com.purcell.esp32lights.ui.components.espSliderColors
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.purcell.esp32lights.model.Direction
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.GlowDot
import com.purcell.esp32lights.ui.components.GlowStrip
import com.purcell.esp32lights.ui.components.Panel
import com.purcell.esp32lights.ui.components.rememberServerNow
import com.purcell.esp32lights.ui.espViewModel
import com.purcell.esp32lights.ui.scenes.espFieldColors
import com.purcell.esp32lights.ui.theme.Esp
import com.purcell.esp32lights.ui.theme.toColor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

fun directionReadout(d: Direction) = when (d) {
    Direction.FORWARD -> "LEFT → RIGHT"
    Direction.CENTER -> "FROM CENTER"
    Direction.REVERSE -> "RIGHT → LEFT"
}

private val sliderColors @Composable get() = espSliderColors()

@Composable
fun StudioScreen() {
    val vm = espViewModel { StudioViewModel(it) }
    val draft by vm.draft.collectAsStateWithLifecycle()
    val offset by vm.serverOffsetMs.collectAsStateWithLifecycle()
    val now = rememberServerNow(offset)
    val clock = { now.value }
    var naming by remember { mutableStateOf(false) }
    var editingCustom by remember { mutableStateOf(false) }
    var sentAt by remember { mutableIntStateOf(0) }
    LaunchedEffect(sentAt) { if (sentAt > 0) { delay(1600); sentAt = 0 } }
    val preview = draft.copy(power = true, brightness = 255)
    val presetMatch = PALETTE_PRESETS.indexOfFirst { it.second == draft.palette }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Eyebrow("Build a look")
            Text("Effect Studio", style = MaterialTheme.typography.headlineLarge)
        }

        Panel(Modifier.fillMaxWidth()) {
            Row {
                Eyebrow("Preview · whole fence", Modifier.weight(1f))
                Eyebrow(directionReadout(draft.direction), color = Esp.Accent)
            }
            GlowStrip(24, preview, clock, dotSize = 8.dp)
        }

        Eyebrow("Effect")
        STUDIO_EFFECTS.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { e ->
                    val on = e == draft.effect
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(if (on) Esp.AccentSoft else Esp.Panel)
                            .border(1.dp, if (on) Esp.AccentBorder else Esp.Border, shape)
                            .semantics { selected = on }
                            .clickable(role = Role.RadioButton) { vm.setEffect(e) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GlowStrip(5, preview.copy(effect = e), clock, dotSize = 5.dp)
                        Text(e.label, style = MaterialTheme.typography.bodySmall, color = if (on) Esp.Accent else Esp.TextTertiary)
                    }
                }
            }
        }

        Eyebrow("Palette")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PALETTE_PRESETS.forEachIndexed { i, (name, colors) ->
                PaletteTile(name, colors, presetMatch == i, Modifier.weight(1f)) { vm.setPalette(colors) }
            }
            PaletteTile("Custom", if (presetMatch < 0) draft.palette else emptyList(), presetMatch < 0, Modifier.weight(1f)) {
                editingCustom = true
            }
        }

        Panel(Modifier.fillMaxWidth(), padding = 14.dp) {
            Row {
                Text("Speed", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("${draft.speed}", style = MaterialTheme.typography.labelLarge, color = Esp.Accent)
            }
            Slider(
                value = draft.speed.toFloat(),
                onValueChange = { vm.setSpeed(it.roundToInt()) },
                valueRange = 1f..10f,
                steps = 8,
                colors = sliderColors,
                modifier = Modifier.semantics { contentDescription = "Speed" },
            )
        }

        Panel(Modifier.fillMaxWidth(), padding = 14.dp) {
            Text("Direction", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple(Direction.FORWARD, "→", "Left to right"),
                    Triple(Direction.CENTER, "↔", "From center"),
                    Triple(Direction.REVERSE, "←", "Right to left"),
                ).forEach { (d, glyph, desc) ->
                    val on = d == draft.direction
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(shape)
                            .background(if (on) Esp.AccentSoft else Esp.Ground)
                            .border(1.dp, if (on) Esp.AccentBorder else Esp.Border, shape)
                            .semantics { contentDescription = desc; selected = on }
                            .clickable(role = Role.RadioButton) { vm.setDirection(d) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(glyph, style = MaterialTheme.typography.titleLarge, color = if (on) Esp.Accent else Esp.TextTertiary)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EspButton("Save as scene", { naming = true }, Modifier.weight(1f))
            EspButton(
                if (sentAt > 0) "Sent ✓" else "Send to fence",
                { vm.send(); sentAt++ },
                Modifier.weight(1f),
                kind = ButtonKind.Primary,
            )
        }
    }

    if (naming) {
        NameDialog(onDismiss = { naming = false }, onSave = { vm.saveAsScene(it); naming = false; sentAt++ })
    }
    if (editingCustom) {
        CustomPaletteSheet(
            initial = draft.palette,
            onDismiss = { editingCustom = false },
            onApply = { vm.setPalette(it); editingCustom = false },
        )
    }
}

@Composable
private fun PaletteTile(name: String, colors: List<Rgb>, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) Esp.AccentSoft else Esp.Panel)
            .border(1.dp, if (selected) Esp.AccentBorder else Esp.Border, shape)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy((-5).dp), verticalAlignment = Alignment.CenterVertically) {
            if (colors.isEmpty()) {
                Text("+", style = MaterialTheme.typography.titleMedium, color = Esp.TextSecondary)
            } else {
                colors.take(3).forEach { GlowDot(it, 6.dp) }
            }
        }
        Text(name, style = MaterialTheme.typography.bodySmall, color = if (selected) Esp.Accent else Esp.TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NameDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Esp.Panel,
        title = { Text("Save as scene", style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                label = { Text("Scene name") },
                singleLine = true,
                colors = espFieldColors(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Save", color = if (name.isNotBlank()) Esp.Accent else Esp.TextSecondary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Esp.TextSecondary) } },
    )
}

private fun Rgb.toHsv(): FloatArray = FloatArray(3).also { android.graphics.Color.RGBToHSV(r, g, b, it) }

private fun hsvToRgb(h: Float, s: Float, v: Float): Rgb {
    val c = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
    return Rgb((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomPaletteSheet(initial: List<Rgb>, onDismiss: () -> Unit, onApply: (List<Rgb>) -> Unit) {
    var colors by remember { mutableStateOf(initial.take(6)) }
    var sel by remember { mutableIntStateOf(0) }
    val current = colors.getOrNull(sel) ?: colors.first()
    val hsv = current.toHsv()

    fun setCurrent(c: Rgb) {
        colors = colors.toMutableList().also { it[sel] = c }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Esp.Panel) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Custom palette", style = MaterialTheme.typography.headlineSmall)
            Text("Up to 6 colours. Effects blend between them in order.", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                colors.forEachIndexed { i, c ->
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(2.dp, if (i == sel) Esp.Text else Color.Transparent, CircleShape)
                            .semantics { contentDescription = "Colour ${i + 1}, ${c.toHex()}"; selected = i == sel }
                            .clickable(role = Role.RadioButton, onClickLabel = "Edit colour ${i + 1}") { sel = i }
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(c.toColor()),
                    )
                }
                if (colors.size < 6) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.dp, Esp.Control, CircleShape)
                            .semantics { contentDescription = "Add colour" }
                            .clickable(role = Role.Button, onClickLabel = "Add colour") {
                                colors = colors + current
                                sel = colors.size - 1
                            },
                        contentAlignment = Alignment.Center,
                    ) { Text("+", color = Esp.TextSecondary, style = MaterialTheme.typography.titleMedium) }
                }
            }
            HsvSlider("Hue", hsv[0], 0f..360f) { setCurrent(hsvToRgb(it, hsv[1], hsv[2])) }
            HsvSlider("Saturation", hsv[1], 0f..1f) { setCurrent(hsvToRgb(hsv[0], it, hsv[2])) }
            HsvSlider("Colour brightness", hsv[2], 0f..1f) { setCurrent(hsvToRgb(hsv[0], hsv[1], it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EspButton(
                    "Remove",
                    {
                        colors = colors.filterIndexed { i, _ -> i != sel }
                        sel = (sel - 1).coerceAtLeast(0)
                    },
                    Modifier.weight(1f),
                    kind = ButtonKind.Danger,
                    enabled = colors.size > 1,
                )
                EspButton("Use palette", { onApply(colors) }, Modifier.weight(1f), kind = ButtonKind.Primary)
            }
        }
    }
}

@Composable
private fun HsvSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
            colors = sliderColors,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}
