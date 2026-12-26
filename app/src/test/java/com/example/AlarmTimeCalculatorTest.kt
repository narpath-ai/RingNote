package com.example

import com.example.alarm.AlarmTimeCalculator
import com.example.data.RepeatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class AlarmTimeCalculatorTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    @Test
    fun buildTriggerMillis_zeroesSecondsAndMillis() {
        val millis = AlarmTimeCalculator.buildTriggerMillis(
            year = 2026,
            monthZeroBased = Calendar.DECEMBER,
            dayOfMonth = 27,
            hourOfDay = 8,
            minute = 30,
            timeZone = utc,
        )
        val cal = Calendar.getInstance(utc).apply { timeInMillis = millis }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
        assertEquals(27, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals(0, cal.get(Calendar.MILLISECOND))
    }

    @Test
    fun isInFuture_validatesPastAndFuture() {
        val now = 1_000_000L
        assertFalse(AlarmTimeCalculator.isInFuture(now, now))
        assertFalse(AlarmTimeCalculator.isInFuture(now + 500L, now))
        assertTrue(AlarmTimeCalculator.isInFuture(now + 60_000L, now))
    }

    @Test
    fun nextRepeatTriggerMillis_noneReturnsNull() {
        val now = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 26, 9, 0, utc)
        assertNull(AlarmTimeCalculator.nextRepeatTriggerMillis(now, RepeatType.NONE, now, utc))
    }

    @Test
    fun nextRepeatTriggerMillis_dailyAdvancesToNextDay() {
        val now = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 26, 9, 0, utc)
        val next = AlarmTimeCalculator.nextRepeatTriggerMillis(now, RepeatType.DAILY, now, utc)
        assertNotNull(next)
        val cal = Calendar.getInstance(utc).apply { timeInMillis = next!! }
        assertEquals(27, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun nextRepeatTriggerMillis_weekdaysSkipsWeekend() {
        // Friday, Dec 25, 2026 -> next weekday must be Monday, Dec 28, 2026
        val friday = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 25, 7, 15, utc)
        val next = AlarmTimeCalculator.nextRepeatTriggerMillis(friday, RepeatType.WEEKDAYS, friday, utc)
        assertNotNull(next)
        val cal = Calendar.getInstance(utc).apply { timeInMillis = next!! }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, cal.get(Calendar.MINUTE))
    }

    @Test
    fun formatRelativeDate_returnsTodayTomorrowAndFormattedDate() {
        val base = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 26, 10, 0, utc)
        val tomorrow = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 27, 10, 0, utc)
        val later = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 30, 10, 0, utc)

        assertEquals("Today", AlarmTimeCalculator.formatRelativeDate(base, base, Locale.US, utc))
        assertEquals("Tomorrow", AlarmTimeCalculator.formatRelativeDate(tomorrow, base, Locale.US, utc))
        assertEquals("Wed, 30 Dec", AlarmTimeCalculator.formatRelativeDate(later, base, Locale.US, utc))
    }

    @Test
    fun formatCountdown_formatsSecondsMinutesHoursDays() {
        val now = 1_000_000L
        assertEquals("Due now", AlarmTimeCalculator.formatCountdown(now - 1_000L, now))
        assertEquals("In 45s", AlarmTimeCalculator.formatCountdown(now + 45_000L, now))
        assertEquals("In 2m 5s", AlarmTimeCalculator.formatCountdown(now + 125_000L, now))
        assertEquals("In 12m", AlarmTimeCalculator.formatCountdown(now + 12 * 60_000L, now))
        assertEquals("In 3h 15m", AlarmTimeCalculator.formatCountdown(now + (3 * 60 + 15) * 60_000L, now))
        assertEquals("In 2d 4h", AlarmTimeCalculator.formatCountdown(now + (52 * 60) * 60_000L, now))
    }

    @Test
    fun moveToTomorrow_keepsOriginalHourAndMinute() {
        val now = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 26, 18, 0, utc)
        val pastMorning = AlarmTimeCalculator.buildTriggerMillis(2026, Calendar.DECEMBER, 26, 7, 45, utc)
        val moved = AlarmTimeCalculator.moveToTomorrow(pastMorning, now, utc)
        val cal = Calendar.getInstance(utc).apply { timeInMillis = moved }
        assertEquals(27, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, cal.get(Calendar.MINUTE))
    }

    @Test
    fun datePickerUtcRoundTrip_preservesYmd() {
        val utcMillis = AlarmTimeCalculator.localYmdToUtcDatePickerMillis(2027, Calendar.JANUARY, 15)
        val (y, m, d) = AlarmTimeCalculator.utcDatePickerMillisToLocalYmd(utcMillis)
        assertEquals(2027, y)
        assertEquals(Calendar.JANUARY, m)
        assertEquals(15, d)
    }
}
