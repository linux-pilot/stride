package app.stride.data

import app.stride.data.db.ActivityEntity
import app.stride.data.db.WaypointEntity
import java.time.Instant
import java.time.ZoneId

/** Writes an activity's accepted track as GPX 1.1, readable by most fitness and mapping tools. */
object Gpx {
    fun write(activity: ActivityEntity, points: List<WaypointEntity>, title: String): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<gpx version="1.1" creator="Stride" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
        append("  <metadata><time>").append(Instant.ofEpochMilli(activity.startTimeMs)).append("</time></metadata>\n")
        append("  <trk>\n")
        append("    <name>").append(escape(title)).append("</name>\n")
        append("    <type>").append(escape(activity.sport.lowercase())).append("</type>\n")
        activity.notes?.let { append("    <desc>").append(escape(it)).append("</desc>\n") }
        append("    <trkseg>\n")
        points.forEach { p ->
            append("      <trkpt lat=\"").append(p.latitude).append("\" lon=\"").append(p.longitude).append("\">")
            p.altitude?.let { append("<ele>").append("%.1f".format(java.util.Locale.ROOT, it)).append("</ele>") }
            append("<time>").append(Instant.ofEpochMilli(p.systemTimeMs)).append("</time></trkpt>\n")
        }
        append("    </trkseg>\n  </trk>\n</gpx>\n")
    }

    /** A safe file name from a title. */
    fun fileName(title: String, startTimeMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(startTimeMs).atZone(zone).toLocalDate()
        val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).ifEmpty { "activity" }
        return "$date-$slug.gpx"
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
