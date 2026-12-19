package app.stride.recording

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.stride.MainActivity
import app.stride.R
import app.stride.StrideApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the recording alive while the screen is off or the UI is gone.
 * It owns the GPS subscription and a partial wake lock, feeds fixes to [Recorder], and shows a
 * notification with pause/resume. It stops itself once the recording is finished or discarded.
 */
class RecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val recorder by lazy { (application as StrideApplication).recorder }
    private val locationManager by lazy { getSystemService(LocationManager::class.java) }
    private var wakeLock: PowerManager.WakeLock? = null
    private var running = false

    private val listener = LocationListener { location -> onLocation(location) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_PAUSE -> scope.launch { recorder.pause() }
            ACTION_RESUME -> scope.launch { recorder.resume() }
            // Null intent: the system restarted us after killing the process. Carry on recording.
            null -> scope.launch { if (recorder.awaitReady().status == RecordingStatus.PAUSED) recorder.resume() }
        }
        if (!running) {
            running = true
            startLocationUpdates()
            acquireWakeLock()
            observeRecorder()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        locationManager.removeUpdates(listener)
        wakeLock?.takeIf { it.isHeld }?.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun enterForeground(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(recorder.state.value), type)
        true
    } catch (e: Exception) {
        // Not allowed from the background (e.g. a system restart without location access).
        // The recording stays saved and paused; the user resumes it from the app.
        Log.w(TAG, "Could not start recording in the foreground", e)
        false
    }

    private fun observeRecorder() {
        scope.launch {
            recorder.state
                .map { NotificationKey(it.status, (it.distanceM / 10).toInt(), it.gps) to it }
                .distinctUntilChanged { a, b -> a.first == b.first }
                .collect { (_, state) ->
                    if (state.status == RecordingStatus.IDLE || state.status == RecordingStatus.FINISHED) {
                        ServiceCompat.stopForeground(this@RecordingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(state))
                    }
                }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (!hasLocationPermission(this)) {
            Log.w(TAG, "No location permission; recording without GPS")
            return
        }
        listOf(LocationManager.GPS_PROVIDER).filter { locationManager.allProviders.contains(it) }.forEach {
            locationManager.requestLocationUpdates(it, INTERVAL_MS, 0f, listener, Looper.getMainLooper())
        }
    }

    private fun onLocation(location: Location) {
        val fix = Fix(
            systemTimeMs = location.time,
            elapsedMs = recorder.elapsedForRealtime(location.elapsedRealtimeNanos / 1_000_000),
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = if (location.hasAltitude()) location.altitude else null,
            speed = if (location.hasSpeed()) location.speed else null,
            horizontalAccuracy = if (location.hasAccuracy()) location.accuracy else null,
            verticalAccuracy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && location.hasVerticalAccuracy()) location.verticalAccuracyMeters else null,
        )
        scope.launch { recorder.onFix(fix) }
    }

    private fun acquireWakeLock() {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "stride:recording")
            .apply { acquire(MAX_WAKE_LOCK_MS) }
    }

    private fun buildNotification(state: RecordingState): Notification {
        val title = when (state.status) {
            RecordingStatus.RECORDING -> if (state.gps == GpsStatus.OK) "Recording · ${state.sport}" else "Waiting for GPS · ${state.sport}"
            RecordingStatus.PAUSED -> "Paused · ${state.sport}"
            RecordingStatus.AUTO_PAUSED -> "Auto-paused · ${state.sport}"
            else -> "Stride"
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val moving = state.status == RecordingStatus.RECORDING
        val toggle = if (moving || state.status == RecordingStatus.AUTO_PAUSED) {
            NotificationCompat.Action(0, "Pause", serviceIntent(ACTION_PAUSE))
        } else {
            NotificationCompat.Action(0, "Resume", serviceIntent(ACTION_RESUME))
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_record)
            .setContentTitle(title)
            .setContentText(Format.km(state.distanceM) + " km")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setUsesChronometer(moving)
            .setShowWhen(moving)
            .setWhen(System.currentTimeMillis() - state.timerMs)
            .addAction(toggle)
            .build()
    }

    private fun serviceIntent(action: String) = PendingIntent.getService(
        this, action.hashCode(), Intent(this, RecordingService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private data class NotificationKey(val status: RecordingStatus, val tensOfMetres: Int, val gps: GpsStatus)

    companion object {
        private const val TAG = "RecordingService"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1
        private const val INTERVAL_MS = 1000L
        private const val MAX_WAKE_LOCK_MS = 12 * 60 * 60 * 1000L
        const val ACTION_PAUSE = "app.stride.recording.PAUSE"
        const val ACTION_RESUME = "app.stride.recording.RESUME"

        /** Start (or poke) the service. Call after the recorder has started or resumed. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java).setAction(ACTION_KEEP_RUNNING))
        }

        private const val ACTION_KEEP_RUNNING = "app.stride.recording.KEEP_RUNNING"

        fun hasLocationPermission(context: Context) =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

        private fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val channel = NotificationChannel(CHANNEL_ID, "Recording", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows while an activity is being recorded"
                setShowBadge(false)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
