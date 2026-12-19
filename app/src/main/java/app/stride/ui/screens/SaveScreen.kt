package app.stride.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.recording.Dates
import app.stride.recording.EFFORT_LABELS
import app.stride.recording.Format
import app.stride.recording.RecordingService
import app.stride.recording.RecordingState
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
import kotlinx.coroutines.launch


@Composable
fun SaveScreen(onBack: () -> Unit, onDiscard: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    val recorder = context.stride.recorder
    val state by recorder.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val title = rememberTextFieldState(Dates.defaultTitle(state.startTimeMs.takeIf { it > 0 } ?: System.currentTimeMillis(), state.sport))
    val notes = rememberTextFieldState()
    var effort by rememberSaveable { mutableIntStateOf(1) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val goBack = {
        scope.launch {
            recorder.resume()
            RecordingService.start(context)
            onBack()
        }
    }
    BackHandler { goBack() }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this activity?") },
            text = { Text("The recording and its GPS track will be deleted. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    scope.launch { recorder.discard(); onDiscard() }
                }) { Text("Discard", color = StrideColors.Error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep") } },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(StrideColors.Surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundIconButton(StrideIcons.Back, "Back to recording", onClick = { goBack() })
            Text("nice one.", style = MaterialTheme.typography.headlineMedium, fontSize = 26.sp, color = StrideColors.Ink, modifier = Modifier.weight(1f))
            TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.height(44.dp)) {
                Text("Discard", fontWeight = FontWeight.Bold, color = StrideColors.Error)
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SummaryCard(state)
            LabeledField("Title", title, highlight = true)
            LabeledField("Notes", notes, placeholder = "How did it feel? Notes for future you.", multiline = true)

            Section("How hard was it?") {
                EqualRow(gap = 6.dp) {
                    EFFORT_LABELS.forEachIndexed { i, e ->
                        val on = i == effort
                        Surface(
                            onClick = { effort = i },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = if (on) StrideColors.Ink else StrideColors.Surface,
                            contentColor = if (on) StrideColors.Surface else StrideColors.Ink,
                            border = if (on) null else BorderStroke(1.5.dp, StrideColors.Outline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(e, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = {}, modifier = Modifier.size(84.dp), shape = RoundedCornerShape(22.dp),
                    color = StrideColors.Surface, border = BorderStroke(2.dp, StrideColors.Outline),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                        Icon(StrideIcons.Camera, null, tint = StrideColors.Primary, modifier = Modifier.size(22.dp))
                        Text("Add photo", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = StrideColors.Primary, textAlign = TextAlign.Center)
                    }
                }
                Column(
                    Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(22.dp)).background(StrideColors.SurfaceContainer).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Text("Shoes: daily trainers", style = MaterialTheme.typography.labelLarge, color = StrideColors.Ink)
                    Text("412 km on these", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = StrideColors.InkMuted)
                }
            }
        }

        Button(
            onClick = {
                if (busy) return@Button
                busy = true
                scope.launch {
                    val guid = recorder.save(title.text.toString(), notes.text.toString(), effort)
                    if (guid != null) onSaved(guid) else busy = false
                }
            },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Primary, contentColor = androidx.compose.ui.graphics.Color.White),
        ) {
            Text("Save activity", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.size(10.dp))
            Icon(StrideIcons.Check, null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SummaryCard(state: RecordingState) {
    val accent = LocalAccent.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(StrideColors.SurfaceCard).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MapSketch(
            route = state.route.toSketch(margin = 0.18f),
            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(20.dp)),
            startColor = accent,
        )
        EqualRow(gap = 4.dp, modifier = Modifier.weight(1f)) {
            Stat("Distance", "${Format.km(state.distanceM)} km", Modifier.weight(1f), valueSize = 17.sp)
            Stat("Time", Format.clock(state.timerMs), Modifier.weight(1f), valueSize = 17.sp)
            if (state.sport == "Ride") {
                val kmh = if (state.timerMs > 0) state.distanceM / (state.timerMs / 1000.0) * 3.6 else 0.0
                Stat("Speed", "%.1f".format(kmh), Modifier.weight(1f), valueSize = 17.sp)
            } else {
                Stat("Pace", Format.pace(paceSecPerKm(state.distanceM, state.timerMs)), Modifier.weight(1f), valueSize = 17.sp)
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    state: TextFieldState,
    highlight: Boolean = false,
    placeholder: String = "",
    multiline: Boolean = false,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(StrideColors.SurfaceContainer).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (highlight) StrideColors.Primary else StrideColors.InkMuted)
        BasicTextField(
            state = state,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = StrideColors.Ink,
                fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = if (highlight) 17.sp else 15.sp,
            ),
            lineLimits = if (multiline) TextFieldLineLimits.MultiLine(minHeightInLines = 2) else TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(StrideColors.Primary),
            modifier = Modifier.fillMaxWidth(),
            decorator = { inner ->
                Box {
                    if (state.text.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, fontSize = 15.sp, color = StrideColors.InkMuted)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
        content()
    }
}
