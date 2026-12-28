package phaindcrd.presenceforge

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.ConnectedDiscordUser
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.KeeperSnapshot
import phaindcrd.presenceforge.service.UserLookupState

class ActivePresenceStateTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun accountIdentityDistinguishesVerifiedLoadingUnavailableSimulatedAndDisconnected() {
        val user = ConnectedDiscordUser(displayName = "Phai", username = "phaindcrd")

        val disconnected = ActivePresenceStateResolver.resolveAccountIdentity(KeeperSnapshot(status = KeeperPublishStatus.OFF))
        assertEquals(AccountIdentityStatus.DISCONNECTED, disconnected.status)
        assertNull(disconnected.user)

        val simulated = ActivePresenceStateResolver.resolveAccountIdentity(
            KeeperSnapshot(status = KeeperPublishStatus.LIVE, isSimulatedMode = true)
        )
        assertEquals(AccountIdentityStatus.SIMULATED, simulated.status)

        val loading = ActivePresenceStateResolver.resolveAccountIdentity(
            KeeperSnapshot(status = KeeperPublishStatus.LIVE, userLookupState = UserLookupState.LOADING)
        )
        assertEquals(AccountIdentityStatus.LOADING, loading.status)

        val unavailable = ActivePresenceStateResolver.resolveAccountIdentity(
            KeeperSnapshot(status = KeeperPublishStatus.LIVE, userLookupState = UserLookupState.UNAVAILABLE, connectedUser = null)
        )
        assertEquals(AccountIdentityStatus.UNAVAILABLE, unavailable.status)
        assertEquals("", unavailable.displayLabel)

        val verified = ActivePresenceStateResolver.resolveAccountIdentity(
            KeeperSnapshot(status = KeeperPublishStatus.LIVE, userLookupState = UserLookupState.LOADED, connectedUser = user)
        )
        assertEquals(AccountIdentityStatus.VERIFIED, verified.status)
        assertEquals("Phai (@phaindcrd)", verified.displayLabel)

        // Keeps verified identity stable during transient PUBLISHING updates (no flicker)
        val publishingWithUser = ActivePresenceStateResolver.resolveAccountIdentity(
            KeeperSnapshot(status = KeeperPublishStatus.PUBLISHING, connectedUser = user)
        )
        assertEquals(AccountIdentityStatus.VERIFIED, publishingWithUser.status)
        assertEquals(user, publishingWithUser.user)
    }

    @Test
    fun selectedPresetIsNeverLabeledPublishedUnlessConfirmedLive() {
        val offKeeper = KeeperSnapshot(
            status = KeeperPublishStatus.OFF,
            publishedSource = PublishedPresenceSource(PublishedSourceKind.PRESET, "Gaming", presetId = 10L)
        )
        assertEquals(PresetStatusBadge.SELECTED, ActivePresenceStateResolver.resolvePresetBadge(10L, selectedPresetId = 10L, keeper = offKeeper))
        assertEquals(PresetStatusBadge.NONE, ActivePresenceStateResolver.resolvePresetBadge(20L, selectedPresetId = 10L, keeper = offKeeper))
        assertNull(ActivePresenceStateResolver.resolvePublishedSource(offKeeper))

        val livePreset10 = KeeperSnapshot(
            status = KeeperPublishStatus.LIVE,
            publishedActivity = ActivityModel(name = "Ranked"),
            publishedSource = PublishedPresenceSource(PublishedSourceKind.PRESET, "Gaming", presetId = 10L)
        )
        assertEquals(PresetStatusBadge.PUBLISHED, ActivePresenceStateResolver.resolvePresetBadge(10L, selectedPresetId = 20L, keeper = livePreset10))
        assertEquals(PresetStatusBadge.SELECTED, ActivePresenceStateResolver.resolvePresetBadge(20L, selectedPresetId = 20L, keeper = livePreset10))
        assertEquals(PresetStatusBadge.NONE, ActivePresenceStateResolver.resolvePresetBadge(30L, selectedPresetId = 20L, keeper = livePreset10))

        // Automation rule publishing preset 30 marks preset 30 as PUBLISHED even if preset 20 is selected in Studio
        val liveAutoPreset30 = KeeperSnapshot(
            status = KeeperPublishStatus.LIVE,
            publishedActivity = ActivityModel(name = "Night Coding"),
            publishedSource = PublishedPresenceSource(
                kind = PublishedSourceKind.AUTOMATION_RULE,
                profileName = "Night Coding",
                presetId = 30L,
                ruleId = 7L,
                ruleTitle = "Late Night"
            )
        )
        assertEquals(PresetStatusBadge.PUBLISHED, ActivePresenceStateResolver.resolvePresetBadge(30L, selectedPresetId = 20L, keeper = liveAutoPreset30))
        assertEquals(PresetStatusBadge.SELECTED, ActivePresenceStateResolver.resolvePresetBadge(20L, selectedPresetId = 20L, keeper = liveAutoPreset30))
    }

    @Test
    fun automationRuleBadgeDistinguishesPublishedMatchedPendingAndManualOverride() {
        val activeDecision = AutoEvaluationDecision(
            status = AutoEngineStatus.ACTIVE_RULE,
            action = AutoActionKind.PUBLISH_ACTIVITY,
            winningRuleId = 5L,
            winningRuleTitle = "Charging Rule",
            winningPresetId = 12L,
            winningPresetTitle = "Chill Preset"
        )

        val livePublishedRule = KeeperSnapshot(
            status = KeeperPublishStatus.LIVE,
            publishedSource = ActivePresenceStateResolver.fromAutomationDecision(activeDecision)
        )
        assertEquals(RuleStatusBadge.PUBLISHED, ActivePresenceStateResolver.resolveRuleBadge(5L, activeDecision, livePublishedRule))
        assertEquals(RuleStatusBadge.NONE, ActivePresenceStateResolver.resolveRuleBadge(9L, activeDecision, livePublishedRule))

        val disconnectedKeeper = KeeperSnapshot(status = KeeperPublishStatus.OFF)
        assertEquals(RuleStatusBadge.MATCHED_NOT_PUBLISHED, ActivePresenceStateResolver.resolveRuleBadge(5L, activeDecision, disconnectedKeeper))

        val overriddenDecision = AutoEvaluationDecision(
            status = AutoEngineStatus.PAUSED_MANUAL_OVERRIDE,
            ruleDiagnostics = listOf(
                RuleDiagnostic(5L, "Charging Rule", valid = true, matched = true, reasonCode = "MATCH_CHARGING", detail = "Device is charging"),
                RuleDiagnostic(6L, "Other Rule", valid = true, matched = false, reasonCode = "NO_MATCH", detail = "Not matched")
            )
        )
        assertEquals(RuleStatusBadge.PAUSED_OVERRIDE, ActivePresenceStateResolver.resolveRuleBadge(5L, overriddenDecision, disconnectedKeeper))
        assertEquals(RuleStatusBadge.NONE, ActivePresenceStateResolver.resolveRuleBadge(6L, overriddenDecision, disconnectedKeeper))
    }

    @Test
    fun publishedSourceSanitizesLongOrControlNamesAndRoundTripsJson() {
        val dirty = PublishedPresenceSource(
            kind = PublishedSourceKind.AUTOMATION_RULE,
            profileName = "  My\nVery\tLong\u0007" + "x".repeat(120),
            presetId = -3L,
            ruleId = 0L,
            ruleTitle = "Rule\r\nTitle"
        )
        val clean = dirty.sanitized()
        assertTrue(clean.profileName.length <= PublishedPresenceSource.MAX_LABEL_LEN)
        assertFalse(clean.profileName.contains('\n'))
        assertFalse(clean.profileName.contains('\u0007'))
        assertNull(clean.presetId)
        assertNull(clean.ruleId)
        assertEquals("Rule Title", clean.ruleTitle)

        val encoded = json.encodeToString(clean)
        val decoded = json.decodeFromString<PublishedPresenceSource>(encoded)
        assertEquals(clean, decoded)
    }

    @Test
    fun previewStatusBadgeHandlesAnchoredTimestampsAndAllKeeperTransitions() {
        val countUpDraft = ActivityModel(
            name = "PresenceForge",
            details = "Editing",
            timeMode = phaindcrd.presenceforge.engine.TimeMode.COUNT_UP_NOW,
            startEpoch = null,
            endEpoch = null
        )
        val countUpPublished = countUpDraft.copy(startEpoch = 1_760_000_000L)

        // Anchored session timestamps must NOT trigger false EDITED state
        assertFalse(ActivePresenceStateResolver.hasUnpublishedEdits(countUpDraft, countUpPublished))
        assertEquals(
            PreviewStatusBadge.LIVE,
            ActivePresenceStateResolver.resolvePreviewBadge(
                keeper = KeeperSnapshot(
                    status = KeeperPublishStatus.LIVE,
                    publishedActivity = countUpPublished
                ),
                draft = countUpDraft
            )
        )

        // Real text edit MUST trigger EDITED state
        val editedDraft = countUpDraft.copy(details = "Updated text")
        assertTrue(ActivePresenceStateResolver.hasUnpublishedEdits(editedDraft, countUpPublished))
        assertEquals(
            PreviewStatusBadge.EDITED,
            ActivePresenceStateResolver.resolvePreviewBadge(
                keeper = KeeperSnapshot(
                    status = KeeperPublishStatus.LIVE,
                    publishedActivity = countUpPublished
                ),
                draft = editedDraft
            )
        )

        // Countdown anchored endEpoch must also NOT trigger false EDITED
        val countdownDraft = ActivityModel(
            name = "Sprint",
            timeMode = phaindcrd.presenceforge.engine.TimeMode.COUNTDOWN_DURATION,
            durationSec = 1800L
        )
        val countdownPublished = countdownDraft.copy(endEpoch = 1_760_001_800L)
        assertFalse(ActivePresenceStateResolver.hasUnpublishedEdits(countdownDraft, countdownPublished))

        // Transient & error keeper states map cleanly without flickering back to PREVIEW
        assertEquals(
            PreviewStatusBadge.SYNCING,
            ActivePresenceStateResolver.resolvePreviewBadge(
                KeeperSnapshot(status = KeeperPublishStatus.PUBLISHING, publishedActivity = countUpPublished),
                countUpDraft
            )
        )
        assertEquals(
            PreviewStatusBadge.SYNCING,
            ActivePresenceStateResolver.resolvePreviewBadge(
                KeeperSnapshot(status = KeeperPublishStatus.CONNECTING),
                countUpDraft
            )
        )
        assertEquals(
            PreviewStatusBadge.PAUSED,
            ActivePresenceStateResolver.resolvePreviewBadge(
                KeeperSnapshot(status = KeeperPublishStatus.PAUSED),
                countUpDraft
            )
        )
        assertEquals(
            PreviewStatusBadge.ERROR,
            ActivePresenceStateResolver.resolvePreviewBadge(
                KeeperSnapshot(status = KeeperPublishStatus.ERROR, statusMessage = "Timeout"),
                countUpDraft
            )
        )
        assertEquals(
            PreviewStatusBadge.PREVIEW,
            ActivePresenceStateResolver.resolvePreviewBadge(
                KeeperSnapshot(status = KeeperPublishStatus.OFF),
                countUpDraft
            )
        )
        assertEquals(
            PreviewStatusBadge.PRESET,
            ActivePresenceStateResolver.resolvePreviewBadge(
                KeeperSnapshot(status = KeeperPublishStatus.LIVE, publishedActivity = countUpPublished),
                countUpDraft,
                isPresetPreview = true
            )
        )
    }
}
