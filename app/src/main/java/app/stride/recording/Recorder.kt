package app.stride.recording

import app.stride.data.StrideRepository
import app.stride.data.db.ActivityDao
import app.stride.data.db.ActivityEntity
import app.stride.data.db.ActivityStatus
import app.stride.data.db.LapEventEntity
import app.stride.data.db.PauseEventEntity
import app.stride.data.db.PauseType
import app.stride.data.db.WaypointEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

enum class RecordingStatus { IDLE, RECORDING, PAUSED, AUTO_PAUSED, FINISHED }

enum class GpsStatus { SEARCHING, OK, LOST }

/** Everything the Record / Live / Save screens show. */
data class RecordingState(
    val status: RecordingStatus = RecordingStatus.IDLE,
    val guid: String? = null,
    val sport: String = "Run",
    val autoPauseEnabled: Boolean = true,
    val startTimeMs: Long = 0,
    val timerMs: Long = 0,
    val elapsedMs: Long = 0,
    val distanceM: Double = 0.0,
    val speedMps: Float = 0f,
    val elevationGainM: Double = 0.0,
    val gps: GpsStatus = GpsStatus.SEARCHING,
    val route: List<LatLon> = emptyList(),
    val splitsMs: List<Long> = emptyList(),
    val currentSplitMs: Long = 0,
    val currentSplitDistanceM: Double = 0.0,
    val laps: Int = 0,
) {
    val isActive get() = status == RecordingStatus.RECORDING || status == RecordingStatus.PAUSED || status == RecordingStatus.AUTO_PAUSED
}

/** Time sources, swappable in tests. */
interface RecorderClock {
    /** Monotonic, like SystemClock.elapsedRealtime(). */
    fun elapsedRealtimeMs(): Long
    fun wallTimeMs(): Long
}

/** Device facts stored for diagnostics. */
interface DeviceInfo {
    fun batteryPct(): Int?
    val model: String
}

/**
 * The recording engine. One per process. Every fix is written to the database the moment it
 * arrives; the in-memory state only mirrors it for the UI. All mutations run under [lock].
 */
class Recorder(
    private val dao: ActivityDao,
    private val scope: CoroutineScope,
    private val clock: RecorderClock,
    private val device: DeviceInfo,
) {
    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    private val lock = Mutex()
    private val ready = CompletableDeferred<Unit>()

    // Clocks: elapsed and timer are "base + time since this process's reference point".
    @Volatile private var elapsedBaseMs = 0L
    @Volatile private var elapsedRefRealtime = 0L
    private var timerBaseMs = 0L
    private var timerSegmentStart: Long? = null // realtime when the current moving segment started

    private var filter = WaypointFilter(WaypointFilter.maxSpeedFor("Run"))
    private var autoPause = AutoPauseDetector()
    private var splits = SplitTracker()
    private var elevation = ElevationTracker()
    private var lastFixRealtime: Long? = null
    private var ticker: Job? = null

    init {
        scope.launch {
            lock.withLock { recover() }
            ready.complete(Unit)
        }
    }

    suspend fun awaitReady(): RecordingState {
        ready.await()
        return state.value
    }

    // ---- Commands ---------------------------------------------------------------------------

    suspend fun start(sport: String, autoPauseEnabled: Boolean) = command {
        if (state.value.status != RecordingStatus.IDLE) return@command
        val guid = UUID.randomUUID().toString()
        val now = clock.wallTimeMs()
        dao.insert(
            ActivityEntity(
                guid = guid, sport = sport, status = ActivityStatus.RECORDING, autoPauseEnabled = autoPauseEnabled,
                startTimeMs = now, startBatteryPct = device.batteryPct(), deviceModel = device.model,
            ),
        )
        resetEngines(sport)
        elapsedBaseMs = 0
        elapsedRefRealtime = clock.elapsedRealtimeMs()
        timerBaseMs = 0
        timerSegmentStart = elapsedRefRealtime
        autoPause.reset(0)
        _state.value = RecordingState(
            status = RecordingStatus.RECORDING, guid = guid, sport = sport,
            autoPauseEnabled = autoPauseEnabled, startTimeMs = now,
        )
        startTicker()
    }

    suspend fun pause() = command {
        if (state.value.status != RecordingStatus.RECORDING && state.value.status != RecordingStatus.AUTO_PAUSED) return@command
        if (state.value.status == RecordingStatus.RECORDING) stopTimer()
        logPause(PauseType.MANUAL_PAUSE)
        _state.update { it.copy(status = RecordingStatus.PAUSED, speedMps = 0f) }
        persistTotals()
    }

    suspend fun resume() = command {
        val status = state.value.status
        if (status != RecordingStatus.PAUSED && status != RecordingStatus.AUTO_PAUSED && status != RecordingStatus.FINISHED) return@command
        if (status == RecordingStatus.FINISHED) updateActivity { it.copy(status = ActivityStatus.RECORDING, endTimeMs = null) }
        logPause(PauseType.MANUAL_RESUME)
        resumeMoving()
        _state.update { it.copy(status = RecordingStatus.RECORDING) }
        startTicker()
    }

    suspend fun lap() = command {
        val s = state.value
        if (!s.isActive) return@command
        val lapNumber = s.laps + 1
        dao.insertLap(LapEventEntity(activityGuid = s.guid!!, lapNumber = lapNumber, timerTimeMs = timerNow(), elapsedTimeMs = elapsedNow(), distanceM = s.distanceM))
        _state.update { it.copy(laps = lapNumber) }
    }

    suspend fun finish() = command {
        if (!state.value.isActive) return@command
        if (state.value.status == RecordingStatus.RECORDING) stopTimer()
        ticker?.cancel()
        updateActivity {
            it.copy(
                status = ActivityStatus.FINISHED, endTimeMs = clock.wallTimeMs(), endBatteryPct = device.batteryPct(),
                distanceM = state.value.distanceM, timerTimeMs = timerBaseMs, elapsedTimeMs = elapsedNow(),
                elevationGainM = elevation.gainM,
            )
        }
        _state.update { it.copy(status = RecordingStatus.FINISHED, timerMs = timerBaseMs, elapsedMs = elapsedNow(), speedMps = 0f) }
    }

    /** Save the finished activity. Returns its GUID. */
    suspend fun save(title: String, notes: String, effort: Int?): String? = command {
        val guid = state.value.guid ?: return@command null
        if (state.value.status != RecordingStatus.FINISHED) return@command null
        val track = dao.acceptedWaypoints(guid).map { it.distanceM to it.timerTimeMs }
        updateActivity {
            StrideRepository.withBestEfforts(
                it.copy(status = ActivityStatus.SAVED, title = title.trim().ifBlank { null }, notes = notes.trim().ifBlank { null }, effort = effort),
                track,
            )
        }
        _state.value = RecordingState()
        guid
    }

    suspend fun discard() = command {
        val guid = state.value.guid ?: return@command
        ticker?.cancel()
        dao.delete(guid)
        _state.value = RecordingState()
    }

    /** A new location fix. Written to the database whatever its classification. */
    suspend fun onFix(fix: Fix) = command {
        val s = state.value
        if (!s.isActive) return@command
        lastFixRealtime = clock.elapsedRealtimeMs()
        val moving = autoPause.onFix(fix)
        val motion = when (s.status) {
            RecordingStatus.PAUSED -> Motion.MANUAL_PAUSED
            RecordingStatus.AUTO_PAUSED -> Motion.AUTO_PAUSED
            else -> Motion.RECORDING
        }
        val classification = filter.classify(fix, motion, moving)

        if (classification == Classification.ACCEPT_AUTORESUMING) {
            logPause(PauseType.AUTO_RESUME)
            // The auto-resume fix is already the filter's new anchor, and the user was standing at the
            // last point, so the distance from there to here is real and counts.
            resumeMoving(resetFilter = false, gapCounts = true)
            _state.update { it.copy(status = RecordingStatus.RECORDING) }
        }

        var distance = s.distanceM
        val previous = s.route.lastOrNull()
        if (classification.accepted) {
            if (previous != null && !resumedSinceLastPoint) {
                distance += Geo.haversine(previous.latitude, previous.longitude, fix.latitude, fix.longitude)
            }
            resumedSinceLastPoint = false
            elevation.add(fix.altitude)
            splits.add(distance, timerNow())
        }

        dao.insertWaypoint(
            WaypointEntity(
                activityGuid = s.guid!!, systemTimeMs = fix.systemTimeMs, elapsedTimeMs = fix.elapsedMs, timerTimeMs = timerNow(),
                latitude = fix.latitude, longitude = fix.longitude, altitude = fix.altitude, speed = fix.speed,
                distanceM = distance, horizontalAccuracy = fix.horizontalAccuracy, verticalAccuracy = fix.verticalAccuracy,
                classification = classification.name, isFiltered = !classification.accepted,
            ),
        )

        _state.update {
            it.copy(
                gps = GpsStatus.OK,
                distanceM = distance,
                speedMps = if (it.status == RecordingStatus.RECORDING) currentSpeed(fix) else 0f,
                elevationGainM = elevation.gainM,
                route = if (classification.accepted) it.route + LatLon(fix.latitude, fix.longitude) else it.route,
                splitsMs = splits.splits.toList(),
            )
        }
        if (classification.accepted) persistTotals()
        checkAutoPause(fix.elapsedMs)
    }

    /**
     * Accelerometer verdict for runs: true = on the move, false = standing still. While it says
     * moving we never auto-pause, and when it says moving during an auto-pause we resume at once
     * instead of waiting for GPS to notice.
     */
    suspend fun onBodyMotion(moving: Boolean) = command {
        val s = state.value
        if (!s.isActive) return@command
        bodyMoving = moving
        if (moving && s.status == RecordingStatus.AUTO_PAUSED) {
            logPause(PauseType.AUTO_RESUME)
            resumeMoving(resetFilter = false, gapCounts = true)
            _state.update { it.copy(status = RecordingStatus.RECORDING) }
        }
    }

    /** Converts a fix's monotonic timestamp into "ms since the activity started". */
    fun elapsedForRealtime(realtimeMs: Long): Long = elapsedBaseMs + (realtimeMs - elapsedRefRealtime)

    // ---- Internals --------------------------------------------------------------------------

    /** True when startup found a recording that was cut off while it was running (process killed). */
    var interrupted = false
        private set

    /** Latest accelerometer verdict; null when there's none (not a run, or no sensor). */
    private var bodyMoving: Boolean? = null

    /** Set after a manual resume (or recovery) so the gap to the next point isn't counted as distance. */
    private var resumedSinceLastPoint = false

    private suspend fun <T> command(block: suspend () -> T): T {
        ready.await()
        return lock.withLock { block() }
    }

    private fun resetEngines(sport: String) {
        filter = WaypointFilter(WaypointFilter.maxSpeedFor(sport))
        autoPause = AutoPauseDetector()
        splits = SplitTracker()
        elevation = ElevationTracker()
        lastFixRealtime = null
        resumedSinceLastPoint = false
        bodyMoving = null
    }

    private fun elapsedNow() = elapsedForRealtime(clock.elapsedRealtimeMs())

    /** Reported speed, or (when the device reports none or zero) speed from recent positions. */
    private fun currentSpeed(fix: Fix): Float =
        fix.speed?.takeIf { it > 0f } ?: autoPause.windowSpeedMps()?.toFloat() ?: 0f

    private fun timerNow(): Long = timerBaseMs + (timerSegmentStart?.let { clock.elapsedRealtimeMs() - it } ?: 0)

    private fun stopTimer() {
        timerBaseMs = timerNow()
        timerSegmentStart = null
    }

    private fun resumeMoving(resetFilter: Boolean = true, gapCounts: Boolean = false) {
        timerSegmentStart = clock.elapsedRealtimeMs()
        if (resetFilter) filter.onResume()
        autoPause.reset(elapsedNow())
        resumedSinceLastPoint = !gapCounts
    }

    private suspend fun checkAutoPause(nowElapsed: Long) {
        val s = state.value
        if (s.status != RecordingStatus.RECORDING || !s.autoPauseEnabled || s.gps != GpsStatus.OK) return
        if (bodyMoving == true || !autoPause.shouldPause(nowElapsed)) return
        stopTimer()
        logPause(PauseType.AUTO_PAUSE)
        _state.update { it.copy(status = RecordingStatus.AUTO_PAUSED, speedMps = 0f) }
        persistTotals()
    }

    private suspend fun logPause(type: String) {
        val guid = state.value.guid ?: return
        dao.insertPause(PauseEventEntity(activityGuid = guid, type = type, systemTimeMs = clock.wallTimeMs(), elapsedTimeMs = elapsedNow()))
    }

    private suspend fun persistTotals() {
        val s = state.value
        updateActivity { it.copy(distanceM = s.distanceM, timerTimeMs = timerNow(), elapsedTimeMs = elapsedNow(), elevationGainM = elevation.gainM) }
    }

    private suspend fun updateActivity(change: (ActivityEntity) -> ActivityEntity) {
        val guid = state.value.guid ?: return
        dao.get(guid)?.let { dao.update(change(it)) }
    }

    /** 1 Hz: refresh the clocks, notice lost GPS, run the auto-pause timer, save totals now and then. */
    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            var ticks = 0
            while (isActive) {
                delay(1000)
                lock.withLock {
                    val s = state.value
                    if (!s.isActive) return@withLock
                    val now = clock.elapsedRealtimeMs()
                    val gps = when (val last = lastFixRealtime) {
                        null -> GpsStatus.SEARCHING
                        else -> if (now - last > GPS_LOST_AFTER_MS) GpsStatus.LOST else GpsStatus.OK
                    }
                    val timer = timerNow()
                    _state.update {
                        it.copy(
                            timerMs = timer, elapsedMs = elapsedNow(), gps = gps,
                            currentSplitMs = splits.currentSplitTimer(timer),
                            currentSplitDistanceM = splits.currentSplitDistance(),
                            speedMps = if (gps == GpsStatus.OK) it.speedMps else 0f,
                        )
                    }
                    checkAutoPause(elapsedNow())
                    if (++ticks % 10 == 0) persistTotals()
                }
            }
        }
    }

    /**
     * After a crash or process kill: bring back an unfinished recording. One that was recording
     * comes back paused (the user resumes it, or the restarted service does); one that was
     * finished goes straight back to the save form.
     */
    private suspend fun recover() {
        val activity = dao.unfinished() ?: return
        val points = dao.acceptedWaypoints(activity.guid)
        resetEngines(activity.sport)
        points.forEach { p ->
            splits.add(p.distanceM, p.timerTimeMs)
        }
        elevation.restore(activity.elevationGainM)
        val last = points.lastOrNull()
        filter.restore(last?.let { Fix(it.systemTimeMs, it.elapsedTimeMs, it.latitude, it.longitude, it.altitude, it.speed, it.horizontalAccuracy, it.verticalAccuracy) })
        val distance = maxOf(activity.distanceM, last?.distanceM ?: 0.0)
        // Elapsed keeps running through the gap; moving time does not.
        elapsedBaseMs = maxOf(activity.elapsedTimeMs, clock.wallTimeMs() - activity.startTimeMs)
        elapsedRefRealtime = clock.elapsedRealtimeMs()
        timerBaseMs = maxOf(activity.timerTimeMs, last?.timerTimeMs ?: 0)
        timerSegmentStart = null
        resumedSinceLastPoint = true
        val finished = activity.status == ActivityStatus.FINISHED
        _state.value = RecordingState(
            status = if (finished) RecordingStatus.FINISHED else RecordingStatus.PAUSED,
            guid = activity.guid, sport = activity.sport, autoPauseEnabled = activity.autoPauseEnabled,
            startTimeMs = activity.startTimeMs, timerMs = timerBaseMs, elapsedMs = elapsedBaseMs,
            distanceM = distance, elevationGainM = activity.elevationGainM,
            route = points.map { LatLon(it.latitude, it.longitude) }, splitsMs = splits.splits.toList(),
            currentSplitMs = splits.currentSplitTimer(timerBaseMs), currentSplitDistanceM = splits.currentSplitDistance(),
            laps = dao.laps(activity.guid).size,
        )
        if (!finished) {
            // Log the stop unless it was already paused when the process died.
            val lastEvent = dao.pauseEvents(activity.guid).lastOrNull()?.type
            if (lastEvent != PauseType.MANUAL_PAUSE && lastEvent != PauseType.AUTO_PAUSE) {
                interrupted = true
                dao.insertPause(PauseEventEntity(activityGuid = activity.guid, type = PauseType.MANUAL_PAUSE, systemTimeMs = clock.wallTimeMs(), elapsedTimeMs = elapsedBaseMs))
            }
            startTicker() // keep elapsed time and GPS status moving while it waits for a resume
        }
    }

    companion object {
        const val GPS_LOST_AFTER_MS = 10_000L
    }
}
