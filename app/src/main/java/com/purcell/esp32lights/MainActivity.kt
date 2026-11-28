package com.purcell.esp32lights

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

private data class ColorPreset(val label: String, val r: Int, val g: Int, val b: Int)

private val presets = listOf(
    ColorPreset("Red", 255, 0, 0),
    ColorPreset("Green", 0, 255, 0),
    ColorPreset("Blue", 0, 0, 255),
    ColorPreset("Warm White", 255, 180, 107),
    ColorPreset("Purple", 160, 32, 240)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LightsApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LightsApp(viewModel: LightsViewModel = viewModel()) {
    val lights by viewModel.lights.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopAppBar(title = { Text("ESPL Light Controller") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Text("+", fontSize = 24.sp)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(lights, key = { "${it.espDeviceId}/${it.pixelIndex}" }) { light ->
                LightCard(
                    light = light,
                    onToggle = { viewModel.toggleLight(light, it) },
                    onColor = { r, g, b -> viewModel.updateColor(light, r, g, b) }
                )
            }
        }
    }

    if (showAddDialog) {
        AddLightDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, espId, index ->
                viewModel.addSampleLight(name, espId, index)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun LightCard(
    light: AddressableLight,
    onToggle: (Boolean) -> Unit,
    onColor: (Int, Int, Int) -> Unit
) {
    // Local slider state follows RTDB values, but is mutated freely during a drag.
    var r by remember(light.red) { mutableFloatStateOf(light.red.toFloat()) }
    var g by remember(light.green) { mutableFloatStateOf(light.green.toFloat()) }
    var b by remember(light.blue) { mutableFloatStateOf(light.blue.toFloat()) }

    val previewColor = Color(r.roundToInt().coerceIn(0, 255), g.roundToInt().coerceIn(0, 255), b.roundToInt().coerceIn(0, 255))
    val commit = { onColor(r.roundToInt(), g.roundToInt(), b.roundToInt()) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(if (light.isOn) previewColor else Color.DarkGray, CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(light.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${light.espDeviceId} • Pixel #${light.pixelIndex}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = light.isOn, onCheckedChange = onToggle)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                presets.forEach { p ->
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(p.r, p.g, p.b), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                            .clickable { onColor(p.r, p.g, p.b) }
                    )
                }
            }

            ChannelSlider("R", r, Color.Red, { r = it }, commit)
            ChannelSlider("G", g, Color.Green, { g = it }, commit)
            ChannelSlider("B", b, Color(0xFF4D7CFF), { b = it }, commit)
        }
    }
}

@Composable
private fun ChannelSlider(
    label: String,
    value: Float,
    tint: Color,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = tint, modifier = Modifier.size(20.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
        Text(value.roundToInt().toString(), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AddLightDialog(onDismiss: () -> Unit, onAdd: (String, String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var espId by remember { mutableStateOf("esp01-01") }
    var pixel by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add light") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = espId,
                    onValueChange = { espId = it },
                    label = { Text("ESP Device ID") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = pixel,
                    onValueChange = { pixel = it.filter(Char::isDigit) },
                    label = { Text("Pixel Index") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, espId, pixel.toIntOrNull() ?: 0) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
