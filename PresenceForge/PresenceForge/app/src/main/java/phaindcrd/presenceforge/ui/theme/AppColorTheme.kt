package phaindcrd.presenceforge.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
enum class AppColorTheme(val label: String, val accent: Color, val accentSoft: Color, val onAccent: Color) {
    SAGE_MINT("Sage Mint", Color(0xFF66B2A0), Color(0xFF233834), Color(0xFF071310)),
    OBSIDIAN_MONO("Obsidian Grey", Color(0xFFD4D7DD), Color(0xFF2A2D33), Color(0xFF0E1013)),
    BLURPLE_SLATE("Blurple Slate", Color(0xFF6C78F6), Color(0xFF242844), Color.White),
    ARCTIC_BLUE("Arctic Blue", Color(0xFF5FA8D3), Color(0xFF1F313D), Color(0xFF07131A)),
    AMBER_ASH("Amber Ash", Color(0xFFE0A958), Color(0xFF362B1B), Color(0xFF171005)),
    ROSE_SMOKE("Rose Smoke", Color(0xFFD97288), Color(0xFF382028), Color(0xFF18080D));

    companion object { fun fromKey(key: String): AppColorTheme = entries.firstOrNull { it.name == key } ?: SAGE_MINT }
}
