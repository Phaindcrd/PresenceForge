package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.ActivityValidator
import phaindcrd.presenceforge.domain.BuiltInTemplates
import phaindcrd.presenceforge.domain.TemplateArtworkResolver
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer

class TemplateArtworkAndPayloadTest {

    @Test
    fun appDrawableResolverAndEngineUrlResolverHaveExact46KeyParity() {
        assertEquals(46, TemplateArtworkResolver.allKeys.size)
        assertEquals(46, BuiltInArtworkUrlResolver.supportedKeys.size)
        assertEquals(TemplateArtworkResolver.allKeys, BuiltInArtworkUrlResolver.supportedKeys)
    }

    @Test
    fun allBuiltInTemplatesResolvePublicGitHubPagesUrlsWithoutMutatingModel() {
        assertEquals(130, BuiltInTemplates.all.size)
        BuiltInTemplates.all.forEach { tpl ->
            val originalLarge = tpl.activity.largeImage
            val originalSmall = tpl.activity.smallImage

            assertTrue("Template ${tpl.id} missing largeImage", originalLarge.isNotBlank())
            assertTrue("Template ${tpl.id} missing largeText", tpl.activity.largeText.isNotBlank())
            assertTrue("Template ${tpl.id} missing offline fallback primaryArtworkRes", tpl.primaryArtworkRes != 0)
            assertTrue(
                "Template ${tpl.id} largeImage '$originalLarge' must be known public artwork",
                BuiltInArtworkUrlResolver.isKnownPublicArtworkKey(originalLarge)
            )
            val expectedLargeUrl = BuiltInArtworkUrlResolver.resolvePublicUrl(originalLarge)
            assertNotNull("Template ${tpl.id} failed to resolve public URL for '$originalLarge'", expectedLargeUrl)
            assertEquals(expectedLargeUrl, DiscordAssetSanitizer.sanitizeForDiscordPayload(originalLarge))
            // Original key in model stays unchanged
            assertEquals(originalLarge, tpl.activity.largeImage)

            if (originalSmall.isNotBlank()) {
                assertFalse(
                    "Template ${tpl.id} should use natural anime avatar or animated GIF instead of synthetic badge '$originalSmall'",
                    originalSmall.startsWith("badge_")
                )
                assertTrue(
                    "Template ${tpl.id} smallImage '$originalSmall' must be known public artwork",
                    BuiltInArtworkUrlResolver.isKnownPublicArtworkKey(originalSmall)
                )
                val expectedSmallUrl = BuiltInArtworkUrlResolver.resolvePublicUrl(originalSmall)
                assertNotNull("Template ${tpl.id} failed to resolve public URL for smallImage '$originalSmall'", expectedSmallUrl)
                assertEquals(expectedSmallUrl, DiscordAssetSanitizer.sanitizeForDiscordPayload(originalSmall))
                assertEquals(originalSmall, tpl.activity.smallImage)
            }
        }

        // Customized default Studio activity must validate cleanly with 0 errors and 0 warnings
        val defaultValidation = ActivityValidator.validate(BuiltInTemplates.defaultStudioActivity)
        assertTrue("Default Studio activity has errors: ${defaultValidation.errors}", defaultValidation.isValid)
        assertTrue("Default Studio activity has warnings: ${defaultValidation.warnings}", defaultValidation.warnings.isEmpty())
        assertTrue(
            "Default Studio activity should resolve to a hosted animated GIF",
            DiscordAssetSanitizer.sanitizeForDiscordPayload(BuiltInTemplates.defaultStudioActivity.largeImage).endsWith(".gif")
        )
        assertTrue(
            "Default Studio smallImage should use a natural anime avatar",
            BuiltInTemplates.defaultStudioActivity.smallImage.startsWith("avatar_")
        )
    }

    @Test
    fun discordAssetSanitizerHandlesLocalUrisCustomUrlsPortalKeysAndBuiltInKeys() {
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("file:///data/user/0/app/files/icon.png"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("content://media/picker/123"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("android.resource://phaindcrd.presenceforge/drawable/tpl_coding"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("/storage/emulated/0/DCIM/photo.jpg"))
        assertEquals("https://cdn.example.com/MyImg.PNG", DiscordAssetSanitizer.sanitizeForDiscordPayload("  https://cdn.example.com/MyImg.PNG  "))
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_gaming_ranked.png",
            DiscordAssetSanitizer.sanitizeForDiscordPayload("  TPL_Gaming_Ranked ")
        )
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/cpk_kaguya_peace.gif",
            DiscordAssetSanitizer.sanitizeForDiscordPayload("  GIF_Anime_CPK_Kaguya_Peace ")
        )
        assertEquals("tpl_unknown_custom", DiscordAssetSanitizer.sanitizeForDiscordPayload("  TPL_Unknown_Custom "))
        assertEquals("custom_portal_icon", DiscordAssetSanitizer.sanitizeForDiscordPayload("  Custom_Portal_Icon "))
    }

    @Test
    fun activityValidatorWarnsOnLocalAndroidImageUriAndUppercaseCustomKeyWithoutFalseWarningForBuiltInArtwork() {
        val localResult = ActivityValidator.validate(ActivityModel(name = "Test", largeImage = "file:///data/local/cover.png"))
        assertTrue(localResult.isValid)
        assertTrue(localResult.warnings.any { it.contains("local device image", ignoreCase = true) })

        val customUpper = ActivityValidator.validate(ActivityModel(name = "Test", largeImage = "MyPortalAsset"))
        assertTrue(customUpper.isValid)
        assertTrue(customUpper.warnings.any { it.contains("uppercase", ignoreCase = true) })

        val httpUrl = ActivityValidator.validate(ActivityModel(name = "Test", largeImage = "http://example.com/img.png"))
        assertTrue(httpUrl.isValid)
        assertTrue(httpUrl.warnings.any { it.contains("http://", ignoreCase = true) })

        // Built-in artwork keys (both static PNG and hosted GIF) should NOT emit local-preview-only warnings
        val tpl = BuiltInTemplates.all.first { it.id == "gaming_ranked" }
        val builtInResult = ActivityValidator.validate(tpl.activity, registeredPortalKeys = emptySet())
        assertTrue(builtInResult.isValid)
        assertFalse(builtInResult.warnings.any { it.contains("local preview only", ignoreCase = true) })
        assertFalse(builtInResult.warnings.any { it.contains("built-in template key", ignoreCase = true) })
    }

    @Test
    fun allBuiltInTemplatesPassActivityValidatorWithoutErrors() {
        BuiltInTemplates.all.forEach { tpl ->
            val result = ActivityValidator.validate(tpl.activity)
            assertTrue(
                "Template '${tpl.id}' failed validation: ${result.errors.joinToString()}",
                result.isValid
            )
        }
    }
}
