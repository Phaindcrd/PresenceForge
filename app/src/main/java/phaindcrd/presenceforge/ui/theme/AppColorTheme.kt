package phaindcrd.presenceforge.ui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import phaindcrd.presenceforge.R

@Immutable
enum class ThemeMode {
    SYSTEM, DARK, LIGHT;

    companion object {
        fun fromKey(key: String): ThemeMode = entries.firstOrNull { it.name == key } ?: SYSTEM
    }
}

@Immutable
data class ThemePaletteTokens(
    val background: Color,
    val surface: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val border: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val onSurface: Color,
    val mutedText: Color,
    val pillActiveBg: Color,
    val pillActiveFg: Color
)

private fun darkPal(
    bg: Long, surf: Long, card: Long, elev: Long, border: Long,
    pri: Long, onPri: Long, cont: Long, onCont: Long = 0xFFF4F6FA,
    onSurf: Long = 0xFFF4F6FA, muted: Long = 0xFF9AA3B2,
    pillBg: Long = pri, pillFg: Long = onPri
) = ThemePaletteTokens(
    Color(bg), Color(surf), Color(card), Color(elev), Color(border),
    Color(pri), Color(onPri), Color(cont), Color(onCont),
    Color(onSurf), Color(muted), Color(pillBg), Color(pillFg)
)

private fun lightPal(
    bg: Long, elev: Long, border: Long,
    pri: Long, cont: Long, onCont: Long,
    onSurf: Long = 0xFF141820, muted: Long = 0xFF566070
) = ThemePaletteTokens(
    Color(bg), Color.White, Color.White, Color(elev), Color(border),
    Color(pri), Color.White, Color(cont), Color(onCont),
    Color(onSurf), Color(muted), Color(pri), Color.White
)

@Immutable
enum class AppColorTheme(
    @StringRes val nameRes: Int,
    val dark: ThemePaletteTokens,
    val light: ThemePaletteTokens,
    val swatchSecondary: Color
) {
    AMOLED_BLACK(
        R.string.theme_amoled_black,
        darkPal(0xFF000000, 0xFF060709, 0xFF0D0F13, 0xFF171A21, 0xFF252932, 0xFFE2E6EE, 0xFF050608, 0xFF1E222B, pillBg = 0xFFFFFFFF, pillFg = 0xFF000000),
        lightPal(0xFFF6F6F7, 0xFFECEEEF, 0xFFD6D8DC, 0xFF181A1F, 0xFFE4E6EA, 0xFF121418),
        Color(0xFF1C2029)
    ),
    MIDNIGHT_GRAPHITE(
        R.string.theme_midnight_graphite,
        darkPal(0xFF0C0E12, 0xFF13161C, 0xFF181C24, 0xFF222732, 0xFF2D3340, 0xFF8AB4F8, 0xFF081A33, 0xFF1E2D45, pillBg = 0xFFEDF1F7, pillFg = 0xFF101318),
        lightPal(0xFFF3F5F9, 0xFFE9EDF4, 0xFFD5DCE6, 0xFF2B5EA7, 0xFFDCE8FC, 0xFF102442),
        Color(0xFF4F7AC7)
    ),
    CYBERPUNK_NEON(
        R.string.theme_cyberpunk_neon,
        darkPal(0xFF0B0714, 0xFF120C21, 0xFF1A112E, 0xFF241840, 0xFF39265E, 0xFF3AD6E8, 0xFF041D21, 0xFF1A3A47),
        lightPal(0xFFF2F8FC, 0xFFE2F1F8, 0xFFC2DFEE, 0xFF097A8F, 0xFFD4F3FA, 0xFF062C36),
        Color(0xFFF452B0)
    ),
    VAPORWAVE(
        R.string.theme_vaporwave,
        darkPal(0xFF130B1F, 0xFF1B102B, 0xFF241638, 0xFF311F4C, 0xFF472E6B, 0xFFFF79C6, 0xFF2E081F, 0xFF4A2044),
        lightPal(0xFFFDF2FA, 0xFFF7E2F2, 0xFFE8C5E0, 0xFFB82E82, 0xFFFFDDF2, 0xFF3D0C2A),
        Color(0xFF66E0D8)
    ),
    PURPLE_VIOLET(
        R.string.theme_purple_violet,
        darkPal(0xFF100C1A, 0xFF171226, 0xFF1E1830, 0xFF292240, 0xFF393057, 0xFFB794F6, 0xFF1B0B3B, 0xFF312257),
        lightPal(0xFFF6F3FC, 0xFFECE6F8, 0xFFD7CCF0, 0xFF6B42C2, 0xFFECE2FF, 0xFF24114D),
        Color(0xFF8C62E0)
    ),
    OCEAN(
        R.string.theme_ocean_blue,
        darkPal(0xFF07131A, 0xFF0D1D26, 0xFF112530, 0xFF193342, 0xFF234254, 0xFF4CC9E0, 0xFF031E24, 0xFF143C4A),
        lightPal(0xFFF0F7FA, 0xFFE2F0F5, 0xFFC5DDE6, 0xFF0B728A, 0xFFD2F0F7, 0xFF062C36),
        Color(0xFF1F93AD)
    ),
    SAKURA_PASTEL(
        R.string.theme_sakura_pastel,
        darkPal(0xFF181116, 0xFF22181F, 0xFF2C1F28, 0xFF3A2935, 0xFF4E3847, 0xFFFFB3CE, 0xFF360D1D, 0xFF4F2638),
        lightPal(0xFFFFF5F8, 0xFFFCE8EF, 0xFFF0D0DC, 0xFFC44974, 0xFFFFE0EB, 0xFF421022),
        Color(0xFFF794B8)
    ),
    CRIMSON(
        R.string.theme_crimson,
        darkPal(0xFF14090B, 0xFF1F0E11, 0xFF291317, 0xFF381A20, 0xFF4F262E, 0xFFFF6B7A, 0xFF33060B, 0xFF4D1A22),
        lightPal(0xFFFDF2F3, 0xFFF7E2E4, 0xFFEAC7CB, 0xFFC22737, 0xFFFFDCE0, 0xFF420A10),
        Color(0xFFE04152)
    ),
    EMERALD(
        R.string.theme_emerald,
        darkPal(0xFF08140F, 0xFF0E1F18, 0xFF132920, 0xFF1B382C, 0xFF264C3C, 0xFF4CD68A, 0xFF042111, 0xFF163D2A),
        lightPal(0xFFF1F8F4, 0xFFE3F2EA, 0xFFC7E2D4, 0xFF147D47, 0xFFD3F4E2, 0xFF062E18),
        Color(0xFF26A662)
    ),
    AMBER(
        R.string.theme_amber_gold,
        darkPal(0xFF14110A, 0xFF1E1910, 0xFF272115, 0xFF352D1D, 0xFF4A3F29, 0xFFF0B759, 0xFF2E1D02, 0xFF453314),
        lightPal(0xFFFAF6EE, 0xFFF3EAD8, 0xFFE3D5BA, 0xFF9E6408, 0xFFFFEBD0, 0xFF332002),
        Color(0xFFD6922B)
    ),
    ARCTIC_ICE(
        R.string.theme_arctic_ice,
        darkPal(0xFF091119, 0xFF101C29, 0xFF162536, 0xFF1F334A, 0xFF2C4663, 0xFF8CD3FA, 0xFF052030, 0xFF1A3A52),
        lightPal(0xFFF1F7FC, 0xFFE2EEF8, 0xFFC4DCF0, 0xFF1D6FA3, 0xFFD8EEFC, 0xFF082940),
        Color(0xFF56AEE0)
    ),
    MONOCHROME(
        R.string.theme_monochrome,
        darkPal(0xFF0F1012, 0xFF17181B, 0xFF1F2126, 0xFF2A2D33, 0xFF3B3F47, 0xFFD4D8E0, 0xFF101215, 0xFF2E3138, pillBg = 0xFFE8EBF0, pillFg = 0xFF101215),
        lightPal(0xFFF5F5F6, 0xFFE9EAEC, 0xFFD2D4D8, 0xFF3B3F47, 0xFFE3E5E8, 0xFF16181C),
        Color(0xFF7B808A)
    ),
    SUNSET(
        R.string.theme_warm_sunset,
        darkPal(0xFF170F0D, 0xFF211613, 0xFF2A1C18, 0xFF382620, 0xFF4A332C, 0xFFFF9671, 0xFF330F04, 0xFF4A251A),
        lightPal(0xFFFDF5F2, 0xFFF7E8E2, 0xFFEAD0C6, 0xFFC24A23, 0xFFFFE2D6, 0xFF3E1306),
        Color(0xFFE06D46)
    ),
    FOREST(
        R.string.theme_forest,
        darkPal(0xFF0B120B, 0xFF121D12, 0xFF182618, 0xFF223522, 0xFF304A30, 0xFF8BC96E, 0xFF102408, 0xFF243D1D),
        lightPal(0xFFF3F8F2, 0xFFE5F0E3, 0xFFC9DEC6, 0xFF3E7524, 0xFFDCF2D3, 0xFF132E08),
        Color(0xFF5FA140)
    ),
    LAVENDER(
        R.string.theme_lavender,
        darkPal(0xFF110F1B, 0xFF191627, 0xFF211D33, 0xFF2D2845, 0xFF3E385E, 0xFFC4B0FF, 0xFF1D1042, 0xFF362C5E),
        lightPal(0xFFF7F5FD, 0xFFEDE9FA, 0xFFD9D1F2, 0xFF6B53C2, 0xFFEEE8FF, 0xFF221452),
        Color(0xFF9C84E8)
    ),
    RETRO_TERMINAL(
        R.string.theme_retro_terminal,
        darkPal(0xFF040A06, 0xFF08140C, 0xFF0D1E13, 0xFF142B1C, 0xFF1F422B, 0xFF39E673, 0xFF031F0C, 0xFF123820),
        lightPal(0xFFF1F9F3, 0xFFE0F2E5, 0xFFBEE0C8, 0xFF0E7A34, 0xFFD0F5DC, 0xFF052E13),
        Color(0xFF1DB954)
    ),
    SYNTHWAVE(
        R.string.theme_synthwave,
        darkPal(0xFF12091E, 0xFF1B0F2E, 0xFF25153D, 0xFF331E54, 0xFF4A2C75, 0xFFFF8C42, 0xFF2E1102, 0xFF4D243B),
        lightPal(0xFFFBF3FA, 0xFFF3E4F5, 0xFFE0C5E6, 0xFFAD4010, 0xFFFFE4D6, 0xFF3B1303),
        Color(0xFF9D4EDD)
    ),
    DISCORD_BLURPLE(
        R.string.theme_discord_blurple,
        darkPal(0xFF0E1019, 0xFF151826, 0xFF1C2033, 0xFF262B42, 0xFF343B59, 0xFF7B87FF, 0xFF0A0E33, 0xFF272E61),
        lightPal(0xFFF3F4FC, 0xFFE7E9F8, 0xFFD0D4EE, 0xFF4B57D4, 0xFFE2E5FF, 0xFF121854),
        Color(0xFF5865F2)
    ),
    SAGE_MINT(
        R.string.theme_sage_mint,
        darkPal(0xFF0A1210, 0xFF111C19, 0xFF172521, 0xFF20332D, 0xFF2D443D, 0xFF66C2AC, 0xFF061E18, 0xFF1C3B34),
        lightPal(0xFFF2F7F6, 0xFFE5F0ED, 0xFFCADFD9, 0xFF1D7864, 0xFFD6F2EB, 0xFF082D24),
        Color(0xFF3E9C87)
    ),
    ROSE(
        R.string.theme_rose_quartz,
        darkPal(0xFF160E12, 0xFF20151B, 0xFF291B22, 0xFF38252F, 0xFF4C3340, 0xFFF285A5, 0xFF330816, 0xFF4A2031),
        lightPal(0xFFFCF3F6, 0xFFF6E6EC, 0xFFE8CCD6, 0xFFB5355D, 0xFFFFDDE8, 0xFF3D0C1D),
        Color(0xFFD65A80)
    );

    fun palette(isDark: Boolean): ThemePaletteTokens = if (isDark) dark else light

    companion object {
        fun fromKey(key: String): AppColorTheme = when (key) {
            "GRAPHITE" -> MIDNIGHT_GRAPHITE
            "OBSIDIAN_MONO" -> MONOCHROME
            "MIDNIGHT_BLUE" -> OCEAN
            "ARCTIC", "ARCTIC_BLUE" -> ARCTIC_ICE
            "BLURPLE_SLATE" -> DISCORD_BLURPLE
            "AMETHYST" -> PURPLE_VIOLET
            "CYBERPUNK" -> CYBERPUNK_NEON
            "AURORA" -> EMERALD
            "ROSE_SMOKE" -> ROSE
            "AMBER_ASH" -> AMBER
            else -> entries.firstOrNull { it.name == key } ?: AMOLED_BLACK
        }
    }
}
