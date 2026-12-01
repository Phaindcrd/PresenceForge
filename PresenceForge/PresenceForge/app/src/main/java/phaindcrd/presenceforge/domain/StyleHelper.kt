package phaindcrd.presenceforge.domain

enum class UnicodeFontStyle(val label: String) {
    BOLD("Bold"), ITALIC("Italic"), MONOSPACE("Monospace"),
    FULLWIDTH("Aesthetic Wide"), SMALL_CAPS("Small Caps"), DOUBLE_STRUCK("Double-Struck")
}

object StyleHelper {
    val separators = listOf("•", "│", "✦", "➤", "✧", "❖", "—", "·", "»", "⚡")
    val emojis = listOf("✦", "🎧", "💻", "☕", "🌙", "🔥", "⚡", "🎮", "📚", "🎨", "🚀", "🌧️", "✨", "🎵", "🏋️", "✈️", "📷", "🍜", "🌌", "💜")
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
                UnicodeFontStyle.MONOSPACE -> append(String(Character.toChars(shift(ch, 0x1D670, 0x1D68A, 0x1D7F6))))
                UnicodeFontStyle.DOUBLE_STRUCK -> append(String(Character.toChars(shiftDouble(ch))))
                UnicodeFontStyle.FULLWIDTH -> append(if (ch == ' ') '\u3000' else if (ch.code in 0x21..0x7E) (ch.code + 0xFEE0).toChar() else ch)
                UnicodeFontStyle.SMALL_CAPS -> append(smallCaps[ch.lowercaseChar()] ?: ch)
            }
        }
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
}
