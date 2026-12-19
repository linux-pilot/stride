package app.stride.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Insert
    suspend fun insert(activity: ActivityEntity)

    @Update
    suspend fun update(activity: ActivityEntity)

    @Query("SELECT * FROM activities WHERE guid = :guid")
    suspend fun get(guid: String): ActivityEntity?

    @Query("SELECT * FROM activities WHERE guid = :guid")
    fun observe(guid: String): Flow<ActivityEntity?>

    /** The recording that was in progress or waiting to be saved when the app last stopped. */
    @Query("SELECT * FROM activities WHERE status IN ('RECORDING', 'FINISHED') ORDER BY startTimeMs DESC LIMIT 1")
    suspend fun unfinished(): ActivityEntity?

    @Query("SELECT * FROM activities WHERE status = 'SAVED' ORDER BY startTimeMs DESC")
    fun observeSaved(): Flow<List<ActivityEntity>>

    @Query("DELETE FROM activities WHERE guid = :guid")
    suspend fun delete(guid: String)

    @Insert
    suspend fun insertWaypoint(waypoint: WaypointEntity): Long

    @Query("SELECT * FROM waypoints WHERE activityGuid = :guid AND isFiltered = 0 ORDER BY elapsedTimeMs, id")
    suspend fun acceptedWaypoints(guid: String): List<WaypointEntity>

    @Query("SELECT COUNT(*) FROM waypoints WHERE activityGuid = :guid")
    suspend fun waypointCount(guid: String): Int

    @Insert
    suspend fun insertPause(event: PauseEventEntity)

    @Query("SELECT * FROM pause_events WHERE activityGuid = :guid ORDER BY elapsedTimeMs, id")
    suspend fun pauseEvents(guid: String): List<PauseEventEntity>

    @Insert
    suspend fun insertLap(lap: LapEventEntity)

    @Query("SELECT * FROM lap_events WHERE activityGuid = :guid ORDER BY lapNumber")
    suspend fun laps(guid: String): List<LapEventEntity>

    @Query("SELECT * FROM activities WHERE status = 'SAVED' AND effortsComputed = 0")
    suspend fun savedWithoutEfforts(): List<ActivityEntity>

    /**
     * Rough tracks of the [activities] most recent saved activities, every [step]th stored fix,
     * for drawing many routes at once without loading every point.
     */
    @Query(
        """
        SELECT w.activityGuid, w.latitude, w.longitude FROM waypoints w
        JOIN (SELECT guid FROM activities WHERE status = 'SAVED' ORDER BY startTimeMs DESC LIMIT :activities) a ON a.guid = w.activityGuid
        WHERE w.isFiltered = 0 AND w.id % :step = 0
        ORDER BY w.activityGuid, w.elapsedTimeMs, w.id
        """,
    )
    suspend fun recentRoughTracks(activities: Int, step: Int): List<TrackPoint>

    /** One activity's track, every [step]th stored fix, for thumbnails. */
    @Query("SELECT activityGuid, latitude, longitude FROM waypoints WHERE activityGuid = :guid AND isFiltered = 0 AND id % :step = 0 ORDER BY elapsedTimeMs, id")
    suspend fun roughTrack(guid: String, step: Int): List<TrackPoint>
}

/** Slim waypoint projection for drawing many tracks at once. */
data class TrackPoint(val activityGuid: String, val latitude: Double, val longitude: Double)

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY featured DESC, createdAtMs")
    fun observeAll(): Flow<List<GoalEntity>>

    @Upsert
    suspend fun upsert(goal: GoalEntity): Long

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE goals SET featured = (id = :id)")
    suspend fun feature(id: Long)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity)
}
