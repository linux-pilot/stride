package app.stride.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stride.ui.components.EqualRow
import app.stride.ui.components.MapSketch
import app.stride.ui.components.Pill
import app.stride.ui.components.RoundIconButton
import app.stride.ui.components.Stat
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons

private val loopRoute = listOf(
    Offset(0.31f, 0.70f), Offset(0.45f, 0.60f), Offset(0.60f, 0.63f), Offset(0.85f, 0.56f),
    Offset(0.70f, 0.48f), Offset(0.52f, 0.53f), Offset(0.31f, 0.70f),
)
/** Your own past routes, drawn faintly under the selected one. */
private val yourRoutes = listOf(
    listOf(Offset(0.15f, 0.76f), Offset(0.4f, 0.55f), Offset(0.6f, 0.4f), Offset(0.87f, 0.26f)),
    listOf(Offset(0.08f, 0.36f), Offset(0.4f, 0.34f), Offset(0.7f, 0.48f), Offset(0.95f, 0.62f)),
)

@Composable
fun MapsScreen(onRunRoute: () -> Unit) {
    val accent = LocalAccent.current
    val query = rememberTextFieldState()
    var saved by rememberSaveable { mutableStateOf(false) }
    var chip by rememberSaveable { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        MapSketch(loopRoute, Modifier.fillMaxSize(), startColor = accent, ghostRoutes = yourRoutes)

        Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(StrideColors.Surface).padding(start = 18.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(StrideIcons.Search, null, tint = StrideColors.Primary, modifier = Modifier.size(22.dp))
                BasicTextField(
                    state = query,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = StrideColors.Ink),
                    cursorBrush = SolidColor(StrideColors.Primary),
                    modifier = Modifier.weight(1f).semantics { contentDescription = "Search routes" },
                    decorator = { inner ->
                        Box {
                            if (query.text.isEmpty()) Text("search your routes…", style = MaterialTheme.typography.bodyLarge, color = StrideColors.InkMuted)
                            inner()
                        }
                    },
                )
                RoundIconButton(StrideIcons.Mic, "Search by voice", onClick = {}, container = StrideColors.PrimarySoft, tint = StrideColors.Primary, size = 40.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Run", "3–8 km", "Saved", "My heatmap").forEachIndexed { i, label ->
                    Pill(label, selected = i == chip, onClick = { chip = i }, unselectedContainer = StrideColors.Surface)
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {},
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Ink, contentColor = StrideColors.Surface),
            ) {
                Icon(StrideIcons.Pencil, null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Draw a route", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(StrideColors.Surface).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.height(26.dp).clip(CircleShape).background(accent).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text("your go-to · run 14×", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                        }
                        Text("seaface loop", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = StrideColors.Ink)
                    }
                    RoundIconButton(
                        StrideIcons.Bookmark, if (saved) "Remove saved route" else "Save route", onClick = { saved = !saved },
                        container = if (saved) StrideColors.Ink else StrideColors.SurfaceContainer,
                        tint = if (saved) accent else StrideColors.Ink,
                    )
                }
                EqualRow {
                    Stat("Distance", "5.8 km", Modifier.weight(1f), valueSize = 18.sp)
                    Stat("Elevation", "12 m", Modifier.weight(1f), valueSize = 18.sp)
                    Stat("Est. time", "34 min", Modifier.weight(1f), valueSize = 18.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRunRoute,
                        modifier = Modifier.weight(1f).height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Primary, contentColor = Color.White),
                    ) {
                        Icon(StrideIcons.Play, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Run this", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Surface(onClick = {}, modifier = Modifier.height(52.dp), shape = CircleShape, color = StrideColors.Surface, border = BorderStroke(1.5.dp, StrideColors.Outline)) {
                        Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                            Text("Details", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = StrideColors.Ink)
                        }
                    }
                }
            }
        }
    }
}
