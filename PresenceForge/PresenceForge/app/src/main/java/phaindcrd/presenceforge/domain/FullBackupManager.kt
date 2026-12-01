package phaindcrd.presenceforge.domain

import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.*
import javax.inject.Inject
import javax.inject.Singleton

@Serializable data class BackupPreset(val title: String, val folder: String, val tagsJson: String, val activityJson: String, val favorite: Boolean)
@Serializable data class BackupRule(val title: String, val triggerType: String, val triggerParam: String, val presetId: Long, val priority: Int, val enabled: Boolean)
@Serializable data class BackupQuest(val title: String, val game: String, val type: String, val requiredMin: Int, val loggedSec: Long, val reward: String, val rewardOrbs: Int, val startAt: Long, val expireAt: Long, val status: String, val notes: String)
@Serializable data class BackupOrbs(val note: String, val deltaOrbs: Int, val createdAt: Long)
@Serializable data class BackupWish(val name: String, val costOrbs: Int)

@Serializable
data class FullBackupPayload(
    val schemaVersion: Int = 1,
    val presets: List<BackupPreset> = emptyList(),
    val rules: List<BackupRule> = emptyList(),
    val quests: List<BackupQuest> = emptyList(),
    val orbs: List<BackupOrbs> = emptyList(),
    val wishlist: List<BackupWish> = emptyList()
)

@Singleton
class FullBackupManager @Inject constructor(
    private val presetDao: PresetDao,
    private val ruleDao: AutomationRuleDao,
    private val questDao: QuestDao,
    private val orbsDao: OrbsDao,
    private val wishlistDao: WishlistDao,
    private val json: Json
) {
    suspend fun exportAll(): String {
        val payload = FullBackupPayload(
            presets = presetDao.observeAll().first().map { BackupPreset(it.title, it.folder, it.tagsJson, it.activityJson, it.favorite) },
            rules = ruleDao.observeAll().first().map { BackupRule(it.title, it.triggerType, it.triggerParam, it.presetId, it.priority, it.enabled) },
            quests = questDao.observeAll().first().map { BackupQuest(it.title, it.game, it.type, it.requiredMin, it.loggedSec, it.reward, it.rewardOrbs, it.startAt, it.expireAt, it.status, it.notes) },
            orbs = orbsDao.observeAll().first().map { BackupOrbs(it.note, it.deltaOrbs, it.createdAt) },
            wishlist = wishlistDao.observeAll().first().map { BackupWish(it.name, it.costOrbs) }
        )
        return json.encodeToString(payload)
    }

    suspend fun restoreAll(rawJson: String): Result<String> = runCatching {
        val p = json.decodeFromString<FullBackupPayload>(rawJson.trim())
        val now = System.currentTimeMillis()
        p.presets.forEach { presetDao.upsert(PresetEntity(title = it.title, folder = it.folder, tagsJson = it.tagsJson, activityJson = it.activityJson, favorite = it.favorite, createdAt = now, updatedAt = now)) }
        p.rules.forEach { ruleDao.upsert(AutomationRuleEntity(title = it.title, triggerType = it.triggerType, triggerParam = it.triggerParam, presetId = it.presetId, priority = it.priority, enabled = it.enabled)) }
        p.quests.forEach { questDao.upsert(QuestEntity(title = it.title, game = it.game, type = it.type, requiredMin = it.requiredMin, loggedSec = it.loggedSec, reward = it.reward, rewardOrbs = it.rewardOrbs, startAt = it.startAt, expireAt = it.expireAt, status = it.status, notes = it.notes)) }
        p.orbs.forEach { orbsDao.insert(OrbsEntryEntity(note = it.note, deltaOrbs = it.deltaOrbs, createdAt = it.createdAt)) }
        p.wishlist.forEach { wishlistDao.upsert(WishlistItemEntity(name = it.name, costOrbs = it.costOrbs)) }
        "Restored ${p.presets.size} presets, ${p.rules.size} rules, ${p.quests.size} quests."
    }
}
