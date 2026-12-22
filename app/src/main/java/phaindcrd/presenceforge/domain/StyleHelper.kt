package phaindcrd.presenceforge.domain

import androidx.annotation.StringRes
import phaindcrd.presenceforge.R
import java.util.Locale

enum class UnicodeFontStyle(val label: String) {
    BOLD("Bold"),
    ITALIC("Italic"),
    BOLD_ITALIC("Bold Italic"),
    MONOSPACE("Monospace"),
    FULLWIDTH("Aesthetic Wide"),
    SMALL_CAPS("Small Caps"),
    DOUBLE_STRUCK("Double-Struck"),
    FRAKTUR("Gothic Fraktur")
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
    val separators = listOf("•", "│", "—", "·", "/", "|", "»", ":", "✦", "⋆", "†", "⌁", "//")

    private val smallCaps = mapOf(
        'a' to 'ᴀ', 'b' to 'ʙ', 'c' to 'ᴄ', 'd' to 'ᴅ', 'e' to 'ᴇ', 'f' to 'ғ', 'g' to 'ɢ', 'h' to 'ʜ',
        'i' to 'ɪ', 'j' to 'ᴊ', 'k' to 'ᴋ', 'l' to 'ʟ', 'm' to 'ᴍ', 'n' to 'ɴ', 'o' to 'ᴏ', 'p' to 'ᴘ',
        'q' to 'ǫ', 'r' to 'ʀ', 's' to 's', 't' to 'ᴛ', 'u' to 'ᴜ', 'v' to 'ᴠ', 'w' to 'ᴡ', 'x' to 'x', 'y' to 'ʏ', 'z' to 'ᴢ'
    )

    fun transform(input: String, style: UnicodeFontStyle): String = buildString {
        for (ch in input) {
            when (style) {
                UnicodeFontStyle.BOLD -> append(String(Character.toChars(shift(ch, 0x1D5D4, 0x1D5EE, 0x1D7EC))))
                UnicodeFontStyle.ITALIC -> append(String(Character.toChars(shift(ch, 0x1D608, 0x1D622, null))))
                UnicodeFontStyle.BOLD_ITALIC -> append(String(Character.toChars(shift(ch, 0x1D63C, 0x1D656, 0x1D7EC))))
                UnicodeFontStyle.MONOSPACE -> append(String(Character.toChars(shift(ch, 0x1D670, 0x1D68A, 0x1D7F6))))
                UnicodeFontStyle.DOUBLE_STRUCK -> append(String(Character.toChars(shiftDouble(ch))))
                UnicodeFontStyle.FRAKTUR -> append(String(Character.toChars(shiftFraktur(ch))))
                UnicodeFontStyle.FULLWIDTH -> append(if (ch == ' ') '　' else if (ch.code in 0x21..0x7E) (ch.code + 0xFEE0).toChar() else ch)
                UnicodeFontStyle.SMALL_CAPS -> append(smallCaps[ch.lowercaseChar()] ?: ch)
            }
        }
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
            PresenceTextStyle.SMALL_CAPS -> transform(input, UnicodeFontStyle.SMALL_CAPS)
            PresenceTextStyle.UNICODE_BOLD -> transform(input, UnicodeFontStyle.BOLD)
            PresenceTextStyle.UNICODE_ITALIC -> transform(input, UnicodeFontStyle.ITALIC)
            PresenceTextStyle.UNICODE_MONOSPACE -> transform(input, UnicodeFontStyle.MONOSPACE)
            else -> input
        }
    }

    private fun toTitleCase(input: String): String {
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

    private fun shift(ch: Char, u: Int, l: Int, d: Int?): Int = when (ch) {
        in 'A'..'Z' -> u + (ch - 'A')
        in 'a'..'z' -> l + (ch - 'a')
        in '0'..'9' -> if (d != null) d + (ch - '0') else ch.code
        else -> ch.code
    }

    private fun shiftDouble(ch: Char): Int = when (ch) {
        'C' -> 0x2102; 'H' -> 0x210D; 'N' -> 0x2115; 'P' -> 0x2119; 'Q' -> 0x211A; 'R' -> 0x211D; 'Z' -> 0x2124
        else -> shift(ch, 0x1D538, 0x1D552, 0x1D7D8)
    }

    private fun shiftFraktur(ch: Char): Int = when (ch) {
        'C' -> 0x212D; 'H' -> 0x210C; 'I' -> 0x2111; 'R' -> 0x211C; 'Z' -> 0x2128
        else -> shift(ch, 0x1D504, 0x1D51E, null)
    }
}
