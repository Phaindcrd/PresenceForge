package phaindcrd.presenceforge.domain

import kotlinx.serialization.Serializable
import phaindcrd.presenceforge.engine.ConnectedDiscordUser
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.KeeperSnapshot
import phaindcrd.presenceforge.service.UserLookupState

@Serializable
enum class PublishedSourceKind {
    MANUAL_DRAFT,
    PRESET,
    TEMPLATE,
    AUTOMATION_RULE,
    AUTOMATION_NOW_PLAYING,
    AUTOMATION_ROTATION,
    AUTOMATION_FALLBACK
}

/**
 * Identifies the local profile, preset, template, or automation rule whose activity was
 * published to Discord. Distinct from the Discord account handle (which comes solely from
 * the official Discord Social SDK `Client::GetDiscordClientConnectedUser`).
 */
@Serializable
data class PublishedPresenceSource(
    val kind: PublishedSourceKind = PublishedSourceKind.MANUAL_DRAFT,
    val profileName: String = "",
    val presetId: Long? = null,
    val ruleId: Long? = null,
    val ruleTitle: String = ""
) {
    fun sanitized(): PublishedPresenceSource = copy(
        profileName = cleanLabel(profileName, MAX_LABEL_LEN),
        presetId = presetId?.takeIf { it > 0L },
        ruleId = ruleId?.takeIf { it > 0L },
        ruleTitle = cleanLabel(ruleTitle, MAX_LABEL_LEN)
    )

    companion object {
        const val MAX_LABEL_LEN = 80
        private val controlOrWhitespaceRegex = Regex("[\\r\\n\\t]+")

        private fun cleanLabel(raw: String, maxLen: Int): String =
            raw.replace(controlOrWhitespaceRegex, " ")
                .filterNot { it.isISOControl() }
                .trim()
                .take(maxLen)
    }
}

enum class AccountIdentityStatus {
    DISCONNECTED,
    SIMULATED,
    LOADING,
    VERIFIED,
    UNAVAILABLE
}

data class AccountIdentityInfo(
    val status: AccountIdentityStatus,
    val user: ConnectedDiscordUser? = null
) {
    val displayLabel: String
        get() = user?.formattedLabel.orEmpty()
}

/**
 * Explicit badge state for a saved preset card in Library.
 * A preset is ONLY labeled [PUBLISHED] when PresenceKeeperService confirms [KeeperPublishStatus.LIVE]
 * for that exact preset ID — never merely because it is loaded in the Studio editor.
 */
enum class PresetStatusBadge {
    PUBLISHED,
    SELECTED,
    NONE
}

/**
 * Explicit status badge for an automation rule card.
 * Distinguishes a rule whose output is actively confirmed LIVE on Discord from a rule that
 * matched in evaluation while Discord is still disconnected/paused or overridden.
 */
enum class RuleStatusBadge {
    PUBLISHED,
    MATCHED_NOT_PUBLISHED,
    PAUSED_OVERRIDE,
    NONE
}

/**
 * Deterministic status badge for the Studio Live Preview card.
 * Prevents false `EDITED` states caused by session-anchored `COUNT_UP_NOW` / `COUNTDOWN_DURATION`
 * timestamps and avoids flickering back to `PREVIEW` during `CONNECTING` / `PUBLISHING` / `ERROR`.
 */
enum class PreviewStatusBadge {
    LIVE,
    EDITED,
    SYNCING,
    PAUSED,
    ERROR,
    PREVIEW,
    PRESET
}

object ActivePresenceStateResolver {

    /**
     * Normalizes ephemeral session-anchored timestamps before comparing a Studio draft against
     * the currently published [ActivityModel], so publishing a `COUNT_UP_NOW` or
     * `COUNTDOWN_DURATION` presence immediately reports `LIVE` instead of `EDITED`.
     */
    private fun normalizeForEditComparison(model: phaindcrd.presenceforge.engine.ActivityModel): phaindcrd.presenceforge.engine.ActivityModel =
        when (model.timeMode) {
            phaindcrd.presenceforge.engine.TimeMode.COUNT_UP_NOW -> model.copy(startEpoch = null, endEpoch = null)
            phaindcrd.presenceforge.engine.TimeMode.COUNTDOWN_DURATION,
            phaindcrd.presenceforge.engine.TimeMode.LOOPING -> model.copy(startEpoch = null, endEpoch = null)
            else -> model
        }

    fun hasUnpublishedEdits(
        draft: phaindcrd.presenceforge.engine.ActivityModel,
        published: phaindcrd.presenceforge.engine.ActivityModel?
    ): Boolean {
        if (published == null) return false
        return normalizeForEditComparison(draft) != normalizeForEditComparison(published)
    }

    fun resolvePreviewBadge(
        keeper: KeeperSnapshot,
        draft: phaindcrd.presenceforge.engine.ActivityModel,
        isPresetPreview: Boolean = false
    ): PreviewStatusBadge {
        if (isPresetPreview) return PreviewStatusBadge.PRESET
        return when (keeper.status) {
            KeeperPublishStatus.LIVE ->
                if (hasUnpublishedEdits(draft, keeper.publishedActivity)) PreviewStatusBadge.EDITED
                else PreviewStatusBadge.LIVE
            KeeperPublishStatus.CONNECTING,
            KeeperPublishStatus.PUBLISHING,
            KeeperPublishStatus.CLEARING -> PreviewStatusBadge.SYNCING
            KeeperPublishStatus.PAUSED -> PreviewStatusBadge.PAUSED
            KeeperPublishStatus.ERROR -> PreviewStatusBadge.ERROR
            KeeperPublishStatus.OFF -> PreviewStatusBadge.PREVIEW
        }
    }

    /**
     * Resolves the honest Discord account identity state from [KeeperSnapshot] and an optional
     * verified OAuth2 (`scope=identify`) linked profile for the active Application ID.
     * Never invents or guesses a Discord account when neither SDK IPC nor OAuth2 is verified.
     */
    fun resolveAccountIdentity(
        keeper: KeeperSnapshot,
        linkedAccount: ConnectedDiscordUser? = null
    ): AccountIdentityInfo {
        if (keeper.isSimulatedMode && keeper.status != KeeperPublishStatus.OFF) {
            return AccountIdentityInfo(AccountIdentityStatus.SIMULATED)
        }
        val ipcUser = keeper.connectedUser
        if (ipcUser != null) {
            return AccountIdentityInfo(AccountIdentityStatus.VERIFIED, ipcUser)
        }
        if (linkedAccount != null) {
            return AccountIdentityInfo(AccountIdentityStatus.VERIFIED, linkedAccount)
        }
        return when (keeper.status) {
            KeeperPublishStatus.OFF,
            KeeperPublishStatus.PAUSED,
            KeeperPublishStatus.CLEARING -> AccountIdentityInfo(AccountIdentityStatus.DISCONNECTED)
            KeeperPublishStatus.CONNECTING,
            KeeperPublishStatus.PUBLISHING -> AccountIdentityInfo(AccountIdentityStatus.LOADING)
            KeeperPublishStatus.ERROR -> AccountIdentityInfo(AccountIdentityStatus.UNAVAILABLE)
            KeeperPublishStatus.LIVE -> {
                if (keeper.userLookupState == UserLookupState.LOADING) {
                    AccountIdentityInfo(AccountIdentityStatus.LOADING)
                } else {
                    AccountIdentityInfo(AccountIdentityStatus.UNAVAILABLE)
                }
            }
        }
    }

    /**
     * Returns the confirmed published profile/source ONLY when [KeeperSnapshot.status] is [KeeperPublishStatus.LIVE].
     */
    fun resolvePublishedSource(keeper: KeeperSnapshot): PublishedPresenceSource? {
        if (keeper.status != KeeperPublishStatus.LIVE) return null
        val src = keeper.publishedSource?.sanitized()
        if (src != null) {
            if (src.profileName.isNotBlank() || src.ruleTitle.isNotBlank()) return src
            val fallbackName = keeper.publishedActivity?.name.orEmpty().trim()
            return src.copy(profileName = fallbackName).sanitized()
        }
        val actName = keeper.publishedActivity?.name.orEmpty().trim()
        return PublishedPresenceSource(
            kind = PublishedSourceKind.MANUAL_DRAFT,
            profileName = actName
        ).sanitized()
    }

    /**
     * Resolves whether a saved preset is currently confirmed published to Discord, merely selected
     * in Studio for editing, or neither.
     */
    fun resolvePresetBadge(
        presetId: Long,
        selectedPresetId: Long?,
        keeper: KeeperSnapshot
    ): PresetStatusBadge {
        if (presetId <= 0L) return PresetStatusBadge.NONE
        val published = resolvePublishedSource(keeper)
        if (published?.presetId == presetId) {
            return PresetStatusBadge.PUBLISHED
        }
        if (selectedPresetId != null && selectedPresetId == presetId) {
            return PresetStatusBadge.SELECTED
        }
        return PresetStatusBadge.NONE
    }

    /**
     * Resolves whether an automation rule is currently winning AND published to Discord,
     * matched by the engine while Discord is not live, or superseded by manual override.
     */
    fun resolveRuleBadge(
        ruleId: Long,
        decision: AutoEvaluationDecision,
        keeper: KeeperSnapshot
    ): RuleStatusBadge {
        if (ruleId <= 0L) return RuleStatusBadge.NONE
        if (decision.status == AutoEngineStatus.PAUSED_MANUAL_OVERRIDE) {
            val matched = decision.ruleDiagnostics.any { it.ruleId == ruleId && it.matched }
            return if (matched) RuleStatusBadge.PAUSED_OVERRIDE else RuleStatusBadge.NONE
        }
        if (decision.status == AutoEngineStatus.ACTIVE_RULE && decision.winningRuleId == ruleId) {
            val published = resolvePublishedSource(keeper)
            return if (published?.kind == PublishedSourceKind.AUTOMATION_RULE && published.ruleId == ruleId) {
                RuleStatusBadge.PUBLISHED
            } else {
                RuleStatusBadge.MATCHED_NOT_PUBLISHED
            }
        }
        return RuleStatusBadge.NONE
    }

    /**
     * Builds a sanitized [PublishedPresenceSource] from an automation engine publish decision.
     */
    fun fromAutomationDecision(decision: AutoEvaluationDecision): PublishedPresenceSource = when (decision.status) {
        AutoEngineStatus.ACTIVE_RULE -> PublishedPresenceSource(
            kind = PublishedSourceKind.AUTOMATION_RULE,
            profileName = decision.winningPresetTitle.orEmpty().ifBlank { decision.targetActivity?.name.orEmpty() },
            presetId = decision.winningPresetId,
            ruleId = decision.winningRuleId,
            ruleTitle = decision.winningRuleTitle.orEmpty()
        ).sanitized()
        AutoEngineStatus.ACTIVE_NOW_PLAYING -> PublishedPresenceSource(
            kind = PublishedSourceKind.AUTOMATION_NOW_PLAYING,
            profileName = decision.targetActivity?.details.orEmpty().ifBlank { decision.targetActivity?.name.orEmpty() }
        ).sanitized()
        AutoEngineStatus.ACTIVE_ROTATION -> PublishedPresenceSource(
            kind = PublishedSourceKind.AUTOMATION_ROTATION,
            profileName = decision.winningPresetTitle.orEmpty().ifBlank { decision.targetActivity?.name.orEmpty() },
            presetId = decision.winningPresetId
        ).sanitized()
        AutoEngineStatus.FALLBACK_APPLIED -> PublishedPresenceSource(
            kind = PublishedSourceKind.AUTOMATION_FALLBACK,
            profileName = decision.winningPresetTitle.orEmpty().ifBlank { decision.targetActivity?.name.orEmpty() },
            presetId = decision.winningPresetId
        ).sanitized()
        else -> PublishedPresenceSource(
            kind = PublishedSourceKind.MANUAL_DRAFT,
            profileName = decision.targetActivity?.name.orEmpty()
        ).sanitized()
    }
}
