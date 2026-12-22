package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.TimerRangeError
import phaindcrd.presenceforge.domain.TimerScheduleHelper
import java.util.Calendar
import java.util.TimeZone

class TimerScheduleHelperTest {

    @Test
    fun overnightDateTimeRangeIsValid() {
        val tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        val utcStartDay = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(2026, Calendar.DECEMBER, 10, 0, 0, 0)
        }.timeInMillis
        val utcNextDay = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(2026, Calendar.DECEMBER, 11, 0, 0, 0)
        }.timeInMillis

        val startSec = TimerScheduleHelper.combineDateAndTime(utcStartDay, 22, 0, tz)
        val endSec = TimerScheduleHelper.combineDateAndTime(utcNextDay, 2, 0, tz)
        val res = TimerScheduleHelper.validateRange(startSec, endSec)

        assertTrue(res.isValid)
        assertEquals(4L * 3600L, res.durationSec)
        assertEquals(22 to 0, TimerScheduleHelper.extractHourMinute(startSec, tz))
        assertEquals(2 to 0, TimerScheduleHelper.extractHourMinute(endSec, tz))
    }

    @Test
    fun endBeforeOrEqualStartIsRejected() {
        val resEqual = TimerScheduleHelper.validateRange(1700000000L, 1700000000L)
        assertFalse(resEqual.isValid)
        assertEquals(TimerRangeError.END_BEFORE_OR_EQUAL_START, resEqual.error)

        val resBefore = TimerScheduleHelper.validateRange(1700003600L, 1700000000L)
        assertFalse(resBefore.isValid)
        assertEquals(TimerRangeError.END_BEFORE_OR_EQUAL_START, resBefore.error)
    }

    @Test
    fun negativeTimestampIsRejected() {
        val res = TimerScheduleHelper.validateRange(-10L, 100L)
        assertFalse(res.isValid)
        assertEquals(TimerRangeError.NEGATIVE_TIMESTAMP, res.error)
    }

    @Test
    fun toUtcDatePickerMillisPreservesLocalDayInPositiveAndNegativeTimeZones() {
        // 2026-12-22 01:30 in UTC+7 is still 2026-12-21 in UTC
        val vnTz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        val vnLocal = Calendar.getInstance(vnTz).apply {
            clear(); set(2026, Calendar.DECEMBER, 22, 1, 30, 0)
        }.timeInMillis / 1000L
        val utcPickerMillis = TimerScheduleHelper.toUtcDatePickerMillis(vnLocal, vnTz)
        val recombined = TimerScheduleHelper.combineDateAndTime(utcPickerMillis, 1, 30, vnTz)
        assertEquals(vnLocal, recombined)

        // 2026-12-21 22:30 in UTC-8 is already 2026-12-22 in UTC
        val laTz = TimeZone.getTimeZone("America/Los_Angeles")
        val laLocal = Calendar.getInstance(laTz).apply {
            clear(); set(2026, Calendar.DECEMBER, 21, 22, 30, 0)
        }.timeInMillis / 1000L
        val laPickerMillis = TimerScheduleHelper.toUtcDatePickerMillis(laLocal, laTz)
        val laRecombined = TimerScheduleHelper.combineDateAndTime(laPickerMillis, 22, 30, laTz)
        assertEquals(laLocal, laRecombined)
    }
}
