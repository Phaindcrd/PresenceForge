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
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.db.PresetDao
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.di.FakeEngine
import phaindcrd.presenceforge.di.RealEngine
import phaindcrd.presenceforge.domain.PublishedPresenceSource
import phaindcrd.presenceforge.domain.PublishedSourceKind
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.widget.PresenceGlanceWidget
import javax.inject.Inject

enum class KeeperPublishStatus { OFF, CONNECTING, PUBLISHING, LIVE, CLEARING, PAUSED, ERROR }

data class KeeperSnapshot(
    val running: Boolean = false,
    val paused: Boolean = false,
    val requestedEnabled: Boolean = false,
    val status: KeeperPublishStatus = KeeperPublishStatus.OFF,
    val activeTitle: String = "Off",
    val activeDetails: String = "",
    val statusMessage: String = "",
    val errorKind: EngineErrorKind = EngineErrorKind.NONE,
    val publishedActivity: ActivityModel? = null,
    val publishedSource: PublishedPresenceSource? = null,
    val connectedUser: ConnectedDiscordUser? = null,
    val userLookupState: UserLookupState = UserLookupState.IDLE,
    val isSimulatedMode: Boolean = false
)

@AndroidEntryPoint
class PresenceKeeperService : Service() {
    @Inject @RealEngine lateinit var realEngine: PresenceEngine
    @Inject @FakeEngine lateinit var fakeEngine: PresenceEngine
    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var presetDao: PresetDao
    @Inject lateinit var discordOAuthManager: phaindcrd.presenceforge.domain.DiscordOAuthManager
    @Inject lateinit var json: Json

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var heartbeatJob: Job? = null
    @Volatile private var lastActivity: ActivityModel? = null
    @Volatile private var anchoredActivity: ActivityModel? = null
    @Volatile private var lastSource: PublishedPresenceSource? = null
    @Volatile private var currentPresetIndex = 0
    private lateinit var controller: PresenceSessionController

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (::controller.isInitialized) controller.syncIfNeeded()
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        controller = PresenceSessionController(
            scope = scope,
            json = json,
            engineProvider = {
                val useReal = appPreferences.prefs.first().useRealSdk
                (if (useReal) realEngine else fakeEngine) to useReal
            },
            appIdProvider = { appPreferences.prefs.first().appId },
            isDiscordInstalled = { DiscordSdkAndroidBridge.isDiscordInstalled(this) },
            onPersistShowRp = { enabled -> appPreferences.setShowRichPresence(enabled) },
            onStateChanged = { session -> handleSessionStateChanged(session) },
            gatewayTokenProvider = { appId -> discordOAuthManager.getPresenceAccessToken(appId) },
            onGatewayNote = { note -> DiagnosticsLogger.info("Gateway", note, code = "SDK_GATEWAY") }
        )
        runCatching {
            getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(networkCallback)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!promoteToForeground()) {
            return START_NOT_STICKY
        }
        when (intent?.action) {
            null -> {
                // START_STICKY restart after OS kill: restore saved presence if enabled, otherwise exit cleanly.
                scope.launch {
                    val prefs = runCatching { appPreferences.prefs.first() }.getOrNull()
                    val act = if (prefs?.showRichPresence == true) loadSavedLastActivity() else null
                    val savedSource = if (prefs?.showRichPresence == true) loadSavedPublishedSource() else null
                    if (act != null) {
                        val anchored = anchorSessionTimestamps(act)
                        lastActivity = act
                        anchoredActivity = anchored
                        lastSource = savedSource
                        controller.requestPublish(anchored, force = true, source = savedSource)
                        startHeartbeat()
                    } else {
                        stopForegroundAndSelf()
                    }
                }
            }
            ACTION_PUBLISH -> {
                val raw = intent.getStringExtra(EXTRA_ACTIVITY_JSON)
                val rawSource = intent.getStringExtra(EXTRA_PUBLISHED_SOURCE_JSON)
                val coalesceMs = intent.getLongExtra(EXTRA_COALESCE_MS, 0L)
                val force = intent.getBooleanExtra(EXTRA_FORCE_PUBLISH, true)
                val model = raw?.let { runCatching { json.decodeFromString<ActivityModel>(it) }.getOrNull() }
                val source = rawSource?.let { runCatching { json.decodeFromString<PublishedPresenceSource>(it).sanitized() }.getOrNull() }
                if (model != null) {
                    val anchored = anchorSessionTimestamps(model)
                    val resolvedSource = source ?: PublishedPresenceSource(
                        kind = PublishedSourceKind.MANUAL_DRAFT,
                        profileName = model.name
                    ).sanitized()
                    lastActivity = model
                    anchoredActivity = anchored
                    lastSource = resolvedSource
                    scope.launch {
                        runCatching { appPreferences.setLastActivityJson(raw) }
                        runCatching { appPreferences.setLastPublishedSourceJson(json.encodeToString(resolvedSource)) }
                    }
                    DiagnosticsLogger.markPublishAttempt()
                    controller.requestPublish(anchored, force = force, coalesceDelayMs = coalesceMs, source = resolvedSource)
                    startHeartbeat()
                } else if (!_snapshot.value.running) {
                    stopForegroundAndSelf()
                }
            }
            ACTION_PAUSE -> {
                heartbeatJob?.cancel()
                controller.requestPause()
            }
            ACTION_RESUME -> {
                scope.launch {
                    val act = lastActivity ?: loadSavedLastActivity()
                    val src = lastSource ?: loadSavedPublishedSource()
                    if (act != null) {
                        val anchored = anchorSessionTimestamps(act)
                        lastActivity = act
                        anchoredActivity = anchored
                        lastSource = src
                        controller.requestPublish(anchored, force = true, source = src)
                        startHeartbeat()
                    } else {
                        controller.requestClear()
                    }
                }
            }
            ACTION_CLEAR -> {
                lastActivity = null
                anchoredActivity = null
                lastSource = null
                heartbeatJob?.cancel()
                controller.requestClear()
            }
            ACTION_NEXT_PRESET -> {
                scope.launch {
                    val list = runCatching { presetDao.observeAll().first() }.getOrDefault(emptyList())
                    if (list.isNotEmpty()) {
                        currentPresetIndex = (currentPresetIndex + 1) % list.size
                        val next = list[currentPresetIndex]
                        val decoded = runCatching { json.decodeFromString<ActivityModel>(next.activityJson) }.getOrNull()
                        if (decoded != null) {
                            val anchored = anchorSessionTimestamps(decoded)
                            val src = PublishedPresenceSource(
                                kind = PublishedSourceKind.PRESET,
                                profileName = next.title,
                                presetId = next.id
                            ).sanitized()
                            lastActivity = decoded
                            anchoredActivity = anchored
                            lastSource = src
                            appPreferences.setLastActivityJson(next.activityJson)
                            runCatching { appPreferences.setLastPublishedSourceJson(json.encodeToString(src)) }
                            controller.requestPublish(anchored, force = true, source = src)
                            startHeartbeat()
                            return@launch
                        }
                    }
                    if (!_snapshot.value.running) stopForegroundAndSelf()
                }
            }
            ACTION_FOREGROUND_SYNC -> {
                if (lastActivity != null) {
                    val act = anchoredActivity ?: lastActivity
                    val snap = _snapshot.value
                    if (act != null && snap.requestedEnabled && !snap.paused) {
                        controller.requestPublish(act, force = true, source = lastSource)
                    } else {
                        controller.syncIfNeeded(forceResyncOnConfigChange = true)
                    }
                } else if (!_snapshot.value.running) {
                    stopForegroundAndSelf()
                }
            }
            ACTION_DISCONNECT_GATEWAY -> {
                if (::controller.isInitialized) controller.invalidateGatewayCache()
                scope.launch {
                    runCatching { realEngine.disconnectToken() }
                    if (!_snapshot.value.running) stopForegroundAndSelf()
                }
            }
            ACTION_REFRESH_ACCOUNT -> {
                if (_snapshot.value.status == KeeperPublishStatus.LIVE) {
                    controller.refreshConnectedUser(silentIfFresh = false)
                } else if (!_snapshot.value.running) {
                    stopForegroundAndSelf()
                }
            }
            ACTION_REFRESH_ACCOUNT_IF_STALE -> {
                if (_snapshot.value.status == KeeperPublishStatus.LIVE) {
                    controller.refreshConnectedUser(silentIfFresh = true)
                } else if (!_snapshot.value.running) {
                    stopForegroundAndSelf()
                }
            }
            else -> {
                if (!_snapshot.value.running) stopForegroundAndSelf()
            }
        }
        return START_STICKY
    }

    private suspend fun handleSessionStateChanged(session: PresenceSessionState) {
        val status = when (session.phase) {
            PresencePhase.DISABLED -> KeeperPublishStatus.OFF
            PresencePhase.CONNECTING -> KeeperPublishStatus.CONNECTING
            PresencePhase.PUBLISHING -> KeeperPublishStatus.PUBLISHING
            PresencePhase.PUBLISHED -> KeeperPublishStatus.LIVE
            PresencePhase.CLEARING -> KeeperPublishStatus.CLEARING
            PresencePhase.PAUSED -> KeeperPublishStatus.PAUSED
            PresencePhase.ERROR -> KeeperPublishStatus.ERROR
        }
        val isTerminalError = session.phase == PresencePhase.ERROR && !session.requestedEnabled
        val keepForeground = session.phase != PresencePhase.DISABLED && !isTerminalError
        val paused = session.phase == PresencePhase.PAUSED

        when (session.phase) {
            PresencePhase.PUBLISHED -> {
                DiagnosticsLogger.clearError()
                DiagnosticsLogger.markPublished()
                val modeLabel = if (session.isSimulatedMode) "simulated" else "sdk"
                DiagnosticsLogger.info("FGS", "Presence published ($modeLabel, type=${session.activeActivity?.type?.name}, source=${session.publishedSource?.kind?.name})", code = "PUBLISHED")
            }
            PresencePhase.ERROR -> {
                DiagnosticsLogger.error("FGS", "${session.errorKind}: ${session.statusMessage}", code = session.errorKind.name)
            }
            PresencePhase.DISABLED -> {
                DiagnosticsLogger.info("FGS", "Presence cleared and keeper stopped", code = "CLEARED")
            }
            else -> Unit
        }

        val linkedFallback = if (session.connectedUser == null && !session.isSimulatedMode) {
            runCatching { appPreferences.prefs.first().activeLinkedDiscordUser }.getOrNull()
        } else null
        val effectiveUser = session.connectedUser ?: linkedFallback

        val snap = KeeperSnapshot(
            running = keepForeground,
            paused = paused,
            requestedEnabled = session.requestedEnabled,
            status = status,
            activeTitle = when (status) {
                KeeperPublishStatus.OFF -> getString(R.string.status_disconnected)
                KeeperPublishStatus.PAUSED -> getString(R.string.status_paused)
                KeeperPublishStatus.CONNECTING -> getString(R.string.status_connecting)
                KeeperPublishStatus.PUBLISHING -> getString(R.string.status_publishing)
                KeeperPublishStatus.CLEARING -> getString(R.string.status_clearing)
                KeeperPublishStatus.ERROR -> getString(R.string.notif_status_error)
                KeeperPublishStatus.LIVE -> session.publishedSource?.profileName?.ifBlank { null }
                    ?: session.activeActivity?.name?.ifBlank { session.activeActivity.type.label }
                    ?: getString(R.string.preview_badge_live)
            },
            activeDetails = if (status == KeeperPublishStatus.LIVE) session.activeActivity?.details.orEmpty() else session.statusMessage,
            statusMessage = session.statusMessage,
            errorKind = session.errorKind,
            publishedActivity = session.activeActivity,
            publishedSource = session.publishedSource,
            connectedUser = effectiveUser,
            userLookupState = if (effectiveUser != null) UserLookupState.LOADED else session.userLookupState,
            isSimulatedMode = session.isSimulatedMode
        )
        _snapshot.value = snap

        scope.launch {
            runCatching { PresenceGlanceWidget().updateAll(this@PresenceKeeperService) }
            runCatching { TileService.requestListeningState(this@PresenceKeeperService, ComponentName(this@PresenceKeeperService, PresenceTileService::class.java)) }
        }

        if (keepForeground) {
            runCatching {
                getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(snap))
            }
        } else {
            stopForegroundAndSelf()
        }
    }

    private fun stopForegroundAndSelf() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private suspend fun loadSavedLastActivity(): ActivityModel? {
        val raw = runCatching { appPreferences.prefs.first().lastActivityJson }.getOrDefault("")
        return if (raw.isBlank()) null else runCatching { json.decodeFromString<ActivityModel>(raw) }.getOrNull()
    }

    private suspend fun loadSavedPublishedSource(): PublishedPresenceSource? {
        val raw = runCatching { appPreferences.prefs.first().lastPublishedSourceJson }.getOrDefault("")
        return if (raw.isBlank()) null else runCatching { json.decodeFromString<PublishedPresenceSource>(raw).sanitized() }.getOrNull()
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                val act = anchoredActivity ?: lastActivity ?: break
                val ms = if (act.timeMode == TimeMode.LOOPING) {
                    ((act.durationSec ?: 120L).coerceAtLeast(30L) * 1000L)
                } else {
                    120_000L
                }
                delay(ms)
                val snap = _snapshot.value
                val currentAct = anchoredActivity ?: lastActivity
                if (!snap.paused && snap.requestedEnabled && snap.status == KeeperPublishStatus.LIVE && currentAct != null) {
                    controller.requestPublish(currentAct, force = true, source = lastSource)
                }
            }
        }
    }

    private fun promoteToForeground(): Boolean = try {
        val n = buildNotification(_snapshot.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
        true
    } catch (t: Throwable) {
        DiagnosticsLogger.error(
            "FGS",
            "Cannot promote presence service to foreground: ${t.message ?: t.javaClass.simpleName}",
            code = "FGS_PROMOTE_BLOCKED"
        )
        _snapshot.value = KeeperSnapshot(
            running = false,
            status = KeeperPublishStatus.ERROR,
            statusMessage = t.message ?: "Foreground service start blocked by OS",
            errorKind = EngineErrorKind.NONE
        )
        stopSelf()
        false
    }

    private fun buildNotification(snap: KeeperSnapshot): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val userSuffix = snap.connectedUser?.formattedLabel?.let { " · $it" }.orEmpty()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("PresenceForge · ${snap.activeTitle}$userSuffix")
            .setContentText(snap.activeDetails.ifBlank { snap.statusMessage.ifBlank { "Rich Presence" } })
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .addAction(0, getString(if (snap.paused) R.string.notif_action_resume else R.string.notif_action_pause), actionPi(if (snap.paused) ACTION_RESUME else ACTION_PAUSE, 1))
            .addAction(0, getString(R.string.notif_action_clear), actionPi(ACTION_CLEAR, 2))
            .addAction(0, getString(R.string.notif_action_next), actionPi(ACTION_NEXT_PRESET, 3))
            .build()
    }

    private fun actionPi(action: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, PresenceKeeperService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(networkCallback) }
        if (::controller.isInitialized) controller.cancelAll()
        heartbeatJob?.cancel()
        if (_snapshot.value.running) {
            _snapshot.value = KeeperSnapshot()
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "presenceforge_keeper"
        const val NOTIF_ID = 4201
        const val ACTION_PUBLISH = "phaindcrd.presenceforge.action.PUBLISH"
        const val ACTION_PAUSE = "phaindcrd.presenceforge.action.PAUSE"
        const val ACTION_RESUME = "phaindcrd.presenceforge.action.RESUME"
        const val ACTION_CLEAR = "phaindcrd.presenceforge.action.CLEAR"
        const val ACTION_NEXT_PRESET = "phaindcrd.presenceforge.action.NEXT_PRESET"
        const val ACTION_FOREGROUND_SYNC = "phaindcrd.presenceforge.action.FOREGROUND_SYNC"
        const val ACTION_DISCONNECT_GATEWAY = "phaindcrd.presenceforge.action.DISCONNECT_GATEWAY"
        const val ACTION_REFRESH_ACCOUNT = "phaindcrd.presenceforge.action.REFRESH_ACCOUNT"
        const val ACTION_REFRESH_ACCOUNT_IF_STALE = "phaindcrd.presenceforge.action.REFRESH_ACCOUNT_IF_STALE"
        const val EXTRA_ACTIVITY_JSON = "extra_activity_json"
        const val EXTRA_PUBLISHED_SOURCE_JSON = "extra_published_source_json"
        const val EXTRA_COALESCE_MS = "extra_coalesce_ms"
        const val EXTRA_FORCE_PUBLISH = "extra_force_publish"

        private val _snapshot = MutableStateFlow(KeeperSnapshot())
        val snapshot: StateFlow<KeeperSnapshot> = _snapshot.asStateFlow()

        internal fun anchorSessionTimestamps(
            model: ActivityModel,
            nowSec: Long = System.currentTimeMillis() / 1000L
        ): ActivityModel = when (model.timeMode) {
            TimeMode.COUNT_UP_NOW -> if (model.startEpoch != null && model.startEpoch!! > 0L) model else model.copy(startEpoch = nowSec)
            TimeMode.COUNTDOWN_DURATION -> if (model.endEpoch != null && model.endEpoch!! > 0L) model else model.copy(
                endEpoch = nowSec + (model.durationSec ?: 600L).coerceAtLeast(1L)
            )
            else -> model
        }

        fun startPublish(
            context: Context,
            activityJson: String,
            coalesceMs: Long = 0L,
            force: Boolean = true,
            publishedSourceJson: String? = null
        ): Boolean {
            val i = Intent(context, PresenceKeeperService::class.java)
                .setAction(ACTION_PUBLISH)
                .putExtra(EXTRA_ACTIVITY_JSON, activityJson)
                .putExtra(EXTRA_COALESCE_MS, coalesceMs)
                .putExtra(EXTRA_FORCE_PUBLISH, force)
                .apply {
                    if (!publishedSourceJson.isNullOrBlank()) {
                        putExtra(EXTRA_PUBLISHED_SOURCE_JSON, publishedSourceJson)
                    }
                }
            return runCatching {
                ContextCompat.startForegroundService(context, i)
                true
            }.onFailure { err ->
                DiagnosticsLogger.error("FGS", "Cannot start presence service: ${err.message ?: err.javaClass.simpleName}", code = "FGS_START_BLOCKED")
            }.getOrDefault(false)
        }

        fun sendAction(context: Context, action: String): Boolean {
            val isRunning = _snapshot.value.running
            if (!isRunning) {
                when (action) {
                    ACTION_CLEAR -> {
                        _snapshot.value = KeeperSnapshot()
                        return true
                    }
                    ACTION_PAUSE,
                    ACTION_FOREGROUND_SYNC,
                    ACTION_REFRESH_ACCOUNT,
                    ACTION_REFRESH_ACCOUNT_IF_STALE,
                    ACTION_DISCONNECT_GATEWAY -> return true
                }
            }
            val i = Intent(context, PresenceKeeperService::class.java).setAction(action)
            if (isRunning) {
                val sent = runCatching {
                    context.startService(i)
                    true
                }.getOrDefault(false)
                if (sent) return true
            }
            return runCatching {
                ContextCompat.startForegroundService(context, i)
                true
            }.onFailure { err ->
                DiagnosticsLogger.error("FGS", "Cannot send $action to presence service: ${err.message ?: err.javaClass.simpleName}", code = "FGS_ACTION_BLOCKED")
            }.getOrDefault(false)
        }
    }
}
