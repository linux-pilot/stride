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
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationCompat
import androidx.core.location.altitude.AltitudeConverterCompat
import app.stride.MainActivity
import app.stride.R
import app.stride.StrideApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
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

    // Fixes are handled one at a time, in order, off the main thread (the altitude lookup reads files).
    private val locations = Channel<Location>(Channel.UNLIMITED)
    private val listener = LocationListener { location -> locations.trySend(location) }

    /** Decided on the first fix with an altitude, then kept, so one activity never mixes datums. */
    private var useMslAltitude: Boolean? = null

    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private var motionThread: HandlerThread? = null
    private val bodyMotion = BodyMotionDetector()
    private val motionListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val change = bodyMotion.onSample(event.timestamp / 1_000_000, event.values[0], event.values[1], event.values[2])
            if (change != null && change != BodyMotionDetector.State.UNKNOWN) {
                scope.launch { recorder.onBodyMotion(change == BodyMotionDetector.State.MOVING) }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private var cues: AudioCues? = null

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
            announceSplits()
            scope.launch {
                val state = recorder.awaitReady()
                if (state.sport == "Run" && state.autoPauseEnabled) startMotionUpdates()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        locationManager.removeUpdates(listener)
        locations.close()
        sensors?.unregisterListener(motionListener)
        motionThread?.quitSafely()
        cues?.shutdown()
        wakeLock?.takeIf { it.isHeld }?.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun enterForeground(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(recorder.state.value), type)
        cancelInterrupted(this)
        true
    } catch (e: Exception) {
        // Not allowed from the background (e.g. a system restart after the process was killed).
        // The recording stays saved and paused; tell the user so they can resume it from the app.
        Log.w(TAG, "Could not start recording in the foreground", e)
        notifyInterrupted()
        false
    }

    private fun notifyInterrupted() {
        // The service is about to stop, so wait for the recovered recording on the app's scope.
        (application as StrideApplication).appScope.launch {
            val state = recorder.awaitReady()
            if (state.isActive) notifyInterrupted(this@RecordingService, state)
        }
    }

    private fun openAppIntent() = openAppIntent(this)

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
        scope.launch(Dispatchers.Default) {
            for (location in locations) recorder.onFix(toFix(location))
        }
    }

    /**
     * Accelerometer for runs, batched so the CPU can sleep between deliveries. Gives faster
     * auto-resume and keeps auto-pause from kicking in while you're still running.
     */
    private fun startMotionUpdates() {
        val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val thread = HandlerThread("stride-motion").also { it.start() }
        motionThread = thread
        sensors?.registerListener(motionListener, accelerometer, MOTION_PERIOD_US, MOTION_BATCH_US, Handler(thread.looper))
    }

    /** Speaks each new kilometre split when audio cues are on. */
    private fun announceSplits() {
        scope.launch {
            var announced: Int? = null
            recorder.state.map { it.splitsMs.size to it }.distinctUntilChanged { a, b -> a.first == b.first }.collect { (count, state) ->
                val previous = announced
                announced = count
                // The first value is where we are now (possibly after a restart): nothing new to say.
                if (previous == null || count <= previous || state.status == RecordingStatus.IDLE) return@collect
                if (!(application as StrideApplication).repository.profile.value.audioCues) return@collect
                (cues ?: AudioCues(this@RecordingService).also { cues = it })
                    .say(AudioCues.split(count, state.splitsMs.last(), state.splitsMs.sum()))
            }
        }
    }

    private fun toFix(location: Location): Fix {
        return Fix(
            systemTimeMs = location.time,
            elapsedMs = recorder.elapsedForRealtime(location.elapsedRealtimeNanos / 1_000_000),
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = altitudeOf(location),
            speed = if (location.hasSpeed()) location.speed else null,
            horizontalAccuracy = if (location.hasAccuracy()) location.accuracy else null,
            verticalAccuracy = if (location.hasVerticalAccuracy()) location.verticalAccuracyMeters else null,
        )
    }

    /**
     * Height above sea level where the device can work it out (GPS reports height above the
     * ellipsoid, which can be off by tens of metres). Falls back to the GPS value for the whole
     * activity if the conversion isn't available.
     */
    private fun altitudeOf(location: Location): Double? {
        if (!location.hasAltitude()) return null
        if (useMslAltitude != false) {
            try {
                AltitudeConverterCompat.addMslAltitudeToLocation(this, location)
                if (LocationCompat.hasMslAltitude(location)) {
                    useMslAltitude = true
                    return LocationCompat.getMslAltitudeMeters(location)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Sea-level altitude unavailable", e)
            }
            // Never switch datums mid-activity: once on sea level, skip a point rather than mix.
            if (useMslAltitude == true) return null
            useMslAltitude = false
        }
        return location.altitude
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
        val open = openAppIntent()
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
        private const val INTERRUPTED_NOTIFICATION_ID = 2
        private const val INTERVAL_MS = 1000L
        private const val MAX_WAKE_LOCK_MS = 12 * 60 * 60 * 1000L
        private const val MOTION_PERIOD_US = 50_000 // 20 Hz is plenty for a ~3 Hz stride
        private const val MOTION_BATCH_US = 1_000_000
        const val ACTION_PAUSE = "app.stride.recording.PAUSE"
        const val ACTION_RESUME = "app.stride.recording.RESUME"

        /** Start (or poke) the service. Call after the recorder has started or resumed. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java).setAction(ACTION_KEEP_RUNNING))
        }

        private const val ACTION_KEEP_RUNNING = "app.stride.recording.KEEP_RUNNING"

        /** Tells the user a recording was stopped by the system and is waiting, paused, in the app. */
        fun notifyInterrupted(context: Context, state: RecordingState) {
            createChannel(context)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_record)
                .setContentTitle("Recording paused")
                .setContentText("Android stopped Stride in the background. Tap to resume your ${state.sport.lowercase()}.")
                .setContentIntent(openAppIntent(context))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_WORKOUT)
                .build()
            try {
                context.getSystemService(NotificationManager::class.java).notify(INTERRUPTED_NOTIFICATION_ID, notification)
            } catch (e: SecurityException) {
                Log.w(TAG, "Can't post notifications", e)
            }
        }

        fun cancelInterrupted(context: Context) {
            context.getSystemService(NotificationManager::class.java).cancel(INTERRUPTED_NOTIFICATION_ID)
        }

        fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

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
