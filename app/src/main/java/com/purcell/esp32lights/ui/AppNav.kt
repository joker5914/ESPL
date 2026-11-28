package com.purcell.esp32lights.ui

import com.purcell.esp32lights.ui.owner.SignInScreen
import com.purcell.esp32lights.data.shouldClaim
import com.purcell.esp32lights.data.rootScreen
import com.purcell.esp32lights.data.RootScreen
import com.purcell.esp32lights.data.AccountKind
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import com.purcell.esp32lights.data.connectingHint
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.purcell.esp32lights.data.LightsRepository
import com.purcell.esp32lights.data.OwnershipState
import com.purcell.esp32lights.model.Rgb
import com.purcell.esp32lights.ui.components.BottomNav
import com.purcell.esp32lights.ui.components.Eyebrow
import com.purcell.esp32lights.ui.components.GlowDot
import com.purcell.esp32lights.ui.owner.NotOwnerScreen
import com.purcell.esp32lights.ui.theme.Esp
import com.purcell.esp32lights.ui.scenes.ScenesScreen
import com.purcell.esp32lights.ui.studio.StudioScreen
import com.purcell.esp32lights.ui.fence.DeviceScreen
import com.purcell.esp32lights.ui.fence.FenceScreen
import com.purcell.esp32lights.ui.schedule.ScheduleScreen
import com.purcell.esp32lights.ui.yard.YardScreen

enum class Route(val path: String) {
    YARD("yard"),
    SCENES("scenes"),
    STUDIO("studio"),
    FENCE("fence"),
    SCHEDULE("schedule"),
    DEVICE("device/{chipId}"),
    ;

    companion object {
        fun fromPath(path: String?): Route? = entries.firstOrNull { it.path == path }
        fun device(chipId: String) = "device/$chipId"
    }
}

/** Owner gate → app. */
@Composable
fun EsplRoot(repo: LightsRepository) {
    val ownership by repo.ownership.collectAsStateWithLifecycle(OwnershipState.LOADING)
    val myUid by repo.myUid.collectAsStateWithLifecycle()
    val account by repo.account.collectAsStateWithLifecycle()
    val screen = rootScreen(account.kind, ownership)

    LaunchedEffect(account.kind, ownership) {
        when {
            // Keep trying: a failed claim (e.g. rules not published yet) must not leave the app stuck.
            shouldClaim(account.kind, ownership) -> while (true) {
                if (runCatching { repo.claimOwnership() }.isSuccess) break
                delay(5_000)
            }
            screen == RootScreen.APP -> runCatching { repo.seedScenesIfNeeded() }
        }
    }

    Box(Modifier.fillMaxSize().background(Esp.Ground)) {
        when (screen) {
            RootScreen.SIGN_IN -> Box(Modifier.statusBarsPadding()) {
                SignInScreen(repo, upgrading = account.kind == AccountKind.ANONYMOUS)
            }
            RootScreen.LOADING -> Loading(repo)
            RootScreen.NOT_OWNER -> Box(Modifier.statusBarsPadding()) { NotOwnerScreen(repo, myUid, account.email) }
            RootScreen.APP -> MainShell(repo)
        }
    }
}

@Composable
private fun Loading(repo: LightsRepository) {
    val lastError by repo.lastError.collectAsStateWithLifecycle()
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            delay(1_000)
            elapsed = System.currentTimeMillis() - start
        }
    }
    val hint = connectingHint(elapsed, lastError)
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.25f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "a",
    )
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(Rgb(0x5E, 0xE7, 0xFF), Rgb(0x8A, 0x2E, 0xFF), Rgb(0xFF, 0x2E, 0x88)).forEachIndexed { i, c ->
                GlowDot(c, 10.dp, Modifier.alpha((if (i == 1) 1.25f - pulse else pulse).coerceIn(0f, 1f)))
            }
        }
        Eyebrow("Connecting", Modifier.padding(top = 16.dp))
        if (hint != null) {
            Text(
                hint,
                Modifier.padding(horizontal = 32.dp, vertical = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = Esp.TextSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MainShell(repo: LightsRepository) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = Route.fromPath(entry?.destination?.route)
    val connected by repo.connected.collectAsStateWithLifecycle(true)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        if (!connected) OfflineBanner()
        Box(Modifier.weight(1f)) {
            EsplNavHost(nav)
        }
        if (current != Route.DEVICE) {
            BottomNav(current, onNavigate = { r -> nav.navigateTab(r) })
        }
    }
}

@Composable
private fun OfflineBanner() {
    Text(
        "Offline — changes will sync when you're back",
        Modifier
            .fillMaxWidth()
            .background(Esp.Warning.copy(alpha = 0.12f))
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodySmall,
        color = Esp.Warning,
    )
}

fun NavHostController.navigateTab(r: Route) {
    navigate(r.path) {
        popUpTo(Route.YARD.path) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun EsplNavHost(nav: NavHostController) {
    NavHost(nav, startDestination = Route.YARD.path) {
        composable(Route.YARD.path) {
            YardScreen(
                onOpenScenes = { nav.navigateTab(Route.SCENES) },
                onOpenFence = { nav.navigateTab(Route.FENCE) },
            )
        }
        composable(Route.SCENES.path) { ScenesScreen(onOpenStudio = { nav.navigateTab(Route.STUDIO) }) }
        composable(Route.STUDIO.path) { StudioScreen() }
        composable(Route.FENCE.path) { FenceScreen(onOpenDevice = { nav.navigate(Route.device(it)) }) }
        composable(Route.SCHEDULE.path) { ScheduleScreen() }
        composable(Route.DEVICE.path, arguments = listOf(navArgument("chipId") { type = NavType.StringType })) { entry ->
            DeviceScreen(entry.arguments?.getString("chipId").orEmpty(), onBack = { nav.popBackStack() })
        }
    }
}
