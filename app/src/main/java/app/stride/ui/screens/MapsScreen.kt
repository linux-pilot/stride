package app.stride.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.data.db.TrackPoint
import app.stride.recording.Dates
import app.stride.recording.Format
import app.stride.recording.LatLon
import app.stride.stride
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.Pill
import app.stride.ui.components.Projection
import app.stride.ui.components.RoundIconButton
import app.stride.ui.components.Stat
import app.stride.ui.components.toSketch
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons

/**
 * Your own routes, one at a time, with every other route you've recorded drawn faintly
 * at the same scale. Drawn on-device on a metre grid: no map tiles are fetched.
 */
@Composable
fun MapsScreen(onOpenActivity: (String) -> Unit, onGoAgain: (sport: String) -> Unit) {
    val accent = LocalAccent.current
    val repo = LocalContext.current.stride.repository
    val saved by repo.saved.collectAsStateWithLifecycle()
    val activities = saved ?: return Box(Modifier.fillMaxSize().background(StrideColors.MapGround))
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var index by rememberSaveable { mutableIntStateOf(0) }

    // Any distance means at least two accepted GPS points, so there's a route to draw.
    val withRoutes = activities.filter { it.distanceM > 0 }
    val sportsUsed = withRoutes.map { it.sport }.distinct()
    val sport = filter?.takeIf { it in sportsUsed } // a sport you've since deleted counts as "All"
    val shown = withRoutes.filter { sport == null || it.sport == sport }
    if (shown.isEmpty()) return EmptyMaps()
    val i = index.coerceIn(0, shown.lastIndex)
    val selected = shown[i]

    // Full detail for the route on show; rough outlines for the rest.
    val focus by produceState<List<LatLon>?>(null, selected.guid) {
        value = repo.track(selected.guid).map { LatLon(it.latitude, it.longitude) }
    }
    val rough by produceState<Map<String, List<TrackPoint>>>(emptyMap(), activities) { value = repo.roughTracks() }
    val (route, ghosts) = remember(focus, shown, rough) {
        val points = focus.orEmpty()
        if (points.isEmpty()) return@remember emptyList<Offset>() to emptyList()
        val projection = Projection(points.first())
        val shownIds = shown.mapTo(HashSet()) { it.guid }
        points.toSketch(projection) to rough.filterKeys { it != selected.guid && it in shownIds }.values.map { track ->
            track.map { LatLon(it.latitude, it.longitude) }.toSketch(projection, maxPoints = 150)
        }
    }

    Box(Modifier.fillMaxSize()) {
        MapSketch(
            route, Modifier.fillMaxSize(), startColor = accent, ghostRoutes = ghosts, padding = 0.1f,
            insetTop = 140.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), insetBottom = 250.dp,
        )

        Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("your routes", style = MaterialTheme.typography.headlineLarge, color = StrideColors.Ink, modifier = Modifier.padding(horizontal = 4.dp))
            if (sportsUsed.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("All", selected = sport == null, onClick = { filter = null; index = 0 }, unselectedContainer = StrideColors.Surface)
                    sportsUsed.forEach { s ->
                        Pill(s, selected = sport == s, onClick = { filter = s; index = 0 }, unselectedContainer = StrideColors.Surface)
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.Surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${Dates.label(selected.startTimeMs)} · ${selected.sport} · ${i + 1} of ${shown.size}",
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = StrideColors.InkMuted, maxLines = 1,
                    )
                    Text(
                        selected.title ?: Dates.defaultTitle(selected.startTimeMs, selected.sport),
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink, maxLines = 1,
                    )
                }
                if (shown.size > 1) {
                    RoundIconButton(StrideIcons.Back, "Newer route", onClick = { index = (i - 1 + shown.size) % shown.size }, container = StrideColors.SurfaceContainer)
                    RoundIconButton(StrideIcons.Forward, "Older route", onClick = { index = (i + 1) % shown.size }, container = StrideColors.SurfaceContainer)
                }
            }
            EqualRow {
                Stat("Distance", "${Format.km(selected.distanceM)} km", Modifier.weight(1f), valueSize = 18.sp)
                Stat("Elevation", "%.0f m".format(selected.elevationGainM), Modifier.weight(1f), valueSize = 18.sp)
                Stat("Time", Format.clock(selected.timerTimeMs), Modifier.weight(1f), valueSize = 18.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onGoAgain(selected.sport) },
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Primary, contentColor = Color.White),
                ) {
                    Icon(StrideIcons.Play, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Go again", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Surface(
                    onClick = { onOpenActivity(selected.guid) }, modifier = Modifier.height(52.dp), shape = CircleShape,
                    color = StrideColors.Surface, border = BorderStroke(1.5.dp, StrideColors.Outline),
                ) {
                    Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                        Text("Details", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = StrideColors.Ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMaps() {
    Box(Modifier.fillMaxSize()) {
        MapSketch(emptyList(), Modifier.fillMaxSize())
        Column(
            Modifier.align(Alignment.Center).padding(24.dp).clip(RoundedCornerShape(32.dp)).background(StrideColors.Surface).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("no routes yet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
            Text(
                "Every route you record with GPS shows up here, drawn on top of each other so you can see where you go.",
                style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted,
            )
        }
    }
}
