package phaindcrd.presenceforge.domain

import androidx.annotation.StringRes
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.engine.ActivityModel
import java.text.BreakIterator
import java.util.Locale

enum class DecorationLevel(@StringRes val labelRes: Int) {
    CLEAN(R.string.deco_level_clean),
    MEDIUM(R.string.deco_level_medium),
    EXPRESSIVE(R.string.deco_level_expressive);

    companion object {
        fun fromKey(key: String): DecorationLevel = entries.firstOrNull { it.name == key } ?: CLEAN
    }
}

enum class AestheticDecorationStyle(
    val leftSymbol: String,
    val rightSymbol: String,
    val frameLeft: String,
    val frameRight: String,
    val separator: String,
    val expressiveFont: UnicodeFontStyle?
) {
    NONE("", "", "", "", " · ", null),
    GOTHIC("†", "†", "† ", " †", " 𖤐 ", UnicodeFontStyle.BOLD),
    Y2K("⋆", "⋆", "✧ ", " ✧", " ✦ ", UnicodeFontStyle.SMALL_CAPS),
    CYBER("⌁", "⌁", "⟨ ", " ⟩", " // ", UnicodeFontStyle.MONOSPACE),
    ANIME("✦", "✦", "「", "」", " ✧ ", null),
    SOFT("♡", "♡", "☾ ", " ☽", " ⋆ ", UnicodeFontStyle.ITALIC),
    GAMING("▸", "◂", "【", "】", " · ", UnicodeFontStyle.BOLD),
    MINIMAL("·", "·", "", "", " · ", null)
}

/**
 * Tasteful Unicode decoration, variation, sanitization, and surrogate/grapheme-safe truncation engine.
 *
 * Guarantees:
 * - Never injects or retains zero-width characters or BiDi override/isolate controls.
 * - Never splits UTF-16 surrogate pairs (e.g. mathematical alphanumeric symbols or emoji) or grapheme clusters.
 * - Always respects [DiscordLimits] across decorated fields and provides a deterministic plain-text fallback.
 */
object UnicodeDecorationEngine {

    val curatedSymbols: List<String> = listOf("†", "𖤐", "✦", "✧", "♡", "☾", "⌁", "⋆", "「」", "『』", "⟨⟩", "【】")

    private val reverseSmallCaps: Map<Char, Char> = mapOf(
        'ᴀ' to 'a', 'ʙ' to 'b', 'ᴄ' to 'c', 'ᴅ' to 'd', 'ᴇ' to 'e', 'ғ' to 'f', 'ɢ' to 'g', 'ʜ' to 'h',
        'ɪ' to 'i', 'ᴊ' to 'j', 'ᴋ' to 'k', 'ʟ' to 'l', 'ᴍ' to 'm', 'ɴ' to 'n', 'ᴏ' to 'o', 'ᴘ' to 'p',
        'ǫ' to 'q', 'ʀ' to 'r', 'ᴛ' to 't', 'ᴜ' to 'u', 'ᴠ' to 'v', 'ᴡ' to 'w', 'ʏ' to 'y', 'ᴢ' to 'z'
    )

    private val decorativeTrimChars: Set<Char> = setOf(
        '†', '✦', '✧', '♡', '☾', '☽', '⌁', '⋆', '▸', '◂', '·', '•', '「', '」', '『', '』', '⟨', '⟩', '【', '】'
    )

    /**
     * Strips zero-width formatting characters, soft hyphens, and Unicode BiDi override/isolate controls
     * so presets cannot contain invisible tricks or deceptive directional spoofing.
     */
    fun stripUnsafeControls(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val cp = Character.codePointAt(input, i)
            val charCount = Character.charCount(cp)
            val isUnsafe = cp in 0x200B..0x200F || // ZWSP, ZWNJ, ZWJ, LRM, RLM
                cp in 0x202A..0x202E || // BiDi embeddings & overrides
                cp in 0x2060..0x2069 || // Word joiner, invisible ops, BiDi isolates
                cp == 0xFEFF || // BOM / ZWNBSP
                cp == 0x00AD || // Soft hyphen
                (cp < 0x20 && cp != 0x09 && cp != 0x0A)
            if (!isUnsafe) {
                sb.appendCodePoint(cp)
            }
            i += charCount
        }
        return sb.toString()
    }

    /**
     * Truncates [input] so its UTF-16 length is at most [maxUtf16Length] without ever splitting
     * a UTF-16 surrogate pair or grapheme cluster (combining marks, emoji sequences, mathematical Unicode).
     */
    fun truncateSafely(input: String, maxUtf16Length: Int): String {
        if (maxUtf16Length <= 0 || input.isEmpty()) return ""
        if (input.length <= maxUtf16Length) return input
        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(input)
        var lastSafeEnd = 0
        var boundary = iterator.next()
        while (boundary != BreakIterator.DONE && boundary <= maxUtf16Length) {
            lastSafeEnd = boundary
            boundary = iterator.next()
        }
        if (lastSafeEnd == 0) {
            // Fallback guard against single giant grapheme while still never splitting surrogate pair
            var end = maxUtf16Length.coerceAtMost(input.length)
            if (end > 0 && Character.isHighSurrogate(input[end - 1])) {
                end -= 1
            }
            return input.substring(0, end)
        }
        return input.substring(0, lastSafeEnd).trimEnd()
    }

    private val gothicStarCodePoint: Int = "𖤐".codePointAt(0)

    /**
     * Converts stylized mathematical alphanumeric Unicode characters, fullwidth ASCII, small caps,
     * and outer decorative framing back into a clean plain-text fallback for incompatible fonts.
     */
    fun toPlainFallback(input: String): String {
        val cleaned = stripUnsafeControls(input)
        if (cleaned.isEmpty()) return ""
        val sb = StringBuilder(cleaned.length)
        var i = 0
        while (i < cleaned.length) {
            val cp = Character.codePointAt(cleaned, i)
            val mapped = mapMathOrFullwidthToAscii(cp)
            if (mapped != null) {
                sb.append(mapped)
            } else if (Character.charCount(cp) == 1) {
                val ch = cp.toChar()
                sb.append(reverseSmallCaps[ch] ?: ch)
            } else if (cp != gothicStarCodePoint) {
                sb.appendCodePoint(cp)
            }
            i += Character.charCount(cp)
        }
        return sb.toString()
            .trim { it.isWhitespace() || it in decorativeTrimChars }
            .replace(Regex("""\s{2,}"""), " ")
    }

    /**
     * Applies [level] decoration using [style] to an [ActivityModel] while strictly enforcing [DiscordLimits].
     */
    fun decorateActivity(
        activity: ActivityModel,
        level: DecorationLevel,
        style: AestheticDecorationStyle
    ): ActivityModel {
        val safeName = stripUnsafeControls(activity.name).trim()
        val safeDetails = stripUnsafeControls(activity.details).trim()
        val safeState = stripUnsafeControls(activity.state).trim()
        val safeLargeText = stripUnsafeControls(activity.largeText).trim()
        val safeSmallText = stripUnsafeControls(activity.smallText).trim()

        if (level == DecorationLevel.CLEAN || style == AestheticDecorationStyle.NONE) {
            return activity.copy(
                name = truncateSafely(safeName, DiscordLimits.NAME_MAX),
                details = truncateSafely(safeDetails, DiscordLimits.DETAILS_MAX),
                state = truncateSafely(safeState, DiscordLimits.STATE_MAX),
                largeText = truncateSafely(safeLargeText, DiscordLimits.ASSET_TEXT_MAX),
                smallText = truncateSafely(safeSmallText, DiscordLimits.ASSET_TEXT_MAX)
            )
        }

        val decoratedName = when (level) {
            DecorationLevel.CLEAN -> safeName
            DecorationLevel.MEDIUM -> frameText(safeName, style.frameLeft, style.frameRight, DiscordLimits.NAME_MAX)
            DecorationLevel.EXPRESSIVE -> {
                val styled = if (style.expressiveFont != null && safeName.all { it.code < 0x3000 }) {
                    StyleHelper.transform(safeName, style.expressiveFont)
                } else {
                    safeName
                }
                val framed = if (style.leftSymbol.isNotEmpty() && style.frameLeft.isNotEmpty()) {
                    "${style.frameLeft}$styled${style.frameRight}"
                } else {
                    frameText(styled, "${style.leftSymbol} ", " ${style.rightSymbol}", DiscordLimits.NAME_MAX)
                }
                truncateSafely(framed, DiscordLimits.NAME_MAX)
            }
        }

        val decoratedDetails = if (safeDetails.isEmpty()) "" else when (level) {
            DecorationLevel.CLEAN -> safeDetails
            DecorationLevel.MEDIUM -> truncateSafely(safeDetails, DiscordLimits.DETAILS_MAX)
            DecorationLevel.EXPRESSIVE -> {
                val decorated = if (style.leftSymbol.isNotEmpty()) {
                    "${style.leftSymbol} $safeDetails ${style.rightSymbol}"
                } else {
                    safeDetails
                }
                truncateSafely(decorated, DiscordLimits.DETAILS_MAX)
            }
        }

        val decoratedState = if (safeState.isEmpty()) "" else when (level) {
            DecorationLevel.CLEAN -> safeState
            DecorationLevel.MEDIUM -> {
                val decorated = if (style.leftSymbol.isNotEmpty()) "${style.leftSymbol} $safeState" else safeState
                truncateSafely(decorated, DiscordLimits.STATE_MAX)
            }
            DecorationLevel.EXPRESSIVE -> {
                val styled = if (style.expressiveFont != null && safeState.all { it.code < 0x3000 }) {
                    StyleHelper.transform(safeState, style.expressiveFont)
                } else {
                    safeState
                }
                truncateSafely(styled, DiscordLimits.STATE_MAX)
            }
        }

        return activity.copy(
            name = truncateSafely(decoratedName, DiscordLimits.NAME_MAX),
            details = truncateSafely(decoratedDetails, DiscordLimits.DETAILS_MAX),
            state = truncateSafely(decoratedState, DiscordLimits.STATE_MAX),
            largeText = truncateSafely(safeLargeText, DiscordLimits.ASSET_TEXT_MAX),
            smallText = truncateSafely(safeSmallText, DiscordLimits.ASSET_TEXT_MAX)
        )
    }

    private fun frameText(raw: String, left: String, right: String, maxLen: Int): String {
        if (raw.isEmpty()) return ""
        if (left.isEmpty() && right.isEmpty()) return truncateSafely(raw, maxLen)
        val combined = "$left$raw$right"
        if (combined.length <= maxLen) return combined
        val budget = (maxLen - left.length - right.length).coerceAtLeast(1)
        return "$left${truncateSafely(raw, budget)}$right"
    }

    private fun mapMathOrFullwidthToAscii(cp: Int): Char? = when (cp) {
        in 0x1D5D4..0x1D5ED -> ('A'.code + (cp - 0x1D5D4)).toChar() // Sans-Serif Bold Upper
        in 0x1D5EE..0x1D607 -> ('a'.code + (cp - 0x1D5EE)).toChar() // Sans-Serif Bold Lower
        in 0x1D7EC..0x1D7F5 -> ('0'.code + (cp - 0x1D7EC)).toChar() // Sans-Serif Bold Digits
        in 0x1D608..0x1D621 -> ('A'.code + (cp - 0x1D608)).toChar() // Sans-Serif Italic Upper
        in 0x1D622..0x1D63B -> ('a'.code + (cp - 0x1D622)).toChar() // Sans-Serif Italic Lower
        in 0x1D670..0x1D689 -> ('A'.code + (cp - 0x1D670)).toChar() // Monospace Upper
        in 0x1D68A..0x1D6A3 -> ('a'.code + (cp - 0x1D68A)).toChar() // Monospace Lower
        in 0x1D7F6..0x1D7FF -> ('0'.code + (cp - 0x1D7F6)).toChar() // Monospace Digits
        in 0x1D538..0x1D551 -> ('A'.code + (cp - 0x1D538)).toChar() // Double-Struck Upper
        in 0x1D552..0x1D56B -> ('a'.code + (cp - 0x1D552)).toChar() // Double-Struck Lower
        in 0x1D7D8..0x1D7E1 -> ('0'.code + (cp - 0x1D7D8)).toChar() // Double-Struck Digits
        0x2102 -> 'C'; 0x210D -> 'H'; 0x2115 -> 'N'; 0x2119 -> 'P'; 0x211A -> 'Q'; 0x211D -> 'R'; 0x2124 -> 'Z'
        0x3000 -> ' '
        in 0xFF01..0xFF5E -> (cp - 0xFEE0).toChar() // Fullwidth ASCII
        else -> null
    }
}
