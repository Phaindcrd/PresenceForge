package phaindcrd.presenceforge.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.QuestEntity
import phaindcrd.presenceforge.data.db.QuestPlatform
import phaindcrd.presenceforge.data.db.QuestSourceKind
import phaindcrd.presenceforge.data.db.QuestStatus
import phaindcrd.presenceforge.data.db.QuestType
import kotlin.math.roundToInt

data class QuestRecommendation(
    val questId: Long,
    val title: String,
    val score: Int,
    val explanation: String
)

data class QuestIntelligenceSummary(
    val totalQuests: Int,
    val activeQuests: Int,
    val confirmedCompleted: Int,
    val expiredMissed: Int,
    val totalLoggedMinutes: Long,
    val topFailureCodes: List<Pair<String, Int>>,
    val recommendedNext: QuestRecommendation?
)

@Serializable
data class ExportedQuestRecord(
    val title: String,
    val game: String = "",
    val type: String = QuestType.PLAY.name,
    val platform: String = QuestPlatform.ANDROID.name,
    val packageName: String = "",
    val requiredMin: Int = 15,
    val reward: String = "",
    val rewardOrbs: Int = 0,
    val expireAt: Long = 0L,
    val notes: String = "",
    val checklist: List<QuestRequirementStep> = emptyList()
)

@Serializable
data class QuestExportBundle(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = 0L,
    val quests: List<ExportedQuestRecord>
)

/**
 * Pure Quest Intelligence & validated local JSON/CSV export/import engine.
 * Computes honest summaries from local records and user-confirmed outcomes only;
 * never fabricates Discord rewards, eligibility, or remote completion stats.
 */
object QuestIntelligenceEngine {
    const val CURRENT_SCHEMA_VERSION = 1
    const val MAX_IMPORT_BYTES = 256 * 1024
    private const val MAX_IMPORT_QUESTS = 100

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun summarize(
        quests: List<QuestEntity>,
        events: List<QuestEventEntry>,
        installedChecker: ((String) -> Boolean)? = null,
        nowMs: Long = System.currentTimeMillis()
    ): QuestIntelligenceSummary {
        var activeCount = 0
        var confirmedDone = 0
        var expiredMissed = 0
        var totalSec = 0L

        val candidates = mutableListOf<QuestRecommendation>()
        for (q in quests) {
            totalSec += q.loggedSec.coerceAtLeast(0L)
            val st = QuestStatus.fromKey(q.status)
            when {
                st == QuestStatus.DONE || st == QuestStatus.CLAIMED -> confirmedDone++
                q.expireAt <= nowMs -> expiredMissed++
                else -> {
                    activeCount++
                    candidates += scoreCandidate(q, installedChecker, nowMs)
                }
            }
        }

        val topFailures = events
            .filter { it.severity == QuestLogSeverity.ERROR || it.severity == QuestLogSeverity.WARN }
            .groupingBy { it.code }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key to it.value }

        return QuestIntelligenceSummary(
            totalQuests = quests.size,
            activeQuests = activeCount,
            confirmedCompleted = confirmedDone,
            expiredMissed = expiredMissed,
            totalLoggedMinutes = (totalSec / 60L),
            topFailureCodes = topFailures,
            recommendedNext = candidates.maxByOrNull { it.score }
        )
    }

    private fun scoreCandidate(
        q: QuestEntity,
        installedChecker: ((String) -> Boolean)?,
        nowMs: Long
    ): QuestRecommendation {
        val hoursLeft = ((q.expireAt - nowMs).coerceAtLeast(0L) / 3_600_000.0)
        val remMin = ((q.requiredMin.coerceAtLeast(1) * 60L - q.loggedSec).coerceAtLeast(60L) / 60.0).roundToInt()
        val platform = QuestPlatform.fromKey(q.platform)

        var score = 0
        val reasons = mutableListOf<String>()

        when {
            hoursLeft <= 12 -> { score += 50; reasons += "ends in <12h" }
            hoursLeft <= 48 -> { score += 35; reasons += "ends within 48h" }
            hoursLeft <= 120 -> { score += 15; reasons += "ends within 5d" }
            else -> score += 5
        }

        if (remMin <= 15) {
            score += 20
            reasons += "${remMin}m remaining"
        } else if (remMin <= 30) {
            score += 10
            reasons += "${remMin}m remaining"
        }

        if (q.loggedSec > 0L) {
            score += 15
            reasons += "already started"
        }

        if (platform == QuestPlatform.ANDROID) {
            val installed = q.packageName.isBlank() || (installedChecker?.invoke(q.packageName) != false)
            if (installed) {
                score += 15
                reasons += "ready on Android"
            } else {
                score -= 20
                reasons += "target app not installed"
            }
        } else {
            reasons += "requires ${platform.label}"
        }

        return QuestRecommendation(
            questId = q.id,
            title = q.title,
            score = score,
            explanation = reasons.joinToString(" · ").ifBlank { "earliest deadline" }
        )
    }

    fun exportJson(quests: List<QuestEntity>, nowMs: Long = System.currentTimeMillis()): String {
        val records = quests.map { q ->
            ExportedQuestRecord(
                title = q.title,
                game = q.game,
                type = q.type,
                platform = q.platform,
                packageName = q.packageName,
                requiredMin = q.requiredMin,
                reward = q.reward,
                rewardOrbs = q.rewardOrbs,
                expireAt = q.expireAt,
                notes = q.notes,
                checklist = QuestRequirementAnalyzer.decodeChecklist(q.checklistJson)
            )
        }
        return json.encodeToString(QuestExportBundle(CURRENT_SCHEMA_VERSION, nowMs, records))
    }

    fun importJson(raw: String, nowMs: Long = System.currentTimeMillis()): Result<List<QuestEntity>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Quest import JSON is empty." }
        require(trimmed.toByteArray(Charsets.UTF_8).size <= MAX_IMPORT_BYTES) {
            "Quest import exceeds 256 KB safety limit."
        }
        val bundle = json.decodeFromString<QuestExportBundle>(trimmed)
        require(bundle.schemaVersion in 1..CURRENT_SCHEMA_VERSION) {
            "Unsupported Quest schema version: ${bundle.schemaVersion}."
        }
        require(bundle.quests.isNotEmpty()) { "No quests found in import file." }
        bundle.quests.take(MAX_IMPORT_QUESTS).map { rec ->
            val cleanTitle = rec.title.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(80).ifEmpty { "Imported Quest" }
            val cleanGame = rec.game.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(60)
            val safeType = runCatching { QuestType.valueOf(rec.type) }.getOrDefault(QuestType.PLAY)
            val safePlatform = QuestPlatform.fromKey(rec.platform)
            val safeMin = rec.requiredMin.coerceIn(1, 600)
            val safeExpire = if (rec.expireAt > nowMs) rec.expireAt else nowMs + 3L * 86_400_000L
            val importedChecklist = QuestRequirementAnalyzer.sanitizeChecklist(rec.checklist)
            val checklist = importedChecklist.ifEmpty {
                QuestRequirementAnalyzer.buildDefaultChecklist(cleanTitle, cleanGame, safeType, safePlatform, safeMin)
            }
            QuestEntity(
                title = cleanTitle,
                game = cleanGame,
                type = safeType.name,
                requiredMin = safeMin,
                reward = rec.reward.trim().take(80),
                rewardOrbs = rec.rewardOrbs.coerceIn(0, 100_000),
                startAt = nowMs,
                expireAt = safeExpire,
                status = QuestStatus.TODO.name,
                notes = rec.notes.trim().take(400),
                platform = safePlatform.name,
                packageName = rec.packageName.replace(Regex("[\\r\\n\\s]+"), "").trim().take(120),
                sourceKind = QuestSourceKind.IMPORTED.name,
                checklistJson = QuestRequirementAnalyzer.encodeChecklist(checklist)
            )
        }
    }

    fun exportCsv(quests: List<QuestEntity>): String = buildString {
        appendLine("id,title,game,platform,type,status,logged_min,required_min,reward_orbs,source")
        quests.forEach { q ->
            fun esc(raw: String): String {
                val flattened = raw.replace("\r", "").replace("\n", " ")
                val trimmedStart = flattened.trimStart()
                val safe = if (trimmedStart.isNotEmpty() && trimmedStart[0] in charArrayOf('=', '+', '-', '@', '\t')) {
                    "'$flattened"
                } else {
                    flattened
                }
                return "\"${safe.replace("\"", "\"\"")}\""
            }
            appendLine(
                listOf(
                    q.id.toString(),
                    esc(q.title),
                    esc(q.game),
                    esc(q.platform),
                    esc(q.type),
                    esc(q.status),
                    (q.loggedSec / 60L).toString(),
                    q.requiredMin.toString(),
                    q.rewardOrbs.toString(),
                    esc(q.sourceKind)
                ).joinToString(",")
            )
        }
    }
}
