package app.stride.recording

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Tells "on the move" from "standing still" with the accelerometer, for runs. It watches how much
 * the total acceleration swings around its average, which doesn't depend on how the phone is held:
 * a few m/s² while walking or running, close to zero when standing. Still needs [stillForMs] of
 * quiet in a row, so a single pause between strides doesn't count.
 */
class BodyMotionDetector(
    private val movingAbove: Double = 2.0,
    private val stillBelow: Double = 0.6,
    private val stillForMs: Long = 2_000,
) {
    enum class State { UNKNOWN, MOVING, STILL }

    var state = State.UNKNOWN
        private set

    private var mean = 0.0
    private var swing = 0.0
    private var lastMs = -1L
    private var quietSinceMs: Long? = null

    /** Feed one accelerometer sample (m/s², gravity included). Returns the new state when it changes. */
    fun onSample(timeMs: Long, x: Float, y: Float, z: Float): State? {
        val magnitude = sqrt((x * x + y * y + z * z).toDouble())
        if (lastMs < 0) {
            mean = magnitude
            lastMs = timeMs
            return null
        }
        val dt = (timeMs - lastMs).coerceIn(1, 1_000)
        lastMs = timeMs
        mean += smoothing(dt, MEAN_HALF_LIFE_MS) * (magnitude - mean)
        swing += smoothing(dt, SWING_HALF_LIFE_MS) * (abs(magnitude - mean) - swing)

        val next = when {
            swing > movingAbove -> {
                quietSinceMs = null
                State.MOVING
            }
            swing < stillBelow -> {
                val since = quietSinceMs ?: timeMs.also { quietSinceMs = it }
                if (timeMs - since >= stillForMs) State.STILL else state
            }
            else -> {
                quietSinceMs = null
                state
            }
        }
        if (next == state) return null
        state = next
        return next
    }

    private fun smoothing(dtMs: Long, halfLifeMs: Double) = 1 - 0.5.pow(dtMs / halfLifeMs)

    private companion object {
        const val MEAN_HALF_LIFE_MS = 1_000.0
        const val SWING_HALF_LIFE_MS = 400.0
    }
}
