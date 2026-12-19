package app.stride.data

import app.stride.data.db.ActivityEntity
import app.stride.data.db.ActivityStatus
import app.stride.data.db.GoalEntity
import app.stride.data.db.GoalKind
import app.stride.data.db.GoalPeriod
import app.stride.data.db.WaypointEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalTextTest {
    private fun goal(kind: String, target: Double, sport: String? = null, period: String = GoalPeriod.WEEK) =
        GoalEntity(kind = kind, period = period, sport = sport, target = target, createdAtMs = 0)

    @Test fun titles() {
        assertEquals("run 25 km a week", GoalText.title(goal(GoalKind.DISTANCE, 25_000.0, "Run")))
        assertEquals("move 100 km a month", GoalText.title(goal(GoalKind.DISTANCE, 100_000.0, period = GoalPeriod.MONTH)))
        assertEquals("climb 1,000 m this year", GoalText.title(goal(GoalKind.ELEVATION, 1000.0, period = GoalPeriod.YEAR)))
        assertEquals("4 rides a week", GoalText.title(goal(GoalKind.ACTIVITIES, 4.0, "Ride")))
        assertEquals("5 h of running a week", GoalText.title(goal(GoalKind.MOVING_TIME, 5 * 3_600_000.0, "Run")))
        assertEquals("2.5 h of moving a week", GoalText.title(goal(GoalKind.MOVING_TIME, 2.5 * 3_600_000.0)))
    }

    @Test fun progressAndPace() {
        val g = goal(GoalKind.DISTANCE, 25_000.0)
        assertEquals("18.4 / 25 km", GoalText.progress(g, 18_400.0))
        assertEquals("2.2 km/day to go", GoalText.pace(g, 18_400.0, 3))
        assertEquals("done!", GoalText.pace(g, 26_000.0, 3))
        assertEquals("3 / 4", GoalText.progress(goal(GoalKind.ACTIVITIES, 4.0), 3.0))
    }

    @Test fun editorRoundTrip() {
        for (locale in listOf(java.util.Locale.US, java.util.Locale.GERMANY, java.util.Locale.forLanguageTag("en-IN"))) {
            for (kind in listOf(GoalKind.DISTANCE, GoalKind.ELEVATION, GoalKind.ACTIVITIES, GoalKind.MOVING_TIME)) {
                for (value in listOf(12.5, 1000.0)) {
                    val shown = GoalText.editorValue(kind, GoalText.fromEditor(kind, value), locale)
                    assertEquals("$locale $kind $value", value, GoalText.parseEditor(shown, locale)!!, 1e-9)
                }
            }
        }
    }

    @Test fun parsesWhatPeopleType() {
        assertEquals(12.5, GoalText.parseEditor("12,5", java.util.Locale.GERMANY)!!, 1e-9)
        assertEquals(1000.0, GoalText.parseEditor("1.000", java.util.Locale.GERMANY)!!, 1e-9)
        assertEquals(1000.0, GoalText.parseEditor("1,000", java.util.Locale.US)!!, 1e-9)
        assertEquals(12.5, GoalText.parseEditor(" 12.5 ", java.util.Locale.US)!!, 1e-9)
        assertEquals(null, GoalText.parseEditor("abc", java.util.Locale.US))
    }
}

class GpxTest {
    private val activity = ActivityEntity(
        guid = "g", sport = "Run", status = ActivityStatus.SAVED, autoPauseEnabled = true, startTimeMs = 1_766_000_000_000,
        notes = "a <b> & c",
    )

    private fun point(lat: Double, alt: Double?) = WaypointEntity(
        activityGuid = "g", systemTimeMs = 1_766_000_000_000, elapsedTimeMs = 0, timerTimeMs = 0, latitude = lat, longitude = 72.8,
        altitude = alt, speed = null, distanceM = 0.0, horizontalAccuracy = null, verticalAccuracy = null, classification = "ACCEPT", isFiltered = false,
    )

    @Test fun writesEscapedTrack() {
        val gpx = Gpx.write(activity, listOf(point(19.0, 12.34), point(19.001, null)), "Tom & Jerry's \"run\"")
        assertTrue(gpx.contains("<name>Tom &amp; Jerry's &quot;run&quot;</name>"))
        assertTrue(gpx.contains("<desc>a &lt;b&gt; &amp; c</desc>"))
        assertTrue(gpx.contains("""<trkpt lat="19.0" lon="72.8"><ele>12.3</ele><time>"""))
        assertTrue(gpx.contains("""<trkpt lat="19.001" lon="72.8"><time>"""))
        assertEquals(2, Regex("<trkpt").findAll(gpx).count())
    }

    @Test fun fileNames() {
        val utc = java.time.ZoneOffset.UTC
        assertEquals("2025-12-17-morning-run.gpx", Gpx.fileName("Morning run!", 1_766_000_000_000, utc))
        assertEquals("2025-12-17-activity.gpx", Gpx.fileName("🏃", 1_766_000_000_000, utc))
        // 01:03 on the 18th in India is still the 17th in UTC: the file uses the local date.
        assertEquals("2025-12-18-run.gpx", Gpx.fileName("run", 1_766_000_000_000, java.time.ZoneId.of("Asia/Kolkata")))
    }
}
