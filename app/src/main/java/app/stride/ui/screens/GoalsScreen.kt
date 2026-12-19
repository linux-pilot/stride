package app.stride.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.data.GoalProgress
import app.stride.data.GoalText
import app.stride.data.db.GoalEntity
import app.stride.data.db.GoalKind
import app.stride.data.db.GoalPeriod
import app.stride.stride
import app.stride.ui.components.Pill
import app.stride.ui.components.RoundIconButton
import app.stride.ui.components.Segmented
import app.stride.ui.theme.DisplayFont
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons
import kotlinx.coroutines.launch

/** Tints for goal rows: container, icon, text. */
private val goalTints = listOf(
    Triple(Color(0xFFE3DCFF), Color(0xFF4B2FD1), Color(0xFF3E3850)),
    Triple(Color(0xFFFFE1C2), Color(0xFF8A4B0F), Color(0xFF5A3410)),
    Triple(Color(0xFFDDF3E3), Color(0xFF145C32), Color(0xFF145C32)),
    Triple(Color(0xFFCDEFFF), Color(0xFF064A66), Color(0xFF064A66)),
)

/** Personal goals: targets you set for yourself, tracked against your saved activities. */
@Composable
fun GoalsScreen() {
    val accent = LocalAccent.current
    val repo = LocalContext.current.stride.repository
    val overview by repo.overview.collectAsStateWithLifecycle()
    // null = closed; a goal with id 0 = new.
    var editing by remember { mutableStateOf<GoalEntity?>(null) }
    val goals = overview?.goals ?: return Box(Modifier.fillMaxSize().background(StrideColors.Surface))
    val featured = goals.firstOrNull { it.goal.featured } ?: goals.firstOrNull()
    val rest = goals.filter { it !== featured }

    LazyColumn(
        Modifier.fillMaxSize().background(StrideColors.Surface).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("goals", style = MaterialTheme.typography.headlineLarge, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                RoundIconButton(StrideIcons.Plus, "Add a goal", onClick = { editing = newGoal() }, container = StrideColors.Ink, tint = accent)
            }
        }
        if (featured == null) {
            item { EmptyGoals(onAdd = { editing = newGoal() }) }
        } else {
            item { FeaturedGoal(featured, accent, onClick = { editing = featured.goal }) }
        }
        if (rest.isNotEmpty()) {
            item { Text("Your goals", style = MaterialTheme.typography.titleMedium, color = StrideColors.Ink, modifier = Modifier.padding(horizontal = 4.dp)) }
            itemsIndexed(rest, key = { _, it -> it.goal.id }) { i, p -> GoalRow(p, goalTints[i % goalTints.size], onClick = { editing = p.goal }) }
        }
    }

    editing?.let { goal -> GoalEditor(goal, onDismiss = { editing = null }) }
}

private fun newGoal() = GoalEntity(kind = GoalKind.DISTANCE, period = GoalPeriod.WEEK, sport = null, target = 20_000.0, createdAtMs = 0)

@Composable
private fun EmptyGoals(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.SurfaceCard).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("set your first goal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
        Text(
            "Pick a distance, climb, number of activities or time for a week, month or year. Progress fills in from what you record.",
            style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted,
        )
        Button(
            onClick = onAdd,
            modifier = Modifier.height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Ink, contentColor = StrideColors.Surface),
        ) { Text("Add a goal", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun FeaturedGoal(p: GoalProgress, accent: Color, onClick: () -> Unit) {
    val goal = p.goal
    Surface(onClick = onClick, shape = RoundedCornerShape(32.dp), color = StrideColors.Ink, modifier = Modifier.fillMaxWidth()) {
        Box {
            Canvas(Modifier.align(Alignment.TopEnd).offset(x = 30.dp, y = (-30).dp).size(150.dp)) {
                val stroke = 20.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(inset, inset)
                drawArc(Color(0xFF2F2A38), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                if (p.fraction > 0f) drawArc(accent, -90f, 360f * p.fraction, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.height(28.dp).clip(CircleShape).background(Color(0xFF3A3346)).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (p.daysLeft == 1) "last day" else "${p.daysLeft} days left",
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFDDD6EA),
                    )
                }
                Text(GoalText.title(goal), style = MaterialTheme.typography.headlineMedium, color = StrideColors.Surface, modifier = Modifier.widthIn(max = 220.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Text(
                        GoalText.progress(goal, p.current),
                        fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = (-1).sp, color = accent,
                    )
                    Text(
                        GoalText.pace(goal, p.current, p.daysLeft).orEmpty(), style = MaterialTheme.typography.labelMedium, color = Color(0xFFCFC8DE),
                        modifier = Modifier.weight(1f).padding(bottom = 4.dp, start = 8.dp), textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalRow(p: GoalProgress, tint: Triple<Color, Color, Color>, onClick: () -> Unit) {
    val (container, icon, ink) = tint
    Surface(onClick = onClick, shape = RoundedCornerShape(26.dp), color = container, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(icon), contentAlignment = Alignment.Center) {
                Icon(StrideIcons.Target, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(GoalText.title(p.goal), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                    Text("${(p.fraction * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = ink)
                }
                val progress = GoalText.progress(p.goal, p.current)
                Box(
                    Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(StrideColors.Ink.copy(alpha = 0.1f))
                        .semantics { contentDescription = "${GoalText.title(p.goal)}: $progress" },
                ) {
                    if (p.fraction > 0f) Box(Modifier.fillMaxWidth(p.fraction).fillMaxHeight().clip(CircleShape).background(icon))
                }
                Text(progress, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = ink)
            }
        }
    }
}

private val kinds = listOf(GoalKind.DISTANCE to "Distance", GoalKind.ELEVATION to "Climb", GoalKind.ACTIVITIES to "Activities", GoalKind.MOVING_TIME to "Time")
private val sports = listOf(null to "Any sport", "Run" to "Run", "Ride" to "Ride", "Walk" to "Walk", "Hike" to "Hike")
private val periods = listOf(GoalPeriod.WEEK, GoalPeriod.MONTH, GoalPeriod.YEAR)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalEditor(initial: GoalEntity, onDismiss: () -> Unit) {
    val repo = LocalContext.current.stride.repository
    val scope = rememberCoroutineScope()
    val isNew = initial.id == 0L
    var kind by rememberSaveable { mutableStateOf(initial.kind) }
    var sport by rememberSaveable { mutableStateOf(initial.sport) }
    var period by rememberSaveable { mutableStateOf(initial.period) }
    var featured by rememberSaveable { mutableStateOf(initial.featured) }
    val target = rememberTextFieldState(GoalText.editorValue(initial.kind, initial.target))
    val value = GoalText.parseEditor(target.text.toString())
    val valid = value != null && value > 0 && value < 1_000_000
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = StrideColors.Surface) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(if (isNew) "new goal" else "edit goal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
            Choice("What") {
                kinds.forEach { (k, label) ->
                    Pill(label, selected = kind == k, onClick = {
                        if (kind != k) {
                            // Keep the number sensible when switching units.
                            target.setTextAndPlaceCursorAtEnd(GoalText.editorValue(k, defaultTarget(k)))
                            kind = k
                        }
                    })
                }
            }
            Choice("Sport") { sports.forEach { (s, label) -> Pill(label, selected = sport == s, onClick = { sport = s }) } }
            Segmented(listOf("Week", "Month", "Year"), periods.indexOf(period), { period = periods[it] })
            OutlinedTextField(
                state = target,
                label = { Text("Target (${GoalText.unit(kind)})") },
                isError = !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pin to the top", style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                Switch(checked = featured, onCheckedChange = { featured = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isNew) {
                    TextButton(onClick = {
                        scope.launch { repo.deleteGoal(initial.id) }
                        onDismiss()
                    }) { Text("Delete", color = StrideColors.Error, fontWeight = FontWeight.Bold) }
                }
                Box(Modifier.weight(1f))
                Button(
                    enabled = valid,
                    onClick = {
                        val goal = initial.copy(
                            kind = kind, sport = sport, period = period, featured = featured,
                            target = GoalText.fromEditor(kind, value!!),
                            createdAtMs = if (isNew) System.currentTimeMillis() else initial.createdAtMs,
                        )
                        scope.launch { repo.saveGoal(goal) }
                        onDismiss()
                    },
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Primary, contentColor = Color.White),
                ) { Text(if (isNew) "Add goal" else "Save", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

private fun defaultTarget(kind: String) = when (kind) {
    GoalKind.DISTANCE -> 20_000.0
    GoalKind.ELEVATION -> 500.0
    GoalKind.ACTIVITIES -> 4.0
    else -> 5 * 3_600_000.0
}

@Composable
private fun Choice(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}
