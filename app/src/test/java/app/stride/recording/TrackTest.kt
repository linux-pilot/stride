package app.stride.recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val T0 = 1_760_000_000_000L
private const val LAT = 19.0760
private const val LON = 72.8777

/** About [m] metres north of the base point. */
private fun north(m: Double) = LAT + m / 111_195.0

private fun fix(sec: Int, metresNorth: Double, accuracy: Float = 5f, speed: Float? = null) =
    Fix(T0 + sec * 1000L, sec * 1000L, north(metresNorth), LON, speed = speed, horizontalAccuracy = accuracy)

class GeoTest {
    @Test fun haversineOneDegreeOfLatitude() {
        assertEquals(111_195.0, Geo.haversine(0.0, 0.0, 1.0, 0.0), 1.0)
    }
}

class WaypointFilterTest {
    private val filter = WaypointFilter(maxSpeedMps = 12.0)

    @Test fun firstGoodFixIsAccepted() {
        assertEquals(Classification.ACCEPT, filter.classify(fix(0, 0.0), Motion.RECORDING, true))
    }

    @Test fun rejectsPoorAccuracyAndMissingAccuracy() {
        assertEquals(Classification.IGNORE_HORIZONTAL_ACCURACY, filter.classify(fix(0, 0.0, accuracy = 151f), Motion.RECORDING, true))
        assertEquals(Classification.IGNORE_HORIZONTAL_ACCURACY, filter.classify(fix(0, 0.0, accuracy = 0f), Motion.RECORDING, true))
    }

    @Test fun rejectsBrokenWallClock() {
        val old = fix(0, 0.0).copy(systemTimeMs = 1_000L)
        assertEquals(Classification.IGNORE_BAD_TIMESTAMP, filter.classify(old, Motion.RECORDING, true))
    }

    @Test fun rejectsJitterDuplicatesAndJumps() {
        filter.classify(fix(0, 0.0), Motion.RECORDING, true)
        assertEquals(Classification.IGNORE_JITTER, filter.classify(fix(1, 2.0), Motion.RECORDING, true))
        assertEquals(Classification.IGNORE_DUPLICATE_TIMESTAMP, filter.classify(fix(0, 10.0), Motion.RECORDING, true))
        assertEquals(Classification.IGNORE_JUMP, filter.classify(fix(2, 500.0), Motion.RECORDING, true))
        assertEquals(Classification.ACCEPT, filter.classify(fix(3, 9.0), Motion.RECORDING, true))
    }

    @Test fun startsOverAfterRepeatedJumps() {
        filter.classify(fix(0, 0.0), Motion.RECORDING, true)
        repeat(WaypointFilter.MAX_CONSECUTIVE_JUMPS) { i ->
            assertEquals(Classification.IGNORE_JUMP, filter.classify(fix(i + 1, 5_000.0 + i), Motion.RECORDING, true))
        }
        assertEquals(Classification.ACCEPT, filter.classify(fix(10, 5_010.0), Motion.RECORDING, true))
    }

    @Test fun firstFixAfterResumeSkipsJitterTest() {
        filter.classify(fix(0, 0.0), Motion.RECORDING, true)
        filter.onResume()
        assertEquals(Classification.ACCEPT, filter.classify(fix(1, 1.0), Motion.RECORDING, true))
    }

    @Test fun pausedFixesAreIgnoredUntilMovingAgain() {
        filter.classify(fix(0, 0.0), Motion.RECORDING, true)
        assertEquals(Classification.IGNORE_MANUAL_PAUSE, filter.classify(fix(1, 10.0), Motion.MANUAL_PAUSED, true))
        assertEquals(Classification.IGNORE_AUTO_PAUSED, filter.classify(fix(2, 10.0), Motion.AUTO_PAUSED, false))
        assertEquals(Classification.ACCEPT_AUTORESUMING, filter.classify(fix(3, 13.0), Motion.AUTO_PAUSED, true))
    }

    @Test fun glitchWhileAutoPausedDoesNotResume() {
        filter.classify(fix(0, 0.0), Motion.RECORDING, true)
        // Stopped; one fix 200 m away a second later looks like movement but can't be real.
        assertEquals(Classification.IGNORE_JUMP, filter.classify(fix(1, 200.0), Motion.AUTO_PAUSED, true))
        // After a long stop, moving off for real is still fine.
        assertEquals(Classification.ACCEPT_AUTORESUMING, filter.classify(fix(120, 200.0), Motion.AUTO_PAUSED, true))
    }
}

class AutoPauseDetectorTest {
    @Test fun pausesAfterTenStillSecondsAndNotBefore() {
        val detector = AutoPauseDetector()
        detector.reset(0)
        assertTrue(detector.onFix(fix(1, 3.0, speed = 3f)))
        assertFalse(detector.onFix(fix(5, 3.0, speed = 0.2f)))
        assertFalse(detector.shouldPause(10_999))
        assertTrue(detector.shouldPause(11_000))
    }

    @Test fun seesMovementWhenReceiverReportsZeroSpeed() {
        val detector = AutoPauseDetector()
        (0..3).forEach { assertFalse(detector.onFix(fix(it, it * 3.0, speed = 0f))) } // window not filled yet
        assertTrue(detector.onFix(fix(4, 12.0, speed = 0f))) // 12 m in 4 s
    }

    @Test fun stationaryJitterIsNotMovement() {
        val detector = AutoPauseDetector()
        val wobble = listOf(0.0, 2.0, -1.5, 1.0, -2.0, 2.5, 0.5, -1.0)
        wobble.forEachIndexed { i, m -> assertFalse(detector.onFix(fix(i, m, speed = 0f))) }
    }
}

class SplitTrackerTest {
    @Test fun interpolatesSplitBoundaries() {
        val splits = SplitTracker()
        splits.add(0.0, 0)
        splits.add(900.0, 300_000)
        splits.add(1_100.0, 340_000) // crosses 1 km half way: 320 s
        assertEquals(listOf(320_000L), splits.splits)
        splits.add(2_500.0, 640_000) // crosses 2 km at 1100 + 900/1400 of the way
        assertEquals(2, splits.splits.size)
        assertEquals(500.0, splits.currentSplitDistance(), 0.01)
    }
}

class ElevationTrackerTest {
    @Test fun ignoresNoiseBelowThreshold() {
        val e = ElevationTracker()
        listOf(10.0, 11.0, 12.0, 11.0, 14.0, 13.0, 20.0, 15.0, 19.0).forEach(e::add)
        assertEquals(14.0, e.gainM, 0.001) // 10 -> 14 (+4), -> 20 (+6), drop to 15 resets the reference, -> 19 (+4)
    }
}

class AudioCueTextTest {
    @Test fun `spoken durations`() {
        assertEquals("5 minutes 12 seconds", AudioCues.duration(312_000))
        assertEquals("1 hour 1 second", AudioCues.duration(3_601_000))
        assertEquals("1 minute", AudioCues.duration(60_000))
        assertEquals("0 seconds", AudioCues.duration(200))
    }

    @Test fun `split cue`() {
        assertEquals("Kilometre 3. Split 5 minutes. Total time 15 minutes 40 seconds.", AudioCues.split(3, 300_000, 940_000))
    }
}

class WindowSpeedTest {
    @Test fun `speed from positions once the window fills`() {
        val d = AutoPauseDetector()
        fun fix(t: Long, north: Double) = Fix(
            systemTimeMs = 1_700_000_000_000 + t, elapsedMs = t, latitude = 19.0 + north / 111_320, longitude = 72.8,
            altitude = null, speed = 0f, horizontalAccuracy = 5f, verticalAccuracy = null,
        )
        d.onFix(fix(0, 0.0))
        d.onFix(fix(2000, 6.0))
        assertEquals(null, d.windowSpeedMps())
        d.onFix(fix(4000, 12.0))
        assertEquals(3.0, d.windowSpeedMps()!!, 0.05)
    }
}
