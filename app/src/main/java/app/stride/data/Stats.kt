package app.stride.data

import app.stride.data.db.ActivityEntity
import app.stride.data.db.GoalEntity
import app.stride.data.db.GoalKind
import app.stride.data.db.GoalPeriod
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** The numbers stats need from one saved activity. */
data class ActivityFacts(
    val guid: String,
    val sport: String,
    val startTimeMs: Long,
    val distanceM: Double,
    val timerTimeMs: Long,
    val elevationGainM: Double,
    val best1kMs: Long? = null,
    val best5kMs: Long? = null,
    val best10kMs: Long? = null,
)

fun ActivityEntity.facts() = ActivityFacts(guid, sport, startTimeMs, distanceM, timerTimeMs, elevationGainM, best1kMs, best5kMs, best10kMs)

enum class Period { WEEK, MONTH, YEAR }

data class Bar(val label: String, val km: Double, val current: Boolean)

data class PeriodSummary(
    val label: String,
    val distanceKm: Double,
    /** Change vs the same stretch of the previous period, e.g. +0.22; null when there's nothing to compare. */
    val change: Double?,
    val previousLabel: String,
    val bars: List<Bar>,
    val activities: Int,
    val movingTimeMs: Long,
    val elevationM: Double,
    /** Average running pace, s/km; null without runs. */
    val runPaceSecPerKm: Double?,
    val activeDays: Int,
    val daysSoFar: Int,
)

data class WeekStrip(val days: List<Boolean>, val todayIndex: Int, val distanceKm: Double)

data class SportTotal(val sport: String, val km: Double)

data class GoalProgress(
    val goal: GoalEntity,
    val current: Double,
    val fraction: Float,
    val daysLeft: Int,
)

/** Everything the Home, You and Goals screens show, computed from saved activities. */
data class Overview(
    val periods: Map<Period, PeriodSummary>,
    val week: WeekStrip,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val lifetimeKm: Double,
    val totalActivities: Int,
    val sportMixThisYear: List<SportTotal>,
    /** Average run pace per week, oldest first, last 8 weeks; null for weeks without runs. */
    val paceTrend: List<Double?>,
    val best1kMs: Long?,
    val best5kMs: Long?,
    val best10kMs: Long?,
    val longestRunM: Double?,
    val longestRideM: Double?,
    val biggestClimbM: Double?,
    /** Activities that currently hold a best effort or a record, for "PR" badges. */
    val recordHolders: Set<String>,
    val goals: List<GoalProgress>,
)

object Stats {
    private const val RUN = "Run"

    fun overview(activities: List<ActivityFacts>, goals: List<GoalEntity>, now: ZonedDateTime): Overview {
        val zone = now.zone
        val today = now.toLocalDate()
        val days = activities.groupBy { it.date(zone) }
        val runs = activities.filter { it.sport == RUN }
        val yearStart = today.withDayOfYear(1)

        val best1k = runs.minOfOrNullBy { it.best1kMs }
        val best5k = runs.minOfOrNullBy { it.best5kMs }
        val best10k = runs.minOfOrNullBy { it.best10kMs }
        val longestRun = runs.maxByOrNull { it.distanceM }
        val longestRide = activities.filter { it.sport == "Ride" }.maxByOrNull { it.distanceM }
        val biggestClimb = activities.filter { it.elevationGainM > 0 }.maxByOrNull { it.elevationGainM }
        val holders = buildSet {
            runs.firstOrNull { best1k != null && it.best1kMs == best1k }?.let { add(it.guid) }
            runs.firstOrNull { best5k != null && it.best5kMs == best5k }?.let { add(it.guid) }
            runs.firstOrNull { best10k != null && it.best10kMs == best10k }?.let { add(it.guid) }
            longestRun?.takeIf { it.distanceM > 0 }?.let { add(it.guid) }
            longestRide?.takeIf { it.distanceM > 0 }?.let { add(it.guid) }
            biggestClimb?.let { add(it.guid) }
        }

        return Overview(
            periods = Period.entries.associateWith { period(activities, it, now) },
            week = weekStrip(activities, today, zone),
            currentStreakDays = currentStreak(days.keys, today),
            longestStreakDays = longestStreak(days.keys),
            lifetimeKm = activities.sumOf { it.distanceM } / 1000,
            totalActivities = activities.size,
            sportMixThisYear = activities.filter { !it.date(zone).isBefore(yearStart) }
                .groupBy { it.sport }
                .map { (sport, list) -> SportTotal(sport, list.sumOf { it.distanceM } / 1000) }
                .filter { it.km > 0 }
                .sortedByDescending { it.km },
            paceTrend = paceTrend(runs, today, zone),
            best1kMs = best1k,
            best5kMs = best5k,
            best10kMs = best10k,
            longestRunM = longestRun?.distanceM?.takeIf { it > 0 },
            longestRideM = longestRide?.distanceM?.takeIf { it > 0 },
            biggestClimbM = biggestClimb?.elevationGainM,
            recordHolders = holders,
            goals = goals.map { goalProgress(it, activities, now) },
        )
    }

    fun period(activities: List<ActivityFacts>, period: Period, now: ZonedDateTime): PeriodSummary {
        val zone = now.zone
        val today = now.toLocalDate()
        val start = periodStart(period, today)
        val end = periodEnd(period, start)
        val inPeriod = activities.filter { it.date(zone) in start..today }

        // Compare with the same number of days at the start of the previous period.
        val prevStart = when (period) {
            Period.WEEK -> start.minusWeeks(1)
            Period.MONTH -> start.minusMonths(1)
            Period.YEAR -> start.minusYears(1)
        }
        val elapsedDays = ChronoUnit.DAYS.between(start, today)
        val prevEnd = minOf(prevStart.plusDays(elapsedDays), start.minusDays(1))
        val prevKm = activities.filter { it.date(zone) in prevStart..prevEnd }.sumOf { it.distanceM } / 1000
        val km = inPeriod.sumOf { it.distanceM } / 1000
        val change = if (prevKm > 0.05) (km - prevKm) / prevKm else null

        val bars = when (period) {
            Period.WEEK -> (0..6).map { i ->
                val d = start.plusDays(i.toLong())
                Bar(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), kmOn(activities, zone) { it == d }, d == today)
            }
            Period.MONTH -> {
                val weeks = (end.dayOfMonth + 6) / 7
                (0 until weeks).map { w ->
                    val from = start.plusDays(w * 7L)
                    val to = minOf(from.plusDays(6), end)
                    Bar(if (today in from..to) "now" else "wk ${w + 1}", kmOn(activities, zone) { it in from..to }, today in from..to)
                }
            }
            Period.YEAR -> (1..12).map { m ->
                val from = start.withMonth(m)
                val to = from.with(TemporalAdjusters.lastDayOfMonth())
                Bar(from.month.getDisplayName(TextStyle.NARROW, Locale.getDefault()), kmOn(activities, zone) { it in from..to }, today in from..to)
            }
        }

        val runs = inPeriod.filter { it.sport == RUN }
        val runKm = runs.sumOf { it.distanceM } / 1000
        return PeriodSummary(
            label = when (period) {
                Period.WEEK -> "This week"
                Period.MONTH -> today.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
                Period.YEAR -> today.year.toString()
            },
            distanceKm = km,
            change = change,
            previousLabel = when (period) {
                Period.WEEK -> "last wk"
                Period.MONTH -> prevStart.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                Period.YEAR -> prevStart.year.toString()
            },
            bars = bars,
            activities = inPeriod.size,
            movingTimeMs = inPeriod.sumOf { it.timerTimeMs },
            elevationM = inPeriod.sumOf { it.elevationGainM },
            runPaceSecPerKm = if (runKm >= 0.1) runs.sumOf { it.timerTimeMs } / 1000.0 / runKm else null,
            activeDays = inPeriod.map { it.date(zone) }.distinct().size,
            daysSoFar = (elapsedDays + 1).toInt(),
        )
    }

    fun weekStrip(activities: List<ActivityFacts>, today: LocalDate, zone: ZoneId): WeekStrip {
        val start = periodStart(Period.WEEK, today)
        val active = activities.map { it.date(zone) }.toSet()
        return WeekStrip(
            days = (0..6).map { start.plusDays(it.toLong()) in active },
            todayIndex = ChronoUnit.DAYS.between(start, today).toInt(),
            distanceKm = kmOn(activities, zone) { it in start..today },
        )
    }

    /** Consecutive active days ending today, or yesterday if today has no activity yet. */
    fun currentStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in activeDays) today else today.minusDays(1)
        var count = 0
        while (day in activeDays) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    fun longestStreak(activeDays: Set<LocalDate>): Int {
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in activeDays.sorted()) {
            run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
            best = maxOf(best, run)
            previous = day
        }
        return best
    }

    fun goalProgress(goal: GoalEntity, activities: List<ActivityFacts>, now: ZonedDateTime): GoalProgress {
        val today = now.toLocalDate()
        val period = when (goal.period) {
            GoalPeriod.WEEK -> Period.WEEK
            GoalPeriod.MONTH -> Period.MONTH
            else -> Period.YEAR
        }
        val start = periodStart(period, today)
        val end = periodEnd(period, start)
        val counted = activities.filter { it.date(now.zone) in start..today && (goal.sport == null || it.sport == goal.sport) }
        val current = when (goal.kind) {
            GoalKind.DISTANCE -> counted.sumOf { it.distanceM }
            GoalKind.ELEVATION -> counted.sumOf { it.elevationGainM }
            GoalKind.ACTIVITIES -> counted.size.toDouble()
            else -> counted.sumOf { it.timerTimeMs }.toDouble()
        }
        val fraction = if (goal.target > 0) (current / goal.target).toFloat().coerceIn(0f, 1f) else 0f
        return GoalProgress(goal, current, fraction, ChronoUnit.DAYS.between(today, end).toInt() + 1)
    }

    private fun paceTrend(runs: List<ActivityFacts>, today: LocalDate, zone: ZoneId): List<Double?> {
        val thisWeek = periodStart(Period.WEEK, today)
        return (7 downTo 0).map { back ->
            val from = thisWeek.minusWeeks(back.toLong())
            val to = from.plusDays(6)
            val week = runs.filter { it.date(zone) in from..to }
            val km = week.sumOf { it.distanceM } / 1000
            if (km >= 0.1) week.sumOf { it.timerTimeMs } / 1000.0 / km else null
        }
    }

    fun periodStart(period: Period, day: LocalDate): LocalDate = when (period) {
        Period.WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        Period.MONTH -> day.withDayOfMonth(1)
        Period.YEAR -> day.withDayOfYear(1)
    }

    private fun periodEnd(period: Period, start: LocalDate): LocalDate = when (period) {
        Period.WEEK -> start.plusDays(6)
        Period.MONTH -> start.with(TemporalAdjusters.lastDayOfMonth())
        Period.YEAR -> start.with(TemporalAdjusters.lastDayOfYear())
    }

    private fun kmOn(activities: List<ActivityFacts>, zone: ZoneId, inRange: (LocalDate) -> Boolean) =
        activities.filter { inRange(it.date(zone)) }.sumOf { it.distanceM } / 1000

    private fun ActivityFacts.date(zone: ZoneId): LocalDate = Instant.ofEpochMilli(startTimeMs).atZone(zone).toLocalDate()

    private fun <T> List<T>.minOfOrNullBy(selector: (T) -> Long?): Long? = mapNotNull(selector).minOrNull()
}

/**
 * Fastest time to cover [distanceM] anywhere inside a track, by moving time, interpolating
 * where the window starts. Points are (cumulative distance, moving time), in order.
 */
fun bestEffortMs(points: List<Pair<Double, Long>>, distanceM: Double): Long? {
    if (points.size < 2 || points.last().first - points.first().first < distanceM) return null
    var best = Long.MAX_VALUE
    var startIdx = 0
    for (endIdx in 1 until points.size) {
        val (endD, endT) = points[endIdx]
        // Move the start forward while the window would still cover the distance.
        while (startIdx + 1 < endIdx && endD - points[startIdx + 1].first >= distanceM) startIdx++
        if (endD - points[startIdx].first < distanceM) continue
        // Interpolate the exact start point inside segment [startIdx, startIdx + 1].
        val (d0, t0) = points[startIdx]
        val (d1, t1) = points[startIdx + 1]
        val startD = endD - distanceM
        val f = if (d1 > d0) ((startD - d0) / (d1 - d0)).coerceIn(0.0, 1.0) else 0.0
        val startT = t0 + ((t1 - t0) * f).toLong()
        best = minOf(best, endT - startT)
    }
    return best.takeIf { it != Long.MAX_VALUE }
}
