package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer
import java.util.Locale

enum class ArtworkOrigin {
    EMPTY,
    BUILT_IN_GIF,
    BUILT_IN_STATIC,
    DISCORD_PORTAL,
    EXTERNAL_HTTPS,
    LOCAL_ONLY,
    CUSTOM_KEY
}

data class DynamicVariableSpec(
    val token: String,
    val label: String
)

/**
 * Pure, Compose-free helper for Presence Composer workflows:
 * - Time-coalesced undo/redo history so rapid typing does not flood the undo stack one character at a time.
 * - Deterministic artwork source classification (Built-in GIF, Built-in Static, Portal, HTTPS URL, Local).
 * - Multi-token search filtering across asset keys.
 * - Canonical dynamic variable catalog aligned with [TemplateEngine].
 */
object PresenceComposerHelper {

    val dynamicVariables: List<DynamicVariableSpec> = listOf(
        DynamicVariableSpec("{time}", "Time"),
        DynamicVariableSpec("{date}", "Date"),
        DynamicVariableSpec("{battery}", "Battery"),
        DynamicVariableSpec("{charging}", "Charging"),
        DynamicVariableSpec("{app}", "App"),
        DynamicVariableSpec("{track}", "Track"),
        DynamicVariableSpec("{artist}", "Artist")
    )

    fun classifyArtworkOrigin(
        rawValue: String,
        portalAssetKeys: Set<String> = emptySet()
    ): ArtworkOrigin {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) return ArtworkOrigin.EMPTY
        if (DiscordAssetSanitizer.isLocalAndroidPath(trimmed)) return ArtworkOrigin.LOCAL_ONLY
        if (BuiltInArtworkUrlResolver.isBuiltInAnimatedKey(trimmed)) return ArtworkOrigin.BUILT_IN_GIF
        if (BuiltInArtworkUrlResolver.isKnownPublicArtworkKey(trimmed)) {
            val resolved = BuiltInArtworkUrlResolver.resolvePublicUrl(trimmed).orEmpty()
            return if (resolved.endsWith(".gif", ignoreCase = true) || resolved.endsWith(".webp", ignoreCase = true)) {
                ArtworkOrigin.BUILT_IN_GIF
            } else {
                ArtworkOrigin.BUILT_IN_STATIC
            }
        }
        if (portalAssetKeys.any { it.equals(trimmed, ignoreCase = true) }) return ArtworkOrigin.DISCORD_PORTAL
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return ArtworkOrigin.EXTERNAL_HTTPS
        }
        return ArtworkOrigin.CUSTOM_KEY
    }

    fun filterArtworkKeys(keys: List<String>, rawQuery: String): List<String> {
        val trimmed = rawQuery.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return keys
        val tokens = trimmed.split(Regex("[\\s_\\-/]+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return keys
        return keys.filter { key ->
            val normalized = key.lowercase(Locale.ROOT).replace('_', ' ')
            tokens.all { token -> normalized.contains(token) || key.contains(token, ignoreCase = true) }
        }
    }

    fun appendVariableToken(current: String, token: String, maxLen: Int): String {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) return current
        val sep = if (current.isBlank() || current.endsWith(" ")) "" else " "
        val candidate = "$current$sep$cleanToken"
        return if (candidate.length <= maxLen) candidate else current
    }
}

/**
 * Bounded, deterministic undo/redo stack with optional per-field coalescing.
 * Rapid edits sharing the same non-null [groupKey] within [coalesceWindowMs] keep the original
 * pre-burst snapshot so a single Undo reverts the whole typing burst instead of a single character.
 */
class PresenceUndoHistory<T>(
    private val maxEntries: Int = 40,
    private val coalesceWindowMs: Long = 750L
) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()
    private var lastGroupKey: String? = null
    private var lastEditAtMs: Long = Long.MIN_VALUE

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoDepth: Int get() = undoStack.size
    val redoDepth: Int get() = redoStack.size

    fun recordBeforeChange(previous: T, groupKey: String? = null, nowMs: Long = System.currentTimeMillis()) {
        val shouldCoalesce = groupKey != null &&
            groupKey == lastGroupKey &&
            undoStack.isNotEmpty() &&
            lastEditAtMs != Long.MIN_VALUE &&
            (nowMs - lastEditAtMs) in 0..coalesceWindowMs

        if (!shouldCoalesce) {
            if (undoStack.size >= maxEntries) undoStack.removeFirst()
            undoStack.addLast(previous)
        }
        redoStack.clear()
        lastGroupKey = groupKey
        lastEditAtMs = nowMs
    }

    fun undo(current: T): T? {
        val prev = undoStack.removeLastOrNull() ?: return null
        if (redoStack.size >= maxEntries) redoStack.removeFirst()
        redoStack.addLast(current)
        lastGroupKey = null
        lastEditAtMs = Long.MIN_VALUE
        return prev
    }

    fun redo(current: T): T? {
        val next = redoStack.removeLastOrNull() ?: return null
        if (undoStack.size >= maxEntries) undoStack.removeFirst()
        undoStack.addLast(current)
        lastGroupKey = null
        lastEditAtMs = Long.MIN_VALUE
        return next
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        lastGroupKey = null
        lastEditAtMs = Long.MIN_VALUE
    }
}
