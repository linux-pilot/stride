package app.stride.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stride.data.Goal
import app.stride.data.SampleData
import app.stride.ui.components.NumberWithUnit
import app.stride.ui.components.RoundIconButton
import app.stride.ui.theme.DisplayFont
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons

/** Personal goals: targets you set for yourself, tracked against your own activities. */
@Composable
fun GoalsScreen() {
    val accent = LocalAccent.current
    LazyColumn(
        Modifier.fillMaxSize().background(StrideColors.Surface).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("goals", style = MaterialTheme.typography.headlineLarge, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                RoundIconButton(StrideIcons.Plus, "Add a goal", onClick = {}, container = StrideColors.Ink, tint = accent)
            }
        }
        item { MainGoal(accent) }
        item { Text("Your goals", style = MaterialTheme.typography.titleMedium, color = StrideColors.Ink, modifier = Modifier.padding(horizontal = 4.dp)) }
        items(SampleData.goals, key = { it.title }) { GoalRow(it) }
    }
}

@Composable
private fun MainGoal(accent: Color) {
    val goal = SampleData.mainGoal
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.Ink)) {
        Canvas(Modifier.align(Alignment.TopEnd).offset(x = 30.dp, y = (-30).dp).size(150.dp)) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(Color(0xFF2F2A38), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(accent, -90f, 360f * goal.fraction, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.height(28.dp).clip(CircleShape).background(Color(0xFF3A3346)).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                Text("12 days left", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFDDD6EA))
            }
            Column(Modifier.widthIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(goal.title, style = MaterialTheme.typography.headlineMedium, color = StrideColors.Surface)
                Text("Run 100 km before the year ends.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFCFC8DE))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                NumberWithUnit(
                    "68", " / 100 km",
                    MaterialTheme.typography.displayMedium.copy(fontFamily = DisplayFont, fontSize = 40.sp, lineHeight = 40.sp),
                    18.sp, unitColor = Color(0xFFCFC8DE), color = accent,
                )
                Text(
                    "2.7 km/day to go", style = MaterialTheme.typography.labelMedium, color = Color(0xFFCFC8DE),
                    modifier = Modifier.weight(1f).padding(bottom = 4.dp), textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun GoalRow(goal: Goal) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(goal.tint).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(goal.iconTint), contentAlignment = Alignment.Center) {
            Icon(StrideIcons.Target, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(goal.title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = StrideColors.Ink, modifier = Modifier.weight(1f))
                Text("${(goal.fraction * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = goal.ink)
            }
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(StrideColors.Ink.copy(alpha = 0.1f))
                    .semantics { contentDescription = "${goal.title}: ${goal.progress}" },
            ) {
                Box(Modifier.fillMaxWidth(goal.fraction).fillMaxHeight().clip(CircleShape).background(goal.iconTint))
            }
            Text(goal.progress, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = goal.ink)
        }
    }
}
