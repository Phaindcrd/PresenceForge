package phaindcrd.presenceforge.service

import android.app.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.MainActivity
import phaindcrd.presenceforge.data.db.PresetDao
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.di.FakeEngine
import phaindcrd.presenceforge.di.RealEngine
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.widget.PresenceGlanceWidget
import javax.inject.Inject
import kotlin.math.min

enum class KeeperPublishStatus { OFF, PUBLISHING, LIVE, PAUSED, ERROR }

data class KeeperSnapshot(
    val running: Boolean = false,
    val paused: Boolean = false,
    val status: KeeperPublishStatus = KeeperPublishStatus.OFF,
    val activeTitle: String = "Off",
    val activeDetails: String = "",
    val statusMessage: String = "",
    val errorKind: EngineErrorKind = EngineErrorKind.NONE,
    val publishedActivity: ActivityModel? = null,
    val connectedUser: ConnectedDiscordUser? = null,
    val isSimulatedMode: Boolean = false
)

@AndroidEntryPoint
class PresenceKeeperService : Service() {
    @Inject @RealEngine lateinit var realEngine: PresenceEngine
    @Inject @FakeEngine lateinit var fakeEngine: PresenceEngine
    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var presetDao: PresetDao
    @Inject lateinit var json: Json

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var heartbeatJob: Job? = null
    private var backoffJob: Job? = null
    private var lastActivity: ActivityModel? = null
    private var lastPublishedSignature: String? = null
    private var initializedAppId: Long = 0L
    private var isPaused = false
    private var currentPresetIndex = 0
    private var backoffSec = 2L

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch {
                val act = lastActivity
                if (!isPaused && act != null) publishInternal(act, force = true)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        runCatching { getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(networkCallback) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground()
        when (intent?.action) {
            ACTION_PUBLISH -> {
                val raw = intent.getStringExtra(EXTRA_ACTIVITY_JSON)
                val model = raw?.let { runCatching { json.decodeFromString<ActivityModel>(it) }.getOrNull() }
                if (model != null && raw != null) {
                    isPaused = false
                    lastActivity = model
                    scope.launch {
                        appPreferences.setLastActivityJson(raw)
                        appPreferences.setShowRichPresence(true)
                        publishInternal(model, force = false)
                        startHeartbeat()
                    }
                }
            }
            ACTION_PAUSE -> {
                isPaused = true; heartbeatJob?.cancel(); backoffJob?.cancel()
                scope.launch {
                    activeEngine().clear()
                    lastPublishedSignature = null
                    updateSnapshot(running = true, paused = true, status = KeeperPublishStatus.PAUSED, msg = "", published = null, user = null)
                }
            }
            ACTION_RESUME -> {
                isPaused = false
                scope.launch {
                    val act = lastActivity ?: loadSavedLastActivity()
                    if (act != null) {
                        lastActivity = act
                        appPreferences.setShowRichPresence(true)
                        publishInternal(act, force = true)
                        startHeartbeat()
                    } else {
                        updateSnapshot(running = false, paused = false, status = KeeperPublishStatus.OFF, msg = "", published = null, user = null)
                        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
                    }
                }
            }
            ACTION_CLEAR -> {
                isPaused = false; lastActivity = null; lastPublishedSignature = null
                heartbeatJob?.cancel(); backoffJob?.cancel()
                scope.launch {
                    activeEngine().clear()
                    appPreferences.setShowRichPresence(false)
                    updateSnapshot(running = false, paused = false, status = KeeperPublishStatus.OFF, msg = "", published = null, user = null)
                    stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
                }
            }
            ACTION_NEXT_PRESET -> {
                scope.launch {
                    val list = presetDao.observeAll().first()
                    if (list.isNotEmpty()) {
                        currentPresetIndex = (currentPresetIndex + 1) % list.size
                        val next = list[currentPresetIndex]
                        val decoded = runCatching { json.decodeFromString<ActivityModel>(next.activityJson) }.getOrNull()
                        if (decoded != null) {
                            isPaused = false; lastActivity = decoded
                            appPreferences.setLastActivityJson(next.activityJson)
                            appPreferences.setShowRichPresence(true)
                            publishInternal(decoded, force = true); startHeartbeat()
                        }
                    }
                }
            }
            ACTION_FOREGROUND_SYNC -> {
                scope.launch {
                    val act = lastActivity
                    if (!isPaused && act != null) publishInternal(act, force = true)
                }
            }
        }
        return START_STICKY
    }

    private suspend fun activeEngine(): PresenceEngine = if (appPreferences.prefs.first().useRealSdk) realEngine else fakeEngine

    private suspend fun loadSavedLastActivity(): ActivityModel? {
        val raw = appPreferences.prefs.first().lastActivityJson
        return if (raw.isBlank()) null else runCatching { json.decodeFromString<ActivityModel>(raw) }.getOrNull()
    }

    private suspend fun publishInternal(activity: ActivityModel, force: Boolean) {
        val sig = json.encodeToString(activity)
        if (!force && sig == lastPublishedSignature && _snapshot.value.status == KeeperPublishStatus.LIVE) return

        val prefs = appPreferences.prefs.first()
        val simulated = !prefs.useRealSdk
        if (prefs.appId <= 0L) {
            failWith("Application ID not set", EngineErrorKind.INVALID_APP_ID, simulated)
            return
        }
        if (prefs.useRealSdk && !DiscordSdkAndroidBridge.isDiscordInstalled(this)) {
            failWith("Discord app (com.discord) not installed", EngineErrorKind.DISCORD_NOT_INSTALLED, simulated)
            return
        }

        updateSnapshot(
            running = true, paused = false, status = KeeperPublishStatus.PUBLISHING,
            msg = "", published = _snapshot.value.publishedActivity,
            user = _snapshot.value.connectedUser, simulated = simulated
        )

        val engine = if (prefs.useRealSdk) realEngine else fakeEngine
        val needsInit = engine.state.value is EngineState.Uninitialized ||
            engine.state.value is EngineState.Error ||
            initializedAppId != prefs.appId
        if (needsInit) {
            engine.init(prefs.appId)
            val afterInit = engine.state.value
            if (afterInit is EngineState.Error) {
                failWith(afterInit.message, afterInit.kind, simulated)
                return
            }
            initializedAppId = prefs.appId
        }

        when (val res = engine.publish(activity)) {
            is EngineResult.Success -> {
                backoffSec = 2L; backoffJob?.cancel(); lastPublishedSignature = sig
                DiagnosticsLogger.clearError()
                val connectedUser = if (prefs.useRealSdk) engine.fetchConnectedUser() else null
                DiagnosticsLogger.info("FGS", "Published: ${activity.name.ifBlank { activity.type.label }}")
                updateSnapshot(
                    running = true, paused = false, status = KeeperPublishStatus.LIVE,
                    msg = res.message, published = activity, user = connectedUser, simulated = simulated
                )
            }
            is EngineResult.Failure -> {
                failWith(res.message, res.kind, simulated)
                if (res.retryable) scheduleBackoff(activity, res.retryAfterSec)
            }
        }
    }

    private suspend fun failWith(msg: String, kind: EngineErrorKind, simulated: Boolean) {
        DiagnosticsLogger.error("FGS", "$kind: $msg")
        updateSnapshot(
            running = true, paused = false, status = KeeperPublishStatus.ERROR,
            msg = msg, errorKind = kind, published = null, user = null, simulated = simulated
        )
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && !isPaused) {
                val act = lastActivity ?: break
                val ms = if (act.timeMode == TimeMode.LOOPING) ((act.durationSec ?: 120L).coerceAtLeast(30L) * 1000L) else 120_000L
                delay(ms)
                if (!isPaused && lastActivity != null) publishInternal(lastActivity!!, force = true)
            }
        }
    }

    private fun scheduleBackoff(activity: ActivityModel, retryAfterSec: Float) {
        backoffJob?.cancel()
        val waitSec = maxOf(backoffSec, retryAfterSec.toLong()).coerceAtMost(60L)
        backoffSec = min(backoffSec * 2L, 60L)
        backoffJob = scope.launch { delay(waitSec * 1000L); if (!isPaused) publishInternal(activity, true) }
    }

    private suspend fun updateSnapshot(
        running: Boolean,
        paused: Boolean,
        status: KeeperPublishStatus,
        msg: String,
        errorKind: EngineErrorKind = EngineErrorKind.NONE,
        published: ActivityModel?,
        user: ConnectedDiscordUser?,
        simulated: Boolean = false
    ) {
        val snap = KeeperSnapshot(
            running = running,
            paused = paused,
            status = status,
            activeTitle = when (status) {
                KeeperPublishStatus.OFF -> "Off"
                KeeperPublishStatus.PAUSED -> "Paused"
                KeeperPublishStatus.PUBLISHING -> "Connecting…"
                KeeperPublishStatus.ERROR -> "Error"
                KeeperPublishStatus.LIVE -> published?.name?.ifBlank { published.type.label } ?: "Live"
            },
            activeDetails = if (status == KeeperPublishStatus.LIVE) published?.details.orEmpty() else msg,
            statusMessage = msg,
            errorKind = errorKind,
            publishedActivity = published,
            connectedUser = user,
            isSimulatedMode = simulated
        )
        _snapshot.value = snap
        if (running) getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(snap))
        runCatching { PresenceGlanceWidget().updateAll(this@PresenceKeeperService) }
        runCatching { TileService.requestListeningState(this@PresenceKeeperService, ComponentName(this@PresenceKeeperService, PresenceTileService::class.java)) }
    }

    private fun promoteToForeground() {
        val n = buildNotification(_snapshot.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIF_ID, n)
    }

    private fun buildNotification(snap: KeeperSnapshot): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val userSuffix = snap.connectedUser?.formattedLabel?.let { " · $it" }.orEmpty()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("PresenceForge · ${snap.activeTitle}$userSuffix")
            .setContentText(snap.activeDetails.ifBlank { snap.statusMessage.ifBlank { "Rich Presence" } })
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, if (snap.paused) "Resume" else "Pause", actionPi(if (snap.paused) ACTION_RESUME else ACTION_PAUSE, 1))
            .addAction(0, "Clear", actionPi(ACTION_CLEAR, 2))
            .addAction(0, "Next", actionPi(ACTION_NEXT_PRESET, 3))
            .build()
    }

    private fun actionPi(action: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, PresenceKeeperService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Rich Presence Session", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(networkCallback) }
        scope.cancel(); _snapshot.value = KeeperSnapshot(); super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "presenceforge_keeper"
        private const val NOTIF_ID = 1001
        const val ACTION_PUBLISH = "phaindcrd.presenceforge.action.PUBLISH"
        const val ACTION_PAUSE = "phaindcrd.presenceforge.action.PAUSE"
        const val ACTION_RESUME = "phaindcrd.presenceforge.action.RESUME"
        const val ACTION_CLEAR = "phaindcrd.presenceforge.action.CLEAR"
        const val ACTION_NEXT_PRESET = "phaindcrd.presenceforge.action.NEXT_PRESET"
        const val ACTION_FOREGROUND_SYNC = "phaindcrd.presenceforge.action.FOREGROUND_SYNC"
        const val EXTRA_ACTIVITY_JSON = "extra_activity_json"

        private val _snapshot = MutableStateFlow(KeeperSnapshot())
        val snapshot: StateFlow<KeeperSnapshot> = _snapshot.asStateFlow()

        fun startPublish(context: Context, activityJson: String) {
            val i = Intent(context, PresenceKeeperService::class.java).apply { action = ACTION_PUBLISH; putExtra(EXTRA_ACTIVITY_JSON, activityJson) }
            runCatching { ContextCompat.startForegroundService(context, i) }
                .onFailure { DiagnosticsLogger.error("FGS", "startForegroundService blocked: ${it.message}") }
        }

        fun sendAction(context: Context, action: String) {
            val i = Intent(context, PresenceKeeperService::class.java).setAction(action)
            runCatching { ContextCompat.startForegroundService(context, i) }
                .onFailure { DiagnosticsLogger.error("FGS", "FGS action $action blocked: ${it.message}") }
        }
    }
}
