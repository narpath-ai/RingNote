package com.example.alarm

import com.example.data.RepeatType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure Calendar-based alarm time utilities compatible with API 24+.
 */
object AlarmTimeCalculator {

    fun buildTriggerMillis(
        year: Int,
        monthZeroBased: Int,
        dayOfMonth: Int,
        hourOfDay: Int,
        minute: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun isInFuture(triggerAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return triggerAtMillis > nowMillis + 1_000L
    }

    fun nextRepeatTriggerMillis(
        currentTriggerMillis: Long,
        repeatType: RepeatType,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        if (repeatType == RepeatType.NONE) return null
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = currentTriggerMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Advance until strictly in the future
        var safetyCounter = 0
        while (cal.timeInMillis <= nowMillis + 1_000L && safetyCounter < 400) {
            when (repeatType) {
                RepeatType.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                RepeatType.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                RepeatType.WEEKDAYS -> {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                        cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                    ) {
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                RepeatType.NONE -> return null
            }
            safetyCounter++
        }

        // If today's trigger was already on a weekend for WEEKDAYS, nudge forward
        if (repeatType == RepeatType.WEEKDAYS) {
            while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
            ) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun moveToTomorrow(
        triggerAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val original = Calendar.getInstance(timeZone).apply { timeInMillis = triggerAtMillis }
        val target = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, original.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, original.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return target.timeInMillis
    }

    fun addMinutesRounded(
        minutesToAdd: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.MINUTE, minutesToAdd)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatTime(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val sdf = SimpleDateFormat("h:mm a", locale).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun formatTimeWithSeconds(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val sdf = SimpleDateFormat("h:mm:ss a", locale).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun formatRelativeDate(
        triggerAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val target = Calendar.getInstance(timeZone).apply { timeInMillis = triggerAtMillis }
        val today = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val tomorrow = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }
        val yesterday = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }

        return when {
            isSameDay(target, today) -> "Today"
            isSameDay(target, tomorrow) -> "Tomorrow"
            isSameDay(target, yesterday) -> "Yesterday"
            target.get(Calendar.YEAR) == today.get(Calendar.YEAR) -> {
                SimpleDateFormat("EEE, d MMM", locale).apply { this.timeZone = timeZone }
                    .format(Date(triggerAtMillis))
            }
            else -> {
                SimpleDateFormat("EEE, d MMM yyyy", locale).apply { this.timeZone = timeZone }
                    .format(Date(triggerAtMillis))
            }
        }
    }

    fun formatFullDate(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val sdf = SimpleDateFormat("EEE, d MMM yyyy", locale).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun formatHeaderDate(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val sdf = SimpleDateFormat("EEEE, d MMMM", locale).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun formatCountdown(
        triggerAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val diffMs = triggerAtMillis - nowMillis
        if (diffMs <= 0L) return "Due now"

        val totalSeconds = diffMs / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            days > 0L && hours > 0L -> "In ${days}d ${hours}h"
            days > 0L -> "In ${days}d"
            hours > 0L && minutes > 0L -> "In ${hours}h ${minutes}m"
            hours > 0L -> "In ${hours}h"
            minutes > 0L && seconds > 0L && totalSeconds < 300L -> "In ${minutes}m ${seconds}s"
            minutes > 0L -> "In ${minutes}m"
            else -> "In ${seconds.coerceAtLeast(1L)}s"
        }
    }

    fun formatElapsedDuration(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }

    fun utcDatePickerMillisToLocalYmd(utcMillis: Long): Triple<Int, Int, Int> {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return Triple(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun localYmdToUtcDatePickerMillis(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }
        return utcCal.timeInMillis
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
