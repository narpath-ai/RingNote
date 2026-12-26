package com.example.alarm

object AlarmConstants {
    const val CHANNEL_ALARM_ID = "ringnote_alarm_channel_v1"
    const val NOTIFICATION_ALARM_ID = 41001

    const val ACTION_FIRE_ALARM = "com.example.ringnote.ACTION_FIRE_ALARM"
    const val ACTION_DISMISS_ALARM = "com.example.ringnote.ACTION_DISMISS_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.example.ringnote.ACTION_SNOOZE_ALARM"
    const val ACTION_ALARM_STOPPED = "com.example.ringnote.ACTION_ALARM_STOPPED"

    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_NOTES = "extra_reminder_notes"
    const val EXTRA_TRIGGER_MILLIS = "extra_trigger_millis"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_RINGTONE_URI = "extra_ringtone_uri"
    const val EXTRA_IS_TEST = "extra_is_test"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_STARTED_AT_MILLIS = "extra_started_at_millis"

    const val TEST_REMINDER_ID = -999L
    const val TEST_SNOOZE_REQUEST_CODE = 99991
}
