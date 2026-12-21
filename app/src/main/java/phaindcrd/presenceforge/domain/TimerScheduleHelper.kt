package phaindcrd.presenceforge.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class TimerRangeError {
    END_BEFORE_OR_EQUAL_START,
    NEGATIVE_TIMESTAMP
}

data class TimerRangeValidation(
    val isValid: Boolean,
    val error: TimerRangeError? = null,
    val durationSec: Long = 0L
)

/**
 * Timezone-aware Date & Time range helper compatible with minSdk 24.
 * Supports overnight and multi-day spans (e.g. 10/12/2026 22:00 -> 11/12/2026 02:00).
 */
object TimerScheduleHelper {
    fun validateRange(startEpochSec: Long?, endEpochSec: Long?): TimerRangeValidation {
        if (startEpochSec != null && startEpochSec < 0L) {
            return TimerRangeValidation(false, TimerRangeError.NEGATIVE_TIMESTAMP)
        }
        if (endEpochSec != null && endEpochSec < 0L) {
            return TimerRangeValidation(false, TimerRangeError.NEGATIVE_TIMESTAMP)
        }
        if (startEpochSec != null && endEpochSec != null) {
            if (endEpochSec <= startEpochSec) {
                return TimerRangeValidation(false, TimerRangeError.END_BEFORE_OR_EQUAL_START)
            }
            return TimerRangeValidation(true, null, endEpochSec - startEpochSec)
        }
        return TimerRangeValidation(true, null, 0L)
    }

    /**
     * Combines a UTC date-picker midnight millis with local hour/minute into epoch seconds
     * in the given timezone (defaults to device timezone).
     */
    fun combineDateAndTime(
        utcDateMidnightMillis: Long,
        hourOfDay: Int,
        minute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcDateMidnightMillis
        }
        val localCal = Calendar.getInstance(timeZone).apply {
            clear()
            set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                hourOfDay.coerceIn(0, 23),
                minute.coerceIn(0, 59),
                0
            )
        }
        return localCal.timeInMillis / 1000L
    }

    /**
     * Converts a local epoch-second instant to UTC midnight milliseconds for Material3 DatePicker,
     * preserving the local calendar day across positive and negative UTC offsets.
     */
    fun toUtcDatePickerMillis(epochSec: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val localCal = Calendar.getInstance(timeZone).apply { timeInMillis = epochSec * 1000L }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
        }
        return utcCal.timeInMillis
    }

    fun extractHourMinute(epochSec: Long, timeZone: TimeZone = TimeZone.getDefault()): Pair<Int, Int> {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochSec * 1000L }
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    fun formatDateTime(epochSec: Long, locale: Locale = Locale.getDefault(), timeZone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", locale).apply { this.timeZone = timeZone }
        return fmt.format(Date(epochSec * 1000L))
    }

    fun currentTimeZoneLabel(timeZone: TimeZone = TimeZone.getDefault()): String {
        val offsetMin = timeZone.getOffset(System.currentTimeMillis()) / 60_000
        val sign = if (offsetMin >= 0) "+" else "-"
        val absMin = kotlin.math.abs(offsetMin)
        val h = absMin / 60
        val m = absMin % 60
        val offsetStr = if (m == 0) "UTC$sign$h" else String.format(Locale.ROOT, "UTC%s%d:%02d", sign, h, m)
        return "${timeZone.id} ($offsetStr)"
    }
}
