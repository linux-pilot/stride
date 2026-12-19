package app.stride.data

import androidx.room.withTransaction
import app.stride.data.db.ActivityEntity
import app.stride.data.db.GoalEntity
import app.stride.data.db.ProfileEntity
import app.stride.data.db.StrideDatabase
import app.stride.data.db.TrackPoint
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Reads and writes everything outside an active recording. One per process. */
class StrideRepository(private val db: StrideDatabase, private val scope: CoroutineScope) {
    private val activities = db.activities()
    private val goals = db.goals()
    private val profiles = db.profile()

    /** Changes at midnight so "today", streaks and periods roll over while the app stays open. */
    private val today: Flow<LocalDate> = flow {
        while (true) {
            emit(LocalDate.now())
            delay(60_000)
        }
    }.distinctUntilChanged()

    val saved: StateFlow<List<ActivityEntity>?> = activities.observeSaved().stateIn(scope, SharingStarted.Eagerly, null)

    val overview: StateFlow<Overview?> = combine(saved.filterNotNull(), goals.observeAll(), today) { list, goalList, _ ->
        Stats.overview(list.map { it.facts() }, goalList, ZonedDateTime.now())
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    /** Null until the database has been read once; then the stored profile (or the defaults). */
    val loadedProfile: StateFlow<ProfileEntity?> = profiles.observe().map { it ?: ProfileEntity() }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val profile: StateFlow<ProfileEntity> = loadedProfile.map { it ?: ProfileEntity() }
        .stateIn(scope, SharingStarted.Eagerly, ProfileEntity())

    init {
        scope.launch { backfillBestEfforts() }
    }

    /** Read-modify-write in one transaction, so two quick changes can't overwrite each other. */
    suspend fun updateProfile(change: (ProfileEntity) -> ProfileEntity) = db.withTransaction {
        profiles.upsert(change(profiles.get() ?: ProfileEntity()))
    }

    suspend fun saveGoal(goal: GoalEntity) {
        val id = goals.upsert(goal)
        if (goal.featured) goals.feature(if (goal.id != 0L) goal.id else id)
    }

    suspend fun deleteGoal(id: Long) = goals.delete(id)

    suspend fun deleteActivity(guid: String) = activities.delete(guid)

    suspend fun activity(guid: String) = activities.get(guid)

    suspend fun track(guid: String) = activities.acceptedWaypoints(guid)

    /** About 300 points of an activity's track, enough for a thumbnail. */
    suspend fun thumbnailTrack(activity: ActivityEntity): List<TrackPoint> =
        activities.roughTrack(activity.guid, step = (activity.elapsedTimeMs / 1000 / 300).toInt().coerceAtLeast(1))

    /** Thinned tracks of recent activities, keyed by activity, for faint background routes. */
    suspend fun roughTracks(): Map<String, List<TrackPoint>> =
        activities.recentRoughTracks(ROUGH_TRACK_ACTIVITIES, ROUGH_TRACK_STEP).groupBy { it.activityGuid }

    /** Works out best efforts for saved runs that don't have them yet (e.g. saved before this existed). */
    private suspend fun backfillBestEfforts() {
        activities.savedWithoutEfforts().forEach { activity ->
            activities.update(withBestEfforts(activity, activities.acceptedWaypoints(activity.guid).map { it.distanceM to it.timerTimeMs }))
        }
    }

    companion object {
        private const val ROUGH_TRACK_ACTIVITIES = 50
        private const val ROUGH_TRACK_STEP = 10 // about one point every 10 s

        /** Fills in the 1 / 5 / 10 km best efforts for a run from its (distance, moving time) track. */
        fun withBestEfforts(activity: ActivityEntity, track: List<Pair<Double, Long>>): ActivityEntity {
            if (activity.sport != "Run") return activity.copy(effortsComputed = true)
            return activity.copy(
                best1kMs = bestEffortMs(track, 1_000.0),
                best5kMs = bestEffortMs(track, 5_000.0),
                best10kMs = bestEffortMs(track, 10_000.0),
                effortsComputed = true,
            )
        }
    }
}
