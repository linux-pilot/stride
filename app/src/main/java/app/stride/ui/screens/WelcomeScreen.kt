package app.stride.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stride.ui.theme.DisplayFont
import app.stride.ui.theme.LocalAccent
import app.stride.ui.theme.StrideColors
import app.stride.ui.theme.StrideIcons

@Composable
fun WelcomeScreen(onStart: (name: String) -> Unit) {
    val accent = LocalAccent.current
    val name = rememberTextFieldState()
    Column(
        Modifier
            .fillMaxSize()
            .background(StrideColors.Surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Hero card: route squiggle, a stat sticker and a streak sticker.
        Box(
            Modifier
                .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(40.dp))
                .background(accent),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(-0.05f * w, 0.8f * h)
                    cubicTo(0.17f * w, 0.73f * h, 0.2f * w, 0.5f * h, 0.42f * w, 0.53f * h)
                    cubicTo(0.64f * w, 0.56f * h, 0.7f * w, 0.8f * h, 0.84f * w, 0.58f * h)
                    cubicTo(0.92f * w, 0.4f * h, 0.92f * w, 0.25f * h, 1.1f * w, 0.2f * h)
                }
                drawPath(path, StrideColors.Ink.copy(alpha = 0.92f), style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                drawPath(
                    path, StrideColors.Surface,
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 14.dp.toPx()))),
                )
                val dot = Offset(0.42f * w, 0.53f * h)
                drawCircle(StrideColors.Surface, 18.dp.toPx(), dot)
                drawCircle(StrideColors.Primary, 13.dp.toPx(), dot)
            }
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(StrideColors.Ink), contentAlignment = Alignment.Center) {
                    Icon(StrideIcons.Wave, null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Text("stride", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.5).sp, color = StrideColors.Ink)
            }
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 110.dp, end = 22.dp)
                    .rotate(4f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(StrideColors.Ink)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text("MORNING RUN", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCFC8DE), letterSpacing = 0.8.sp)
                Text("5.24 km", fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, letterSpacing = (-1).sp, color = StrideColors.Surface)
            }
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 22.dp, bottom = 26.dp)
                    .rotate(-3f)
                    .clip(CircleShape)
                    .background(StrideColors.Surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(StrideIcons.Bolt, null, tint = StrideColors.Primary, modifier = Modifier.size(18.dp))
                Text("12-day streak", style = MaterialTheme.typography.labelLarge, color = StrideColors.Ink)
            }
        }

        Column(Modifier.padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "your runs.\nyour rides.\nyour era.",
                fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 46.sp, lineHeight = 45.sp, letterSpacing = (-2).sp,
                color = StrideColors.Ink,
            )
            Text(
                "Track every move and watch yourself get better. Just you, your data, your pace.",
                style = MaterialTheme.typography.bodyLarge, color = StrideColors.InkMuted, modifier = Modifier.widthIn(max = 300.dp),
            )
            OutlinedTextField(
                state = name,
                label = { Text("What should we call you?") },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onKeyboardAction = { onStart(name.text.toString()) },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onStart(name.text.toString()) },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StrideColors.Ink, contentColor = StrideColors.Surface),
            ) {
                Text("Get started", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.size(10.dp))
                Icon(StrideIcons.ArrowRight, null, tint = accent, modifier = Modifier.size(20.dp))
            }
        }
    }
}
