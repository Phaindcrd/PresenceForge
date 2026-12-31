package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.data.db.QuestEntity
import phaindcrd.presenceforge.data.db.QuestPlatform
import phaindcrd.presenceforge.data.db.QuestStatus

enum class CauseCertainty {
    CONFIRMED,
    POSSIBLE,
    UNKNOWN
}

enum class QuestRecoveryAction {
    NONE,
    OPEN_USAGE_ACCESS,
    OPEN_DISCORD,
    RECHECK_SIGNALS,
    RESCHEDULE_SLOT
}

data class QuestDiagnosticIssue(
    val questId: Long,
    val questTitle: String,
    val code: String,
    val certainty: CauseCertainty,
    val summary: String,
    val recoveryHint: String,
    val action: QuestRecoveryAction = QuestRecoveryAction.NONE
)

/**
 * Pure, evidence-based Quest Failure Analyzer.
 * Strictly separates [CauseCertainty.CONFIRMED] causes from [CauseCertainty.POSSIBLE] causes
 * and explicitly reports [CauseCertainty.UNKNOWN] when local evidence cannot determine why
 * Discord has not credited progress.
 */
object QuestFailureAnalyzer {

    fun analyzeQuest(
        quest: QuestEntity,
        targetPackageInstalled: Boolean?,
        usageAccessGranted: Boolean,
        observation: ActivityVerificationSnapshot?,
        nowMs: Long = System.currentTimeMillis()
    ): List<QuestDiagnosticIssue> {
        val issues = mutableListOf<QuestDiagnosticIssue>()
        val status = QuestStatus.fromKey(quest.status)
        val platform = QuestPlatform.fromKey(quest.platform)

        if (status == QuestStatus.DONE || status == QuestStatus.CLAIMED) return emptyList()

        // 1. Confirmed: Expired deadline
        if (quest.expireAt <= nowMs) {
            issues += QuestDiagnosticIssue(
                questId = quest.id,
                questTitle = quest.title,
                code = "QUEST_EXPIRED",
                certainty = CauseCertainty.CONFIRMED,
                summary = "Quest deadline has passed.",
                recoveryHint = "Verify in Discord whether the reward is still claimable, or archive/delete this record.",
                action = QuestRecoveryAction.OPEN_DISCORD
            )
        }

        // 2. Confirmed: Platform observation boundary (PC/Console)
        if (platform == QuestPlatform.PC || platform == QuestPlatform.CONSOLE) {
            issues += QuestDiagnosticIssue(
                questId = quest.id,
                questTitle = quest.title,
                code = "QUEST_NON_ANDROID_PLATFORM",
                certainty = CauseCertainty.CONFIRMED,
                summary = "${platform.label} Quest cannot be observed by Android.",
                recoveryHint = "Complete gameplay directly on ${platform.label} with Discord linked, then confirm manually here.",
                action = QuestRecoveryAction.OPEN_DISCORD
            )
        }

        // 3. Confirmed: Missing target Android application
        val pkg = quest.packageName.trim()
        if (platform == QuestPlatform.ANDROID && pkg.isNotEmpty() && targetPackageInstalled == false) {
            issues += QuestDiagnosticIssue(
                questId = quest.id,
                questTitle = quest.title,
                code = "QUEST_APP_MISSING",
                certainty = CauseCertainty.CONFIRMED,
                summary = "Target Android app \"$pkg\" is not installed.",
                recoveryHint = "Install \"$pkg\" or edit the Quest package name before launching.",
                action = QuestRecoveryAction.RECHECK_SIGNALS
            )
        }

        // 4. Confirmed: Missing Usage Access permission for foreground observation
        if (platform == QuestPlatform.ANDROID && pkg.isNotEmpty() && targetPackageInstalled == true && !usageAccessGranted) {
            issues += QuestDiagnosticIssue(
                questId = quest.id,
                questTitle = quest.title,
                code = "QUEST_USAGE_ACCESS_MISSING",
                certainty = CauseCertainty.CONFIRMED,
                summary = "Usage Access permission is not granted for foreground app observation.",
                recoveryHint = "Grant optional Usage Access in Android Settings, or use the manual local stopwatch.",
                action = QuestRecoveryAction.OPEN_USAGE_ACCESS
            )
        }

        // 5. Confirmed: Missed scheduled window
        if (quest.scheduledEndAt > 0L && quest.scheduledEndAt < nowMs && quest.expireAt > nowMs) {
            issues += QuestDiagnosticIssue(
                questId = quest.id,
                questTitle = quest.title,
                code = "QUEST_MISSED_WINDOW",
                certainty = CauseCertainty.CONFIRMED,
                summary = "Planned session window ended without completion confirmation.",
                recoveryHint = "Auto-reschedule a new non-overlapping slot before the deadline.",
                action = QuestRecoveryAction.RESCHEDULE_SLOT
            )
        }

        // 6. Confirmed: Stale observation
        val flaggedObs = observation?.let { ActivityVerificationMonitor.withStaleFlag(it, nowMs) }
        if (flaggedObs != null && flaggedObs.stale) {
            issues += QuestDiagnosticIssue(
                questId = quest.id,
                questTitle = quest.title,
                code = "QUEST_STALE_OBSERVATION",
                certainty = CauseCertainty.CONFIRMED,
                summary = "Last local activity observation is older than 5 minutes (stale).",
                recoveryHint = "Tap Recheck Signals while the target app is open to capture fresh local state.",
                action = QuestRecoveryAction.RECHECK_SIGNALS
            )
        }

        // 7. Possible: Local timer met target duration, awaiting Discord verification
        val targetSec = quest.requiredMin.coerceAtLeast(1) * 60L
        if (quest.loggedSec >= targetSec) {
            issues += QuestDiagnosticIssue(
                questId = quest.id,
                questTitle = quest.title,
                code = "QUEST_AWAITING_DISCORD_CONFIRM",
                certainty = CauseCertainty.POSSIBLE,
                summary = "Local timer met ${quest.requiredMin}m, but Discord acceptance cannot be verified from Android.",
                recoveryHint = "Open Discord Quests tab to check progress. Ensure the Quest was accepted beforehand and Activity Privacy is enabled.",
                action = QuestRecoveryAction.OPEN_DISCORD
            )
        } else if (status == QuestStatus.NEEDS_ATTENTION || status == QuestStatus.UNKNOWN) {
            // 8. Honest UNKNOWN fallback when no confirmed local cause explains stalled state
            if (issues.isEmpty()) {
                issues += QuestDiagnosticIssue(
                    questId = quest.id,
                    questTitle = quest.title,
                    code = "QUEST_CAUSE_UNKNOWN",
                    certainty = CauseCertainty.UNKNOWN,
                    summary = "No local error detected; remote Discord Quest eligibility or progress status is unknown.",
                    recoveryHint = "Open Discord to verify enrollment and region/account eligibility, then update status manually.",
                    action = QuestRecoveryAction.OPEN_DISCORD
                )
            }
        }

        return issues
    }
}
