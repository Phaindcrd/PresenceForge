package phaindcrd.presenceforge.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.QuestPlatform
import phaindcrd.presenceforge.data.db.QuestType
import java.util.Locale

@Serializable
enum class RequirementKind {
    ACCEPT_IN_DISCORD,
    LAUNCH_APP,
    PLAY_DURATION,
    WATCH_CONTENT,
    MANUAL_VERIFICATION,
    CUSTOM_ACTION
}

@Serializable
enum class ExtractionConfidence {
    EXPLICIT,
    INFERRED,
    UNCERTAIN
}

@Serializable
data class QuestRequirementStep(
    val id: String,
    val title: String,
    val kind: RequirementKind,
    val durationMinutes: Int? = null,
    val completed: Boolean = false,
    val confidence: ExtractionConfidence = ExtractionConfidence.EXPLICIT,
    val requiresManualVerification: Boolean = true,
    val note: String = ""
)

data class AnalyzedQuestProposal(
    val suggestedTitle: String,
    val suggestedGame: String,
    val suggestedType: QuestType,
    val suggestedPlatform: QuestPlatform,
    val suggestedDurationMin: Int,
    val suggestedOrbs: Int,
    val steps: List<QuestRequirementStep>,
    val warnings: List<String>
)

/**
 * Pure, extensible Quest Requirement Analyzer.
 * Extracts structured, user-editable checklists from pasted Discord Quest descriptions without
 * inventing official eligibility rules or pretending Android can verify Discord completion.
 */
object QuestRequirementAnalyzer {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val durationMinRegex = Regex("""(?i)\b(\d{1,3})\s*(?:minutes?|mins?|min|m|phút)\b""")
    private val durationHourRegex = Regex("""(?i)\b(\d{1,2})\s*(?:hours?|hrs?|hr|h|giờ)\b""")
    private val orbsRegex = Regex("""(?i)\b(\d{2,5})\s*(?:discord\s+)?orbs?\b""")
    private val playGameRegex = Regex("""(?i)\b(?:play|playing|launch|stream)\s+([A-Za-z0-9][A-Za-z0-9\s:'\-]{1,36}?)(?:\s+(?:for|on|in|with|using)\b|[.,!\n]|$)""")

    fun analyzeDescription(rawDescription: String): AnalyzedQuestProposal {
        val text = rawDescription.trim()
        val lower = text.lowercase(Locale.ROOT)
        val warnings = mutableListOf<String>()

        // 1. Detect duration (never fabricate if missing; mark UNCERTAIN when defaulted)
        val explicitMin = durationMinRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val explicitHr = durationHourRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val (durationMin, durationConf) = when {
            explicitMin != null -> explicitMin.coerceIn(1, 600) to ExtractionConfidence.EXPLICIT
            explicitHr != null -> (explicitHr * 60).coerceIn(1, 600) to ExtractionConfidence.EXPLICIT
            else -> {
                warnings += "No duration found in description - defaulted to 15 min (verify manually)."
                15 to ExtractionConfidence.UNCERTAIN
            }
        }

        // 2. Detect platform hints honestly
        val platform = when {
            lower.contains("playstation") || lower.contains("xbox") || lower.contains("console") -> {
                warnings += "Console Quest detected - Android cannot observe console gameplay; track manually."
                QuestPlatform.CONSOLE
            }
            (lower.contains("pc") || lower.contains("desktop") || lower.contains("windows") || lower.contains("steam")) &&
                !lower.contains("android") && !lower.contains("mobile") -> {
                warnings += "PC/Desktop Quest detected - Android cannot inspect Windows processes; use manual tracking."
                QuestPlatform.PC
            }
            lower.contains("android") || lower.contains("mobile") -> QuestPlatform.ANDROID
            else -> {
                warnings += "Platform not explicitly stated - confirm whether Android is eligible in Discord."
                QuestPlatform.ANY
            }
        }

        // 3. Detect Quest activity kind
        val isWatch = lower.contains("watch") || lower.contains("video") || lower.contains("trailer")
        val isPlay = lower.contains("play") || lower.contains("stream") || lower.contains("game")
        val questType = when {
            isWatch && !isPlay -> QuestType.WATCH
            isPlay -> QuestType.PLAY
            else -> QuestType.OTHER
        }

        // 4. Extract optional game name & Orbs reward
        val detectedGame = playGameRegex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty().take(48)
        val detectedOrbs = orbsRegex.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 100_000) ?: 0

        val firstLine = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val suggestedTitle = when {
            detectedGame.isNotBlank() && isPlay -> "$detectedGame Quest"
            firstLine.isNotBlank() -> firstLine.take(56)
            else -> "Manual Discord Quest"
        }

        val steps = buildDefaultChecklist(
            title = suggestedTitle,
            game = detectedGame,
            type = questType,
            platform = platform,
            requiredMin = durationMin,
            durationConfidence = durationConf
        )

        return AnalyzedQuestProposal(
            suggestedTitle = suggestedTitle,
            suggestedGame = detectedGame,
            suggestedType = questType,
            suggestedPlatform = platform,
            suggestedDurationMin = durationMin,
            suggestedOrbs = detectedOrbs,
            steps = steps,
            warnings = warnings
        )
    }

    fun buildDefaultChecklist(
        title: String,
        game: String,
        type: QuestType,
        platform: QuestPlatform,
        requiredMin: Int,
        durationConfidence: ExtractionConfidence = ExtractionConfidence.EXPLICIT
    ): List<QuestRequirementStep> {
        val out = mutableListOf<QuestRequirementStep>()
        out += QuestRequirementStep(
            id = "step_accept",
            title = "Accept Quest in official Discord app",
            kind = RequirementKind.ACCEPT_IN_DISCORD,
            confidence = ExtractionConfidence.EXPLICIT,
            requiresManualVerification = true,
            note = "Discord requires explicit enrollment before progress counts."
        )
        when (type) {
            QuestType.PLAY -> {
                val targetName = game.ifBlank { title.ifBlank { "target game" } }
                out += QuestRequirementStep(
                    id = "step_launch",
                    title = "Launch $targetName on ${platform.label}",
                    kind = RequirementKind.LAUNCH_APP,
                    confidence = if (game.isNotBlank()) ExtractionConfidence.EXPLICIT else ExtractionConfidence.INFERRED,
                    requiresManualVerification = platform != QuestPlatform.ANDROID,
                    note = if (platform == QuestPlatform.ANDROID) {
                        "Local launch supported when Android package is linked."
                    } else {
                        "Must be launched directly on ${platform.label}."
                    }
                )
                out += QuestRequirementStep(
                    id = "step_duration",
                    title = "Play for $requiredMin minutes (track local session)",
                    kind = RequirementKind.PLAY_DURATION,
                    durationMinutes = requiredMin,
                    confidence = durationConfidence,
                    requiresManualVerification = true,
                    note = "Local timer tracks elapsed time only; Discord independently verifies progress."
                )
            }
            QuestType.WATCH -> {
                out += QuestRequirementStep(
                    id = "step_watch",
                    title = "Watch Quest video in Discord (${requiredMin}m)",
                    kind = RequirementKind.WATCH_CONTENT,
                    durationMinutes = requiredMin,
                    confidence = durationConfidence,
                    requiresManualVerification = true,
                    note = "Must be watched directly inside the official Discord client."
                )
            }
            QuestType.OTHER -> {
                out += QuestRequirementStep(
                    id = "step_custom",
                    title = "Complete documented Quest activity (${requiredMin}m)",
                    kind = RequirementKind.CUSTOM_ACTION,
                    durationMinutes = requiredMin,
                    confidence = ExtractionConfidence.UNCERTAIN,
                    requiresManualVerification = true,
                    note = "Edit this step to match official Discord instructions."
                )
            }
        }
        out += QuestRequirementStep(
            id = "step_claim",
            title = "Verify progress & claim reward in Discord",
            kind = RequirementKind.MANUAL_VERIFICATION,
            confidence = ExtractionConfidence.EXPLICIT,
            requiresManualVerification = true,
            note = "PresenceForge never auto-claims or fakes Quest completion."
        )
        return out
    }

    fun sanitizeChecklist(steps: List<QuestRequirementStep>): List<QuestRequirementStep> =
        steps.take(20).mapIndexedNotNull { idx, step ->
            val cleanTitle = step.title.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(120)
            if (cleanTitle.isEmpty()) return@mapIndexedNotNull null
            val cleanId = step.id.replace(Regex("[^A-Za-z0-9_\\-]"), "").take(40).ifEmpty { "step_${idx + 1}" }
            val cleanNote = step.note.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(240)
            step.copy(
                id = cleanId,
                title = cleanTitle,
                durationMinutes = step.durationMinutes?.coerceIn(1, 600),
                note = cleanNote
            )
        }

    fun encodeChecklist(steps: List<QuestRequirementStep>): String =
        json.encodeToString(sanitizeChecklist(steps))

    fun decodeChecklist(raw: String): List<QuestRequirementStep> {
        if (raw.isBlank() || raw.trim() == "[]") return emptyList()
        return runCatching { sanitizeChecklist(json.decodeFromString<List<QuestRequirementStep>>(raw)) }
            .getOrDefault(emptyList())
    }
}
