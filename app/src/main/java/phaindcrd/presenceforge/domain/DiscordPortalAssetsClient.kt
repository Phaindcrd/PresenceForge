package phaindcrd.presenceforge.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.BuildConfig
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection

@Serializable
data class DiscordPortalAssetDto(
    val id: String = "",
    val type: Int = 1,
    val name: String = ""
)

data class PortalAssetItem(
    val id: String,
    val key: String,
    val previewUrl: String
)

sealed interface PortalAssetsResult {
    data object Idle : PortalAssetsResult
    data object Loading : PortalAssetsResult
    data class Success(val assets: List<PortalAssetItem>) : PortalAssetsResult
    data class Error(val message: String) : PortalAssetsResult
}

/**
 * Fetches public Rich Presence art assets uploaded to Discord Developer Portal for a given
 * Application ID using Discord's public API endpoint and official CDN URL format:
 *   - List: https://discord.com/api/v10/oauth2/applications/{appId}/assets
 *   - CDN:  https://cdn.discordapp.com/app-assets/{appId}/{assetId}.png?size=256
 */
object DiscordPortalAssetsClient {
    private const val CACHE_TTL_MS = 5 * 60 * 1000L
    private const val MAX_RESPONSE_BYTES = 512 * 1024
    private val json = Json { ignoreUnknownKeys = true }

    private data class CacheEntry(val assets: List<PortalAssetItem>, val fetchedAtMs: Long)
    private val cache = ConcurrentHashMap<Long, CacheEntry>()

    fun buildCdnUrl(appId: Long, assetId: String, size: Int = 256): String =
        "https://cdn.discordapp.com/app-assets/$appId/${assetId.trim()}.png?size=$size"

    fun parseAssetsJson(appId: Long, rawJson: String): List<PortalAssetItem> {
        val dtos = json.decodeFromString<List<DiscordPortalAssetDto>>(rawJson)
        return dtos.mapNotNull { dto ->
            val id = dto.id.trim()
            val key = dto.name.trim().lowercase(Locale.ROOT)
            if (id.isEmpty() || id.any { it !in '0'..'9' } || key.isEmpty()) null
            else PortalAssetItem(id = id, key = key, previewUrl = buildCdnUrl(appId, id))
        }
    }

    fun lookupCachedUrl(appId: Long, rawKey: String, nowMs: Long = System.currentTimeMillis()): String? {
        if (appId <= 0L) return null
        val key = rawKey.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return null
        val entry = cache[appId] ?: return null
        if (nowMs - entry.fetchedAtMs >= CACHE_TTL_MS) return null
        return entry.assets.firstOrNull { it.key == key }?.previewUrl
    }

    suspend fun fetchAssets(appId: Long, forceRefresh: Boolean = false): Result<List<PortalAssetItem>> =
        withContext(Dispatchers.IO) {
            if (!AppIdValidator.isConfigured(appId)) {
                return@withContext Result.failure(IllegalArgumentException("Configure a valid Discord Application ID first."))
            }
            val now = System.currentTimeMillis()
            val cached = cache[appId]
            if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < CACHE_TTL_MS) {
                return@withContext Result.success(cached.assets)
            }
            var conn: HttpsURLConnection? = null
            try {
                val url = URL("https://discord.com/api/v10/oauth2/applications/$appId/assets")
                conn = (url.openConnection() as HttpsURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "PresenceForge-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                val result = when {
                    code in 200..299 -> {
                        val body = UpdateChecker.readBoundedUtf8(conn.inputStream, MAX_RESPONSE_BYTES)
                        val parsed = parseAssetsJson(appId, body)
                        cache[appId] = CacheEntry(parsed, now)
                        Result.success(parsed)
                    }
                    code == 404 -> Result.failure(IllegalStateException("Application not found or assets unavailable (HTTP 404)."))
                    code == 429 -> Result.failure(IllegalStateException("Rate limited by Discord API. Try again shortly."))
                    else -> Result.failure(IllegalStateException("Discord API returned HTTP $code."))
                }
                result
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                conn?.disconnect()
            }
        }
}
