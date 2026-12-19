package app.stride.ui.components

import androidx.compose.ui.geometry.Offset
import app.stride.recording.LatLon
import kotlin.math.cos
import kotlin.math.max

/**
 * Flat projection around [origin]: x east and y south, both in metres, so every track
 * projected with the same instance lines up on one map. Fine at the scale of an activity.
 */
class Projection(private val origin: LatLon) {
    private val xScale = cos(Math.toRadians(origin.latitude)) * METRES_PER_DEGREE

    fun project(p: LatLon) = Offset(
        ((p.longitude - origin.longitude) * xScale).toFloat(),
        ((origin.latitude - p.latitude) * METRES_PER_DEGREE).toFloat(),
    )

    private companion object {
        const val METRES_PER_DEGREE = 111_320.0
    }
}

/** A track as map points for [MapSketch], thinned to at most [maxPoints]. */
fun List<LatLon>.toSketch(projection: Projection? = null, maxPoints: Int = 300): List<Offset> {
    if (isEmpty()) return emptyList()
    val p = projection ?: Projection(first())
    val step = max(1, size / maxPoints)
    return filterIndexed { i, _ -> i % step == 0 || i == lastIndex }.map(p::project)
}
