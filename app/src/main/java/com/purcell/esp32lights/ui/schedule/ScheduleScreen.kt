package com.purcell.esp32lights.ui.schedule

import com.purcell.esp32lights.ui.components.espSwitchColors
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.model.Schedule
import com.purcell.esp32lights.model.ScheduleAction
import com.purcell.esp32lights.model.Scene
import com.purcell.esp32lights.model.Trigger
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.Icons24
import com.purcell.esp32lights.ui.components.LineIcon
import com.purcell.esp32lights.ui.components.Panel
import com.purcell.esp32lights.ui.espViewModel
import com.purcell.esp32lights.ui.theme.Esp
import com.purcell.esp32lights.ui.theme.toColor
import java.time.LocalDate

/** Until real sunset maths lands with the firmware (M3), the app approximates. */
const val APPROX_SUNSET_MIN = 17 * 60
const val APPROX_SUNRISE_MIN = 7 * 60

private const val TIMELINE_START = 16 * 60
private const val TIMELINE_END = 24 * 60

fun sceneNameFor(action: ScheduleAction, scenes: List<Scene>): String = when (action) {
    ScheduleAction.Off -> "Lights off"
    is ScheduleAction.ApplyScene -> scenes.firstOrNull { it.id == action.sceneId }?.name ?: "Missing scene"
}

@Composable
fun ScheduleScreen() {
    val vm = espViewModel { ScheduleViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Schedule?>(null) }
    var locationDenied by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var pendingSave by remember { mutableStateOf<Schedule?>(null) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingSave?.let { vm.save(it) }
        pendingSave = null
        if (granted) {
            lastKnownLocation(context)?.let { (lat, lon) -> vm.setLocation(lat, lon) } ?: run { locationDenied = true }
        } else {
            locationDenied = true
        }
    }

    fun saveWithLocation(s: Schedule) {
        if (s.trigger is Trigger.Sun && ui.location == null) {
            if (hasCoarseLocation(context)) {
                vm.save(s)
                lastKnownLocation(context)?.let { (lat, lon) -> vm.setLocation(lat, lon) } ?: run { locationDenied = true }
            } else {
                pendingSave = s
                permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        } else {
            vm.save(s)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 28.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Eyebrow("Automations")
            Text("Tonight", style = MaterialTheme.typography.headlineLarge)
        }

        if (ui.loaded && !ui.hasRealController) {
            Panel(Modifier.fillMaxWidth(), background = Esp.Warning.copy(alpha = 0.08f), border = Esp.Warning.copy(alpha = 0.35f), padding = 14.dp) {
                Text(
                    "Schedules start running when your controllers are installed",
                    style = MaterialTheme.typography.bodySmall,
                    color = Esp.Warning,
                )
            }
        }

        Timeline(ui.schedules, ui.scenes)

        ui.schedules.sortedBy { triggerMinutes(it.trigger, APPROX_SUNSET_MIN, APPROX_SUNRISE_MIN) }.forEach { s ->
            ScheduleRow(
                s = s,
                title = sceneNameFor(s.action, ui.scenes),
                needsLocation = s.trigger is Trigger.Sun && ui.location == null,
                onToggle = { vm.setEnabled(s, it) },
                onClick = { editing = s },
            )
        }
        if (ui.loaded && ui.schedules.isEmpty()) {
            Text(
                "No automations yet. Add one to turn the lights on at sunset or off at bedtime.",
                style = MaterialTheme.typography.bodyMedium,
                color = Esp.TextSecondary,
            )
        }
        if (locationDenied && ui.location == null) {
            Text(
                "Location needed for sunset times. Allow location for ESPL in Android settings, then save the automation again.",
                style = MaterialTheme.typography.bodySmall,
                color = Esp.Warning,
            )
        }
        EspButton("Add automation", {
            editing = Schedule("", true, Trigger.Sun("sunset", 0), (0..6).toSet(), ScheduleAction.ApplyScene("dinner"), 600_000)
        }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
    }

    editing?.let { s ->
        ScheduleEditSheet(
            initial = s,
            scenes = ui.scenes,
            onDismiss = { editing = null },
            onSave = { saveWithLocation(it); editing = null },
            onDelete = if (s.id.isBlank()) null else ({ vm.delete(s.id); editing = null }),
        )
    }
}

@Composable
private fun Timeline(schedules: List<Schedule>, scenes: List<Scene>) {
    val today = (LocalDate.now().dayOfWeek.value % 7) // java: Mon=1..Sun=7 → Sun=0
    val events = schedules
        .filter { it.enabled && today in it.days }
        .map { triggerMinutes(it.trigger, APPROX_SUNSET_MIN, APPROX_SUNRISE_MIN) to it.action }
        .sortedBy { it.first }
    // Spans: each scene runs until the next event (or midnight).
    val spans = events.mapIndexedNotNull { i, (start, action) ->
        if (action !is ScheduleAction.ApplyScene) return@mapIndexedNotNull null
        val end = events.getOrNull(i + 1)?.first ?: TIMELINE_END
        val color = scenes.firstOrNull { it.id == action.sceneId }?.palette?.firstOrNull() ?: Rgb(0x5E, 0xE7, 0xFF)
        Triple(start.coerceIn(TIMELINE_START, TIMELINE_END), end.coerceIn(TIMELINE_START, TIMELINE_END), color)
    }.filter { it.second > it.first }
    val desc = if (spans.isEmpty()) "Nothing scheduled tonight" else "${spans.size} scenes scheduled tonight"

    Panel(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(14.dp).semantics { contentDescription = desc }) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(Esp.Raised, cornerRadius = r)
            val span = (TIMELINE_END - TIMELINE_START).toFloat()
            spans.forEach { (a, b, c) ->
                val x0 = (a - TIMELINE_START) / span * size.width
                val x1 = (b - TIMELINE_START) / span * size.width
                drawRoundRect(c.toColor(), Offset(x0, 0f), Size(x1 - x0, size.height), r)
            }
        }
        Row {
            Text("4 PM", style = MaterialTheme.typography.labelSmall, color = Esp.TextSecondary, modifier = Modifier.weight(1f))
            Text("8 PM", style = MaterialTheme.typography.labelSmall, color = Esp.TextSecondary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("12 AM", style = MaterialTheme.typography.labelSmall, color = Esp.TextSecondary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
}

@Composable
private fun ScheduleRow(s: Schedule, title: String, needsLocation: Boolean, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val (big, small) = describeTrigger(s.trigger)
    Panel(Modifier.fillMaxWidth(), corner = 20.dp, padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.widthIn(min = 72.dp)) {
                Text(big, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                if (small.isNotEmpty()) Text(small, style = MaterialTheme.typography.labelSmall, color = Esp.TextSecondary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${describeFade(s.fadeMs)} · ${describeDays(s.days)}", style = MaterialTheme.typography.bodySmall, color = Esp.TextSecondary)
                if (needsLocation) Text("Location needed for sunset times", style = MaterialTheme.typography.bodySmall, color = Esp.Warning)
            }
            Switch(
                checked = s.enabled,
                onCheckedChange = onToggle,
                colors = espSwitchColors(),
                modifier = Modifier.semantics { contentDescription = "$title enabled" },
            )
        }
    }
}

private fun hasCoarseLocation(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun lastKnownLocation(context: Context): Pair<Double, Double>? {
    if (!hasCoarseLocation(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    return try {
        listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) || it == LocationManager.PASSIVE_PROVIDER }
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.let { it.latitude to it.longitude }
    } catch (_: SecurityException) {
        null
    }
}
