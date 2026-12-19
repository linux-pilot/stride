package app.stride.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.stride.recording.RecordingService
import app.stride.recording.RecordingStatus
import app.stride.stride
import app.stride.ui.screens.ActivityScreen
import app.stride.ui.screens.GoalsScreen
import app.stride.ui.screens.HomeScreen
import app.stride.ui.screens.LiveScreen
import app.stride.ui.screens.MapsScreen
import app.stride.ui.screens.RecordScreen
import app.stride.ui.screens.SaveScreen
import app.stride.ui.screens.WelcomeScreen
import app.stride.ui.screens.YouScreen
import app.stride.ui.theme.AccentOptions
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons
import app.stride.ui.theme.StrideTheme
import kotlinx.coroutines.launch

object Routes {
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val MAPS = "maps"
    const val RECORD = "record"
    const val LIVE = "live"
    const val SAVE = "save"
    const val ACTIVITY = "activity/{id}"
    fun activity(id: String) = "activity/$id"
    const val GOALS = "goals"
    const val YOU = "you"
}

private val tabRoutes = setOf(Routes.HOME, Routes.MAPS, Routes.RECORD, Routes.GOALS, Routes.YOU)

@Composable
fun StrideApp() {
    val context = LocalContext.current
    val repo = context.stride.repository
    val loaded by repo.loadedProfile.collectAsStateWithLifecycle()
    // Wait for the profile so the right first screen and accent show without a flash.
    val profile = loaded ?: return Box(Modifier.fillMaxSize().background(StrideColors.Surface))
    val scope = rememberCoroutineScope()

    StrideTheme(accent = AccentOptions.getOrElse(profile.accentIndex) { AccentOptions[0] }.color) {
        val nav = rememberNavController()
        val current = nav.currentBackStackEntryAsState().value?.destination?.route
        val start = remember { if (profile.onboarded) Routes.HOME else Routes.WELCOME }
        // Sport chosen elsewhere (e.g. "Go again" on Maps) for the Record screen to pick up once.
        var preselectedSport by remember { mutableStateOf<String?>(null) }

        // Coming back after the app was closed or killed mid-recording: go straight to it.
        LaunchedEffect(Unit) {
            val recording = context.stride.recorder.awaitReady()
            RecordingService.cancelInterrupted(context) // the app is open now; the screen says it all
            if (recording.isActive || recording.status == RecordingStatus.FINISHED) {
                if (start == Routes.WELCOME) nav.navigate(Routes.HOME) { popUpTo(Routes.WELCOME) { inclusive = true } }
                nav.navigate(if (recording.isActive) Routes.LIVE else Routes.SAVE)
            }
        }

        Column(Modifier.fillMaxSize().background(StrideColors.Surface)) {
            NavHost(nav, startDestination = start, modifier = Modifier.weight(1f)) {
                composable(Routes.WELCOME) {
                    WelcomeScreen(onStart = { name ->
                        scope.launch { repo.updateProfile { it.copy(name = name.trim(), onboarded = true) } }
                        nav.navigate(Routes.HOME) { popUpTo(Routes.WELCOME) { inclusive = true } }
                    })
                }
                composable(Routes.HOME) {
                    HomeScreen(onOpenActivity = { nav.navigate(Routes.activity(it)) }, onRecord = { nav.switchTab(Routes.RECORD) })
                }
                composable(Routes.MAPS) {
                    MapsScreen(
                        onOpenActivity = { nav.navigate(Routes.activity(it)) },
                        onGoAgain = { sport ->
                            preselectedSport = sport
                            nav.switchTab(Routes.RECORD)
                        },
                    )
                }
                composable(Routes.RECORD) {
                    RecordScreen(
                        preselectedSport = preselectedSport,
                        onPreselectionUsed = { preselectedSport = null },
                        onStarted = { nav.navigate(Routes.LIVE) { launchSingleTop = true } },
                    )
                }
                composable(Routes.LIVE) {
                    // Leaving the live screen doesn't stop anything: the service keeps recording.
                    BackHandler { nav.popBackStack(Routes.HOME, inclusive = false) }
                    LiveScreen(onFinish = { nav.navigate(Routes.SAVE) })
                }
                composable(Routes.SAVE) {
                    SaveScreen(
                        onBack = {
                            if (!nav.popBackStack(Routes.LIVE, inclusive = false)) nav.navigate(Routes.LIVE) { popUpTo(Routes.HOME) }
                        },
                        onDiscard = { nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = false } } },
                        onSaved = { guid -> nav.navigate(Routes.activity(guid)) { popUpTo(Routes.HOME) } },
                    )
                }
                composable(Routes.ACTIVITY) { entry ->
                    ActivityScreen(id = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                }
                composable(Routes.GOALS) { GoalsScreen() }
                composable(Routes.YOU) { YouScreen() }
            }
            if (current in tabRoutes) {
                StrideNavBar(current = current!!, onSelect = { nav.switchTab(it) })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(Routes.HOME) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun StrideNavBar(current: String, onSelect: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(StrideColors.SurfaceContainer)
            .navigationBarsPadding()
            .height(88.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavItem("Home", StrideIcons.Home, current == Routes.HOME) { onSelect(Routes.HOME) }
        NavItem("Maps", StrideIcons.Map, current == Routes.MAPS) { onSelect(Routes.MAPS) }
        RecordNavButton(selected = current == Routes.RECORD) { onSelect(Routes.RECORD) }
        NavItem("Goals", StrideIcons.Target, current == Routes.GOALS) { onSelect(Routes.GOALS) }
        NavItem("You", StrideIcons.You, current == Routes.YOU) { onSelect(Routes.YOU) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .size(width = 60.dp, height = 32.dp)
                .clip(CircleShape)
                .background(if (selected) StrideColors.PrimaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (selected) StrideColors.Ink else StrideColors.InkMuted, modifier = Modifier.size(22.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) StrideColors.Ink else StrideColors.InkMuted,
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RecordNavButton(selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (selected) StrideColors.Primary else StrideColors.Ink)
                .clickable(role = Role.Tab, onClick = onClick)
                .semantics { contentDescription = "Record"; this.selected = selected },
            contentAlignment = Alignment.Center,
        ) {
            Icon(StrideIcons.Record, null, tint = if (selected) Color.White else LocalAccent.current, modifier = Modifier.size(26.dp))
        }
    }
}
