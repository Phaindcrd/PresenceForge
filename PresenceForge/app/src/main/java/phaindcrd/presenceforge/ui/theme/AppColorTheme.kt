package phaindcrd.presenceforge.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
enum class ThemeMode {
    SYSTEM, DARK, LIGHT;

    companion object {
        fun fromKey(key: String): ThemeMode = entries.firstOrNull { it.name == key } ?: SYSTEM
    }
}

/**
 * Unified Color Theme Registry (16 distinct, curated palettes).
 * Each palette defines balanced Dark and Light accents while keeping neutral readable surfaces.
 */
@Immutable
enum class AppColorTheme(
    val displayNameEn: String,
    val displayNameVi: String,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightContainer: Color,
    val swatchSecondary: Color
) {
    DISCORD_BLURPLE("Discord Blurple", "Discord Tím Xanh", Color(0xFF7B86FF), Color(0xFF0A0D2B), Color(0xFF252A54), Color(0xFF4E5AD8), Color.White, Color(0xFFE3E6FF), Color(0xFF5865F2)),
    SAGE_MINT("Sage Mint", "Xanh Bạc Hà", Color(0xFF66BFA9), Color(0xFF051A15), Color(0xFF1D3630), Color(0xFF1E7B67), Color.White, Color(0xFFD6F3EC), Color(0xFF3E9C87)),
    MIDNIGHT_BLUE("Midnight Blue", "Xanh Đêm", Color(0xFF6DA4FF), Color(0xFF061630), Color(0xFF1C2D4A), Color(0xFF2359B5), Color.White, Color(0xFFDCE8FF), Color(0xFF3D74D6)),
    OCEAN("Ocean", "Đại Dương", Color(0xFF4EC5DB), Color(0xFF041C21), Color(0xFF16343B), Color(0xFF0C7B93), Color.White, Color(0xFFD3F2F8), Color(0xFF269EB8)),
    EMERALD("Emerald", "Ngọc Lục Bảo", Color(0xFF4CD68A), Color(0xFF041F10), Color(0xFF183625), Color(0xFF13864B), Color.White, Color(0xFFD4F5E3), Color(0xFF2BB66C)),
    FOREST("Forest", "Rừng Xanh", Color(0xFF8BC36A), Color(0xFF101E08), Color(0xFF24341B), Color(0xFF477A29), Color.White, Color(0xFFE2F2D6), Color(0xFF659E45)),
    AURORA("Aurora", "Cực Quang", Color(0xFF5CE1C6), Color(0xFF04201A), Color(0xFF1C2E3A), Color(0xFF14857A), Color.White, Color(0xFFD4F5F0), Color(0xFF8B6BFF)),
    SUNSET("Sunset", "Hoàng Hôn", Color(0xFFFF8F6B), Color(0xFF2B0E05), Color(0xFF3F241C), Color(0xFFC94B24), Color.White, Color(0xFFFFE2D8), Color(0xFFE86A42)),
    ROSE("Rose", "Hoa Hồng", Color(0xFFF07B9B), Color(0xFF2B0813), Color(0xFF3D1F29), Color(0xFFB9375E), Color.White, Color(0xFFFFDCE6), Color(0xFFD9597D)),
    CRIMSON("Crimson", "Đỏ Thẫm", Color(0xFFFF6B73), Color(0xFF2B0608), Color(0xFF3F1D20), Color(0xFFC22B35), Color.White, Color(0xFFFFDBDD), Color(0xFFE04852)),
    LAVENDER("Lavender", "Oải Hương", Color(0xFFB59CFF), Color(0xFF180C38), Color(0xFF2E244D), Color(0xFF6A4BC4), Color.White, Color(0xFFEBE4FF), Color(0xFF8E72E3)),
    AMETHYST("Amethyst", "Thạch Anh Tím", Color(0xFFD28CFF), Color(0xFF230833), Color(0xFF361F45), Color(0xFF8839B8), Color.White, Color(0xFFF3E0FF), Color(0xFFAC5EE0)),
    CYBERPUNK("Cyberpunk", "Cyberpunk", Color(0xFFF462B8), Color(0xFF26051A), Color(0xFF3A1B32), Color(0xFFB8257E), Color.White, Color(0xFFFFDCF1), Color(0xFF3AD6E8)),
    AMBER("Amber", "Hổ Phách", Color(0xFFF0B454), Color(0xFF261702), Color(0xFF3B2D17), Color(0xFFA86A08), Color.White, Color(0xFFFFEBD0), Color(0xFFD6922B)),
    ARCTIC("Arctic", "Bắc Cực", Color(0xFF7CC0E8), Color(0xFF071A26), Color(0xFF1D313E), Color(0xFF28719C), Color.White, Color(0xFFDCEFF9), Color(0xFF539EC9)),
    GRAPHITE("Graphite Mono", "Than Chì Tối Giản", Color(0xFFD4D8E0), Color(0xFF111317), Color(0xFF292C33), Color(0xFF3A3F4A), Color.White, Color(0xFFE4E7ED), Color(0xFF7E8594));

    fun localizedName(isVietnamese: Boolean): String = if (isVietnamese) displayNameVi else displayNameEn

    companion object {
        fun fromKey(key: String): AppColorTheme = when (key) {
            "OBSIDIAN_MONO" -> GRAPHITE
            "BLURPLE_SLATE" -> DISCORD_BLURPLE
            "ARCTIC_BLUE" -> ARCTIC
            "AMBER_ASH" -> AMBER
            "ROSE_SMOKE" -> ROSE
            else -> entries.firstOrNull { it.name == key } ?: SAGE_MINT
        }
    }
}
