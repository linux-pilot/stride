package app.stride

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import app.stride.data.StrideRepository
import app.stride.data.db.StrideDatabase
import app.stride.recording.DeviceInfo
import app.stride.recording.Recorder
import app.stride.recording.RecorderClock
import app.stride.recording.RecordingService
import app.stride.recording.RecordingStatus
import app.stride.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the app-wide singletons: the database and the recording engine. */
class StrideApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: StrideDatabase by lazy { StrideDatabase.create(this) }

    val repository: StrideRepository by lazy { StrideRepository(database, appScope) }

    val recorder: Recorder by lazy {
        Recorder(database.activities(), appScope, SystemClockSource, AndroidDeviceInfo(this))
    }

    val updater: Updater by lazy {
        Updater(this, appScope) { recorder.state.value.status != RecordingStatus.IDLE }
    }

    override fun onCreate() {
        super.onCreate()
        recorder // start crash recovery right away
        repository
        appScope.launch {
            val state = recorder.awaitReady()
            // Killed mid-recording and brought back without the UI (e.g. a service restart):
            // the recording is saved but paused, so say so.
            if (recorder.interrupted && state.isActive && !inForeground()) RecordingService.notifyInterrupted(this@StrideApplication, state)
        }
    }

    private fun inForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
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
