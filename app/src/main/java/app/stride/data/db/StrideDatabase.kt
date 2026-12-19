package app.stride.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ActivityEntity::class, WaypointEntity::class, PauseEventEntity::class, LapEventEntity::class,
        GoalEntity::class, ProfileEntity::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class StrideDatabase : RoomDatabase() {
    abstract fun activities(): ActivityDao
    abstract fun goals(): GoalDao
    abstract fun profile(): ProfileDao

    companion object {
        fun create(context: Context): StrideDatabase =
            Room.databaseBuilder(context, StrideDatabase::class.java, "stride.db").build()
    }
}
