package com.example.alarm

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.R
import com.example.RingNoteApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var toneGenerator: ToneGenerator? = null
    private var toneLoopJob: Job? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var currentPayload: ActiveAlarmPayload? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: AlarmConstants.ACTION_FIRE_ALARM
        val fallbackTitle = getString(R.string.alarm_default_title)
        val incomingPayload = intent?.let { ActiveAlarmPayload.fromIntent(it, fallbackTitle) }

        when (action) {
            AlarmConstants.ACTION_DISMISS_ALARM -> {
                val target = incomingPayload ?: currentPayload
                stopAlarmAndCleanup()
                if (target != null && !target.isTest && target.reminderId > 0L) {
                    val app = applicationContext as? RingNoteApplication
                    serviceScope.launch(Dispatchers.IO) {
                        app?.repository?.handleAlarmDismissed(target.reminderId)
                    }.invokeOnCompletion {
                        notifyActivityClosed()
                        stopSelf()
                    }
                } else {
                    notifyActivityClosed()
                    stopSelf()
                }
            }

            AlarmConstants.ACTION_SNOOZE_ALARM -> {
                val target = incomingPayload ?: currentPayload
                stopAlarmAndCleanup()
                if (target != null) {
                    val app = applicationContext as? RingNoteApplication
                    serviceScope.launch(Dispatchers.IO) {
                        app?.repository?.handleAlarmSnoozed(
                            reminderId = target.reminderId,
                            minutes = target.snoozeMinutes,
                        )
                    }.invokeOnCompletion {
                        notifyActivityClosed()
                        stopSelf()
                    }
                } else {
                    notifyActivityClosed()
                    stopSelf()
                }
            }

            else -> {
                val payload = incomingPayload ?: return START_NOT_STICKY
                currentPayload = payload
                acquireWakeLock()
                startForegroundAlarm(payload)
                startAlarmSound(payload.ringtoneUri)
                if (payload.vibrate) {
                    startVibration()
                }
                launchFullScreenActivity(payload)
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopAlarmAndCleanup()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundAlarm(payload: ActiveAlarmPayload) {
        val notification = AlarmNotifications.buildAlarmNotification(this, payload)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                AlarmConstants.NOTIFICATION_ALARM_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(AlarmConstants.NOTIFICATION_ALARM_ID, notification)
        }
    }

    private fun launchFullScreenActivity(payload: ActiveAlarmPayload) {
        val activityIntent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            payload.writeToIntent(this)
        }
        try {
            startActivity(activityIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Direct startActivity suppressed; relying on fullScreenIntent", e)
        }
    }

    private fun startAlarmSound(customUriString: String) {
        stopAlarmSound()

        val candidateUris = buildList {
            if (customUriString.isNotBlank()) {
                runCatching { Uri.parse(customUriString) }.getOrNull()?.let(::add)
            }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let(::add)
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let(::add)
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let(::add)
        }.distinct()

        for (uri in candidateUris) {
            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    setDataSource(this@AlarmRingingService, uri)
                    isLooping = true
                    setVolume(1.0f, 1.0f)
                    prepare()
                    start()
                }
                mediaPlayer = player
                Log.d(TAG, "Playing looping alarm tone: $uri")
                return
            } catch (e: Exception) {
                Log.w(TAG, "Failed playing alarm uri=$uri, trying next fallback", e)
            }
        }

        // Guaranteed audible fallback for emulators or devices without default ringtone files
        try {
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 95)
            toneGenerator = tg
            toneLoopJob = serviceScope.launch {
                while (isActive) {
                    tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
                    delay(1_100L)
                }
            }
            Log.d(TAG, "Playing fallback ToneGenerator alarm loop")
        } catch (e: Exception) {
            Log.e(TAG, "Unable to play any alarm audio", e)
        }
    }

    private fun stopAlarmSound() {
        toneLoopJob?.cancel()
        toneLoopJob = null

        runCatching {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        }
        toneGenerator = null

        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.reset()
                it.release()
            }
        }
        mediaPlayer = null
    }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        stopVibration()
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vib.hasVibrator()) return
        vibrator = vib

        val pattern = longArrayOf(0L, 650L, 350L, 650L, 900L)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build()
                    vib.vibrate(effect, attrs)
                } else {
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    vib.vibrate(effect, audioAttrs)
                }
            } else {
                vib.vibrate(pattern, 0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Vibration failed", e)
        }
    }

    private fun stopVibration() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun acquireWakeLock() {
        releaseWakeLock()
        val pm = getSystemService(PowerManager::class.java) ?: return
        val lock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "RingNote::AlarmRingingWakeLock",
        )
        lock.setReferenceCounted(false)
        runCatching { lock.acquire(10 * 60_000L) }
        wakeLock = lock
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun stopAlarmAndCleanup() {
        stopAlarmSound()
        stopVibration()
        releaseWakeLock()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    private fun notifyActivityClosed() {
        val intent = Intent(AlarmConstants.ACTION_ALARM_STOPPED).apply {
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    companion object {
        private const val TAG = "AlarmRingingService"
    }
}
