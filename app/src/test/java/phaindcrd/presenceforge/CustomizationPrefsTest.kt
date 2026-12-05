package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.ui.theme.AppColorTheme

class CustomizationPrefsTest {

    @Test
    fun defaultsUse100PctOnRefinedCompactBaselineAnd14DpCorners() {
        val defaults = CustomizationPrefs()
        assertEquals(100, defaults.clampedUiScalePct)
        assertEquals(1.0f, defaults.userScaleMultiplier, 0.001f)
        assertEquals(CustomizationPrefs.BASELINE_DENSITY_FACTOR, defaults.effectiveDensityMultiplier, 0.001f)
        assertEquals(14, defaults.clampedCornerDp)
    }

    @Test
    fun clampsGlobalUiScaleAndCornerRadiusSafely() {
        val zeroScale = CustomizationPrefs(globalUiScalePct = 0, globalCornerRadiusDp = 0)
        assertEquals(0, zeroScale.clampedUiScalePct)
        // 0% keeps a safe minimum visual floor so UI never disappears
        assertTrue(zeroScale.userScaleMultiplier >= 0.70f)
        assertTrue(zeroScale.effectiveDensityMultiplier >= 0.60f)
        assertEquals(0, zeroScale.clampedCornerDp)

        val tooSmall = CustomizationPrefs(globalUiScalePct = -50, globalCornerRadiusDp = -10)
        assertEquals(0, tooSmall.clampedUiScalePct)
        assertEquals(0, tooSmall.clampedCornerDp)

        val tooLarge = CustomizationPrefs(globalUiScalePct = 350, globalCornerRadiusDp = 99)
        assertEquals(200, tooLarge.clampedUiScalePct)
        assertEquals(CustomizationPrefs.SAFE_MAX_USER_MULTIPLIER, tooLarge.userScaleMultiplier, 0.001f)
        assertEquals(28, tooLarge.clampedCornerDp)
    }

    @Test
    fun globalUiScaleIsMonotonicAcross0To200() {
        val samples = listOf(0, 50, 100, 150, 200).map { CustomizationPrefs(globalUiScalePct = it).effectiveDensityMultiplier }
        for (i in 0 until samples.lastIndex) {
            assertTrue("Expected scale[${i}] < scale[${i + 1}]", samples[i] < samples[i + 1])
        }
    }

    @Test
    fun preservesLegacyColorThemeKeys() {
        assertEquals(AppColorTheme.MONOCHROME, AppColorTheme.fromKey("OBSIDIAN_MONO"))
        assertEquals(AppColorTheme.DISCORD_BLURPLE, AppColorTheme.fromKey("BLURPLE_SLATE"))
    }
}
