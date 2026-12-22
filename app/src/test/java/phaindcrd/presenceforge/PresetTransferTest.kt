package phaindcrd.presenceforge

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.ExportedPreset
import phaindcrd.presenceforge.domain.PresetTransfer
import phaindcrd.presenceforge.engine.ActivityModel

class PresetTransferTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun roundTripsBundleWithQuotesAndUnicode() {
        val original = listOf(
            ExportedPreset(
                title = "Quote \"Test\" ✦",
                folder = "Mood",
                tags = listOf("chill", "việt"),
                activity = ActivityModel(name = "PresenceForge", details = "Line \"2\"", state = "Testing presets")
            )
        )
        val encoded = PresetTransfer.encodeBundle(json, original)
        val decoded = PresetTransfer.decodeBundle(json, encoded).getOrThrow()
        assertEquals(1, decoded.size)
        assertEquals(original.first().title, decoded.first().title)
        assertEquals(original.first().activity.details, decoded.first().activity.details)
    }

    @Test fun rejectsInvalidJsonWithoutCrash() {
        assertTrue(PresetTransfer.decodeBundle(json, "{broken").isFailure)
        assertTrue(PresetTransfer.decodeBundle(json, "   ").isFailure)
        assertTrue(PresetTransfer.decodeBundle(json, """{"schemaVersion":99,"presets":[]}""").isFailure)
        assertTrue(PresetTransfer.decodeBundle(json, """{"schemaVersion":1,"presets":[]}""").isFailure)
        assertTrue(PresetTransfer.decodeBundle(json, "[]").isFailure)
    }

    @Test fun decodesSinglePresetObjectAndSanitizesCompactExport() {
        val single = ExportedPreset(
            title = "  Solo\nPreset\t ",
            folder = "All",
            tags = listOf("  work ", "work", "", "longtag".repeat(10)),
            activity = ActivityModel(
                name = "Coding",
                largeImage = "file:///data/user/0/phaindcrd.presenceforge/files/local_covers/c.jpg",
                smallImage = "content://media/external/images/1",
                inviteCoverImage = "https://cdn.discordapp.com/app-assets/1/2.png"
            )
        )
        val compact = PresetTransfer.encodeSingleCompact(single)
        assertFalse(compact.contains("/data/user/0"))
        assertFalse(compact.contains("content://"))
        assertTrue(compact.contains("https://cdn.discordapp.com/app-assets/1/2.png"))

        val decoded = PresetTransfer.decodeBundle(json, compact).getOrThrow()
        assertEquals(1, decoded.size)
        assertEquals("Solo Preset", decoded[0].title)
        assertEquals("General", decoded[0].folder)
        assertEquals(2, decoded[0].tags.size)
        assertEquals("work", decoded[0].tags[0])
        assertTrue(decoded[0].tags[1].length <= 24)
        assertEquals("", decoded[0].activity.largeImage)
        assertEquals("", decoded[0].activity.smallImage)
    }
}
