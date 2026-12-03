package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.ui.settings.EasterEggTapCounter
import phaindcrd.presenceforge.ui.util.DisplayRefreshHelper
import phaindcrd.presenceforge.ui.util.PreviewRefreshRate

class RefreshRateAndEasterEggTest {

    @Test
    fun refreshRateIncludes165HzAndFallsBackSafely() {
        assertTrue(165 in DisplayRefreshHelper.selectableRates)
        assertEquals(PreviewRefreshRate.HZ_165, PreviewRefreshRate.fromHz(165))
        assertEquals(165, DisplayRefreshHelper.resolveEffectiveRefreshRate(listOf(60, 120, 165), 165))
        assertEquals(120, DisplayRefreshHelper.resolveEffectiveRefreshRate(listOf(60, 90, 120), 165))
        assertEquals(60, DisplayRefreshHelper.resolveEffectiveRefreshRate(listOf(60), 165))
        assertEquals(144, DisplayRefreshHelper.resolveEffectiveRefreshRate(listOf(60, 120, 144), 0))
    }

    @Test
    fun easterEggTapCounterRequiresRapidSequenceAndResetsOnTimeout() {
        val counter = EasterEggTapCounter(requiredTaps = 5, timeoutMs = 2_500L)
        assertFalse(counter.registerTap(1000L))
        assertFalse(counter.registerTap(1200L))
        assertFalse(counter.registerTap(1400L))
        assertFalse(counter.registerTap(1600L))
        assertTrue(counter.registerTap(1800L))

        // After timeout, count resets cleanly so normal taps never trigger.
        assertFalse(counter.registerTap(5000L))
        assertFalse(counter.registerTap(5200L))
        assertFalse(counter.registerTap(9000L)) // timed out -> count = 1
        assertFalse(counter.registerTap(9100L)) // count = 2
    }
}
