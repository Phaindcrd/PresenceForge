package phaindcrd.presenceforge.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import phaindcrd.presenceforge.MainActivity
import phaindcrd.presenceforge.data.db.QuestDao
import phaindcrd.presenceforge.data.db.QuestStatus
import javax.inject.Inject

data class ActiveQuestTimer(val questId: Long = -1L, val title: String = "", val elapsedSec: Long = 0L, val targetSec: Long = 900L, val paused: Boolean = false)

@AndroidEntryPoint
class QuestTimerService : Service() {
    @Inject lateinit var questDao: QuestDao
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickJob: Job? = null

    override fun onCreate() { super.onCreate(); ensureChannel() }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!promote()) {
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_START -> {
                val id = intent.getLongExtra(EXTRA_QUEST_ID, -1L)
                if (id > 0L) {
                    startForQuest(id)
                } else {
                    stopForegroundAndSelf()
                }
            }
            ACTION_TOGGLE_PAUSE -> {
                val c = _timer.value
                if (c.questId > 0L) {
                    _timer.value = c.copy(paused = !c.paused)
                    notifyState()
                } else {
                    stopForegroundAndSelf()
                }
            }
            ACTION_STOP -> {
                val current = _timer.value
                tickJob?.cancel()
                _timer.value = ActiveQuestTimer()
                if (current.questId > 0L) {
                    scope.launch {
                        val reachedLocalTarget = current.elapsedSec >= current.targetSec
                        try {
                            val existingStatus = questDao.getById(current.questId)?.status
                            val nextStatus = resolvePostTimerStatus(existingStatus, current.elapsedSec, current.targetSec)
                            questDao.updateProgress(current.questId, current.elapsedSec, nextStatus)
                            DiagnosticsLogger.info(
                                "QUEST",
                                if (reachedLocalTarget) "Local timer reached target for '${current.title}' - confirm completion in Discord"
                                else "Paused/stopped local timer for '${current.title}' at ${current.elapsedSec}s",
                                code = if (reachedLocalTarget) "QUEST_LOCAL_TARGET_MET" else "QUEST_TIMER_STOPPED"
                            )
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            DiagnosticsLogger.warn(
                                "QUEST",
                                "Failed to save quest progress on stop: ${t.message ?: t.javaClass.simpleName}",
                                code = "QUEST_DB_STOP_SAVE_ERR"
                            )
                        }
                        if (_timer.value.questId <= 0L) {
                            stopForegroundAndSelf()
                        }
                    }
                } else {
                    stopForegroundAndSelf()
                }
            }
            else -> {
                if (_timer.value.questId <= 0L) stopForegroundAndSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForQuest(questId: Long) {
        tickJob?.cancel()
        tickJob = scope.launch {
            val q = try {
                questDao.getById(questId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                DiagnosticsLogger.warn("QUEST", "Failed to load quest #$questId: ${t.message ?: t.javaClass.simpleName}", code = "QUEST_DB_LOAD_ERR")
                null
            }
            if (q == null) {
                _timer.value = ActiveQuestTimer()
                stopForegroundAndSelf()
                return@launch
            }
            val target = q.requiredMin.coerceAtLeast(1) * 60L
            var elapsed = q.loggedSec.coerceAtLeast(0L)
            val initialParsed = QuestStatus.fromKey(q.status)
            if (initialParsed == QuestStatus.DONE || initialParsed == QuestStatus.CLAIMED || elapsed >= target) {
                val nextStatus = resolvePostTimerStatus(q.status, elapsed, target)
                if (nextStatus != q.status) {
                    runCatching { questDao.updateProgress(q.id, elapsed, nextStatus) }
                }
                DiagnosticsLogger.info(
                    "QUEST",
                    if (initialParsed == QuestStatus.DONE || initialParsed == QuestStatus.CLAIMED) {
                        "Skipped local timer for already confirmed quest '${q.title}' (${initialParsed.name})"
                    } else {
                        "Local stopwatch already met ${q.requiredMin}m target for '${q.title}' - confirm completion in Discord"
                    },
                    code = "QUEST_LOCAL_TARGET_MET"
                )
                _timer.value = ActiveQuestTimer()
                stopForegroundAndSelf()
                return@launch
            }
            _timer.value = ActiveQuestTimer(q.id, q.title, elapsed, target, false)
            if (initialParsed == QuestStatus.TODO || initialParsed == QuestStatus.UNKNOWN) {
                try {
                    questDao.updateStatus(q.id, QuestStatus.DOING.name)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    DiagnosticsLogger.warn("QUEST", "Failed to mark quest DOING: ${t.message ?: t.javaClass.simpleName}", code = "QUEST_DB_STATUS_ERR")
                }
            }
            notifyState()
            while (isActive) {
                delay(1000L)
                val st = _timer.value
                if (st.questId != questId) break
                if (!st.paused) {
                    elapsed++
                    val reachedLocalTarget = elapsed >= target
                    _timer.value = st.copy(elapsedSec = elapsed)
                    if (elapsed % 5L == 0L || reachedLocalTarget) {
                        try {
                            val currentStatus = questDao.getById(questId)?.status
                            val nextStatus = resolvePostTimerStatus(currentStatus, elapsed, target)
                            questDao.updateProgress(questId, elapsed, nextStatus)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            DiagnosticsLogger.warn("QUEST", "Failed to persist quest progress: ${t.message ?: t.javaClass.simpleName}", code = "QUEST_DB_SAVE_ERR")
                        }
                    }
                    notifyState()
                    if (reachedLocalTarget) {
                        DiagnosticsLogger.info(
                            "QUEST",
                            "Local stopwatch met ${q.requiredMin}m target for '${q.title}' - manual Discord verification required",
                            code = "QUEST_LOCAL_TARGET_MET"
                        )
                        _timer.value = ActiveQuestTimer()
                        stopForegroundAndSelf()
                        break
                    }
                }
            }
        }
    }

    private fun stopForegroundAndSelf() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun promote(): Boolean = try {
        val n = buildNotification(_timer.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
        true
    } catch (t: Throwable) {
        DiagnosticsLogger.error(
            "QUEST",
            "Cannot promote quest timer service to foreground: ${t.message ?: t.javaClass.simpleName}",
            code = "QUEST_FGS_PROMOTE_BLOCKED"
        )
        _timer.value = ActiveQuestTimer()
        stopSelf()
        false
    }

    private fun notifyState() {
        runCatching {
            getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(_timer.value))
        }
    }

    private fun buildNotification(t: ActiveQuestTimer): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val pausePi = PendingIntent.getService(this, 11, Intent(this, QuestTimerService::class.java).setAction(ACTION_TOGGLE_PAUSE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stopPi = PendingIntent.getService(this, 12, Intent(this, QuestTimerService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val rem = (t.targetSec - t.elapsedSec).coerceAtLeast(0L)
        val sessionTitle = t.title.ifBlank { getString(phaindcrd.presenceforge.R.string.quest_notif_session_fallback) }
        val statusBody = when {
            rem == 0L -> getString(phaindcrd.presenceforge.R.string.quest_notif_goal_reached)
            t.paused -> getString(phaindcrd.presenceforge.R.string.quest_notif_time_left_paused, (rem / 60).toInt(), (rem % 60).toInt())
            else -> getString(phaindcrd.presenceforge.R.string.quest_notif_time_left, (rem / 60).toInt(), (rem % 60).toInt())
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(phaindcrd.presenceforge.R.string.quest_notif_title, sessionTitle))
            .setContentText(statusBody)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .addAction(
                0,
                getString(
                    if (t.paused) phaindcrd.presenceforge.R.string.quest_notif_action_resume
                    else phaindcrd.presenceforge.R.string.quest_notif_action_pause
                ),
                pausePi
            )
            .addAction(0, getString(phaindcrd.presenceforge.R.string.quest_notif_action_stop), stopPi)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(phaindcrd.presenceforge.R.string.quest_notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    override fun onDestroy() { scope.cancel(); _timer.value = ActiveQuestTimer(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "presenceforge_quest_timer"
        private const val NOTIF_ID = 1002
        const val ACTION_START = "phaindcrd.presenceforge.quest.START"
        const val ACTION_TOGGLE_PAUSE = "phaindcrd.presenceforge.quest.TOGGLE_PAUSE"
        const val ACTION_STOP = "phaindcrd.presenceforge.quest.STOP"
        const val EXTRA_QUEST_ID = "extra_quest_id"
        private val _timer = MutableStateFlow(ActiveQuestTimer())
        val timer: StateFlow<ActiveQuestTimer> = _timer.asStateFlow()

        /**
         * Resolves the post-timer status honestly:
         * - Preserves user-confirmed DONE/CLAIMED states (never downgrades them).
         * - Moves to NEEDS_ATTENTION once local elapsed time meets target (never auto-marks DONE).
         * - Otherwise stays DOING.
         */
        internal fun resolvePostTimerStatus(
            existingStatus: String?,
            elapsedSec: Long,
            targetSec: Long
        ): String {
            val current = QuestStatus.fromKey(existingStatus)
            if (current == QuestStatus.DONE || current == QuestStatus.CLAIMED) {
                return current.name
            }
            return if (elapsedSec >= targetSec.coerceAtLeast(1L)) {
                QuestStatus.NEEDS_ATTENTION.name
            } else {
                QuestStatus.DOING.name
            }
        }

        fun start(context: Context, questId: Long) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, QuestTimerService::class.java).setAction(ACTION_START).putExtra(EXTRA_QUEST_ID, questId)) }
        }
        fun togglePause(context: Context) {
            if (_timer.value.questId <= 0L) return
            val i = Intent(context, QuestTimerService::class.java).setAction(ACTION_TOGGLE_PAUSE)
            val sent = runCatching { context.startService(i); true }.getOrDefault(false)
            if (!sent) {
                runCatching { ContextCompat.startForegroundService(context, i) }
            }
        }
        fun stop(context: Context) {
            val stopIntent = Intent(context, QuestTimerService::class.java).setAction(ACTION_STOP)
            val sent = runCatching { context.startService(stopIntent); true }.getOrDefault(false)
            if (!sent) {
                runCatching { context.stopService(Intent(context, QuestTimerService::class.java)) }
                _timer.value = ActiveQuestTimer()
            }
        }
    }
}
