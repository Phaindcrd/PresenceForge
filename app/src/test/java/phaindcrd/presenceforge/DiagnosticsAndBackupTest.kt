package phaindcrd.presenceforge

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.PersistedAutomationPrefs
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.service.DiagnosticsLogger
import phaindcrd.presenceforge.service.KeeperPublishStatus

class DiagnosticsAndBackupTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Before
    fun resetLogs() {
        DiagnosticsLogger.clearLogs()
    }

    @Test
    fun diagnosticsLoggerCapsBufferClearsAndRedactsSecrets() {
        DiagnosticsLogger.error(
            tag = "TEST",
            msg = "Auth failed Bearer eyJhbGciOiJIUzI1NiJ9.abc password=supersecret token MTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM0.abcdef.123456789012345678901234567",
            code = "AUTH_ERR"
        )
        val exported = DiagnosticsLogger.exportText("Header")
        assertFalse(exported.contains("supersecret"))
        assertFalse(exported.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(exported.contains("MTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM0"))
        assertTrue(exported.contains("[REDACTED"))

        repeat(DiagnosticsLogger.MAX_LINES + 50) { idx ->
            DiagnosticsLogger.info("CAP", "Event #$idx")
        }
        assertEquals(DiagnosticsLogger.MAX_LINES, DiagnosticsLogger.entries.value.size)

        DiagnosticsLogger.clearLogs()
        assertTrue(DiagnosticsLogger.entries.value.isEmpty())
        assertNull(DiagnosticsLogger.lastError.value)
    }

    @Test
    fun diagnosticsEvaluatorClassifiesStatesHonestlyAndNeverFakesOk() {
        // Simulated LIVE must be WARNING, never OK
        val simulated = DiagnosticsEvaluator.evaluate(
            DiagnosticsInput(
                discordInstalled = true,
                discordVersion = "250.0",
                sdkBundled = false,
                sdkActivityAttached = false,
                useRealSdk = false,
                appId = 123456789012345678L,
                keeperStatus = KeeperPublishStatus.LIVE,
                keeperSimulated = true,
                postNotificationsGranted = false,
                ignoringBatteryOptimizations = false,
                usageAccessGranted = false,
                notificationListenerGranted = false
            )
        )
        val byCode = simulated.associateBy { it.code }
        assertEquals(DiagCheckStatus.OK, byCode["DIAG_DISCORD_APP"]?.status)
        assertEquals(DiagCheckStatus.WARNING, byCode["DIAG_SDK_MODE"]?.status)
        assertEquals(DiagCheckStatus.WARNING, byCode["DIAG_RP_SYNC"]?.status)
        assertEquals(DiagCheckStatus.WARNING, byCode["DIAG_PERM_NOTIF"]?.status)
        assertEquals(DiagActionKind.OPEN_NOTIFICATIONS, byCode["DIAG_PERM_NOTIF"]?.actionKind)
        assertEquals(DiagCheckStatus.WARNING, byCode["DIAG_BATTERY"]?.status)
        assertEquals(DiagCheckStatus.UNKNOWN, byCode["DIAG_PERM_USAGE"]?.status)
        assertEquals(DiagCheckStatus.UNKNOWN, byCode["DIAG_LOCAL_CONFIG"]?.status)

        // Error state provides verified cause and RETRY_SYNC action
        val errored = DiagnosticsEvaluator.evaluate(
            DiagnosticsInput(
                discordInstalled = false,
                sdkBundled = true,
                sdkActivityAttached = true,
                useRealSdk = true,
                appId = 0L,
                keeperStatus = KeeperPublishStatus.ERROR,
                keeperMessage = "RPC timeout",
                keeperSimulated = false,
                postNotificationsGranted = true,
                ignoringBatteryOptimizations = true
            )
        ).associateBy { it.code }
        assertEquals(DiagCheckStatus.ERROR, errored["DIAG_DISCORD_APP"]?.status)
        assertEquals(DiagCheckStatus.ERROR, errored["DIAG_APP_ID"]?.status)
        assertEquals(DiagCheckStatus.ERROR, errored["DIAG_RP_SYNC"]?.status)
        assertEquals("RPC timeout", errored["DIAG_RP_SYNC"]?.verifiedCause)
        assertEquals(DiagActionKind.RETRY_SYNC, errored["DIAG_RP_SYNC"]?.actionKind)
    }

    @Test
    fun backupValidationSupportsV2AndBackwardCompatibleV1AndStripsLocalPaths() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "presets": [
                {
                  "title": "Legacy Preset",
                  "folder": "All",
                  "tagsJson": "[\"legacy\"]",
                  "activityJson": "{\"name\":\"Legacy\",\"largeImage\":\"file:///data/user/0/app/files/secret.png\"}",
                  "favorite": true
                }
              ],
              "rules": [
                {"title": "Night", "triggerType": "TIME_SCHEDULE", "triggerParam": "22:00-06:00", "presetId": 1, "priority": 5, "enabled": true},
                {"title": "Unknown", "triggerType": "FUTURE_TRIGGER", "triggerParam": "", "presetId": 1, "priority": 1, "enabled": true}
              ]
            }
        """.trimIndent()

        val parsedV1 = FullBackupManager.parseAndValidate(json, v1Json).getOrThrow()
        assertEquals(1, parsedV1.summary.schemaVersion)
        assertEquals(1, parsedV1.summary.presetCount)
        assertEquals(1, parsedV1.summary.ruleCount) // unsupported trigger skipped cleanly
        assertEquals("General", parsedV1.payload.presets.first().folder)
        val restoredAct = json.decodeFromString<ActivityModel>(parsedV1.payload.presets.first().activityJson)
        assertEquals("", restoredAct.largeImage) // local device path stripped!
        assertTrue(parsedV1.summary.notes.any { it.contains("local device image", ignoreCase = true) })
        assertTrue(parsedV1.summary.notes.any { it.contains("unsupported trigger", ignoreCase = true) })

        val v2Payload = FullBackupPayload(
            schemaVersion = FullBackupManager.CURRENT_SCHEMA_VERSION,
            metadata = BackupMetadata(appVersion = "1.0", exportedAtEpochSec = 1_700_000_000L),
            settings = BackupAppSettings(themeModeKey = "DARK", languageTag = "vi"),
            presets = listOf(
                BackupPreset(
                    exportId = 42L,
                    title = "Main",
                    folder = "Coding",
                    activityJson = json.encodeToString(ActivityModel(name = "PresenceForge", details = "Coding"))
                )
            )
        )
        val rawV2 = json.encodeToString(v2Payload)
        // Ensure sensitive fields like appId/token are never serialized in FullBackupPayload
        assertFalse(rawV2.contains("appId", ignoreCase = true))
        val parsedV2 = FullBackupManager.parseAndValidate(json, rawV2).getOrThrow()
        assertEquals(2, parsedV2.summary.schemaVersion)
        assertEquals("1.0", parsedV2.summary.sourceAppVersion)
        assertTrue(parsedV2.summary.includesSafeSettings)
        assertEquals(42L, parsedV2.payload.presets.first().exportId)
    }

    @Test
    fun backupValidationRejectsMalformedUnsupportedSchemaOversizedAndCorruptPreset() {
        assertTrue(FullBackupManager.parseAndValidate(json, "").isFailure)
        assertTrue(FullBackupManager.parseAndValidate(json, "{broken").isFailure)
        assertTrue(FullBackupManager.parseAndValidate(json, "[1,2,3]").isFailure)
        assertTrue(FullBackupManager.parseAndValidate(json, """{"schemaVersion":99,"presets":[]}""").isFailure)
        assertTrue(FullBackupManager.parseAndValidate(json, """{"schemaVersion":0,"presets":[]}""").isFailure)
        assertTrue(FullBackupManager.parseAndValidate(json, """{"schemaVersion":2,"presets":[]}""").isFailure)

        val corruptPreset = """{"schemaVersion":2,"presets":[{"title":"Bad","activityJson":"{not valid"}]}"""
        assertTrue(FullBackupManager.parseAndValidate(json, corruptPreset).isFailure)

        val huge = "{\"schemaVersion\":2,\"presets\":[{\"title\":\"${"x".repeat(FullBackupManager.MAX_BACKUP_BYTES + 100)}\",\"activityJson\":\"{}\"}]}"
        assertTrue(FullBackupManager.parseAndValidate(json, huge).isFailure)

        // Duplicate positive exportId must be rejected as inconsistent
        val dupExportId = json.encodeToString(
            FullBackupPayload(
                schemaVersion = 2,
                presets = listOf(
                    BackupPreset(exportId = 7L, title = "A", activityJson = json.encodeToString(ActivityModel(name = "A"))),
                    BackupPreset(exportId = 7L, title = "B", activityJson = json.encodeToString(ActivityModel(name = "B")))
                )
            )
        )
        assertTrue(FullBackupManager.parseAndValidate(json, dupExportId).isFailure)
    }

    private class FakeBackupRestoreStorage(
        initialPresets: List<PresetEntity> = emptyList(),
        initialRules: List<AutomationRuleEntity> = emptyList(),
        initialAuto: PersistedAutomationPrefs = PersistedAutomationPrefs(),
        private val failOnRuleUpsert: Boolean = false
    ) : BackupRestoreStorage {
        val presets = initialPresets.toMutableList()
        val rules = initialRules.toMutableList()
        val quests = mutableListOf<QuestEntity>()
        val orbs = mutableListOf<OrbsEntryEntity>()
        val wishlist = mutableListOf<WishlistItemEntity>()
        var appliedSettings: BackupAppSettings? = null
        var automationPrefs: PersistedAutomationPrefs = initialAuto
        private var nextPresetId = (initialPresets.maxOfOrNull { it.id } ?: 0L) + 1L
        private var nextRuleId = (initialRules.maxOfOrNull { it.id } ?: 0L) + 1L
        private var nextOtherId = 1L

        override suspend fun <T> runInTransaction(block: suspend () -> T): T {
            val snapP = presets.toList()
            val snapR = rules.toList()
            val snapQ = quests.toList()
            val snapO = orbs.toList()
            val snapW = wishlist.toList()
            val snapNextP = nextPresetId
            val snapNextR = nextRuleId
            return try {
                block()
            } catch (t: Throwable) {
                presets.clear(); presets.addAll(snapP)
                rules.clear(); rules.addAll(snapR)
                quests.clear(); quests.addAll(snapQ)
                orbs.clear(); orbs.addAll(snapO)
                wishlist.clear(); wishlist.addAll(snapW)
                nextPresetId = snapNextP
                nextRuleId = snapNextR
                throw t
            }
        }

        override suspend fun clearAllTables() {
            rules.clear(); presets.clear(); quests.clear(); orbs.clear(); wishlist.clear()
        }

        override suspend fun getAllPresets(): List<PresetEntity> = presets.toList()
        override suspend fun upsertPreset(entity: PresetEntity): Long {
            val id = if (entity.id > 0L) entity.id else nextPresetId++
            presets += entity.copy(id = id)
            return id
        }

        override suspend fun getAllRules(): List<AutomationRuleEntity> = rules.toList()
        override suspend fun upsertRule(entity: AutomationRuleEntity): Long {
            if (failOnRuleUpsert) error("Simulated DB write failure")
            val id = if (entity.id > 0L) entity.id else nextRuleId++
            rules += entity.copy(id = id)
            return id
        }

        override suspend fun getAllQuests(): List<QuestEntity> = quests.toList()
        override suspend fun upsertQuest(entity: QuestEntity): Long {
            val id = nextOtherId++; quests += entity.copy(id = id); return id
        }

        override suspend fun getAllOrbs(): List<OrbsEntryEntity> = orbs.toList()
        override suspend fun insertOrbs(entity: OrbsEntryEntity): Long {
            val id = nextOtherId++; orbs += entity.copy(id = id); return id
        }

        override suspend fun getAllWishlist(): List<WishlistItemEntity> = wishlist.toList()
        override suspend fun upsertWishlist(entity: WishlistItemEntity): Long {
            val id = nextOtherId++; wishlist += entity.copy(id = id); return id
        }

        override suspend fun getCurrentAutomationPrefs(): PersistedAutomationPrefs = automationPrefs
        override suspend fun applySafeSettings(settings: BackupAppSettings) { appliedSettings = settings }
        override suspend fun setAutomationPrefs(auto: PersistedAutomationPrefs) { automationPrefs = auto }
    }

    @Test
    fun mergeRestoreRemapsCollidingIdsAndDuplicatePresetsAndDropsUnmappedReferences() = runTest {
        val dupActivityJson = json.encodeToString(ActivityModel(name = "Existing Chill", details = "Lo-fi"))
        val existingPresets = listOf(
            // Target device already has ID 10 occupied by an unrelated preset!
            PresetEntity(
                id = 10L,
                title = "Target Local Only",
                activityJson = json.encodeToString(ActivityModel(name = "Local")),
                createdAt = 1L,
                updatedAt = 1L
            ),
            // Target device already has an exact duplicate of backup preset exportId=20 under local ID 42
            PresetEntity(
                id = 42L,
                title = "Chill",
                activityJson = dupActivityJson,
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        val storage = FakeBackupRestoreStorage(
            initialPresets = existingPresets,
            initialAuto = PersistedAutomationPrefs(enabled = false)
        )

        val payload = FullBackupPayload(
            schemaVersion = 2,
            settings = BackupAppSettings(
                automation = BackupAutomationConfig(
                    nowPlayingEnabled = true,
                    rotationPresetIds = listOf(10L, 20L, 999L),
                    fallbackPolicyKey = FallbackPolicy.APPLY_DEFAULT_PRESET.name,
                    fallbackPresetId = 999L // missing preset!
                )
            ),
            presets = listOf(
                BackupPreset(
                    exportId = 10L, // collides with target's unrelated ID 10!
                    title = "Coding",
                    activityJson = json.encodeToString(ActivityModel(name = "Coding"))
                ),
                BackupPreset(
                    exportId = 20L, // exact duplicate of target ID 42
                    title = "Chill",
                    activityJson = dupActivityJson
                )
            ),
            rules = listOf(
                BackupRule(title = "Code on Charge", triggerType = TriggerType.CHARGING.name, presetId = 10L, priority = 20),
                BackupRule(title = "Chill Audio", triggerType = TriggerType.AUDIO_OUTPUT.name, presetId = 20L, priority = 10),
                BackupRule(title = "Orphan Rule", triggerType = TriggerType.CHARGING.name, presetId = 999L, priority = 5)
            )
        )

        val validated = FullBackupManager.parseAndValidate(json, json.encodeToString(payload)).getOrThrow()
        assertTrue(validated.summary.notes.any { it.contains("missing or unmappable", ignoreCase = true) })
        assertTrue(validated.summary.notes.any { it.contains("rotation preset", ignoreCase = true) })
        assertTrue(validated.summary.notes.any { it.contains("Fallback preset", ignoreCase = true) })

        val outcome = FullBackupManager.restoreValidatedWithStorage(validated, RestoreConflictStrategy.MERGE, storage).getOrThrow()
        assertEquals(1, outcome.presetsRestored)
        assertEquals(1, outcome.presetsSkippedDuplicates)
        assertEquals(2, outcome.rulesRestored)
        assertEquals(1, outcome.rulesSkippedInvalidPreset)
        assertEquals(2, outcome.automationRefsDropped) // 999 in rotation + 999 in fallback

        val restoredCodingId = storage.presets.first { it.title == "Coding" }.id
        assertNotEquals(10L, restoredCodingId) // must NOT overwrite or collide with target ID 10

        val codeRule = storage.rules.first { it.title == "Code on Charge" }
        assertEquals(restoredCodingId, codeRule.presetId)

        val chillRule = storage.rules.first { it.title == "Chill Audio" }
        assertEquals(42L, chillRule.presetId) // remapped to existing duplicate target preset ID 42

        assertFalse(storage.rules.any { it.title == "Orphan Rule" })
        assertEquals(listOf(restoredCodingId, 42L), storage.automationPrefs.rotationPresetIds)
        assertEquals(0L, storage.automationPrefs.fallbackPresetId)
        assertEquals(FallbackPolicy.KEEP_CURRENT.name, storage.automationPrefs.fallbackPolicyKey)
        assertFalse(storage.automationPrefs.enabled) // master automation switch preserved
    }

    @Test
    fun replaceRestoreReplacesAllTablesRemapsRefsAndPurgesStaleV1Refs() = runTest {
        val storage = FakeBackupRestoreStorage(
            initialPresets = listOf(
                PresetEntity(id = 5L, title = "Old", activityJson = json.encodeToString(ActivityModel(name = "Old")), createdAt = 1L, updatedAt = 1L)
            ),
            initialRules = listOf(
                AutomationRuleEntity(id = 1L, title = "Old Rule", triggerType = TriggerType.CHARGING.name, triggerParam = "", presetId = 5L)
            ),
            initialAuto = PersistedAutomationPrefs(
                enabled = true,
                rotationPresetIds = listOf(5L),
                fallbackPolicyKey = FallbackPolicy.APPLY_DEFAULT_PRESET.name,
                fallbackPresetId = 5L
            )
        )

        // V2 REPLACE with valid mapped refs
        val v2Payload = FullBackupPayload(
            schemaVersion = 2,
            settings = BackupAppSettings(
                automation = BackupAutomationConfig(
                    rotationPresetIds = listOf(100L),
                    fallbackPolicyKey = FallbackPolicy.APPLY_DEFAULT_PRESET.name,
                    fallbackPresetId = 100L
                )
            ),
            presets = listOf(
                BackupPreset(exportId = 100L, title = "Fresh", activityJson = json.encodeToString(ActivityModel(name = "Fresh")))
            ),
            rules = listOf(
                BackupRule(title = "Fresh Rule", triggerType = TriggerType.CHARGING.name, presetId = 100L)
            )
        )
        val v2Valid = FullBackupManager.parseAndValidate(json, json.encodeToString(v2Payload)).getOrThrow()
        val v2Outcome = FullBackupManager.restoreValidatedWithStorage(v2Valid, RestoreConflictStrategy.REPLACE, storage).getOrThrow()
        assertEquals(1, storage.presets.size)
        val freshId = storage.presets.single().id
        assertEquals(1, v2Outcome.rulesRestored)
        assertEquals(freshId, storage.rules.single().presetId)
        assertEquals(listOf(freshId), storage.automationPrefs.rotationPresetIds)
        assertEquals(freshId, storage.automationPrefs.fallbackPresetId)
        assertEquals(FallbackPolicy.APPLY_DEFAULT_PRESET.name, storage.automationPrefs.fallbackPolicyKey)
        assertTrue(storage.automationPrefs.enabled)

        // V1 REPLACE (no exportId and no settings) must skip unmappable V1 rules AND clear stale automation refs in DataStore
        val v1Json = """
            {
              "schemaVersion": 1,
              "presets": [
                {"title": "Legacy Only", "activityJson": "{\"name\":\"Legacy\"}"}
              ],
              "rules": [
                {"title": "Unmappable V1 Rule", "triggerType": "CHARGING", "triggerParam": "", "presetId": $freshId}
              ]
            }
        """.trimIndent()
        val v1Valid = FullBackupManager.parseAndValidate(json, v1Json).getOrThrow()
        assertTrue(v1Valid.summary.notes.any { it.contains("missing or unmappable", ignoreCase = true) })
        val v1Outcome = FullBackupManager.restoreValidatedWithStorage(v1Valid, RestoreConflictStrategy.REPLACE, storage).getOrThrow()
        assertEquals(1, v1Outcome.presetsRestored)
        assertEquals(0, v1Outcome.rulesRestored)
        assertEquals(1, v1Outcome.rulesSkippedInvalidPreset)
        assertTrue(storage.rules.isEmpty())
        assertTrue(storage.automationPrefs.rotationPresetIds.isEmpty())
        assertEquals(0L, storage.automationPrefs.fallbackPresetId)
        assertEquals(FallbackPolicy.KEEP_CURRENT.name, storage.automationPrefs.fallbackPolicyKey)
    }

    @Test
    fun failedRestoreTransactionRollsBackWithoutLosingExistingDataOrMutatingSettings() = runTest {
        val originalPreset = PresetEntity(
            id = 3L,
            title = "Keep Me",
            activityJson = json.encodeToString(ActivityModel(name = "Keep")),
            createdAt = 1L,
            updatedAt = 1L
        )
        val storage = FakeBackupRestoreStorage(
            initialPresets = listOf(originalPreset),
            failOnRuleUpsert = true
        )
        val payload = FullBackupPayload(
            schemaVersion = 2,
            settings = BackupAppSettings(themeModeKey = "LIGHT"),
            presets = listOf(BackupPreset(exportId = 1L, title = "New", activityJson = json.encodeToString(ActivityModel(name = "New")))),
            rules = listOf(BackupRule(title = "Boom", triggerType = TriggerType.CHARGING.name, presetId = 1L))
        )
        val validated = FullBackupManager.parseAndValidate(json, json.encodeToString(payload)).getOrThrow()
        val res = FullBackupManager.restoreValidatedWithStorage(validated, RestoreConflictStrategy.REPLACE, storage)
        assertTrue(res.isFailure)
        assertEquals(listOf(originalPreset), storage.presets)
        assertNull(storage.appliedSettings)
    }

    @Test
    fun restorePropagatesCancellationAndMatchesCanonicalDuplicateJson() = runTest {
        // 1. Canonical duplicate matching: target preset uses compact JSON + local file:// path; backup uses pretty JSON without local path
        val existingPreset = PresetEntity(
            id = 77L,
            title = "Focus",
            activityJson = """{"name":"Focus","details":"Deep work","largeImage":"file:///data/user/0/app/files/local_covers/a.jpg"}""",
            createdAt = 1L,
            updatedAt = 1L
        )
        val storage = FakeBackupRestoreStorage(initialPresets = listOf(existingPreset))
        val backupPayload = FullBackupPayload(
            schemaVersion = 2,
            presets = listOf(
                BackupPreset(
                    exportId = 5L,
                    title = "focus",
                    activityJson = json.encodeToString(ActivityModel(name = "Focus", details = "Deep work"))
                )
            ),
            rules = listOf(
                BackupRule(title = "Focus Charge", triggerType = TriggerType.CHARGING.name, presetId = 5L)
            )
        )
        val validated = FullBackupManager.parseAndValidate(json, json.encodeToString(backupPayload)).getOrThrow()
        val outcome = FullBackupManager.restoreValidatedWithStorage(validated, RestoreConflictStrategy.MERGE, storage).getOrThrow()
        assertEquals(0, outcome.presetsRestored)
        assertEquals(1, outcome.presetsSkippedDuplicates)
        assertEquals(1, outcome.rulesRestored)
        assertEquals(77L, storage.rules.single().presetId)

        // 2. CancellationException must be rethrown rather than swallowed into Result.failure
        val cancellingStorage = object : BackupRestoreStorage by storage {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T {
                throw kotlinx.coroutines.CancellationException("Cancelled mid-restore")
            }
        }
        var caughtCancellation = false
        try {
            FullBackupManager.restoreValidatedWithStorage(validated, RestoreConflictStrategy.MERGE, cancellingStorage)
        } catch (_: kotlinx.coroutines.CancellationException) {
            caughtCancellation = true
        }
        assertTrue("CancellationException must propagate", caughtCancellation)
    }

    @Test
    fun replaceWithoutAutomationClearsStaleRefsEvenWhenNewPresetReusesOldId() = runTest {
        // Pre-existing DataStore references preset ID 1L, and the newly restored V1 backup preset is also assigned ID 1L.
        // REPLACE wiped all prior presets, so prior automation refs MUST be cleared unconditionally rather than rebound to the new preset.
        val storage = FakeBackupRestoreStorage(
            initialPresets = emptyList(),
            initialAuto = PersistedAutomationPrefs(
                enabled = true,
                rotationPresetIds = listOf(1L),
                fallbackPolicyKey = FallbackPolicy.APPLY_DEFAULT_PRESET.name,
                fallbackPresetId = 1L
            )
        )
        val v1Json = """
            {
              "schemaVersion": 1,
              "presets": [
                { "title": "Unrelated New Preset", "activityJson": "{\"name\":\"Gaming\"}" }
              ]
            }
        """.trimIndent()

        val validated = FullBackupManager.parseAndValidate(json, v1Json).getOrThrow()
        val outcome = FullBackupManager.restoreValidatedWithStorage(validated, RestoreConflictStrategy.REPLACE, storage).getOrThrow()

        assertEquals(1L, storage.presets.single().id)
        assertEquals(2, outcome.automationRefsDropped)
        assertTrue("Prior rotation refs must be cleared on REPLACE", storage.automationPrefs.rotationPresetIds.isEmpty())
        assertEquals(0L, storage.automationPrefs.fallbackPresetId)
        assertEquals(FallbackPolicy.KEEP_CURRENT.name, storage.automationPrefs.fallbackPolicyKey)
    }

    @Test
    fun sanitizeLanguageTagAllowsAllSupportedLocalesAndRejectsInvalidValues() {
        assertEquals(13, AppPreferences.SUPPORTED_LANGUAGE_TAGS.size)
        for (tag in AppPreferences.SUPPORTED_LANGUAGE_TAGS) {
            assertEquals(tag, AppPreferences.sanitizeLanguageTag(tag))
            assertEquals(tag, AppPreferences.sanitizeLanguageTag("  ${tag.uppercase()}  "))
        }
        assertEquals("en", AppPreferences.sanitizeLanguageTag(""))
        assertEquals("en", AppPreferences.sanitizeLanguageTag("xx-INVALID"))
        assertEquals("en", AppPreferences.sanitizeLanguageTag("../../etc"))
    }

    @Test
    fun diagnosticsLoggerRedactsUrlCredentialsAndPrivateDataPaths() {
        DiagnosticsLogger.error(
            tag = "NET",
            msg = "Failed https://alice:s3cr3t@cdn.example.com/img.png and file:///data/user/0/phaindcrd.presenceforge/files/local_covers/cover.jpg",
            code = "IMG_ERR"
        )
        val exported = DiagnosticsLogger.exportText()
        assertFalse(exported.contains("alice:s3cr3t"))
        assertFalse(exported.contains("/data/user/0/"))
        assertFalse(exported.contains("cover.jpg"))
        assertTrue(exported.contains("https://[REDACTED]@cdn.example.com/img.png"))
        assertTrue(exported.contains("[REDACTED_PATH]"))
    }

    @Test
    fun backupPreservesV5QuestFieldsSanitizesMalformedValuesAndKeepsV2Compatibility() = runTest {
        val checklistJson = QuestRequirementAnalyzer.encodeChecklist(
            listOf(
                QuestRequirementStep(
                    id = "step_accept",
                    title = "Accept in Discord",
                    kind = RequirementKind.ACCEPT_IN_DISCORD,
                    completed = true
                )
            )
        )
        val payloadJson = """
            {
              "schemaVersion": 2,
              "quests": [
                {
                  "title": "V5 Rich Quest",
                  "game": "Valorant",
                  "type": "PLAY",
                  "requiredMin": 15,
                  "loggedSec": 420,
                  "reward": "Avatar Decoration",
                  "rewardOrbs": 500,
                  "startAt": 1700000000000,
                  "expireAt": 1700259200000,
                  "status": "NEEDS_ATTENTION",
                  "notes": "Confirm in Discord",
                  "platform": "PC",
                  "packageName": " com.example.game\n",
                  "sourceKind": "IMPORTED",
                  "checklistJson": ${json.encodeToString(checklistJson)},
                  "scheduledStartAt": 1700001000000,
                  "scheduledEndAt": 1700002800000
                },
                {
                  "title": "Legacy V2 Quest",
                  "game": "Hades",
                  "type": "PLAY",
                  "requiredMin": 20,
                  "startAt": 1700000000001,
                  "expireAt": 1700259200001,
                  "status": "DOING"
                },
                {
                  "title": "Malformed V5 Quest",
                  "startAt": 1700000000002,
                  "platform": "UNKNOWN_PLATFORM",
                  "sourceKind": "BAD_SOURCE",
                  "checklistJson": "{not-a-json-array",
                  "scheduledStartAt": 5000,
                  "scheduledEndAt": 1000
                }
              ]
            }
        """.trimIndent()

        val validated = FullBackupManager.parseAndValidate(json, payloadJson).getOrThrow()
        val storage = FakeBackupRestoreStorage()
        val outcome = FullBackupManager.restoreValidatedWithStorage(validated, RestoreConflictStrategy.REPLACE, storage).getOrThrow()

        assertEquals(3, outcome.questsRestored)
        assertEquals(3, storage.quests.size)

        val v5 = storage.quests.first { it.title == "V5 Rich Quest" }
        assertEquals(QuestPlatform.PC.name, v5.platform)
        assertEquals("com.example.game", v5.packageName)
        assertEquals(QuestSourceKind.IMPORTED.name, v5.sourceKind)
        assertEquals(QuestStatus.NEEDS_ATTENTION.name, v5.status)
        assertEquals(1, QuestRequirementAnalyzer.decodeChecklist(v5.checklistJson).size)
        assertTrue(QuestRequirementAnalyzer.decodeChecklist(v5.checklistJson).single().completed)
        assertEquals(1700001000000L, v5.scheduledStartAt)
        assertEquals(1700002800000L, v5.scheduledEndAt)
        assertEquals("", v5.lastObservationJson)

        val legacy = storage.quests.first { it.title == "Legacy V2 Quest" }
        assertEquals(QuestPlatform.ANDROID.name, legacy.platform)
        assertEquals("", legacy.packageName)
        assertEquals(QuestSourceKind.MANUAL.name, legacy.sourceKind)
        assertEquals("[]", legacy.checklistJson)
        assertEquals(0L, legacy.scheduledStartAt)
        assertEquals(0L, legacy.scheduledEndAt)

        val malformed = storage.quests.first { it.title == "Malformed V5 Quest" }
        assertEquals(QuestPlatform.ANDROID.name, malformed.platform)
        assertEquals(QuestSourceKind.MANUAL.name, malformed.sourceKind)
        assertEquals("[]", malformed.checklistJson)
        assertEquals(5000L, malformed.scheduledStartAt)
        assertEquals(0L, malformed.scheduledEndAt)
    }
}
