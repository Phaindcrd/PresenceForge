package phaindcrd.presenceforge.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.AutomationRuleEntity
import phaindcrd.presenceforge.data.db.TriggerType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Serializable
enum class SchedulerExecutionOutcome {
    SUCCEEDED,
    UNVERIFIED,
    SKIPPED,
    FAILED
}

@Serializable
data class SchedulerExecutionRecord(
    val timestampMs: Long,
    val ruleId: Long? = null,
    val ruleTitle: String = "",
    val outcome: SchedulerExecutionOutcome,
    val reason: String
)

object SchedulerExecutionHistoryCodec {
    const val MAX_RECORDS = 30
    private val compactJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun decode(raw: String): List<SchedulerExecutionRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching { compactJson.decodeFromString<List<SchedulerExecutionRecord>>(raw) }
            .getOrDefault(emptyList())
            .takeLast(MAX_RECORDS)
    }

    fun appendAndEncode(
        current: List<SchedulerExecutionRecord>,
        next: SchedulerExecutionRecord
    ): Pair<List<SchedulerExecutionRecord>, String> {
        val updated = (current + next.copy(
            ruleTitle = next.ruleTitle.trim().take(64),
            reason = next.reason.trim().take(160)
        )).takeLast(MAX_RECORDS)
        return updated to compactJson.encodeToString(updated)
    }
}

enum class ScheduleDay(val code: String, val calendarDay: Int, val shortLabel: String) {
    MON("MON", Calendar.MONDAY, "Mon"),
    TUE("TUE", Calendar.TUESDAY, "Tue"),
    WED("WED", Calendar.WEDNESDAY, "Wed"),
    THU("THU", Calendar.THURSDAY, "Thu"),
    FRI("FRI", Calendar.FRIDAY, "Fri"),
    SAT("SAT", Calendar.SATURDAY, "Sat"),
    SUN("SUN", Calendar.SUNDAY, "Sun");

    fun previous(): ScheduleDay = entries[(ordinal + entries.size - 1) % entries.size]

    companion object {
        val ALL: Set<ScheduleDay> = entries.toSet()
        val WEEKDAYS: Set<ScheduleDay> = setOf(MON, TUE, WED, THU, FRI)
        val WEEKENDS: Set<ScheduleDay> = setOf(SAT, SUN)

        fun fromCode(raw: String): ScheduleDay? =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) }

        fun fromCalendarDay(calendarDay: Int): ScheduleDay? =
            entries.firstOrNull { it.calendarDay == calendarDay }
    }
}

data class ScheduleTransition(
    val epochMs: Long,
    val becomingActive: Boolean
)

/**
 * Pure, backwards-compatible weekly time schedule model stored in [AutomationRuleEntity.triggerParam].
 *
 * Supported formats:
 * - Legacy daily format: `"HH:MM-HH:MM"` (equivalent to all 7 days)
 * - Weekly format: `"MON,TUE,WED,THU,FRI@09:00-17:30"`
 *
 * Cross-midnight intervals (e.g. `FRI@22:00-02:00`) are active from `22:00` on Friday through
 * `02:00` on Saturday morning.
 */
data class PresenceScheduleSpec(
    val days: Set<ScheduleDay>,
    val startMinute: Int,
    val endMinute: Int
) {
    val crossesMidnight: Boolean get() = startMinute > endMinute
    val isEveryDay: Boolean get() = days.size == ScheduleDay.entries.size

    fun isActiveAt(dayOfWeek: ScheduleDay, minuteOfDay: Int): Boolean {
        val m = minuteOfDay.coerceIn(0, 1439)
        return if (!crossesMidnight) {
            dayOfWeek in days && m in startMinute..endMinute
        } else {
            (dayOfWeek in days && m >= startMinute) ||
                (dayOfWeek.previous() in days && m <= endMinute)
        }
    }

    fun isActiveAtEpoch(nowMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        val day = ScheduleDay.fromCalendarDay(cal.get(Calendar.DAY_OF_WEEK)) ?: return false
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return isActiveAt(day, minute)
    }

    fun formatTimeRange(): String = "${formatHhMm(startMinute)}-${formatHhMm(endMinute)}"

    fun formatParam(): String {
        val range = formatTimeRange()
        if (isEveryDay) return range
        val ordered = ScheduleDay.entries.filter { it in days }.joinToString(",") { it.code }
        return "$ordered@$range"
    }

    fun formatDaysSummary(): String = when {
        isEveryDay -> "Every day"
        days == setOf(ScheduleDay.MON, ScheduleDay.TUE, ScheduleDay.WED, ScheduleDay.THU, ScheduleDay.FRI) -> "Weekdays"
        days == setOf(ScheduleDay.SAT, ScheduleDay.SUN) -> "Weekends"
        else -> ScheduleDay.entries.filter { it in days }.joinToString(", ") { it.shortLabel }
    }

    /**
     * Computes the next exact boundary (start or end+1 minute) strictly after [nowMs],
     * respecting [timeZone] and DST transitions cleanly via [Calendar] arithmetic.
     */
    fun computeNextTransition(
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ScheduleTransition? {
        if (days.isEmpty()) return null
        val currentlyActive = isActiveAtEpoch(nowMs, timeZone)
        val candidates = mutableListOf<ScheduleTransition>()

        for (dayOffset in -1..8) {
            val baseCal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMs
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val startDay = ScheduleDay.fromCalendarDay(baseCal.get(Calendar.DAY_OF_WEEK)) ?: continue
            if (startDay !in days) continue

            // Window start candidate
            val startCal = (baseCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, startMinute / 60)
                set(Calendar.MINUTE, startMinute % 60)
            }
            if (startCal.timeInMillis > nowMs) {
                val activeJustBefore = isActiveAtEpoch(startCal.timeInMillis - 60_000L, timeZone)
                val activeAtStart = isActiveAtEpoch(startCal.timeInMillis, timeZone)
                if (!activeJustBefore && activeAtStart) {
                    candidates += ScheduleTransition(startCal.timeInMillis, becomingActive = true)
                }
            }

            // Window end+1 minute candidate (when rule stops matching)
            val endCal = (baseCal.clone() as Calendar).apply {
                if (crossesMidnight) add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, endMinute / 60)
                set(Calendar.MINUTE, endMinute % 60)
                add(Calendar.MINUTE, 1)
            }
            if (endCal.timeInMillis > nowMs) {
                val activeBeforeEnd = isActiveAtEpoch(endCal.timeInMillis - 60_000L, timeZone)
                val activeAfterEnd = isActiveAtEpoch(endCal.timeInMillis, timeZone)
                if (activeBeforeEnd && !activeAfterEnd) {
                    candidates += ScheduleTransition(endCal.timeInMillis, becomingActive = false)
                }
            }
        }

        // Prefer the earliest transition that actually flips the state from [currentlyActive]
        return candidates
            .filter { it.becomingActive != currentlyActive }
            .minByOrNull { it.epochMs }
            ?: candidates.minByOrNull { it.epochMs }
    }

    fun overlapsWith(other: PresenceScheduleSpec): Boolean {
        for (day in ScheduleDay.entries) {
            val aSpans = activeMinuteSpansOnDay(day)
            val bSpans = other.activeMinuteSpansOnDay(day)
            for ((aS, aE) in aSpans) {
                for ((bS, bE) in bSpans) {
                    if (aS <= bE && bS <= aE) return true
                }
            }
        }
        return false
    }

    private fun activeMinuteSpansOnDay(day: ScheduleDay): List<Pair<Int, Int>> = buildList {
        if (!crossesMidnight) {
            if (day in days) add(startMinute to endMinute)
        } else {
            if (day in days) add(startMinute to 1439)
            if (day.previous() in days) add(0 to endMinute)
        }
    }

    companion object {
        fun parse(rawParam: String): PresenceScheduleSpec? {
            val trimmed = rawParam.trim()
            if (trimmed.isEmpty()) return null
            val days: Set<ScheduleDay>
            val timePart: String
            val atIdx = trimmed.indexOf('@')
            if (atIdx >= 0) {
                val daysRaw = trimmed.substring(0, atIdx).trim()
                timePart = trimmed.substring(atIdx + 1).trim()
                if (daysRaw.isEmpty()) return null
                val parsedDays = daysRaw.split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { ScheduleDay.fromCode(it) ?: return null }
                    .toSet()
                if (parsedDays.isEmpty()) return null
                days = parsedDays
            } else {
                days = ScheduleDay.ALL
                timePart = trimmed
            }
            val parts = timePart.split('-')
            if (parts.size != 2) return null
            val start = parseHhMm(parts[0]) ?: return null
            val end = parseHhMm(parts[1]) ?: return null
            return PresenceScheduleSpec(days = days, startMinute = start, endMinute = end)
        }

        fun parseHhMm(raw: String): Int? {
            val parts = raw.trim().split(':')
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            return if (h in 0..23 && m in 0..59) h * 60 + m else null
        }

        fun formatHhMm(minute: Int): String {
            val safe = minute.coerceIn(0, 1439)
            return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
        }

        fun formatTransitionLabel(
            transition: ScheduleTransition,
            nowMs: Long,
            timeZone: TimeZone = TimeZone.getDefault()
        ): String {
            val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
            val targetCal = Calendar.getInstance(timeZone).apply { timeInMillis = transition.epochMs }
            val sameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
                nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
            val fmt = SimpleDateFormat(if (sameDay) "HH:mm" else "EEE HH:mm", Locale.getDefault()).apply {
                this.timeZone = timeZone
            }
            return fmt.format(Date(transition.epochMs))
        }

        /**
         * Returns the IDs of enabled [TriggerType.TIME_SCHEDULE] rules that overlap in weekday/time
         * with at least one other enabled schedule rule.
         */
        fun detectOverlappingRuleIds(rules: List<AutomationRuleEntity>): Set<Long> {
            val parsed = rules
                .filter { it.enabled && it.triggerType == TriggerType.TIME_SCHEDULE.name }
                .mapNotNull { r -> parse(r.triggerParam)?.let { spec -> r.id to spec } }
            val overlapping = mutableSetOf<Long>()
            for (i in parsed.indices) {
                for (j in (i + 1) until parsed.size) {
                    if (parsed[i].second.overlapsWith(parsed[j].second)) {
                        overlapping += parsed[i].first
                        overlapping += parsed[j].first
                    }
                }
            }
            return overlapping
        }

        /**
         * Finds the earliest upcoming boundary transition across all enabled [TriggerType.TIME_SCHEDULE] rules.
         */
        fun computeEarliestNextTransitionMs(
            rules: List<AutomationRuleEntity>,
            nowMs: Long = System.currentTimeMillis(),
            timeZone: TimeZone = TimeZone.getDefault()
        ): Long? = rules
            .asSequence()
            .filter { it.enabled && it.triggerType == TriggerType.TIME_SCHEDULE.name }
            .mapNotNull { parse(it.triggerParam)?.computeNextTransition(nowMs, timeZone)?.epochMs }
            .minOrNull()
    }
}
