package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.data.db.QuestEntity
import phaindcrd.presenceforge.data.db.QuestPlatform
import phaindcrd.presenceforge.data.db.QuestStatus

enum class QuestConflictKind {
    OVERLAPPING_TIME_WINDOW,
    INCOMPATIBLE_CONCURRENT_APPS
}

data class QuestScheduleConflict(
    val questAId: Long,
    val questATitle: String,
    val questBId: Long,
    val questBTitle: String,
    val kind: QuestConflictKind,
    val explanation: String
)

data class PlannedQuestSlot(
    val questId: Long,
    val title: String,
    val startAtMs: Long,
    val endAtMs: Long,
    val remainingMin: Int,
    val isMissedWindow: Boolean,
    val requiresManualAction: Boolean,
    val urgencyRank: Int
)

data class MultiQuestSchedulePlan(
    val plannedSlots: List<PlannedQuestSlot>,
    val conflicts: List<QuestScheduleConflict>,
    val missedQuestIds: Set<Long>
)

/**
 * Multi-Quest Scheduler kept logically independent from Rich Presence scheduling so Quest
 * workflows can never overwrite or disable a user's Rich Presence rules.
 */
object MultiQuestScheduler {
    private const val BUFFER_BETWEEN_SESSIONS_MS = 5L * 60_000L

    fun analyzePlan(
        quests: List<QuestEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): MultiQuestSchedulePlan {
        val active = quests.filter { q ->
            val st = QuestStatus.fromKey(q.status)
            st != QuestStatus.DONE && st != QuestStatus.CLAIMED && q.expireAt > nowMs
        }

        val scheduled = active.filter { it.scheduledStartAt > 0L && it.scheduledEndAt > it.scheduledStartAt }
            .sortedBy { it.scheduledStartAt }

        val conflicts = mutableListOf<QuestScheduleConflict>()
        for (i in scheduled.indices) {
            for (j in (i + 1) until scheduled.size) {
                val a = scheduled[i]
                val b = scheduled[j]
                if (a.scheduledStartAt < b.scheduledEndAt && b.scheduledStartAt < a.scheduledEndAt) {
                    val differentGames = !a.game.equals(b.game, ignoreCase = true) ||
                        (a.packageName.isNotBlank() && b.packageName.isNotBlank() && !a.packageName.equals(b.packageName, ignoreCase = true))
                    val kind = if (differentGames) {
                        QuestConflictKind.INCOMPATIBLE_CONCURRENT_APPS
                    } else {
                        QuestConflictKind.OVERLAPPING_TIME_WINDOW
                    }
                    conflicts += QuestScheduleConflict(
                        questAId = a.id,
                        questATitle = a.title,
                        questBId = b.id,
                        questBTitle = b.title,
                        kind = kind,
                        explanation = if (differentGames) {
                            "Overlapping session for different games (${a.game.ifBlank { a.title }} vs ${b.game.ifBlank { b.title }}) - cannot run both simultaneously."
                        } else {
                            "Scheduled windows overlap; reschedule one Quest to avoid conflicts."
                        }
                    )
                }
            }
        }

        val missedIds = scheduled
            .filter { it.scheduledEndAt < nowMs }
            .map { it.id }
            .toSet()

        val sortedByUrgency = scheduled.sortedWith(
            compareBy<QuestEntity> { it.expireAt }
                .thenBy { it.scheduledStartAt }
                .thenBy { it.id }
        )

        val slots = sortedByUrgency.mapIndexed { idx, q ->
            val remSec = (q.requiredMin.coerceAtLeast(1) * 60L - q.loggedSec).coerceAtLeast(60L)
            val platform = QuestPlatform.fromKey(q.platform)
            PlannedQuestSlot(
                questId = q.id,
                title = q.title,
                startAtMs = q.scheduledStartAt,
                endAtMs = q.scheduledEndAt,
                remainingMin = ((remSec + 59L) / 60L).toInt(),
                isMissedWindow = q.id in missedIds,
                requiresManualAction = platform != QuestPlatform.ANDROID || q.packageName.isBlank(),
                urgencyRank = idx + 1
            )
        }

        return MultiQuestSchedulePlan(
            plannedSlots = slots,
            conflicts = conflicts,
            missedQuestIds = missedIds
        )
    }

    /**
     * Suggests non-overlapping sequential start/end windows for all active unscheduled (or missed)
     * Quests ordered by soonest deadline first, respecting a 5-minute buffer between sessions.
     */
    fun suggestNonOverlappingSlots(
        quests: List<QuestEntity>,
        startFromMs: Long = System.currentTimeMillis() + 5L * 60_000L
    ): Map<Long, Pair<Long, Long>> {
        val candidates = quests
            .filter { q ->
                val st = QuestStatus.fromKey(q.status)
                st != QuestStatus.DONE && st != QuestStatus.CLAIMED && q.expireAt > startFromMs
            }
            .sortedWith(compareBy<QuestEntity> { it.expireAt }.thenBy { it.requiredMin }.thenBy { it.id })

        var cursor = startFromMs
        val result = LinkedHashMap<Long, Pair<Long, Long>>()
        for (q in candidates) {
            val remMin = ((q.requiredMin.coerceAtLeast(1) * 60L - q.loggedSec).coerceAtLeast(60L) + 59L) / 60L
            val durationMs = remMin.coerceIn(5L, 240L) * 60_000L
            val slotStart = cursor
            val slotEnd = slotStart + durationMs
            if (slotEnd <= q.expireAt) {
                result[q.id] = slotStart to slotEnd
                cursor = slotEnd + BUFFER_BETWEEN_SESSIONS_MS
            }
        }
        return result
    }
}
