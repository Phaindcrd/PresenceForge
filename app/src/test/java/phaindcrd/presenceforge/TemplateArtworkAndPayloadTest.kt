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
        assertTrue(BuiltInTemplates.all.isNotEmpty())
        BuiltInTemplates.all.forEach { tpl ->
            assertTrue("Template ${tpl.id} missing largeImage", tpl.activity.largeImage.isNotBlank())
            assertTrue("Template ${tpl.id} missing largeText", tpl.activity.largeText.isNotBlank())
            assertNotNull("Template ${tpl.id} missing bundled drawable mapping", TemplateArtworkResolver.resolveDrawableRes(tpl.activity.largeImage))
            assertEquals(
                tpl.activity.largeImage.lowercase(),
                DiscordAssetSanitizer.sanitizeForDiscordPayload(tpl.activity.largeImage)
            )
            if (tpl.secondaryArtworkRes != null) {
                assertTrue("Two-image template ${tpl.id} missing smallImage", tpl.activity.smallImage.isNotBlank())
                assertNotNull(TemplateArtworkResolver.resolveDrawableRes(tpl.activity.smallImage))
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
}
