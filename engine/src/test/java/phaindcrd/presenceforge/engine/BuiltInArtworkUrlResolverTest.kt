package phaindcrd.presenceforge.engine

import org.junit.Assert.*
import org.junit.Test

class BuiltInArtworkUrlResolverTest {

    @Test
    fun resolverContainsExactly46UniqueKeysMappedToGitHubPagesPngUrls() {
        val keys = BuiltInArtworkUrlResolver.supportedKeys
        assertEquals(46, keys.size)
        assertEquals(46, keys.toSet().size)

        keys.forEach { key ->
            val expected = "${BuiltInArtworkUrlResolver.BASE_URL}$key.png"
            assertEquals(expected, BuiltInArtworkUrlResolver.resolvePublicUrl(key))
            assertEquals(expected, DiscordAssetSanitizer.sanitizeForDiscordPayload(key))
        }
    }

    @Test
    fun normalizesWhitespaceAndUppercaseForKnownKeys() {
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_gaming_ranked.png",
            BuiltInArtworkUrlResolver.resolvePublicUrl("  TPL_Gaming_Ranked  ")
        )
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_coding.png",
            DiscordAssetSanitizer.sanitizeForDiscordPayload("\tTPL_CODING\n")
        )
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_badge_party.png",
            DiscordAssetSanitizer.sanitizeForDiscordPayload("  tpl_Badge_Party ")
        )
    }

    @Test
    fun unknownKeysIncludingUnknownTplPrefixAreNotTurnedIntoFakeUrls() {
        assertNull(BuiltInArtworkUrlResolver.resolvePublicUrl("tpl_does_not_exist"))
        assertNull(BuiltInArtworkUrlResolver.resolvePublicUrl("tpl_"))
        assertNull(BuiltInArtworkUrlResolver.resolvePublicUrl(""))

        assertEquals("tpl_does_not_exist", DiscordAssetSanitizer.sanitizeForDiscordPayload("  TPL_Does_Not_Exist "))
        assertEquals("my_portal_asset", DiscordAssetSanitizer.sanitizeForDiscordPayload("  My_Portal_Asset "))
    }

    @Test
    fun preservesCustomHttpsUrlsCaseSensitivelyAndStripsLocalAndroidUris() {
        val customUrl = "https://cdn.example.com/Assets/MyAvatar_2026.PNG?v=1"
        assertEquals(customUrl, DiscordAssetSanitizer.sanitizeForDiscordPayload("  $customUrl  "))

        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("file:///data/user/0/app/files/icon.png"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("content://media/picker/123"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("android.resource://phaindcrd.presenceforge/drawable/tpl_coding"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("/storage/emulated/0/DCIM/photo.jpg"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("/data/local/tmp/pic.png"))
    }

    @Test
    fun inviteCoverImageAndActivityModelImmutability() {
        val model = ActivityModel(
            name = "Ranked Session",
            largeImage = "tpl_gaming_ranked",
            smallImage = "tpl_badge_party",
            inviteCoverImage = "tpl_cyberpunk"
        )

        val largePayload = DiscordAssetSanitizer.sanitizeForDiscordPayload(model.largeImage)
        val smallPayload = DiscordAssetSanitizer.sanitizeForDiscordPayload(model.smallImage)
        val coverPayload = DiscordAssetSanitizer.sanitizeForDiscordPayload(model.inviteCoverImage)

        assertEquals("https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_gaming_ranked.png", largePayload)
        assertEquals("https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_badge_party.png", smallPayload)
        assertEquals("https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_cyberpunk.png", coverPayload)

        // Original ActivityModel fields remain completely unchanged
        assertEquals("tpl_gaming_ranked", model.largeImage)
        assertEquals("tpl_badge_party", model.smallImage)
        assertEquals("tpl_cyberpunk", model.inviteCoverImage)
    }
}
