package phaindcrd.presenceforge

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.AppUpdateMonitor
import phaindcrd.presenceforge.domain.SemVerComparator
import phaindcrd.presenceforge.domain.UpdateCheckState
import phaindcrd.presenceforge.domain.UpdateChecker
import phaindcrd.presenceforge.domain.UpdateReleaseInfo
import phaindcrd.presenceforge.domain.UpdateVersionTone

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

    @Test
    fun updateVersionToneAndAppUpdateMonitorWorkDeterministically() = runTest {
        val sampleRelease = UpdateReleaseInfo(
            version = "1.1",
            title = "PresenceForge v1.1",
            releaseNotes = "Improvements",
            publishedDate = "2026-12-28",
            releaseUrl = "https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.1"
        )
        assertEquals(UpdateVersionTone.NEUTRAL, UpdateChecker.resolveVersionTone(UpdateCheckState.Idle))
        assertEquals(UpdateVersionTone.NEUTRAL, UpdateChecker.resolveVersionTone(UpdateCheckState.Checking))
        assertEquals(UpdateVersionTone.NEUTRAL, UpdateChecker.resolveVersionTone(UpdateCheckState.Failed("Offline")))
        assertEquals(UpdateVersionTone.LATEST, UpdateChecker.resolveVersionTone(UpdateCheckState.UpToDate("1.0")))
        assertEquals(UpdateVersionTone.LATEST, UpdateChecker.resolveVersionTone(UpdateCheckState.NoReleases("1.0")))
        assertEquals(UpdateVersionTone.OUTDATED, UpdateChecker.resolveVersionTone(UpdateCheckState.UpdateAvailable(sampleRelease)))

        assertFalse(UpdateChecker.hasUpdateAvailable(UpdateCheckState.UpToDate("1.0")))
        assertFalse(UpdateChecker.hasUpdateAvailable(UpdateCheckState.NoReleases("1.0")))
        assertTrue(UpdateChecker.hasUpdateAvailable(UpdateCheckState.UpdateAvailable(sampleRelease)))

        AppUpdateMonitor.resetForTesting()
        var calls = 0
        // Silent startup failure does not surface an alarming error before user clicks Check
        AppUpdateMonitor.checkOnStartupIfNeeded("1.0") {
            calls++
            UpdateCheckState.Failed("Offline")
        }
        assertEquals(1, calls)
        assertEquals(UpdateCheckState.Idle, AppUpdateMonitor.state.value)

        // Second startup call in same process is deduplicated
        AppUpdateMonitor.checkOnStartupIfNeeded("1.0") {
            calls++
            UpdateCheckState.UpdateAvailable(sampleRelease)
        }
        assertEquals(1, calls)

        // Explicit manual check surfaces UpdateAvailable (enabling amber Settings dot + amber v1.0)
        AppUpdateMonitor.checkNow("1.0") {
            calls++
            UpdateCheckState.UpdateAvailable(sampleRelease)
        }
        assertEquals(2, calls)
        assertTrue(UpdateChecker.hasUpdateAvailable(AppUpdateMonitor.state.value))
        assertEquals(UpdateVersionTone.OUTDATED, UpdateChecker.resolveVersionTone(AppUpdateMonitor.state.value))

        // Explicit manual check surfaces Failed when offline
        AppUpdateMonitor.checkNow("1.0") {
            UpdateCheckState.Failed("No internet")
        }
        assertTrue(AppUpdateMonitor.state.value is UpdateCheckState.Failed)
        AppUpdateMonitor.resetForTesting()
    }
}
