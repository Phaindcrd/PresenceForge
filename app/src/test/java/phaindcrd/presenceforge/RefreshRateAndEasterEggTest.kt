package phaindcrd.presenceforge

import android.media.AudioTrack
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.ui.settings.EasterEggTapCounter
import phaindcrd.presenceforge.ui.settings.HealthCheckButtonOutcome
import phaindcrd.presenceforge.ui.settings.HealthCheckEasterEggController
import phaindcrd.presenceforge.ui.settings.StaticAudioTrackGuard
import phaindcrd.presenceforge.ui.settings.UpdateButtonOutcome
import phaindcrd.presenceforge.ui.settings.UpdateEasterEggController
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
    fun updateEasterEggControllerEscalatesFromFourthTapAndResetsAfterTimeout() {
        val ctrl = UpdateEasterEggController(easterEggThreshold = 4, resetTimeoutMs = 15_000L)
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(1000L))
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(2000L))
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(3000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(1), ctrl.onCheckUpdatesClicked(4000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(2), ctrl.onCheckUpdatesClicked(5000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(3), ctrl.onCheckUpdatesClicked(6000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(4), ctrl.onCheckUpdatesClicked(7000L))
        assertEquals(UpdateButtonOutcome.OpenEasterEggDialog, ctrl.onCheckUpdatesClicked(8000L))
        assertEquals(UpdateButtonOutcome.OpenEasterEggDialog, ctrl.onCheckUpdatesClicked(9000L))

        // After 15s inactivity, resets back to normal update check.
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(30_000L))
    }

    @Test
    fun updateEasterEggControllerResetRestartsSecretSequence() {
        val ctrl = UpdateEasterEggController(easterEggThreshold = 4, resetTimeoutMs = 15_000L)

        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(1000L))
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(2000L))
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(3000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(1), ctrl.onCheckUpdatesClicked(4000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(2), ctrl.onCheckUpdatesClicked(5000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(3), ctrl.onCheckUpdatesClicked(6000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(4), ctrl.onCheckUpdatesClicked(7000L))
        assertEquals(UpdateButtonOutcome.OpenEasterEggDialog, ctrl.onCheckUpdatesClicked(8000L))

        ctrl.reset()

        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(9000L))
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(10_000L))
        assertEquals(UpdateButtonOutcome.RunNormalUpdateCheck, ctrl.onCheckUpdatesClicked(11_000L))
        assertEquals(UpdateButtonOutcome.ShowEasterEggStage(1), ctrl.onCheckUpdatesClicked(12_000L))
    }

    @Test
    fun healthCheckEasterEggControllerShows321CountdownAndUnlocksOnSeventhTap() {
        val ctrl = HealthCheckEasterEggController(hintStartTap = 4, openDialogTap = 7, resetTimeoutMs = 15_000L)
        assertEquals(HealthCheckButtonOutcome.RunNormalChecks, ctrl.onRunChecksClicked(1_000L))
        assertEquals(HealthCheckButtonOutcome.RunNormalChecks, ctrl.onRunChecksClicked(2_000L))
        assertEquals(HealthCheckButtonOutcome.RunNormalChecks, ctrl.onRunChecksClicked(3_000L))
        assertEquals(HealthCheckButtonOutcome.ShowCountdown(3), ctrl.onRunChecksClicked(4_000L))
        assertEquals(HealthCheckButtonOutcome.ShowCountdown(2), ctrl.onRunChecksClicked(5_000L))
        assertEquals(HealthCheckButtonOutcome.ShowCountdown(1), ctrl.onRunChecksClicked(6_000L))
        assertEquals(HealthCheckButtonOutcome.OpenEasterEggDialog, ctrl.onRunChecksClicked(7_000L))

        // Counter resets automatically after opening the dialog
        assertEquals(HealthCheckButtonOutcome.RunNormalChecks, ctrl.onRunChecksClicked(8_000L))
        // And resets after inactivity timeout
        assertEquals(HealthCheckButtonOutcome.RunNormalChecks, ctrl.onRunChecksClicked(30_000L))
    }

    @Test
    fun easterEggTapCounterRequiresRapidSequenceAndResetsOnTimeout() {
        val counter = EasterEggTapCounter(requiredTaps = 5, timeoutMs = 2_500L)
        assertFalse(counter.registerTap(1000L))
        assertFalse(counter.registerTap(1200L))
        assertFalse(counter.registerTap(1400L))
        assertFalse(counter.registerTap(1600L))
        assertTrue(counter.registerTap(1800L))
        assertFalse(counter.registerTap(9000L))
    }

    @Test
    fun staticAudioTrackGuardAllowsNoStaticDataBeforeWriteAndRequiresInitializedAfterWrite() {
        assertTrue(StaticAudioTrackGuard.canWriteStaticData(AudioTrack.STATE_NO_STATIC_DATA))
        assertTrue(StaticAudioTrackGuard.canWriteStaticData(AudioTrack.STATE_INITIALIZED))
        assertFalse(StaticAudioTrackGuard.canWriteStaticData(AudioTrack.STATE_UNINITIALIZED))

        assertTrue(StaticAudioTrackGuard.canStartPlayback(AudioTrack.STATE_INITIALIZED, writtenSamples = 22_050, expectedSamples = 22_050))
        assertFalse(StaticAudioTrackGuard.canStartPlayback(AudioTrack.STATE_NO_STATIC_DATA, writtenSamples = 22_050, expectedSamples = 22_050))
        assertFalse(StaticAudioTrackGuard.canStartPlayback(AudioTrack.STATE_INITIALIZED, writtenSamples = AudioTrack.ERROR_INVALID_OPERATION, expectedSamples = 22_050))
        assertFalse(StaticAudioTrackGuard.canStartPlayback(AudioTrack.STATE_INITIALIZED, writtenSamples = 12_000, expectedSamples = 22_050))
    }
}
