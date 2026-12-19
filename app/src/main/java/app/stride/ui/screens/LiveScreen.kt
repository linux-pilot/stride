package app.stride.ui.screens

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.recording.Format
import app.stride.recording.GpsStatus
import app.stride.recording.RecordingService
import app.stride.recording.RecordingStatus
import app.stride.recording.paceFromSpeed
import app.stride.recording.paceSecPerKm
import app.stride.stride
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.NumberWithUnit
import app.stride.ui.components.RoundIconButton
import app.stride.ui.components.toSketch
import app.stride.ui.theme.DisplayFont
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons
import kotlinx.coroutines.launch

/** Live recording, fed by [app.stride.recording.Recorder] through its state flow. */
@Composable
fun LiveScreen(onFinish: () -> Unit) {
    val accent = LocalAccent.current
    val context = LocalContext.current
    val recorder = context.stride.recorder
    val state by recorder.state.collectAsStateWithLifecycle()
    val repo = context.stride.repository
    val audioCues = repo.profile.collectAsStateWithLifecycle().value.audioCues
    val scope = rememberCoroutineScope()
    val moving = state.status == RecordingStatus.RECORDING
    val ride = state.sport == "Ride"
    LightSystemBarIcons()

    val statusText = when (state.status) {
        RecordingStatus.RECORDING -> if (state.gps == GpsStatus.OK) "Recording" else if (state.gps == GpsStatus.LOST) "GPS lost" else "Finding GPS"
        RecordingStatus.AUTO_PAUSED -> "Auto-paused"
        RecordingStatus.PAUSED -> "Paused"
        else -> "Not recording"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(StrideColors.Night)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.height(44.dp).clip(CircleShape).background(StrideColors.NightChip).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (moving && state.gps == GpsStatus.OK) accent else StrideColors.NightMuted))
                Text("$statusText · ${state.sport}", style = MaterialTheme.typography.labelLarge, color = StrideColors.NightText)
            }
            Spacer(Modifier.weight(1f))
            RoundIconButton(
                if (audioCues) StrideIcons.Speaker else StrideIcons.SpeakerOff, if (audioCues) "Turn audio cues off" else "Turn audio cues on",
                onClick = { scope.launch { repo.updateProfile { it.copy(audioCues = !it.audioCues) } } },
                container = if (audioCues) StrideColors.NightChip else StrideColors.NightCard, tint = StrideColors.NightText,
            )
        }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                Format.clock(state.timerMs),
                fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 92.sp, lineHeight = 92.sp, letterSpacing = (-4).sp,
                color = StrideColors.NightText, textAlign = TextAlign.Center,
            )
            Text("MOVING TIME", style = MaterialTheme.typography.labelMedium, letterSpacing = 0.6.sp, color = StrideColors.NightMuted)
        }

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(accent).padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("DISTANCE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = StrideColors.Ink)
                NumberWithUnit(Format.km(state.distanceM), " km", MaterialTheme.typography.displayLarge, 24.sp, color = StrideColors.Ink)
            }
            Column(Modifier.padding(bottom = 6.dp), horizontalAlignment = Alignment.End) {
                Text("km ${state.splitsMs.size + 1} split", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = StrideColors.Ink)
                Text(Format.clock(state.currentSplitMs), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
            }
        }

        EqualRow {
            if (ride) {
                LiveTile("Speed now", "%.1f".format(state.speedMps * 3.6f), " km/h", Modifier.weight(1f))
                LiveTile("Avg speed", "%.1f".format(if (state.timerMs > 0) state.distanceM / (state.timerMs / 1000.0) * 3.6 else 0.0), " km/h", Modifier.weight(1f))
            } else {
                LiveTile("Pace now", Format.pace(paceFromSpeed(state.speedMps)), " /km", Modifier.weight(1f))
                LiveTile("Avg pace", Format.pace(paceSecPerKm(state.distanceM, state.timerMs)), " /km", Modifier.weight(1f))
            }
        }
        EqualRow {
            LiveTile("Elapsed", Format.clock(state.elapsedMs), "", Modifier.weight(1f))
            LiveTile("Elevation gain", "%.0f".format(state.elevationGainM), " m", Modifier.weight(1f))
        }

        MapSketch(
            route = state.route.toSketch(),
            dark = true,
            endColor = accent,
            modifier = Modifier.fillMaxWidth().weight(1f).heightIn(min = 72.dp).clip(RoundedCornerShape(26.dp)),
        )

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Surface(
                onClick = { scope.launch { recorder.lap() } }, shape = CircleShape, color = StrideColors.Night, contentColor = StrideColors.NightText,
                border = BorderStroke(2.dp, Color4A4356), modifier = Modifier.size(72.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                    Icon(StrideIcons.Flag, null, modifier = Modifier.size(20.dp))
                    Text(if (state.laps > 0) "Lap ${state.laps + 1}" else "Lap", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            val paused = state.status == RecordingStatus.PAUSED
            Surface(
                onClick = {
                    scope.launch {
                        if (paused) {
                            recorder.resume()
                            RecordingService.start(context)
                        } else {
                            recorder.pause()
                        }
                    }
                },
                shape = RoundedCornerShape(34.dp), color = accent, modifier = Modifier.size(96.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (paused) StrideIcons.Play else StrideIcons.Pause,
                        if (paused) "Resume" else "Pause",
                        tint = StrideColors.Ink, modifier = Modifier.size(34.dp),
                    )
                }
            }
            Surface(
                onClick = { scope.launch { recorder.finish(); onFinish() } },
                shape = CircleShape, color = StrideColors.NightText, contentColor = StrideColors.Ink, modifier = Modifier.size(72.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                    Icon(StrideIcons.Stop, null, modifier = Modifier.size(18.dp))
                    Text("Finish", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** The dark recording screen needs light status/nav bar icons; restore the previous look on exit. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().first()
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val status = controller.isAppearanceLightStatusBars
        val nav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = status
            controller.isAppearanceLightNavigationBars = nav
        }
    }
}

private val Color4A4356 = androidx.compose.ui.graphics.Color(0xFF4A4356)

@Composable
private fun LiveTile(label: String, value: String, unit: String, modifier: Modifier = Modifier, badge: String? = null) {
    Column(
        modifier.clip(RoundedCornerShape(26.dp)).background(StrideColors.NightCard).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = StrideColors.NightMuted)
            if (badge != null) {
                Text(
                    badge,
                    modifier = Modifier.clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xFFFFB59C)).padding(horizontal = 8.dp, vertical = 2.dp),
                    fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = androidx.compose.ui.graphics.Color(0xFF3B1408),
                )
            }
        }
        NumberWithUnit(
            value, unit,
            MaterialTheme.typography.titleLarge.copy(fontSize = 30.sp, letterSpacing = (-1).sp),
            14.sp, unitColor = StrideColors.NightMuted, color = StrideColors.NightText,
        )
    }
}
