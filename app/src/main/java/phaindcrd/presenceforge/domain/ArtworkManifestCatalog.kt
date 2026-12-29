package phaindcrd.presenceforge.domain

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import java.util.Locale

@Immutable
@Serializable
data class ArtworkManifest(
    val schemaVersion: Int = 1,
    val baseUrl: String = BuiltInArtworkUrlResolver.BASE_URL,
    val updatedAt: String = "",
    val assets: List<ManifestArtworkEntry> = emptyList()
)

@Immutable
@Serializable
data class ManifestArtworkEntry(
    val id: String,
    val path: String,
    val originalFilename: String = "",
    val format: String = "png",
    val animated: Boolean = false,
    val frameCount: Int = 1,
    val width: Int = 512,
    val height: Int = 512,
    val sizeBytes: Long = 0L,
    val sha256: String = "",
    val categories: List<String> = emptyList(),
    val presetIds: List<String> = emptyList(),
    val attribution: String = "PresenceForge Original (MIT)",
    val permission: String = "owner-authorized-public"
) {
    val publicUrl: String
        get() = "${BuiltInArtworkUrlResolver.BASE_URL}${path.trimStart('/')}"

    val isAnimatedGifOrWebp: Boolean
        get() = animated && frameCount >= 2 && format.lowercase(Locale.ROOT) in setOf("gif", "webp", "avif")
}

@Immutable
class AnimatedArtworkIndex internal constructor(
    private val byPresetId: Map<String, ManifestArtworkEntry>,
    private val byAssetId: Map<String, ManifestArtworkEntry>,
    private val byCategorySlug: Map<String, ManifestArtworkEntry>
) {
    val isEmpty: Boolean get() = byPresetId.isEmpty() && byAssetId.isEmpty() && byCategorySlug.isEmpty()

    /**
     * Deterministic exact resolution for [template]:
     * 1. Explicit `presetIds` binding in `manifest.json` (highest priority; allows remote override).
     * 2. Exact `asset.id` match against `template.activity.largeImage` (matches animated assets
     *    already assigned to the template).
     * 3. Returns `null` when no exact match exists — category fallback is NEVER silently applied
     *    so static templates are never falsely marked animated or swapped to an unrelated GIF.
     */
    fun resolve(template: AestheticTemplate): ManifestArtworkEntry? {
        if (isEmpty) return null
        byPresetId[template.id.lowercase(Locale.ROOT)]?.let { return it }
        val declaredKey = BuiltInArtworkUrlResolver.normalizeKey(template.activity.largeImage)
        if (declaredKey.isNotEmpty()) {
            byAssetId[declaredKey]?.let { return it }
        }
        return null
    }

    /** Returns true only when [manifest] has an explicit `presetIds` binding for [templateId]. */
    fun hasExplicitPresetBinding(templateId: String): Boolean =
        templateId.trim().lowercase(Locale.ROOT) in byPresetId

    /**
     * Explicit opt-in category lookup for callers that intentionally want a representative
     * animated asset for [category]. Not used by [resolve] so unrelated presets are never hijacked.
     */
    fun resolveCategoryFallback(category: AestheticCategory): ManifestArtworkEntry? {
        val slug = ArtworkManifestCatalog.categorySlugByAesthetic[category] ?: return null
        return byCategorySlug[slug]
    }

    companion object {
        val EMPTY = AnimatedArtworkIndex(emptyMap(), emptyMap(), emptyMap())
    }
}

sealed interface PublicArtworkCatalogState {
    data object Idle : PublicArtworkCatalogState
    data object Loading : PublicArtworkCatalogState
    data class Loaded(
        val manifest: ArtworkManifest,
        val fromRemoteManifest: Boolean,
        val syncedDynamicCount: Int,
        val note: String? = null
    ) : PublicArtworkCatalogState
}

/**
 * Loads, validates, and syncs the public `Phaindcrd/PresenceForge-assets` manifest (`manifest.json`)
 * over [SafeImageHttpClient] so owner-authorized GIFs and artwork can be added without modifying app
 * code, while preserving all 46 built-in static PNG keys and offline graceful degradation.
 */
object ArtworkManifestCatalog {
    const val SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_MANIFEST_BYTES = 512L * 1024L
    const val MAX_PNG_BYTES = 2L * 1024L * 1024L
    const val MAX_ANIMATED_BYTES = 8L * 1024L * 1024L
    const val MIN_DIMENSION = 64
    const val MAX_DIMENSION = 2048

    private val json = Json { ignoreUnknownKeys = true; isLenient = false }
    private val safeIdRegex = Regex("^[a-z0-9][a-z0-9_-]{1,63}$")
    private val sha256Regex = Regex("^[0-9a-f]{64}$")
    private val supportedFormats = setOf("png", "gif", "webp", "avif")

    val categorySlugByAesthetic: Map<AestheticCategory, String> = mapOf(
        AestheticCategory.ANIME_MANGA to "anime",
        AestheticCategory.EBOY_EGIRL_Y2K to "eboy-egirl",
        AestheticCategory.CYBERCORE_NEON to "cybercore",
        AestheticCategory.GAMING_ESPORTS to "gaming",
        AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA to "emo-gothic",
        AestheticCategory.DARK_FANTASY_GOTHIC to "emo-gothic",
        AestheticCategory.LOFI_MUSIC_DRIVE to "lofi-dreamcore",
        AestheticCategory.ROMANTIC_SOFT_DREAMCORE to "romantic-soft",
        AestheticCategory.RHYTHM_INDIE_RETRO to "rhythm-indie",
        AestheticCategory.MINIMALIST_CLEAN to "minimal-retro",
        AestheticCategory.MEME_INTERNET to "meme-seasonal",
        AestheticCategory.SEASONAL_EXPERIMENTAL to "meme-seasonal",
        AestheticCategory.FINE_ART_PAINTING to "fine-art",
        AestheticCategory.CINEMA_FILM to "cinema-film",
        AestheticCategory.BOOKS_LITERATURE to "books-literature"
    )

    fun builtInFallbackManifest(): ArtworkManifest = ArtworkManifest(
        schemaVersion = SUPPORTED_SCHEMA_VERSION,
        baseUrl = BuiltInArtworkUrlResolver.BASE_URL,
        updatedAt = "built-in-fallback",
        assets = BuiltInArtworkUrlResolver.builtInHostedPaths.map { (key, relPath) ->
            val fmt = relPath.substringAfterLast('.', missingDelimiterValue = "png").lowercase(Locale.ROOT)
            ManifestArtworkEntry(
                id = key,
                path = relPath,
                originalFilename = relPath.substringAfterLast('/'),
                format = fmt,
                animated = false,
                frameCount = 1,
                width = 512,
                height = 512,
                sizeBytes = 0L,
                categories = listOf("built-in"),
                attribution = "PresenceForge Curated Catalog",
                permission = "owner-authorized-public"
            )
        }
    )

    /**
     * Strictly parses and validates a `manifest.json` payload.
     * Rejects unsupported schema versions, mismatched base URLs, duplicate IDs/paths/hashes,
     * unsafe relative paths, oversized budgets, static-disguised-as-animated GIFs, and missing attribution.
     */
    fun parseAndValidate(rawJson: String): Result<ArtworkManifest> {
        if (rawJson.isBlank()) return Result.failure(IllegalArgumentException("Manifest JSON is empty"))
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_MANIFEST_BYTES) {
            return Result.failure(IllegalArgumentException("Manifest exceeds $MAX_MANIFEST_BYTES bytes"))
        }
        val decoded = runCatching { json.decodeFromString<ArtworkManifest>(rawJson) }.getOrElse {
            return Result.failure(IllegalArgumentException("Malformed manifest JSON: ${it.message}"))
        }
        val errors = validateManifest(decoded)
        return if (errors.isEmpty()) {
            Result.success(decoded)
        } else {
            Result.failure(IllegalArgumentException(errors.first()))
        }
    }

    fun validateManifest(manifest: ArtworkManifest): List<String> {
        val errors = mutableListOf<String>()
        if (manifest.schemaVersion != SUPPORTED_SCHEMA_VERSION) {
            errors += "Unsupported manifest schemaVersion ${manifest.schemaVersion}"
        }
        if (manifest.baseUrl != BuiltInArtworkUrlResolver.BASE_URL) {
            errors += "Manifest baseUrl must equal ${BuiltInArtworkUrlResolver.BASE_URL}"
        }
        if (manifest.assets.isEmpty()) {
            errors += "Manifest assets list must not be empty"
            return errors
        }

        val seenIds = HashSet<String>()
        val seenPaths = HashSet<String>()
        val seenHashes = HashSet<String>()

        for (entry in manifest.assets) {
            val id = entry.id.trim()
            val relPath = entry.path.trim()
            val fmt = entry.format.trim().lowercase(Locale.ROOT)
            if (!safeIdRegex.matches(id)) {
                errors += "Invalid asset id '$id'"
            } else if (!seenIds.add(id)) {
                errors += "Duplicate asset id '$id'"
            }
            if (relPath.isEmpty() || !BuiltInArtworkUrlResolver.isValidHostedAssetUrl(entry.publicUrl)) {
                errors += "Unsafe or invalid asset path '$relPath' for '$id'"
            } else if (!seenPaths.add(relPath)) {
                errors += "Duplicate asset path '$relPath'"
            }
            if (fmt !in supportedFormats) {
                errors += "Unsupported format '$fmt' for '$id'"
            } else if (!relPath.endsWith(".$fmt")) {
                errors += "Path '$relPath' does not match format '$fmt'"
            }
            if (entry.animated && entry.frameCount < 2) {
                errors += "Animated asset '$id' must have frameCount >= 2"
            }
            if (entry.frameCount < 1) {
                errors += "Asset '$id' must have frameCount >= 1"
            }
            if (entry.width !in MIN_DIMENSION..MAX_DIMENSION || entry.height !in MIN_DIMENSION..MAX_DIMENSION) {
                errors += "Asset '$id' dimensions ${entry.width}x${entry.height} outside $MIN_DIMENSION..$MAX_DIMENSION"
            }
            val budget = if (fmt == "png") MAX_PNG_BYTES else MAX_ANIMATED_BYTES
            if (entry.sizeBytes <= 0L || entry.sizeBytes > budget) {
                errors += "Asset '$id' sizeBytes ${entry.sizeBytes} outside 1..$budget"
            }
            val hash = entry.sha256.trim().lowercase(Locale.ROOT)
            if (hash.isNotEmpty()) {
                if (!sha256Regex.matches(hash)) {
                    errors += "Invalid sha256 for '$id'"
                } else if (!seenHashes.add(hash)) {
                    errors += "Duplicate sha256 detected for '$id'"
                }
            }
            if (entry.attribution.isBlank()) {
                errors += "Missing attribution for '$id'"
            }
            if (entry.permission.isBlank()) {
                errors += "Missing permission for '$id'"
            }
        }
        return errors
    }

    /**
     * Registers all non-built-in validated assets from [manifest] into [BuiltInArtworkUrlResolver]
     * so `DiscordAssetSanitizer` and `PresencePreviewFormatter` resolve them automatically.
     */
    fun syncToResolver(manifest: ArtworkManifest): Int {
        val dynamic = LinkedHashMap<String, String>()
        for (entry in manifest.assets) {
            val cleanId = BuiltInArtworkUrlResolver.normalizeKey(entry.id)
            if (cleanId !in BuiltInArtworkUrlResolver.supportedKeys) {
                dynamic[cleanId] = entry.publicUrl
            }
        }
        return BuiltInArtworkUrlResolver.registerDynamicEntries(dynamic)
    }

    fun buildAnimatedIndex(manifest: ArtworkManifest?): AnimatedArtworkIndex {
        if (manifest == null) return AnimatedArtworkIndex.EMPTY
        val byPreset = HashMap<String, ManifestArtworkEntry>()
        val byAssetId = HashMap<String, ManifestArtworkEntry>()
        val byCategory = HashMap<String, ManifestArtworkEntry>()
        for (entry in manifest.assets) {
            if (!entry.isAnimatedGifOrWebp) continue
            val cleanId = BuiltInArtworkUrlResolver.normalizeKey(entry.id)
            if (cleanId.isNotEmpty() && cleanId !in byAssetId) byAssetId[cleanId] = entry
            for (pid in entry.presetIds) {
                val clean = pid.trim().lowercase(Locale.ROOT)
                if (clean.isNotEmpty() && clean !in byPreset) byPreset[clean] = entry
            }
            for (cat in entry.categories) {
                val clean = cat.trim().lowercase(Locale.ROOT)
                if (clean.isNotEmpty() && clean !in byCategory) byCategory[clean] = entry
            }
        }
        return if (byPreset.isEmpty() && byAssetId.isEmpty() && byCategory.isEmpty()) AnimatedArtworkIndex.EMPTY
        else AnimatedArtworkIndex(byPreset, byAssetId, byCategory)
    }

    /**
     * Finds the exact authorized public animated asset in [manifest] for [template]:
     * 1. Explicit `presetIds` binding (highest priority).
     * 2. Exact `asset.id` matching `template.activity.largeImage`.
     * Returns `null` when no exact match exists so unrelated category GIFs are never assigned silently.
     */
    fun resolveAnimatedAssetForTemplate(
        template: AestheticTemplate,
        manifest: ArtworkManifest?
    ): ManifestArtworkEntry? = buildAnimatedIndex(manifest).resolve(template)

    /**
     * Fetches `manifest.json` from GitHub Pages over [SafeImageHttpClient] and syncs dynamic
     * mappings. Falls back gracefully to the bundled 46-PNG manifest if offline or if `manifest.json`
     * has not been published to `PresenceForge-assets` yet.
     */
    suspend fun fetchAndSync(
        client: OkHttpClient = SafeImageHttpClient.shared,
        manifestUrl: String = BuiltInArtworkUrlResolver.MANIFEST_URL
    ): PublicArtworkCatalogState.Loaded = withContext(Dispatchers.IO) {
        val parsedUrl = ImageUrlValidator.validateHttpsUrlSyntax(manifestUrl)
        if (parsedUrl.isFailure) {
            BuiltInArtworkUrlResolver.clearDynamicEntries()
            return@withContext PublicArtworkCatalogState.Loaded(
                manifest = builtInFallbackManifest(),
                fromRemoteManifest = false,
                syncedDynamicCount = 0,
                note = "Invalid manifest URL; using built-in 46 PNG catalog"
            )
        }
        try {
            val request = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "PresenceForge-Android/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext PublicArtworkCatalogState.Loaded(
                        manifest = builtInFallbackManifest(),
                        fromRemoteManifest = false,
                        syncedDynamicCount = 0,
                        note = "HTTP ${resp.code}"
                    )
                }
                val contentLength = resp.header("Content-Length")?.toLongOrNull()
                if (contentLength != null && contentLength > MAX_MANIFEST_BYTES) {
                    return@withContext PublicArtworkCatalogState.Loaded(
                        manifest = builtInFallbackManifest(),
                        fromRemoteManifest = false,
                        syncedDynamicCount = 0,
                        note = "Manifest too large"
                    )
                }
                val body = resp.body?.string().orEmpty()
                val validated = parseAndValidate(body)
                validated.fold(
                    onSuccess = { manifest ->
                        val synced = syncToResolver(manifest)
                        PublicArtworkCatalogState.Loaded(
                            manifest = manifest,
                            fromRemoteManifest = true,
                            syncedDynamicCount = synced
                        )
                    },
                    onFailure = { err ->
                        PublicArtworkCatalogState.Loaded(
                            manifest = builtInFallbackManifest(),
                            fromRemoteManifest = false,
                            syncedDynamicCount = 0,
                            note = err.message
                        )
                    }
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PublicArtworkCatalogState.Loaded(
                manifest = builtInFallbackManifest(),
                fromRemoteManifest = false,
                syncedDynamicCount = 0,
                note = t.message ?: t.javaClass.simpleName
            )
        }
    }
}
