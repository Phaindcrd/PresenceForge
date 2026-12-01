package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Test
import phaindcrd.presenceforge.domain.TemplateEngine
import phaindcrd.presenceforge.domain.VariableContext

class TemplateEngineTest {
    @Test fun resolvesKnownTokensAndPreservesUnknown() {
        val ctx = VariableContext(87, true, "Spotify", "Midnight", "Synth")
        assertEquals("87% Charging • Spotify • Midnight - Synth {unknown}", TemplateEngine.resolveText("{battery} {charging} • {app} • {track} - {artist} {unknown}", ctx, 0L))
    }

    @Test fun handlesFallbacksWhenBlank() {
        assertEquals("Phone | No track", TemplateEngine.resolveText("{app} | {track}", VariableContext(), 0L))
    }
}
