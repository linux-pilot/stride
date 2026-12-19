package app.stride.data

import app.stride.data.db.GoalEntity
import app.stride.data.db.GoalKind
import app.stride.data.db.GoalPeriod
import app.stride.recording.Format
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Words and numbers for showing a goal. Targets are stored in metres / count / ms. */
object GoalText {
    private val verbs = mapOf("Run" to "run", "Ride" to "ride", "Walk" to "walk", "Hike" to "hike")
    private val plurals = mapOf("Run" to "runs", "Ride" to "rides", "Walk" to "walks", "Hike" to "hikes")
    private val gerunds = mapOf("Run" to "running", "Ride" to "riding", "Walk" to "walking", "Hike" to "hiking")

    fun title(goal: GoalEntity): String {
        val per = when (goal.period) {
            GoalPeriod.WEEK -> "a week"
            GoalPeriod.MONTH -> "a month"
            else -> "this year"
        }
        val amount = amount(goal.kind, goal.target)
        return when (goal.kind) {
            GoalKind.DISTANCE -> "${verbs[goal.sport] ?: "move"} $amount $per"
            GoalKind.ELEVATION -> "climb $amount $per"
            GoalKind.ACTIVITIES -> "${formatNumber(goal.target)} ${plurals[goal.sport] ?: "activities"} $per"
            else -> "$amount of ${gerunds[goal.sport] ?: "moving"} $per"
        }
    }

    /** "18.4 / 25 km", "3 / 4", "3h 20m / 5h 00m". */
    fun progress(goal: GoalEntity, current: Double): String = when (goal.kind) {
        GoalKind.DISTANCE -> "${Format.kmShort(current / 1000)} / ${amount(goal.kind, goal.target)}"
        GoalKind.ELEVATION -> "%,.0f / %s".format(current, amount(goal.kind, goal.target))
        GoalKind.ACTIVITIES -> "${current.toInt()} / ${goal.target.toInt()}"
        else -> "${Format.hoursMinutes(current.toLong())} / ${amount(goal.kind, goal.target)}"
    }

    /** What's left per remaining day, e.g. "2.7 km/day to go"; null when done or not meaningful. */
    fun pace(goal: GoalEntity, current: Double, daysLeft: Int): String? {
        val left = goal.target - current
        if (left <= 0) return "done!"
        if (daysLeft <= 0) return null
        return when (goal.kind) {
            GoalKind.DISTANCE -> "${"%.1f".format(left / 1000 / daysLeft)} km/day to go"
            GoalKind.ELEVATION -> "${"%,.0f".format(left / daysLeft)} m/day to go"
            GoalKind.ACTIVITIES -> "${left.toInt()} to go"
            else -> "${Format.hoursMinutes((left / daysLeft).toLong())}/day to go"
        }
    }

    fun amount(kind: String, target: Double): String = when (kind) {
        GoalKind.DISTANCE -> "${Format.kmShort(target / 1000).removeSuffix(".0")} km"
        GoalKind.ELEVATION -> "%,.0f m".format(target)
        GoalKind.ACTIVITIES -> formatNumber(target)
        else -> {
            val hours = target / 3_600_000
            if (hours == Math.floor(hours)) "${hours.toInt()} h" else "%.1f h".format(hours)
        }
    }

    /** The number the editor shows for a stored target, in the editor's unit: no grouping, local decimal mark. */
    fun editorValue(kind: String, target: Double, locale: Locale = Locale.getDefault()): String {
        val v = when (kind) {
            GoalKind.DISTANCE -> target / 1000
            GoalKind.MOVING_TIME -> target / 3_600_000
            else -> target
        }
        return if (v == Math.floor(v)) v.toLong().toString() else String.format(locale, "%.1f", v)
    }

    /** Reads what was typed in the editor the way this phone writes numbers ("12,5" in Germany, "1,000" in the US). */
    fun parseEditor(text: String, locale: Locale = Locale.getDefault()): Double? {
        val symbols = DecimalFormatSymbols.getInstance(locale)
        return text.trim()
            .replace(symbols.groupingSeparator.toString(), "")
            .replace(symbols.decimalSeparator, '.')
            .toDoubleOrNull()
    }

    /** Editor value (km, m, count or hours) back to the stored unit. */
    fun fromEditor(kind: String, value: Double): Double = when (kind) {
        GoalKind.DISTANCE -> value * 1000
        GoalKind.MOVING_TIME -> value * 3_600_000
        else -> value
    }

    fun unit(kind: String) = when (kind) {
        GoalKind.DISTANCE -> "km"
        GoalKind.ELEVATION -> "m"
        GoalKind.ACTIVITIES -> "activities"
        else -> "hours"
    }

    private fun formatNumber(v: Double) = if (v == Math.floor(v)) "%,d".format(v.toLong()) else "%.1f".format(v)
}
