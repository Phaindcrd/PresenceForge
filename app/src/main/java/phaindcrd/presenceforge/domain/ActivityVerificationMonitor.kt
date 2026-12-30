package phaindcrd.presenceforge.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.QuestEntity
import phaindcrd.presenceforge.data.db.QuestPlatform
import phaindcrd.presenceforge.data.db.QuestStatus

/**
 * Strict separation of local observation tiers versus authoritative Discord completion.
 * Locally observed Android activity NEVER upgrades to [DISCORD_COMPLETION_CONFIRMED] automatically.
 */
@Serializable
enum class VerificationLevel(val label: String) {
    UNAVAILABLE("Unavailable"),
    APP_DETECTED("Application Detected"),
    ACTIVITY_OBSERVED("Activity Observed"),
    REQUIREMENT_POTENTIALLY_SATISFIED("Requirement Potentially Satisfied"),
    DISCORD_COMPLETION_CONFIRMED("Discord Completion Confirmed")
}

@Serializable
data class ActivityVerificationSnapshot(
    val level: VerificationLevel = VerificationLevel.UNAVAILABLE,
    val source: String = "none",
    val observedAtMs: Long = 0L,
    val note: String = "",
    val stale: Boolean = false
)

data class LocalActivitySignalInput(
    val quest: QuestEntity,
    val targetPackageInstalled: Boolean?,
    val usageAccessGranted: Boolean,
    val foregroundPackage: String?,
    val activeLocalTimerQuestId: Long,
    val activeLocalTimerElapsedSec: Long,
    val nowMs: Long = System.currentTimeMillis()
)

/**
 * Evaluates permission-based local Android signals cleanly without collecting unrelated usage data
 * or claiming that local signals prove Discord Quest completion.
 */
object ActivityVerificationMonitor {
    const val STALE_THRESHOLD_MS = 5L * 60_000L
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun evaluate(input: LocalActivitySignalInput): ActivityVerificationSnapshot {
        val q = input.quest
        val status = QuestStatus.fromKey(q.status)
        val platform = QuestPlatform.fromKey(q.platform)

        // Authoritative completion ONLY when explicitly confirmed by the user
        if (status == QuestStatus.DONE || status == QuestStatus.CLAIMED) {
            return ActivityVerificationSnapshot(
                level = VerificationLevel.DISCORD_COMPLETION_CONFIRMED,
                source = "user-confirmed",
                observedAtMs = input.nowMs,
                note = "User confirmed completion in Discord (${status.label})."
            )
        }

        val targetSec = q.requiredMin.coerceAtLeast(1) * 60L
        val effectiveElapsed = if (input.activeLocalTimerQuestId == q.id) {
            maxOf(q.loggedSec, input.activeLocalTimerElapsedSec)
        } else {
            q.loggedSec
        }

        // Local duration threshold met — explicitly NOT proof of Discord acceptance
        if (effectiveElapsed >= targetSec) {
            return ActivityVerificationSnapshot(
                level = VerificationLevel.REQUIREMENT_POTENTIALLY_SATISFIED,
                source = "local-timer",
                observedAtMs = input.nowMs,
                note = "Local timer reached ${effectiveElapsed / 60}/${q.requiredMin}m. Check Discord to verify acceptance."
            )
        }

        // PC / Console quests cannot be inspected by Android directly
        if (platform == QuestPlatform.PC || platform == QuestPlatform.CONSOLE) {
            return if (input.activeLocalTimerQuestId == q.id) {
                ActivityVerificationSnapshot(
                    level = VerificationLevel.ACTIVITY_OBSERVED,
                    source = "local-manual-timer",
                    observedAtMs = input.nowMs,
                    note = "Manual timer active. ${platform.label} gameplay cannot be inspected by Android."
                )
            } else {
                ActivityVerificationSnapshot(
                    level = VerificationLevel.UNAVAILABLE,
                    source = "platform-boundary",
                    observedAtMs = input.nowMs,
                    note = "${platform.label} activity cannot be observed on Android (desktop companion required)."
                )
            }
        }

        val pkg = q.packageName.trim()
        if (pkg.isNotEmpty() && input.usageAccessGranted && !input.foregroundPackage.isNullOrBlank() &&
            input.foregroundPackage.equals(pkg, ignoreCase = true)
        ) {
            return ActivityVerificationSnapshot(
                level = VerificationLevel.ACTIVITY_OBSERVED,
                source = "android-usage-stats",
                observedAtMs = input.nowMs,
                note = "Target app \"$pkg\" observed in foreground via Usage Access."
            )
        }

        if (input.activeLocalTimerQuestId == q.id) {
            return ActivityVerificationSnapshot(
                level = VerificationLevel.ACTIVITY_OBSERVED,
                source = "local-timer",
                observedAtMs = input.nowMs,
                note = "Local Quest timer running (${effectiveElapsed / 60}m / ${q.requiredMin}m)."
            )
        }

        if (pkg.isNotEmpty() && input.targetPackageInstalled == true) {
            return ActivityVerificationSnapshot(
                level = VerificationLevel.APP_DETECTED,
                source = "android-package-manager",
                observedAtMs = input.nowMs,
                note = if (input.usageAccessGranted) {
                    "App \"$pkg\" is installed (not currently in foreground)."
                } else {
                    "App \"$pkg\" is installed. Grant Usage Access to observe foreground activity."
                }
            )
        }

        if (pkg.isNotEmpty() && input.targetPackageInstalled == false) {
            return ActivityVerificationSnapshot(
                level = VerificationLevel.UNAVAILABLE,
                source = "android-package-manager",
                observedAtMs = input.nowMs,
                note = "Target app \"$pkg\" is not installed on this device."
            )
        }

        return ActivityVerificationSnapshot(
            level = VerificationLevel.UNAVAILABLE,
            source = "manual-only",
            observedAtMs = input.nowMs,
            note = "No Android package linked; use the local timer or confirm progress manually."
        )
    }

    fun withStaleFlag(snapshot: ActivityVerificationSnapshot, nowMs: Long = System.currentTimeMillis()): ActivityVerificationSnapshot {
        if (snapshot.observedAtMs <= 0L || snapshot.level == VerificationLevel.DISCORD_COMPLETION_CONFIRMED) {
            return snapshot
        }
        val isStale = (nowMs - snapshot.observedAtMs) > STALE_THRESHOLD_MS
        return snapshot.copy(stale = isStale)
    }

    fun encode(snapshot: ActivityVerificationSnapshot): String = json.encodeToString(snapshot)

    fun decode(raw: String): ActivityVerificationSnapshot? {
        if (raw.isBlank()) return null
        return runCatching { json.decodeFromString<ActivityVerificationSnapshot>(raw) }.getOrNull()
    }
}
