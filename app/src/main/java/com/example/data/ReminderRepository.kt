package com.example.data

import com.example.alarm.AlarmScheduler
import com.example.alarm.AlarmTimeCalculator
import kotlinx.coroutines.flow.Flow

class ReminderRepository(
    private val reminderDao: ReminderDao,
    private val alarmScheduler: AlarmScheduler,
) {
    val allReminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()

    suspend fun getReminder(id: Long): ReminderEntity? = reminderDao.getById(id)

    suspend fun saveAndSchedule(reminder: ReminderEntity): Long {
        val normalized = reminder.copy(
            title = reminder.title.trim(),
            notes = reminder.notes.trim(),
            isCompleted = false,
            isEnabled = true,
        )
        val savedId = if (normalized.id == 0L) {
            reminderDao.insert(normalized)
        } else {
            reminderDao.update(normalized)
            normalized.id
        }
        val persisted = normalized.copy(id = savedId)
        alarmScheduler.schedule(persisted)
        return savedId
    }

    suspend fun setEnabled(reminder: ReminderEntity, enabled: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (enabled) {
            val adjustedTime = if (AlarmTimeCalculator.isInFuture(reminder.triggerAtMillis, now)) {
                reminder.triggerAtMillis
            } else if (reminder.repeat != RepeatType.NONE) {
                AlarmTimeCalculator.nextRepeatTriggerMillis(
                    currentTriggerMillis = reminder.triggerAtMillis,
                    repeatType = reminder.repeat,
                    nowMillis = now,
                ) ?: return false
            } else {
                // Past one-time alarm cannot be silently armed without user picking a new date/time
                return false
            }
            val updated = reminder.copy(
                isEnabled = true,
                isCompleted = false,
                triggerAtMillis = adjustedTime,
            )
            reminderDao.update(updated)
            alarmScheduler.schedule(updated)
            return true
        } else {
            val updated = reminder.copy(isEnabled = false)
            reminderDao.update(updated)
            alarmScheduler.cancel(reminder.id)
            return true
        }
    }

    suspend fun deleteReminder(id: Long) {
        alarmScheduler.cancel(id)
        reminderDao.deleteById(id)
    }

    suspend fun restoreReminder(reminder: ReminderEntity): Long {
        val id = reminderDao.insert(reminder)
        if (reminder.isEnabled && !reminder.isCompleted &&
            AlarmTimeCalculator.isInFuture(reminder.triggerAtMillis)
        ) {
            alarmScheduler.schedule(reminder.copy(id = id))
        }
        return id
    }

    suspend fun handleAlarmDismissed(reminderId: Long) {
        if (reminderId <= 0L) return
        val existing = reminderDao.getById(reminderId) ?: return
        val now = System.currentTimeMillis()
        val nextRepeat = AlarmTimeCalculator.nextRepeatTriggerMillis(
            currentTriggerMillis = existing.triggerAtMillis,
            repeatType = existing.repeat,
            nowMillis = now,
        )
        if (nextRepeat != null && existing.isEnabled) {
            val updated = existing.copy(
                triggerAtMillis = nextRepeat,
                lastTriggeredMillis = now,
                isCompleted = false,
            )
            reminderDao.update(updated)
            alarmScheduler.schedule(updated)
        } else {
            val updated = existing.copy(
                isEnabled = false,
                isCompleted = true,
                lastTriggeredMillis = now,
            )
            reminderDao.update(updated)
            alarmScheduler.cancel(existing.id)
        }
    }

    suspend fun handleAlarmSnoozed(reminderId: Long, minutes: Int): Long {
        val safeMinutes = minutes.coerceIn(1, 120)
        val snoozeAt = System.currentTimeMillis() + safeMinutes * 60_000L
        if (reminderId <= 0L) {
            // Test alarm snooze — schedule a one-off snooze broadcast
            alarmScheduler.scheduleTestSnooze(snoozeAt, safeMinutes)
            return snoozeAt
        }
        val existing = reminderDao.getById(reminderId) ?: return snoozeAt
        val updated = existing.copy(lastTriggeredMillis = System.currentTimeMillis())
        reminderDao.update(updated)
        alarmScheduler.scheduleSnooze(existing, snoozeAt)
        return snoozeAt
    }

    suspend fun rescheduleAllEnabled() {
        val now = System.currentTimeMillis()
        val enabledReminders = reminderDao.getEnabledReminders()
        for (reminder in enabledReminders) {
            val targetTime = when {
                AlarmTimeCalculator.isInFuture(reminder.triggerAtMillis, now) -> reminder.triggerAtMillis
                reminder.repeat != RepeatType.NONE -> {
                    val next = AlarmTimeCalculator.nextRepeatTriggerMillis(
                        currentTriggerMillis = reminder.triggerAtMillis,
                        repeatType = reminder.repeat,
                        nowMillis = now,
                    )
                    if (next != null) {
                        reminderDao.update(reminder.copy(triggerAtMillis = next))
                        next
                    } else {
                        null
                    }
                }
                else -> {
                    // Mark missed past one-time reminders completed only if older than 5 minutes
                    if (now - reminder.triggerAtMillis > 5 * 60_000L) {
                        reminderDao.update(reminder.copy(isEnabled = false, isCompleted = true))
                    }
                    null
                }
            }
            if (targetTime != null) {
                alarmScheduler.schedule(reminder.copy(triggerAtMillis = targetTime))
            }
        }
    }
}
