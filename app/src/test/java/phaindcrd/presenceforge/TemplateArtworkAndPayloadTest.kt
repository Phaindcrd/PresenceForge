package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.ActivityValidator
import phaindcrd.presenceforge.domain.BuiltInTemplates
import phaindcrd.presenceforge.domain.TemplateArtworkResolver
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer

class TemplateArtworkAndPayloadTest {

    @Test
    fun allBuiltInTemplatesPopulateRealDiscordAssetKeysAndLocalDrawables() {
        assertEquals(42, BuiltInTemplates.all.size)
        BuiltInTemplates.all.forEach { tpl ->
            assertTrue("Template ${tpl.id} missing largeImage", tpl.activity.largeImage.isNotBlank())
            assertTrue("Template ${tpl.id} missing largeText", tpl.activity.largeText.isNotBlank())
            assertNotNull("Template ${tpl.id} missing bundled drawable mapping", TemplateArtworkResolver.resolveDrawableRes(tpl.activity.largeImage))
            assertTrue(TemplateArtworkResolver.isBundledTemplateKey(tpl.activity.largeImage))
            assertEquals(
                tpl.activity.largeImage.lowercase(),
                DiscordAssetSanitizer.sanitizeForDiscordPayload(tpl.activity.largeImage)
            )
            if (tpl.secondaryArtworkRes != null) {
                assertTrue("Two-image template ${tpl.id} missing smallImage", tpl.activity.smallImage.isNotBlank())
                assertNotNull(TemplateArtworkResolver.resolveDrawableRes(tpl.activity.smallImage))
                assertTrue(TemplateArtworkResolver.isBundledTemplateKey(tpl.activity.smallImage))
            }
        }
    }

    @Test
    fun discordAssetSanitizerBlocksLocalAndroidUrisAndNormalizesKeys() {
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("file:///data/user/0/app/files/icon.png"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("content://media/picker/123"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("android.resource://phaindcrd.presenceforge/drawable/tpl_coding"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("/storage/emulated/0/DCIM/photo.jpg"))
        assertEquals("https://cdn.example.com/MyImg.PNG", DiscordAssetSanitizer.sanitizeForDiscordPayload("  https://cdn.example.com/MyImg.PNG  "))
        assertEquals("tpl_gaming_ranked", DiscordAssetSanitizer.sanitizeForDiscordPayload("  TPL_Gaming_Ranked "))
    }

    @Test
    fun activityValidatorWarnsOnLocalAndroidImageUriWithoutCrashing() {
        val result = ActivityValidator.validate(ActivityModel(name = "Test", largeImage = "file:///data/local/cover.png"))
        assertTrue(result.isValid)
        assertTrue(result.warnings.any { it.contains("local device image", ignoreCase = true) })
    }

    @Test
    fun activityValidatorDistinguishesUnuploadedTemplateKeysFromRegisteredPortalAssets() {
        val tpl = BuiltInTemplates.all.first { it.id == "gaming_ranked" }

        // Without portal registration, user receives a clear warning that tpl_* is local preview only
        val withoutPortal = ActivityValidator.validate(tpl.activity, registeredPortalKeys = emptySet())
        assertTrue(withoutPortal.isValid)
        assertTrue(withoutPortal.warnings.any { it.contains("tpl_gaming_ranked") && it.contains("Developer Portal") })

        // Once uploaded to user's Discord Developer Portal Art Assets, no bundled-template warning is emitted
        val withPortal = ActivityValidator.validate(
            tpl.activity,
            registeredPortalKeys = setOf("tpl_gaming_ranked", "tpl_badge_party")
        )
        assertTrue(withPortal.isValid)
        assertFalse(withPortal.warnings.any { it.contains("built-in template key", ignoreCase = true) })
    }
}
