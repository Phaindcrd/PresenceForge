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
    }
}
