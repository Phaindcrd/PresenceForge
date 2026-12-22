package phaindcrd.presenceforge.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import phaindcrd.presenceforge.data.db.QuestDao
import phaindcrd.presenceforge.service.DiagnosticsLogger
import java.util.concurrent.TimeUnit

class QuestExpiryWorker(private val appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface QuestExpiryEntryPoint {
        fun questDao(): QuestDao
    }

    override suspend fun doWork(): Result {
        val questDao = EntryPointAccessors.fromApplication(
            appContext.applicationContext,
            QuestExpiryEntryPoint::class.java
        ).questDao()
        val now = System.currentTimeMillis()
        val soon = try {
            questDao.getExpiringSoon(now, now + 24L * 3_600_000L)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            DiagnosticsLogger.warn(
                "QUEST",
                "Quest expiry check failed: ${t.message ?: t.javaClass.simpleName}",
                code = "QUEST_EXPIRY_DB_ERR"
            )
            return if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (soon.isNotEmpty() && canNotify) {
            try {
                val nm = appContext.getSystemService(NotificationManager::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    nm?.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, "Quest Expiry Reminders", NotificationManager.IMPORTANCE_DEFAULT)
                    )
                }
                nm?.notify(
                    NOTIF_ID,
                    NotificationCompat.Builder(appContext, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle("${soon.size} Quest(s) Ending Within 24h")
                        .setContentText(soon.joinToString(", ") { it.title })
                        .setAutoCancel(true)
                        .build()
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                DiagnosticsLogger.warn(
                    "QUEST",
                    "Quest expiry notification failed: ${t.message ?: t.javaClass.simpleName}",
                    code = "QUEST_EXPIRY_NOTIF_ERR"
                )
            }
        }
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "presenceforge_quest_expiry"
        private const val NOTIF_ID = 1003
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "quest_expiry_digest", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<QuestExpiryWorker>(6, TimeUnit.HOURS).build()
            )
        }
    }
}
