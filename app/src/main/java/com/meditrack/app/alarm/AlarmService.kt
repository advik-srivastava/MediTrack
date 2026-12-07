package com.meditrack.app.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import com.meditrack.app.appContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** Plays the alarm sound and vibration in the foreground so the SOS keeps ringing reliably. */
class AlarmService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var autoSilence: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_RING) {
            stopSelf()
            return START_NOT_STICKY
        }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Medicine SOS"
        val text = intent.getStringExtra(EXTRA_TEXT) ?: "Time for your medicine."
        val test = intent.getBooleanExtra(EXTRA_TEST, false)
        val notification = Notifications.alarm(this, title, text, test)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, Notifications.ID_ALARM, notification, type)
        instance = this
        _ringing.value = true

        startSound()
        // Read the setting before vibrating, synchronously, so a quick Stop can never miss a late-starting vibration.
        val vibrate = runBlocking { withTimeoutOrNull(400) { appContainer.settings.current().reminders.vibrate } } ?: true
        if (vibrate && vibrator == null) startVibration()
        showAlarmScreen(test)
        autoSilence?.cancel()
        autoSilence = scope.launch {
            delay(AUTO_SILENCE_MS)
            // Run outside this service's scope: silence() stops the service, which cancels [scope].
            val app = applicationContext
            app.appContainer.appScope.launch { AlarmController.silence(app) }
        }
        return START_NOT_STICKY
    }

    /**
     * Opens the alarm screen directly. Android allows this when MediTrack is on screen, on Android 9 and older,
     * or when the user allowed "Display over other apps". Otherwise the full-screen notification does the job:
     * it opens the screen over the lock screen, and shows a banner while the phone is in use.
     */
    private fun showAlarmScreen(test: Boolean) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            appContainer.scheduler.canDrawOverApps() || appInForeground
        if (!allowed) return
        runCatching {
            startActivity(
                Intent(this, AlarmActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                    .putExtra(AlarmActivity.EXTRA_TEST, test),
            )
        }
    }

    /** Stops sound and vibration right now, before the service itself is torn down. */
    private fun halt() {
        autoSilence?.cancel()
        player?.runCatching { stop(); release() }
        player = null
        vibrator?.cancel()
        vibrator = null
        cancelVibration(this)
        _ringing.value = false
    }

    private fun startSound() {
        if (player != null) return
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        player = try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(this@AlarmService, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun startVibration() {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService<VibratorManager>()?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService<Vibrator>()
        } ?: return
        if (!v.hasVibrator()) return
        vibrator = v
        val pattern = longArrayOf(0, 600, 400, 600, 1200)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            v.vibrate(pattern, 0, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            return
        }
        val effect = VibrationEffect.createWaveform(pattern, 0)
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }

    override fun onDestroy() {
        halt()
        if (instance === this) instance = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_RING = "com.meditrack.app.action.RING"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_TEST = "test"
        private const val AUTO_SILENCE_MS = 3 * 60_000L

        private val _ringing = MutableStateFlow(false)
        val ringing: StateFlow<Boolean> = _ringing

        fun ringIntent(context: Context, title: String, text: String, test: Boolean): Intent =
            Intent(context, AlarmService::class.java)
                .setAction(ACTION_RING)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_TEXT, text)
                .putExtra(EXTRA_TEST, test)

        @Volatile private var instance: AlarmService? = null

        /** True while one of MediTrack's own screens is visible; set by the activities. */
        @Volatile var appInForeground: Boolean = false

        fun stop(context: Context) {
            instance?.let { svc -> android.os.Handler(android.os.Looper.getMainLooper()).post { svc.halt() } }
            cancelVibration(context)
            context.stopService(Intent(context, AlarmService::class.java))
        }

        /** Cancels any vibration this app started, even if the service reference was lost. */
        fun cancelVibration(context: Context) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService<VibratorManager>()?.cancel()
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService<Vibrator>()?.cancel()
                }
            }
        }
    }
}
