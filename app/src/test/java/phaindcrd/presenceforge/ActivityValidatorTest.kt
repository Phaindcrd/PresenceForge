package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.ActivityValidator
import phaindcrd.presenceforge.engine.ActivityButtonModel
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.ActivityType

class ActivityValidatorTest {
    @Test fun blocksDiscordStaffImpersonation() {
        val res = ActivityValidator.validate(ActivityModel(name = "Discord Staff"))
        assertFalse(res.isValid)
    }

    @Test fun warnsOnKnownGameNameWithoutBlocking() {
        val res = ActivityValidator.validate(ActivityModel(name = "Valorant"))
        assertTrue(res.isValid)
        assertTrue(res.warnings.isNotEmpty())
    }

    @Test fun warnsOnUppercaseAssetKeyAndExperimentalTypes() {
        val res = ActivityValidator.validate(
            ActivityModel(type = ActivityType.STREAMING, name = "Stream", largeImage = "MyAssetKey")
        )
        assertTrue(res.isValid)
        assertTrue(res.warnings.any { it.contains("lowercase", ignoreCase = true) })
        assertTrue(res.warnings.any { it.contains("stream_url", ignoreCase = true) })
    }

    @Test fun rejectsInvalidTimestampsAndButtonMismatch() {
        val res = ActivityValidator.validate(
            ActivityModel(
                name = "Studio",
                startEpoch = 2000L,
                endEpoch = 1000L,
                buttons = listOf(ActivityButtonModel("LabelOnly", ""))
            )
        )
        assertFalse(res.isValid)
        assertEquals(2, res.errors.size)
    }

    @Test fun rejectsWhitespaceOnlyMalformedUrlsPartyIdOverflowAndNegativeTimestamps() {
        val ws = ActivityValidator.validate(ActivityModel(name = "Test", details = "   ", state = "Valid"))
        assertFalse(ws.isValid)

        val upperHttps = ActivityValidator.validate(ActivityModel(name = "Test", detailsUrl = "HTTPS://example.com/ok"))
        assertTrue(upperHttps.isValid)

        val malformedUrl = ActivityValidator.validate(ActivityModel(name = "Test", detailsUrl = "https://bad url.com"))
        assertFalse(malformedUrl.isValid)

        val negTs = ActivityValidator.validate(ActivityModel(name = "Test", startEpoch = -5L))
        assertFalse(negTs.isValid)

        val longParty = ActivityValidator.validate(ActivityModel(name = "Test", partyId = "p".repeat(129)))
        assertFalse(longParty.isValid)
    }

    @Test fun rejectsControlCharactersInvalidPartyBoundsTooManyButtonsAndNonHttpButtonSchemes() {
        val ctrlUrl = ActivityValidator.validate(ActivityModel(name = "Test", detailsUrl = "https://example.com/a\u0000b"))
        assertFalse(ctrlUrl.isValid)

        val ctrlAsset = ActivityValidator.validate(ActivityModel(name = "Test", largeImage = "https://example.com/img\u0007.png"))
        assertFalse(ctrlAsset.isValid)

        val badParty = ActivityValidator.validate(ActivityModel(name = "Test", partyCur = 5, partyMax = 3))
        assertFalse(badParty.isValid)

        val zeroParty = ActivityValidator.validate(ActivityModel(name = "Test", partyCur = 0, partyMax = 4))
        assertFalse(zeroParty.isValid)

        val jsButton = ActivityValidator.validate(
            ActivityModel(
                name = "Test",
                buttons = listOf(ActivityButtonModel("Open", "javascript:alert(1)"))
            )
        )
        assertFalse(jsButton.isValid)

        val tooManyButtons = ActivityValidator.validate(
            ActivityModel(
                name = "Test",
                buttons = listOf(
                    ActivityButtonModel("One", "https://example.com/1"),
                    ActivityButtonModel("Two", "https://example.com/2"),
                    ActivityButtonModel("Three", "https://example.com/3")
                )
            )
        )
        assertFalse(tooManyButtons.isValid)

        val longName = ActivityValidator.validate(ActivityModel(name = "x".repeat(129)))
        assertFalse(longName.isValid)
    }
}
