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

    @Test
    fun staticFirstFrameGifDecoderDetectsAnimatedHeadersAndScalesCleanly() {
        val gif89a = "GIF89a\u0001\u0000\u0001\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val gif87a = "GIF87a\u0001\u0000\u0001\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val webp = "RIFF\u0024\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)

        assertTrue(phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.isGifOrWebpHeader(gif89a))
        assertTrue(phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.isGifOrWebpHeader(gif87a))
        assertTrue(phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.isGifOrWebpHeader(webp))
        assertFalse(phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.isGifOrWebpHeader(png))
        assertFalse(phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.isGifOrWebpHeader(jpeg))
        assertFalse(phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.isGifOrWebpHeader(ByteArray(3)))

        // Never upscales smaller artwork
        assertEquals(
            120 to 90,
            phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.computeTargetSize(120, 90, 256, 256)
        )
        // Downscales wide GIFs preserving aspect ratio
        assertEquals(
            224 to 112,
            phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.computeTargetSize(1000, 500, 224, 224)
        )
        // Sample size stays power-of-two >= 1 (1024 / 8 = 128 exact fit)
        assertEquals(
            8,
            phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.computeSampleSize(1024, 1024, 128, 128)
        )
        assertEquals(
            1,
            phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder.computeSampleSize(128, 128, 256, 256)
        )
    }

    @Test
    fun coilRegistersStaticFirstFrameDecoderBeforeAnimatedDecoders() {
        val appSrc = File(locateRepoRoot(), "app/src/main/java/phaindcrd/presenceforge/PresenceForgeApp.kt").readText(Charsets.UTF_8)
        val staticIdx = appSrc.indexOf("StaticFirstFrameGifDecoder.Factory()")
        val animIdx = appSrc.indexOf("ImageDecoderDecoder.Factory()")
        assertTrue("StaticFirstFrameGifDecoder must be registered in Coil components", staticIdx >= 0)
        assertTrue("StaticFirstFrameGifDecoder must precede animated decoders", staticIdx < animIdx)
    }
}
