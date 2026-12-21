package phaindcrd.presenceforge.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.room.Room
import androidx.work.*
import phaindcrd.presenceforge.data.db.PresenceForgeDatabase
import java.util.concurrent.TimeUnit

class QuestExpiryWorker(private val appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val db = Room.databaseBuilder(appContext, PresenceForgeDatabase::class.java, "presenceforge.db")
            .fallbackToDestructiveMigration().build()
        val now = System.currentTimeMillis()
        val soon = try {
            db.questDao().getExpiringSoon(now, now + 24L * 3_600_000L)
        } finally {
            db.close()
        }
        if (soon.isNotEmpty()) {
            val nm = appContext.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm?.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Quest Expiry Reminders", NotificationManager.IMPORTANCE_DEFAULT))
            }
            nm?.notify(NOTIF_ID, NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("${soon.size} Quest(s) Ending Within 24h")
                .setContentText(soon.joinToString(", ") { it.title })
                .setAutoCancel(true).build())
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
