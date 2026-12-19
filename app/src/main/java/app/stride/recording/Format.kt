package app.stride.recording

/** Labels for the save screen's "How hard was it?" scale, by stored index. */
val EFFORT_LABELS = listOf("chill", "steady", "spicy", "all out")

/** Display formatting shared by the recording screens and the notification. */
object Format {
    fun km(meters: Double): String = "%.2f".format(meters / 1000.0)

    /** 1:02:03 or 02:03. */
    fun clock(ms: Long): String {
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    /** "7h 04m" or "42m". */
    fun hoursMinutes(ms: Long): String {
        val minutes = ms / 60_000
        return if (minutes >= 60) "%dh %02dm".format(minutes / 60, minutes % 60) else "${minutes}m"
    }

    /** Kilometres with one decimal, or none once it's 100 or more: "8.4", "912". */
    fun kmShort(km: Double): String = if (km >= 100) "%,.0f".format(km) else "%.1f".format(km)

    /** A best-effort or split time: "4:41", "27:50", "1:02:10". */
    fun effort(ms: Long?): String = if (ms == null) "–" else clock(ms).trimStart('0').let { if (it.startsWith(":")) "0$it" else it }

    /** Pace like 6:10, or "–:––" when there is none. */
    fun pace(secPerKm: Double?): String {
        if (secPerKm == null || secPerKm.isNaN() || secPerKm > 99 * 60) return "–:––"
        val total = secPerKm.toLong()
        return "%d:%02d".format(total / 60, total % 60)
    }
}

/** Friendly dates and default titles. */
object Dates {
    private val time = java.time.format.DateTimeFormatter.ofPattern("h:mm a")
    private val weekday = java.time.format.DateTimeFormatter.ofPattern("EEE")
    private val dayMonth = java.time.format.DateTimeFormatter.ofPattern("d MMM")

    /** "Today, 6:42 AM", "Yesterday, 7:05 PM", "Tue, 7:05 PM" or "12 Dec, 7:05 PM". */
    fun label(epochMs: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
        val at = java.time.Instant.ofEpochMilli(epochMs).atZone(zone)
        val days = java.time.temporal.ChronoUnit.DAYS.between(at.toLocalDate(), java.time.LocalDate.now(zone))
        val day = when {
            days == 0L -> "Today"
            days == 1L -> "Yesterday"
            days in 2..6 -> at.format(weekday)
            else -> at.format(dayMonth)
        }
        return "$day, ${at.format(time)}"
    }

    /** "morning run", "evening ride", ... */
    fun defaultTitle(epochMs: Long, sport: String): String {
        val hour = java.time.Instant.ofEpochMilli(epochMs).atZone(java.time.ZoneId.systemDefault()).hour
        val part = when (hour) {
            in 5..11 -> "morning"
            in 12..16 -> "afternoon"
            in 17..21 -> "evening"
            else -> "night"
        }
        return "$part ${sport.lowercase()}"
    }
}
