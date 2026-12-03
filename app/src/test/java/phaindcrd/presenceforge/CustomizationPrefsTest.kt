package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Test
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.ui.theme.AppColorTheme

class CustomizationPrefsTest {
    @Test fun clampsScaleAndCornerRadiusSafely() {
        val tooSmall = CustomizationPrefs(previewScalePct = 20, cardCornerDp = 2)
        assertEquals(0.80f, tooSmall.clampedScale, 0.001f)
        assertEquals(12, tooSmall.clampedCornerDp)

        val tooLarge = CustomizationPrefs(previewScalePct = 250, cardCornerDp = 99)
        assertEquals(1.20f, tooLarge.clampedScale, 0.001f)
        assertEquals(26, tooLarge.clampedCornerDp)
    }

    @Test fun preservesLegacyColorThemeKeys() {
        assertEquals(AppColorTheme.MONOCHROME, AppColorTheme.fromKey("OBSIDIAN_MONO"))
        assertEquals(AppColorTheme.DISCORD_BLURPLE, AppColorTheme.fromKey("BLURPLE_SLATE"))
    }
}
