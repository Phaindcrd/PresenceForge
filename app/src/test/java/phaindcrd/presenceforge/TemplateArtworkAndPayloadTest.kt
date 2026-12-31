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
    fun retiredSyntheticDrawablesAndBadgeUrlsAreCompletelyRemoved() {
        assertTrue("Synthetic bundled tpl_* drawables must stay empty", TemplateArtworkResolver.allKeys.isEmpty())
        assertNull(TemplateArtworkResolver.resolveDrawableRes("tpl_gaming_ranked"))
        BuiltInArtworkUrlResolver.builtInHostedPaths.forEach { (key, path) ->
            assertFalse("Hosted path key '$key' must not be synthetic tpl_*", key.startsWith("tpl_"))
            assertFalse("Hosted path key '$key' must not be synthetic badge_*", key.startsWith("badge_"))
            assertFalse("Hosted path '$path' must not reference retired badge/", path.startsWith("badge/"))
        }
    }

    @Test
    fun allBuiltInTemplatesResolvePublicGitHubPagesUrlsWithoutMutatingModel() {
        assertEquals(30, BuiltInTemplates.all.size)
        BuiltInTemplates.all.forEach { tpl ->
            val originalLarge = tpl.activity.largeImage
            val originalSmall = tpl.activity.smallImage

            assertTrue("Template ${tpl.id} missing largeImage", originalLarge.isNotBlank())
            assertTrue("Template ${tpl.id} missing largeText", tpl.activity.largeText.isNotBlank())
            assertNull("Template ${tpl.id} must not attach synthetic primaryArtworkRes fallback", tpl.primaryArtworkRes)
            assertNull("Template ${tpl.id} must not attach synthetic secondaryArtworkRes fallback", tpl.secondaryArtworkRes)
            assertFalse("Template ${tpl.id} must not reference retired tpl_* largeImage", originalLarge.startsWith("tpl_"))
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
                    "Template ${tpl.id} should use real photo/avatar/GIF instead of synthetic badge '$originalSmall'",
                    originalSmall.startsWith("badge_") || originalSmall.startsWith("tpl_")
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
            "https://phaindcrd.github.io/PresenceForge-assets/assets/curated/game_controller.png",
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

        // Built-in artwork keys (both static curated photography and hosted GIF) should NOT emit local-preview-only warnings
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

    @Test
    fun managedImageFallbackPolicyPreventsOldArtworkFlashWhileLoadingAndPreservesOfflineFallback() {
        // Remote HTTPS template artwork must NOT paint fallback drawable while loading
        assertFalse(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.shouldShowFallbackWhileLoading(
                kind = phaindcrd.presenceforge.ui.components.ImageSourceKind.REMOTE_HTTPS,
                hasFallbackDrawable = true,
                allowFallbackWhileLoading = false
            )
        )
        assertFalse(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.shouldShowFallbackWhileLoading(
                kind = phaindcrd.presenceforge.ui.components.ImageSourceKind.LOCAL_URI,
                hasFallbackDrawable = true,
                allowFallbackWhileLoading = false
            )
        )
        // Explicit opt-in still works when a caller genuinely wants a loading drawable
        assertTrue(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.shouldShowFallbackWhileLoading(
                kind = phaindcrd.presenceforge.ui.components.ImageSourceKind.REMOTE_HTTPS,
                hasFallbackDrawable = true,
                allowFallbackWhileLoading = true
            )
        )
        // Offline / error state preserves legitimate fallbackDrawableRes when retry UI is not requested
        assertTrue(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.shouldShowFallbackOnError(
                hasFallbackDrawable = true,
                showRetryOnError = false
            )
        )
        assertFalse(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.shouldShowFallbackOnError(
                hasFallbackDrawable = true,
                showRetryOnError = true
            )
        )
        assertFalse(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.shouldShowFallbackOnError(
                hasFallbackDrawable = false,
                showRetryOnError = false
            )
        )
        // Synthetic tpl_* drawables are permanently retired; bundled drawable resolution returns null
        assertNull(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.resolveBundledDrawableForKey(
                effectiveSource = "tpl_gaming_ranked",
                kind = phaindcrd.presenceforge.ui.components.ImageSourceKind.DISCORD_ASSET_KEY,
                fallbackDrawableRes = null
            )
        )
        // Resolved remote HTTPS URLs are never masked as bundled drawables
        assertNull(
            phaindcrd.presenceforge.ui.components.ManagedImageFallbackPolicy.resolveBundledDrawableForKey(
                effectiveSource = "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/cpk_kaguya_peace.gif",
                kind = phaindcrd.presenceforge.ui.components.ImageSourceKind.REMOTE_HTTPS,
                fallbackDrawableRes = 123
            )
        )
    }

    @Test
    fun builtInArtworkUrlResolverIncrementsDynamicVersionOnSyncAndClear() {
        val v0 = BuiltInArtworkUrlResolver.dynamicVersion
        try {
            BuiltInArtworkUrlResolver.registerDynamicEntries(
                mapOf("gif_test_version" to "${BuiltInArtworkUrlResolver.BASE_URL}gif/anime/cpk_kaguya_peace.gif")
            )
            val v1 = BuiltInArtworkUrlResolver.dynamicVersion
            assertTrue("dynamicVersion must increment on registerDynamicEntries", v1 > v0)
        } finally {
            BuiltInArtworkUrlResolver.clearDynamicEntries()
        }
        val v2 = BuiltInArtworkUrlResolver.dynamicVersion
        assertTrue("dynamicVersion must increment on clearDynamicEntries", v2 > v0)
    }

    @Test
    fun discordArtworkSpecsMaintainAuthenticDiscordScaleAndNativeSharpness() {
        val specs = listOf(
            phaindcrd.presenceforge.ui.components.DiscordArtworkSpec.CARD,
            phaindcrd.presenceforge.ui.components.DiscordArtworkSpec.STUDIO_POPOUT,
            phaindcrd.presenceforge.ui.components.DiscordArtworkSpec.PREVIEW_DIALOG
        )
        specs.forEach { spec ->
            assertTrue("Small image decode target must be >= 256px for crispness: $spec", spec.smallTargetPx >= 256)
            assertTrue("Large image decode target must be >= 224px: $spec", spec.largeTargetPx >= 224)
            assertTrue(
                "Small inner diameter ratio (${spec.innerToLargeRatio}) must match Discord (~30–35% of large)",
                spec.innerToLargeRatio in 0.30f..0.35f
            )
            assertTrue("Cutout ring width must be positive to prevent edge bleed: $spec", spec.ringWidthDp >= 2.5f)
            assertTrue("Bottom-right overhang must match Discord badge offset: $spec", spec.overhangDp in 3f..4.5f)
            assertTrue("Container must expand to accommodate bottom-right overhang", spec.containerSizeDp > spec.largeSizeDp)
        }
    }

    @Test
    fun inAppPreviewAndDiscordPayloadResolveIdenticalUrlsForAllTemplatesAndDynamicUpdates() {
        // 1. Every single template must render the exact same URL in PresenceForge preview as Discord receives
        BuiltInTemplates.all.forEach { tpl ->
            val collidingPortal = mapOf(
                tpl.activity.largeImage to "https://cdn.discordapp.com/app-assets/1/wrong.png",
                tpl.activity.smallImage to "https://cdn.discordapp.com/app-assets/1/wrong_small.png"
            )
            val preview = phaindcrd.presenceforge.ui.preview.PresencePreviewFormatter.format(
                activity = tpl.activity,
                portalAssetUrls = collidingPortal
            )
            assertEquals(
                "Template ${tpl.id} largeImage mismatch between in-app preview and Discord payload",
                DiscordAssetSanitizer.sanitizeForDiscordPayload(tpl.activity.largeImage),
                preview.largeImageSource
            )
            assertEquals(
                "Template ${tpl.id} smallImage mismatch between in-app preview and Discord payload",
                DiscordAssetSanitizer.sanitizeForDiscordPayload(tpl.activity.smallImage),
                preview.smallImageSource
            )
        }

        // 2. Dynamic manifest path update must be reflected identically in both UI resolver and Discord payload sanitizer
        val updatedUrl = "${BuiltInArtworkUrlResolver.BASE_URL}gif/romantic-soft/sakura_rain_petals_v2.gif"
        try {
            BuiltInArtworkUrlResolver.registerDynamicEntries(mapOf("gif_soft_sakura_rain" to updatedUrl))
            assertEquals(updatedUrl, BuiltInArtworkUrlResolver.resolveDynamicPublicUrl("gif_soft_sakura_rain"))
            assertEquals(updatedUrl, BuiltInArtworkUrlResolver.resolvePublicUrl("gif_soft_sakura_rain"))
            assertEquals(updatedUrl, DiscordAssetSanitizer.sanitizeForDiscordPayload("gif_soft_sakura_rain"))
        } finally {
            BuiltInArtworkUrlResolver.clearDynamicEntries()
        }
    }

    @Test
    fun builtInTemplatesHaveHighArtworkDiversityAndZeroLargeSmallOverlap() {
        val uniqueLarge = BuiltInTemplates.all.map { it.activity.largeImage }.toSet()
        val uniqueSmall = BuiltInTemplates.all.map { it.activity.smallImage }.toSet()
        assertEquals(
            "Every built-in template must use a unique largeImage without duplicates",
            BuiltInTemplates.all.size,
            uniqueLarge.size
        )
        assertEquals(
            "Every built-in template must use a unique smallImage without duplicates",
            BuiltInTemplates.all.size,
            uniqueSmall.size
        )
        val crossOverlap = uniqueLarge.intersect(uniqueSmall)
        assertTrue(
            "No built-in template may reuse another template's largeImage or smallImage: $crossOverlap",
            crossOverlap.isEmpty()
        )
        BuiltInTemplates.all.forEach { tpl ->
            assertNotEquals(
                "Template ${tpl.id} must not reuse the same artwork for both largeImage and smallImage",
                tpl.activity.largeImage,
                tpl.activity.smallImage
            )
        }
    }
}
