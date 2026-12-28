package phaindcrd.presenceforge.engine

import kotlinx.coroutines.flow.StateFlow

data class ConnectedDiscordUser(
    val displayName: String,
    val username: String,
    val userId: String = "",
    val avatarUrl: String = ""
) {
    val formattedLabel: String
        get() = when {
            displayName.isNotBlank() && username.isNotBlank() && !displayName.equals(username, ignoreCase = true) ->
                "$displayName (@$username)"
            username.isNotBlank() -> "@$username"
            else -> displayName
        }

    val shortIdLabel: String
        get() = userId.trim().takeIf { it.length >= 8 && it.all(Char::isDigit) }
            ?.let { "ID ${it.take(4)}…${it.takeLast(4)}" }
            .orEmpty()
}

enum class EngineErrorKind {
    NONE,
    SDK_NOT_BUNDLED,
    DISCORD_NOT_INSTALLED,
    INVALID_APP_ID,
    VALIDATION_ERROR,
    RPC_TIMEOUT_OR_DISCONNECTED,
    RATE_LIMITED,
    SDK_ERROR
}

sealed interface EngineState {
    data object Uninitialized : EngineState
    data class Ready(val appId: Long) : EngineState
    data class Publishing(val appId: Long) : EngineState
    data class Live(val appId: Long, val active: ActivityModel) : EngineState
    data class Error(
        val message: String,
        val kind: EngineErrorKind = EngineErrorKind.SDK_ERROR,
        val retryable: Boolean = false
    ) : EngineState
}

sealed interface EngineResult {
    data class Success(val message: String = "OK") : EngineResult
    data class Failure(
        val message: String,
        val errorCode: Int = 0,
        val kind: EngineErrorKind = EngineErrorKind.SDK_ERROR,
        val retryable: Boolean = false,
        val retryAfterSec: Float = 0f
    ) : EngineResult
}

interface PresenceEngine {
    suspend fun init(appId: Long)
    suspend fun connectWithToken(appId: Long, accessToken: String): EngineResult =
        EngineResult.Success("Gateway auth not required")
    suspend fun disconnectToken(): EngineResult = EngineResult.Success("Disconnected")
    fun sdkGatewaySummary(): String = ""
    suspend fun publish(a: ActivityModel): EngineResult
    suspend fun clear(): EngineResult
    suspend fun fetchConnectedUser(): ConnectedDiscordUser? = null
    val state: StateFlow<EngineState>
}
