package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.R

data class ActiveAlarmPayload(
    val reminderId: Long,
    val title: String,
    val notes: String,
    val triggerAtMillis: Long,
    val vibrate: Boolean,
    val snoozeMinutes: Int,
    val ringtoneUri: String,
    val isTest: Boolean = false,
    val isSnooze: Boolean = false,
    val startedAtMillis: Long = System.currentTimeMillis(),
) {
    fun writeToIntent(intent: Intent): Intent {
        return intent.apply {
            putExtra(AlarmConstants.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmConstants.EXTRA_REMINDER_TITLE, title)
            putExtra(AlarmConstants.EXTRA_REMINDER_NOTES, notes)
            putExtra(AlarmConstants.EXTRA_TRIGGER_MILLIS, triggerAtMillis)
            putExtra(AlarmConstants.EXTRA_VIBRATE, vibrate)
            putExtra(AlarmConstants.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmConstants.EXTRA_RINGTONE_URI, ringtoneUri)
            putExtra(AlarmConstants.EXTRA_IS_TEST, isTest)
            putExtra(AlarmConstants.EXTRA_IS_SNOOZE, isSnooze)
            putExtra(AlarmConstants.EXTRA_STARTED_AT_MILLIS, startedAtMillis)
        }
    }

    companion object {
        fun fromIntent(intent: Intent, fallbackTitle: String): ActiveAlarmPayload {
            val rawTitle = intent.getStringExtra(AlarmConstants.EXTRA_REMINDER_TITLE).orEmpty().trim()
            return ActiveAlarmPayload(
                reminderId = intent.getLongExtra(AlarmConstants.EXTRA_REMINDER_ID, -1L),
                title = rawTitle.ifBlank { fallbackTitle },
                notes = intent.getStringExtra(AlarmConstants.EXTRA_REMINDER_NOTES).orEmpty(),
                triggerAtMillis = intent.getLongExtra(
                    AlarmConstants.EXTRA_TRIGGER_MILLIS,
                    System.currentTimeMillis(),
                ),
                vibrate = intent.getBooleanExtra(AlarmConstants.EXTRA_VIBRATE, true),
                snoozeMinutes = intent.getIntExtra(AlarmConstants.EXTRA_SNOOZE_MINUTES, 5).coerceIn(1, 120),
                ringtoneUri = intent.getStringExtra(AlarmConstants.EXTRA_RINGTONE_URI).orEmpty(),
                isTest = intent.getBooleanExtra(AlarmConstants.EXTRA_IS_TEST, false),
                isSnooze = intent.getBooleanExtra(AlarmConstants.EXTRA_IS_SNOOZE, false),
                startedAtMillis = intent.getLongExtra(
                    AlarmConstants.EXTRA_STARTED_AT_MILLIS,
                    System.currentTimeMillis(),
                ),
            )
        }
    }
}

object AlarmNotifications {

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                AlarmConstants.CHANNEL_ALARM_ID,
                context.getString(R.string.notification_channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_alarm_desc)
                setBypassDnd(true)
                enableVibration(false) // Handled explicitly by AlarmRingingService
                setSound(null, null)   // Handled explicitly with USAGE_ALARM looping MediaPlayer
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun buildAlarmNotification(
        context: Context,
        payload: ActiveAlarmPayload,
    ): Notification {
        ensureChannel(context)

        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            payload.writeToIntent(this)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            (payload.reminderId.hashCode() and 0x7FFFFFFF),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = AlarmConstants.ACTION_DISMISS_ALARM
            payload.writeToIntent(this)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            ((payload.reminderId.hashCode() + 101) and 0x7FFFFFFF),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = AlarmConstants.ACTION_SNOOZE_ALARM
            payload.writeToIntent(this)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            ((payload.reminderId.hashCode() + 202) and 0x7FFFFFFF),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val formattedTime = AlarmTimeCalculator.formatTime(payload.triggerAtMillis)
        val contentLine = buildString {
            append(formattedTime)
            if (payload.notes.isNotBlank()) {
                append(" · ")
                append(payload.notes)
            } else if (payload.isSnooze) {
                append(" · Snoozed alarm")
            }
        }

        return NotificationCompat.Builder(context, AlarmConstants.CHANNEL_ALARM_ID)
            .setSmallIcon(R.drawable.ic_alarm_notification)
            .setContentTitle(payload.title)
            .setContentText(contentLine)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(payload.title)
                    .bigText(contentLine),
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSound(null)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(
                R.drawable.ic_alarm_notification,
                context.getString(R.string.action_snooze_minutes, payload.snoozeMinutes),
                snoozePendingIntent,
            )
            .addAction(
                R.drawable.ic_alarm_notification,
                context.getString(R.string.action_dismiss),
                dismissPendingIntent,
            )
            .build()
    }
}
