package app.stride.data

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

// Placeholder content so every screen renders before the recorder and Room exist.
// Stride is a single-person app: every activity, goal and stat here is the owner's own.
// Replace each list with a repository Flow as those land.

data class Profile(val name: String, val initials: String, val city: String, val since: String)

data class Activity(
    val id: String,
    val ago: String,
    val sport: String,
    val title: String,
    val distance: String,
    val pace: String,
    val time: String,
    /** Short personal highlight, e.g. "PR 1 km" — null when nothing stood out. */
    val highlight: String?,
    /** Route as points in a 0..1 box, drawn by MapSketch. */
    val route: List<Offset>,
)

data class Split(val km: Int, val pace: String, val fraction: Float)

data class Goal(val title: String, val progress: String, val fraction: Float, val tint: Color, val iconTint: Color, val ink: Color)

/** Totals and a bar chart for one Week / Month / Year view on the You screen. */
data class PeriodStats(
    val label: String,
    val distanceKm: Float,
    val change: String,
    val changeUp: Boolean,
    val bars: List<Pair<String, Float>>,
    val activities: Int,
    val movingTime: String,
    val elevation: String,
    val avgPace: String,
    val activeDays: String,
)

data class SportShare(val sport: String, val km: Float, val color: Color)

object SampleData {
    val me = Profile("Aanya Sharma", "AS", "Mumbai", "since Mar 2024")

    val sampleRoute = listOf(
        Offset(0.19f, 0.79f), Offset(0.30f, 0.45f), Offset(0.48f, 0.42f),
        Offset(0.60f, 0.62f), Offset(0.75f, 0.70f), Offset(0.82f, 0.38f),
    )

    /** Your own recent activities, newest first. */
    val recent = listOf(
        Activity(
            id = "a1", ago = "Today, 6:42 AM", sport = "Run", title = "morning run, felt unreal",
            distance = "5.24 km", pace = "6:10 /km", time = "32:18", highlight = "2 PRs",
            route = sampleRoute,
        ),
        Activity(
            id = "a2", ago = "Tue, 7:05 PM", sport = "Ride", title = "hill reps hit different",
            distance = "32.4 km", pace = "24.1 km/h", time = "1:20:41", highlight = null,
            route = listOf(Offset(0.1f, 0.6f), Offset(0.3f, 0.3f), Offset(0.55f, 0.5f), Offset(0.7f, 0.2f), Offset(0.9f, 0.4f)),
        ),
        Activity(
            id = "a3", ago = "Mon, 6:30 AM", sport = "Run", title = "easy recovery loop",
            distance = "4.10 km", pace = "6:48 /km", time = "27:52", highlight = null,
            route = listOf(Offset(0.31f, 0.70f), Offset(0.45f, 0.60f), Offset(0.60f, 0.63f), Offset(0.85f, 0.56f), Offset(0.70f, 0.48f), Offset(0.31f, 0.70f)),
        ),
    )

    val weekDays = listOf("M", "T", "W", "T", "F", "S", "S")
    val weekActive = listOf(true, true, false, true, false, false, false)
    const val TODAY_INDEX = 4

    val splits = listOf(
        Split(1, "6:41", 0.62f), Split(2, "6:20", 0.70f), Split(3, "6:12", 0.74f),
        Split(4, "5:58", 0.80f), Split(5, "5:08", 0.94f),
    )

    /** Main goal shown big on the Goals screen. */
    val mainGoal = Goal("december 100k", "68 / 100 km", 0.68f, Color.Unspecified, Color.Unspecified, Color.Unspecified)

    val goals = listOf(
        Goal("climb 2,000 m", "1,240 / 2,000 m", 0.62f, Color(0xFFE3DCFF), Color(0xFF4B2FD1), Color(0xFF3E3850)),
        Goal("run 4× a week", "3 / 4 this week", 0.75f, Color(0xFFFFE1C2), Color(0xFF8A4B0F), Color(0xFF5A3410)),
        Goal("sub-27 5k", "best 27:50", 0.4f, Color(0xFFDDF3E3), Color(0xFF145C32), Color(0xFF145C32)),
        Goal("1,000 km in 2026", "912 / 1,000 km", 0.91f, Color(0xFFCDEFFF), Color(0xFF064A66), Color(0xFF064A66)),
    )

    /** Week / Month / Year views for the You screen, same order as its segmented control. */
    val periods = listOf(
        PeriodStats(
            label = "This week", distanceKm = 18.4f, change = "12% vs last wk", changeUp = true,
            bars = listOf("M" to 5.2f, "T" to 4.1f, "W" to 0f, "T" to 9.1f, "F" to 0f, "S" to 0f, "S" to 0f),
            activities = 3, movingTime = "2h 08m", elevation = "112 m", avgPace = "6:22", activeDays = "3 / 7",
        ),
        PeriodStats(
            label = "December", distanceKm = 68.2f, change = "22% vs Nov", changeUp = true,
            bars = listOf("wk 1" to 12.4f, "wk 2" to 17.6f, "wk 3" to 14.9f, "now" to 23.3f),
            activities = 13, movingTime = "7h 04m", elevation = "486 m", avgPace = "6:14", activeDays = "13 / 19",
        ),
        PeriodStats(
            label = "2026", distanceKm = 912f, change = "8% vs 2025", changeUp = true,
            bars = listOf(
                "J" to 58f, "F" to 64f, "M" to 81f, "A" to 77f, "M" to 92f, "J" to 70f,
                "J" to 66f, "A" to 88f, "S" to 95f, "O" to 101f, "N" to 52f, "D" to 68f,
            ),
            activities = 164, movingTime = "96h 40m", elevation = "6,210 m", avgPace = "6:19", activeDays = "158 / 353",
        ),
    )

    val sportMix = listOf(
        SportShare("Run", 612f, Color(0xFF4B2FD1)),
        SportShare("Ride", 248f, Color(0xFFB9ABFF)),
        SportShare("Walk", 52f, Color(0xFFE3DCFF)),
    )

    /** Your personal records. */
    val bestEfforts = listOf("1 km" to "4:41", "5 km" to "27:50", "10 km" to "59:12")
    val records = listOf(
        "Longest run" to "21.1 km",
        "Longest ride" to "64.8 km",
        "Biggest climb" to "412 m",
        "Longest streak" to "19 days",
    )

    /** Last 8 weeks of average run pace in seconds per km, oldest first (lower is faster). */
    val paceTrend = listOf(412, 405, 401, 398, 392, 388, 384, 374)

    const val LIFETIME_KM = "1,248 km"
}
