package phaindcrd.presenceforge.ui.util

import android.app.Activity
import android.os.Build
import android.view.Display

object DisplayRefreshHelper {
    val selectableRates = listOf(0, 60, 90, 120, 144)

    fun getSupportedRefreshRates(activity: Activity): List<Int> {
        val d = getDisplaySafe(activity) ?: return listOf(60)
        return d.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted()
    }

    fun applyRefreshRate(activity: Activity, targetHz: Int) {
        val d = getDisplaySafe(activity) ?: return
        val cur = d.mode
        val sameRes = d.supportedModes.filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }.ifEmpty { d.supportedModes.toList() }
        val chosen = if (targetHz <= 0) sameRes.maxByOrNull { it.refreshRate } ?: cur
        else sameRes.minByOrNull { kotlin.math.abs(it.refreshRate - targetHz) } ?: cur
        val p = activity.window.attributes
        p.preferredDisplayModeId = chosen.modeId
        p.preferredRefreshRate = chosen.refreshRate
        activity.window.attributes = p
    }

    private fun getDisplaySafe(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display
        else { @Suppress("DEPRECATION") activity.windowManager.defaultDisplay }
}
