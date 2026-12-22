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

    @Test
    fun dynamicManifestEntriesResolveSafelyWithoutOverwritingBuiltInKeys() {
        try {
            val accepted = BuiltInArtworkUrlResolver.registerDynamicEntries(
                mapOf(
                    "gif_anime_sakura" to "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/sakura.gif",
                    // Must NOT overwrite built-in PNG key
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
            // Built-in 46 PNG key remains immutable
            assertEquals(
                "https://phaindcrd.github.io/PresenceForge-assets/assets/tpl_cyberpunk.png",
                BuiltInArtworkUrlResolver.resolvePublicUrl("tpl_cyberpunk")
            )
            assertNull(BuiltInArtworkUrlResolver.resolveDynamicPublicUrl("tpl_cyberpunk"))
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
