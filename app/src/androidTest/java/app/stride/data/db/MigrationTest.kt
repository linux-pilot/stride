package app.stride.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Upgrading the database must keep every saved activity and its track. Builds a version 1
 * database from the exported schema, then lets Room open it: Room upgrades it and refuses to
 * open if the result doesn't match the current schema.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val dbName = "migration-test.db"

    @Before fun clean() {
        context.deleteDatabase(dbName)
    }

    @After fun cleanUp() {
        context.deleteDatabase(dbName)
    }

    @Test fun version1To2KeepsActivitiesAndTracks() {
        createVersion1()
        val db = Room.databaseBuilder(context, StrideDatabase::class.java, dbName).build()
        try {
            runBlocking {
                val run = db.activities().get("a1")!!
                assertEquals("old run", run.title)
                assertEquals(1500.0, run.distanceM, 0.0)
                assertNull(run.best1kMs)
                assertFalse(run.effortsComputed) // so the app works out best efforts on next start
                assertEquals(1, db.activities().acceptedWaypoints("a1").size)
                assertNull(db.profile().get())
            }
        } finally {
            db.close()
        }
    }

    private fun createVersion1() {
        val json = instrumentation.context.assets.open("${StrideDatabase::class.java.name}/1.json").bufferedReader().readText()
        val schema = JSONObject(json).getJSONObject("database")
        val db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(dbName).apply { parentFile?.mkdirs() }, null)
        db.use {
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                it.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) it.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) it.execSQL(setup.getString(i))
            it.execSQL(
                """INSERT INTO activities (guid, sport, status, autoPauseEnabled, startTimeMs, endTimeMs, distanceM, timerTimeMs,
                   elapsedTimeMs, elevationGainM, title, notes, effort, startBatteryPct, endBatteryPct, deviceModel)
                   VALUES ('a1', 'Run', 'SAVED', 1, 1766000000000, 1766000600000, 1500.0, 540000, 600000, 12.0, 'old run', NULL, 1, 90, 85, 'Pixel')""",
            )
            it.execSQL(
                """INSERT INTO waypoints (activityGuid, systemTimeMs, elapsedTimeMs, timerTimeMs, latitude, longitude, altitude, speed,
                   distanceM, horizontalAccuracy, verticalAccuracy, classification, isFiltered)
                   VALUES ('a1', 1766000000000, 0, 0, 19.076, 72.8777, 10.0, 3.0, 0.0, 5.0, NULL, 'ACCEPT', 0)""",
            )
            it.version = 1
        }
    }
}
