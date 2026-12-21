package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Test
import phaindcrd.presenceforge.domain.DiscordLimits
import phaindcrd.presenceforge.domain.TemplateEngine
import phaindcrd.presenceforge.domain.VariableContext
import phaindcrd.presenceforge.engine.ActivityModel
import java.util.Calendar
import java.util.TimeZone

class TemplateEngineTest {
    @Test fun resolvesKnownTokensAndPreservesUnknown() {
        val ctx = VariableContext(87, true, "Spotify", "Midnight", "Synth")
        assertEquals("87% Charging • Spotify • Midnight - Synth {unknown}", TemplateEngine.resolveText("{battery} {charging} • {app} • {track} - {artist} {unknown}", ctx, 0L))
    }

    @Test fun handlesFallbacksWhenBlank() {
        assertEquals("Phone | No track", TemplateEngine.resolveText("{app} | {track}", VariableContext(), 0L))
    }

    @Test fun countdownComputesCalendarDaysAccuratelyRegardlessOfTimeOfDay() {
        val tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        val nowEvening = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.DECEMBER, 21, 23, 45, 0)
        }.timeInMillis

        assertEquals("Today", TemplateEngine.resolveText("{countdown:2026-12-21}", VariableContext(), nowEvening, tz))
        assertEquals("1d left", TemplateEngine.resolveText("{countdown:2026-12-22}", VariableContext(), nowEvening, tz))
        assertEquals("1d ago", TemplateEngine.resolveText("{countdown:2026-12-20}", VariableContext(), nowEvening, tz))
        assertEquals("—", TemplateEngine.resolveText("{countdown:2026-12-22extra}", VariableContext(), nowEvening, tz))
    }

    @Test fun resolveActivityClampsExpandedFieldsToDiscordLimits() {
        val hugeTrack = "T".repeat(200)
        val resolved = TemplateEngine.resolveActivity(
            ActivityModel(name = "{track}", details = "Listening: {track}", state = "{artist}"),
            VariableContext(track = hugeTrack, artist = "A".repeat(200))
        )
        assertEquals(DiscordLimits.NAME_MAX, resolved.name.length)
        assertEquals(DiscordLimits.DETAILS_MAX, resolved.details.length)
        assertEquals(DiscordLimits.STATE_MAX, resolved.state.length)
    }
}
