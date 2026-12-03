package phaindcrd.presenceforge.ui.util

import android.app.Activity
import android.os.Build
import android.view.Display

enum class PreviewRefreshRate(val hz: Int) {
    AUTO(0),
    HZ_60(60),
    HZ_90(90),
    HZ_120(120),
    HZ_144(144),
    HZ_165(165);

    companion object {
        fun fromHz(hz: Int): PreviewRefreshRate = entries.firstOrNull { it.hz == hz } ?: AUTO
    }
}

object DisplayRefreshHelper {
    val selectableRates: List<Int> = PreviewRefreshRate.entries.map { it.hz }

    fun getSupportedRefreshRates(activity: Activity): List<Int> {
        val d = getDisplaySafe(activity) ?: return listOf(60)
        return d.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted().ifEmpty { listOf(60) }
    }

    /**
     * Resolves the effective refresh rate without forcing an unsupported hardware mode.
     * - AUTO (0): highest supported rate on the current display.
     * - Fixed target (60/90/120/144/165): highest supported rate <= targetHz, or closest supported fallback.
     */
    fun resolveEffectiveRefreshRate(supportedRates: List<Int>, targetHz: Int): Int {
        val clean = supportedRates.filter { it > 0 }.distinct().sorted()
        if (clean.isEmpty()) return 60
        if (targetHz <= 0) return clean.last()
        return clean.lastOrNull { it <= targetHz } ?: clean.minByOrNull { kotlin.math.abs(it - targetHz) } ?: clean.last()
    }

    /**
     * Applies preferred window refresh rate safely within the current display's supported modes.
     * Never forces an unsupported 165 Hz display mode on hardware capped at 60/90/120/144 Hz.
     */
    fun applyRefreshRate(activity: Activity, targetHz: Int) {
        runCatching {
            val d = getDisplaySafe(activity) ?: return
            val cur = d.mode
            val sameRes = d.supportedModes
                .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
                .ifEmpty { d.supportedModes.toList() }
            val supportedHz = sameRes.map { it.refreshRate.toInt() }
            val effectiveHz = resolveEffectiveRefreshRate(supportedHz, targetHz)
            val chosen = sameRes.minByOrNull { kotlin.math.abs(it.refreshRate - effectiveHz) } ?: cur

            val p = activity.window.attributes
            p.preferredDisplayModeId = chosen.modeId
            p.preferredRefreshRate = chosen.refreshRate
            activity.window.attributes = p
        }
    }

    private fun getDisplaySafe(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display
        else { @Suppress("DEPRECATION") activity.windowManager.defaultDisplay }
}
