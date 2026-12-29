package phaindcrd.presenceforge

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer

class AestheticPresetCatalogTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun catalogHasAtLeastSixtyDistinctValidPresetsAcrossAllTwelveCategories() {
        val templates = BuiltInTemplates.all
        assertTrue("Expected at least 60 curated presets, got ${templates.size}", templates.size >= 60)

        // Unique IDs
        val ids = templates.map { it.id }
        assertEquals("Duplicate template IDs detected", ids.size, ids.toSet().size)

        // Every single AestheticCategory must have meaningful coverage
        for (cat in AestheticCategory.entries) {
            val count = templates.count { it.aestheticCategory == cat }
            assertTrue("Category $cat must have >= 6 presets (found $count)", count >= 6)
        }

        // Preserve all legacy template IDs so existing saved references never break
        val legacyIds = listOf(
            "gaming_ranked", "gaming_coop", "gaming_tournament", "gaming_chill_rpg",
            "coding", "coding_debug", "coding_ship", "design",
            "study", "pomodoro", "exam_prep", "reading",
            "music", "lofi_beats", "drive", "podcast", "rain",
            "cinema", "anime_binge", "night_owl", "stargaze",
            "work_focus", "work_meeting", "work_writing",
            "afk_short", "coffee", "cooking", "workout", "travel",
            "chill", "cozy", "cyberpunk", "minimal",
            "creative_art", "creative_video", "creative_3d", "creative_beats",
            "comp_scrims", "comp_speedrun", "minimal_dnd", "minimal_silent", "chill_tea"
        )
        val idSet = ids.toSet()
        for (legacy in legacyIds) {
            assertTrue("Legacy template ID must be preserved: $legacy", legacy in idSet)
        }

        // Every preset in Clean, Medium, and Expressive decoration must pass ActivityValidator with 0 errors
        for (tpl in templates) {
            assertTrue("Template ${tpl.id} must have non-blank title", tpl.title.isNotBlank())
            assertTrue("Template ${tpl.id} must have non-blank description", tpl.description.isNotBlank())
            assertTrue("Template ${tpl.id} must have at least 2 tags", tpl.tags.size >= 2)
            assertTrue("Template ${tpl.id} must declare attribution", tpl.artworkAttribution.isNotBlank())
            assertTrue(
                "Template ${tpl.id} largeImage '${tpl.activity.largeImage}' must resolve to public GitHub Pages artwork",
                BuiltInArtworkUrlResolver.isKnownPublicArtworkKey(tpl.activity.largeImage)
            )
            assertNull(
                "Template ${tpl.id} should not rely on legacy local-only animatedPreviewRes",
                tpl.animatedPreviewRes
            )
            for (level in DecorationLevel.entries) {
                val decorated = tpl.decoratedActivity(level)
                val result = ActivityValidator.validate(decorated)
                assertTrue(
                    "Template ${tpl.id} at level $level failed validation: ${result.errors}",
                    result.isValid
                )
            }
        }
    }

    @Test
    fun catalogFilterSupportsSearchCategoryFavoritesAndAnimated() {
        val anime = BuiltInTemplates.filter(category = AestheticCategory.ANIME_MANGA)
        assertTrue(anime.size >= 10)
        assertTrue(anime.all { it.aestheticCategory == AestheticCategory.ANIME_MANGA })

        val byQuery = BuiltInTemplates.filter(query = "kaguya")
        assertTrue(byQuery.any { it.id == "aes_cpk_kaguya_peace" })
        assertTrue(byQuery.any { it.id == "aes_cpk_yachiyo_bridge" })
        assertTrue(byQuery.any { it.id == "aes_cpk_yachiyo_torii" })
        assertTrue(byQuery.any { it.id == "aes_cpk_yachiyo_mendako" })

        val bySakura = BuiltInTemplates.filter(query = "sakura")
        assertTrue(bySakura.any { it.id == "anime_sakura_blade" })

        val favs = BuiltInTemplates.filter(
            favoritesOnly = true,
            favoriteIds = setOf("y2k_chrome_heart", "villain_crimson_throne")
        )
        assertEquals(setOf("y2k_chrome_heart", "villain_crimson_throne"), favs.map { it.id }.toSet())

        val animated = BuiltInTemplates.filter(animatedOnly = true)
        assertTrue("Expected >= 50 hosted animated Discord GIF presets, found ${animated.size}", animated.size >= 50)
        assertTrue(animated.all { it.hasAnimatedPreview && it.hasHostedDiscordGif })

        val distinctGifs = animated.map { it.activity.largeImage }.toSet()
        assertTrue("Expected >= 58 distinct animated GIFs to avoid repetition, found ${distinctGifs.size}", distinctGifs.size >= 58)

        val distinctStaticAnime = BuiltInTemplates.all
            .filter { !it.hasHostedDiscordGif }
            .map { it.activity.largeImage }
            .filter { it.startsWith("anime_") }
            .toSet()
        assertTrue("Expected >= 14 distinct static anime PNGs, found ${distinctStaticAnime.size}", distinctStaticAnime.size >= 14)

        val distinctSmallPictures = BuiltInTemplates.all
            .map { it.activity.smallImage }
            .filter { it.startsWith("avatar_") || it.startsWith("gif_") }
            .toSet()
        assertTrue("Expected >= 24 distinct natural anime avatars and mini-GIFs for smallImage, found ${distinctSmallPictures.size}", distinctSmallPictures.size >= 24)
        assertTrue(
            "Expected animated mini-GIFs used as small pictures",
            BuiltInTemplates.all.any { it.activity.smallImage.startsWith("gif_") }
        )
        assertFalse(
            "No template should still use synthetic badge_* smallImage",
            BuiltInTemplates.all.any { it.activity.smallImage.startsWith("badge_") }
        )
        assertFalse(
            "No template should duplicate largeImage as smallImage",
            BuiltInTemplates.all.any { it.activity.largeImage.equals(it.activity.smallImage, ignoreCase = true) }
        )
        assertTrue(
            "Curated small picture catalog should expose at least 24 face-centered anime avatars",
            BuiltInArtworkUrlResolver.curatedSmallPictureKeys.count { it.startsWith("avatar_") } >= 24
        )
    }

    @Test
    fun unicodeDecorationPreservesSurrogatePairsStripsUnsafeControlsAndProvidesPlainFallback() {
        // Strip zero-width, CGJ, Arabic Letter Mark, Unicode Tags, and BiDi override characters
        val unsafe = "Night\u200B\u034F\u061C\u202E\u2066Walk\uFEFF\uDB40\uDC41"
        assertEquals("NightWalk", UnicodeDecorationEngine.stripUnsafeControls(unsafe))

        // DecorationLevel aliases remain backwards-compatible
        assertEquals(DecorationLevel.MEDIUM, DecorationLevel.fromKey("STYLED"))
        assertEquals(DecorationLevel.EXPRESSIVE, DecorationLevel.fromKey("MAXIMALIST"))
        assertEquals(DecorationLevel.CLEAN, DecorationLevel.fromKey("unknown"))

        // Mathematical bold, bold-italic, and Gothic Fraktur (including BMP exceptions C/H/I/R/Z) round-trip to plain ASCII
        val fraktur = StyleHelper.transform("CHRZ Knight", UnicodeFontStyle.FRAKTUR)
        assertEquals("CHRZ Knight", UnicodeDecorationEngine.toPlainFallback(fraktur))
        val boldItalic = StyleHelper.transform("Coquette Ribbon", UnicodeFontStyle.BOLD_ITALIC)
        assertEquals("Coquette Ribbon", UnicodeDecorationEngine.toPlainFallback(boldItalic))

        // Every AestheticDecorationStyle produces valid, plain-text-recoverable output
        val sampleAct = ActivityModel(ActivityType.PLAYING, "Obsidian Spire", "moonlight across stone", state = "vigil")
        for (style in AestheticDecorationStyle.entries) {
            val dec = UnicodeDecorationEngine.decorateActivity(sampleAct, DecorationLevel.EXPRESSIVE, style)
            assertTrue("Style $style exceeded NAME_MAX", dec.name.length <= DiscordLimits.NAME_MAX)
            val expectedPlain = if (style.expressiveFont == UnicodeFontStyle.SMALL_CAPS) "obsidian spire" else "Obsidian Spire"
            assertEquals("Plain fallback failed for style $style", expectedPlain, UnicodeDecorationEngine.toPlainActivity(dec).name)
        }

        // Meaningful text near Discord's 128-char limit must NEVER be silently truncated just to fit ornaments
        val nearLimitName = "MidnightSession" + "x".repeat(110) // 125 chars (< 128)
        val nearLimit = ActivityModel(ActivityType.PLAYING, nearLimitName, "details line", state = "ready")
        val styledNearLimit = UnicodeDecorationEngine.decorateActivity(nearLimit, DecorationLevel.MEDIUM, AestheticDecorationStyle.ROYAL_ORNATE)
        assertEquals(nearLimitName, styledNearLimit.name)
        val expressiveNearLimit = UnicodeDecorationEngine.decorateActivity(nearLimit, DecorationLevel.EXPRESSIVE, AestheticDecorationStyle.ROYAL_ORNATE)
        assertEquals(nearLimitName, expressiveNearLimit.name)

        // Mathematical bold consists of UTF-16 surrogate pairs (2 chars per glyph)
        val bold = StyleHelper.transform("PresenceForgeCyberpunkSession", UnicodeFontStyle.BOLD)
        val truncated = UnicodeDecorationEngine.truncateSafely(bold, 15)
        assertTrue("Truncated length must be <= 15", truncated.length <= 15)
        assertFalse("Must never end on an unpaired high surrogate", Character.isHighSurrogate(truncated.last()))
        assertFalse("Must never start on an unpaired low surrogate", Character.isLowSurrogate(truncated.first()))

        // Plain-text fallback restores readable ASCII from expressive decorated Unicode
        val expressive = UnicodeDecorationEngine.decorateActivity(
            sampleAct,
            DecorationLevel.EXPRESSIVE,
            AestheticDecorationStyle.GOTHIC
        )
        assertTrue(expressive.name.length <= DiscordLimits.NAME_MAX)
        assertEquals("Obsidian Spire", UnicodeDecorationEngine.toPlainFallback(expressive.name))
        assertEquals("vigil", UnicodeDecorationEngine.toPlainFallback(expressive.state))

        // CLEAN, MEDIUM, and EXPRESSIVE must produce 3 clearly distinct tiers across every selectable style (including non-Latin titles)
        val kaguyaTpl = BuiltInTemplates.all.first { it.id == "aes_cpk_kaguya_peace" }
        val nonLatinAct = ActivityModel(type = ActivityType.WATCHING, name = "超かぐや姫", details = "月の光", state = "夜更かし")
        for (st in AestheticDecorationStyle.entries.filter { it != AestheticDecorationStyle.NONE }) {
            val clean = kaguyaTpl.decoratedActivity(DecorationLevel.CLEAN, st)
            val medium = kaguyaTpl.decoratedActivity(DecorationLevel.MEDIUM, st)
            val expressive = kaguyaTpl.decoratedActivity(DecorationLevel.EXPRESSIVE, st)
            assertNotEquals("CLEAN != MEDIUM for $st", clean.name, medium.name)
            assertNotEquals("MEDIUM != EXPRESSIVE for $st", medium.name, expressive.name)
            assertNotEquals("CLEAN != EXPRESSIVE for $st", clean.state, expressive.state)

            val jpClean = UnicodeDecorationEngine.decorateActivity(nonLatinAct, DecorationLevel.CLEAN, st)
            val jpMedium = UnicodeDecorationEngine.decorateActivity(nonLatinAct, DecorationLevel.MEDIUM, st)
            val jpExpr = UnicodeDecorationEngine.decorateActivity(nonLatinAct, DecorationLevel.EXPRESSIVE, st)
            assertNotEquals("Non-Latin CLEAN != MEDIUM for $st", jpClean.name, jpMedium.name)
            assertNotEquals("Non-Latin MEDIUM != EXPRESSIVE for $st", jpMedium.name, jpExpr.name)
            assertEquals("Non-Latin EXPRESSIVE round-trips cleanly for $st", "超かぐや姫", UnicodeDecorationEngine.toPlainFallback(jpExpr.name))
        }

        // Very long input stays strictly within DiscordLimits without corrupting surrogates
        val huge = ActivityModel(
            type = ActivityType.PLAYING,
            name = "A".repeat(200),
            details = "B".repeat(200),
            state = "C".repeat(200),
            largeText = "D".repeat(200)
        )
        val decoratedHuge = UnicodeDecorationEngine.decorateActivity(huge, DecorationLevel.EXPRESSIVE, AestheticDecorationStyle.CYBER)
        assertTrue(decoratedHuge.name.length <= DiscordLimits.NAME_MAX)
        assertTrue(decoratedHuge.details.length <= DiscordLimits.DETAILS_MAX)
        assertTrue(decoratedHuge.state.length <= DiscordLimits.STATE_MAX)
        assertTrue(decoratedHuge.largeText.length <= DiscordLimits.ASSET_TEXT_MAX)
        assertFalse(Character.isHighSurrogate(decoratedHuge.name.last()))
    }

    @Test
    fun gifAndAnimatedArtworkValidationPreservesSecurityBoundary() {
        assertTrue(ImageUrlValidator.isAnimatedMimeType("image/gif"))
        assertTrue(ImageUrlValidator.isAnimatedMimeType("image/webp; charset=binary"))
        assertTrue(ImageUrlValidator.isAnimatedMimeType("image/avif"))
        assertFalse(ImageUrlValidator.isAnimatedMimeType("image/png"))
        assertFalse(ImageUrlValidator.isAnimatedMimeType("text/html"))

        assertTrue(ImageUrlValidator.isLikelyAnimatedUrl("https://cdn.example.com/art/loop.gif"))
        assertTrue(ImageUrlValidator.isLikelyAnimatedUrl("https://cdn.example.com/art/loop.webp?size=256"))
        assertTrue(ImageUrlValidator.isLikelyAnimatedUrl("https://cdn.example.com/art/loop.avif"))

        // Security boundaries must NOT be bypassed for GIF URLs
        assertFalse(ImageUrlValidator.isLikelyAnimatedUrl("http://cdn.example.com/art/loop.gif"))
        assertFalse(ImageUrlValidator.isLikelyAnimatedUrl("https://user:pass@cdn.example.com/art/loop.gif"))
        assertFalse(ImageUrlValidator.isLikelyAnimatedUrl("https://cdn.example.com:8443/art/loop.gif"))
        assertFalse(ImageUrlValidator.isLikelyAnimatedUrl("file:///data/data/phaindcrd.presenceforge/files/a.gif"))
        assertFalse(ImageUrlValidator.isLikelyAnimatedUrl("content://media/external/images/1.gif"))
        assertFalse(ImageUrlValidator.isLikelyAnimatedUrl("https://cdn.example.com/art/static.png"))

        // DiscordAssetSanitizer passes external HTTPS GIF URLs verbatim and drops local paths
        val gifUrl = "https://cdn.example.com/art/neon_loop.gif"
        assertEquals(gifUrl, DiscordAssetSanitizer.sanitizeForDiscordPayload(gifUrl))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("file:///storage/emulated/0/loop.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("android.resource://phaindcrd.presenceforge/raw/anim_cyberpunk_grid"))
    }

    @Test
    fun decoratedUnicodeAndGifPresetsRoundTripThroughPresetTransferWithoutBreakingSchema() {
        val tpl = BuiltInTemplates.all.first { it.id == "anime_sakura_blade" }
        val decorated = tpl.decoratedActivity(DecorationLevel.EXPRESSIVE).copy(
            largeImage = "https://cdn.example.com/art/sakura.gif"
        )
        val exported = ExportedPreset(
            title = tpl.title,
            folder = tpl.folder,
            tags = tpl.tags,
            activity = decorated
        )
        val encoded = PresetTransfer.encodeSingle(json, exported)
        val decoded = PresetTransfer.decodeBundle(json, encoded).getOrThrow()
        assertEquals(1, decoded.size)
        assertEquals(decorated, decoded.first().activity)
        assertEquals(FullBackupManager.CURRENT_SCHEMA_VERSION, 2)
    }
}
