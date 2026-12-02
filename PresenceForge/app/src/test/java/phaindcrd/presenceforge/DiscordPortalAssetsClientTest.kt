package phaindcrd.presenceforge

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
}
