package phaindcrd.presenceforge

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import phaindcrd.presenceforge.domain.SafeBrowserLauncher
import java.io.File

class AppSecurityHardeningTest {

    private fun locateRepoRoot(): File {
        val candidates = listOf(File("."), File(".."))
        return candidates.firstOrNull { File(it, "README.md").isFile && File(it, "settings.gradle.kts").isFile }
            ?: error("Could not locate repository root from ${File("").absolutePath}")
    }

    @Test
    fun safeBrowserLauncherAllowsValidHttpsUrlsOnly() {
        assertTrue(SafeBrowserLauncher.isSafeExternalHttpsUrl("https://github.com/Phaindcrd/PresenceForge/releases"))
        assertTrue(SafeBrowserLauncher.isSafeExternalHttpsUrl("https://discord.com/oauth2/authorize?client_id=123"))
        assertTrue(SafeBrowserLauncher.isSafeExternalHttpsUrl("https://discord.com:443/developers/applications"))
    }

    @Test
    fun safeBrowserLauncherRejectsDangerousAndMalformedSchemes() {
        val blocked = listOf(
            null,
            "",
            "   ",
            "http://example.com",
            "file:///data/data/phaindcrd.presenceforge/shared_prefs/presenceforge_oauth_vault.xml",
            "content://com.android.providers.downloads.documents/document/1",
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "https://user:pass@github.com/Phaindcrd/PresenceForge",
            "https://github.com:8443/Phaindcrd/PresenceForge",
            "https://github.com/path with spaces",
            "https://github.com/foo\\bar",
            "https://github.com/\r\nInjected"
        )
        for (url in blocked) {
            assertFalse("Expected URL to be rejected: $url", SafeBrowserLauncher.isSafeExternalHttpsUrl(url))
        }
    }

    @Test
    fun manifestEnforcesCoreSecurityAndPlayProtectHygiene() {
        val manifest = File(locateRepoRoot(), "app/src/main/AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue(manifest.contains("""android:allowBackup="false""""))
        assertTrue(manifest.contains("""android:usesCleartextTraffic="false""""))
        assertTrue(manifest.contains("""android:networkSecurityConfig="@xml/network_security_config""""))
        assertTrue(manifest.contains("""android:dataExtractionRules="@xml/data_extraction_rules""""))
        assertTrue(manifest.contains("""android:fullBackupContent="@xml/backup_rules""""))
        assertTrue(manifest.contains("""android:taskAffinity="""""))

        // High-risk Play Protect / spyware trigger permissions must never be declared
        assertFalse(manifest.contains("QUERY_ALL_PACKAGES"))
        assertFalse(manifest.contains("REQUEST_INSTALL_PACKAGES"))
        assertFalse(manifest.contains("SYSTEM_ALERT_WINDOW"))
        assertFalse(manifest.contains("BIND_ACCESSIBILITY_SERVICE"))
        assertFalse(manifest.contains("READ_SMS"))
        assertFalse(manifest.contains("READ_CONTACTS"))
        assertFalse(manifest.contains("ACCESS_FINE_LOCATION"))
    }

    @Test
    fun releaseBuildUsesModernV2V3SigningWithoutLegacyV1() {
        val buildGradle = File(locateRepoRoot(), "app/build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue(buildGradle.contains("enableV1Signing = false"))
        assertTrue(buildGradle.contains("enableV2Signing = true"))
        assertTrue(buildGradle.contains("enableV3Signing = true"))
        assertTrue(buildGradle.contains("isMinifyEnabled = true"))
        assertTrue(buildGradle.contains("isShrinkResources = true"))
    }
}
