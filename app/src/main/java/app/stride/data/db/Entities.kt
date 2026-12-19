package app.stride.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Lifecycle of a recorded activity row. */
object ActivityStatus {
    /** Being recorded (running or paused). Recovered as paused after a crash. */
    const val RECORDING = "RECORDING"

    /** Finished, waiting for the save form. */
    const val FINISHED = "FINISHED"

    /** Saved by the user. */
    const val SAVED = "SAVED"
}

/**
 * One activity. The GUID is generated on the device. Totals are written as the recording runs,
 * so a crash loses at most the last few seconds.
 */
@Entity(tableName = "activities", indices = [Index("status"), Index("startTimeMs")])
data class ActivityEntity(
    @PrimaryKey val guid: String,
    val sport: String,
    val status: String,
    val autoPauseEnabled: Boolean,
    /** Wall clock (epoch ms) at start. */
    val startTimeMs: Long,
    val endTimeMs: Long? = null,
    val distanceM: Double = 0.0,
    /** Moving time: elapsed minus every paused interval. */
    val timerTimeMs: Long = 0,
    val elapsedTimeMs: Long = 0,
    val elevationGainM: Double = 0.0,
    val title: String? = null,
    val notes: String? = null,
    /** Index into the save screen's effort scale, null when not set. */
    val effort: Int? = null,
    val startBatteryPct: Int? = null,
    val endBatteryPct: Int? = null,
    val deviceModel: String = "",
)

/**
 * Every location fix, written as soon as it arrives. Rejected fixes are kept with
 * [isFiltered] = true and the reason in [classification], so the raw track can be reprocessed.
 */
@Entity(
    tableName = "waypoints",
    indices = [Index("activityGuid")],
    foreignKeys = [ForeignKey(ActivityEntity::class, ["guid"], ["activityGuid"], onDelete = ForeignKey.CASCADE)],
)
data class WaypointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityGuid: String,
    /** Wall clock, epoch ms. */
    val systemTimeMs: Long,
    /** Monotonic time since the activity started. */
    val elapsedTimeMs: Long,
    /** Moving time at this fix. */
    val timerTimeMs: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    val speed: Float?,
    /** Cumulative accepted distance at this fix, metres. */
    val distanceM: Double,
    val horizontalAccuracy: Float?,
    val verticalAccuracy: Float?,
    val classification: String,
    val isFiltered: Boolean,
)

object PauseType {
    const val MANUAL_PAUSE = "MANUAL_PAUSE"
    const val MANUAL_RESUME = "MANUAL_RESUME"
    const val AUTO_PAUSE = "AUTO_PAUSE"
    const val AUTO_RESUME = "AUTO_RESUME"
}

/** Pause and resume events, stored individually so moving time can be rebuilt later. */
@Entity(
    tableName = "pause_events",
    indices = [Index("activityGuid")],
    foreignKeys = [ForeignKey(ActivityEntity::class, ["guid"], ["activityGuid"], onDelete = ForeignKey.CASCADE)],
)
data class PauseEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityGuid: String,
    val type: String,
    val systemTimeMs: Long,
    val elapsedTimeMs: Long,
)

/** Manual laps from the Lap button. */
@Entity(
    tableName = "lap_events",
    indices = [Index("activityGuid")],
    foreignKeys = [ForeignKey(ActivityEntity::class, ["guid"], ["activityGuid"], onDelete = ForeignKey.CASCADE)],
)
data class LapEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityGuid: String,
    val lapNumber: Int,
    val timerTimeMs: Long,
    val elapsedTimeMs: Long,
    val distanceM: Double,
)
