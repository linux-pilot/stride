package app.stride.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stride.ui.theme.StrideColors

/** 48dp round icon button on a tonal container. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = StrideColors.SurfaceContainer,
    tint: Color = StrideColors.Ink,
    size: Dp = 48.dp,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = container,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

/** Filter / choice chip: ink when selected, outlined when not. */
@Composable
fun Pill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
    unselectedContainer: Color = Color.Transparent,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = CircleShape,
        color = if (selected) StrideColors.Ink else unselectedContainer,
        contentColor = if (selected) StrideColors.Surface else StrideColors.Ink,
        border = if (selected || unselectedContainer != Color.Transparent) null else BorderStroke(1.5.dp, StrideColors.Outline),
    ) {
        Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
        }
    }
}

/** Three-way segmented control on a tonal track (Week / Month / Year, ...). */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(StrideColors.SurfaceContainer)
            .padding(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(if (on) StrideColors.SurfaceCard else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (on) StrideColors.Ink else StrideColors.InkMuted,
                )
            }
        }
    }
}

/** Small label over a bold value, e.g. "Pace / 4:51 /km". */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, valueSize: TextUnit = 20.sp, dark: Boolean = false) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (dark) StrideColors.NightMuted else StrideColors.InkMuted)
        Text(
            value,
            fontSize = valueSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.4).sp,
            color = if (dark) StrideColors.NightText else StrideColors.Ink,
        )
    }
}

/** Big number with a smaller unit suffix: "18.4" + " / 25 km". */
@Composable
fun NumberWithUnit(number: String, unit: String, numberStyle: androidx.compose.ui.text.TextStyle, unitSize: TextUnit, unitColor: Color = Color.Unspecified, color: Color = Color.Unspecified) {
    Text(
        buildAnnotatedString {
            append(number)
            withStyle(SpanStyle(fontSize = unitSize, letterSpacing = 0.sp, color = unitColor)) { append(unit) }
        },
        style = numberStyle,
        color = color,
    )
}

@Composable
fun Avatar(initials: String, container: Color, ink: Color, size: Dp = 44.dp, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = ink, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.34f).sp)
    }
}

/** A row of tonal tiles laid out with equal widths. */
@Composable
fun EqualRow(gap: Dp = 8.dp, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap), content = content)
}

/**
 * Stylised map with a route, standing in for MapLibre until maps are wired up.
 * [route] points are 0..1 in both axes.
 */
@Composable
fun MapSketch(
    route: List<Offset>,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    routeColor: Color = if (dark) StrideColors.RouteNight else StrideColors.Primary,
    startColor: Color = StrideColors.Ink,
    endColor: Color = StrideColors.Ink,
    showPosition: Offset? = null,
    ghostRoutes: List<List<Offset>> = emptyList(),
) {
    Canvas(modifier) {
        drawRect(if (dark) StrideColors.NightCard else StrideColors.MapGround)
        if (!dark) {
            drawCircle(StrideColors.MapPark, radius = size.minDimension * 0.32f, center = Offset(size.width * 0.02f, size.height * 0.9f))
            drawCircle(StrideColors.MapWater, radius = size.minDimension * 0.28f, center = Offset(size.width * 1.02f, size.height * 0.05f))
        }
        val road = if (dark) Color(0xFF2F2A38) else Color.White
        val w = size.width
        val h = size.height
        drawLine(road, Offset(0f, h * 0.27f), Offset(w, h * 0.42f), strokeWidth = 12.dp.toPx())
        drawLine(road, Offset(0f, h * 0.74f), Offset(w, h * 0.64f), strokeWidth = 12.dp.toPx())
        drawLine(road, Offset(w * 0.26f, 0f), Offset(w * 0.34f, h), strokeWidth = 10.dp.toPx())
        drawLine(road, Offset(w * 0.72f, 0f), Offset(w * 0.64f, h), strokeWidth = 10.dp.toPx())
        drawLine(road, Offset(0f, h * 0.52f), Offset(w, h * 0.52f), strokeWidth = 5.dp.toPx())

        ghostRoutes.forEach { drawRoute(it, routeColor.copy(alpha = 0.3f), 5.dp.toPx()) }
        if (route.size >= 2) {
            if (!dark) drawRoute(route, Color.White, 11.dp.toPx())
            drawRoute(route, routeColor, 5.5.dp.toPx())
            val start = scaled(route.first())
            val end = scaled(route.last())
            drawCircle(endColor, 7.dp.toPx(), end)
            drawCircle(if (dark) StrideColors.NightMuted else StrideColors.Ink, 9.dp.toPx(), start)
            drawCircle(startColor, 6.5.dp.toPx(), start)
        }
        showPosition?.let {
            val p = scaled(it)
            drawCircle(StrideColors.Primary.copy(alpha = 0.14f), 40.dp.toPx(), p)
            drawCircle(Color.White, 15.dp.toPx(), p)
            drawCircle(StrideColors.Primary, 11.dp.toPx(), p)
        }
    }
}

private fun DrawScope.scaled(o: Offset) = Offset(o.x * size.width, o.y * size.height)

/** Smooth polyline through the points (midpoint quadratic curves). */
private fun DrawScope.drawRoute(points: List<Offset>, color: Color, width: Float) {
    val pts = points.map { Offset(it.x * size.width, it.y * size.height) }
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size - 1) {
            val mid = Offset((pts[i].x + pts[i + 1].x) / 2, (pts[i].y + pts[i + 1].y) / 2)
            quadraticTo(pts[i].x, pts[i].y, mid.x, mid.y)
        }
        lineTo(pts.last().x, pts.last().y)
    }
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
}

/** Outlined container used for secondary buttons. */
fun Modifier.outlinePill(): Modifier = this.border(1.5.dp, StrideColors.Outline, RoundedCornerShape(50))
