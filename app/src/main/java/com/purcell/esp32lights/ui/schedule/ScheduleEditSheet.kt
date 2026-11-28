package com.purcell.esp32lights.ui.schedule

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.model.Schedule
import com.purcell.esp32lights.model.ScheduleAction
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.Trigger
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.Chip
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.theme.Esp

private val FADES = listOf(0 to "Instant", 60_000 to "1 min", 300_000 to "5 min", 600_000 to "10 min")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditSheet(
    initial: Schedule,
    scenes: List<Scene>,
    onDismiss: () -> Unit,
    onSave: (Schedule) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var type by remember { mutableStateOf(when (val t = initial.trigger) { is Trigger.Time -> "time"; is Trigger.Sun -> t.event }) }
    var minutes by remember {
        mutableIntStateOf((initial.trigger as? Trigger.Time)?.let { triggerMinutes(it, 0, 0) } ?: (20 * 60))
    }
    var offset by remember { mutableIntStateOf((initial.trigger as? Trigger.Sun)?.offsetMin ?: 0) }
    var days by remember { mutableStateOf(initial.days) }
    var action by remember { mutableStateOf(initial.action) }
    var fade by remember { mutableIntStateOf(initial.fadeMs) }
    var confirmDelete by remember { mutableStateOf(false) }

    val trigger: Trigger = if (type == "time") {
        Trigger.Time("%02d:%02d".format(minutes / 60, minutes % 60))
    } else {
        Trigger.Sun(type, offset)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Esp.Panel,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (initial.id.isBlank()) "New automation" else "Edit automation", style = MaterialTheme.typography.headlineSmall)

            Eyebrow("When")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Time", type == "time", { type = "time" })
                Chip("Sunset", type == "sunset", { type = "sunset" })
                Chip("Sunrise", type == "sunrise", { type = "sunrise" })
            }
            if (type == "time") {
                val (big, small) = describeTrigger(trigger)
                Adjuster(
                    value = "$big $small",
                    onMinus = { minutes = Math.floorMod(minutes - 15, 24 * 60) },
                    onPlus = { minutes = Math.floorMod(minutes + 15, 24 * 60) },
                    label = "time by 15 minutes",
                )
            } else {
                Adjuster(
                    value = when {
                        offset == 0 -> "At $type"
                        offset < 0 -> "${-offset} min before"
                        else -> "$offset min after"
                    },
                    onMinus = { offset = (offset - 5).coerceAtLeast(-60) },
                    onPlus = { offset = (offset + 5).coerceAtMost(60) },
                    label = "offset by 5 minutes",
                )
            }

            Eyebrow("Days")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DAY_NAMES.forEachIndexed { i, name ->
                    val on = i in days
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(if (on) Esp.AccentSoft else Esp.Ground)
                            .border(1.dp, if (on) Esp.AccentBorder else Esp.Border, CircleShape)
                            .semantics { contentDescription = name }
                            .toggleable(value = on, role = Role.Checkbox) { days = if (it) days + i else days - i },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(name.take(1), style = MaterialTheme.typography.bodyMedium, color = if (on) Esp.Accent else Esp.TextSecondary)
                    }
                }
            }
            Text(describeDays(days), style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)

            Eyebrow("Do")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Lights off", action == ScheduleAction.Off, { action = ScheduleAction.Off })
                scenes.forEach { s ->
                    Chip(s.name, (action as? ScheduleAction.ApplyScene)?.sceneId == s.id, { action = ScheduleAction.ApplyScene(s.id) })
                }
            }

            Eyebrow("Fade")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FADES.forEach { (ms, label) -> Chip(label, fade == ms, { fade = ms }) }
            }

            EspButton(
                "Save",
                { onSave(initial.copy(trigger = trigger, days = days, action = action, fadeMs = fade)) },
                Modifier.fillMaxWidth(),
                kind = ButtonKind.Primary,
                enabled = days.isNotEmpty(),
            )
            if (onDelete != null) {
                EspButton(
                    if (confirmDelete) "Tap again to delete" else "Delete automation",
                    { if (confirmDelete) onDelete() else confirmDelete = true },
                    Modifier.fillMaxWidth(),
                    kind = ButtonKind.Danger,
                )
            }
        }
    }
}

@Composable
private fun Adjuster(value: String, onMinus: () -> Unit, onPlus: () -> Unit, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AdjustButton("−", "Earlier: $label", onMinus)
        Text(value, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        AdjustButton("+", "Later: $label", onPlus)
    }
}

@Composable
private fun AdjustButton(glyph: String, desc: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .size(52.dp)
            .clip(shape)
            .background(Esp.Ground)
            .border(1.dp, Esp.Control, shape)
            .semantics { contentDescription = desc }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, style = MaterialTheme.typography.headlineSmall, color = Esp.TextTertiary)
    }
}
