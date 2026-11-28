package com.purcell.esp32lights.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.Panel
import com.purcell.esp32lights.ui.theme.Esp
import kotlinx.coroutines.launch

@Composable
fun NotOwnerScreen(repo: LightsRepository, myUid: String?, email: String?) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).padding(top = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Eyebrow("ESPL · Access", color = Esp.Danger)
        Text(
            "This account doesn't own these lights",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            if (email != null) "You're signed in as $email. If you own the lights with a different Google account, switch to it."
            else "If you own the lights with a different Google account, switch to it.",
            style = MaterialTheme.typography.bodyLarge,
            color = Esp.TextTertiary,
        )
        EspButton(
            "Use a different Google account",
            onClick = { scope.launch { switchGoogleAccount(context, repo) } },
            modifier = Modifier.fillMaxWidth(),
            kind = ButtonKind.Primary,
        )
        Text(
            "To hand the lights to this account instead, delete the owner value in Firebase → Realtime Database, then reopen ESPL.",
            style = MaterialTheme.typography.bodyMedium,
            color = Esp.TextSecondary,
        )
        Panel(Modifier.fillMaxWidth()) {
            Eyebrow("This account's ID")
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
