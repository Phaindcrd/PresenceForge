package phaindcrd.presenceforge.domain

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.data.prefs.PersistedAutomationPrefs
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupMetadata(
    val appVersion: String = BuildConfig.VERSION_NAME,
    val exportedAtEpochSec: Long = System.currentTimeMillis() / 1000L
)

@Serializable
data class BackupAutomationConfig(
    val nowPlayingEnabled: Boolean = false,
    val nowPlayingDefaultImage: String = "",
    val rotationPresetIds: List<Long> = emptyList(),
    val rotationIntervalSec: Long = 60L,
    val fallbackPolicyKey: String = "KEEP_CURRENT",
    val fallbackPresetId: Long = 0L
)

@Serializable
data class BackupAppSettings(
    val themeModeKey: String = "SYSTEM",
    val colorThemeKey: String = "AMOLED_BLACK",
    val fontFamilyKey: String = "INTER",
    val languageTag: String = "en",
    val refreshRateHz: Int = 0,
    val globalUiScalePct: Int = CustomizationPrefs.DEFAULT_UI_SCALE_PCT,
    val globalCornerRadiusDp: Int = CustomizationPrefs.DEFAULT_CORNER_DP,
    val previewTextStyleKey: String = PresenceTextStyle.REGULAR.name,
    val automation: BackupAutomationConfig? = null
)

@Serializable
data class BackupPreset(
    val exportId: Long = 0L,
    val title: String,
    val folder: String = "General",
    val tagsJson: String = "[]",
    val activityJson: String,
    val favorite: Boolean = false
)

@Serializable
data class BackupRule(
    val title: String,
    val triggerType: String,
    val triggerParam: String = "",
    val presetId: Long,
    val priority: Int = 0,
    val enabled: Boolean = true
)

@Serializable
data class BackupQuest(
    val title: String,
    val game: String = "",
    val type: String = "PLAY",
    val requiredMin: Int = 15,
    val loggedSec: Long = 0L,
    val reward: String = "",
    val rewardOrbs: Int = 0,
    val startAt: Long = 0L,
    val expireAt: Long = 0L,
    val status: String = "TODO",
    val notes: String = "",
    val platform: String = QuestPlatform.ANDROID.name,
    val packageName: String = "",
    val sourceKind: String = QuestSourceKind.MANUAL.name,
    val checklistJson: String = "[]",
    val scheduledStartAt: Long = 0L,
    val scheduledEndAt: Long = 0L
)

@Serializable
data class BackupOrbs(
    val note: String,
    val deltaOrbs: Int,
    val createdAt: Long = 0L
)

@Serializable
data class BackupWish(
    val name: String,
    val costOrbs: Int
)

/**
 * Versioned backup payload.
 * Security scope: contains user Rich Presence presets, rules, quests/orbs/wishlist, and safe UI preferences.
 * Never exports Application ID, credentials, tokens, diagnostic logs, cache, or private device file paths.
 */
@Serializable
data class FullBackupPayload(
    val schemaVersion: Int = FullBackupManager.CURRENT_SCHEMA_VERSION,
    val metadata: BackupMetadata? = null,
    val settings: BackupAppSettings? = null,
    val presets: List<BackupPreset> = emptyList(),
    val rules: List<BackupRule> = emptyList(),
    val quests: List<BackupQuest> = emptyList(),
    val orbs: List<BackupOrbs> = emptyList(),
    val wishlist: List<BackupWish> = emptyList()
)

enum class RestoreConflictStrategy {
    MERGE,
    REPLACE
}

data class BackupPreviewSummary(
    val schemaVersion: Int,
    val sourceAppVersion: String?,
    val presetCount: Int,
    val ruleCount: Int,
    val questCount: Int,
    val orbsCount: Int,
    val wishlistCount: Int,
    val includesSafeSettings: Boolean,
    val includesAutomationSettings: Boolean,
    val notes: List<String> = emptyList()
)

data class ValidatedBackup(
    val payload: FullBackupPayload,
    val summary: BackupPreviewSummary
)

data class RestoreOutcome(
    val strategy: RestoreConflictStrategy,
    val presetsRestored: Int,
    val presetsSkippedDuplicates: Int,
    val rulesRestored: Int,
    val rulesSkippedInvalidPreset: Int = 0,
    val automationRefsDropped: Int = 0,
    val questsRestored: Int,
    val orbsRestored: Int,
    val wishlistRestored: Int,
    val settingsRestored: Boolean
) {
    fun formatSummary(): String {
        val dupNote = if (presetsSkippedDuplicates > 0) " ($presetsSkippedDuplicates duplicate preset(s) skipped)" else ""
        val skippedRuleNote = if (rulesSkippedInvalidPreset > 0) " ($rulesSkippedInvalidPreset rule(s) skipped: unmapped preset)" else ""
        val droppedAutoNote = if (automationRefsDropped > 0) ", $automationRefsDropped unmapped automation preset ref(s) cleared" else ""
        val settingsNote = if (settingsRestored) ", UI settings applied" else ""
        return "Restored (${strategy.name}): $presetsRestored preset(s)$dupNote, $rulesRestored rule(s)$skippedRuleNote, $questsRestored quest(s), $orbsRestored orbs, $wishlistRestored wishlist$settingsNote$droppedAutoNote."
    }
}

internal interface BackupRestoreStorage {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
    suspend fun clearAllTables()
    suspend fun getAllPresets(): List<PresetEntity>
    suspend fun upsertPreset(entity: PresetEntity): Long
    suspend fun getAllRules(): List<AutomationRuleEntity>
    suspend fun upsertRule(entity: AutomationRuleEntity): Long
    suspend fun getAllQuests(): List<QuestEntity>
    suspend fun upsertQuest(entity: QuestEntity): Long
    suspend fun getAllOrbs(): List<OrbsEntryEntity>
    suspend fun insertOrbs(entity: OrbsEntryEntity): Long
    suspend fun getAllWishlist(): List<WishlistItemEntity>
    suspend fun upsertWishlist(entity: WishlistItemEntity): Long
    suspend fun getCurrentAutomationPrefs(): PersistedAutomationPrefs
    suspend fun applySafeSettings(settings: BackupAppSettings)
    suspend fun setAutomationPrefs(auto: PersistedAutomationPrefs)
}

@Singleton
class FullBackupManager @Inject constructor(
    private val database: PresenceForgeDatabase,
    private val presetDao: PresetDao,
    private val ruleDao: AutomationRuleDao,
    private val questDao: QuestDao,
    private val orbsDao: OrbsDao,
    private val wishlistDao: WishlistDao,
    private val appPreferences: AppPreferences,
    private val json: Json
) {
    private val roomStorage = object : BackupRestoreStorage {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T = database.withTransaction(block)
        override suspend fun clearAllTables() {
            ruleDao.deleteAll()
            presetDao.deleteAll()
            questDao.deleteAll()
            orbsDao.deleteAll()
            wishlistDao.deleteAll()
        }
        override suspend fun getAllPresets(): List<PresetEntity> = presetDao.observeAll().first()
        override suspend fun upsertPreset(entity: PresetEntity): Long = presetDao.upsert(entity)
        override suspend fun getAllRules(): List<AutomationRuleEntity> = ruleDao.observeAll().first()
        override suspend fun upsertRule(entity: AutomationRuleEntity): Long = ruleDao.upsert(entity)
        override suspend fun getAllQuests(): List<QuestEntity> = questDao.observeAll().first()
        override suspend fun upsertQuest(entity: QuestEntity): Long = questDao.upsert(entity)
        override suspend fun getAllOrbs(): List<OrbsEntryEntity> = orbsDao.observeAll().first()
        override suspend fun insertOrbs(entity: OrbsEntryEntity): Long = orbsDao.insert(entity)
        override suspend fun getAllWishlist(): List<WishlistItemEntity> = wishlistDao.observeAll().first()
        override suspend fun upsertWishlist(entity: WishlistItemEntity): Long = wishlistDao.upsert(entity)
        override suspend fun getCurrentAutomationPrefs(): PersistedAutomationPrefs = appPreferences.prefs.first().automation
        override suspend fun applySafeSettings(settings: BackupAppSettings) {
            appPreferences.applySafeRestoredSettings(
                themeModeKey = settings.themeModeKey,
                colorThemeKey = settings.colorThemeKey,
                fontFamilyKey = settings.fontFamilyKey,
                languageTag = settings.languageTag,
                refreshRateHz = settings.refreshRateHz,
                customization = CustomizationPrefs(
                    globalUiScalePct = settings.globalUiScalePct,
                    globalCornerRadiusDp = settings.globalCornerRadiusDp,
                    previewTextStyleKey = settings.previewTextStyleKey
                )
            )
        }
        override suspend fun setAutomationPrefs(auto: PersistedAutomationPrefs) = appPreferences.setAutomationPrefs(auto)
    }

    suspend fun exportAll(): String {
        val prefs = appPreferences.prefs.first()
        val presets = presetDao.observeAll().first().map { entity ->
            val sanitizedActivityJson = sanitizeActivityJson(json, entity.activityJson)
            BackupPreset(
                exportId = entity.id,
                title = PresetTransfer.normalizeTitle(entity.title),
                folder = PresetTransfer.normalizeFolder(entity.folder),
                tagsJson = sanitizeTagsJson(json, entity.tagsJson),
                activityJson = sanitizedActivityJson,
                favorite = entity.favorite
            )
        }
        val safeAuto = BackupAutomationConfig(
            nowPlayingEnabled = prefs.automation.nowPlayingEnabled,
            nowPlayingDefaultImage = stripLocalPath(prefs.automation.nowPlayingDefaultImage),
            rotationPresetIds = prefs.automation.rotationPresetIds,
            rotationIntervalSec = prefs.automation.rotationIntervalSec,
            fallbackPolicyKey = prefs.automation.fallbackPolicyKey,
            fallbackPresetId = prefs.automation.fallbackPresetId
        )
        val safeSettings = BackupAppSettings(
            themeModeKey = prefs.themeModeKey,
            colorThemeKey = prefs.colorThemeKey,
            fontFamilyKey = prefs.fontFamilyKey,
            languageTag = prefs.languageTag,
            refreshRateHz = prefs.refreshRateHz,
            globalUiScalePct = prefs.customization.clampedUiScalePct,
            globalCornerRadiusDp = prefs.customization.clampedCornerDp,
            previewTextStyleKey = prefs.customization.previewTextStyleKey,
            automation = safeAuto
        )
        val payload = FullBackupPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            metadata = BackupMetadata(
                appVersion = BuildConfig.VERSION_NAME,
                exportedAtEpochSec = System.currentTimeMillis() / 1000L
            ),
            settings = safeSettings,
            presets = presets,
            rules = ruleDao.observeAll().first().map {
                BackupRule(it.title, it.triggerType, it.triggerParam, it.presetId, it.priority, it.enabled)
            },
            quests = questDao.observeAll().first().map {
                BackupQuest(
                    title = it.title,
                    game = it.game,
                    type = it.type,
                    requiredMin = it.requiredMin,
                    loggedSec = it.loggedSec,
                    reward = it.reward,
                    rewardOrbs = it.rewardOrbs,
                    startAt = it.startAt,
                    expireAt = it.expireAt,
                    status = it.status,
                    notes = it.notes,
                    platform = it.platform,
                    packageName = it.packageName,
                    sourceKind = it.sourceKind,
                    checklistJson = QuestRequirementAnalyzer.encodeChecklist(
                        QuestRequirementAnalyzer.decodeChecklist(it.checklistJson)
                    ),
                    scheduledStartAt = it.scheduledStartAt,
                    scheduledEndAt = it.scheduledEndAt
                )
            },
            orbs = orbsDao.observeAll().first().map {
                BackupOrbs(it.note, it.deltaOrbs, it.createdAt)
            },
            wishlist = wishlistDao.observeAll().first().map {
                BackupWish(it.name, it.costOrbs)
            }
        )
        return json.encodeToString(payload)
    }

    fun parseAndValidate(rawJson: String): Result<ValidatedBackup> =
        parseAndValidate(json, rawJson)

    suspend fun restoreValidated(
        validated: ValidatedBackup,
        strategy: RestoreConflictStrategy
    ): Result<RestoreOutcome> = restoreValidatedWithStorage(validated, strategy, roomStorage)

    suspend fun restoreAll(rawJson: String): Result<String> {
        val validated = parseAndValidate(rawJson).getOrElse { return Result.failure(it) }
        return restoreValidated(validated, RestoreConflictStrategy.MERGE).map { it.formatSummary() }
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
        const val MAX_BACKUP_BYTES = 2 * 1024 * 1024
        private const val MAX_PRESETS = 250
        private const val MAX_RULES = 200
        private const val MAX_QUESTS = 300
        private const val MAX_ORBS = 1_000
        private const val MAX_WISHLIST = 200

        fun stripLocalPath(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return if (DiscordAssetSanitizer.isLocalAndroidPath(trimmed)) "" else trimmed
        }

        fun sanitizeActivityForTransfer(activity: ActivityModel): ActivityModel = activity.copy(
            largeImage = stripLocalPath(activity.largeImage),
            smallImage = stripLocalPath(activity.smallImage),
            inviteCoverImage = stripLocalPath(activity.inviteCoverImage)
        )

        private fun sanitizeActivityJson(json: Json, raw: String): String {
            val decoded = runCatching { json.decodeFromString<ActivityModel>(raw) }.getOrNull() ?: return raw
            return json.encodeToString(sanitizeActivityForTransfer(decoded))
        }

        private fun sanitizeTagsJson(json: Json, raw: String): String {
            val tags = runCatching { json.decodeFromString<List<String>>(raw) }
                .getOrDefault(emptyList())
                .map { it.trim().take(24) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(10)
            return json.encodeToString(tags)
        }

        fun parseAndValidate(json: Json, rawJson: String): Result<ValidatedBackup> = runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "Backup file is empty." }
            val byteLen = trimmed.toByteArray(Charsets.UTF_8).size
            require(byteLen <= MAX_BACKUP_BYTES) { "Backup exceeds 2 MB safety limit ($byteLen bytes)." }

            val root = json.parseToJsonElement(trimmed)
            require(root is JsonObject) { "Backup JSON must be an object." }

            val decoded = json.decodeFromString<FullBackupPayload>(trimmed)
            require(decoded.schemaVersion in 1..CURRENT_SCHEMA_VERSION) {
                "Unsupported backup schema version: ${decoded.schemaVersion} (supported: 1..$CURRENT_SCHEMA_VERSION)."
            }
            require(decoded.presets.size <= MAX_PRESETS) { "Too many presets in backup (max $MAX_PRESETS)." }
            require(decoded.rules.size <= MAX_RULES) { "Too many automation rules in backup (max $MAX_RULES)." }
            require(decoded.quests.size <= MAX_QUESTS) { "Too many quests in backup (max $MAX_QUESTS)." }
            require(decoded.orbs.size <= MAX_ORBS) { "Too many orbs entries in backup (max $MAX_ORBS)." }
            require(decoded.wishlist.size <= MAX_WISHLIST) { "Too many wishlist items in backup (max $MAX_WISHLIST)." }

            val notes = mutableListOf<String>()
            var strippedLocalPaths = 0

            val seenExportIds = HashSet<Long>()
            val cleanPresets = decoded.presets.mapIndexed { idx, bp ->
                val act = runCatching { json.decodeFromString<ActivityModel>(bp.activityJson) }
                    .getOrElse { throw IllegalArgumentException("Preset #${idx + 1} (${bp.title}) has invalid activity data.") }
                val cleanAct = sanitizeActivityForTransfer(act)
                if (cleanAct != act) strippedLocalPaths++
                val safeExportId = bp.exportId.coerceAtLeast(0L)
                if (safeExportId > 0L) {
                    require(seenExportIds.add(safeExportId)) {
                        "Backup contains duplicate preset exportId: $safeExportId."
                    }
                }
                bp.copy(
                    exportId = safeExportId,
                    title = PresetTransfer.normalizeTitle(bp.title, fallback = "Restored Preset ${idx + 1}"),
                    folder = PresetTransfer.normalizeFolder(bp.folder),
                    tagsJson = sanitizeTagsJson(json, bp.tagsJson),
                    activityJson = json.encodeToString(cleanAct)
                )
            }
            if (strippedLocalPaths > 0) {
                notes += "$strippedLocalPaths preset(s) had local device image paths removed for portability."
            }

            val exportedPresetIds = cleanPresets.mapNotNull { it.exportId.takeIf { id -> id > 0L } }.toSet()

            var skippedInvalidRules = 0
            var unmappableRuleRefs = 0
            val cleanRules = decoded.rules.mapNotNull { br ->
                val validType = runCatching { TriggerType.valueOf(br.triggerType) }.getOrNull()
                if (validType == null) {
                    skippedInvalidRules++
                    return@mapNotNull null
                }
                val safePresetId = br.presetId.coerceAtLeast(0L)
                if (safePresetId == 0L || safePresetId !in exportedPresetIds) {
                    unmappableRuleRefs++
                }
                br.copy(
                    title = PresetTransfer.normalizeTitle(br.title, fallback = "Restored Rule"),
                    triggerType = validType.name,
                    triggerParam = br.triggerParam.trim().take(128),
                    presetId = safePresetId,
                    priority = br.priority.coerceIn(-100, 1000)
                )
            }
            if (skippedInvalidRules > 0) {
                notes += "$skippedInvalidRules rule(s) with unsupported trigger types were skipped."
            }
            if (unmappableRuleRefs > 0) {
                notes += "$unmappableRuleRefs rule(s) reference missing or unmappable preset IDs and will be skipped on restore."
            }

            val cleanQuests = decoded.quests.map { bq ->
                val validType = runCatching { QuestType.valueOf(bq.type) }.getOrDefault(QuestType.PLAY).name
                val validStatus = runCatching { QuestStatus.valueOf(bq.status) }.getOrDefault(QuestStatus.TODO).name
                val validPlatform = QuestPlatform.fromKey(bq.platform).name
                val validSourceKind = QuestSourceKind.fromKey(bq.sourceKind).name
                val cleanPackage = bq.packageName.replace(Regex("[\\r\\n\\s]+"), "").trim().take(128)
                val cleanChecklist = QuestRequirementAnalyzer.encodeChecklist(
                    QuestRequirementAnalyzer.decodeChecklist(bq.checklistJson)
                )
                val safeSchedStart = bq.scheduledStartAt.coerceAtLeast(0L)
                val safeSchedEnd = if (bq.scheduledEndAt > 0L && bq.scheduledEndAt >= safeSchedStart) {
                    bq.scheduledEndAt
                } else {
                    0L
                }
                bq.copy(
                    title = PresetTransfer.normalizeTitle(bq.title, fallback = "Restored Quest"),
                    game = bq.game.trim().take(80),
                    type = validType,
                    requiredMin = bq.requiredMin.coerceIn(1, 10_000),
                    loggedSec = bq.loggedSec.coerceAtLeast(0L),
                    reward = bq.reward.trim().take(120),
                    rewardOrbs = bq.rewardOrbs.coerceIn(0, 1_000_000),
                    status = validStatus,
                    notes = bq.notes.trim().take(500),
                    platform = validPlatform,
                    packageName = cleanPackage,
                    sourceKind = validSourceKind,
                    checklistJson = cleanChecklist,
                    scheduledStartAt = safeSchedStart,
                    scheduledEndAt = safeSchedEnd
                )
            }

            val cleanOrbs = decoded.orbs
                .filter { it.deltaOrbs != 0 }
                .map { bo ->
                    bo.copy(
                        note = bo.note.trim().take(120).ifEmpty { "Orbs" },
                        deltaOrbs = bo.deltaOrbs.coerceIn(-1_000_000, 1_000_000)
                    )
                }

            val cleanWishlist = decoded.wishlist
                .filter { it.name.isNotBlank() && it.costOrbs > 0 }
                .map { bw ->
                    bw.copy(
                        name = bw.name.trim().take(100),
                        costOrbs = bw.costOrbs.coerceIn(1, 10_000_000)
                    )
                }

            val cleanSettings = decoded.settings?.let { st ->
                val cleanedAuto = st.automation?.let { auto ->
                    val cleanedRot = auto.rotationPresetIds.filter { it > 0L }.distinct().take(50)
                    val unmappableRot = cleanedRot.count { it !in exportedPresetIds }
                    if (unmappableRot > 0) {
                        notes += "$unmappableRot rotation preset reference(s) cannot be mapped and will be dropped."
                    }
                    val safeFallbackId = auto.fallbackPresetId.coerceAtLeast(0L)
                    if (safeFallbackId > 0L && safeFallbackId !in exportedPresetIds) {
                        notes += "Fallback preset reference cannot be mapped and will be reset to Keep Current."
                    }
                    auto.copy(
                        nowPlayingDefaultImage = stripLocalPath(auto.nowPlayingDefaultImage),
                        rotationIntervalSec = auto.rotationIntervalSec.coerceIn(20L, 600L),
                        rotationPresetIds = cleanedRot,
                        fallbackPolicyKey = FallbackPolicy.fromKey(auto.fallbackPolicyKey).name,
                        fallbackPresetId = safeFallbackId
                    )
                }
                st.copy(automation = cleanedAuto)
            }

            val totalDataItems = cleanPresets.size + cleanRules.size + cleanQuests.size + cleanOrbs.size + cleanWishlist.size
            require(totalDataItems > 0 || cleanSettings != null) {
                "Backup contains no restorable presets, rules, quests, or settings."
            }

            val sanitizedPayload = decoded.copy(
                presets = cleanPresets,
                rules = cleanRules,
                quests = cleanQuests,
                orbs = cleanOrbs,
                wishlist = cleanWishlist,
                settings = cleanSettings
            )
            val summary = BackupPreviewSummary(
                schemaVersion = decoded.schemaVersion,
                sourceAppVersion = decoded.metadata?.appVersion?.take(32),
                presetCount = cleanPresets.size,
                ruleCount = cleanRules.size,
                questCount = cleanQuests.size,
                orbsCount = cleanOrbs.size,
                wishlistCount = cleanWishlist.size,
                includesSafeSettings = cleanSettings != null,
                includesAutomationSettings = cleanSettings?.automation != null,
                notes = notes
            )
            ValidatedBackup(sanitizedPayload, summary)
        }

        private val canonicalCompareJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }

        private fun canonicalActivityKey(rawJson: String): String {
            val decoded = runCatching { canonicalCompareJson.decodeFromString<ActivityModel>(rawJson) }.getOrNull()
                ?: return rawJson.trim()
            return canonicalCompareJson.encodeToString(sanitizeActivityForTransfer(decoded))
        }

        internal suspend fun restoreValidatedWithStorage(
            validated: ValidatedBackup,
            strategy: RestoreConflictStrategy,
            storage: BackupRestoreStorage,
            nowMs: Long = System.currentTimeMillis()
        ): Result<RestoreOutcome> = try {
            val p = validated.payload
            var presetsRestored = 0
            var presetsSkipped = 0
            var rulesRestored = 0
            var rulesSkippedInvalidPreset = 0
            var automationRefsDropped = 0
            var questsRestored = 0
            var orbsRestored = 0
            var wishlistRestored = 0
            val presetIdMap = mutableMapOf<Long, Long>()
            val validTargetPresetIds = mutableSetOf<Long>()

            storage.runInTransaction {
                if (strategy == RestoreConflictStrategy.REPLACE) {
                    storage.clearAllTables()
                }

                val existingPresets = if (strategy == RestoreConflictStrategy.MERGE) {
                    storage.getAllPresets()
                } else {
                    emptyList()
                }
                existingPresets.forEach { validTargetPresetIds += it.id }
                val existingCanonical = existingPresets.associate { it.id to canonicalActivityKey(it.activityJson) }
                val usedTitles = existingPresets.map { it.title }.toMutableList()

                p.presets.forEach { bp ->
                    if (strategy == RestoreConflictStrategy.MERGE) {
                        val bpCanonical = canonicalActivityKey(bp.activityJson)
                        val exactDup = existingPresets.firstOrNull {
                            it.title.equals(bp.title, ignoreCase = true) && existingCanonical[it.id] == bpCanonical
                        }
                        if (exactDup != null) {
                            if (bp.exportId > 0L) presetIdMap[bp.exportId] = exactDup.id
                            presetsSkipped++
                            return@forEach
                        }
                    }
                    val uniqueTitle = PresetTransfer.deduplicateTitle(bp.title, usedTitles).also { usedTitles += it }
                    val newId = storage.upsertPreset(
                        PresetEntity(
                            title = uniqueTitle,
                            folder = bp.folder,
                            tagsJson = bp.tagsJson,
                            activityJson = bp.activityJson,
                            favorite = bp.favorite,
                            createdAt = nowMs,
                            updatedAt = nowMs
                        )
                    )
                    validTargetPresetIds += newId
                    if (bp.exportId > 0L) presetIdMap[bp.exportId] = newId
                    presetsRestored++
                }

                val existingRuleKeys = if (strategy == RestoreConflictStrategy.MERGE) {
                    storage.getAllRules().map {
                        "${it.title.lowercase(Locale.ROOT)}|${it.triggerType}|${it.triggerParam}|${it.presetId}"
                    }.toMutableSet()
                } else {
                    mutableSetOf()
                }

                p.rules.forEach { br ->
                    // Never fall back to raw source device preset IDs; every restored rule MUST target a verified mapped preset ID.
                    val mappedPresetId = presetIdMap[br.presetId]?.takeIf { it in validTargetPresetIds }
                    if (mappedPresetId == null) {
                        rulesSkippedInvalidPreset++
                        return@forEach
                    }
                    val sig = "${br.title.lowercase(Locale.ROOT)}|${br.triggerType}|${br.triggerParam}|$mappedPresetId"
                    if (strategy == RestoreConflictStrategy.MERGE && !existingRuleKeys.add(sig)) {
                        return@forEach
                    }
                    storage.upsertRule(
                        AutomationRuleEntity(
                            title = br.title,
                            triggerType = br.triggerType,
                            triggerParam = br.triggerParam,
                            presetId = mappedPresetId,
                            priority = br.priority,
                            enabled = br.enabled
                        )
                    )
                    rulesRestored++
                }

                val existingQuestKeys = if (strategy == RestoreConflictStrategy.MERGE) {
                    storage.getAllQuests().map { "${it.title.lowercase(Locale.ROOT)}|${it.startAt}" }.toMutableSet()
                } else {
                    mutableSetOf()
                }
                p.quests.forEach { bq ->
                    val sig = "${bq.title.lowercase(Locale.ROOT)}|${bq.startAt}"
                    if (strategy == RestoreConflictStrategy.MERGE && !existingQuestKeys.add(sig)) return@forEach
                    storage.upsertQuest(
                        QuestEntity(
                            title = bq.title,
                            game = bq.game,
                            type = bq.type,
                            requiredMin = bq.requiredMin,
                            loggedSec = bq.loggedSec,
                            reward = bq.reward,
                            rewardOrbs = bq.rewardOrbs,
                            startAt = bq.startAt,
                            expireAt = bq.expireAt,
                            status = bq.status,
                            notes = bq.notes,
                            platform = bq.platform,
                            packageName = bq.packageName,
                            sourceKind = bq.sourceKind,
                            checklistJson = bq.checklistJson,
                            scheduledStartAt = bq.scheduledStartAt,
                            scheduledEndAt = bq.scheduledEndAt,
                            lastObservationJson = ""
                        )
                    )
                    questsRestored++
                }

                val existingOrbsKeys = if (strategy == RestoreConflictStrategy.MERGE) {
                    storage.getAllOrbs().map { "${it.note}|${it.deltaOrbs}|${it.createdAt}" }.toMutableSet()
                } else {
                    mutableSetOf()
                }
                p.orbs.forEach { bo ->
                    val sig = "${bo.note}|${bo.deltaOrbs}|${bo.createdAt}"
                    if (strategy == RestoreConflictStrategy.MERGE && !existingOrbsKeys.add(sig)) return@forEach
                    storage.insertOrbs(OrbsEntryEntity(note = bo.note, deltaOrbs = bo.deltaOrbs, createdAt = bo.createdAt))
                    orbsRestored++
                }

                val existingWishKeys = if (strategy == RestoreConflictStrategy.MERGE) {
                    storage.getAllWishlist().map { "${it.name.lowercase(Locale.ROOT)}|${it.costOrbs}" }.toMutableSet()
                } else {
                    mutableSetOf()
                }
                p.wishlist.forEach { bw ->
                    val sig = "${bw.name.lowercase(Locale.ROOT)}|${bw.costOrbs}"
                    if (strategy == RestoreConflictStrategy.MERGE && !existingWishKeys.add(sig)) return@forEach
                    storage.upsertWishlist(WishlistItemEntity(name = bw.name, costOrbs = bw.costOrbs))
                    wishlistRestored++
                }
            }

            // Apply safe non-sensitive UI & automation config only after Room transaction commits
            var settingsRestored = false
            val currentAuto = storage.getCurrentAutomationPrefs()
            p.settings?.let { st ->
                storage.applySafeSettings(st)
                st.automation?.let { auto ->
                    val distinctSrcRot = auto.rotationPresetIds.filter { it > 0L }.distinct()
                    val mappedRotation = distinctSrcRot.mapNotNull { id ->
                        presetIdMap[id]?.takeIf { it in validTargetPresetIds }
                    }.distinct()
                    automationRefsDropped += (distinctSrcRot.size - mappedRotation.size).coerceAtLeast(0)

                    val mappedFallback = if (auto.fallbackPresetId > 0L) {
                        presetIdMap[auto.fallbackPresetId]?.takeIf { it in validTargetPresetIds } ?: 0L
                    } else {
                        0L
                    }
                    val fallbackDropped = auto.fallbackPresetId > 0L && mappedFallback == 0L
                    if (fallbackDropped) automationRefsDropped++

                    val parsedPolicy = FallbackPolicy.fromKey(auto.fallbackPolicyKey)
                    val effectivePolicy = if (fallbackDropped && parsedPolicy == FallbackPolicy.APPLY_DEFAULT_PRESET) {
                        FallbackPolicy.KEEP_CURRENT
                    } else {
                        parsedPolicy
                    }

                    storage.setAutomationPrefs(
                        PersistedAutomationPrefs(
                            // Never silently turn automation ON during restore; preserve current master switch state
                            enabled = currentAuto.enabled,
                            nowPlayingEnabled = auto.nowPlayingEnabled,
                            nowPlayingDefaultImage = stripLocalPath(auto.nowPlayingDefaultImage),
                            rotationPresetIds = mappedRotation,
                            rotationIntervalSec = auto.rotationIntervalSec.coerceIn(20L, 600L),
                            fallbackPolicyKey = effectivePolicy.name,
                            fallbackPresetId = mappedFallback
                        )
                    )
                }
                settingsRestored = true
            }

            // On REPLACE without bundled automation settings (e.g. V1 backup), all pre-existing presets were wiped,
            // so any prior rotation/fallback preset IDs MUST be cleared unconditionally (never matched against new IDs).
            if (strategy == RestoreConflictStrategy.REPLACE && p.settings?.automation == null) {
                val dropped = currentAuto.rotationPresetIds.size +
                    (if (currentAuto.fallbackPresetId > 0L) 1 else 0)
                if (dropped > 0) {
                    automationRefsDropped += dropped
                    val currentPolicy = FallbackPolicy.fromKey(currentAuto.fallbackPolicyKey)
                    val nextPolicy = if (currentPolicy == FallbackPolicy.APPLY_DEFAULT_PRESET) {
                        FallbackPolicy.KEEP_CURRENT
                    } else {
                        currentPolicy
                    }
                    storage.setAutomationPrefs(
                        currentAuto.copy(
                            rotationPresetIds = emptyList(),
                            fallbackPresetId = 0L,
                            fallbackPolicyKey = nextPolicy.name
                        )
                    )
                }
            }

            Result.success(
                RestoreOutcome(
                    strategy = strategy,
                    presetsRestored = presetsRestored,
                    presetsSkippedDuplicates = presetsSkipped,
                    rulesRestored = rulesRestored,
                    rulesSkippedInvalidPreset = rulesSkippedInvalidPreset,
                    automationRefsDropped = automationRefsDropped,
                    questsRestored = questsRestored,
                    orbsRestored = orbsRestored,
                    wishlistRestored = wishlistRestored,
                    settingsRestored = settingsRestored
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
