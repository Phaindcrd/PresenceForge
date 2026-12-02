package phaindcrd.presenceforge.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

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
            if (id.isEmpty() || key.isEmpty()) null
            else PortalAssetItem(id = id, key = key, previewUrl = buildCdnUrl(appId, id))
        }
    }

    fun lookupCachedUrl(appId: Long, rawKey: String): String? {
        if (appId <= 0L) return null
        val key = rawKey.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return null
        return cache[appId]?.assets?.firstOrNull { it.key == key }?.previewUrl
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
            runCatching {
                val url = URL("https://discord.com/api/v10/oauth2/applications/$appId/assets")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "PresenceForge-Android/1.0")
                }
                val code = conn.responseCode
                val body = try {
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                } finally {
                    conn.disconnect()
                }
                when {
                    code in 200..299 -> {
                        val parsed = parseAssetsJson(appId, body)
                        cache[appId] = CacheEntry(parsed, now)
                        parsed
                    }
                    code == 404 -> error("Application not found or assets unavailable (HTTP 404).")
                    code == 429 -> error("Rate limited by Discord API. Try again shortly.")
                    else -> error("Discord API returned HTTP $code.")
                }
            }
        }
}
