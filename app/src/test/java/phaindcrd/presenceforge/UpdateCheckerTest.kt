package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.SemVerComparator
import phaindcrd.presenceforge.domain.UpdateCheckState
import phaindcrd.presenceforge.domain.UpdateChecker

class UpdateCheckerTest {

    @Test
    fun semVerComparisonHandlesCommonAndPreReleaseCases() {
        assertTrue((SemVerComparator.compare("v1.1.0", "1.0") ?: 0) > 0)
        assertTrue((SemVerComparator.compare("1.0.1", "1.0") ?: 0) > 0)
        assertTrue((SemVerComparator.compare("1.10.0", "1.2.0") ?: 0) > 0)
        assertEquals(0, SemVerComparator.compare("v1.0.0", "1.0"))
        assertTrue((SemVerComparator.compare("0.9.9", "1.0") ?: 0) < 0)
        assertTrue((SemVerComparator.compare("1.0.0-beta.1", "1.0.0") ?: 0) < 0)
        assertTrue((SemVerComparator.compare("1.0.0", "1.0.0-beta.1") ?: 0) > 0)
        assertNull(SemVerComparator.compare("not-a-version", "1.0"))
        assertNull(SemVerComparator.compare("", "1.0"))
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
        assertEquals("https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.2.0", avail.release.releaseUrl)
    }

    @Test
    fun evaluateReleaseJsonReportsUpToDateNoReleasesAndErrorsAccurately() {
        val same = """{"tag_name":"v1.0","html_url":"https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.0"}"""
        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", same) is UpdateCheckState.UpToDate)

        val draft = """{"tag_name":"v2.0","draft":true}"""
        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", draft) is UpdateCheckState.NoReleases)

        val missingTag = """{"name":"No tag"}"""
        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", missingTag) is UpdateCheckState.Failed)

        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", "") is UpdateCheckState.Failed)
        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", "{bad json") is UpdateCheckState.Failed)
    }

    @Test
    fun semVerNumericPreReleaseAndPreReleaseSkippingWorkAccurately() {
        assertTrue((SemVerComparator.compare("1.0.0-beta.10", "1.0.0-beta.2") ?: 0) > 0)
        assertTrue((SemVerComparator.compare("1.0.0-beta.2", "1.0.0-beta.10") ?: 0) < 0)
        assertNull(SemVerComparator.compare("1.0.0-", "1.0.0"))
        assertNull(SemVerComparator.compare("vv1.0.0", "1.0.0"))
        assertNull(SemVerComparator.compare("+1.0.0", "1.0.0"))

        val prerelease = """{"tag_name":"v2.0.0-rc.1","prerelease":true,"html_url":"https://github.com/Phaindcrd/PresenceForge/releases/tag/v2.0.0-rc.1"}"""
        assertTrue(UpdateChecker.evaluateReleaseJson("1.0", prerelease) is UpdateCheckState.NoReleases)

        val badHostUrl = """{"tag_name":"v2.0.0","html_url":"https://evil.example.com/releases/v2.0.0"}"""
        val state = UpdateChecker.evaluateReleaseJson("1.0", badHostUrl)
        assertTrue(state is UpdateCheckState.UpdateAvailable)
        assertEquals(UpdateChecker.REPO_RELEASES_WEB, (state as UpdateCheckState.UpdateAvailable).release.releaseUrl)

        val spaceUrl = """{"tag_name":"v2.0.0","html_url":"https://github.com/Phaindcrd/PresenceForge/releases/tag/v2.0.0 evil"}"""
        val spaceState = UpdateChecker.evaluateReleaseJson("1.0", spaceUrl) as UpdateCheckState.UpdateAvailable
        assertEquals(UpdateChecker.REPO_RELEASES_WEB, spaceState.release.releaseUrl)

        assertTrue(UpdateChecker.isAllowedGitHubApiRedirect("https://api.github.com/repositories/123/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect("https://api.github.com.evil.com/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect("https://api.github.com@evil.com/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect("https://api.github.com:8443/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect("https://evil.example.com/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect("https://api.github.com\\@evil.com/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect("https://evil.com\\@api.github.com/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect("http://api.github.com/releases/latest"))
        assertFalse(UpdateChecker.isAllowedGitHubApiRedirect(null))

        assertTrue(UpdateChecker.isAllowedReleasePageUrl("https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.1.0"))
        assertFalse(UpdateChecker.isAllowedReleasePageUrl("https://github.com.evil.com/Phaindcrd/PresenceForge/releases/tag/v1.1.0"))
        assertFalse(UpdateChecker.isAllowedReleasePageUrl("https://github.com@evil.com/Phaindcrd/PresenceForge/releases/tag/v1.1.0"))
        assertFalse(UpdateChecker.isAllowedReleasePageUrl("https://github.com\\@evil.com/Phaindcrd/PresenceForge/releases/tag/v1.1.0"))
        assertFalse(UpdateChecker.isAllowedReleasePageUrl("https://github.com:8443/Phaindcrd/PresenceForge/releases/tag/v1.1.0"))
    }
}
