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
        fun fromKey(key: String): DecorationLevel = when (key.trim().uppercase(Locale.ROOT)) {
            "STYLED", "MEDIUM" -> MEDIUM
            "MAXIMALIST", "EXPRESSIVE" -> EXPRESSIVE
            else -> CLEAN
        }
    }
}

enum class AestheticDecorationStyle(
    val leftSymbol: String,
    val rightSymbol: String,
    val frameLeft: String,
    val frameRight: String,
    val separator: String,
    val expressiveFont: UnicodeFontStyle?,
    val displayLabel: String
) {
    NONE("", "", "", "", " · ", null, "Plain"),
    GOTHIC("†", "†", "† ", " †", " 𖤐 ", UnicodeFontStyle.FRAKTUR_BOLD, "Gothic †"),
    Y2K("⋆", "⋆", "✧ ", " ✧", " ✦ ", UnicodeFontStyle.SMALL_CAPS, "Y2K ✧"),
    CYBER("⌁", "⌁", "⟨ ", " ⟩", " // ", UnicodeFontStyle.MONOSPACE, "Cyber ⌁"),
    ANIME("✦", "✦", "「", "」", " ✧ ", UnicodeFontStyle.SERIF_BOLD, "Anime 「」"),
    SOFT("♡", "♡", "☾ ", " ☽", " ⋆ ", UnicodeFontStyle.SCRIPT, "Soft ☾"),
    GAMING("▸", "◂", "【", "】", " · ", UnicodeFontStyle.BOLD, "Gaming 【】"),
    MINIMAL("·", "·", "⟨ ", " ⟩", " · ", UnicodeFontStyle.BOLD, "Minimal ·"),
    DARK_ACADEMIA("❦", "❦", "† ", " †", " · ", UnicodeFontStyle.SERIF_ITALIC, "Academia ❦"),
    COQUETTE("୨୧", "୨୧", "୨୧ ", " ୨୧", " ♡ ", UnicodeFontStyle.BOLD_ITALIC, "Coquette ୨୧"),
    ROYAL_ORNATE("༒", "༒", "꧁ ", " ꧂", " ⛧ ", UnicodeFontStyle.FRAKTUR, "Ornate ꧁꧂"),
    RETRO_PIXEL("▸", "◂", "『", "』", " // ", UnicodeFontStyle.MONOSPACE, "Retro 『』"),
    LOFI_NIGHT("☾", "⋆", "☾ ", " ☽", " · ", UnicodeFontStyle.SMALL_CAPS, "Lo-Fi ☾")
}

/**
 * Tasteful Unicode decoration, variation, sanitization, and surrogate/grapheme-safe truncation engine.
 *
 * Guarantees:
 * - Never injects or retains zero-width characters, invisible fillers, Unicode tag chars, or BiDi controls.
 * - Never splits UTF-16 surrogate pairs (e.g. mathematical alphanumeric symbols or emoji) or grapheme clusters.
 * - Never silently trims meaningful user text merely to make decorative framing or surrogate fonts fit.
 * - Always respects [DiscordLimits] across decorated fields and provides a deterministic plain-text fallback.
 */
object UnicodeDecorationEngine {

    val curatedSymbols: List<String> = listOf(
        "†", "𖤐", "✦", "✧", "♡", "☾", "⌁", "⋆",
        "༒", "⛧", "୨୧", "꧁꧂", "❦", "「」", "『』", "⟨⟩", "【】"
    )

    private val reverseSmallCaps: Map<Char, Char> = mapOf(
        'ᴀ' to 'a', 'ʙ' to 'b', 'ᴄ' to 'c', 'ᴅ' to 'd', 'ᴇ' to 'e', 'ғ' to 'f', 'ɢ' to 'g', 'ʜ' to 'h',
        'ɪ' to 'i', 'ᴊ' to 'j', 'ᴋ' to 'k', 'ʟ' to 'l', 'ᴍ' to 'm', 'ɴ' to 'n', 'ᴏ' to 'o', 'ᴘ' to 'p',
        'ǫ' to 'q', 'ʀ' to 'r', 'ᴛ' to 't', 'ᴜ' to 'u', 'ᴠ' to 'v', 'ᴡ' to 'w', 'ʏ' to 'y', 'ᴢ' to 'z'
    )

    private val decorativeTrimChars: Set<Char> = setOf(
        '†', '✦', '✧', '♡', '☾', '☽', '⌁', '⋆', '▸', '◂', '·', '•',
        '「', '」', '『', '』', '⟨', '⟩', '【', '】', '〖', '〗', '《', '》', '〔', '〕', '⌜', '⌝', '»', '«',
        '༒', '⛧', '୨', '୧', '꧁', '꧂', '❦', '⟡', '‧', '₊', '˚'
    )

    /**
     * Strips zero-width formatting characters, invisible joiners/fillers, Unicode tag characters,
     * soft hyphens, and BiDi override/isolate controls so presets cannot contain invisible tricks
     * or deceptive directional spoofing.
     */
    fun stripUnsafeControls(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val cp = Character.codePointAt(input, i)
            val charCount = Character.charCount(cp)
            val isUnsafe = cp == 0x00AD || // Soft hyphen
                cp == 0x034F || // Combining Grapheme Joiner
                cp == 0x061C || // Arabic Letter Mark
                cp == 0x180E || // Mongolian Vowel Separator
                cp in 0x200B..0x200F || // ZWSP, ZWNJ, ZWJ, LRM, RLM
                cp in 0x202A..0x202E || // BiDi embeddings & overrides
                cp in 0x2060..0x206F || // Word joiner, invisible ops, BiDi isolates, deprecated format chars
                cp == 0xFEFF || // BOM / ZWNBSP
                cp in 0xE0000..0xE007F || // Unicode Tag characters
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
     * Returns a plain-text fallback copy of [activity] suitable for devices/fonts that show tofu boxes.
     */
    fun toPlainActivity(activity: ActivityModel): ActivityModel = activity.copy(
        name = truncateSafely(toPlainFallback(activity.name), DiscordLimits.NAME_MAX),
        details = truncateSafely(toPlainFallback(activity.details), DiscordLimits.DETAILS_MAX),
        state = truncateSafely(toPlainFallback(activity.state), DiscordLimits.STATE_MAX),
        largeText = truncateSafely(toPlainFallback(activity.largeText), DiscordLimits.ASSET_TEXT_MAX),
        smallText = truncateSafely(toPlainFallback(activity.smallText), DiscordLimits.ASSET_TEXT_MAX)
    )

    /**
     * Applies [level] decoration using [style] to an [ActivityModel] while strictly enforcing
     * [DiscordLimits] and NEVER removing meaningful user text solely to make ornaments fit.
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

        // Plain base text strips baked-in template ornaments/fonts so CLEAN is truly minimal
        // and MEDIUM / EXPRESSIVE build cleanly without doubling up existing symbols.
        val plainName = toPlainFallback(safeName).ifBlank { safeName }
        val plainDetails = toPlainFallback(safeDetails).ifBlank { safeDetails }
        val plainState = toPlainFallback(safeState).ifBlank { safeState }

        if (level == DecorationLevel.CLEAN) {
            return activity.copy(
                name = truncateSafely(plainName, DiscordLimits.NAME_MAX),
                details = truncateSafely(plainDetails, DiscordLimits.DETAILS_MAX),
                state = truncateSafely(plainState, DiscordLimits.STATE_MAX),
                largeText = truncateSafely(safeLargeText, DiscordLimits.ASSET_TEXT_MAX),
                smallText = truncateSafely(safeSmallText, DiscordLimits.ASSET_TEXT_MAX)
            )
        }

        if (style == AestheticDecorationStyle.NONE) {
            return activity.copy(
                name = truncateSafely(safeName, DiscordLimits.NAME_MAX),
                details = truncateSafely(safeDetails, DiscordLimits.DETAILS_MAX),
                state = truncateSafely(safeState, DiscordLimits.STATE_MAX),
                largeText = truncateSafely(safeLargeText, DiscordLimits.ASSET_TEXT_MAX),
                smallText = truncateSafely(safeSmallText, DiscordLimits.ASSET_TEXT_MAX)
            )
        }

        val decoratedName = when (level) {
            DecorationLevel.CLEAN -> truncateSafely(plainName, DiscordLimits.NAME_MAX)
            DecorationLevel.MEDIUM -> framePreservingText(plainName, style.frameLeft, style.frameRight, DiscordLimits.NAME_MAX)
            DecorationLevel.EXPRESSIVE -> {
                val baseName = truncateSafely(plainName, DiscordLimits.NAME_MAX)
                val styled = if (style.expressiveFont != null) {
                    StyleHelper.transform(baseName, style.expressiveFont)
                } else {
                    baseName
                }
                val accentGlyph = style.separator.trim().takeIf { it.isNotEmpty() && it != "//" && it != "·" }
                val outerLeft = when {
                    style.leftSymbol.isNotEmpty() && style.frameLeft.isNotEmpty() && !style.frameLeft.startsWith(style.leftSymbol) ->
                        "${style.leftSymbol} ${style.frameLeft}"
                    accentGlyph != null && style.frameLeft.isNotEmpty() && !style.frameLeft.startsWith(accentGlyph) ->
                        "$accentGlyph ${style.frameLeft}"
                    style.frameLeft.isNotEmpty() -> "✦ ${style.frameLeft}"
                    style.leftSymbol.isNotEmpty() -> "${style.leftSymbol} "
                    else -> ""
                }
                val outerRight = when {
                    style.rightSymbol.isNotEmpty() && style.frameRight.isNotEmpty() && !style.frameRight.endsWith(style.rightSymbol) ->
                        "${style.frameRight} ${style.rightSymbol}"
                    accentGlyph != null && style.frameRight.isNotEmpty() && !style.frameRight.endsWith(accentGlyph) ->
                        "${style.frameRight} $accentGlyph"
                    style.frameRight.isNotEmpty() -> "${style.frameRight} ✦"
                    style.rightSymbol.isNotEmpty() -> " ${style.rightSymbol}"
                    else -> ""
                }
                val fullCandidate = "$outerLeft$styled$outerRight"
                val midCandidate = "${style.frameLeft}$styled${style.frameRight}"
                when {
                    fullCandidate.length <= DiscordLimits.NAME_MAX -> fullCandidate
                    midCandidate.length <= DiscordLimits.NAME_MAX -> midCandidate
                    styled.length <= DiscordLimits.NAME_MAX -> styled
                    else -> framePreservingText(baseName, style.frameLeft, style.frameRight, DiscordLimits.NAME_MAX)
                }
            }
        }

        val decoratedDetails = if (plainDetails.isEmpty()) "" else when (level) {
            DecorationLevel.CLEAN -> truncateSafely(plainDetails, DiscordLimits.DETAILS_MAX)
            DecorationLevel.MEDIUM -> truncateSafely(plainDetails, DiscordLimits.DETAILS_MAX)
            DecorationLevel.EXPRESSIVE -> {
                val baseDetails = truncateSafely(plainDetails, DiscordLimits.DETAILS_MAX)
                if (style.leftSymbol.isNotEmpty()) {
                    framePreservingText(baseDetails, "${style.leftSymbol} ", " ${style.rightSymbol}", DiscordLimits.DETAILS_MAX)
                } else {
                    baseDetails
                }
            }
        }

        val decoratedState = if (plainState.isEmpty()) "" else when (level) {
            DecorationLevel.CLEAN -> truncateSafely(plainState, DiscordLimits.STATE_MAX)
            DecorationLevel.MEDIUM -> {
                val baseState = truncateSafely(plainState, DiscordLimits.STATE_MAX)
                if (style.leftSymbol.isNotEmpty()) {
                    framePreservingText(baseState, "${style.leftSymbol} ", "", DiscordLimits.STATE_MAX)
                } else {
                    baseState
                }
            }
            DecorationLevel.EXPRESSIVE -> {
                val baseState = truncateSafely(plainState, DiscordLimits.STATE_MAX)
                val styled = if (style.expressiveFont != null) {
                    StyleHelper.transform(baseState, style.expressiveFont)
                } else {
                    baseState
                }
                val framed = if (style.leftSymbol.isNotEmpty()) {
                    "${style.leftSymbol} $styled ${style.rightSymbol}"
                } else {
                    styled
                }
                when {
                    framed.length <= DiscordLimits.STATE_MAX -> framed
                    styled.length <= DiscordLimits.STATE_MAX -> styled
                    else -> baseState
                }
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

    /**
     * Frames [raw] with [left] and [right] only when doing so fits within [maxLen] without
     * cutting off any part of [raw]. If [raw] itself exceeds [maxLen], returns a safe truncation
     * of [raw] without spending character budget on ornaments.
     */
    private fun framePreservingText(raw: String, left: String, right: String, maxLen: Int): String {
        if (raw.isEmpty()) return ""
        if (raw.length > maxLen) return truncateSafely(raw, maxLen)
        if (left.isEmpty() && right.isEmpty()) return raw
        val combined = "$left$raw$right"
        return if (combined.length <= maxLen) combined else raw
    }

    private fun mapMathOrFullwidthToAscii(cp: Int): Char? = when (cp) {
        in 0x1D400..0x1D419 -> ('A'.code + (cp - 0x1D400)).toChar() // Serif Bold Upper
        in 0x1D41A..0x1D433 -> ('a'.code + (cp - 0x1D41A)).toChar() // Serif Bold Lower
        in 0x1D7CE..0x1D7D7 -> ('0'.code + (cp - 0x1D7CE)).toChar() // Serif Bold Digits
        in 0x1D434..0x1D44D -> ('A'.code + (cp - 0x1D434)).toChar() // Serif Italic Upper
        in 0x1D44E..0x1D467 -> ('a'.code + (cp - 0x1D44E)).toChar() // Serif Italic Lower
        0x210E -> 'h' // Serif Italic h (Planck constant)
        in 0x1D4D0..0x1D4E9 -> ('A'.code + (cp - 0x1D4D0)).toChar() // Bold Script Upper
        in 0x1D4EA..0x1D503 -> ('a'.code + (cp - 0x1D4EA)).toChar() // Bold Script Lower
        in 0x1D504..0x1D51D -> ('A'.code + (cp - 0x1D504)).toChar() // Fraktur Upper
        in 0x1D51E..0x1D537 -> ('a'.code + (cp - 0x1D51E)).toChar() // Fraktur Lower
        0x212D -> 'C'; 0x210C -> 'H'; 0x2111 -> 'I'; 0x211C -> 'R'; 0x2128 -> 'Z'
        in 0x1D56C..0x1D585 -> ('A'.code + (cp - 0x1D56C)).toChar() // Bold Fraktur Upper
        in 0x1D586..0x1D59F -> ('a'.code + (cp - 0x1D586)).toChar() // Bold Fraktur Lower
        in 0x1D5D4..0x1D5ED -> ('A'.code + (cp - 0x1D5D4)).toChar() // Sans-Serif Bold Upper
        in 0x1D5EE..0x1D607 -> ('a'.code + (cp - 0x1D5EE)).toChar() // Sans-Serif Bold Lower
        in 0x1D7EC..0x1D7F5 -> ('0'.code + (cp - 0x1D7EC)).toChar() // Sans-Serif Bold Digits
        in 0x1D608..0x1D621 -> ('A'.code + (cp - 0x1D608)).toChar() // Sans-Serif Italic Upper
        in 0x1D622..0x1D63B -> ('a'.code + (cp - 0x1D622)).toChar() // Sans-Serif Italic Lower
        in 0x1D63C..0x1D655 -> ('A'.code + (cp - 0x1D63C)).toChar() // Sans-Serif Bold Italic Upper
        in 0x1D656..0x1D66F -> ('a'.code + (cp - 0x1D656)).toChar() // Sans-Serif Bold Italic Lower
        in 0x1D670..0x1D689 -> ('A'.code + (cp - 0x1D670)).toChar() // Monospace Upper
        in 0x1D68A..0x1D6A3 -> ('a'.code + (cp - 0x1D68A)).toChar() // Monospace Lower
        in 0x1D7F6..0x1D7FF -> ('0'.code + (cp - 0x1D7F6)).toChar() // Monospace Digits
        in 0x1D538..0x1D551 -> ('A'.code + (cp - 0x1D538)).toChar() // Double-Struck Upper
        in 0x1D552..0x1D56B -> ('a'.code + (cp - 0x1D552)).toChar() // Double-Struck Lower
        in 0x1D7D8..0x1D7E1 -> ('0'.code + (cp - 0x1D7D8)).toChar() // Double-Struck Digits
        0x2102 -> 'C'; 0x210D -> 'H'; 0x2115 -> 'N'; 0x2119 -> 'P'; 0x211A -> 'Q'; 0x211D -> 'R'; 0x2124 -> 'Z'
        in 0x24B6..0x24CF -> ('A'.code + (cp - 0x24B6)).toChar() // Circled Upper
        in 0x24D0..0x24E9 -> ('a'.code + (cp - 0x24D0)).toChar() // Circled Lower
        0x24EA -> '0' // Circled Zero
        in 0x2460..0x2468 -> ('1'.code + (cp - 0x2460)).toChar() // Circled 1..9
        in 0x1F130..0x1F149 -> ('A'.code + (cp - 0x1F130)).toChar() // Squared Latin A..Z
        0x3000 -> ' '
        in 0xFF01..0xFF5E -> (cp - 0xFEE0).toChar() // Fullwidth ASCII
        else -> null
    }
}
