package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val triggerAtMillis: Long,
    val isEnabled: Boolean = true,
    val isCompleted: Boolean = false,
    val repeatType: String = RepeatType.NONE.storageValue,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val soundLabel: String = "Default Alarm",
    val ringtoneUri: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lastTriggeredMillis: Long? = null,
) {
    val repeat: RepeatType
        get() = RepeatType.fromStorage(repeatType)
}
