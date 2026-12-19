package app.stride.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import app.stride.R
import app.stride.recording.RecordingService
import app.stride.stride
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    /** Downloaded and checked; installs on request, or by itself when you leave the app. */
    data class Ready(val release: Release) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Updates Stride from its GitHub releases. With automatic updates on, it looks once a day,
 * downloads a newer APK and installs it the next time you leave the app (never mid-recording).
 * Android installs it only if it's signed with the same key as the installed app.
 */
class Updater(private val context: Context, private val scope: CoroutineScope, private val isRecording: () -> Boolean) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val dir = File(context.cacheDir, "updates")
    private var job: Job? = null
    private var retryOnReturn = false

    val currentVersion: String = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"

    /** Debug builds have their own app id: a release would install next to them, not over them. */
    val supported = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _automatic = MutableStateFlow(prefs.getBoolean(KEY_AUTO, true))
    val automatic: StateFlow<Boolean> = _automatic.asStateFlow()

    fun setAutomatic(on: Boolean) {
        prefs.edit { putBoolean(KEY_AUTO, on) }
        _automatic.value = on
        checkIfDue()
    }

    /** At most once a day, when automatic updates are on. */
    fun checkIfDue() {
        if (!supported || !automatic.value) return
        if (System.currentTimeMillis() - prefs.getLong(KEY_LAST_CHECK, 0) < DAY_MS) return
        check()
    }

    /** Asks GitHub for the latest release and downloads it if it's newer. */
    fun check() {
        if (!supported || job?.isActive == true) return
        if (state.value is UpdateState.Ready || state.value is UpdateState.Installing) return
        job = scope.launch(Dispatchers.IO) {
            _state.value = UpdateState.Checking
            _state.value = try {
                val release = Releases.parse(get(Releases.LATEST_URL).use { it.inputStream.bufferedReader().readText() })
                prefs.edit { putLong(KEY_LAST_CHECK, System.currentTimeMillis()) }
                if (release == null || !Releases.isNewer(release.version, currentVersion)) {
                    dir.deleteRecursively()
                    UpdateState.UpToDate
                } else {
                    download(release)
                    UpdateState.Ready(release)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed", e)
                UpdateState.Failed(if (e is IOException && e.message?.startsWith("Download") == true) e.message!! else "Couldn't reach GitHub")
            }
        }
    }

    private fun download(release: Release) {
        val file = apkFile(release)
        if (file.exists() && file.length() == release.size) return
        dir.deleteRecursively()
        dir.mkdirs()
        val part = File(dir, "${file.name}.part")
        get(release.apkUrl).use { connection ->
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        _state.value = UpdateState.Downloading(release, (done.toFloat() / release.size).coerceIn(0f, 1f))
                    }
                }
            }
        }
        if (part.length() != release.size) throw IOException("Download incomplete")
        if (release.sha256 != null && sha256(part) != release.sha256.lowercase()) throw IOException("Download damaged")
        if (!part.renameTo(file)) throw IOException("Download couldn't be saved")
    }

    /** Hands the downloaded APK to Android. [userPresent]: you tapped Install, so Android may ask you to confirm. */
    fun install(userPresent: Boolean) {
        val release = when (val s = state.value) {
            is UpdateState.Ready -> s.release
            is UpdateState.Installing -> s.release // Android didn't answer last time: try again
            else -> return
        }
        if (isRecording()) return
        val file = apkFile(release)
        scope.launch(Dispatchers.IO) {
            try {
                val installer = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(context.packageName)
                    // Android 12+ lets an app update itself without asking, once it may install apps.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
                val id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    session.openWrite("stride.apk", 0, file.length()).use { out ->
                        file.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    val status = Intent(context, InstallStatusReceiver::class.java).putExtra(EXTRA_USER_PRESENT, userPresent)
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                    prefs.edit { putString(KEY_INSTALLING, release.version) }
                    _state.value = UpdateState.Installing(release)
                    session.commit(PendingIntent.getBroadcast(context, 0, status, flags).intentSender)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Install failed", e)
                _state.value = UpdateState.Failed("Couldn't install the update")
            }
        }
    }

    /** You left the app: a good moment to update, unless you're recording. */
    fun installInBackground() {
        if (automatic.value && state.value is UpdateState.Ready && !isRecording()) install(userPresent = false)
    }

    internal fun onInstallStatus(intent: Intent) {
        val release = when (val s = state.value) {
            is UpdateState.Ready -> s.release
            is UpdateState.Installing -> s.release
            else -> null
        }
        val userPresent = intent.getBooleanExtra(EXTRA_USER_PRESENT, false)
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm != null && userPresent) {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else if (release != null) {
                    _state.value = UpdateState.Ready(release) // ask on Home next time
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // Android restarts us as the new version
            else -> {
                Log.w(TAG, "Install status $status: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                prefs.edit { remove(KEY_INSTALLING) }
                if (release == null) return // already handled (Android can report an abort twice)
                if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
                    // You said no, or went to allow Stride to install apps: offer it again, and carry
                    // on by itself if you come back with that allowed.
                    _state.value = UpdateState.Ready(release)
                    retryOnReturn = userPresent
                } else {
                    _state.value = UpdateState.Failed("Android refused the update")
                }
            }
        }
    }

    /** Back in the app: finish an install that was waiting for "install unknown apps". */
    fun onReturn() {
        if (!retryOnReturn) return
        retryOnReturn = false
        if (context.packageManager.canRequestPackageInstalls()) install(userPresent = true)
    }

    /** After Android replaced the app: tidy up, and say so if the update came from here. */
    internal fun onUpdated() {
        dir.deleteRecursively()
        val version = prefs.getString(KEY_INSTALLING, null) ?: return
        prefs.edit { remove(KEY_INSTALLING) }
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Updates", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_record)
            .setContentTitle("Stride updated to $version")
            .setContentText("Tap to open")
            .setContentIntent(RecordingService.openAppIntent(context))
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Can't post notifications", e)
        }
    }

    private fun apkFile(release: Release) = File(dir, "stride-${release.version}.apk")

    private fun get(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Not https: $url" }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Stride/$currentVersion")
        if (connection.responseCode !in 200..299) {
            connection.disconnect()
            throw IOException("HTTP ${connection.responseCode} from $url")
        }
        return connection
    }

    private inline fun <T> HttpURLConnection.use(block: (HttpURLConnection) -> T): T = try { block(this) } finally { disconnect() }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "StrideUpdater"
        private const val KEY_AUTO = "automatic"
        private const val KEY_LAST_CHECK = "lastCheckMs"
        private const val KEY_INSTALLING = "installing"
        private const val EXTRA_USER_PRESENT = "userPresent"
        private const val CHANNEL_ID = "updates"
        private const val NOTIFICATION_ID = 3
        private const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}

/** Android's answer to an install request. */
class InstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.stride.updater.onInstallStatus(intent)
}

/** Android replaced Stride with a new version. */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) context.stride.updater.onUpdated()
    }
}
