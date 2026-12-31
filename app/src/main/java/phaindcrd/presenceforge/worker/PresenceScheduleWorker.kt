package phaindcrd.presenceforge.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import phaindcrd.presenceforge.data.db.AutomationRuleDao
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.domain.PresenceScheduleSpec
import phaindcrd.presenceforge.service.AutomationCoordinator
import phaindcrd.presenceforge.service.DiagnosticsLogger
import java.util.concurrent.TimeUnit

/**
 * Best-effort WorkManager wakeup worker for [phaindcrd.presenceforge.data.db.TriggerType.TIME_SCHEDULE]
 * boundaries. Delegates all presence decisions to [AutomationCoordinator] (the single authority)
 * and uses [ExistingWorkPolicy.REPLACE] on a unique work name so duplicate workers never accumulate.
 *
 * Does not require `SCHEDULE_EXACT_ALARM`; timing may be slightly deferred under Android Doze or
 * OEM battery restrictions.
 */
class PresenceScheduleWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ScheduleWorkerEntryPoint {
        fun automationCoordinator(): AutomationCoordinator
        fun ruleDao(): AutomationRuleDao
        fun appPreferences(): AppPreferences
    }

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            appContext.applicationContext,
            ScheduleWorkerEntryPoint::class.java
        )
        return try {
            val prefs = entryPoint.appPreferences().prefs.first()
            if (!prefs.automation.enabled) {
                cancel(appContext)
                return Result.success()
            }
            val decision = entryPoint.automationCoordinator().evaluateOnce()
            DiagnosticsLogger.info(
                "SCHED",
                "Scheduled evaluation complete: ${decision.status.name} (${decision.reasonCode})",
                code = "SCHED_WORK_OK"
            )
            val rules = entryPoint.ruleDao().observeAll().first()
            scheduleNextWakeup(appContext, rules)
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            DiagnosticsLogger.warn(
                "SCHED",
                "Scheduled wakeup failed: ${t.message ?: t.javaClass.simpleName}",
                code = "SCHED_WORK_ERR"
            )
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "presenceforge_schedule_wakeup"
        private const val MIN_DELAY_MS = 15_000L

        fun scheduleNextWakeup(
            context: Context,
            rules: List<phaindcrd.presenceforge.data.db.AutomationRuleEntity>,
            nowMs: Long = System.currentTimeMillis()
        ) {
            val nextBoundaryMs = PresenceScheduleSpec.computeEarliestNextTransitionMs(rules, nowMs)
            if (nextBoundaryMs == null) {
                cancel(context)
                return
            }
            val delayMs = (nextBoundaryMs - nowMs).coerceAtLeast(MIN_DELAY_MS)
            val request = OneTimeWorkRequestBuilder<PresenceScheduleWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }.onFailure { err ->
                DiagnosticsLogger.warn(
                    "SCHED",
                    "Could not schedule WorkManager wakeup: ${err.message ?: err.javaClass.simpleName}",
                    code = "SCHED_ENQUEUE_ERR"
                )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }
    }
}
