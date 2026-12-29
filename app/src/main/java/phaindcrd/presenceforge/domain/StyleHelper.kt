package phaindcrd.presenceforge.domain

import androidx.annotation.StringRes
import phaindcrd.presenceforge.R
import java.util.Locale

enum class UnicodeFontCategory {
    CLASSIC,
    EXPRESSIVE,
    SPECIAL
}

enum class UnicodeFontStyle(val label: String, val category: UnicodeFontCategory) {
    BOLD("𝗕𝗼𝗹𝗱", UnicodeFontCategory.CLASSIC),
    ITALIC("𝘐𝘵𝘢𝘭𝘪𝘤", UnicodeFontCategory.CLASSIC),
    BOLD_ITALIC("𝘽𝙤𝙡𝙙 𝙄𝙩𝙖𝙡𝙞𝙘", UnicodeFontCategory.CLASSIC),
    SERIF_BOLD("𝐒𝐞𝐫𝐢𝐟 𝐁𝐨𝐥𝐝", UnicodeFontCategory.CLASSIC),
    SERIF_ITALIC("𝑆𝑒𝑟𝑖𝑓 𝐼𝑡𝑎𝑙𝑖𝑐", UnicodeFontCategory.CLASSIC),
    SCRIPT("𝓢𝓬𝓻𝓲𝓹𝓽", UnicodeFontCategory.EXPRESSIVE),
    FRAKTUR("𝔊𝔬𝔱𝔥𝔦𝔠", UnicodeFontCategory.EXPRESSIVE),
    FRAKTUR_BOLD("𝕭𝖔𝖑𝖉 𝕲𝖔𝖙𝖍", UnicodeFontCategory.EXPRESSIVE),
    DOUBLE_STRUCK("𝔻𝕠𝕦𝕓𝕝𝕖", UnicodeFontCategory.EXPRESSIVE),
    MONOSPACE("𝙼𝚘𝚗𝚘", UnicodeFontCategory.SPECIAL),
    SMALL_CAPS("Sᴍᴀʟʟ Cᴀᴘs", UnicodeFontCategory.SPECIAL),
    FULLWIDTH("Ｗｉｄｅ", UnicodeFontCategory.SPECIAL),
    CIRCLED("Ⓒⓘⓡⓒⓛⓔ", UnicodeFontCategory.SPECIAL),
    SQUARED("🅂🅀🅄🄰🅁🄴", UnicodeFontCategory.SPECIAL)
}

/**
 * Distinct text styles for the icon-free Style studio.
 * - `isDiscordPublishable == false`: visual typography styles applied to Local Preview.
 * - `isDiscordPublishable == true`: safe text transformations that can be copied or applied to Discord fields.
 */
enum class PresenceTextStyle(
    val labelEn: String,
    val labelVi: String,
    val isDiscordPublishable: Boolean,
    @StringRes val labelRes: Int
) {
    REGULAR("Regular", "Thường", false, R.string.text_style_regular),
    LIGHT("Light", "Mảnh", false, R.string.text_style_light),
    MEDIUM("Medium", "Trung bình", false, R.string.text_style_medium),
    SEMIBOLD("Semibold", "Hơi đậm", false, R.string.text_style_semibold),
    BOLD("Bold", "Đậm", false, R.string.text_style_bold),
    ITALIC("Italic", "Nghiêng", false, R.string.text_style_italic),
    MONOSPACE("Monospace", "Đơn cách", false, R.string.text_style_monospace),
    COMPACT("Compact", "Thu gọn", false, R.string.text_style_compact),
    SPACED("Spaced Lettering", "Giãn chữ", false, R.string.text_style_spaced),
    UPPERCASE("Uppercase", "CHỮ IN HOA", true, R.string.text_style_uppercase),
    LOWERCASE("Lowercase", "chữ thường", true, R.string.text_style_lowercase),
    TITLE_CASE("Title Case", "Viết Hoa Đầu Từ", true, R.string.text_style_title_case),
    SMALL_CAPS("Small Caps", "Chữ Hoa Nhỏ", true, R.string.text_style_small_caps),
    UNICODE_BOLD("Discord Bold (Unicode)", "Đậm Discord (Unicode)", true, R.string.text_style_unicode_bold),
    UNICODE_ITALIC("Discord Italic (Unicode)", "Nghiêng Discord (Unicode)", true, R.string.text_style_unicode_italic),
    UNICODE_MONOSPACE("Discord Mono (Unicode)", "Đơn cách Discord (Unicode)", true, R.string.text_style_unicode_mono);

    fun localizedLabel(isVi: Boolean): String = if (isVi) labelVi else labelEn

    companion object {
        fun fromKey(key: String): PresenceTextStyle = entries.firstOrNull { it.name == key } ?: REGULAR
    }
}

object StyleHelper {
    val separators = listOf("·", "•", "│", "—", "✦", "⋆", "♡", "†", "//", "»", "⚡", "♪", "❀", "❖")

    private val smallCaps = mapOf(
        'a' to 'ᴀ', 'b' to 'ʙ', 'c' to 'ᴄ', 'd' to 'ᴅ', 'e' to 'ᴇ', 'f' to 'ғ', 'g' to 'ɢ', 'h' to 'ʜ',
        'i' to 'ɪ', 'j' to 'ᴊ', 'k' to 'ᴋ', 'l' to 'ʟ', 'm' to 'ᴍ', 'n' to 'ɴ', 'o' to 'ᴏ', 'p' to 'ᴘ',
        'q' to 'ǫ', 'r' to 'ʀ', 's' to 's', 't' to 'ᴛ', 'u' to 'ᴜ', 'v' to 'ᴠ', 'w' to 'ᴡ', 'x' to 'x', 'y' to 'ʏ', 'z' to 'ᴢ'
    )

    fun transform(input: String, style: UnicodeFontStyle): String = buildString(input.length * 2) {
        for (ch in input) {
            when (style) {
                UnicodeFontStyle.BOLD -> appendCodePoint(shift(ch, 0x1D5D4, 0x1D5EE, 0x1D7EC))
                UnicodeFontStyle.ITALIC -> appendCodePoint(shift(ch, 0x1D608, 0x1D622, null))
                UnicodeFontStyle.BOLD_ITALIC -> appendCodePoint(shift(ch, 0x1D63C, 0x1D656, 0x1D7EC))
                UnicodeFontStyle.SERIF_BOLD -> appendCodePoint(shift(ch, 0x1D400, 0x1D41A, 0x1D7CE))
                UnicodeFontStyle.SERIF_ITALIC -> appendCodePoint(shiftSerifItalic(ch))
                UnicodeFontStyle.SCRIPT -> appendCodePoint(shift(ch, 0x1D4D0, 0x1D4EA, null))
                UnicodeFontStyle.FRAKTUR -> appendCodePoint(shiftFraktur(ch))
                UnicodeFontStyle.FRAKTUR_BOLD -> appendCodePoint(shift(ch, 0x1D56C, 0x1D586, null))
                UnicodeFontStyle.DOUBLE_STRUCK -> appendCodePoint(shiftDouble(ch))
                UnicodeFontStyle.MONOSPACE -> appendCodePoint(shift(ch, 0x1D670, 0x1D68A, 0x1D7F6))
                UnicodeFontStyle.FULLWIDTH -> append(if (ch == ' ') '　' else if (ch.code in 0x21..0x7E) (ch.code + 0xFEE0).toChar() else ch)
                UnicodeFontStyle.SMALL_CAPS -> append(smallCaps[ch.lowercaseChar()] ?: ch)
                UnicodeFontStyle.CIRCLED -> appendCodePoint(shiftCircled(ch))
                UnicodeFontStyle.SQUARED -> appendCodePoint(shiftSquared(ch))
            }
        }
    }

    /**
     * Builds a short live preview label for a font chip using the user's current field text
     * (first word/segment containing ASCII letters, up to 10 chars), falling back to the font's built-in label.
     */
    fun previewChipLabel(sampleText: String, style: UnicodeFontStyle): String {
        val plain = UnicodeDecorationEngine.toPlainFallback(sampleText).trim()
        val token = plain.split(Regex("\\s+"))
            .firstOrNull { word -> word.any { it in 'A'..'Z' || it in 'a'..'z' } }
            ?.take(10)
            ?.trim()
            .orEmpty()
        return if (token.length >= 2) transform(token, style) else style.label
    }

    /**
     * Safely transforms user-entered text without corrupting Vietnamese diacritics, emoji, or whitespace.
     */
    fun transformText(input: String, style: PresenceTextStyle): String {
        if (input.isEmpty()) return ""
        return when (style) {
            PresenceTextStyle.UPPERCASE -> input.uppercase(Locale.getDefault())
            PresenceTextStyle.LOWERCASE -> input.lowercase(Locale.getDefault())
            PresenceTextStyle.TITLE_CASE -> toTitleCase(input)
            PresenceTextStyle.SPACED -> toSpaced(input)
            PresenceTextStyle.SMALL_CAPS -> transform(input, UnicodeFontStyle.SMALL_CAPS)
            PresenceTextStyle.UNICODE_BOLD -> transform(input, UnicodeFontStyle.BOLD)
            PresenceTextStyle.UNICODE_ITALIC -> transform(input, UnicodeFontStyle.ITALIC)
            PresenceTextStyle.UNICODE_MONOSPACE -> transform(input, UnicodeFontStyle.MONOSPACE)
            else -> input
        }
    }

    fun toTitleCase(input: String): String {
        val sb = StringBuilder(input.length)
        var capNext = true
        for (ch in input) {
            if (ch.isWhitespace() || ch == '-' || ch == '/' || ch == '(') {
                sb.append(ch)
                capNext = true
            } else if (capNext) {
                sb.append(ch.toString().uppercase(Locale.getDefault()))
                capNext = false
            } else {
                sb.append(ch.toString().lowercase(Locale.getDefault()))
            }
        }
        return sb.toString()
    }

    /**
     * Inserts single-space aesthetic letter spacing between visible code points without splitting
     * surrogate pairs or doubling existing whitespace.
     */
    fun toSpaced(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length * 2)
        var i = 0
        var prevWasSpace = true
        while (i < trimmed.length) {
            val cp = Character.codePointAt(trimmed, i)
            val count = Character.charCount(cp)
            if (Character.isWhitespace(cp)) {
                if (!prevWasSpace) {
                    sb.append("  ")
                    prevWasSpace = true
                }
            } else {
                if (!prevWasSpace) sb.append(' ')
                sb.appendCodePoint(cp)
                prevWasSpace = false
            }
            i += count
        }
        return sb.toString()
    }

    private fun shift(ch: Char, u: Int, l: Int, d: Int?): Int = when (ch) {
        in 'A'..'Z' -> u + (ch - 'A')
        in 'a'..'z' -> l + (ch - 'a')
        in '0'..'9' -> if (d != null) d + (ch - '0') else ch.code
        else -> ch.code
    }

    private fun shiftSerifItalic(ch: Char): Int = when (ch) {
        'h' -> 0x210E // Planck constant (standard Unicode serif italic 'h')
        else -> shift(ch, 0x1D434, 0x1D44E, null)
    }

    private fun shiftDouble(ch: Char): Int = when (ch) {
        'C' -> 0x2102; 'H' -> 0x210D; 'N' -> 0x2115; 'P' -> 0x2119; 'Q' -> 0x211A; 'R' -> 0x211D; 'Z' -> 0x2124
        else -> shift(ch, 0x1D538, 0x1D552, 0x1D7D8)
    }

    private fun shiftFraktur(ch: Char): Int = when (ch) {
        'C' -> 0x212D; 'H' -> 0x210C; 'I' -> 0x2111; 'R' -> 0x211C; 'Z' -> 0x2128
        else -> shift(ch, 0x1D504, 0x1D51E, null)
    }

    private fun shiftCircled(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> 0x24B6 + (ch - 'A')
        in 'a'..'z' -> 0x24D0 + (ch - 'a')
        '0' -> 0x24EA
        in '1'..'9' -> 0x2460 + (ch - '1')
        else -> ch.code
    }

    private fun shiftSquared(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> 0x1F130 + (ch - 'A')
        in 'a'..'z' -> 0x1F130 + (ch - 'a')
        else -> ch.code
    }
}
