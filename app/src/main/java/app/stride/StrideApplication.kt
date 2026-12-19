package app.stride

import android.app.Application
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import app.stride.data.db.StrideDatabase
import app.stride.recording.DeviceInfo
import app.stride.recording.Recorder
import app.stride.recording.RecorderClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds the app-wide singletons: the database and the recording engine. */
class StrideApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: StrideDatabase by lazy { StrideDatabase.create(this) }

    val recorder: Recorder by lazy {
        Recorder(database.activities(), appScope, SystemClockSource, AndroidDeviceInfo(this))
    }

    override fun onCreate() {
        super.onCreate()
        recorder // start crash recovery right away
    }
}

val Context.stride: StrideApplication get() = applicationContext as StrideApplication

private object SystemClockSource : RecorderClock {
    override fun elapsedRealtimeMs() = SystemClock.elapsedRealtime()
    override fun wallTimeMs() = System.currentTimeMillis()
}

private class AndroidDeviceInfo(private val context: Context) : DeviceInfo {
    override fun batteryPct(): Int? =
        context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }

    override val model: String = "${Build.MANUFACTURER} ${Build.MODEL}"
}
