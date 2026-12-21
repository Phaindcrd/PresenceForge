package phaindcrd.presenceforge

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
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
    }
}
