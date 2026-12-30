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
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.service.DiagSeverity
import phaindcrd.presenceforge.service.DiagnosticsEntry
import phaindcrd.presenceforge.service.DiagnosticsLogFilter
import phaindcrd.presenceforge.service.DiagnosticsLogger
import java.util.Calendar
import java.util.TimeZone

class ProductExpansionFeaturesTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    // --- Feature A: Presence Composer ---

    @Test
    fun undoHistoryCoalescesRapidSameFieldEditsAndSeparatesDiscreteActions() {
        val history = PresenceUndoHistory<String>(maxEntries = 5, coalesceWindowMs = 750L)

        // Rapid typing in same field within 750ms coalesces into 1 snapshot ("")
        history.recordBeforeChange("", groupKey = "name", nowMs = 1_000L)
        history.recordBeforeChange("H", groupKey = "name", nowMs = 1_150L)
        history.recordBeforeChange("He", groupKey = "name", nowMs = 1_300L)
        assertEquals(1, history.undoDepth)

        // Switching fields or waiting > 750ms pushes a fresh snapshot
        history.recordBeforeChange("Hey", groupKey = "details", nowMs = 1_400L)
        assertEquals(2, history.undoDepth)

        history.recordBeforeChange("Hey!", groupKey = "details", nowMs = 2_500L)
        assertEquals(3, history.undoDepth)

        // Discrete action (null group) always records immediately
        history.recordBeforeChange("Hey!!", groupKey = null, nowMs = 2_510L)
        assertEquals(4, history.undoDepth)

        // Undo / redo round-trip
        assertEquals("Hey!!", history.undo("Final"))
        assertTrue(history.canRedo)
        assertEquals("Final", history.redo("Hey!!"))
        assertFalse(history.canRedo)
    }

    @Test
    fun composerHelperClassifiesArtworkOriginsAndFiltersKeysAccurately() {
        assertEquals(ArtworkOrigin.EMPTY, PresenceComposerHelper.classifyArtworkOrigin("  "))
        assertEquals(ArtworkOrigin.BUILT_IN_GIF, PresenceComposerHelper.classifyArtworkOrigin("gif_anime_cpk_kaguya_peace"))
        assertEquals(ArtworkOrigin.BUILT_IN_STATIC, PresenceComposerHelper.classifyArtworkOrigin("art_starry_night"))
        assertEquals(
            ArtworkOrigin.DISCORD_PORTAL,
            PresenceComposerHelper.classifyArtworkOrigin("my_portal_icon", setOf("my_portal_icon"))
        )
        assertEquals(ArtworkOrigin.EXTERNAL_HTTPS, PresenceComposerHelper.classifyArtworkOrigin("https://cdn.example.com/a.png"))
        assertEquals(ArtworkOrigin.LOCAL_ONLY, PresenceComposerHelper.classifyArtworkOrigin("content://media/picker/42"))
        assertEquals(ArtworkOrigin.CUSTOM_KEY, PresenceComposerHelper.classifyArtworkOrigin("custom_unregistered_key"))

        val pool = listOf("art_starry_night", "gif_anime_cpk_kaguya_peace", "music_vinyl_turntable", "game_esports_desk")
        assertEquals(listOf("art_starry_night"), PresenceComposerHelper.filterArtworkKeys(pool, "starry night"))
        assertEquals(listOf("gif_anime_cpk_kaguya_peace"), PresenceComposerHelper.filterArtworkKeys(pool, "kaguya"))
        assertEquals(pool, PresenceComposerHelper.filterArtworkKeys(pool, "   "))

        assertEquals("Playing {time}", PresenceComposerHelper.appendVariableToken("Playing", "{time}", 128))
        assertEquals("12345", PresenceComposerHelper.appendVariableToken("12345", "{battery}", 8))
    }

    // --- Feature B: Preset Hub ---

    @Test
    fun presetHubSortingAndSafeFilenameGenerationAreDeterministic() {
        val a = PresetEntity(id = 1, title = "Zeta", activityJson = "{}", createdAt = 100L, updatedAt = 500L)
        val b = PresetEntity(id = 2, title = "alpha", activityJson = "{}", createdAt = 300L, updatedAt = 200L)
        val c = PresetEntity(id = 3, title = "Middle", activityJson = "{}", createdAt = 200L, updatedAt = 400L)

        assertEquals(listOf(1L, 3L, 2L), PresetTransfer.sortPresets(listOf(a, b, c), PresetSortOrder.RECENTLY_EDITED).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), PresetTransfer.sortPresets(listOf(a, b, c), PresetSortOrder.NAME_ASC).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), PresetTransfer.sortPresets(listOf(a, b, c), PresetSortOrder.NEWEST_CREATED).map { it.id })

        assertEquals("presenceforge_ranked_grind_2026.json", PresetTransfer.buildExportFilename("  Ranked Grind!! (2026) "))
        assertEquals("presenceforge_preset.json", PresetTransfer.buildExportFilename("   "))
    }

    @Test
    fun inspectImportPreviewsCollisionsStripsLocalPathsAndRejectsUnsupportedSchemas() {
        val bundleJson = """
            {
              "schemaVersion": 1,
              "presets": [
                {
                  "title": "Ranked Grind",
                  "folder": "Gaming",
                  "tags": ["fps"],
                  "activity": {
                    "type": "PLAYING",
                    "name": "Valorant",
                    "details": "Climbing",
                    "largeImage": "file:///data/user/0/phaindcrd.presenceforge/files/secret.png"
                  }
                },
                {
                  "title": "Invalid URL Preset",
                  "folder": "Test",
                  "activity": {
                    "type": "PLAYING",
                    "name": "Bad Link",
                    "detailsUrl": "javascript:alert(1)"
                  }
                }
              ]
            }
        """.trimIndent()

        val preview = PresetTransfer.inspectImport(
            json = json,
            raw = bundleJson,
            existingTitles = listOf("Ranked Grind")
        ).getOrThrow()

        assertEquals(1, preview.schemaVersion)
        assertEquals(2, preview.items.size)
        assertEquals(1, preview.validCount)
        assertEquals(1, preview.invalidCount)
        assertEquals(1, preview.collisionCount)
        assertEquals(1, preview.strippedLocalPathCount)

        val first = preview.items[0]
        assertTrue(first.isValid)
        assertTrue(first.renamedForCollision)
        assertEquals("Ranked Grind (2)", first.resolvedTitle)
        assertTrue(first.strippedLocalArtwork)
        assertEquals("", first.sanitizedPreset.activity.largeImage)

        val second = preview.items[1]
        assertFalse(second.isValid)
        assertTrue(second.validationErrors.isNotEmpty())

        // Unsupported schema version rejected
        val futureSchema = """{"schemaVersion":99,"presets":[{"title":"Future","activity":{"name":"Test"}}]}"""
        assertTrue(PresetTransfer.inspectImport(json, futureSchema, emptyList()).isFailure)
    }

    // --- Feature C: Presence Scheduler ---

    @Test
    fun weeklyScheduleParsesLegacyAndWeekdayFormatsWithCrossMidnightAndDstTransitions() {
        // Legacy daily format remains 100% compatible
        val legacy = PresenceScheduleSpec.parse("22:00-06:00")
        assertNotNull(legacy)
        assertTrue(legacy!!.isEveryDay)
        assertTrue(legacy.crossesMidnight)
        assertEquals("22:00-06:00", legacy.formatParam())
        assertTrue(legacy.isActiveAt(ScheduleDay.WED, 23 * 60))
        assertTrue(legacy.isActiveAt(ScheduleDay.THU, 5 * 60 + 30))
        assertFalse(legacy.isActiveAt(ScheduleDay.THU, 12 * 60))

        // Weekly cross-midnight: Friday 22:00 -> Saturday 02:00
        val friNight = PresenceScheduleSpec.parse("FRI@22:00-02:00")
        assertNotNull(friNight)
        assertEquals("FRI@22:00-02:00", friNight!!.formatParam())
        assertTrue(friNight.isActiveAt(ScheduleDay.FRI, 22 * 60))
        assertTrue(friNight.isActiveAt(ScheduleDay.SAT, 1 * 60 + 30))
        assertFalse(friNight.isActiveAt(ScheduleDay.FRI, 1 * 60 + 30))
        assertFalse(friNight.isActiveAt(ScheduleDay.SAT, 22 * 60))

        // DST transition test (America/Los_Angeles spring-forward 2026-03-08)
        val laTz = TimeZone.getTimeZone("America/Los_Angeles")
        val beforeStart = Calendar.getInstance(laTz).apply {
            set(2026, Calendar.MARCH, 8, 1, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val morningSpec = PresenceScheduleSpec.parse("SUN@09:00-11:00")!!
        val next = morningSpec.computeNextTransition(beforeStart, laTz)
        assertNotNull(next)
        assertTrue(next!!.becomingActive)
        val nextCal = Calendar.getInstance(laTz).apply { timeInMillis = next.epochMs }
        assertEquals(9, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, nextCal.get(Calendar.MINUTE))
        assertEquals(Calendar.SUNDAY, nextCal.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun overlappingWeeklySchedulesAreDetectedAndResolvedDeterministicallyByPriority() {
        val pWork = PresetEntity(id = 1L, title = "Work", activityJson = json.encodeToString(ActivityModel(ActivityType.PLAYING, "Deep Work")), createdAt = 1L, updatedAt = 1L)
        val pLunch = PresetEntity(id = 2L, title = "Lunch", activityJson = json.encodeToString(ActivityModel(ActivityType.PLAYING, "Lunch Break")), createdAt = 1L, updatedAt = 1L)

        val rWork = AutomationRuleEntity(id = 10L, title = "Work", triggerType = TriggerType.TIME_SCHEDULE.name, triggerParam = "MON,TUE,WED,THU,FRI@09:00-17:00", presetId = 1L, priority = 10, enabled = true)
        val rLunch = AutomationRuleEntity(id = 11L, title = "Lunch", triggerType = TriggerType.TIME_SCHEDULE.name, triggerParam = "MON,TUE,WED,THU,FRI@12:00-13:00", presetId = 2L, priority = 30, enabled = true)
        val rWeekend = AutomationRuleEntity(id = 12L, title = "Weekend", triggerType = TriggerType.TIME_SCHEDULE.name, triggerParam = "SAT,SUN@10:00-14:00", presetId = 1L, priority = 20, enabled = true)

        val overlaps = PresenceScheduleSpec.detectOverlappingRuleIds(listOf(rWork, rLunch, rWeekend))
        assertEquals(setOf(10L, 11L), overlaps)

        // Monday 12:30 -> Lunch (P30) beats Work (P10)
        val monLunch = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = listOf(rWork, rLunch, rWeekend),
            presets = listOf(pWork, pLunch),
            snapshot = TriggerSnapshot(currentMinuteOfDay = 12 * 60 + 30, currentDayOfWeek = Calendar.MONDAY)
        )
        assertEquals(AutoEngineStatus.ACTIVE_RULE, monLunch.status)
        assertEquals(11L, monLunch.winningRuleId)

        // Saturday 12:30 -> Weekend matches, Work & Lunch do not
        val satNoon = AutoPresenceRuleEngine.evaluate(
            settings = AutoEngineSettings(enabled = true),
            rules = listOf(rWork, rLunch, rWeekend),
            presets = listOf(pWork, pLunch),
            snapshot = TriggerSnapshot(currentMinuteOfDay = 12 * 60 + 30, currentDayOfWeek = Calendar.SATURDAY)
        )
        assertEquals(12L, satNoon.winningRuleId)
    }

    // --- Feature D: Presence Inspector ---

    @Test
    fun diagnosticsLoggerFiltersByCategorySeverityAndTracksPublishAttemptTimestamps() {
        val sample = listOf(
            DiagnosticsEntry(1L, "2026-12-29 10:00:00", DiagSeverity.INFO, "SDK", "SDK_OK", "Connected"),
            DiagnosticsEntry(2L, "2026-12-29 10:01:00", DiagSeverity.WARN, "SCHED", "SCHED_DELAY", "Delayed"),
            DiagnosticsEntry(3L, "2026-12-29 10:02:00", DiagSeverity.ERROR, "PRESET", "PRESET_IMPORT_ERR", "Bad JSON"),
            DiagnosticsEntry(4L, "2026-12-29 10:03:00", DiagSeverity.ERROR, "Gateway", "GW_FAIL", "Closed")
        )
        assertEquals(4, DiagnosticsLogger.filterEntries(sample, DiagnosticsLogFilter.ALL).size)
        assertEquals(2, DiagnosticsLogger.filterEntries(sample, DiagnosticsLogFilter.ERRORS).size)
        assertEquals(3, DiagnosticsLogger.filterEntries(sample, DiagnosticsLogFilter.WARNINGS).size)
        assertEquals(2, DiagnosticsLogger.filterEntries(sample, DiagnosticsLogFilter.SYNC).size)
        assertEquals(1, DiagnosticsLogger.filterEntries(sample, DiagnosticsLogFilter.AUTO).size)
        assertEquals(1, DiagnosticsLogger.filterEntries(sample, DiagnosticsLogFilter.PRESET).size)

        DiagnosticsLogger.markPublishAttempt(1_700_000_111_000L)
        DiagnosticsLogger.markPublished(1_700_000_222_000L)
        assertEquals(1_700_000_111_000L, DiagnosticsLogger.lastPublishAttemptAtMs.value)
        assertEquals(1_700_000_222_000L, DiagnosticsLogger.lastPublishedAtMs.value)
    }
}
