package phaindcrd.presenceforge.engine

import org.junit.Assert.*
import org.junit.Test

class BuiltInArtworkUrlResolverTest {

    @Test
    fun legacySyntheticKeysTransparentlyRedirectToAuthenticNonAiAssets() {
        val redirects = BuiltInArtworkUrlResolver.legacyKeyRedirects
        assertEquals(60, redirects.size)

        redirects.forEach { (legacyKey, targetKey) ->
            assertFalse("Target key $targetKey must not be a retired tpl_* asset", targetKey.startsWith("tpl_"))
            assertFalse("Target key $targetKey must not be a retired badge_* asset", targetKey.startsWith("badge_"))
            val url = BuiltInArtworkUrlResolver.resolvePublicUrl(legacyKey)
            assertNotNull("Legacy key $legacyKey must still resolve cleanly", url)
            assertFalse("Resolved URL must not point to deleted tpl_*.png", url!!.contains("/tpl_"))
            assertFalse("Resolved URL must not point to deleted badge/*.png", url.contains("/badge/"))
            assertEquals(url, DiscordAssetSanitizer.sanitizeForDiscordPayload(legacyKey))
        }
    }

    @Test
    fun normalizesWhitespaceAndUppercaseForCuratedAndLegacyKeys() {
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/curated/game_controller.png",
            BuiltInArtworkUrlResolver.resolvePublicUrl("  TPL_Gaming_Ranked  ")
        )
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/curated/art_starry_night.png",
            DiscordAssetSanitizer.sanitizeForDiscordPayload("\tART_STARRY_NIGHT\n")
        )
        assertEquals(
            "https://phaindcrd.github.io/PresenceForge-assets/assets/curated-small/small_controller.png",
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
            largeImage = "game_controller",
            smallImage = "small_headphones",
            inviteCoverImage = "game_retro_arcade"
        )

        val largePayload = DiscordAssetSanitizer.sanitizeForDiscordPayload(model.largeImage)
        val smallPayload = DiscordAssetSanitizer.sanitizeForDiscordPayload(model.smallImage)
        val coverPayload = DiscordAssetSanitizer.sanitizeForDiscordPayload(model.inviteCoverImage)

        assertEquals("https://phaindcrd.github.io/PresenceForge-assets/assets/curated/game_controller.png", largePayload)
        assertEquals("https://phaindcrd.github.io/PresenceForge-assets/assets/curated-small/small_headphones.png", smallPayload)
        assertEquals("https://phaindcrd.github.io/PresenceForge-assets/assets/curated/game_retro_arcade.png", coverPayload)

        // Original ActivityModel fields remain completely unchanged
        assertEquals("game_controller", model.largeImage)
        assertEquals("small_headphones", model.smallImage)
        assertEquals("game_retro_arcade", model.inviteCoverImage)
    }

    @Test
    fun dynamicManifestEntriesResolveSafelyWithoutOverwritingRetiredKeys() {
        try {
            val accepted = BuiltInArtworkUrlResolver.registerDynamicEntries(
                mapOf(
                    "gif_anime_sakura" to "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/sakura.gif",
                    // Must NOT accept retired legacy synthetic key override
                    "tpl_cyberpunk" to "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/cybercore/override.gif",
                    // Must reject non-allowlisted hosts, traversal, and query parameters
                    "gif_evil_host" to "https://evil.example.com/a.gif",
                    "gif_traversal" to "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/../secret.gif",
                    "gif_query" to "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/a.gif?x=1",
                    "BAD KEY!" to "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/b.gif"
                )
            )
            assertEquals(1, accepted)
            assertTrue(BuiltInArtworkUrlResolver.isKnownPublicArtworkKey("gif_anime_sakura"))
            assertEquals(
                "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/sakura.gif",
                BuiltInArtworkUrlResolver.resolveDynamicPublicUrl("gif_anime_sakura")
            )
            assertEquals(
                "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/sakura.gif",
                DiscordAssetSanitizer.sanitizeForDiscordPayload("  GIF_Anime_Sakura  ")
            )
            // Legacy key still redirects to authentic curated photography
            assertEquals(
                "https://phaindcrd.github.io/PresenceForge-assets/assets/curated/game_retro_arcade.png",
                BuiltInArtworkUrlResolver.resolvePublicUrl("tpl_cyberpunk")
            )
            // Rejected entries are NOT turned into invented URLs
            assertNull(BuiltInArtworkUrlResolver.resolvePublicUrl("gif_evil_host"))
            assertEquals("gif_evil_host", DiscordAssetSanitizer.sanitizeForDiscordPayload("gif_evil_host"))
        } finally {
            BuiltInArtworkUrlResolver.clearDynamicEntries()
        }
    }

    @Test
    fun sanitizerRejectsCleartextCredentialedPrivateAndOversizedUrls() {
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("http://cdn.example.com/a.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://user:pass@cdn.example.com/a.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://127.0.0.1/a.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://192.168.1.10/a.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://localhost/a.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://[::1]/a.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://cdn.example.com:8443/a.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://cdn.example.com/a b.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("/sdcard/Download/loop.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("asset://raw/anim.gif"))
        assertEquals("", DiscordAssetSanitizer.sanitizeForDiscordPayload("https://cdn.example.com/" + "a".repeat(290) + ".gif"))
    }
}
