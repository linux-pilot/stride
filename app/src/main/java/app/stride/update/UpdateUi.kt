package app.stride.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stride.recording.RecordingStatus
import app.stride.stride
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors

/** Home's "update ready" card. Shows nothing unless an update is downloaded. */
@Composable
fun UpdateCard() {
    val app = LocalContext.current.stride
    val updater = app.updater
    val state by updater.state.collectAsStateWithLifecycle()
    val automatic by updater.automatic.collectAsStateWithLifecycle()
    val recording by app.recorder.state.collectAsStateWithLifecycle()
    val release = when (val s = state) {
        is UpdateState.Ready -> s.release
        is UpdateState.Installing -> s.release
        else -> return
    }
    val busy = recording.status != RecordingStatus.IDLE
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(LocalAccent.current).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("stride ${release.version} is ready", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
        Text(
            when {
                busy -> "It installs once you've saved or discarded your recording."
                automatic -> "It installs by itself when you leave the app, or now. Your activities stay as they are."
                else -> "Stride closes for a moment while it updates. Your activities stay as they are."
            },
            style = MaterialTheme.typography.bodyMedium, color = StrideColors.Ink,
        )
        Button(
            onClick = { updater.install(userPresent = true) },
            enabled = !busy && state is UpdateState.Ready,
            modifier = Modifier.height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Ink, contentColor = StrideColors.Surface),
        ) { Text(if (state is UpdateState.Installing) "Installing…" else "Install now", fontWeight = FontWeight.Bold) }
    }
}

/** The settings sheet's update controls. */
@Composable
fun UpdateSettings() {
    val app = LocalContext.current.stride
    val updater = app.updater
    if (!updater.supported) return
    val state by updater.state.collectAsStateWithLifecycle()
    val automatic by updater.automatic.collectAsStateWithLifecycle()
    val recording by app.recorder.state.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Update automatically", style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
                Text(
                    "Check GitHub once a day and install new versions when you leave the app",
                    style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted,
                )
            }
            Switch(checked = automatic, onCheckedChange = updater::setAutomatic)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Version ${updater.currentVersion}", style = MaterialTheme.typography.titleSmall, color = StrideColors.Ink)
                val status = when (val s = state) {
                    UpdateState.Idle -> null
                    UpdateState.Checking -> "Checking…"
                    UpdateState.UpToDate -> "You're up to date"
                    is UpdateState.Downloading -> "Downloading ${s.release.version}… ${(s.progress * 100).toInt()}%"
                    is UpdateState.Ready -> "${s.release.version} is ready to install"
                    is UpdateState.Installing -> "Installing ${s.release.version}…"
                    is UpdateState.Failed -> s.message
                }
                if (status != null) Text(status, style = MaterialTheme.typography.bodyMedium, color = StrideColors.InkMuted)
            }
            when (state) {
                is UpdateState.Ready, is UpdateState.Installing -> OutlinedButton(
                    onClick = { updater.install(userPresent = true) },
                    enabled = state is UpdateState.Ready && recording.status == RecordingStatus.IDLE,
                ) { Text("Install") }
                else -> OutlinedButton(
                    onClick = updater::check,
                    enabled = state !is UpdateState.Checking && state !is UpdateState.Downloading,
                ) { Text("Check now") }
            }
        }
    }
}
