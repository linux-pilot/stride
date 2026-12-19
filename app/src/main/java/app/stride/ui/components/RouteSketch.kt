package app.stride.ui.components

import androidx.compose.ui.geometry.Offset
import app.stride.recording.LatLon
import kotlin.math.cos
import kotlin.math.max

/**
 * Projects a real track into MapSketch's 0..1 box: north up, equal scale on both axes,
 * centred with a margin. Long tracks are thinned to at most [maxPoints] points.
 */
fun List<LatLon>.toSketch(margin: Float = 0.12f, maxPoints: Int = 300): List<Offset> {
    if (isEmpty()) return emptyList()
    val step = max(1, size / maxPoints)
    val pts = filterIndexed { i, _ -> i % step == 0 || i == lastIndex }
    val midLat = pts.map { it.latitude }.average()
    val xScale = cos(Math.toRadians(midLat))
    val xs = pts.map { it.longitude * xScale }
    val ys = pts.map { it.latitude }
    val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
    val span = max(max(maxX - minX, maxY - minY), 1e-9)
    val usable = 1f - 2 * margin
    val offX = (1f - ((maxX - minX) / span * usable).toFloat()) / 2
    val offY = (1f - ((maxY - minY) / span * usable).toFloat()) / 2
    return xs.indices.map { i ->
        Offset(
            offX + ((xs[i] - minX) / span * usable).toFloat(),
            offY + ((maxY - ys[i]) / span * usable).toFloat(),
        )
    }
}
