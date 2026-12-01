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
}
