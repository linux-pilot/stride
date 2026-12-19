package app.stride.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.data.Overview
import app.stride.data.Period
import app.stride.data.PeriodSummary
import app.stride.data.db.ProfileEntity
import app.stride.recording.Format
import app.stride.stride
import app.stride.update.UpdateSettings
import app.stride.ui.components.Avatar
import app.stride.ui.components.EqualRow
import app.stride.ui.components.NumberWithUnit
import app.stride.ui.components.RoundIconButton
import app.stride.ui.components.Segmented
import app.stride.ui.theme.AccentOptions
import app.stride.ui.theme.DisplayFont
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons
import kotlinx.coroutines.launch
import kotlin.math.abs

private val sportColors = listOf(Color(0xFF4B2FD1), Color(0xFFB9ABFF), Color(0xFFE3DCFF), Color(0xFF8A7FB8))
private val UpInk = Color(0xFF145C32)
private val DownInk = Color(0xFF8A1C1C)

@Composable
fun YouScreen() {
    val accent = LocalAccent.current
    val repo = LocalContext.current.stride.repository
    val overview by repo.overview.collectAsStateWithLifecycle()
    val profile by repo.profile.collectAsStateWithLifecycle()
    var period by rememberSaveable { mutableIntStateOf(1) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val o = overview ?: return Box(Modifier.fillMaxSize().background(StrideColors.Surface))
    val summary = o.periods.getValue(Period.entries[period])

    LazyColumn(
        Modifier.fillMaxSize().background(StrideColors.Surface).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Avatar(initials(profile.name), accent, StrideColors.Ink, size = 68.dp, shape = RoundedCornerShape(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        profile.name.ifBlank { "you" }.lowercase(), style = MaterialTheme.typography.headlineMedium,
                        fontSize = 26.sp, lineHeight = 27.sp, color = StrideColors.Ink, maxLines = 1,
                    )
                    Text(
                        "${Format.kmShort(o.lifetimeKm)} km lifetime · ${o.totalActivities} ${plural(o.totalActivities, "activity", "activities")}",
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = StrideColors.InkMuted,
                    )
                }
                RoundIconButton(StrideIcons.Settings, "Settings", onClick = { showSettings = true })
            }
        }
        item { Segmented(listOf("Week", "Month", "Year"), period, { period = it }) }
        item { PeriodCard(summary) }
        item { TotalsGrid(summary) }
        item {
            EqualRow(gap = 10.dp) {
                BigTile(
                    StrideIcons.Bolt, "${o.currentStreakDays} ${plural(o.currentStreakDays, "day", "days")}", "current streak",
                    accent, StrideColors.Ink, StrideColors.Ink, Modifier.weight(1f),
                )
                BigTile(
                    StrideIcons.Clock, Format.hoursMinutes(summary.movingTimeMs), "moving, ${summary.label.lowercase()}",
                    StrideColors.Ink, StrideColors.Surface, Color(0xFFCFC8DE), Modifier.weight(1f),
                )
            }
        }
        if (o.paceTrend.count { it != null } >= 2) item { PaceTrendCard(o.paceTrend) }
        if (o.sportMixThisYear.isNotEmpty()) item { SportMixCard(o) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionTitle("Best efforts")
                EqualRow {
                    listOf("1 km" to o.best1kMs, "5 km" to o.best5kMs, "10 km" to o.best10kMs).forEach { (distance, ms) ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(StrideColors.SurfaceContainer).padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(distance, style = MaterialTheme.typography.labelSmall, color = StrideColors.InkMuted)
                            Text(Format.effort(ms), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp, color = StrideColors.Ink)
                        }
                    }
                }
            }
        }
        item {
            val records = listOf(
                "Longest run" to o.longestRunM?.let { "${Format.km(it)} km" },
                "Longest ride" to o.longestRideM?.let { "${Format.km(it)} km" },
                "Biggest climb" to o.biggestClimbM?.let { "%,.0f m".format(it) },
                "Longest streak" to o.longestStreakDays.takeIf { it > 0 }?.let { "$it ${plural(it, "day", "days")}" },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionTitle("Personal records")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(StrideColors.SurfaceCard).padding(horizontal = 18.dp, vertical = 6.dp)) {
                    records.forEachIndexed { i, (label, value) ->
                        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted, modifier = Modifier.weight(1f))
                            Text(value ?: "–", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                        }
                        if (i < records.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(StrideColors.Outline.copy(alpha = 0.5f)))
                    }
                }
            }
        }
    }

    if (showSettings) SettingsSheet(profile, onDismiss = { showSettings = false })
}

private fun plural(n: Int, one: String, many: String) = if (n == 1) one else many

private fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "ME" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(profile: ProfileEntity, onDismiss: () -> Unit) {
    val repo = LocalContext.current.stride.repository
    val scope = rememberCoroutineScope()
    val name = rememberTextFieldState(profile.name)
    fun update(change: (ProfileEntity) -> ProfileEntity) {
        scope.launch { repo.updateProfile(change) }
    }

    ModalBottomSheet(
        onDismissRequest = {
            val typed = name.text.toString().trim()
            if (typed != profile.name) update { it.copy(name = typed) }
            onDismiss()
        },
        containerColor = StrideColors.Surface,
    ) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
            OutlinedTextField(state = name, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.SingleLine)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Accent color", style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentOptions.forEachIndexed { i, option ->
                        val on = i == profile.accentIndex
                        Surface(
                            onClick = { update { it.copy(accentIndex = i) } },
                            shape = CircleShape,
                            color = option.color,
                            modifier = Modifier
                                .size(56.dp)
                                .then(if (on) Modifier.border(3.dp, StrideColors.Ink, CircleShape) else Modifier)
                                .semantics { contentDescription = option.name; selected = on },
                        ) {
                            if (on) Box(contentAlignment = Alignment.Center) { Icon(StrideIcons.Check, null, tint = StrideColors.Ink, modifier = Modifier.size(24.dp)) }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Audio cues", style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
                    Text("Announce each kilometre while recording", style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted)
                }
                Switch(checked = profile.audioCues, onCheckedChange = { on -> update { it.copy(audioCues = on) } })
            }
            UpdateSettings()
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = StrideColors.Ink, modifier = Modifier.padding(horizontal = 4.dp))
}

/** Distance for the chosen period with one bar per day / week / month. */
@Composable
private fun PeriodCard(stats: PeriodSummary) {
    val max = stats.bars.maxOf { it.km }.coerceAtLeast(0.001)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.SurfaceCard).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stats.label, style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted)
                NumberWithUnit(Format.kmShort(stats.distanceKm), " km", MaterialTheme.typography.displayMedium, 18.sp, color = StrideColors.Ink)
            }
            stats.change?.let { change ->
                val up = change >= 0
                val ink = if (up) UpInk else DownInk
                Row(
                    Modifier.height(30.dp).clip(CircleShape).background(if (up) Color(0xFFDDF3E3) else Color(0xFFFBE0E0)).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(StrideIcons.TrendUp, null, tint = ink, modifier = Modifier.size(14.dp).rotate(if (up) 0f else 180f))
                    Text("${"%.0f".format(abs(change) * 100)}% vs ${stats.previousLabel}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = ink)
                }
            }
        }
        val dense = stats.bars.size > 7
        EqualRow(gap = if (dense) 4.dp else 10.dp, modifier = Modifier.height(110.dp)) {
            stats.bars.forEach { bar ->
                Column(Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
                    Box(
                        Modifier.fillMaxWidth().height((88 * bar.km / max).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(if (dense) 6.dp else 14.dp))
                            .background(
                                when {
                                    bar.km == 0.0 -> StrideColors.SurfaceContainer
                                    bar.current -> StrideColors.Primary
                                    else -> StrideColors.PrimaryContainer
                                },
                            )
                            .semantics { contentDescription = "${bar.label}: ${"%.1f".format(bar.km)} km" },
                    )
                    Text(
                        bar.label, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        fontWeight = if (bar.current) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (bar.current) StrideColors.Ink else StrideColors.InkMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun TotalsGrid(stats: PeriodSummary) {
    val cells = listOf(
        "Activities" to "${stats.activities}",
        "Elevation" to "%,.0f m".format(stats.elevationM),
        "Avg run pace" to (stats.runPaceSecPerKm?.let { "${Format.pace(it)} /km" } ?: "–"),
        "Active days" to "${stats.activeDays} / ${stats.daysSoFar}",
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cells.chunked(2).forEach { row ->
            EqualRow(gap = 10.dp) {
                row.forEach { (label, value) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(StrideColors.SurfaceContainer).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = StrideColors.InkMuted)
                        Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp, color = StrideColors.Ink)
                    }
                }
            }
        }
    }
}

/** Average run pace per week, last 8 weeks (gaps where there were no runs). Faster is drawn higher. */
@Composable
private fun PaceTrendCard(trend: List<Double?>) {
    val known = trend.filterNotNull()
    val slow = known.max()
    val fast = known.min()
    val delta = known.first() - known.last()
    val line = StrideColors.Primary
    val dot = LocalAccent.current
    val card = StrideColors.SurfaceCard
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(card).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Run pace, last 8 weeks", style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted)
                NumberWithUnit(Format.pace(known.last()), " /km", MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 34.sp), 16.sp, color = StrideColors.Ink)
            }
            if (abs(delta) >= 1) {
                Text(
                    "${Format.pace(abs(delta))} ${if (delta > 0) "faster" else "slower"}",
                    fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = if (delta > 0) UpInk else DownInk,
                )
            }
        }
        Canvas(
            Modifier.fillMaxWidth().height(90.dp).semantics {
                contentDescription = "Run pace went from ${Format.pace(known.first())} to ${Format.pace(known.last())} per km"
            },
        ) {
            val pad = 8.dp.toPx()
            val range = (slow - fast).coerceAtLeast(1.0)
            val points = trend.mapIndexedNotNull { i, sec ->
                sec?.let {
                    Offset(
                        pad + i * (size.width - 2 * pad) / (trend.size - 1),
                        pad + ((it - fast) / range * (size.height - 2 * pad)).toFloat(),
                    )
                }
            }
            for (i in 0 until points.lastIndex) {
                drawLine(line, points[i], points[i + 1], strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            }
            points.forEachIndexed { i, p ->
                val last = i == points.lastIndex
                drawCircle(if (last) line else card, (if (last) 7f else 5f).dp.toPx(), p)
                drawCircle(if (last) dot else line, (if (last) 4f else 2.5f).dp.toPx(), p)
            }
        }
    }
}

/** Share of this year's distance per sport. */
@Composable
private fun SportMixCard(o: Overview) {
    val mix = o.sportMixThisYear
    val total = mix.sumOf { it.km }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.SurfaceCard).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sport mix this year", style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted)
        Row(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            mix.forEachIndexed { i, s ->
                Box(Modifier.weight((s.km / total).toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(sportColors[i % sportColors.size]))
            }
        }
        mix.forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(sportColors[i % sportColors.size]))
                Text(s.sport, style = MaterialTheme.typography.bodyMedium, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                Text("${Format.kmShort(s.km)} km", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                Text(
                    "${(s.km / total * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted,
                    modifier = Modifier.widthIn(min = 36.dp), textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun BigTile(
    icon: ImageVector,
    value: String,
    label: String,
    container: Color,
    ink: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier.clip(RoundedCornerShape(28.dp)).background(container).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
        Text(value, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 32.sp, letterSpacing = (-1.4).sp, color = ink, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor, maxLines = 1)
    }
}
