package app.stride.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stride.data.SampleData
import app.stride.data.Split
import app.stride.recording.Dates
import app.stride.recording.EFFORT_LABELS
import app.stride.recording.Format
import app.stride.recording.LatLon
import app.stride.recording.SplitTracker
import app.stride.recording.paceSecPerKm
import app.stride.stride
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.RoundIconButton
import app.stride.ui.components.Stat
import app.stride.ui.components.toSketch
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons

@Composable
fun ActivityScreen(id: String, onBack: () -> Unit) {
    val accent = LocalAccent.current
    val context = LocalContext.current
    val loaded by produceState<ActivityDetail?>(if (SampleData.recent.any { it.id == id }) sampleDetail() else null, id) {
        if (value == null) value = loadDetail(context, id)
    }
    val detail = loaded ?: return Box(Modifier.fillMaxSize().background(StrideColors.Surface))
    Box(Modifier.fillMaxSize().background(StrideColors.Surface)) {
        MapSketch(detail.route, Modifier.fillMaxWidth().height(320.dp), startColor = accent)
        Row(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 20.dp).fillMaxWidth()) {
            RoundIconButton(StrideIcons.Back, "Back", onClick = onBack, container = StrideColors.Surface)
        }

        Column(
            Modifier
                .padding(top = 284.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                .background(StrideColors.Surface)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(detail.subtitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = StrideColors.InkMuted)
                Text(detail.title, style = MaterialTheme.typography.headlineMedium, color = StrideColors.Ink)
                if (detail.sample) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.height(34.dp).clip(CircleShape).background(accent).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(StrideIcons.Star, null, tint = StrideColors.Ink, modifier = Modifier.size(14.dp))
                        Text("2 PRs", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StrideColors.Ink)
                    }
                    Box(Modifier.height(34.dp).clip(CircleShape).background(StrideColors.PrimarySoft).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text("Fastest 1 km yet", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF2E1A8F))
                    }
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(StrideColors.SurfaceCard).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    EqualRow {
                        Stat("Distance", detail.distance, Modifier.weight(1f), valueSize = 22.sp)
                        Stat("Moving time", detail.movingTime, Modifier.weight(1f), valueSize = 22.sp)
                        Stat(detail.paceLabel, detail.pace, Modifier.weight(1f), valueSize = 22.sp)
                    }
                    EqualRow {
                        Stat("Elev gain", detail.elevation, Modifier.weight(1f), valueSize = 22.sp)
                        Stat(detail.thirdLabel, detail.third, Modifier.weight(1f), valueSize = 22.sp)
                        Stat("Effort", detail.effort, Modifier.weight(1f), valueSize = 22.sp)
                    }
                }
                if (detail.splits.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Splits", style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
                    val fastest = detail.splits.maxBy { it.fraction }
                    detail.splits.forEach { split ->
                        val best = split == fastest
                        Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${split.km}", style = MaterialTheme.typography.labelSmall, color = StrideColors.InkMuted, modifier = Modifier.width(18.dp))
                            Box(Modifier.weight(1f).height(14.dp).clip(CircleShape).background(StrideColors.SurfaceContainer)) {
                                Box(
                                    Modifier.fillMaxWidth(split.fraction).fillMaxHeight().clip(CircleShape)
                                        .background(if (best) StrideColors.Primary else Color(0xFFB9ABFF)),
                                )
                            }
                            Text(
                                split.pace, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.width(36.dp),
                                fontWeight = if (best) FontWeight.ExtraBold else FontWeight.Bold,
                                color = if (best) StrideColors.Primary else StrideColors.Ink,
                            )
                        }
                    }
                }
                if (detail.sample) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("vs your last 5 runs", style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
                    EqualRow {
                        listOf("Pace" to "−0:14 /km", "Distance" to "+0.8 km", "Avg HR" to "−3 bpm").forEach { (label, delta) ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(StrideColors.SurfaceContainer).padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = StrideColors.InkMuted)
                                Text(delta, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF145C32))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ActivityDetail(
    val title: String,
    val subtitle: String,
    val route: List<Offset>,
    val distance: String,
    val movingTime: String,
    val paceLabel: String,
    val pace: String,
    val elevation: String,
    val thirdLabel: String,
    val third: String,
    val effort: String,
    val splits: List<Split>,
    /** Placeholder content: shows the sample badges and comparison card. */
    val sample: Boolean,
)

private fun sampleDetail() = ActivityDetail(
    title = "morning run, felt unreal", subtitle = "Today, 6:42 AM · Run", route = SampleData.sampleRoute,
    distance = "5.24 km", movingTime = "32:18", paceLabel = "Avg pace", pace = "6:10", elevation = "48 m",
    thirdLabel = "Avg HR", third = "148", effort = "steady", splits = SampleData.splits, sample = true,
)

/** A saved activity from the database, with splits rebuilt from its accepted waypoints. */
private suspend fun loadDetail(context: Context, guid: String): ActivityDetail? {
    val dao = context.stride.database.activities()
    val activity = dao.get(guid) ?: return null
    val points = dao.acceptedWaypoints(guid)
    val tracker = SplitTracker()
    points.forEach { tracker.add(it.distanceM, it.timerTimeMs) }
    val fastest = tracker.splits.minOrNull()
    val splits = tracker.splits.mapIndexed { i, ms ->
        Split(i + 1, Format.pace(ms / 1000.0), (fastest!!.toFloat() / ms * 0.94f).coerceIn(0.1f, 0.94f))
    }
    val ride = activity.sport == "Ride"
    val speedKmh = if (activity.timerTimeMs > 0) activity.distanceM / (activity.timerTimeMs / 1000.0) * 3.6 else 0.0
    return ActivityDetail(
        title = activity.title ?: Dates.defaultTitle(activity.startTimeMs, activity.sport),
        subtitle = "${Dates.label(activity.startTimeMs)} · ${activity.sport}",
        route = points.map { LatLon(it.latitude, it.longitude) }.toSketch(margin = 0.2f),
        distance = "${Format.km(activity.distanceM)} km",
        movingTime = Format.clock(activity.timerTimeMs),
        paceLabel = if (ride) "Avg speed" else "Avg pace",
        pace = if (ride) "%.1f".format(speedKmh) else Format.pace(paceSecPerKm(activity.distanceM, activity.timerTimeMs)),
        elevation = "%.0f m".format(activity.elevationGainM),
        thirdLabel = "Elapsed",
        third = Format.clock(activity.elapsedTimeMs),
        effort = activity.effort?.let { EFFORT_LABELS.getOrNull(it) } ?: "–",
        splits = splits,
        sample = false,
    )
}
