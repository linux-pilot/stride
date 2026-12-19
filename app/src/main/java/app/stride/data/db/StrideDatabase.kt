package app.stride.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ActivityEntity::class, WaypointEntity::class, PauseEventEntity::class, LapEventEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class StrideDatabase : RoomDatabase() {
    abstract fun activities(): ActivityDao

    companion object {
        fun create(context: Context): StrideDatabase =
            Room.databaseBuilder(context, StrideDatabase::class.java, "stride.db").build()
    }
}
