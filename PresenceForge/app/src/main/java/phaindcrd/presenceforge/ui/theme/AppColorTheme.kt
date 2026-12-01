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

/**
 * Cohesive Color Theme Registry.
 * Every theme defines full dark and light surface, border, container, and accent tokens —
 * never merely swapping a single accent color on a generic gray canvas.
 */
@Immutable
enum class AppColorTheme(
    val displayNameEn: String,
    val displayNameVi: String,
    val dark: ThemePaletteTokens,
    val light: ThemePaletteTokens,
    val swatchSecondary: Color
) {
    MIDNIGHT_GRAPHITE(
        displayNameEn = "Midnight Graphite",
        displayNameVi = "Than Chì Đêm",
        dark = ThemePaletteTokens(
            background = Color(0xFF0C0E12),
            surface = Color(0xFF13161C),
            cardSurface = Color(0xFF181C24),
            elevatedSurface = Color(0xFF222732),
            border = Color(0xFF2D3340),
            primary = Color(0xFF8AB4F8),
            onPrimary = Color(0xFF081A33),
            primaryContainer = Color(0xFF1E2D45),
            onPrimaryContainer = Color(0xFFE8F0FE),
            onSurface = Color(0xFFF2F4F8),
            mutedText = Color(0xFF9AA3B2),
            pillActiveBg = Color(0xFFEDF1F7),
            pillActiveFg = Color(0xFF101318)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFF3F5F9),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFE9EDF4),
            border = Color(0xFFD5DCE6),
            primary = Color(0xFF2B5EA7),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCE8FC),
            onPrimaryContainer = Color(0xFF102442),
            onSurface = Color(0xFF141820),
            mutedText = Color(0xFF566070),
            pillActiveBg = Color(0xFF1A202C),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFF4F7AC7)
    ),
    AMOLED_BLACK(
        displayNameEn = "AMOLED Black",
        displayNameVi = "Đen Tuyệt Đối (AMOLED)",
        dark = ThemePaletteTokens(
            background = Color(0xFF000000),
            surface = Color(0xFF060709),
            cardSurface = Color(0xFF0D0F13),
            elevatedSurface = Color(0xFF171A21),
            border = Color(0xFF252932),
            primary = Color(0xFFE2E6EE),
            onPrimary = Color(0xFF050608),
            primaryContainer = Color(0xFF1E222B),
            onPrimaryContainer = Color(0xFFF5F7FA),
            onSurface = Color(0xFFF7F8FA),
            mutedText = Color(0xFF949BA8),
            pillActiveBg = Color(0xFFFFFFFF),
            pillActiveFg = Color(0xFF000000)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFF6F6F7),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFECEEEF),
            border = Color(0xFFD6D8DC),
            primary = Color(0xFF181A1F),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE4E6EA),
            onPrimaryContainer = Color(0xFF121418),
            onSurface = Color(0xFF111316),
            mutedText = Color(0xFF585E69),
            pillActiveBg = Color(0xFF111316),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFF1C2029)
    ),
    OCEAN(
        displayNameEn = "Ocean Blue",
        displayNameVi = "Xanh Đại Dương",
        dark = ThemePaletteTokens(
            background = Color(0xFF07131A),
            surface = Color(0xFF0D1D26),
            cardSurface = Color(0xFF112530),
            elevatedSurface = Color(0xFF193342),
            border = Color(0xFF234254),
            primary = Color(0xFF4CC9E0),
            onPrimary = Color(0xFF031E24),
            primaryContainer = Color(0xFF143C4A),
            onPrimaryContainer = Color(0xFFD9F5FB),
            onSurface = Color(0xFFEFF8FC),
            mutedText = Color(0xFF8EB0C2),
            pillActiveBg = Color(0xFF4CC9E0),
            pillActiveFg = Color(0xFF031E24)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFF0F7FA),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFE2F0F5),
            border = Color(0xFFC5DDE6),
            primary = Color(0xFF0B728A),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD2F0F7),
            onPrimaryContainer = Color(0xFF062C36),
            onSurface = Color(0xFF0F2029),
            mutedText = Color(0xFF4B6875),
            pillActiveBg = Color(0xFF0B728A),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFF1F93AD)
    ),
    PURPLE_VIOLET(
        displayNameEn = "Purple Violet",
        displayNameVi = "Tím Violet",
        dark = ThemePaletteTokens(
            background = Color(0xFF100C1A),
            surface = Color(0xFF171226),
            cardSurface = Color(0xFF1E1830),
            elevatedSurface = Color(0xFF292240),
            border = Color(0xFF393057),
            primary = Color(0xFFB794F6),
            onPrimary = Color(0xFF1B0B3B),
            primaryContainer = Color(0xFF312257),
            onPrimaryContainer = Color(0xFFF0E7FF),
            onSurface = Color(0xFFF5F2FC),
            mutedText = Color(0xFFA79CC2),
            pillActiveBg = Color(0xFFB794F6),
            pillActiveFg = Color(0xFF1B0B3B)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFF6F3FC),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFECE6F8),
            border = Color(0xFFD7CCF0),
            primary = Color(0xFF6B42C2),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFECE2FF),
            onPrimaryContainer = Color(0xFF24114D),
            onSurface = Color(0xFF1A1429),
            mutedText = Color(0xFF5D5378),
            pillActiveBg = Color(0xFF6B42C2),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFF8C62E0)
    ),
    EMERALD(
        displayNameEn = "Emerald",
        displayNameVi = "Ngọc Lục Bảo",
        dark = ThemePaletteTokens(
            background = Color(0xFF08140F),
            surface = Color(0xFF0E1F18),
            cardSurface = Color(0xFF132920),
            elevatedSurface = Color(0xFF1B382C),
            border = Color(0xFF264C3C),
            primary = Color(0xFF4CD68A),
            onPrimary = Color(0xFF042111),
            primaryContainer = Color(0xFF163D2A),
            onPrimaryContainer = Color(0xFFD8F7E6),
            onSurface = Color(0xFFEEF9F3),
            mutedText = Color(0xFF8FB5A1),
            pillActiveBg = Color(0xFF4CD68A),
            pillActiveFg = Color(0xFF042111)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFF1F8F4),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFE3F2EA),
            border = Color(0xFFC7E2D4),
            primary = Color(0xFF147D47),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD3F4E2),
            onPrimaryContainer = Color(0xFF062E18),
            onSurface = Color(0xFF102218),
            mutedText = Color(0xFF496B59),
            pillActiveBg = Color(0xFF147D47),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFF26A662)
    ),
    SUNSET(
        displayNameEn = "Warm Sunset",
        displayNameVi = "Hoàng Hôn Ấm",
        dark = ThemePaletteTokens(
            background = Color(0xFF170F0D),
            surface = Color(0xFF211613),
            cardSurface = Color(0xFF2A1C18),
            elevatedSurface = Color(0xFF382620),
            border = Color(0xFF4A332C),
            primary = Color(0xFFFF9671),
            onPrimary = Color(0xFF330F04),
            primaryContainer = Color(0xFF4A251A),
            onPrimaryContainer = Color(0xFFFFE6DC),
            onSurface = Color(0xFFFCF4F0),
            mutedText = Color(0xFFC2A297),
            pillActiveBg = Color(0xFFFF9671),
            pillActiveFg = Color(0xFF330F04)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFFDF5F2),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFF7E8E2),
            border = Color(0xFFEAD0C6),
            primary = Color(0xFFC24A23),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE2D6),
            onPrimaryContainer = Color(0xFF3E1306),
            onSurface = Color(0xFF261713),
            mutedText = Color(0xFF73554B),
            pillActiveBg = Color(0xFFC24A23),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFFE06D46)
    ),
    DISCORD_BLURPLE(
        displayNameEn = "Discord Blurple",
        displayNameVi = "Discord Tím Xanh",
        dark = ThemePaletteTokens(
            background = Color(0xFF0E1019),
            surface = Color(0xFF151826),
            cardSurface = Color(0xFF1C2033),
            elevatedSurface = Color(0xFF262B42),
            border = Color(0xFF343B59),
            primary = Color(0xFF7B87FF),
            onPrimary = Color(0xFF0A0E33),
            primaryContainer = Color(0xFF272E61),
            onPrimaryContainer = Color(0xFFE7EAFF),
            onSurface = Color(0xFFF3F4FA),
            mutedText = Color(0xFF9CA3C2),
            pillActiveBg = Color(0xFF7B87FF),
            pillActiveFg = Color(0xFF0A0E33)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFF3F4FC),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFE7E9F8),
            border = Color(0xFFD0D4EE),
            primary = Color(0xFF4B57D4),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE2E5FF),
            onPrimaryContainer = Color(0xFF121854),
            onSurface = Color(0xFF151829),
            mutedText = Color(0xFF545B7A),
            pillActiveBg = Color(0xFF4B57D4),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFF5865F2)
    ),
    SAGE_MINT(
        displayNameEn = "Sage Mint",
        displayNameVi = "Xanh Bạc Hà",
        dark = ThemePaletteTokens(
            background = Color(0xFF0A1210),
            surface = Color(0xFF111C19),
            cardSurface = Color(0xFF172521),
            elevatedSurface = Color(0xFF20332D),
            border = Color(0xFF2D443D),
            primary = Color(0xFF66C2AC),
            onPrimary = Color(0xFF061E18),
            primaryContainer = Color(0xFF1C3B34),
            onPrimaryContainer = Color(0xFFDCF7F0),
            onSurface = Color(0xFFF0F7F5),
            mutedText = Color(0xFF93B0A8),
            pillActiveBg = Color(0xFF66C2AC),
            pillActiveFg = Color(0xFF061E18)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFF2F7F6),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFE5F0ED),
            border = Color(0xFFCADFD9),
            primary = Color(0xFF1D7864),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD6F2EB),
            onPrimaryContainer = Color(0xFF082D24),
            onSurface = Color(0xFF12211D),
            mutedText = Color(0xFF4E6B64),
            pillActiveBg = Color(0xFF1D7864),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFF3E9C87)
    ),
    ROSE(
        displayNameEn = "Rose Quartz",
        displayNameVi = "Hồng Thạch Anh",
        dark = ThemePaletteTokens(
            background = Color(0xFF160E12),
            surface = Color(0xFF20151B),
            cardSurface = Color(0xFF291B22),
            elevatedSurface = Color(0xFF38252F),
            border = Color(0xFF4C3340),
            primary = Color(0xFFF285A5),
            onPrimary = Color(0xFF330816),
            primaryContainer = Color(0xFF4A2031),
            onPrimaryContainer = Color(0xFFFFE3EC),
            onSurface = Color(0xFFFCF2F5),
            mutedText = Color(0xFFC29EAB),
            pillActiveBg = Color(0xFFF285A5),
            pillActiveFg = Color(0xFF330816)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFFCF3F6),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFF6E6EC),
            border = Color(0xFFE8CCD6),
            primary = Color(0xFFB5355D),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFDDE8),
            onPrimaryContainer = Color(0xFF3D0C1D),
            onSurface = Color(0xFF26141B),
            mutedText = Color(0xFF73505E),
            pillActiveBg = Color(0xFFB5355D),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFFD65A80)
    ),
    AMBER(
        displayNameEn = "Amber Gold",
        displayNameVi = "Hổ Phách",
        dark = ThemePaletteTokens(
            background = Color(0xFF14110A),
            surface = Color(0xFF1E1910),
            cardSurface = Color(0xFF272115),
            elevatedSurface = Color(0xFF352D1D),
            border = Color(0xFF4A3F29),
            primary = Color(0xFFF0B759),
            onPrimary = Color(0xFF2E1D02),
            primaryContainer = Color(0xFF453314),
            onPrimaryContainer = Color(0xFFFFEED2),
            onSurface = Color(0xFFFAF6EE),
            mutedText = Color(0xFFBDB19A),
            pillActiveBg = Color(0xFFF0B759),
            pillActiveFg = Color(0xFF2E1D02)
        ),
        light = ThemePaletteTokens(
            background = Color(0xFFFAF6EE),
            surface = Color(0xFFFFFFFF),
            cardSurface = Color(0xFFFFFFFF),
            elevatedSurface = Color(0xFFF3EAD8),
            border = Color(0xFFE3D5BA),
            primary = Color(0xFF9E6408),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFEBD0),
            onPrimaryContainer = Color(0xFF332002),
            onSurface = Color(0xFF241D11),
            mutedText = Color(0xFF6E614B),
            pillActiveBg = Color(0xFF9E6408),
            pillActiveFg = Color.White
        ),
        swatchSecondary = Color(0xFFD6922B)
    );

    fun palette(isDark: Boolean): ThemePaletteTokens = if (isDark) dark else light
    fun localizedName(isVietnamese: Boolean): String = if (isVietnamese) displayNameVi else displayNameEn

    companion object {
        fun fromKey(key: String): AppColorTheme = when (key) {
            "GRAPHITE", "OBSIDIAN_MONO" -> MIDNIGHT_GRAPHITE
            "MIDNIGHT_BLUE", "ARCTIC", "ARCTIC_BLUE" -> OCEAN
            "BLURPLE_SLATE" -> DISCORD_BLURPLE
            "AMETHYST", "LAVENDER", "CYBERPUNK" -> PURPLE_VIOLET
            "FOREST", "AURORA" -> EMERALD
            "CRIMSON", "ROSE_SMOKE" -> ROSE
            "AMBER_ASH" -> AMBER
            else -> entries.firstOrNull { it.name == key } ?: MIDNIGHT_GRAPHITE
        }
    }
}
