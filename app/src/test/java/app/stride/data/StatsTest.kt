package app.stride.data

import app.stride.data.db.GoalEntity
import app.stride.data.db.GoalKind
import app.stride.data.db.GoalPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class StatsTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    /** Friday 18 Dec 2026, 10:00. The week started Monday 14 Dec. */
    private val now = ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, zone)

    private var n = 0
    private fun act(date: LocalDate, km: Double, sport: String = "Run", minutes: Long = (km * 6).toLong(), climb: Double = 0.0, best5k: Long? = null) =
        ActivityFacts("g${n++}", sport, date.atTime(7, 0).atZone(zone).toInstant().toEpochMilli(), km * 1000, minutes * 60_000, climb, best5kMs = best5k)

    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)

    @Test fun weekTotalsBarsAndComparison() {
        val list = listOf(act(d(14), 5.0), act(d(16), 4.0), act(d(18), 3.0), act(d(7), 6.0), act(d(9), 4.0), act(d(13), 9.0))
        val week = Stats.period(list, Period.WEEK, now)
        assertEquals(12.0, week.distanceKm, 0.001)
        assertEquals(3, week.activities)
        assertEquals(3, week.activeDays)
        assertEquals(5, week.daysSoFar)
        assertEquals(listOf(5.0, 0.0, 4.0, 0.0, 3.0, 0.0, 0.0), week.bars.map { it.km })
        assertTrue(week.bars[4].current)
        // Previous week Mon 7 - Fri 11 had 10 km (Sun 13 is outside the same stretch).
        assertEquals(0.2, week.change!!, 0.001)
        assertEquals(360.0, week.runPaceSecPerKm!!, 0.5)
    }

    @Test fun monthAndYearBars() {
        val list = listOf(act(d(2), 5.0), act(d(18), 3.0), act(d(5, 3), 10.0))
        val month = Stats.period(list, Period.MONTH, now)
        assertEquals(5, month.bars.size)
        assertEquals("now", month.bars[2].label)
        assertEquals(8.0, month.distanceKm, 0.001)
        val year = Stats.period(list, Period.YEAR, now)
        assertEquals(12, year.bars.size)
        assertEquals(10.0, year.bars[2].km, 0.001)
        assertEquals(18.0, year.distanceKm, 0.001)
        assertNull(year.change)
    }

    @Test fun streaks() {
        val days = setOf(d(10), d(11), d(12), d(15), d(16), d(17))
        assertEquals(3, Stats.currentStreak(days, d(18))) // today not done yet: counts up to yesterday
        assertEquals(0, Stats.currentStreak(days, d(19)))
        assertEquals(3, Stats.longestStreak(days))
    }

    @Test fun goalProgressRespectsSportAndPeriod() {
        val list = listOf(act(d(14), 5.0), act(d(15), 20.0, sport = "Ride"), act(d(1), 8.0))
        val weekly = GoalEntity(kind = GoalKind.DISTANCE, period = GoalPeriod.WEEK, sport = "Run", target = 20_000.0, createdAtMs = 0)
        val p = Stats.goalProgress(weekly, list, now)
        assertEquals(5_000.0, p.current, 0.001)
        assertEquals(0.25f, p.fraction, 0.001f)
        assertEquals(3, p.daysLeft) // Fri, Sat, Sun
        val count = Stats.goalProgress(weekly.copy(kind = GoalKind.ACTIVITIES, period = GoalPeriod.MONTH, sport = null, target = 4.0), list, now)
        assertEquals(3.0, count.current, 0.001)
    }

    @Test fun recordsAndHolders() {
        val fast = act(d(3), 5.0, best5k = 1_500_000)
        val slow = act(d(4), 5.0, best5k = 1_700_000)
        val ride = act(d(5), 40.0, sport = "Ride", climb = 300.0)
        val o = Stats.overview(listOf(fast, slow, ride), emptyList(), now)
        assertEquals(1_500_000L, o.best5kMs)
        assertEquals(40_000.0, o.longestRideM!!, 0.1)
        assertEquals(300.0, o.biggestClimbM!!, 0.1)
        assertTrue(fast.guid in o.recordHolders && ride.guid in o.recordHolders)
        assertEquals(listOf("Ride", "Run"), o.sportMixThisYear.map { it.sport })
    }

    @Test fun emptyHistoryIsAllZeros() {
        val o = Stats.overview(emptyList(), emptyList(), now)
        assertEquals(0.0, o.lifetimeKm, 0.0)
        assertEquals(0, o.currentStreakDays)
        assertNull(o.best1kMs)
        assertTrue(o.paceTrend.all { it == null })
    }
}

class BestEffortTest {
    @Test fun findsFastestWindowWithInterpolation() {
        // 0-1000 m in 400 s, then 1000-2000 m in 300 s.
        val track = listOf(0.0 to 0L, 500.0 to 200_000L, 1000.0 to 400_000L, 1500.0 to 550_000L, 2000.0 to 700_000L)
        assertEquals(300_000L, bestEffortMs(track, 1000.0))
        assertNull(bestEffortMs(track, 5000.0))
    }

    @Test fun windowCanStartMidSegment() {
        val track = listOf(0.0 to 0L, 1000.0 to 600_000L, 1100.0 to 610_000L, 2100.0 to 700_000L)
        // Best 1 km: 1100 -> 2100 in 90 s.
        assertEquals(90_000L, bestEffortMs(track, 1000.0))
    }
}
