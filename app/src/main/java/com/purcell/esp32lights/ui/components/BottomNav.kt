package com.purcell.esp32lights.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.ui.Route
import com.purcell.esp32lights.ui.theme.Esp
import com.purcell.esp32lights.ui.theme.Inter

private val TABS = listOf(
    Triple(Route.YARD, "Yard", Icons24.YARD),
    Triple(Route.SCENES, "Scenes", Icons24.SCENES),
    Triple(Route.STUDIO, "Studio", Icons24.STUDIO),
    Triple(Route.FENCE, "Fence", Icons24.FENCE),
    Triple(Route.SCHEDULE, "Schedule", Icons24.SCHEDULE),
)

/** Floating pill bar with the five main destinations. */
@Composable
fun BottomNav(current: Route?, onNavigate: (Route) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(shape)
            .background(Esp.Raised.copy(alpha = 0.94f))
            .border(1.dp, Esp.Border, shape)
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        TABS.forEach { (route, label, icon) ->
            val on = route == current
            val tabShape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                    .clip(tabShape)
                    .background(if (on) Esp.AccentSoft else androidx.compose.ui.graphics.Color.Transparent)
                    .semantics { selected = on }
                    .clickable(role = Role.Tab) { onNavigate(route) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val c = if (on) Esp.Accent else Esp.TextSecondary
                LineIcon(icon, c)
                Text(label, style = MaterialTheme.typography.bodySmall.copy(fontFamily = Inter), color = c, fontSize = MaterialTheme.typography.labelMedium.fontSize)
            }
        }
    }
}
