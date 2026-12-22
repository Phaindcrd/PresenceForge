package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import phaindcrd.presenceforge.domain.AboutBuildInfoFormatter
import phaindcrd.presenceforge.domain.ProjectLinks
import phaindcrd.presenceforge.domain.UpdateChecker
import java.io.File
import java.net.URI

class ProjectLinksAndAboutTest {

    private fun locateRepoRoot(): File {
        val candidates = listOf(File("."), File(".."))
        return candidates.firstOrNull { File(it, "README.md").isFile && File(it, "settings.gradle.kts").isFile }
            ?: error("Could not locate repository root from ${File("").absolutePath}")
    }

    @Test
    fun projectLinksAreValidHttpsGithubUrlsPointingToExistingDocs() {
        val repoRoot = locateRepoRoot()
        assertTrue("ProjectLinks.allUrls must not be empty", ProjectLinks.allUrls.isNotEmpty())
        assertEquals(ProjectLinks.allUrls.size, ProjectLinks.allUrls.toSet().size)

        val blobPrefix = "${ProjectLinks.REPOSITORY}/blob/main/"
        for (rawUrl in ProjectLinks.allUrls) {
            assertFalse("URL must not contain whitespace: $rawUrl", rawUrl.any { it.isWhitespace() || it.isISOControl() })
            val uri = URI(rawUrl)
            assertEquals("Expected HTTPS scheme for $rawUrl", "https", uri.scheme)
            assertEquals("Expected github.com host for $rawUrl", "github.com", uri.host)
            assertEquals("Unexpected port in $rawUrl", -1, uri.port)
            assertTrue("Expected empty userInfo in $rawUrl", uri.userInfo.isNullOrEmpty())
            assertTrue("Expected PresenceForge repo path in $rawUrl", uri.path.startsWith("/Phaindcrd/PresenceForge"))

            if (rawUrl.startsWith(blobPrefix)) {
                val relPath = rawUrl.removePrefix(blobPrefix)
                assertTrue("Linked repository file does not exist: $relPath", File(repoRoot, relPath).isFile)
            }
        }
    }

    @Test
    fun updateCheckerUsesCentralizedReleasesUrl() {
        assertEquals(ProjectLinks.RELEASES, UpdateChecker.REPO_RELEASES_WEB)
    }

    @Test
    fun buildInfoFormatterIncludesExpectedNonSensitiveMetadata() {
        val bundled = AboutBuildInfoFormatter.format(
            versionName = "1.0.0",
            versionCode = 1,
            buildType = "release",
            applicationId = "phaindcrd.presenceforge",
            sdkBundled = true,
            androidRelease = "15",
            androidSdkInt = 35
        )
        assertTrue(bundled.contains("PresenceForge v1.0.0 (code 1, release)"))
        assertTrue(bundled.contains("Package: phaindcrd.presenceforge"))
        assertTrue(bundled.contains("Discord Social SDK: Bundled"))
        assertTrue(bundled.contains("Android: 15 (API 35)"))
        assertFalse(bundled.contains("token", ignoreCase = true))
        assertFalse(bundled.contains("secret", ignoreCase = true))

        val notBundled = AboutBuildInfoFormatter.format(
            versionName = "1.0.0",
            versionCode = 1,
            buildType = "debug",
            applicationId = "phaindcrd.presenceforge",
            sdkBundled = false,
            androidRelease = "14",
            androidSdkInt = 34
        )
        assertTrue(notBundled.contains("Discord Social SDK: Not bundled"))
    }

    @Test
    fun readmeRelativeLinksAndAssetsExistInRepository() {
        val repoRoot = locateRepoRoot()
        val readme = File(repoRoot, "README.md").readText(Charsets.UTF_8)

        val mdLinkRegex = Regex("""!?\[[^\]]*]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
        val htmlSrcHrefRegex = Regex("""\b(?:src|href)="([^"]+)"""")

        val targets = buildList {
            mdLinkRegex.findAll(readme).forEach { add(it.groupValues[1]) }
            htmlSrcHrefRegex.findAll(readme).forEach { add(it.groupValues[1]) }
        }
        assertTrue("README.md should contain links/assets", targets.isNotEmpty())

        for (rawTarget in targets) {
            if (rawTarget.startsWith("http://") || rawTarget.startsWith("https://") || rawTarget.startsWith("#") || rawTarget.startsWith("mailto:")) {
                continue
            }
            val cleanPath = rawTarget.substringBefore('#').substringBefore('?')
            assertTrue("Broken relative README target: $rawTarget", File(repoRoot, cleanPath).exists())
        }

        // Verify all in-document anchor links (#section-slug) match real Markdown headings
        val headingSlugs = readme.lines()
            .filter { it.startsWith("#") }
            .map { line ->
                line.trimStart('#').trim()
                    .lowercase()
                    .replace(Regex("""[^a-z0-9\s-]"""), "")
                    .replace(" ", "-")
            }
            .toSet()

        for (rawTarget in targets.filter { it.startsWith("#") }) {
            val slug = rawTarget.removePrefix("#")
            assertTrue("Broken README anchor link: $rawTarget (known headings: $headingSlugs)", slug in headingSlugs)
        }

        // Never claim unverified GitHub Releases via release download badges before a release exists
        assertFalse("README must not include fabricated shields.io release badge", readme.contains("img.shields.io/github/v/release"))
        assertFalse("README must not link nonexistent releases/latest/download", readme.contains("releases/latest/download"))
    }

    @Test
    fun aboutSectionSurfacesAllDocumentationAndLegalProjectLinks() {
        val repoRoot = locateRepoRoot()
        val aboutSource = File(
            repoRoot,
            "app/src/main/java/phaindcrd/presenceforge/ui/settings/AboutSection.kt"
        ).readText(Charsets.UTF_8)

        val expectedConstants = listOf(
            "ProjectLinks.REPOSITORY",
            "ProjectLinks.ISSUES",
            "ProjectLinks.CHANGELOG",
            "ProjectLinks.PRIVACY_POLICY",
            "ProjectLinks.SECURITY_POLICY",
            "ProjectLinks.SUPPORT",
            "ProjectLinks.CONTRIBUTING",
            "ProjectLinks.LICENSE_FILE",
            "ProjectLinks.THIRD_PARTY_LICENSES"
        )
        for (constant in expectedConstants) {
            assertTrue("AboutSection.kt should reference $constant", aboutSource.contains(constant))
        }
    }
}
