package com.purcell.esp32lights.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.Panel
import com.purcell.esp32lights.ui.theme.Esp

@Composable
fun NotOwnerScreen(myUid: String?) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(24.dp).padding(top = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Eyebrow("ESPL · Access", color = Esp.Danger)
        Text("This phone isn't the owner of these lights", style = MaterialTheme.typography.headlineMedium)
        Text(
            "In the Firebase console, open Realtime Database and delete the owner value, then reopen ESPL. " +
                "This phone will become the owner.",
            style = MaterialTheme.typography.bodyLarge,
            color = Esp.TextTertiary,
        )
        Text(
            "This usually happens after the app was uninstalled and reinstalled.",
            style = MaterialTheme.typography.bodyMedium,
            color = Esp.TextSecondary,
        )
        Panel(Modifier.fillMaxWidth()) {
            Eyebrow("This phone's ID")
            Text(myUid ?: "—", style = MaterialTheme.typography.labelLarge, color = Esp.Text)
            EspButton(
                if (copied) "Copied" else "Copy ID",
                onClick = {
                    myUid?.let { clipboard.setText(AnnotatedString(it)); copied = true }
                },
                kind = ButtonKind.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
