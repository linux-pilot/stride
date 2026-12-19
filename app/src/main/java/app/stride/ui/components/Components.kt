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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * Your route on a plain metre grid (no map tiles, so nothing leaves the phone).
 * [route] and [ghostRoutes] are in metres from one [Projection]; the view fits [route]
 * with [padding] on each side and draws the ghosts at the same scale, clipped.
 * [showPosition] is a 0..1 point, used only when there's no route.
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
    padding: Float = 0.14f,
    insetTop: Dp = 0.dp,
    insetBottom: Dp = 0.dp,
) {
    Canvas(modifier.clipToBounds()) {
        drawRect(if (dark) StrideColors.NightCard else StrideColors.MapGround)
        // Fit the route into the part of the canvas that isn't covered by overlays.
        val top = insetTop.toPx()
        val visible = Size(size.width, (size.height - top - insetBottom.toPx()).coerceAtLeast(1f))
        val fit = Fit.of(route, visible, padding, top)
        val grid = if (dark) Color(0xFF2F2A38) else Color.White
        if (fit != null) {
            // Grid lines every "nice" distance so the scale reads at a glance.
            val step = niceStep(fit.metresAcross(size.width) / 5)
            val startX = kotlin.math.floor(fit.toMetresX(0f) / step) * step
            var x = startX
            while (fit.x(x) <= size.width) { drawLine(grid, Offset(fit.x(x), 0f), Offset(fit.x(x), size.height), 1.5.dp.toPx()); x += step }
            var y = kotlin.math.floor(fit.toMetresY(0f) / step) * step
            while (fit.y(y) <= size.height) { drawLine(grid, Offset(0f, fit.y(y)), Offset(size.width, fit.y(y)), 1.5.dp.toPx()); y += step }

            ghostRoutes.forEach { if (it.size >= 2) drawRoute(it.map(fit::apply), routeColor.copy(alpha = 0.28f), 4.dp.toPx()) }
            val pts = route.map(fit::apply)
            if (!dark) drawRoute(pts, Color.White, 11.dp.toPx())
            drawRoute(pts, routeColor, 5.5.dp.toPx())
            drawCircle(endColor, 7.dp.toPx(), pts.last())
            drawCircle(if (dark) StrideColors.NightMuted else StrideColors.Ink, 9.dp.toPx(), pts.first())
            drawCircle(startColor, 6.5.dp.toPx(), pts.first())
        } else {
            val step = 28.dp.toPx()
            var x = 0f
            while (x <= size.width) { drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx()); x += step }
            var y = 0f
            while (y <= size.height) { drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx()); y += step }
            route.singleOrNull()?.let { drawCircle(routeColor, 7.dp.toPx(), center) }
        }
        if (fit == null && route.isEmpty()) showPosition?.let {
            val p = scaled(it)
            drawCircle(StrideColors.Primary.copy(alpha = 0.14f), 40.dp.toPx(), p)
            drawCircle(Color.White, 15.dp.toPx(), p)
            drawCircle(StrideColors.Primary, 11.dp.toPx(), p)
        }
    }
}

/** Uniform scale + offset that fits a route's bounding box into the canvas. */
private class Fit(private val scale: Float, private val dx: Float, private val dy: Float) {
    fun apply(o: Offset) = Offset(o.x * scale + dx, o.y * scale + dy)
    fun x(metres: Float) = metres * scale + dx
    fun y(metres: Float) = metres * scale + dy
    fun toMetresX(px: Float) = (px - dx) / scale
    fun toMetresY(px: Float) = (px - dy) / scale
    fun metresAcross(px: Float) = px / scale

    companion object {
        /** Null when there's nothing to fit (fewer than 2 points, or all in one spot). */
        fun of(route: List<Offset>, size: Size, padding: Float, top: Float = 0f): Fit? {
            if (route.size < 2) return null
            val minX = route.minOf { it.x }; val maxX = route.maxOf { it.x }
            val minY = route.minOf { it.y }; val maxY = route.maxOf { it.y }
            // At least ~60 m across so a short or stationary track isn't blown up to fill the screen.
            val spanX = maxOf(maxX - minX, 60f)
            val spanY = maxOf(maxY - minY, 60f)
            val usableW = size.width * (1 - 2 * padding)
            val usableH = size.height * (1 - 2 * padding)
            if (usableW <= 0f || usableH <= 0f) return null
            val scale = minOf(usableW / spanX, usableH / spanY)
            val dx = size.width / 2 - (minX + maxX) / 2 * scale
            val dy = top + size.height / 2 - (minY + maxY) / 2 * scale
            return Fit(scale, dx, dy)
        }
    }
}

/** 1, 2 or 5 × a power of ten, at least [raw] (metres). */
private fun niceStep(raw: Float): Float {
    var magnitude = 1f
    while (magnitude * 10 <= raw) magnitude *= 10
    return listOf(1f, 2f, 5f, 10f).first { it * magnitude >= raw } * magnitude
}

private fun DrawScope.scaled(o: Offset) = Offset(o.x * size.width, o.y * size.height)

/** Smooth polyline through the points, in pixels (midpoint quadratic curves). */
private fun DrawScope.drawRoute(pts: List<Offset>, color: Color, width: Float) {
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
