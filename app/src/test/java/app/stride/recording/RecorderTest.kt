package app.stride.recording

import app.stride.data.db.ActivityDao
import app.stride.data.db.ActivityEntity
import app.stride.data.db.ActivityStatus
import app.stride.data.db.LapEventEntity
import app.stride.data.db.PauseEventEntity
import app.stride.data.db.PauseType
import app.stride.data.db.WaypointEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorderTest {
    private val dao = FakeDao()
    private val clock = FakeClock()
    private val device = object : DeviceInfo {
        override fun batteryPct() = 80
        override val model = "test"
    }

    private fun TestScope.recorder() = Recorder(dao, backgroundScope, clock, device).also { runCurrent() }

    private fun fixAt(metresNorth: Double, speed: Float = 3f) = Fix(
        systemTimeMs = clock.wall, elapsedMs = clock.realtime - 0, latitude = 19.0 + metresNorth / 111_195.0, longitude = 72.0,
        altitude = 10.0, speed = speed, horizontalAccuracy = 5f,
    )

    /** Moves both clocks (and the coroutine scheduler, for the ticker) forward. */
    private fun TestScope.advance(ms: Long) {
        clock.realtime += ms
        clock.wall += ms
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test fun recordsDistanceAndWritesEveryFix() = runTest {
        val r = recorder()
        r.start("Run", autoPauseEnabled = false)
        r.onFix(fixAt(0.0))
        advance(1000); r.onFix(fixAt(3.5))
        advance(1000); r.onFix(fixAt(4.0)) // jitter, stored but filtered
        advance(1000); r.onFix(fixAt(10.0))

        val s = r.state.value
        assertEquals(10.0, s.distanceM, 0.1)
        assertEquals(3, s.route.size)
        assertEquals(4, dao.waypoints.size)
        assertEquals(1, dao.waypoints.count { it.isFiltered })
        assertEquals(3_000, s.timerMs)
        assertEquals(ActivityStatus.RECORDING, dao.activities.value.single().status)
    }

    @Test fun pausedTimeIsNotMovingTime() = runTest {
        val r = recorder()
        r.start("Run", autoPauseEnabled = false)
        advance(5_000)
        r.pause()
        advance(60_000)
        r.resume()
        advance(5_000)
        assertEquals(10_000, r.state.value.timerMs)
        assertEquals(70_000, r.state.value.elapsedMs)
        assertEquals(listOf(PauseType.MANUAL_PAUSE, PauseType.MANUAL_RESUME), dao.pauses.map { it.type })
    }

    @Test fun autoPausesWhenStillAndResumesWhenMoving() = runTest {
        val r = recorder()
        r.start("Run", autoPauseEnabled = true)
        r.onFix(fixAt(0.0))
        repeat(11) { advance(1000); r.onFix(fixAt(0.5, speed = 0.1f)) }
        assertEquals(RecordingStatus.AUTO_PAUSED, r.state.value.status)
        advance(1000); r.onFix(fixAt(20.0, speed = 3f))
        assertEquals(RecordingStatus.RECORDING, r.state.value.status)
        assertEquals(20.0, r.state.value.distanceM, 0.1) // the walk away from the stop counts
        assertEquals(listOf(PauseType.AUTO_PAUSE, PauseType.AUTO_RESUME), dao.pauses.map { it.type })
    }

    @Test fun accelerometerSayingMovingPreventsAutoPause() = runTest {
        val r = recorder()
        r.start("Run", autoPauseEnabled = true)
        r.onFix(fixAt(0.0))
        r.onBodyMotion(moving = true) // e.g. jogging on the spot, or GPS lagging behind
        repeat(15) { advance(1000); r.onFix(fixAt(0.5, speed = 0.1f)) }
        assertEquals(RecordingStatus.RECORDING, r.state.value.status)
        r.onBodyMotion(moving = false)
        advance(1000); r.onFix(fixAt(0.5, speed = 0.1f))
        assertEquals(RecordingStatus.AUTO_PAUSED, r.state.value.status)
    }

    @Test fun accelerometerResumesBeforeGpsNotices() = runTest {
        val r = recorder()
        r.start("Run", autoPauseEnabled = true)
        r.onFix(fixAt(0.0))
        r.onBodyMotion(moving = false)
        repeat(11) { advance(1000); r.onFix(fixAt(0.5, speed = 0.1f)) }
        assertEquals(RecordingStatus.AUTO_PAUSED, r.state.value.status)
        r.onBodyMotion(moving = true)
        assertEquals(RecordingStatus.RECORDING, r.state.value.status)
        advance(4000); r.onFix(fixAt(12.0, speed = 3f))
        assertEquals(12.0, r.state.value.distanceM, 0.1) // counted from where we stopped
        assertEquals(listOf(PauseType.AUTO_PAUSE, PauseType.AUTO_RESUME), dao.pauses.map { it.type })
    }

    @Test fun bodyMotionIgnoredWhenManuallyPaused() = runTest {
        val r = recorder()
        r.start("Run", autoPauseEnabled = true)
        r.pause()
        r.onBodyMotion(moving = true)
        assertEquals(RecordingStatus.PAUSED, r.state.value.status)
    }

    @Test fun finishSaveAndDiscard() = runTest {
        val r = recorder()
        r.start("Ride", autoPauseEnabled = false)
        advance(3_000)
        r.finish()
        assertEquals(ActivityStatus.FINISHED, dao.activities.value.single().status)
        val guid = r.save("evening spin", "", effort = 1)
        val saved = dao.activities.value.single()
        assertEquals(guid, saved.guid)
        assertEquals(ActivityStatus.SAVED, saved.status)
        assertEquals("evening spin", saved.title)
        assertEquals(RecordingStatus.IDLE, r.state.value.status)

        r.start("Run", autoPauseEnabled = false)
        r.discard()
        assertEquals(1, dao.activities.value.size)
    }

    @Test fun recoversAnInterruptedRecordingAsPaused() = runTest {
        val first = recorder()
        first.start("Run", autoPauseEnabled = false)
        first.onFix(fixAt(0.0))
        advance(10_000); first.onFix(fixAt(50.0, speed = 5f))
        advance(1000)
        // Process dies here; a new Recorder reads the database.
        val second = recorder()
        val s = second.awaitReady()
        assertEquals(RecordingStatus.PAUSED, s.status)
        assertEquals(50.0, s.distanceM, 0.5)
        assertEquals(2, s.route.size)
        // While waiting to be resumed, elapsed time keeps counting but moving time doesn't.
        advance(3_000)
        assertEquals(s.elapsedMs + 3_000, second.state.value.elapsedMs)
        assertEquals(s.timerMs, second.state.value.timerMs)
        second.resume()
        assertEquals(RecordingStatus.RECORDING, second.state.value.status)
        assertTrue(dao.pauses.any { it.type == PauseType.MANUAL_PAUSE })
    }
}

private class FakeClock : RecorderClock {
    var realtime = 0L
    var wall = 1_760_000_000_000L
    override fun elapsedRealtimeMs() = realtime
    override fun wallTimeMs() = wall
}

private class FakeDao : ActivityDao {
    val activities = MutableStateFlow<List<ActivityEntity>>(emptyList())
    val waypoints = mutableListOf<WaypointEntity>()
    val pauses = mutableListOf<PauseEventEntity>()
    val lapList = mutableListOf<LapEventEntity>()

    override suspend fun insert(activity: ActivityEntity) { activities.value += activity }
    override suspend fun update(activity: ActivityEntity) { activities.value = activities.value.map { if (it.guid == activity.guid) activity else it } }
    override suspend fun get(guid: String) = activities.value.find { it.guid == guid }
    override fun observe(guid: String): Flow<ActivityEntity?> = activities.map { list -> list.find { it.guid == guid } }
    override suspend fun unfinished() = activities.value.filter { it.status != ActivityStatus.SAVED }.maxByOrNull { it.startTimeMs }
    override fun observeSaved(): Flow<List<ActivityEntity>> = activities.map { list -> list.filter { it.status == ActivityStatus.SAVED } }
    override suspend fun delete(guid: String) {
        activities.value = activities.value.filter { it.guid != guid }
        waypoints.removeAll { it.activityGuid == guid }
        pauses.removeAll { it.activityGuid == guid }
    }
    override suspend fun insertWaypoint(waypoint: WaypointEntity): Long { waypoints += waypoint; return waypoints.size.toLong() }
    override suspend fun acceptedWaypoints(guid: String) = waypoints.filter { it.activityGuid == guid && !it.isFiltered }
    override suspend fun waypointCount(guid: String) = waypoints.count { it.activityGuid == guid }
    override suspend fun insertPause(event: PauseEventEntity) { pauses += event }
    override suspend fun pauseEvents(guid: String) = pauses.filter { it.activityGuid == guid }
    override suspend fun insertLap(lap: LapEventEntity) { lapList += lap }
    override suspend fun laps(guid: String) = lapList.filter { it.activityGuid == guid }
    override suspend fun savedWithoutEfforts() = activities.value.filter { it.status == ActivityStatus.SAVED && !it.effortsComputed }
    override suspend fun recentRoughTracks(activities: Int, step: Int) = emptyList<app.stride.data.db.TrackPoint>()
    override suspend fun roughTrack(guid: String, step: Int) = emptyList<app.stride.data.db.TrackPoint>()
}

