package com.purcell.esp32lights.ui.scenes

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.toShow
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.Chip
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.GlowStrip
import com.purcell.esp32lights.ui.components.IconSquare
import com.purcell.esp32lights.ui.components.Icons24
import com.purcell.esp32lights.ui.components.Tag
import com.purcell.esp32lights.ui.components.rememberServerNow
import com.purcell.esp32lights.ui.espViewModel
import com.purcell.esp32lights.ui.speedWord
import com.purcell.esp32lights.ui.theme.Esp

private val FILTERS = listOf("All" to null, "Chill" to "chill", "Party" to "party", "Holiday" to "holiday")

@Composable
fun ScenesScreen(onOpenStudio: () -> Unit) {
    val vm = espViewModel { ScenesViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Scene?>(null) }
    val now = rememberServerNow(ui.serverOffsetMs)
    val shown = ui.scenes.filter { filter == null || it.tag == filter }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Eyebrow("Moods")
                        Text("Scenes", style = MaterialTheme.typography.headlineLarge)
                    }
                    IconSquare(Icons24.PLUS, "New scene in Studio", onOpenStudio, active = true)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FILTERS.forEach { (label, tag) -> Chip(label, filter == tag, { filter = tag }) }
                }
            }
        }
        items(shown, key = { it.id }) { scene ->
            SceneCard(
                scene = scene,
                playing = ui.show.sceneId == scene.id && ui.show.power,
                nowMs = { now.value },
                onClick = { vm.apply(scene) },
                onLongClick = if (scene.builtIn) null else ({ editing = scene }),
            )
        }
    }

    editing?.let { s ->
        EditSceneSheet(
            scene = s,
            onDismiss = { editing = null },
            onRename = { vm.rename(s, it); editing = null },
            onDelete = { vm.delete(s); editing = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SceneCard(scene: Scene, playing: Boolean, nowMs: () -> Long, onClick: () -> Unit, onLongClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(24.dp)
    // Preview runs on its own clock so every card animates.
    val preview = remember(scene) { scene.toShow().copy(brightness = 255) }
    Column(
        Modifier
            .clip(shape)
            .background(if (playing) Esp.Accent.copy(alpha = 0.08f) else Esp.Panel)
            .border(1.dp, if (playing) Esp.Accent.copy(alpha = 0.6f) else Esp.Border, shape)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Rename or delete")
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Esp.Ground)
                .padding(vertical = 10.dp, horizontal = 4.dp),
        ) {
            GlowStrip(10, preview, nowMs, dotSize = 7.dp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(scene.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${scene.effect.label} · ${speedWord(scene.speed)}", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (playing) Tag("Playing")
            if (!scene.builtIn) Tag("Custom", Esp.TextSecondary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSceneSheet(scene: Scene, onDismiss: () -> Unit, onRename: (String) -> Unit, onDelete: () -> Unit) {
    var name by remember(scene.id) { mutableStateOf(scene.name) }
    var confirmDelete by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Esp.Panel) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Edit scene", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = espFieldColors(),
            )
            EspButton("Save name", { onRename(name) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, enabled = name.isNotBlank())
            EspButton(
                if (confirmDelete) "Tap again to delete" else "Delete scene",
                { if (confirmDelete) onDelete() else confirmDelete = true },
                Modifier.fillMaxWidth(),
                kind = ButtonKind.Danger,
            )
        }
    }
}

@Composable
fun espFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Esp.Accent,
    unfocusedBorderColor = Esp.Control,
    focusedLabelColor = Esp.Accent,
    unfocusedLabelColor = Esp.TextSecondary,
    cursorColor = Esp.Accent,
    focusedTextColor = Esp.Text,
    unfocusedTextColor = Esp.Text,
)
