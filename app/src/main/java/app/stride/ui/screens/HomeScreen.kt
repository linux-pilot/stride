package app.stride.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.data.Activity
import app.stride.data.SampleData
import app.stride.data.db.ActivityEntity
import app.stride.recording.Dates
import app.stride.recording.Format
import app.stride.recording.LatLon
import app.stride.recording.paceSecPerKm
import app.stride.stride
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.NumberWithUnit
import app.stride.ui.components.Pill
import app.stride.ui.components.RoundIconButton
import app.stride.ui.components.Stat
import app.stride.ui.components.toSketch
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons

private val sportFilters = listOf("All", "Run", "Ride")

@Composable
fun HomeScreen(onOpenActivity: (String) -> Unit) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val saved by remember { context.stride.database.activities().observeSaved() }.collectAsStateWithLifecycle(initialValue = null)
    // Until the first activity is saved, show the sample cards so the screen isn't empty.
    val mine = saved?.map { it.toCard() }
    val showingSamples = mine != null && mine.isEmpty()
    val activities = when {
        mine == null -> emptyList()
        showingSamples -> SampleData.recent
        else -> mine
    }
    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(StrideColors.Surface)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Greeting() }
        item { WeekCard() }
        item {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Your activities", style = MaterialTheme.typography.titleMedium, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sportFilters.forEachIndexed { i, label ->
                        Pill(label, selected = filter == i, onClick = { filter = i })
                    }
                }
            }
        }
        if (showingSamples) {
            item {
                Text(
                    "These are sample activities. Record one and it shows up here.",
                    style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        val shown = activities.filter { filter == 0 || it.sport == sportFilters[filter] }
        items(shown, key = { it.id }) { ActivityCard(it, onClick = { onOpenActivity(it.id) }) }
    }
}

@Composable
private fun Greeting() {
    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("good morning", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = StrideColors.InkMuted)
            Text("aanya", style = MaterialTheme.typography.headlineLarge, fontSize = 32.sp, lineHeight = 32.sp, color = StrideColors.Ink)
        }
        RoundIconButton(StrideIcons.Search, "Search your activities", onClick = {})
    }
}

@Composable
private fun WeekCard() {
    val accent = LocalAccent.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(accent)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("THIS WEEK", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = StrideColors.Ink)
                NumberWithUnit("18.4", " / 25 km", MaterialTheme.typography.displayMedium, 20.sp, color = StrideColors.Ink)
            }
            Row(
                Modifier.clip(CircleShape).background(StrideColors.Ink).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(StrideIcons.Bolt, null, tint = accent, modifier = Modifier.size(14.dp))
                Text("12 days", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StrideColors.Surface)
            }
        }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(StrideColors.Ink.copy(alpha = 0.14f))) {
            Box(Modifier.fillMaxWidth(0.74f).fillMaxHeight().clip(CircleShape).background(StrideColors.Ink))
        }
        EqualRow(gap = 6.dp) {
            SampleData.weekDays.forEachIndexed { i, day ->
                val done = SampleData.weekActive[i]
                val today = i == SampleData.TODAY_INDEX
                Box(
                    Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                done -> StrideColors.Ink
                                today -> StrideColors.Surface
                                else -> StrideColors.Ink.copy(alpha = 0.1f)
                            },
                        )
                        .then(if (today) Modifier.border(2.dp, StrideColors.Ink, RoundedCornerShape(12.dp)) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(day, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (done) StrideColors.Surface else StrideColors.Ink)
                }
            }
        }
    }
}

@Composable
private fun ActivityCard(activity: Activity, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val context = LocalContext.current
    // Saved activities load their track lazily; sample cards carry theirs.
    val route by produceState(activity.route, activity.id) {
        if (value.isEmpty()) {
            value = context.stride.database.activities().acceptedWaypoints(activity.id).map { LatLon(it.latitude, it.longitude) }.toSketch()
        }
    }
    Surface(onClick = onClick, shape = RoundedCornerShape(32.dp), color = StrideColors.SurfaceCard) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${activity.ago} · ${activity.sport}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = StrideColors.InkMuted, modifier = Modifier.weight(1f))
                activity.highlight?.let {
                    Row(
                        Modifier.height(28.dp).clip(CircleShape).background(accent).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(StrideIcons.Star, null, tint = StrideColors.Ink, modifier = Modifier.size(12.dp))
                        Text(it, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = StrideColors.Ink)
                    }
                }
            }
            Text(activity.title, style = MaterialTheme.typography.headlineSmall, color = StrideColors.Ink)
            EqualRow {
                Stat("Distance", activity.distance, Modifier.weight(1f))
                Stat("Pace", activity.pace, Modifier.weight(1f))
                Stat("Time", activity.time, Modifier.weight(1f))
            }
            MapSketch(
                route,
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp)),
                startColor = accent,
            )
        }
    }
}

private fun ActivityEntity.toCard(): Activity {
    val ride = sport == "Ride"
    val speedKmh = if (timerTimeMs > 0) distanceM / (timerTimeMs / 1000.0) * 3.6 else 0.0
    return Activity(
        id = guid,
        ago = Dates.label(startTimeMs),
        sport = sport,
        title = title ?: Dates.defaultTitle(startTimeMs, sport),
        distance = "${Format.km(distanceM)} km",
        pace = if (ride) "%.1f km/h".format(speedKmh) else "${Format.pace(paceSecPerKm(distanceM, timerTimeMs))} /km",
        time = Format.clock(timerTimeMs),
        highlight = null,
        route = emptyList(),
    )
}
