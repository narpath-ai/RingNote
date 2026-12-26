package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.ReminderEntity

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(AlarmManager::class.java)

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(reminder: ReminderEntity) {
        val payload = ActiveAlarmPayload(
            reminderId = reminder.id,
            title = reminder.title,
            notes = reminder.notes,
            triggerAtMillis = reminder.triggerAtMillis,
            vibrate = reminder.vibrate,
            snoozeMinutes = reminder.snoozeMinutes,
            ringtoneUri = reminder.ringtoneUri,
            isTest = false,
            isSnooze = false,
        )
        schedulePayload(
            requestCode = requestCodeFor(reminder.id),
            triggerAtMillis = reminder.triggerAtMillis,
            payload = payload,
        )
    }

    fun scheduleSnooze(reminder: ReminderEntity, snoozeAtMillis: Long) {
        val payload = ActiveAlarmPayload(
            reminderId = reminder.id,
            title = reminder.title,
            notes = reminder.notes,
            triggerAtMillis = snoozeAtMillis,
            vibrate = reminder.vibrate,
            snoozeMinutes = reminder.snoozeMinutes,
            ringtoneUri = reminder.ringtoneUri,
            isTest = false,
            isSnooze = true,
        )
        schedulePayload(
            requestCode = requestCodeFor(reminder.id),
            triggerAtMillis = snoozeAtMillis,
            payload = payload,
        )
    }

    fun scheduleTestSnooze(snoozeAtMillis: Long, snoozeMinutes: Int) {
        val payload = ActiveAlarmPayload(
            reminderId = AlarmConstants.TEST_REMINDER_ID,
            title = "Preview Reminder",
            notes = "This is a snoozed test alarm",
            triggerAtMillis = snoozeAtMillis,
            vibrate = true,
            snoozeMinutes = snoozeMinutes,
            ringtoneUri = "",
            isTest = true,
            isSnooze = true,
        )
        schedulePayload(
            requestCode = AlarmConstants.TEST_SNOOZE_REQUEST_CODE,
            triggerAtMillis = snoozeAtMillis,
            payload = payload,
        )
    }

    fun cancel(reminderId: Long) {
        val manager = alarmManager ?: return
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = AlarmConstants.ACTION_FIRE_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(reminderId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            manager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun triggerImmediateTestAlarm(
        title: String = "Take Morning Medicine",
        notes: String = "Preview of how your scheduled alarm will ring and appear on screen.",
        snoozeMinutes: Int = 5,
        vibrate: Boolean = true,
        ringtoneUri: String = "",
    ) {
        val payload = ActiveAlarmPayload(
            reminderId = AlarmConstants.TEST_REMINDER_ID,
            title = title.ifBlank { "Take Morning Medicine" },
            notes = notes,
            triggerAtMillis = System.currentTimeMillis(),
            vibrate = vibrate,
            snoozeMinutes = snoozeMinutes,
            ringtoneUri = ringtoneUri,
            isTest = true,
            isSnooze = false,
            startedAtMillis = System.currentTimeMillis(),
        )
        val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
            action = AlarmConstants.ACTION_FIRE_ALARM
            payload.writeToIntent(this)
        }
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to start AlarmRingingService for test alarm", e)
        }

        // Launch AlarmActivity right away since the user explicitly tapped Preview in foreground
        val activityIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            payload.writeToIntent(this)
        }
        try {
            context.startActivity(activityIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Fallback to full-screen notification for test alarm", e)
        }
    }

    private fun schedulePayload(
        requestCode: Int,
        triggerAtMillis: Long,
        payload: ActiveAlarmPayload,
    ) {
        val manager = alarmManager ?: return
        val fireIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = AlarmConstants.ACTION_FIRE_ALARM
            payload.writeToIntent(this)
        }
        val operation = PendingIntent.getBroadcast(
            context,
            requestCode,
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val showIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val showPendingIntent = PendingIntent.getActivity(
            context,
            requestCode + 50_000,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        try {
            val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showPendingIntent)
            manager.setAlarmClock(clockInfo, operation)
            Log.d(TAG, "Scheduled alarmClock id=${payload.reminderId} at $triggerAtMillis")
        } catch (sec: SecurityException) {
            Log.w(TAG, "Exact alarm permission missing; falling back to inexact alarm", sec)
            try {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            } catch (e: Exception) {
                Log.e(TAG, "Fallback alarm scheduling failed", e)
            }
        }
    }

    private fun requestCodeFor(reminderId: Long): Int {
        return ((reminderId xor (reminderId ushr 32)).toInt() and 0x00FFFFFF)
    }

    companion object {
        private const val TAG = "AlarmScheduler"
    }
}
