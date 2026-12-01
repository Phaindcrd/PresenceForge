package phaindcrd.presenceforge.service

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.engine.*
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min

enum class PresencePhase {
    DISABLED,
    CONNECTING,
    PUBLISHING,
    PUBLISHED,
    CLEARING,
    PAUSED,
    ERROR
}

data class PresenceSessionState(
    val requestedEnabled: Boolean = false,
    val phase: PresencePhase = PresencePhase.DISABLED,
    val activeActivity: ActivityModel? = null,
    val connectedUser: ConnectedDiscordUser? = null,
    val statusMessage: String = "",
    val errorKind: EngineErrorKind = EngineErrorKind.NONE,
    val isSimulatedMode: Boolean = false,
    val retryAttempt: Int = 0
)

/**
 * Single source of truth and deterministic state machine for Show Rich Presence.
 *
 * Guarantees:
 * - Separates user intent (`requestedEnabled`) from actual SDK lifecycle (`phase`).
 * - Monotonic sequence (`opSeq`) + cancellation of previous `activeOpJob` ensures rapid
 *   On -> Off -> On toggles never allow a stale coroutine to overwrite newer state.
 * - Bounded exponential backoff (`maxRetries`) prevents endless reconnect loops.
 */
class PresenceSessionController(
    private val scope: CoroutineScope,
    private val json: Json,
    private val engineProvider: suspend () -> Pair<PresenceEngine, Boolean>,
    private val appIdProvider: suspend () -> Long,
    private val isDiscordInstalled: () -> Boolean,
    private val onPersistShowRp: suspend (Boolean) -> Unit = {},
    private val onStateChanged: suspend (PresenceSessionState) -> Unit = {},
    private val maxRetries: Int = DEFAULT_MAX_RETRIES,
    private val baseBackoffMs: Long = DEFAULT_BASE_BACKOFF_MS,
    private val maxBackoffMs: Long = DEFAULT_MAX_BACKOFF_MS
) {
    private val _state = MutableStateFlow(PresenceSessionState())
    val state: StateFlow<PresenceSessionState> = _state.asStateFlow()

    private val opSeq = AtomicLong(0L)
    private var activeOpJob: Job? = null
    private var backoffJob: Job? = null
    private var initializedAppId: Long = 0L
    private var lastEngine: PresenceEngine? = null
    private var lastPublishedSignature: String? = null
    private var lastRequestedActivity: ActivityModel? = null

    fun requestPublish(activity: ActivityModel, force: Boolean = false) {
        lastRequestedActivity = activity
        backoffJob?.cancel()
        activeOpJob?.cancel()
        val seq = opSeq.incrementAndGet()

        activeOpJob = scope.launch {
            runPublishSequence(seq, activity, force = force, retryAttempt = 0)
        }
    }

    fun requestClear() {
        lastRequestedActivity = null
        lastPublishedSignature = null
        backoffJob?.cancel()
        activeOpJob?.cancel()
        val seq = opSeq.incrementAndGet()

        activeOpJob = scope.launch {
            val prev = _state.value
            if (prev.phase == PresencePhase.DISABLED && !prev.requestedEnabled) {
                onPersistShowRp(false)
                return@launch
            }
            emitIfCurrent(
                seq,
                prev.copy(
                    requestedEnabled = false,
                    phase = PresencePhase.CLEARING,
                    statusMessage = "",
                    errorKind = EngineErrorKind.NONE,
                    retryAttempt = 0
                )
            )
            val (engine, simulated) = runCatching { engineProvider() }.getOrElse {
                emitIfCurrent(seq, PresenceSessionState(requestedEnabled = false, phase = PresencePhase.DISABLED))
                onPersistShowRp(false)
                return@launch
            }
            runCatching { engine.clear() }
            if (seq != opSeq.get()) return@launch
            onPersistShowRp(false)
            emitIfCurrent(
                seq,
                PresenceSessionState(
                    requestedEnabled = false,
                    phase = PresencePhase.DISABLED,
                    isSimulatedMode = simulated
                )
            )
        }
    }

    fun requestPause() {
        backoffJob?.cancel()
        activeOpJob?.cancel()
        val seq = opSeq.incrementAndGet()

        activeOpJob = scope.launch {
            val (engine, simulated) = engineProvider()
            runCatching { engine.clear() }
            if (seq != opSeq.get()) return@launch
            lastPublishedSignature = null
            emitIfCurrent(
                seq,
                _state.value.copy(
                    requestedEnabled = false,
                    phase = PresencePhase.PAUSED,
                    activeActivity = null,
                    connectedUser = null,
                    statusMessage = "",
                    errorKind = EngineErrorKind.NONE,
                    isSimulatedMode = simulated,
                    retryAttempt = 0
                )
            )
        }
    }

    fun syncIfNeeded() {
        val current = _state.value
        val act = lastRequestedActivity ?: return
        if (!current.requestedEnabled || current.phase == PresencePhase.PAUSED) return
        // Avoid redundant RPC republish when already cleanly LIVE with the exact same activity.
        val sig = json.encodeToString(act)
        if (current.phase == PresencePhase.PUBLISHED && sig == lastPublishedSignature) return
        requestPublish(act, force = true)
    }

    fun cancelAll() {
        opSeq.incrementAndGet()
        backoffJob?.cancel()
        activeOpJob?.cancel()
    }

    private suspend fun runPublishSequence(
        seq: Long,
        activity: ActivityModel,
        force: Boolean,
        retryAttempt: Int
    ) {
        val sig = json.encodeToString(activity)
        val current = _state.value
        if (!force && sig == lastPublishedSignature && current.phase == PresencePhase.PUBLISHED && current.requestedEnabled) {
            return
        }

        val appId = appIdProvider()
        val (engine, useRealSdk) = engineProvider()
        val simulated = !useRealSdk

        if (appId <= 0L) {
            onPersistShowRp(false)
            emitIfCurrent(
                seq,
                PresenceSessionState(
                    requestedEnabled = false,
                    phase = PresencePhase.ERROR,
                    statusMessage = "Application ID not set",
                    errorKind = EngineErrorKind.INVALID_APP_ID,
                    isSimulatedMode = simulated
                )
            )
            return
        }

        if (useRealSdk && !isDiscordInstalled()) {
            onPersistShowRp(false)
            emitIfCurrent(
                seq,
                PresenceSessionState(
                    requestedEnabled = false,
                    phase = PresencePhase.ERROR,
                    statusMessage = "Discord app (com.discord) not installed",
                    errorKind = EngineErrorKind.DISCORD_NOT_INSTALLED,
                    isSimulatedMode = false
                )
            )
            return
        }

        val needsInit = lastEngine !== engine ||
            engine.state.value is EngineState.Uninitialized ||
            engine.state.value is EngineState.Error ||
            initializedAppId != appId

        if (needsInit) {
            emitIfCurrent(
                seq,
                _state.value.copy(
                    requestedEnabled = true,
                    phase = PresencePhase.CONNECTING,
                    statusMessage = "",
                    errorKind = EngineErrorKind.NONE,
                    isSimulatedMode = simulated,
                    retryAttempt = retryAttempt
                )
            )
            engine.init(appId)
            if (seq != opSeq.get()) return
            val afterInit = engine.state.value
            if (afterInit is EngineState.Error) {
                emitIfCurrent(
                    seq,
                    PresenceSessionState(
                        requestedEnabled = false,
                        phase = PresencePhase.ERROR,
                        statusMessage = afterInit.message,
                        errorKind = afterInit.kind,
                        isSimulatedMode = simulated
                    )
                )
                return
            }
            initializedAppId = appId
            lastEngine = engine
        }

        emitIfCurrent(
            seq,
            _state.value.copy(
                requestedEnabled = true,
                phase = PresencePhase.PUBLISHING,
                statusMessage = "",
                errorKind = EngineErrorKind.NONE,
                isSimulatedMode = simulated,
                retryAttempt = retryAttempt
            )
        )

        val result = try {
            engine.publish(activity)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            EngineResult.Failure(t.message ?: "Unexpected publish error", kind = EngineErrorKind.SDK_ERROR)
        }
        if (seq != opSeq.get()) return

        when (result) {
            is EngineResult.Success -> {
                lastPublishedSignature = sig
                val user = if (useRealSdk) runCatching { engine.fetchConnectedUser() }.getOrNull() else null
                if (seq != opSeq.get()) return
                onPersistShowRp(true)
                emitIfCurrent(
                    seq,
                    PresenceSessionState(
                        requestedEnabled = true,
                        phase = PresencePhase.PUBLISHED,
                        activeActivity = activity,
                        connectedUser = user,
                        statusMessage = result.message,
                        errorKind = EngineErrorKind.NONE,
                        isSimulatedMode = simulated,
                        retryAttempt = 0
                    )
                )
            }
            is EngineResult.Failure -> {
                val canRetry = result.retryable && retryAttempt < maxRetries
                emitIfCurrent(
                    seq,
                    PresenceSessionState(
                        requestedEnabled = canRetry,
                        phase = PresencePhase.ERROR,
                        activeActivity = null,
                        connectedUser = null,
                        statusMessage = result.message,
                        errorKind = result.kind,
                        isSimulatedMode = simulated,
                        retryAttempt = retryAttempt
                    )
                )
                if (canRetry) {
                    scheduleBoundedRetry(seq, activity, retryAttempt + 1, result.retryAfterSec)
                } else {
                    onPersistShowRp(false)
                }
            }
        }
    }

    private fun scheduleBoundedRetry(seq: Long, activity: ActivityModel, nextAttempt: Int, retryAfterSec: Float) {
        backoffJob?.cancel()
        val expMs = baseBackoffMs * (1L shl (nextAttempt - 1).coerceAtMost(4))
        val hintMs = (retryAfterSec * 1000f).toLong()
        val waitMs = min(maxOf(expMs, hintMs), maxBackoffMs)
        backoffJob = scope.launch {
            delay(waitMs)
            if (seq != opSeq.get()) return@launch
            runPublishSequence(seq, activity, force = true, retryAttempt = nextAttempt)
        }
    }

    private suspend fun emitIfCurrent(seq: Long, next: PresenceSessionState) {
        if (seq != opSeq.get()) return
        _state.value = next
        onStateChanged(next)
    }

    companion object {
        const val DEFAULT_MAX_RETRIES = 3
        const val DEFAULT_BASE_BACKOFF_MS = 2_000L
        const val DEFAULT_MAX_BACKOFF_MS = 30_000L
    }
}
