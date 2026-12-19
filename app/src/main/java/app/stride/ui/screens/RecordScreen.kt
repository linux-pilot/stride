package app.stride.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.recording.RecordingService
import app.stride.stride
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.Pill
import app.stride.ui.theme.DisplayFont
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons
import kotlinx.coroutines.launch

private val sports = listOf("Run", "Ride", "Walk", "Hike")

private enum class LocationState { READY, NO_PERMISSION, BLOCKED, OFF }

@Composable
fun RecordScreen(preselectedSport: String?, onPreselectionUsed: () -> Unit, onStarted: () -> Unit) {
    var sport by rememberSaveable { mutableIntStateOf(0) }
    var autoPause by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val activity = LocalActivity.current
    val recorder = context.stride.recorder
    val repo = context.stride.repository
    val profile by repo.profile.collectAsStateWithLifecycle()
    val recording by recorder.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var hasPermission by remember { mutableStateOf(RecordingService.hasLocationPermission(context)) }
    var locationOn by remember { mutableStateOf(isLocationOn(context)) }
    // Set after a refused request when Android won't show the dialog again.
    var blocked by rememberSaveable { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }

    LaunchedEffect(preselectedSport) {
        preselectedSport?.let { s ->
            sports.indexOf(s).takeIf { it >= 0 }?.let { sport = it }
            onPreselectionUsed()
        }
    }
    // Permission or location may have been changed in Settings while we were away.
    LifecycleResumeEffect(Unit) {
        hasPermission = RecordingService.hasLocationPermission(context)
        if (hasPermission) blocked = false
        locationOn = isLocationOn(context)
        onPauseOrDispose {}
    }
    // Already recording (e.g. the Record tab was tapped mid-run): show the live screen.
    LaunchedEffect(recording.isActive) { if (recording.isActive && !starting) onStarted() }

    val location = when {
        hasPermission && locationOn -> LocationState.READY
        hasPermission -> LocationState.OFF
        blocked -> LocationState.BLOCKED
        else -> LocationState.NO_PERMISSION
    }

    fun startRecording() {
        if (starting) return
        starting = true
        scope.launch {
            recorder.start(sports[sport], autoPause)
            RecordingService.start(context)
            onStarted()
        }
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasPermission = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (hasPermission) {
            if (isLocationOn(context)) startRecording() else locationOn = false
        } else {
            blocked = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    val onStart: () -> Unit = {
        when (location) {
            LocationState.READY -> startRecording()
            LocationState.OFF -> context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            LocationState.BLOCKED -> context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
            LocationState.NO_PERMISSION -> permissions.launch(
                buildList {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
                }.toTypedArray(),
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
        MapSketch(route = emptyList(), modifier = Modifier.fillMaxSize(), showPosition = Offset(0.5f, 0.32f))

        Row(
            Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 20.dp).height(44.dp).clip(CircleShape)
                .background(StrideColors.Surface).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (location == LocationState.READY) StrideColors.Success else StrideColors.Error))
            Text(
                when (location) {
                    LocationState.READY -> "GPS ready"
                    LocationState.OFF -> "Location is turned off"
                    LocationState.BLOCKED -> "Location access is blocked"
                    LocationState.NO_PERMISSION -> "Location access needed"
                },
                style = MaterialTheme.typography.labelLarge, color = StrideColors.Ink,
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(36.dp))
                .background(StrideColors.Surface)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("ready to ${sports[sport].lowercase()}?", style = MaterialTheme.typography.headlineMedium, fontSize = 30.sp, color = StrideColors.Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sports.forEachIndexed { i, s -> Pill(s, selected = i == sport, onClick = { sport = i }, height = 44.dp) }
            }
            EqualRow {
                ShortcutTile(
                    StrideIcons.Speaker, if (profile.audioCues) "Audio cues on" else "Audio cues off", Modifier.weight(1f),
                    selected = profile.audioCues,
                    onClick = { scope.launch { repo.updateProfile { it.copy(audioCues = !it.audioCues) } } },
                )
                ShortcutTile(
                    StrideIcons.Pause, if (autoPause) "Auto-pause on" else "Auto-pause off", Modifier.weight(1f),
                    selected = autoPause, onClick = { autoPause = !autoPause },
                )
            }
            if (location != LocationState.READY) {
                Text(
                    when (location) {
                        LocationState.OFF -> "Turn on location in your phone's settings so GPS can track your route."
                        LocationState.BLOCKED -> "Stride needs location access to record. Allow it under Permissions in the app's settings."
                        else -> "Stride uses GPS to record your route. It's kept on this phone and in your phone's own backup."
                    },
                    style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted,
                )
            }
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(66.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LocalAccent.current, contentColor = StrideColors.Ink),
            ) {
                if (location == LocationState.READY || location == LocationState.NO_PERMISSION) {
                    Icon(StrideIcons.Play, null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.size(12.dp))
                }
                Text(
                    when (location) {
                        LocationState.OFF -> "turn on location"
                        LocationState.BLOCKED -> "open settings"
                        else -> "start ${sports[sport].lowercase()}"
                    },
                    fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.4).sp,
                )
            }
        }
    }
}

private fun isLocationOn(context: Context): Boolean =
    context.getSystemService(LocationManager::class.java)?.let { LocationManagerCompat.isLocationEnabled(it) } ?: false

@Composable
private fun ShortcutTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(22.dp),
        color = if (selected) StrideColors.PrimaryContainer else StrideColors.SurfaceContainer,
        modifier = modifier.height(78.dp).semantics { this.selected = selected },
    ) {
        Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
            Icon(icon, null, tint = StrideColors.Primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StrideColors.Ink)
        }
    }
}
