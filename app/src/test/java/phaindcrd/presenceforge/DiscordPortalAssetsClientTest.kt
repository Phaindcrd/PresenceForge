package phaindcrd.presenceforge

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.DiscordPortalAssetsClient

class DiscordPortalAssetsClientTest {

    @Test
    fun buildsOfficialDiscordCdnUrlAndParsesAssetsJson() {
        val appId = 123456789012345678L
        val raw = """[{"id":"987654321","type":1,"name":"Main_Logo"},{"id":"","type":1,"name":"broken"}]"""
        val parsed = DiscordPortalAssetsClient.parseAssetsJson(appId, raw)
        assertEquals(1, parsed.size)
        assertEquals("main_logo", parsed[0].key)
        assertEquals("https://cdn.discordapp.com/app-assets/123456789012345678/987654321.png?size=256", parsed[0].previewUrl)
    }

    @Test
    fun filtersNonNumericAssetIdsBlankNamesAndTrimsWhitespace() {
        val appId = 123456789012345678L
        val raw = """
            [
              {"id":" 111222333 ","type":1,"name":"  Hero_Icon  "},
              {"id":"../evil","type":1,"name":"traversal"},
              {"id":"123abc","type":1,"name":"alpha"},
              {"id":"444555666","type":1,"name":"   "}
            ]
        """.trimIndent()
        val parsed = DiscordPortalAssetsClient.parseAssetsJson(appId, raw)
        assertEquals(1, parsed.size)
        assertEquals("111222333", parsed[0].id)
        assertEquals("hero_icon", parsed[0].key)
        assertEquals("https://cdn.discordapp.com/app-assets/$appId/111222333.png?size=256", parsed[0].previewUrl)
        assertTrue(DiscordPortalAssetsClient.parseAssetsJson(appId, "[]").isEmpty())
    }

    @Test
    fun rejectsUnconfiguredAppIdAndHandlesEmptyCacheSafely() = runTest {
        assertTrue(DiscordPortalAssetsClient.fetchAssets(0L).isFailure)
        assertTrue(DiscordPortalAssetsClient.fetchAssets(-10L).isFailure)
        assertTrue(DiscordPortalAssetsClient.fetchAssets(12345L).isFailure)

        assertNull(DiscordPortalAssetsClient.lookupCachedUrl(0L, "main_logo"))
        assertNull(DiscordPortalAssetsClient.lookupCachedUrl(123456789012345678L, "   "))
        assertNull(DiscordPortalAssetsClient.lookupCachedUrl(999999999999999999L, "missing_key"))
    }
}
