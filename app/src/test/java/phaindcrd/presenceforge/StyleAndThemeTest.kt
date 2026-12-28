package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.domain.PresenceTextStyle
import phaindcrd.presenceforge.domain.StyleHelper
import phaindcrd.presenceforge.domain.UnicodeDecorationEngine
import phaindcrd.presenceforge.domain.UnicodeFontStyle
import phaindcrd.presenceforge.ui.components.ImageSourceClassifier
import phaindcrd.presenceforge.ui.components.ImageSourceKind
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.AppFontFamily

class StyleAndThemeTest {

    @Test
    fun colorThemeMigratesLegacyKeysSafely() {
        assertEquals(AppColorTheme.MIDNIGHT_GRAPHITE, AppColorTheme.fromKey("GRAPHITE"))
        assertEquals(AppColorTheme.MONOCHROME, AppColorTheme.fromKey("OBSIDIAN_MONO"))
        assertEquals(AppColorTheme.CYBERPUNK_NEON, AppColorTheme.fromKey("CYBERPUNK"))
        assertEquals(AppColorTheme.ARCTIC_ICE, AppColorTheme.fromKey("ARCTIC"))
        assertEquals(20, AppColorTheme.entries.size)
        assertEquals(AppColorTheme.DISCORD_BLURPLE, AppColorTheme.fromKey("BLURPLE_SLATE"))
        assertEquals(AppColorTheme.AMOLED_BLACK, AppColorTheme.fromKey("AMOLED_BLACK"))
        assertEquals(AppColorTheme.OCEAN, AppColorTheme.fromKey("OCEAN"))
        assertEquals(AppColorTheme.PURPLE_VIOLET, AppColorTheme.fromKey("PURPLE_VIOLET"))
        assertEquals(AppColorTheme.EMERALD, AppColorTheme.fromKey("EMERALD"))
        assertEquals(AppColorTheme.SUNSET, AppColorTheme.fromKey("SUNSET"))
        assertEquals(AppColorTheme.AMOLED_BLACK, AppColorTheme.fromKey("UNKNOWN_KEY"))
    }

    @Test
    fun fontFamilyResolvesAndFallsBackSafely() {
        assertEquals(AppFontFamily.NUNITO, AppFontFamily.fromKey("NUNITO"))
        assertEquals(AppFontFamily.INTER, AppFontFamily.fromKey("INTER"))
        assertEquals(AppFontFamily.SYSTEM_DEFAULT, AppFontFamily.fromKey("SYSTEM_DEFAULT"))
        assertEquals(AppFontFamily.LIBERATION_MONO, AppFontFamily.fromKey("LIBERATION_MONO"))
        assertEquals(AppFontFamily.NUNITO, AppFontFamily.fromKey("NON_EXISTENT"))
    }

    @Test
    fun styleHelperTransformsSafelyWithVietnameseAndEmptyText() {
        assertEquals("", StyleHelper.transformText("", PresenceTextStyle.UPPERCASE))
        assertEquals("TIẾNG VIỆT", StyleHelper.transformText("tiếng việt", PresenceTextStyle.UPPERCASE))
        assertEquals("tiếng việt", StyleHelper.transformText("TIẾNG VIỆT", PresenceTextStyle.LOWERCASE))
        assertEquals("Presence Forge", StyleHelper.transformText("presence forge", PresenceTextStyle.TITLE_CASE))
        assertEquals("P r e s e n c e  F o r g e", StyleHelper.transformText("Presence Forge", PresenceTextStyle.SPACED))
        assertNotEquals("PresenceForge", StyleHelper.transformText("PresenceForge", PresenceTextStyle.UNICODE_BOLD))
        assertEquals("Regular Text", StyleHelper.transformText("Regular Text", PresenceTextStyle.REGULAR))
    }

    @Test
    fun all14UnicodeFontStylesTransformAndRoundTripToPlainFallback() {
        assertEquals(14, UnicodeFontStyle.entries.size)
        val sample = "Chilling Here 09"
        for (style in UnicodeFontStyle.entries) {
            val styled = StyleHelper.transform(sample, style)
            assertNotEquals("Style $style should transform ASCII sample", sample, styled)
            val plain = UnicodeDecorationEngine.toPlainFallback(styled)
            assertEquals(
                "Style $style must reverse cleanly via toPlainFallback",
                sample.lowercase(),
                plain.lowercase()
            )
        }
    }

    @Test
    fun imageSourceClassifierDistinguishesSources() {
        assertEquals(ImageSourceKind.EMPTY, ImageSourceClassifier.classify("   "))
        assertEquals(ImageSourceKind.REMOTE_HTTPS, ImageSourceClassifier.classify("https://example.com/a.png"))
        assertEquals(ImageSourceKind.LOCAL_URI, ImageSourceClassifier.classify("file:///data/user/0/app/files/icon.png"))
        assertEquals(ImageSourceKind.LOCAL_URI, ImageSourceClassifier.classify("content://media/picker/123"))
        assertEquals(ImageSourceKind.DISCORD_ASSET_KEY, ImageSourceClassifier.classify("my_portal_asset"))
        assertTrue(ImageSourceClassifier.isRenderableByCoil("file:///tmp/a.png"))
        assertFalse(ImageSourceClassifier.isRenderableByCoil("my_portal_asset"))
    }

    @Test
    fun displayNameSanitizerStripsNewlinesAndClampsLength() {
        assertEquals("Phaindcrd", AppPreferences.sanitizeDisplayName("  Phaindcrd\n  "))
        val longName = "a".repeat(60)
        assertEquals(32, AppPreferences.sanitizeDisplayName(longName).length)
    }
}
