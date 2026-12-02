package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.SemVerComparator
import phaindcrd.presenceforge.domain.UpdateCheckState
import phaindcrd.presenceforge.domain.UpdateChecker

class UpdateCheckerTest {

    @Test
    fun semVerComparisonHandlesCommonCases() {
        assertTrue((SemVerComparator.compare("v1.1.0", "1.0") ?: 0) > 0)
        assertTrue((SemVerComparator.compare("1.0.1", "1.0") ?: 0) > 0)
        assertEquals(0, SemVerComparator.compare("v1.0.0", "1.0"))
        assertTrue((SemVerComparator.compare("0.9.9", "1.0") ?: 0) < 0)
        assertNull(SemVerComparator.compare("not-a-version", "1.0"))
    }

    @Test
    fun evaluateReleaseJsonDetectsNewerVersion() {
        val json = """{"tag_name":"v1.2.0","name":"Release 1.2","body":"Bug fixes","published_at":"2026-12-10T08:00:00Z","html_url":"https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.2.0"}"""
        val state = UpdateChecker.evaluateReleaseJson("1.0", json)
        assertTrue(state is UpdateCheckState.UpdateAvailable)
        val avail = state as UpdateCheckState.UpdateAvailable
        assertEquals("1.2.0", avail.release.version)
        assertEquals("2026-12-10", avail.release.publishedDate)
        assertEquals("Bug fixes", avail.release.releaseNotes)
    }

    @Test
    fun evaluateReleaseJsonReportsUpToDateAndRejectsMalformedJson() {
        val same = """{"tag_name":"v1.0","html_url":"https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.0"}"""
        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", same) is UpdateCheckState.UpToDate)
        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", "{bad json") is UpdateCheckState.Failed)
    }
}
