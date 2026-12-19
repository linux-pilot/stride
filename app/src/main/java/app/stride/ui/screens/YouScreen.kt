package app.stride.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stride.data.PeriodStats
import app.stride.data.SampleData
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouScreen(accentIndex: Int, onAccentChange: (Int) -> Unit) {
    val accent = LocalAccent.current
    var period by rememberSaveable { mutableIntStateOf(1) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().background(StrideColors.Surface).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Avatar(SampleData.me.initials, accent, StrideColors.Ink, size = 68.dp, shape = RoundedCornerShape(24.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(SampleData.me.name.lowercase(), style = MaterialTheme.typography.headlineMedium, fontSize = 26.sp, lineHeight = 27.sp, color = StrideColors.Ink)
                    Text("${SampleData.me.city} · ${SampleData.LIFETIME_KM} lifetime", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = StrideColors.InkMuted)
                }
                RoundIconButton(StrideIcons.Settings, "Settings", onClick = { showSettings = true })
            }
        }
        item { Segmented(listOf("Week", "Month", "Year"), period, { period = it }) }
        item { PeriodCard(SampleData.periods[period]) }
        item { TotalsGrid(SampleData.periods[period]) }
        item {
            EqualRow(gap = 10.dp) {
                BigTile(StrideIcons.Bolt, "12 days", "current streak", accent, StrideColors.Ink, StrideColors.Ink, Modifier.weight(1f))
                BigTile(StrideIcons.Clock, SampleData.periods[period].movingTime, "moving, ${SampleData.periods[period].label.lowercase()}", StrideColors.Ink, StrideColors.Surface, Color(0xFFCFC8DE), Modifier.weight(1f))
            }
        }
        item { PaceTrendCard() }
        item { SportMixCard() }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionTitle("Best efforts")
                EqualRow {
                    SampleData.bestEfforts.forEach { (distance, time) ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(StrideColors.SurfaceContainer).padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(distance, style = MaterialTheme.typography.labelSmall, color = StrideColors.InkMuted)
                            Text(time, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp, color = StrideColors.Ink)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionTitle("Personal records")
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(StrideColors.SurfaceCard).padding(horizontal = 18.dp, vertical = 6.dp)) {
                    SampleData.records.forEachIndexed { i, (label, value) ->
                        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted, modifier = Modifier.weight(1f))
                            Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                        }
                        if (i < SampleData.records.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(StrideColors.Outline.copy(alpha = 0.5f)))
                    }
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }, containerColor = StrideColors.Surface) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("accent color", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentOptions.forEachIndexed { i, option ->
                        val on = i == accentIndex
                        Surface(
                            onClick = { onAccentChange(i) },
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
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = StrideColors.Ink, modifier = Modifier.padding(horizontal = 4.dp))
}

/** Distance for the chosen period with one bar per day / week / month. */
@Composable
private fun PeriodCard(stats: PeriodStats) {
    val max = stats.bars.maxOf { it.second }.coerceAtLeast(1f)
    val trendInk = if (stats.changeUp) Color(0xFF145C32) else StrideColors.Error
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.SurfaceCard).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stats.label, style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted)
                NumberWithUnit((if (stats.distanceKm >= 100) "%,.0f" else "%,.1f").format(stats.distanceKm), " km", MaterialTheme.typography.displayMedium, 18.sp, color = StrideColors.Ink)
            }
            Row(
                Modifier.height(30.dp).clip(CircleShape).background(if (stats.changeUp) Color(0xFFDDF3E3) else StrideColors.PrimarySoft).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(StrideIcons.TrendUp, null, tint = trendInk, modifier = Modifier.size(14.dp).rotate(if (stats.changeUp) 0f else 180f))
                Text(stats.change, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = trendInk)
            }
        }
        val gap = if (stats.bars.size > 7) 4.dp else 10.dp
        EqualRow(gap = gap, modifier = Modifier.height(110.dp)) {
            stats.bars.forEachIndexed { i, (label, km) ->
                val now = i == stats.bars.lastIndex
                Column(Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
                    Box(
                        Modifier.fillMaxWidth().height((88 * km / max).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(if (stats.bars.size > 7) 6.dp else 14.dp))
                            .background(
                                when {
                                    km == 0f -> StrideColors.SurfaceContainer
                                    now -> StrideColors.Primary
                                    else -> StrideColors.PrimaryContainer
                                },
                            )
                            .semantics { contentDescription = "$label: $km km" },
                    )
                    Text(
                        label, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        fontWeight = if (now) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (now) StrideColors.Ink else StrideColors.InkMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun TotalsGrid(stats: PeriodStats) {
    val cells = listOf(
        "Activities" to "${stats.activities}",
        "Elevation" to stats.elevation,
        "Avg pace" to "${stats.avgPace} /km",
        "Active days" to stats.activeDays,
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

private fun paceLabel(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)

/** Average run pace per week, last 8 weeks. Faster pace is drawn higher. */
@Composable
private fun PaceTrendCard() {
    val trend = SampleData.paceTrend
    val slow = trend.max()
    val fast = trend.min()
    val delta = trend.first() - trend.last()
    val line = StrideColors.Primary
    val dot = LocalAccent.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.SurfaceCard).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Run pace, last 8 weeks", style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted)
                NumberWithUnit(paceLabel(trend.last()), " /km", MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 34.sp), 16.sp, color = StrideColors.Ink)
            }
            Text(
                if (delta >= 0) "${paceLabel(delta)} faster" else "${paceLabel(-delta)} slower",
                fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                color = if (delta >= 0) Color(0xFF145C32) else StrideColors.Error,
            )
        }
        Canvas(
            Modifier.fillMaxWidth().height(90.dp).semantics {
                contentDescription = "Pace went from ${paceLabel(trend.first())} to ${paceLabel(trend.last())} per km over 8 weeks"
            },
        ) {
            val pad = 8.dp.toPx()
            val range = (slow - fast).coerceAtLeast(1)
            val points = trend.mapIndexed { i, sec ->
                Offset(
                    pad + i * (size.width - 2 * pad) / (trend.size - 1),
                    pad + (sec - fast).toFloat() / range * (size.height - 2 * pad),
                )
            }
            for (i in 0 until points.lastIndex) {
                drawLine(line, points[i], points[i + 1], strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            }
            points.forEachIndexed { i, p ->
                val last = i == points.lastIndex
                drawCircle(if (last) line else StrideColors.SurfaceCard, (if (last) 7 else 5).dp.toPx(), p)
                drawCircle(if (last) dot else line, (if (last) 4f else 2.5f).dp.toPx(), p)
            }
        }
    }
}

/** Share of this year's distance per sport. */
@Composable
private fun SportMixCard() {
    val mix = SampleData.sportMix
    val total = mix.sumOf { it.km.toDouble() }.toFloat()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.SurfaceCard).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sport mix this year", style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted)
        Row(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            mix.forEach { Box(Modifier.weight(it.km / total).fillMaxHeight().background(it.color)) }
        }
        mix.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(s.color))
                Text(s.sport, style = MaterialTheme.typography.bodyMedium, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                Text("%,.0f km".format(s.km), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                Text("${(s.km / total * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = StrideColors.InkMuted, modifier = Modifier.widthIn(min = 36.dp), textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun BigTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    container: Color,
    ink: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier.clip(RoundedCornerShape(28.dp)).background(container).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
        Text(value, fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 32.sp, letterSpacing = (-1.4).sp, color = ink)
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor)
    }
}
