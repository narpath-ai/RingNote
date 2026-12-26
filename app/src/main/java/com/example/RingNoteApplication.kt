package com.example

import android.app.Application
import com.example.alarm.AlarmNotifications
import com.example.alarm.AlarmScheduler
import com.example.data.AppDatabase
import com.example.data.ReminderRepository

class RingNoteApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var alarmScheduler: AlarmScheduler
        private set

    lateinit var repository: ReminderRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AlarmNotifications.ensureChannel(this)
        database = AppDatabase.getInstance(this)
        alarmScheduler = AlarmScheduler(this)
        repository = ReminderRepository(
            reminderDao = database.reminderDao(),
            alarmScheduler = alarmScheduler,
        )
    }
}
