package app.stride.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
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
}
