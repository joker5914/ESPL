package com.purcell.esp32lights.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.ui.components.ButtonKind
import com.purcell.esp32lights.ui.components.EspButton
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.GlowDot
import com.purcell.esp32lights.ui.theme.Esp
import kotlinx.coroutines.launch

/**
 * First-run (and post-reinstall) gate. [upgrading] is true for a phone that still has an
 * anonymous session from before Google sign-in; linking keeps it the owner.
 */
@Composable
fun SignInScreen(repo: LightsRepository, upgrading: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).padding(top = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(Rgb(0x5E, 0xE7, 0xFF), Rgb(0x8A, 0x2E, 0xFF), Rgb(0xFF, 0x2E, 0x88)).forEach { GlowDot(it, 10.dp) }
        }
        Eyebrow("ESPL · Backyard")
        Text(
            if (upgrading) "Link your Google account" else "Sign in to your lights",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            if (upgrading) {
                "Your lights are now tied to a Google account, so reinstalling the app or getting a new phone " +
                    "never locks you out. This phone stays the owner."
            } else {
                "Your Google account is how ESPL knows the lights are yours. Sign in with the same account " +
                    "after a reinstall or on a new phone and you're straight back in."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = Esp.TextTertiary,
        )
        EspButton(
            if (busy) "Signing in…" else "Continue with Google",
            onClick = {
                busy = true
                error = null
                scope.launch {
                    error = signInWithGoogle(context, repo)
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            kind = ButtonKind.Primary,
            enabled = !busy,
        )
        error?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = Esp.Danger,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Text(
            "ESPL only uses your account to recognise you as the owner.",
            style = MaterialTheme.typography.bodySmall,
            color = Esp.TextSecondary,
        )
    }
}
