package phaindcrd.presenceforge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.data.db.AutomationRuleDao
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.worker.PresenceScheduleWorker

class BootCompletedReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootReceiverEntryPoint {
        fun ruleDao(): AutomationRuleDao
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBoot = action == Intent.ACTION_BOOT_COMPLETED
        val isClockChange = action == Intent.ACTION_TIMEZONE_CHANGED || action == Intent.ACTION_TIME_CHANGED
        if (!isBoot && !isClockChange) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                val prefs = AppPreferences(appCtx).prefs.first()
                if (isBoot && prefs.restoreOnBoot && prefs.showRichPresence && prefs.lastActivityJson.isNotBlank()) {
                    val started = PresenceKeeperService.startPublish(
                        appCtx,
                        prefs.lastActivityJson,
                        publishedSourceJson = prefs.lastPublishedSourceJson.ifBlank { null }
                    )
                    if (!started) {
                        DiagnosticsLogger.warn("BOOT", "OS blocked auto-restore foreground service on boot", code = "BOOT_FGS_BLOCKED")
                    }
                }
                if (prefs.automation.enabled) {
                    val rules = EntryPointAccessors.fromApplication(
                        appCtx,
                        BootReceiverEntryPoint::class.java
                    ).ruleDao().observeAll().first()
                    PresenceScheduleWorker.scheduleNextWakeup(appCtx, rules)
                    DiagnosticsLogger.info(
                        "SCHED",
                        "Rescheduled time-based presence triggers after ${action.substringAfterLast('.')}",
                        code = "SCHED_RESCHEDULED"
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                DiagnosticsLogger.error("BOOT", "Boot/clock restore failed: ${t.message ?: t.javaClass.simpleName}", code = "BOOT_RESTORE_ERR")
            } finally {
                pending.finish()
            }
        }
    }
}
