package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.R

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val fallbackTitle = context.getString(R.string.alarm_default_title)
        val payload = ActiveAlarmPayload.fromIntent(intent, fallbackTitle)

        when (action) {
            AlarmConstants.ACTION_FIRE_ALARM -> {
                val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
                    this.action = AlarmConstants.ACTION_FIRE_ALARM
                    payload.writeToIntent(this)
                }
                try {
                    ContextCompat.startForegroundService(context, serviceIntent)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start AlarmRingingService on alarm fire", e)
                }
            }

            AlarmConstants.ACTION_DISMISS_ALARM,
            AlarmConstants.ACTION_SNOOZE_ALARM,
            -> {
                val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
                    this.action = action
                    payload.writeToIntent(this)
                }
                try {
                    context.startService(serviceIntent)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to forward $action to AlarmRingingService", e)
                }
            }
        }
    }

    companion object {
        private const val TAG = "ReminderAlarmReceiver"
    }
}
