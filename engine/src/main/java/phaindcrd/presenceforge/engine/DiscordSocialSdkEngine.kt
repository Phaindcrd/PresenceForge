package phaindcrd.presenceforge.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale


object DiscordAssetSanitizer {
    /**
     * Validates and normalizes an image reference before sending it to the Discord Social SDK.
     * - Local Android URIs (`file://`, `content://`, `android.resource://`) or filesystem paths
     *   are NEVER sent to Discord as fake asset keys.
     * - Public `https://` / `http://` URLs are preserved case-sensitively.
     * - Discord Developer Portal asset keys are lowercased per official Discord rules.
     */
    fun isLocalAndroidPath(raw: String): Boolean {
        val v = raw.trim().lowercase(Locale.ROOT)
        return v.startsWith("file://") ||
            v.startsWith("content://") ||
            v.startsWith("android.resource://") ||
            v.startsWith("/data/") ||
            v.startsWith("/storage/")
    }

    fun sanitizeForDiscordPayload(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || isLocalAndroidPath(trimmed)) return ""
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed
        }
        return trimmed.lowercase(Locale.ROOT)
    }
}

class DiscordSocialSdkEngine : PresenceEngine {
    private val _state = MutableStateFlow<EngineState>(EngineState.Uninitialized)
    override val state: StateFlow<EngineState> = _state.asStateFlow()
    private val publishMutex = Mutex()
    private val userLookupMutex = Mutex()
    @Volatile private var currentAppId: Long = 0L

    override suspend fun init(appId: Long) = withContext(Dispatchers.IO) {
        publishMutex.withLock {
            if (appId <= 0L) {
                _state.value = EngineState.Error("Enter a valid numeric Discord Application ID.", EngineErrorKind.INVALID_APP_ID)
                return@withLock
            }
            if (!BuildConfig.HAS_DISCORD_SDK || !NativeDiscordBridge.isLoaded) {
                _state.value = EngineState.Error(
                    "discord_partner_sdk.aar is not bundled in engine/libs/. Copy lib/release/discord_partner_sdk.aar and rebuild.",
                    EngineErrorKind.SDK_NOT_BUNDLED
                )
                return@withLock
            }
            val raw = NativeDiscordBridge.nativeInit(appId)
            if (raw.startsWith("OK|")) {
                currentAppId = appId
                _state.value = EngineState.Ready(appId)
            } else {
                _state.value = EngineState.Error(raw, EngineErrorKind.SDK_ERROR)
            }
        }
    }

    override suspend fun publish(a: ActivityModel): EngineResult = withContext(Dispatchers.IO) {
        publishMutex.withLock {
            if (currentAppId <= 0L) {
                return@withLock EngineResult.Failure("Engine not initialized. Set Application ID first.", kind = EngineErrorKind.INVALID_APP_ID)
            }
            if (!BuildConfig.HAS_DISCORD_SDK || !NativeDiscordBridge.isLoaded) {
                return@withLock EngineResult.Failure("Discord Social SDK AAR is not bundled.", kind = EngineErrorKind.SDK_NOT_BUNDLED)
            }
            _state.value = EngineState.Publishing(currentAppId)

            val nowSec = System.currentTimeMillis() / 1000L
            val (startSec, endSec) = when (a.timeMode) {
                TimeMode.NONE -> 0L to 0L
                TimeMode.COUNT_UP_NOW -> nowSec to 0L
                TimeMode.COUNT_UP_PAST -> (a.startEpoch ?: nowSec) to 0L
                TimeMode.COUNTDOWN_DURATION -> 0L to (nowSec + (a.durationSec ?: 600L))
                TimeMode.COUNTDOWN_EXACT -> 0L to (a.endEpoch ?: (nowSec + 600L))
                TimeMode.LOOPING -> nowSec to (nowSec + (a.durationSec ?: 600L))
                TimeMode.START_AND_END -> (a.startEpoch ?: nowSec) to (a.endEpoch ?: (nowSec + (a.durationSec ?: 180L)))
            }
            val b1 = a.buttons.getOrNull(0)
            val b2 = a.buttons.getOrNull(1)
            val raw = NativeDiscordBridge.nativePublish(
                a.type.sdkOrdinal, a.name, a.details, a.detailsUrl,
                a.state, a.stateUrl, a.statusDisplay.sdkOrdinal,
                startSec, endSec,
                DiscordAssetSanitizer.sanitizeForDiscordPayload(a.largeImage), a.largeText, a.largeUrl,
                DiscordAssetSanitizer.sanitizeForDiscordPayload(a.smallImage), a.smallText, a.smallUrl, DiscordAssetSanitizer.sanitizeForDiscordPayload(a.inviteCoverImage),
                b1?.label.orEmpty(), b1?.url.orEmpty(), b2?.label.orEmpty(), b2?.url.orEmpty(),
                a.partyId.trim().ifEmpty { "pf_party" }, a.partyCur ?: 0, a.partyMax ?: 0, a.partyPrivacy.sdkOrdinal
            )
            val parsed = parse(raw)
            when (parsed) {
                is EngineResult.Success -> _state.value = EngineState.Live(currentAppId, a)
                is EngineResult.Failure -> _state.value = EngineState.Error(parsed.message, parsed.kind, parsed.retryable)
            }
            parsed
        }
    }

    /**
     * Uses its own mutex so a slow Discord IPC user-lookup (up to 4s) never blocks rapid
     * Rich Presence updates (e.g. switching Playing -> Listening -> Watching).
     */
    override suspend fun fetchConnectedUser(): ConnectedDiscordUser? = withContext(Dispatchers.IO) {
        userLookupMutex.withLock {
            val appId = currentAppId
            if (appId <= 0L || !BuildConfig.HAS_DISCORD_SDK || !NativeDiscordBridge.isLoaded) {
                return@withLock null
            }
            val raw = NativeDiscordBridge.nativeGetConnectedUser(appId)
            if (!raw.startsWith("USER|")) return@withLock null
            val parts = raw.split("|", limit = 3)
            if (parts.size == 3) {
                val display = parts[1].trim()
                val username = parts[2].trim()
                if (display.isNotEmpty() || username.isNotEmpty()) {
                    ConnectedDiscordUser(displayName = display, username = username)
                } else null
            } else null
        }
    }

    override suspend fun clear(): EngineResult = withContext(Dispatchers.IO) {
        publishMutex.withLock {
            if (!BuildConfig.HAS_DISCORD_SDK || !NativeDiscordBridge.isLoaded) {
                _state.value = EngineState.Uninitialized
                return@withLock EngineResult.Success("Cleared (SDK not bundled)")
            }
            val parsed = parse(NativeDiscordBridge.nativeClear())
            if (parsed is EngineResult.Success && currentAppId > 0L) {
                _state.value = EngineState.Ready(currentAppId)
            }
            parsed
        }
    }

    /**
     * Discord Developer Portal automatically lowercases uploaded asset keys; external HTTPS URLs stay case-sensitive.
     */
    private fun DiscordAssetSanitizer.sanitizeForDiscordPayload(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed
        }
        return trimmed.lowercase(Locale.ROOT)
    }

    private fun parse(raw: String): EngineResult {
        if (raw.startsWith("OK|")) return EngineResult.Success(raw.removePrefix("OK|"))
        val p = raw.split("|", limit = 6)
        if (p.size == 6 && p[0] == "ERR") {
            val code = p[1].toIntOrNull() ?: 0
            val errType = p[2].toIntOrNull() ?: 0
            val retryable = p[3] == "1"
            val retryAfter = p[4].toFloatOrNull() ?: 0f
            val msg = p[5]
            val kind = when {
                retryAfter > 0f && retryable -> EngineErrorKind.RATE_LIMITED
                errType == 6 -> EngineErrorKind.VALIDATION_ERROR
                errType == 9 || code == -2 -> EngineErrorKind.RPC_TIMEOUT_OR_DISCONNECTED
                else -> EngineErrorKind.SDK_ERROR
            }
            return EngineResult.Failure(msg, code, kind, retryable, retryAfter)
        }
        return EngineResult.Failure(raw)
    }
}
