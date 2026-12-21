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

enum class UserLookupState {
    IDLE,
    LOADING,
    LOADED,
    UNAVAILABLE
}

data class PresenceSessionState(
    val requestedEnabled: Boolean = false,
    val phase: PresencePhase = PresencePhase.DISABLED,
    val activeActivity: ActivityModel? = null,
    val connectedUser: ConnectedDiscordUser? = null,
    val userLookupState: UserLookupState = UserLookupState.IDLE,
    val statusMessage: String = "",
    val errorKind: EngineErrorKind = EngineErrorKind.NONE,
    val isSimulatedMode: Boolean = false,
    val retryAttempt: Int = 0
)

/**
 * Single source of truth and deterministic state machine for Show Rich Presence.
 *
 * Key guarantees:
 * - Latest-wins coalescing (`coalesceDelayMs`) prevents spamming Discord RPC during rapid type/field switches.
 * - `fetchConnectedUser()` runs asynchronously after `PUBLISHED` is confirmed and is cached for 30s per App ID,
 *   so slow IPC user lookups never delay `Playing -> Listening -> Competing -> Watching` transitions.
 * - Monotonic sequence (`opSeq`) guarantees callbacks from older sessions never overwrite newer state.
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
    private val maxBackoffMs: Long = DEFAULT_MAX_BACKOFF_MS,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val _state = MutableStateFlow(PresenceSessionState())
    val state: StateFlow<PresenceSessionState> = _state.asStateFlow()

    private val opSeq = AtomicLong(0L)
    private var activeOpJob: Job? = null
    private var userLookupJob: Job? = null
    private var backoffJob: Job? = null
    private var initializedAppId: Long = 0L
    private var lastEngine: PresenceEngine? = null
    private var lastPublishedSignature: String? = null
    private var lastRequestedActivity: ActivityModel? = null
    private var cachedUserAppId: Long = 0L
    private var cachedUser: ConnectedDiscordUser? = null
    private var cachedUserAtMs: Long = 0L

    fun requestPublish(activity: ActivityModel, force: Boolean = false, coalesceDelayMs: Long = 0L) {
        lastRequestedActivity = activity
        backoffJob?.cancel()
        activeOpJob?.cancel()
        val seq = opSeq.incrementAndGet()

        activeOpJob = scope.launch {
            if (coalesceDelayMs > 0L) {
                delay(coalesceDelayMs)
                if (seq != opSeq.get()) return@launch
            }
            runPublishSequence(seq, activity, force = force, retryAttempt = 0)
        }
    }

    fun requestClear() {
        lastRequestedActivity = null
        lastPublishedSignature = null
        backoffJob?.cancel()
        userLookupJob?.cancel()
        activeOpJob?.cancel()
        val seq = opSeq.incrementAndGet()

        activeOpJob = scope.launch {
            val prev = _state.value
            if (prev.phase == PresencePhase.DISABLED && !prev.requestedEnabled) {
                if (seq != opSeq.get()) return@launch
                onPersistShowRp(false)
                emitIfCurrent(
                    seq,
                    PresenceSessionState(
                        requestedEnabled = false,
                        phase = PresencePhase.DISABLED,
                        isSimulatedMode = prev.isSimulatedMode
                    )
                )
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
            val enginePair = try {
                engineProvider()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (seq != opSeq.get()) return@launch
                onPersistShowRp(false)
                emitIfCurrent(seq, PresenceSessionState(requestedEnabled = false, phase = PresencePhase.DISABLED))
                return@launch
            }
            val (engine, useRealSdk) = enginePair
            try {
                engine.clear()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
            }
            if (seq != opSeq.get()) return@launch
            onPersistShowRp(false)
            emitIfCurrent(
                seq,
                PresenceSessionState(
                    requestedEnabled = false,
                    phase = PresencePhase.DISABLED,
                    userLookupState = UserLookupState.IDLE,
                    isSimulatedMode = !useRealSdk
                )
            )
        }
    }

    fun requestPause() {
        backoffJob?.cancel()
        userLookupJob?.cancel()
        activeOpJob?.cancel()
        val seq = opSeq.incrementAndGet()

        activeOpJob = scope.launch {
            val enginePair = try {
                engineProvider()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
            if (enginePair != null) {
                try {
                    enginePair.first.clear()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                }
            }
            if (seq != opSeq.get()) return@launch
            lastPublishedSignature = null
            emitIfCurrent(
                seq,
                _state.value.copy(
                    requestedEnabled = false,
                    phase = PresencePhase.PAUSED,
                    activeActivity = null,
                    connectedUser = null,
                    userLookupState = UserLookupState.IDLE,
                    statusMessage = "",
                    errorKind = EngineErrorKind.NONE,
                    isSimulatedMode = !(enginePair?.second ?: !_state.value.isSimulatedMode),
                    retryAttempt = 0
                )
            )
        }
    }

    fun syncIfNeeded(forceResyncOnConfigChange: Boolean = true) {
        val current = _state.value
        val act = lastRequestedActivity ?: return
        if (!current.requestedEnabled || current.phase == PresencePhase.PAUSED) return
        if (current.phase == PresencePhase.CONNECTING || current.phase == PresencePhase.PUBLISHING || current.phase == PresencePhase.CLEARING) {
            return
        }
        val seq = opSeq.get()
        scope.launch {
            val appId = try {
                appIdProvider()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                return@launch
            }
            val (_, useRealSdk) = try {
                engineProvider()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                return@launch
            }
            if (seq != opSeq.get()) return@launch
            val sig = buildSignature(act, appId, useRealSdk)
            val latest = _state.value
            if (latest.phase == PresencePhase.PUBLISHED && sig == lastPublishedSignature && (!forceResyncOnConfigChange || initializedAppId == appId)) {
                return@launch
            }
            requestPublish(act, force = true)
        }
    }

    fun cancelAll() {
        opSeq.incrementAndGet()
        backoffJob?.cancel()
        userLookupJob?.cancel()
        activeOpJob?.cancel()
    }

    private fun buildSignature(activity: ActivityModel, appId: Long, useRealSdk: Boolean): String =
        "$appId|$useRealSdk|${json.encodeToString(activity)}"

    private suspend fun runPublishSequence(
        seq: Long,
        activity: ActivityModel,
        force: Boolean,
        retryAttempt: Int
    ) {
        val appId = try {
            appIdProvider()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            emitIfCurrent(
                seq,
                PresenceSessionState(
                    requestedEnabled = false,
                    phase = PresencePhase.ERROR,
                    statusMessage = t.message ?: "Failed to read Application ID",
                    errorKind = EngineErrorKind.SDK_ERROR
                )
            )
            return
        }
        val (engine, useRealSdk) = try {
            engineProvider()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            emitIfCurrent(
                seq,
                PresenceSessionState(
                    requestedEnabled = false,
                    phase = PresencePhase.ERROR,
                    statusMessage = t.message ?: "Failed to resolve Presence engine",
                    errorKind = EngineErrorKind.SDK_ERROR
                )
            )
            return
        }
        val simulated = !useRealSdk
        val sig = buildSignature(activity, appId, useRealSdk)
        val current = _state.value
        if (!force && sig == lastPublishedSignature && current.phase == PresencePhase.PUBLISHED && current.requestedEnabled) {
            return
        }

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

        val previousEngine = lastEngine
        if (previousEngine != null && previousEngine !== engine) {
            try {
                previousEngine.clear()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
            }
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
            try {
                engine.init(appId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                onPersistShowRp(false)
                emitIfCurrent(
                    seq,
                    PresenceSessionState(
                        requestedEnabled = false,
                        phase = PresencePhase.ERROR,
                        statusMessage = t.message ?: "Engine initialization failed",
                        errorKind = EngineErrorKind.SDK_ERROR,
                        isSimulatedMode = simulated
                    )
                )
                return
            }
            if (seq != opSeq.get()) return
            val afterInit = engine.state.value
            if (afterInit is EngineState.Error) {
                onPersistShowRp(false)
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
            if (initializedAppId != appId) {
                cachedUser = null
                cachedUserAppId = 0L
                cachedUserAtMs = 0L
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
                onPersistShowRp(true)
                val now = nowMsProvider()
                val hasFreshUser = useRealSdk && cachedUserAppId == appId && cachedUser != null && (now - cachedUserAtMs) < USER_CACHE_TTL_MS
                val initialUser = if (hasFreshUser) cachedUser else null
                val initialLookupState = when {
                    !useRealSdk -> UserLookupState.IDLE
                    hasFreshUser -> UserLookupState.LOADED
                    else -> UserLookupState.LOADING
                }

                // Emit PUBLISHED immediately once SDK confirms UpdateRichPresence succeeded.
                emitIfCurrent(
                    seq,
                    PresenceSessionState(
                        requestedEnabled = true,
                        phase = PresencePhase.PUBLISHED,
                        activeActivity = activity,
                        connectedUser = initialUser,
                        userLookupState = initialLookupState,
                        statusMessage = result.message,
                        errorKind = EngineErrorKind.NONE,
                        isSimulatedMode = simulated,
                        retryAttempt = 0
                    )
                )

                // Fetch connected Discord username asynchronously without blocking next activity transitions.
                if (useRealSdk && !hasFreshUser) {
                    userLookupJob?.cancel()
                    userLookupJob = scope.launch {
                        val fetched = try {
                            engine.fetchConnectedUser()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            null
                        }
                        if (seq != opSeq.get()) return@launch
                        if (fetched != null) {
                            cachedUser = fetched
                            cachedUserAppId = appId
                            cachedUserAtMs = nowMsProvider()
                        }
                        val cur = _state.value
                        if (cur.phase == PresencePhase.PUBLISHED) {
                            emitIfCurrent(
                                seq,
                                cur.copy(
                                    connectedUser = fetched,
                                    userLookupState = if (fetched != null) UserLookupState.LOADED else UserLookupState.UNAVAILABLE
                                )
                            )
                        }
                    }
                }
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
                        userLookupState = UserLookupState.IDLE,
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
        const val USER_CACHE_TTL_MS = 30_000L
    }
}
