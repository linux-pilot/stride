package app.stride.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import app.stride.data.GoalText
import app.stride.data.Overview
import app.stride.data.db.ActivityEntity
import app.stride.data.db.GoalKind
import app.stride.data.db.GoalPeriod
import app.stride.recording.Dates
import app.stride.recording.Format
import app.stride.recording.LatLon
import app.stride.recording.paceSecPerKm
import app.stride.stride
import app.stride.update.UpdateCard
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.NumberWithUnit
import app.stride.ui.components.Pill
import app.stride.ui.components.Stat
import app.stride.ui.components.toSketch
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons
import java.time.LocalTime

@Composable
fun HomeScreen(onOpenActivity: (String) -> Unit, onRecord: () -> Unit) {
    val repo = LocalContext.current.stride.repository
    val saved by repo.saved.collectAsStateWithLifecycle()
    val overview by repo.overview.collectAsStateWithLifecycle()
    val profile by repo.profile.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val activities = saved ?: return Box(Modifier.fillMaxSize().background(StrideColors.Surface))
    // Offer a filter only for sports you've actually recorded.
    val sportsUsed = activities.map { it.sport }.distinct()
    val sport = filter?.takeIf { it in sportsUsed } // a sport you've since deleted counts as "All"
    val shown = activities.filter { sport == null || it.sport == sport }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(StrideColors.Surface)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Greeting(profile.name) }
        item { UpdateCard() }
        overview?.let { o -> item { WeekCard(o) } }
        if (activities.isEmpty()) {
            item { EmptyActivities(onRecord) }
        } else {
            item {
                Text("Your activities", style = MaterialTheme.typography.titleMedium, color = StrideColors.Ink, modifier = Modifier.padding(horizontal = 4.dp))
            }
            if (sportsUsed.size > 1) {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("All", selected = sport == null, onClick = { filter = null })
                        sportsUsed.forEach { s -> Pill(s, selected = sport == s, onClick = { filter = s }) }
                    }
                }
            }
            items(shown, key = { it.guid }) { activity ->
                ActivityCard(activity, isRecord = overview?.recordHolders?.contains(activity.guid) == true, onClick = { onOpenActivity(activity.guid) })
            }
        }
    }
}

@Composable
private fun Greeting(name: String) {
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "good morning"
        in 12..16 -> "good afternoon"
        in 17..21 -> "good evening"
        else -> "hey there"
    }
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(greeting, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = StrideColors.InkMuted)
        Text(
            name.trim().split(" ").firstOrNull()?.lowercase()?.ifBlank { null } ?: "ready?",
            style = MaterialTheme.typography.headlineLarge, fontSize = 32.sp, lineHeight = 32.sp, color = StrideColors.Ink, maxLines = 1,
        )
    }
}

@Composable
private fun WeekCard(o: Overview) {
    val accent = LocalAccent.current
    val week = o.week
    // The weekly distance goal for every sport (or failing that, any weekly distance goal) sets the bar.
    val weekly = o.goals.filter { it.goal.kind == GoalKind.DISTANCE && it.goal.period == GoalPeriod.WEEK }
        .let { list -> list.firstOrNull { it.goal.sport == null } ?: list.firstOrNull() }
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
                val label = weekly?.goal?.sport?.let { "THIS WEEK · ${it.uppercase()}S" } ?: "THIS WEEK"
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = StrideColors.Ink)
                val km = if (weekly != null) weekly.current / 1000 else week.distanceKm
                NumberWithUnit(
                    Format.kmShort(km),
                    if (weekly != null) " / ${GoalText.amount(GoalKind.DISTANCE, weekly.goal.target)}" else " km",
                    MaterialTheme.typography.displayMedium, 20.sp, color = StrideColors.Ink,
                )
            }
            if (o.currentStreakDays > 0) {
                Row(
                    Modifier.clip(CircleShape).background(StrideColors.Ink).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(StrideIcons.Bolt, null, tint = accent, modifier = Modifier.size(14.dp))
                    Text(
                        "${o.currentStreakDays} ${if (o.currentStreakDays == 1) "day" else "days"}",
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StrideColors.Surface,
                    )
                }
            }
        }
        if (weekly != null) {
            Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(StrideColors.Ink.copy(alpha = 0.14f))) {
                if (weekly.fraction > 0f) Box(Modifier.fillMaxWidth(weekly.fraction).fillMaxHeight().clip(CircleShape).background(StrideColors.Ink))
            }
        }
        EqualRow(gap = 6.dp) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, day ->
                val done = week.days[i]
                val today = i == week.todayIndex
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
private fun EmptyActivities(onRecord: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.SurfaceCard).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("no activities yet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
        Text(
            "Record a run, ride, walk or hike and it shows up here, along with your stats, streaks and records.",
            style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted,
        )
        Button(
            onClick = onRecord,
            modifier = Modifier.height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Ink, contentColor = StrideColors.Surface),
        ) { Text("Start recording", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun ActivityCard(activity: ActivityEntity, isRecord: Boolean, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val repo = LocalContext.current.stride.repository
    val route by produceState(emptyList<androidx.compose.ui.geometry.Offset>(), activity.guid) {
        value = repo.thumbnailTrack(activity).map { LatLon(it.latitude, it.longitude) }.toSketch()
    }
    val ride = activity.sport == "Ride"
    val speedKmh = if (activity.timerTimeMs > 0) activity.distanceM / (activity.timerTimeMs / 1000.0) * 3.6 else 0.0
    Surface(onClick = onClick, shape = RoundedCornerShape(32.dp), color = StrideColors.SurfaceCard) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${Dates.label(activity.startTimeMs)} · ${activity.sport}", style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Normal, color = StrideColors.InkMuted, modifier = Modifier.weight(1f),
                )
                if (isRecord) {
                    Row(
                        Modifier.height(28.dp).clip(CircleShape).background(accent).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(StrideIcons.Star, null, tint = StrideColors.Ink, modifier = Modifier.size(12.dp))
                        Text("PR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = StrideColors.Ink)
                    }
                }
            }
            Text(activity.title ?: Dates.defaultTitle(activity.startTimeMs, activity.sport), style = MaterialTheme.typography.headlineSmall, color = StrideColors.Ink)
            EqualRow {
                Stat("Distance", "${Format.km(activity.distanceM)} km", Modifier.weight(1f))
                if (ride) {
                    Stat("Speed", "%.1f km/h".format(speedKmh), Modifier.weight(1f))
                } else {
                    Stat("Pace", "${Format.pace(paceSecPerKm(activity.distanceM, activity.timerTimeMs))} /km", Modifier.weight(1f))
                }
                Stat("Time", Format.clock(activity.timerTimeMs), Modifier.weight(1f))
            }
            if (route.size >= 2) {
                MapSketch(route, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp)), startColor = accent)
            }
        }
    }
}
