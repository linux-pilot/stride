package app.stride.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.recording.RecordingService
import app.stride.stride
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.Pill
import app.stride.ui.components.RoundIconButton
import app.stride.ui.theme.DisplayFont
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons
import kotlinx.coroutines.launch

private val sports = listOf("Run", "Ride", "Walk", "Hike")

@Composable
fun RecordScreen(onStarted: () -> Unit) {
    var sport by rememberSaveable { mutableIntStateOf(0) }
    var autoPause by rememberSaveable { mutableStateOf(true) }
    val context = LocalContext.current
    val recorder = context.stride.recorder
    val recording by recorder.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var hasLocation by remember { mutableStateOf(RecordingService.hasLocationPermission(context)) }
    var starting by remember { mutableStateOf(false) }

    // Already recording (e.g. the Record tab was tapped mid-run): show the live screen.
    LaunchedEffect(recording.isActive) { if (recording.isActive && !starting) onStarted() }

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
        hasLocation = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (hasLocation) startRecording()
    }
    val onStart = {
        if (hasLocation) {
            startRecording()
        } else {
            permissions.launch(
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
            Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 20.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.height(44.dp).clip(CircleShape).background(StrideColors.Surface).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (hasLocation) StrideColors.Success else StrideColors.Error))
                Text(if (hasLocation) "GPS ready" else "Location access needed", style = MaterialTheme.typography.labelLarge, color = StrideColors.Ink)
            }
            Spacer(Modifier.weight(1f))
            RoundIconButton(StrideIcons.Layers, "Map layers", onClick = {}, container = StrideColors.Surface)
            RoundIconButton(StrideIcons.Settings, "Record settings", onClick = {}, container = StrideColors.Surface)
        }

        Column(Modifier.align(Alignment.BottomCenter).padding(12.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(onClick = {}, shape = RoundedCornerShape(18.dp), color = StrideColors.Surface, modifier = Modifier.padding(end = 4.dp).size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(StrideIcons.Locate, "Center on my location", tint = StrideColors.Primary, modifier = Modifier.size(22.dp))
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(36.dp))
                    .background(StrideColors.Surface)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("ready to ${sports[sport].lowercase()}?", style = MaterialTheme.typography.headlineMedium, fontSize = 30.sp, color = StrideColors.Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sports.forEachIndexed { i, s -> Pill(s, selected = i == sport, onClick = { sport = i }, height = 44.dp) }
                    Surface(onClick = {}, shape = CircleShape, color = StrideColors.SurfaceContainer, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(StrideIcons.Plus, "More sports", tint = StrideColors.Ink, modifier = Modifier.size(18.dp)) }
                    }
                }
                EqualRow {
                    ShortcutTile(StrideIcons.Route, "Route", Modifier.weight(1f))
                    ShortcutTile(StrideIcons.Speaker, "Audio cues", Modifier.weight(1f))
                    ShortcutTile(
                        StrideIcons.Pause, if (autoPause) "Auto-pause on" else "Auto-pause off", Modifier.weight(1f),
                        selected = autoPause, onClick = { autoPause = !autoPause },
                    )
                }
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(66.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalAccent.current, contentColor = StrideColors.Ink),
                ) {
                    Icon(StrideIcons.Play, null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.size(12.dp))
                    Text("start ${sports[sport].lowercase()}", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.4).sp)
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, selected: Boolean = false, onClick: () -> Unit = {}) {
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
