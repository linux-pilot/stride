package app.stride.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.data.Gpx
import app.stride.data.db.ActivityEntity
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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Split(val km: Int, val pace: String, val fraction: Float)

private class Detail(val activity: ActivityEntity, val route: List<Offset>, val splits: List<Split>)

private sealed interface Load {
    data object Loading : Load
    data object Missing : Load
    class Ready(val detail: Detail) : Load
}

@Composable
fun ActivityScreen(id: String, onBack: () -> Unit) {
    val accent = LocalAccent.current
    val context = LocalContext.current
    val repo = context.stride.repository
    val scope = rememberCoroutineScope()
    val overview by repo.overview.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val load by produceState<Load>(Load.Loading, id) { value = loadDetail(context, id)?.let { Load.Ready(it) } ?: Load.Missing }

    val detail = when (val l = load) {
        Load.Loading -> return Box(Modifier.fillMaxSize().background(StrideColors.Surface))
        Load.Missing -> return MissingActivity(onBack)
        is Load.Ready -> l.detail
    }
    val activity = detail.activity
    val title = activity.title ?: Dates.defaultTitle(activity.startTimeMs, activity.sport)
    val ride = activity.sport == "Ride"
    val isRecord = overview?.recordHolders?.contains(activity.guid) == true

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this activity?") },
            text = { Text("\"$title\" and its GPS track will be removed from your history and stats. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        repo.deleteActivity(activity.guid)
                        onBack()
                    }
                }) { Text("Delete", color = StrideColors.Error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
        )
    }

    Box(Modifier.fillMaxSize().background(StrideColors.Surface)) {
        MapSketch(
            detail.route, Modifier.fillMaxWidth().height(320.dp), startColor = accent, padding = 0.08f,
            insetTop = 72.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), insetBottom = 36.dp,
        )
        Row(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundIconButton(StrideIcons.Back, "Back", onClick = onBack, container = StrideColors.Surface)
            Spacer(Modifier.weight(1f))
            RoundIconButton(StrideIcons.Export, "Export as GPX", onClick = { scope.launch { exportGpx(context, activity, title) } }, container = StrideColors.Surface)
            RoundIconButton(StrideIcons.Trash, "Delete activity", onClick = { confirmDelete = true }, container = StrideColors.Surface)
        }

        Column(
            Modifier
                .padding(top = 284.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp))
                .background(StrideColors.Surface)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("${Dates.label(activity.startTimeMs)} · ${activity.sport}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Normal, color = StrideColors.InkMuted)
            Text(title, style = MaterialTheme.typography.headlineMedium, color = StrideColors.Ink)
            if (isRecord) {
                Row(
                    Modifier.height(34.dp).clip(CircleShape).background(accent).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(StrideIcons.Star, null, tint = StrideColors.Ink, modifier = Modifier.size(14.dp))
                    Text("Personal record", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StrideColors.Ink)
                }
            }
            activity.notes?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = StrideColors.Ink) }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(StrideColors.SurfaceCard).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                EqualRow {
                    Stat("Distance", "${Format.km(activity.distanceM)} km", Modifier.weight(1f), valueSize = 22.sp)
                    Stat("Moving time", Format.clock(activity.timerTimeMs), Modifier.weight(1f), valueSize = 22.sp)
                    if (ride) {
                        val kmh = if (activity.timerTimeMs > 0) activity.distanceM / (activity.timerTimeMs / 1000.0) * 3.6 else 0.0
                        Stat("Avg speed", "%.1f".format(kmh), Modifier.weight(1f), valueSize = 22.sp)
                    } else {
                        Stat("Avg pace", Format.pace(paceSecPerKm(activity.distanceM, activity.timerTimeMs)), Modifier.weight(1f), valueSize = 22.sp)
                    }
                }
                EqualRow {
                    Stat("Elev gain", "%.0f m".format(activity.elevationGainM), Modifier.weight(1f), valueSize = 22.sp)
                    Stat("Elapsed", Format.clock(activity.elapsedTimeMs), Modifier.weight(1f), valueSize = 22.sp)
                    Stat("Effort", activity.effort?.let { EFFORT_LABELS.getOrNull(it) } ?: "–", Modifier.weight(1f), valueSize = 22.sp)
                }
            }
            if (activity.best1kMs != null) {
                EqualRow {
                    listOf("Best 1 km" to activity.best1kMs, "Best 5 km" to activity.best5kMs, "Best 10 km" to activity.best10kMs).forEach { (label, ms) ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(StrideColors.SurfaceContainer).padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = StrideColors.InkMuted)
                            Text(Format.effort(ms), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                        }
                    }
                }
            }
            if (detail.splits.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                split.pace, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.width(44.dp),
                                fontWeight = if (best) FontWeight.ExtraBold else FontWeight.Bold,
                                color = if (best) StrideColors.Primary else StrideColors.Ink,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingActivity(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(StrideColors.Surface).statusBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RoundIconButton(StrideIcons.Back, "Back", onClick = onBack)
        Text("This activity no longer exists.", style = MaterialTheme.typography.titleMedium, color = StrideColors.Ink)
    }
}

/** A saved activity with its route and per-km splits rebuilt from the accepted waypoints. */
private suspend fun loadDetail(context: Context, guid: String): Detail? {
    val repo = context.stride.repository
    val activity = repo.activity(guid) ?: return null
    val points = repo.track(guid)
    return withContext(Dispatchers.Default) {
        val tracker = SplitTracker()
        points.forEach { tracker.add(it.distanceM, it.timerTimeMs) }
        val fastest = tracker.splits.minOrNull()
        val splits = tracker.splits.mapIndexed { i, ms ->
            Split(i + 1, Format.pace(ms / 1000.0), (fastest!!.toFloat() / ms.coerceAtLeast(1) * 0.94f).coerceIn(0.1f, 0.94f))
        }
        Detail(activity, points.map { LatLon(it.latitude, it.longitude) }.toSketch(), splits)
    }
}

/** Writes the activity as a GPX file and opens the system share sheet to save or send it. */
private suspend fun exportGpx(context: Context, activity: ActivityEntity, title: String) {
    val repo = context.stride.repository
    val file = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // only ever keep the latest export
        File(dir, Gpx.fileName(title, activity.startTimeMs)).apply { writeText(Gpx.write(activity, repo.track(activity.guid), title)) }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/gpx+xml")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TITLE, file.name)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, uri)
    try {
        context.startActivity(Intent.createChooser(send, "Save or send GPX").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(context, "No app available to save the file", Toast.LENGTH_SHORT).show()
    }
}
