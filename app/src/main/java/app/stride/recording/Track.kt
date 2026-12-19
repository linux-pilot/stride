package app.stride.recording

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** One location fix as the recorder sees it. [elapsedMs] is monotonic time since the activity started. */
data class Fix(
    val systemTimeMs: Long,
    val elapsedMs: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val speed: Float? = null,
    val horizontalAccuracy: Float? = null,
    val verticalAccuracy: Float? = null,
)

data class LatLon(val latitude: Double, val longitude: Double)

object Geo {
    const val EARTH_RADIUS_M = 6_371_000.0

    /** Great-circle distance in metres. */
    fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(a)))
    }

    fun distance(a: Fix, b: Fix) = haversine(a.latitude, a.longitude, b.latitude, b.longitude)
}

/** Why a fix was accepted or rejected. Stored on every waypoint. */
enum class Classification(val accepted: Boolean) {
    ACCEPT(true),
    ACCEPT_AUTORESUMING(true),
    IGNORE_MANUAL_PAUSE(false),
    IGNORE_AUTO_PAUSED(false),
    IGNORE_BAD_TIMESTAMP(false),
    IGNORE_HORIZONTAL_ACCURACY(false),
    IGNORE_DUPLICATE_TIMESTAMP(false),
    IGNORE_JUMP(false),
    IGNORE_JITTER(false),
}

enum class Motion { RECORDING, MANUAL_PAUSED, AUTO_PAUSED }

/**
 * Decides which fixes count towards distance and the route.
 *
 * Order: bad wall clock, manual pause, accuracy, duplicate timestamp, auto-paused (unless moving
 * again), implausible jump, jitter. The first fix of a recording and the first after a resume skip
 * the jump and jitter tests so the track reconnects.
 */
class WaypointFilter(private val maxSpeedMps: Double) {
    var lastAccepted: Fix? = null
        private set
    private var forceAcceptNext = true
    private var consecutiveJumps = 0

    /** Call when recording resumes (manual or auto) so the next good fix reconnects the track. */
    fun onResume() {
        forceAcceptNext = true
    }

    /** Restore after crash recovery. */
    fun restore(last: Fix?) {
        lastAccepted = last
        forceAcceptNext = true
    }

    fun classify(fix: Fix, motion: Motion, isMovingNow: Boolean): Classification {
        val result = decide(fix, motion, isMovingNow)
        if (result.accepted) {
            lastAccepted = fix
            forceAcceptNext = false
        }
        consecutiveJumps = if (result == Classification.IGNORE_JUMP) consecutiveJumps + 1 else 0
        return result
    }

    private fun decide(fix: Fix, motion: Motion, isMovingNow: Boolean): Classification {
        if (fix.systemTimeMs < MIN_VALID_TIME_MS) return Classification.IGNORE_BAD_TIMESTAMP
        if (motion == Motion.MANUAL_PAUSED) return Classification.IGNORE_MANUAL_PAUSE
        val accuracy = fix.horizontalAccuracy
        if (accuracy == null || accuracy <= 0f || accuracy > MAX_ACCURACY_M) return Classification.IGNORE_HORIZONTAL_ACCURACY
        val last = lastAccepted
        if (last != null && fix.elapsedMs <= last.elapsedMs) return Classification.IGNORE_DUPLICATE_TIMESTAMP
        if (motion == Motion.AUTO_PAUSED) {
            if (!isMovingNow) return Classification.IGNORE_AUTO_PAUSED
            // A glitch far from where you stopped is not you moving: stay paused.
            if (last != null && Geo.distance(last, fix) / ((fix.elapsedMs - last.elapsedMs) / 1000.0) > maxSpeedMps) {
                return Classification.IGNORE_JUMP
            }
            forceAcceptNext = true
            return Classification.ACCEPT_AUTORESUMING
        }
        if (last == null || forceAcceptNext) return Classification.ACCEPT

        val meters = Geo.distance(last, fix)
        val seconds = (fix.elapsedMs - last.elapsedMs) / 1000.0
        // After several rejections in a row the anchor point is probably the bad one: start over from here.
        if (meters / seconds > maxSpeedMps && consecutiveJumps < MAX_CONSECUTIVE_JUMPS) return Classification.IGNORE_JUMP
        if (meters < MIN_MOVE_M) return Classification.IGNORE_JITTER
        return Classification.ACCEPT
    }

    companion object {
        /** 2020-01-01: fixes before this have a broken wall clock. */
        const val MIN_VALID_TIME_MS = 1_577_836_800_000L
        const val MAX_ACCURACY_M = 150f
        const val MIN_MOVE_M = 3.0
        const val MAX_CONSECUTIVE_JUMPS = 5

        /** Fastest plausible speed per sport, m/s. Anything quicker between two fixes is a GPS jump. */
        fun maxSpeedFor(sport: String): Double = when (sport) {
            "Ride" -> 30.0
            "Run" -> 12.0
            else -> 8.0
        }
    }
}

/**
 * GPS-speed auto-pause: pause after [stillMs] without movement; resume on the first moving fix.
 *
 * A fix shows movement when its reported speed is above [speedThresholdMps], or when the position
 * has moved more than the GPS accuracy (at least [minWindowMoveM]) over the last [windowMs] at that
 * speed. The second test matters because some receivers (and the emulator) report speed 0 while
 * moving; using a multi-second window keeps stationary jitter from looking like movement.
 */
class AutoPauseDetector(
    private val stillMs: Long = 10_000,
    private val speedThresholdMps: Double = 0.33,
    private val windowMs: Long = 4_000,
    private val minWindowMoveM: Double = 5.0,
) {
    private var lastMovingAtMs: Long? = null
    private val recent = ArrayDeque<Fix>()

    /** Feed every fix (accepted or not). Returns whether this fix shows movement. */
    fun onFix(fix: Fix): Boolean {
        recent.addLast(fix)
        while (recent.size > 2 && fix.elapsedMs - recent[1].elapsedMs >= windowMs) recent.removeFirst()
        val reported = fix.speed?.toDouble()?.takeIf { it >= 0 }
        val moving = (reported != null && reported > speedThresholdMps) || movedOverWindow(fix)
        if (moving) lastMovingAtMs = fix.elapsedMs
        return moving
    }

    private fun movedOverWindow(fix: Fix): Boolean {
        val oldest = recent.first()
        val dtMs = fix.elapsedMs - oldest.elapsedMs
        if (dtMs < windowMs) return false
        val metres = Geo.distance(oldest, fix)
        val noise = maxOf(minWindowMoveM, (fix.horizontalAccuracy ?: 0f).toDouble())
        return metres > noise && metres / (dtMs / 1000.0) > speedThresholdMps
    }

    /** Speed from positions over the recent window, for devices that don't report one. Null until the window fills. */
    fun windowSpeedMps(): Double? {
        val first = recent.firstOrNull() ?: return null
        val last = recent.last()
        val dtMs = last.elapsedMs - first.elapsedMs
        if (dtMs < windowMs) return null
        return Geo.distance(first, last) / (dtMs / 1000.0)
    }

    fun shouldPause(nowElapsedMs: Long): Boolean {
        val last = lastMovingAtMs ?: return false
        return nowElapsedMs - last >= stillMs
    }

    /** Start the still-timer afresh, e.g. at the start or after a resume. */
    fun reset(nowElapsedMs: Long) {
        lastMovingAtMs = nowElapsedMs
    }
}

/** Completed 1 km split times (moving time per split), built incrementally from accepted points. */
class SplitTracker(private val splitM: Double = 1000.0) {
    private val _splits = mutableListOf<Long>()
    val splits: List<Long> get() = _splits
    private var lastDistance = 0.0
    private var lastTimer = 0L
    private var splitStartTimer = 0L

    fun add(distanceM: Double, timerMs: Long) {
        while (distanceM >= (_splits.size + 1) * splitM) {
            val boundary = (_splits.size + 1) * splitM
            val span = distanceM - lastDistance
            val fraction = if (span > 0) (boundary - lastDistance) / span else 1.0
            val crossTimer = lastTimer + ((timerMs - lastTimer) * fraction).toLong()
            _splits += crossTimer - splitStartTimer
            splitStartTimer = crossTimer
        }
        lastDistance = distanceM
        lastTimer = timerMs
    }

    /** Distance into the current, unfinished split. */
    fun currentSplitDistance(): Double = lastDistance - _splits.size * splitM

    fun currentSplitTimer(nowTimerMs: Long): Long = nowTimerMs - splitStartTimer
}

/** Total climb with a small dead band so GPS altitude noise doesn't add up. */
class ElevationTracker(private val thresholdM: Double = 3.0) {
    var gainM = 0.0
        private set
    private var reference: Double? = null

    fun add(altitude: Double?) {
        if (altitude == null) return
        val ref = reference
        when {
            ref == null -> reference = altitude
            altitude - ref >= thresholdM -> { gainM += altitude - ref; reference = altitude }
            ref - altitude >= thresholdM -> reference = altitude
        }
    }

    fun restore(gain: Double) {
        gainM = gain
    }
}

/** Seconds per km for a distance and moving time, or null when too short to mean anything. */
fun paceSecPerKm(distanceM: Double, timerMs: Long): Double? =
    if (distanceM < 10 || timerMs <= 0) null else (timerMs / 1000.0) / (distanceM / 1000.0)

/** Pace from an instantaneous speed, or null when (nearly) stopped. */
fun paceFromSpeed(speedMps: Float): Double? = if (speedMps < 0.5f) null else 1000.0 / speedMps

