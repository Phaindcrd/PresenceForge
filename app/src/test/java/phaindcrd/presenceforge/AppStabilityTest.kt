package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import phaindcrd.presenceforge.domain.StyleHelper
import phaindcrd.presenceforge.domain.UnicodeFontCategory
import phaindcrd.presenceforge.domain.UnicodeFontStyle
import java.io.File

class AppStabilityTest {

    private fun locateRepoRoot(): File {
        val candidates = listOf(File("."), File(".."))
        return candidates.firstOrNull { File(it, "README.md").isFile && File(it, "settings.gradle.kts").isFile }
            ?: error("Could not locate repository root from ${File("").absolutePath}")
    }

    @Test
    fun styleHelperPreviewChipLabelTransformsUserTextAndFallsBackCleanly() {
        val sample = "✦ Midnight Coding"
        val boldChip = StyleHelper.previewChipLabel(sample, UnicodeFontStyle.BOLD)
        assertEquals(StyleHelper.transform("Midnight", UnicodeFontStyle.BOLD), boldChip)

        // Already-decorated Unicode input normalizes to plain before re-styling
        val reStyled = StyleHelper.previewChipLabel("𝔓𝔯𝔢𝔰𝔢𝔫𝔠𝔢", UnicodeFontStyle.MONOSPACE)
        assertEquals(StyleHelper.transform("Presence", UnicodeFontStyle.MONOSPACE), reStyled)

        // Empty or non-Latin strings gracefully fall back to the built-in font label
        assertEquals(UnicodeFontStyle.SCRIPT.label, StyleHelper.previewChipLabel("", UnicodeFontStyle.SCRIPT))
        assertEquals(UnicodeFontStyle.FRAKTUR.label, StyleHelper.previewChipLabel("✦ ☾ ♪", UnicodeFontStyle.FRAKTUR))
        assertEquals(UnicodeFontStyle.CIRCLED.label, StyleHelper.previewChipLabel("a", UnicodeFontStyle.CIRCLED))
    }

    @Test
    fun allUnicodeFontStylesBelongToAValidCategory() {
        val grouped = UnicodeFontStyle.entries.groupBy { it.category }
        assertTrue(grouped[UnicodeFontCategory.CLASSIC].orEmpty().isNotEmpty())
        assertTrue(grouped[UnicodeFontCategory.EXPRESSIVE].orEmpty().isNotEmpty())
        assertTrue(grouped[UnicodeFontCategory.SPECIAL].orEmpty().isNotEmpty())
        assertEquals(UnicodeFontStyle.entries.size, grouped.values.sumOf { it.size })
    }

    @Test
    fun nativeJniSerializesSdkCallsAndCatchesCallbackExceptions() {
        val cpp = File(locateRepoRoot(), "engine/src/main/cpp/discord_jni.cpp").readText(Charsets.UTF_8)
        assertTrue("Expected recursive mutex guarding Discord SDK calls", cpp.contains("std::recursive_mutex sdkCallMutex_"))
        assertTrue("Expected callback pump to catch exceptions around RunCallbacks", cpp.contains("discordpp::RunCallbacks();"))
        assertTrue("Expected catch (...) inside callback pump", cpp.contains("catch (...)"))
        assertTrue("Expected pump stop before replacing Discord client", cpp.contains("stopPump();"))
    }

    @Test
    fun appGuardsMemoryTrimCanvasRadiusAndNullDereferences() {
        val root = locateRepoRoot()
        val appSrc = File(root, "app/src/main/java/phaindcrd/presenceforge/PresenceForgeApp.kt").readText(Charsets.UTF_8)
        assertTrue("PresenceForgeApp must trim Coil memory cache under memory pressure", appSrc.contains("override fun onTrimMemory"))
        assertTrue("PresenceForgeApp must clear Coil memory cache onLowMemory", appSrc.contains("override fun onLowMemory"))

        val startSrc = File(root, "app/src/main/java/phaindcrd/presenceforge/ui/components/StartingScreen.kt").readText(Charsets.UTF_8)
        assertTrue("StartingScreen Canvas must guard against zero-size frames before radialGradient", startSrc.contains("size.minDimension <= 1f"))

        val studioSrc = File(root, "app/src/main/java/phaindcrd/presenceforge/ui/studio/StudioScreen.kt").readText(Charsets.UTF_8)
        assertFalse("StudioScreen must avoid unsafe !! non-null assertions", studioSrc.contains("!!"))
    }
}
