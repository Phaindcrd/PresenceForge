package phaindcrd.presenceforge

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.data.db.AutomationRuleEntity
import phaindcrd.presenceforge.data.db.PresetEntity
import phaindcrd.presenceforge.data.db.TriggerType
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.service.NowPlayingInfo

class AutoPresenceRuleEngineTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun preset(id: Long, title: String, name: String = title): PresetEntity = PresetEntity(
        id = id,
        title = title,
        activityJson = json.encodeToString(ActivityModel(name = name, details = "Details $title", state = "Active")),
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L
    )

    @Test
    fun selectsHighestPriorityRuleAndUsesLowerIdAsDeterministicTieBreaker() {
        val p1 = preset(1L, "Charging Preset")
        val p2 = preset(2L, "Audio Preset")
        val p3 = preset(3L, "High Prio Audio")

        val rulesEqualPrio = listOf(
            AutomationRuleEntity(id = 10L, title = "Audio", triggerType = TriggerType.AUDIO_OUTPUT.name, triggerParam = "", presetId = 2L, priority = 10, enabled = true),
            AutomationRuleEntity(id = 4L, title = "Charging", triggerType = TriggerType.CHARGING.name, triggerParam = "", presetId = 1L, priority = 10, enabled = true)
        )
        val snap = TriggerSnapshot(isCharging = true, externalAudioConnected = true)
        val tieResult = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = rulesEqualPrio,
            presets = listOf(p1, p2, p3),
            snapshot = snap
        )
        assertEquals(AutoEngineStatus.ACTIVE_RULE, tieResult.status)
        assertEquals(4L, tieResult.winningRuleId) // lower id wins tie deterministically
        assertTrue(tieResult.shouldApply)

        val withHigher = rulesEqualPrio + AutomationRuleEntity(
            id = 99L, title = "Top Audio", triggerType = TriggerType.AUDIO_OUTPUT.name, triggerParam = "", presetId = 3L, priority = 50, enabled = true
        )
        val prioResult = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = withHigher,
            presets = listOf(p1, p2, p3),
            snapshot = snap
        )
        assertEquals(99L, prioResult.winningRuleId)
        assertEquals("High Prio Audio", prioResult.targetActivity?.name)
    }

    @Test
    fun respectsDisabledAutomationManualOverrideAndPayloadDeduplication() {
        val p1 = preset(1L, "Work")
        val rule = AutomationRuleEntity(id = 1L, title = "Charge", triggerType = TriggerType.CHARGING.name, triggerParam = "", presetId = 1L, priority = 10, enabled = true)
        val snap = TriggerSnapshot(isCharging = true)

        val off = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = false),
            rules = listOf(rule),
            presets = listOf(p1),
            snapshot = snap
        )
        assertEquals(AutoEngineStatus.DISABLED, off.status)
        assertFalse(off.shouldApply)

        val overridden = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = listOf(rule),
            presets = listOf(p1),
            snapshot = snap,
            manualOverride = ManualOverrideState(active = true, setAtMs = 1000L, reason = "Manual apply"),
            nowMs = 2000L
        )
        assertEquals(AutoEngineStatus.PAUSED_MANUAL_OVERRIDE, overridden.status)
        assertFalse(overridden.shouldApply)

        // First evaluation applies; second with identical payload signature deduplicates
        val first = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = listOf(rule),
            presets = listOf(p1),
            snapshot = snap
        )
        assertTrue(first.shouldApply)
        assertNotNull(first.payloadSignature)

        val second = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = listOf(rule),
            presets = listOf(p1),
            snapshot = snap,
            lastAppliedSignature = first.payloadSignature
        )
        assertEquals(AutoEngineStatus.ACTIVE_RULE, second.status)
        assertFalse(second.shouldApply)
    }

    @Test
    fun distinguishesMissingPermissionAndUnavailableDataFromInactiveTriggerBeforeApplyingFallback() {
        val p1 = preset(1L, "App Preset")
        val pDefault = preset(2L, "Default Fallback")
        val fgRule = AutomationRuleEntity(
            id = 1L, title = "Spotify", triggerType = TriggerType.FOREGROUND_APP.name,
            triggerParam = "com.spotify.music", presetId = 1L, priority = 10, enabled = true
        )

        // Permission revoked MUST NOT trigger CLEAR_PRESENCE fallback
        val missingPerm = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true, fallbackPolicy = FallbackPolicy.CLEAR_PRESENCE),
            rules = listOf(fgRule),
            presets = listOf(p1, pDefault),
            snapshot = TriggerSnapshot(foregroundAppState = TriggerReadState.PERMISSION_MISSING)
        )
        assertEquals(AutoEngineStatus.MISSING_PERMISSION, missingPerm.status)
        assertEquals(AutoActionKind.NONE, missingPerm.action)
        assertFalse(missingPerm.shouldApply)

        // Transient unavailable/error data MUST NOT clear presence
        val unavailable = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true, fallbackPolicy = FallbackPolicy.CLEAR_PRESENCE),
            rules = listOf(fgRule),
            presets = listOf(p1, pDefault),
            snapshot = TriggerSnapshot(foregroundAppState = TriggerReadState.UNAVAILABLE)
        )
        assertEquals(AutoEngineStatus.WAITING_FOR_DATA, unavailable.status)
        assertEquals(AutoActionKind.NONE, unavailable.action)

        // Clean read where app does NOT match applies configured fallback policy
        val inactiveSnap = TriggerSnapshot(foregroundAppState = TriggerReadState.AVAILABLE, foregroundAppPackage = "com.android.launcher")

        val keep = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true, fallbackPolicy = FallbackPolicy.KEEP_CURRENT),
            rules = listOf(fgRule),
            presets = listOf(p1, pDefault),
            snapshot = inactiveSnap
        )
        assertEquals(AutoEngineStatus.NO_MATCH_KEPT, keep.status)
        assertFalse(keep.shouldApply)

        val applyDefault = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true, fallbackPolicy = FallbackPolicy.APPLY_DEFAULT_PRESET, fallbackPresetId = 2L),
            rules = listOf(fgRule),
            presets = listOf(p1, pDefault),
            snapshot = inactiveSnap
        )
        assertEquals(AutoEngineStatus.FALLBACK_APPLIED, applyDefault.status)
        assertEquals("Default Fallback", applyDefault.targetActivity?.name)
        assertTrue(applyDefault.shouldApply)

        val clear = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true, fallbackPolicy = FallbackPolicy.CLEAR_PRESENCE),
            rules = listOf(fgRule),
            presets = listOf(p1, pDefault),
            snapshot = inactiveSnap
        )
        assertEquals(AutoEngineStatus.FALLBACK_CLEARED, clear.status)
        assertEquals(AutoActionKind.CLEAR_PRESENCE, clear.action)
        assertTrue(clear.shouldApply)

        // Already cleared -> deduplicated
        val clearAgain = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true, fallbackPolicy = FallbackPolicy.CLEAR_PRESENCE),
            rules = listOf(fgRule),
            presets = listOf(p1, pDefault),
            snapshot = inactiveSnap,
            lastAppliedSignature = AutoPresenceRuleEngine.CLEARED_SIGNATURE
        )
        assertFalse(clearAgain.shouldApply)
    }

    @Test
    fun detectsInvalidDeletedPresetsUninstalledPackagesAndHandlesOvernightScheduleAndMedia() {
        val p1 = preset(1L, "Night")
        val missingPresetRule = AutomationRuleEntity(id = 1L, title = "Orphan", triggerType = TriggerType.CHARGING.name, triggerParam = "", presetId = 999L, enabled = true)
        val invalidOnly = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = listOf(missingPresetRule),
            presets = listOf(p1),
            snapshot = TriggerSnapshot(isCharging = true)
        )
        assertEquals(AutoEngineStatus.INVALID_RULES_ONLY, invalidOnly.status)
        assertEquals("PRESET_MISSING", invalidOnly.ruleDiagnostics.first().reasonCode)

        val uninstalledIssue = AutoPresenceRuleEngine.validateRule(
            AutomationRuleEntity(id = 2L, title = "App", triggerType = TriggerType.FOREGROUND_APP.name, triggerParam = "com.removed.app", presetId = 1L),
            existingPresetIds = setOf(1L),
            isPackageInstalled = { false }
        )
        assertEquals("PACKAGE_UNINSTALLED", uninstalledIssue?.code)

        // Overnight schedule 22:00-06:00 matches 23:30 and 02:00, not 12:00
        assertTrue(AutoPresenceRuleEngine.isMinuteInRange(23 * 60 + 30, "22:00-06:00"))
        assertTrue(AutoPresenceRuleEngine.isMinuteInRange(2 * 60, "22:00-06:00"))
        assertFalse(AutoPresenceRuleEngine.isMinuteInRange(12 * 60, "22:00-06:00"))
        assertNull(AutoPresenceRuleEngine.parseTimeRangeMinutes("25:00-06:00"))

        // Now Playing active vs paused and field clamping
        val longTrack = NowPlayingInfo(
            title = "X".repeat(200),
            artist = "A",
            album = "B",
            artUri = "",
            durationMs = 180_000L,
            positionMs = 10_000L,
            isPlaying = true
        )
        val act = longTrack.toListeningActivity("")
        assertEquals(DiscordLimits.DETAILS_MAX, act.details.length)
        assertTrue(act.state.length >= DiscordLimits.STATE_MIN)

        val pausedMedia = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true, nowPlayingEnabled = true),
            rules = emptyList(),
            presets = emptyList(),
            snapshot = TriggerSnapshot(mediaState = TriggerReadState.AVAILABLE, mediaInfo = longTrack.copy(isPlaying = false))
        )
        assertEquals(AutoEngineStatus.NO_MATCH_KEPT, pausedMedia.status)
    }
}
