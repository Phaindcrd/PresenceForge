package phaindcrd.presenceforge.domain

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.engine.ConnectedDiscordUser
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer
import phaindcrd.presenceforge.service.DiagnosticsLogger
import java.io.OutputStreamWriter
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class DiscordTokenResponseDto(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("token_type") val tokenType: String = "",
    @SerialName("expires_in") val expiresIn: Long = 0L,
    @SerialName("refresh_token") val refreshToken: String = "",
    val scope: String = ""
)

@Serializable
data class DiscordUserMeDto(
    val id: String = "",
    val username: String = "",
    @SerialName("global_name") val globalName: String? = null,
    val avatar: String? = null,
    val discriminator: String? = null
)

sealed interface OAuthCallbackParseResult {
    data class Authorized(val code: String, val state: String) : OAuthCallbackParseResult
    data class Error(val error: String, val description: String) : OAuthCallbackParseResult
    data object Ignored : OAuthCallbackParseResult
}

sealed interface DiscordOAuthState {
    data object Idle : DiscordOAuthState
    data object Exchanging : DiscordOAuthState
    data class Connected(val user: ConnectedDiscordUser) : DiscordOAuthState
    data class Error(val message: String) : DiscordOAuthState
}

/**
 * Pure, JVM-testable RFC 7636 PKCE (S256) and Discord OAuth2 (`scope=identify`) protocol helpers.
 * Uses only official public-client OAuth2 endpoints — never requests passwords or self-bot tokens.
 */
object DiscordOAuthProtocol {
    const val REDIRECT_URI = "presenceforge://oauth/callback"
    const val REDIRECT_SCHEME = "presenceforge"
    const val REDIRECT_HOST = "oauth"
    const val REDIRECT_PATH = "/callback"
    const val SCOPE_IDENTIFY = "identify"
    const val SCOPE_PRESENCE = "openid identify sdk.social_layer_presence"
    const val AUTHORIZE_ENDPOINT = "https://discord.com/oauth2/authorize"
    const val TOKEN_ENDPOINT = "https://discord.com/api/v10/oauth2/token"
    const val USERS_ME_ENDPOINT = "https://discord.com/api/v10/users/@me"

    private val json = Json { ignoreUnknownKeys = true }
    private val secureRandom = SecureRandom()
    private val avatarHashRegex = Regex("^(a_)?[a-fA-F0-9]{16,64}$")
    private val controlCharsRegex = Regex("[\\r\\n\\t]+")

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        secureRandom.nextBytes(bytes)
        return base64UrlNoPad(bytes)
    }

    fun generateState(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return base64UrlNoPad(bytes)
    }

    fun computeS256Challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(StandardCharsets.US_ASCII))
        return base64UrlNoPad(digest)
    }

    fun buildAuthorizeUrl(
        appId: Long,
        state: String,
        codeChallenge: String,
        includePresenceScope: Boolean = true
    ): String {
        val encRedirect = URLEncoder.encode(REDIRECT_URI, "UTF-8")
        val scope = if (includePresenceScope) SCOPE_PRESENCE else SCOPE_IDENTIFY
        val encScope = URLEncoder.encode(scope, "UTF-8")
        val encState = URLEncoder.encode(state, "UTF-8")
        val encChallenge = URLEncoder.encode(codeChallenge, "UTF-8")
        return "$AUTHORIZE_ENDPOINT?client_id=$appId" +
            "&response_type=code" +
            "&redirect_uri=$encRedirect" +
            "&scope=$encScope" +
            "&code_challenge=$encChallenge" +
            "&code_challenge_method=S256" +
            "&state=$encState" +
            "&prompt=consent"
    }

    fun scopeIncludesPresence(scope: String): Boolean =
        scope.split(' ').any { it.equals("sdk.social_layer_presence", ignoreCase = true) }

    fun buildPortalOAuth2Url(appId: Long): String =
        if (AppIdValidator.isConfigured(appId)) {
            "https://discord.com/developers/applications/$appId/oauth2"
        } else {
            "https://discord.com/developers/applications"
        }

    fun parseCallbackUrl(rawUrl: String?): OAuthCallbackParseResult {
        if (rawUrl.isNullOrBlank()) return OAuthCallbackParseResult.Ignored
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return OAuthCallbackParseResult.Ignored
        if (!uri.scheme.equals(REDIRECT_SCHEME, ignoreCase = true)) return OAuthCallbackParseResult.Ignored
        if (!uri.host.equals(REDIRECT_HOST, ignoreCase = true)) return OAuthCallbackParseResult.Ignored
        if (uri.path != REDIRECT_PATH) return OAuthCallbackParseResult.Ignored

        val params = parseQueryParams(uri.rawQuery.orEmpty())
        val error = params["error"].orEmpty().trim()
        if (error.isNotEmpty()) {
            val desc = params["error_description"].orEmpty().trim().take(160)
            return OAuthCallbackParseResult.Error(error = error.take(64), description = desc)
        }
        val code = params["code"].orEmpty().trim()
        val state = params["state"].orEmpty().trim()
        if (code.isEmpty() || state.isEmpty() || code.length > 256 || state.length > 256) {
            return OAuthCallbackParseResult.Error("invalid_callback", "Missing authorization code or state")
        }
        return OAuthCallbackParseResult.Authorized(code = code, state = state)
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        val ba = a.toByteArray(StandardCharsets.UTF_8)
        val bb = b.toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(ba, bb)
    }

    fun buildDiscordAvatarUrl(userId: String, avatarHash: String?, discriminator: String? = null): String {
        val cleanId = userId.trim()
        if (cleanId.isEmpty() || cleanId.length > 32 || !cleanId.all(Char::isDigit)) return ""
        val cleanHash = avatarHash?.trim().orEmpty()
        val candidate = if (cleanHash.isNotEmpty() && avatarHashRegex.matches(cleanHash)) {
            val ext = if (cleanHash.startsWith("a_")) "gif" else "png"
            "https://cdn.discordapp.com/avatars/$cleanId/$cleanHash.$ext?size=256"
        } else {
            val discInt = discriminator?.trim()?.toIntOrNull()?.takeIf { it > 0 }
            val index = if (discInt != null) {
                discInt % 5
            } else {
                val snowflake = cleanId.toULongOrNull() ?: 0UL
                ((snowflake shr 22) % 6UL).toInt()
            }
            "https://cdn.discordapp.com/embed/avatars/$index.png"
        }
        return candidate.takeIf { DiscordAssetSanitizer.isSafeExternalHttpsUrl(it) }.orEmpty()
    }

    fun parseUserProfileJson(rawJson: String): ConnectedDiscordUser? {
        val dto = runCatching { json.decodeFromString<DiscordUserMeDto>(rawJson) }.getOrNull() ?: return null
        val safeId = dto.id.trim().takeIf { it.length in 1..32 && it.all(Char::isDigit) }.orEmpty()
        val safeUsername = cleanSingleLine(dto.username, 64)
        val safeDisplay = cleanSingleLine(dto.globalName.orEmpty(), 64).ifEmpty { safeUsername }
        if (safeUsername.isEmpty() && safeDisplay.isEmpty()) return null
        val avatarUrl = buildDiscordAvatarUrl(safeId, dto.avatar, dto.discriminator)
        return ConnectedDiscordUser(
            displayName = safeDisplay,
            username = safeUsername,
            userId = safeId,
            avatarUrl = avatarUrl
        )
    }

    fun parseTokenResponseJson(rawJson: String): DiscordTokenResponseDto? {
        val dto = runCatching { json.decodeFromString<DiscordTokenResponseDto>(rawJson) }.getOrNull() ?: return null
        return dto.takeIf { it.accessToken.isNotBlank() }
    }

    internal fun buildFormBody(params: Map<String, String>): String =
        params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) urlDecode(pair.substring(0, eq)) else urlDecode(pair)
            val value = if (eq >= 0) urlDecode(pair.substring(eq + 1)) else ""
            if (key.isNotEmpty()) out[key] = value
        }
        return out
    }

    private fun urlDecode(raw: String): String =
        runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)

    private fun cleanSingleLine(raw: String, maxLen: Int): String =
        raw.replace(controlCharsRegex, " ")
            .filterNot { it.isISOControl() }
            .trim()
            .take(maxLen)

    internal fun base64UrlNoPad(bytes: ByteArray): String {
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val out = StringBuilder((bytes.size * 4 + 2) / 3)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            val rem = bytes.size - i
            out.append(table[b0 ushr 2])
            out.append(table[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (rem > 1) out.append(table[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            if (rem > 2) out.append(table[b2 and 0x3F])
            i += 3
        }
        return out.toString()
    }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for Discord OAuth2 PKCE tokens.
 * Stored in app-private SharedPreferences (`android:allowBackup="false"`). Never exported in backups.
 */
private class DiscordOAuthTokenVault(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class StoredTokens(
        val appId: Long,
        val accessToken: String,
        val refreshToken: String,
        val expiresAtMs: Long,
        val scope: String = ""
    )

    data class PendingPkce(
        val appId: Long,
        val state: String,
        val verifier: String,
        val createdAtMs: Long
    )

    fun savePendingPkce(pending: PendingPkce): Boolean {
        val encState = encrypt(pending.state) ?: return false
        val encVerifier = encrypt(pending.verifier) ?: return false
        prefs.edit()
            .putLong(KEY_PENDING_APP_ID, pending.appId)
            .putString(KEY_PENDING_STATE, encState)
            .putString(KEY_PENDING_VERIFIER, encVerifier)
            .putLong(KEY_PENDING_CREATED_AT, pending.createdAtMs)
            .apply()
        return true
    }

    fun consumePendingPkce(nowMs: Long = System.currentTimeMillis()): PendingPkce? {
        val appId = prefs.getLong(KEY_PENDING_APP_ID, 0L)
        val encState = prefs.getString(KEY_PENDING_STATE, null)
        val encVerifier = prefs.getString(KEY_PENDING_VERIFIER, null)
        val createdAt = prefs.getLong(KEY_PENDING_CREATED_AT, 0L)
        prefs.edit()
            .remove(KEY_PENDING_APP_ID)
            .remove(KEY_PENDING_STATE)
            .remove(KEY_PENDING_VERIFIER)
            .remove(KEY_PENDING_CREATED_AT)
            .apply()
        if (appId <= 0L || encState.isNullOrBlank() || encVerifier.isNullOrBlank()) return null
        if (nowMs - createdAt > PENDING_PKCE_TTL_MS) return null
        val state = decrypt(encState) ?: return null
        val verifier = decrypt(encVerifier) ?: return null
        return PendingPkce(appId, state, verifier, createdAt)
    }

    fun saveTokens(tokens: StoredTokens): Boolean {
        val encAccess = encrypt(tokens.accessToken) ?: return false
        val encRefresh = if (tokens.refreshToken.isNotBlank()) encrypt(tokens.refreshToken).orEmpty() else ""
        prefs.edit()
            .putLong(KEY_TOKEN_APP_ID, tokens.appId)
            .putString(KEY_ACCESS_TOKEN, encAccess)
            .putString(KEY_REFRESH_TOKEN, encRefresh)
            .putLong(KEY_EXPIRES_AT, tokens.expiresAtMs)
            .putString(KEY_SCOPE, tokens.scope)
            .apply()
        return true
    }

    fun loadTokens(): StoredTokens? {
        val appId = prefs.getLong(KEY_TOKEN_APP_ID, 0L)
        val encAccess = prefs.getString(KEY_ACCESS_TOKEN, null)
        if (appId <= 0L || encAccess.isNullOrBlank()) return null
        val access = decrypt(encAccess) ?: return null
        val encRefresh = prefs.getString(KEY_REFRESH_TOKEN, "").orEmpty()
        val refresh = if (encRefresh.isNotBlank()) decrypt(encRefresh).orEmpty() else ""
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val scope = prefs.getString(KEY_SCOPE, "").orEmpty()
        return StoredTokens(appId, access, refresh, expiresAt, scope)
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return@runCatching it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .setKeySize(256)
            .build()
        gen.init(spec)
        gen.generateKey()
    }.getOrNull()

    private fun encrypt(plain: String): String? = runCatching {
        val key = getOrCreateKey() ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
        val packed = ByteArray(1 + iv.size + ciphertext.size)
        packed[0] = iv.size.toByte()
        System.arraycopy(iv, 0, packed, 1, iv.size)
        System.arraycopy(ciphertext, 0, packed, 1 + iv.size, ciphertext.size)
        Base64.encodeToString(packed, Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(encoded: String): String? = runCatching {
        val key = getOrCreateKey() ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        if (packed.size < 2) return null
        val ivLen = packed[0].toInt() and 0xFF
        if (ivLen < 12 || packed.size <= 1 + ivLen) return null
        val iv = packed.copyOfRange(1, 1 + ivLen)
        val ciphertext = packed.copyOfRange(1 + ivLen, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val PREFS_NAME = "presenceforge_oauth_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "presenceforge_discord_oauth_aes256"
        private const val PENDING_PKCE_TTL_MS = 10 * 60 * 1000L

        private const val KEY_PENDING_APP_ID = "pending_app_id"
        private const val KEY_PENDING_STATE = "pending_state"
        private const val KEY_PENDING_VERIFIER = "pending_verifier"
        private const val KEY_PENDING_CREATED_AT = "pending_created_at"

        private const val KEY_TOKEN_APP_ID = "token_app_id"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_SCOPE = "scope"
    }
}

@Singleton
class DiscordOAuthManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences
) {
    private val vault = DiscordOAuthTokenVault(context)
    private val mutex = Mutex()

    private val _oauthState = MutableStateFlow<DiscordOAuthState>(DiscordOAuthState.Idle)
    val oauthState: StateFlow<DiscordOAuthState> = _oauthState.asStateFlow()

    /**
     * Generates a fresh PKCE S256 verifier/challenge + CSRF state, saves them securely, and
     * returns the official Discord OAuth2 authorization URI.
     * Requests `openid identify sdk.social_layer_presence` by default so Discord Social SDK can
     * publish Rich Presence reliably over Discord's gateway on Android.
     */
    fun beginAuthorization(appId: Long, includePresenceScope: Boolean = true): Uri? {
        if (!AppIdValidator.isConfigured(appId)) return null
        val verifier = DiscordOAuthProtocol.generateCodeVerifier()
        val challenge = DiscordOAuthProtocol.computeS256Challenge(verifier)
        val state = DiscordOAuthProtocol.generateState()
        val saved = vault.savePendingPkce(
            DiscordOAuthTokenVault.PendingPkce(
                appId = appId,
                state = state,
                verifier = verifier,
                createdAtMs = System.currentTimeMillis()
            )
        )
        if (!saved) {
            val msg = "Unable to initialize Android Keystore encryption for Discord OAuth."
            _oauthState.value = DiscordOAuthState.Error(msg)
            DiagnosticsLogger.error("OAuth", msg, code = "OAUTH_KEYSTORE_FAIL")
            return null
        }
        _oauthState.value = DiscordOAuthState.Idle
        return Uri.parse(DiscordOAuthProtocol.buildAuthorizeUrl(appId, state, challenge, includePresenceScope))
    }

    /**
     * Completes the OAuth2 redirect (`presenceforge://oauth/callback?code=...&state=...`),
     * validates CSRF state, exchanges the PKCE code for an OAuth2 Bearer token, and fetches
     * the real Discord user profile (display name, username, ID, and CDN avatar URL).
     */
    suspend fun handleRedirectUri(uri: Uri?): Result<ConnectedDiscordUser> = withContext(Dispatchers.IO) {
        when (val parsed = DiscordOAuthProtocol.parseCallbackUrl(uri?.toString())) {
            OAuthCallbackParseResult.Ignored -> return@withContext Result.failure(IllegalArgumentException("Not an OAuth callback"))
            is OAuthCallbackParseResult.Error -> {
                val msg = if (parsed.error.equals("invalid_scope", ignoreCase = true)) {
                    "Enable Discord Social SDK in Developer Portal -> Discord Social SDK (or reconnect with Profile-only)."
                } else {
                    parsed.description.ifBlank { parsed.error }
                }
                _oauthState.value = DiscordOAuthState.Error(msg)
                DiagnosticsLogger.warn("OAuth", "Discord OAuth declined or failed: $msg", code = "OAUTH_DENIED")
                return@withContext Result.failure(IllegalStateException(msg))
            }
            is OAuthCallbackParseResult.Authorized -> {
                mutex.withLock {
                    _oauthState.value = DiscordOAuthState.Exchanging
                    val pending = vault.consumePendingPkce()
                    if (pending == null || !DiscordOAuthProtocol.constantTimeEquals(pending.state, parsed.state)) {
                        val msg = "OAuth session expired or state mismatch. Please try connecting again."
                        _oauthState.value = DiscordOAuthState.Error(msg)
                        DiagnosticsLogger.warn("OAuth", msg, code = "OAUTH_STATE_MISMATCH")
                        return@withLock Result.failure(SecurityException(msg))
                    }
                    val tokenResult = postTokenForm(
                        mapOf(
                            "client_id" to pending.appId.toString(),
                            "grant_type" to "authorization_code",
                            "code" to parsed.code,
                            "redirect_uri" to DiscordOAuthProtocol.REDIRECT_URI,
                            "code_verifier" to pending.verifier
                        )
                    )
                    val token = tokenResult.getOrElse { err ->
                        val msg = err.message ?: "Token exchange failed"
                        _oauthState.value = DiscordOAuthState.Error(msg)
                        DiagnosticsLogger.error("OAuth", msg, code = "OAUTH_TOKEN_FAIL")
                        return@withLock Result.failure(err)
                    }
                    val userResult = fetchUserMe(token.accessToken)
                    val user = userResult.getOrElse { err ->
                        val msg = err.message ?: "Failed to fetch Discord profile"
                        _oauthState.value = DiscordOAuthState.Error(msg)
                        DiagnosticsLogger.error("OAuth", msg, code = "OAUTH_PROFILE_FAIL")
                        return@withLock Result.failure(err)
                    }
                    val expiresAtMs = System.currentTimeMillis() + (token.expiresIn.coerceAtLeast(60L) * 1000L)
                    if (!vault.saveTokens(
                            DiscordOAuthTokenVault.StoredTokens(
                                appId = pending.appId,
                                accessToken = token.accessToken,
                                refreshToken = token.refreshToken,
                                expiresAtMs = expiresAtMs,
                                scope = token.scope
                            )
                        )
                    ) {
                        val msg = "Unable to store encrypted Discord session in Android Keystore."
                        _oauthState.value = DiscordOAuthState.Error(msg)
                        DiagnosticsLogger.error("OAuth", msg, code = "OAUTH_KEYSTORE_SAVE_FAIL")
                        return@withLock Result.failure(IllegalStateException(msg))
                    }
                    appPreferences.setLinkedDiscordAccount(pending.appId, user)
                    _oauthState.value = DiscordOAuthState.Connected(user)
                    val hasPresence = DiscordOAuthProtocol.scopeIncludesPresence(token.scope)
                    DiagnosticsLogger.info(
                        "OAuth",
                        "Discord account linked (${user.formattedLabel}, presenceScope=$hasPresence)",
                        code = "OAUTH_LINKED"
                    )
                    Result.success(user)
                }
            }
        }
    }

    /**
     * Returns a fresh OAuth2 Bearer access token authorized for `sdk.social_layer_presence`
     * for [appId], automatically refreshing via `refresh_token` if near expiry.
     * Returns `null` if no account is linked for [appId], if the granted token lacks presence scope,
     * or if the token is already expired and cannot be refreshed.
     */
    suspend fun getPresenceAccessToken(appId: Long): String? = withContext(Dispatchers.IO) {
        if (!AppIdValidator.isConfigured(appId)) return@withContext null
        mutex.withLock {
            val stored = vault.loadTokens() ?: return@withLock null
            if (stored.appId != appId) return@withLock null
            if (stored.scope.isNotBlank() && !DiscordOAuthProtocol.scopeIncludesPresence(stored.scope)) {
                return@withLock null
            }
            val now = System.currentTimeMillis()
            if (now < stored.expiresAtMs - 60_000L) {
                return@withLock stored.accessToken
            }
            val fallbackUnexpired = if (now < stored.expiresAtMs) stored.accessToken else null
            if (stored.refreshToken.isBlank()) return@withLock fallbackUnexpired
            val refreshed = postTokenForm(
                mapOf(
                    "client_id" to stored.appId.toString(),
                    "grant_type" to "refresh_token",
                    "refresh_token" to stored.refreshToken
                )
            ).getOrNull() ?: return@withLock fallbackUnexpired
            val nextScope = refreshed.scope.ifBlank { stored.scope }
            vault.saveTokens(
                DiscordOAuthTokenVault.StoredTokens(
                    appId = stored.appId,
                    accessToken = refreshed.accessToken,
                    refreshToken = refreshed.refreshToken.ifBlank { stored.refreshToken },
                    expiresAtMs = now + (refreshed.expiresIn.coerceAtLeast(60L) * 1000L),
                    scope = nextScope
                )
            )
            refreshed.accessToken
        }
    }

    fun hasPresenceScopeFor(appId: Long): Boolean {
        val stored = vault.loadTokens() ?: return false
        return stored.appId == appId && DiscordOAuthProtocol.scopeIncludesPresence(stored.scope)
    }

    /**
     * Re-fetches the linked user's latest display name and avatar from `GET /api/v10/users/@me`,
     * refreshing the OAuth2 access token transparently if near expiry.
     */
    suspend fun refreshLinkedAccount(): Result<ConnectedDiscordUser> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val prefs = appPreferences.prefs.first()
            val stored = vault.loadTokens()
            if (stored == null || stored.appId != prefs.appId) {
                return@withLock Result.failure(IllegalStateException("No linked Discord account for this Application ID"))
            }
            val now = System.currentTimeMillis()
            var accessToken = stored.accessToken
            if (now >= stored.expiresAtMs - 60_000L && stored.refreshToken.isNotBlank()) {
                val refreshed = postTokenForm(
                    mapOf(
                        "client_id" to stored.appId.toString(),
                        "grant_type" to "refresh_token",
                        "refresh_token" to stored.refreshToken
                    )
                ).getOrNull()
                if (refreshed != null) {
                    accessToken = refreshed.accessToken
                    vault.saveTokens(
                        DiscordOAuthTokenVault.StoredTokens(
                            appId = stored.appId,
                            accessToken = refreshed.accessToken,
                            refreshToken = refreshed.refreshToken.ifBlank { stored.refreshToken },
                            expiresAtMs = now + (refreshed.expiresIn.coerceAtLeast(60L) * 1000L),
                            scope = refreshed.scope.ifBlank { stored.scope }
                        )
                    )
                }
            }
            val userResult = fetchUserMe(accessToken)
            userResult.onSuccess { user ->
                appPreferences.setLinkedDiscordAccount(stored.appId, user)
                _oauthState.value = DiscordOAuthState.Connected(user)
            }.onFailure { err ->
                DiagnosticsLogger.warn("OAuth", "Refresh linked account failed: ${err.message}", code = "OAUTH_REFRESH_FAIL")
            }
            userResult
        }
    }

    suspend fun disconnectAccount() = withContext(Dispatchers.IO) {
        mutex.withLock {
            vault.clearAll()
            appPreferences.clearLinkedDiscordAccount()
            _oauthState.value = DiscordOAuthState.Idle
            DiagnosticsLogger.info("OAuth", "Linked Discord account disconnected", code = "OAUTH_UNLINKED")
        }
    }

    fun clearError() {
        if (_oauthState.value is DiscordOAuthState.Error) {
            _oauthState.value = DiscordOAuthState.Idle
        }
    }

    private fun postTokenForm(params: Map<String, String>): Result<DiscordTokenResponseDto> {
        var conn: HttpsURLConnection? = null
        return try {
            val url = URL(DiscordOAuthProtocol.TOKEN_ENDPOINT)
            val body = DiscordOAuthProtocol.buildFormBody(params)
            conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = false
                useCaches = false
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-store")
                setRequestProperty("User-Agent", "PresenceForge-Android/${BuildConfig.VERSION_NAME}")
            }
            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { it.write(body) }
            val code = conn.responseCode
            if (code in 200..299) {
                val raw = UpdateChecker.readBoundedUtf8(conn.inputStream, MAX_RESPONSE_BYTES)
                val parsed = DiscordOAuthProtocol.parseTokenResponseJson(raw)
                if (parsed != null) Result.success(parsed)
                else Result.failure(IllegalStateException("Invalid OAuth token response"))
            } else {
                val errBody = runCatching {
                    conn.errorStream?.let { UpdateChecker.readBoundedUtf8(it, 8 * 1024) }.orEmpty()
                }.getOrDefault("")
                val hint = if (errBody.contains("invalid_client", ignoreCase = true) || errBody.contains("client_secret", ignoreCase = true)) {
                    "Enable Public Client or verify Redirect URI (${DiscordOAuthProtocol.REDIRECT_URI}) in Discord Developer Portal -> OAuth2."
                } else {
                    "Discord OAuth returned HTTP $code. Check Redirect URI (${DiscordOAuthProtocol.REDIRECT_URI}) in Developer Portal."
                }
                Result.failure(IllegalStateException(hint))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchUserMe(accessToken: String): Result<ConnectedDiscordUser> {
        var conn: HttpsURLConnection? = null
        return try {
            val url = URL(DiscordOAuthProtocol.USERS_ME_ENDPOINT)
            conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-store")
                setRequestProperty("User-Agent", "PresenceForge-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val raw = UpdateChecker.readBoundedUtf8(conn.inputStream, MAX_RESPONSE_BYTES)
                val parsed = DiscordOAuthProtocol.parseUserProfileJson(raw)
                if (parsed != null) Result.success(parsed)
                else Result.failure(IllegalStateException("Discord profile response missing username"))
            } else if (code == 401) {
                Result.failure(IllegalStateException("Discord authorization expired. Please reconnect your account."))
            } else {
                Result.failure(IllegalStateException("Discord profile lookup returned HTTP $code"))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val MAX_RESPONSE_BYTES = 128 * 1024
    }
}
