package phaindcrd.presenceforge.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = ""
)

data class UpdateReleaseInfo(
    val version: String,
    val title: String,
    val releaseNotes: String,
    val publishedDate: String,
    val releaseUrl: String
)

enum class UpdateVersionTone {
    LATEST,
    OUTDATED,
    NEUTRAL
}

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String) : UpdateCheckState
    data class NoReleases(val currentVersion: String) : UpdateCheckState
    data class UpdateAvailable(val release: UpdateReleaseInfo) : UpdateCheckState
    data class Failed(val reason: String) : UpdateCheckState
}

object SemVerComparator {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith('v', ignoreCase = true)) trimmed.substring(1) else trimmed
    }

    fun parseParts(raw: String): List<Int>? {
        val normalized = normalize(raw).substringBefore('+')
        if (normalized.endsWith('-')) return null
        val clean = normalized.substringBefore('-')
        if (clean.isEmpty()) return null
        val segments = clean.split('.')
        val nums = segments.map { part ->
            if (part.isEmpty() || part.any { it !in '0'..'9' }) return null
            part.toIntOrNull() ?: return null
        }
        return if (nums.isEmpty()) null else nums
    }

    private fun extractPreRelease(raw: String): String? {
        val normalized = normalize(raw).substringBefore('+')
        val idx = normalized.indexOf('-')
        if (idx < 0) return null
        val suffix = normalized.substring(idx + 1)
        return suffix.ifEmpty { null }
    }

    private fun comparePreRelease(aPre: String, bPre: String): Int {
        val aIds = aPre.split('.')
        val bIds = bPre.split('.')
        val minLen = minOf(aIds.size, bIds.size)
        for (i in 0 until minLen) {
            val ai = aIds[i]
            val bi = bIds[i]
            if (ai == bi) continue
            val aNum = ai.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toLongOrNull()
            val bNum = bi.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toLongOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1 // numeric identifiers have lower precedence than non-numeric per SemVer 2.0.0
                bNum != null -> 1
                else -> ai.compareTo(bi)
            }
        }
        return aIds.size.compareTo(bIds.size)
    }

    /**
     * Compares two semantic version strings (numeric dot segments + optional pre-release suffix).
     * Returns > 0 if candidate > current, 0 if equal, < 0 if older, or null if either is invalid.
     */
    fun compare(candidate: String, current: String): Int? {
        val a = parseParts(candidate) ?: return null
        val b = parseParts(current) ?: return null
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        val aPre = extractPreRelease(candidate)
        val bPre = extractPreRelease(current)
        return when {
            aPre == null && bPre == null -> 0
            aPre == null && bPre != null -> 1   // stable > pre-release
            aPre != null && bPre == null -> -1  // pre-release < stable
            else -> comparePreRelease(aPre!!, bPre!!)
        }
    }
}

object UpdateChecker {
    const val REPO_RELEASES_API = "https://api.github.com/repos/Phaindcrd/PresenceForge/releases/latest"
    const val REPO_RELEASES_WEB = ProjectLinks.RELEASES
    private const val MAX_RESPONSE_BYTES = 512 * 1024
    private val json = Json { ignoreUnknownKeys = true }

    internal fun readBoundedUtf8(stream: InputStream?, maxBytes: Int = MAX_RESPONSE_BYTES): String {
        if (stream == null) return ""
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (total < maxBytes) {
                val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    fun evaluateReleaseJson(currentVersion: String, rawJson: String): UpdateCheckState {
        if (rawJson.isBlank()) {
            return UpdateCheckState.Failed("Empty response from GitHub API.")
        }
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull()
            ?: return UpdateCheckState.Failed("Invalid release metadata received.")
        if (dto.draft || dto.prerelease) {
            return UpdateCheckState.NoReleases(SemVerComparator.normalize(currentVersion))
        }
        val tag = dto.tagName.trim()
        if (tag.isEmpty()) {
            return UpdateCheckState.Failed("Release metadata is missing a version tag.")
        }
        val cmp = SemVerComparator.compare(tag, currentVersion)
            ?: return UpdateCheckState.Failed("Invalid version format in release tag ($tag).")
        return if (cmp > 0) {
            val url = dto.htmlUrl.trim()
                .takeIf { isAllowedReleasePageUrl(it) }
                ?: REPO_RELEASES_WEB
            val dateOnly = dto.publishedAt.take(10)
            UpdateCheckState.UpdateAvailable(
                UpdateReleaseInfo(
                    version = SemVerComparator.normalize(tag),
                    title = dto.name.ifBlank { "PresenceForge v${SemVerComparator.normalize(tag)}" },
                    releaseNotes = dto.body.trim(),
                    publishedDate = dateOnly,
                    releaseUrl = url
                )
            )
        } else {
            UpdateCheckState.UpToDate(SemVerComparator.normalize(currentVersion))
        }
    }

    internal fun isAllowedReleasePageUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.contains('\\') || trimmed.any { ch -> ch.isWhitespace() || ch.isISOControl() }) return false
        val parsed = runCatching { URL(trimmed) }.getOrNull() ?: return false
        val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
        return parsed.protocol.equals("https", ignoreCase = true) &&
            uri.scheme.equals("https", ignoreCase = true) &&
            parsed.host.equals("github.com", ignoreCase = true) &&
            uri.host.equals("github.com", ignoreCase = true) &&
            parsed.port == -1 &&
            uri.port == -1 &&
            parsed.userInfo.isNullOrEmpty() &&
            uri.rawUserInfo.isNullOrEmpty() &&
            parsed.path.startsWith("/Phaindcrd/PresenceForge/releases/")
    }

    internal fun isAllowedGitHubApiRedirect(location: String?): Boolean {
        val trimmed = location?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.contains('\\') || trimmed.any { ch -> ch.isWhitespace() || ch.isISOControl() }) return false
        val parsed = runCatching { URL(trimmed) }.getOrNull() ?: return false
        val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
        return parsed.protocol.equals("https", ignoreCase = true) &&
            uri.scheme.equals("https", ignoreCase = true) &&
            parsed.host.equals("api.github.com", ignoreCase = true) &&
            uri.host.equals("api.github.com", ignoreCase = true) &&
            parsed.port == -1 &&
            uri.port == -1 &&
            parsed.userInfo.isNullOrEmpty() &&
            uri.rawUserInfo.isNullOrEmpty() &&
            parsed.path.startsWith("/")
    }

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckState = withContext(Dispatchers.IO) {
        var currentUrl = REPO_RELEASES_API
        var hops = 0
        try {
            while (hops <= 2) {
                var conn: HttpsURLConnection? = null
                try {
                    conn = (URL(currentUrl).openConnection() as HttpsURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                        instanceFollowRedirects = false
                        useCaches = false
                        setRequestProperty("Accept", "application/vnd.github+json")
                        setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                        setRequestProperty("User-Agent", "PresenceForge-Android/$currentVersion")
                    }
                    val code = conn.responseCode
                    if (code in 301..308) {
                        val next = conn.getHeaderField("Location")
                        if (!isAllowedGitHubApiRedirect(next)) {
                            return@withContext UpdateCheckState.Failed("Blocked unexpected redirect from GitHub API (HTTP $code).")
                        }
                        currentUrl = next!!.trim()
                        hops++
                        continue
                    }
                    return@withContext when {
                        code in 200..299 -> evaluateReleaseJson(currentVersion, readBoundedUtf8(conn.inputStream))
                        code == 404 -> UpdateCheckState.NoReleases(SemVerComparator.normalize(currentVersion))
                        code == 403 || code == 429 -> UpdateCheckState.Failed("GitHub API rate limit reached. Try again later.")
                        else -> UpdateCheckState.Failed("GitHub returned HTTP $code.")
                    }
                } finally {
                    conn?.disconnect()
                }
            }
            UpdateCheckState.Failed("Too many redirects while checking GitHub.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SocketTimeoutException) {
            UpdateCheckState.Failed("Connection timed out while checking GitHub.")
        } catch (_: UnknownHostException) {
            UpdateCheckState.Failed("No internet connection or unable to reach GitHub.")
        } catch (io: IOException) {
            UpdateCheckState.Failed(io.message ?: "Network error while checking updates.")
        } catch (err: Exception) {
            UpdateCheckState.Failed(err.message ?: "Unexpected error while checking updates.")
        }
    }

    fun resolveVersionTone(state: UpdateCheckState): UpdateVersionTone = when (state) {
        is UpdateCheckState.UpToDate,
        is UpdateCheckState.NoReleases -> UpdateVersionTone.LATEST
        is UpdateCheckState.UpdateAvailable -> UpdateVersionTone.OUTDATED
        UpdateCheckState.Idle,
        UpdateCheckState.Checking,
        is UpdateCheckState.Failed -> UpdateVersionTone.NEUTRAL
    }

    fun hasUpdateAvailable(state: UpdateCheckState): Boolean =
        state is UpdateCheckState.UpdateAvailable
}

/**
 * Process-scoped update state holder shared between the bottom navigation bar (Settings update dot)
 * and SettingsScreen's Check for Updates card. Performs at most one silent read-only check on startup
 * without surfacing transient offline errors unless the user explicitly checks.
 */
object AppUpdateMonitor {
    private val _state = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val state: StateFlow<UpdateCheckState> = _state.asStateFlow()

    private val startupChecked = AtomicBoolean(false)
    private val inFlight = AtomicBoolean(false)

    suspend fun checkOnStartupIfNeeded(
        currentVersion: String,
        fetcher: suspend (String) -> UpdateCheckState = UpdateChecker::checkLatestRelease
    ) {
        if (!startupChecked.compareAndSet(false, true)) return
        if (!inFlight.compareAndSet(false, true)) return
        try {
            val result = fetcher(currentVersion)
            if (result !is UpdateCheckState.Failed) {
                _state.value = result
            }
        } catch (ce: CancellationException) {
            startupChecked.set(false)
            throw ce
        } finally {
            inFlight.set(false)
        }
    }

    suspend fun checkNow(
        currentVersion: String,
        fetcher: suspend (String) -> UpdateCheckState = UpdateChecker::checkLatestRelease
    ) {
        if (!inFlight.compareAndSet(false, true)) return
        startupChecked.set(true)
        _state.value = UpdateCheckState.Checking
        try {
            _state.value = fetcher(currentVersion)
        } catch (ce: CancellationException) {
            _state.value = UpdateCheckState.Idle
            throw ce
        } finally {
            inFlight.set(false)
        }
    }

    internal fun resetForTesting() {
        startupChecked.set(false)
        inFlight.set(false)
        _state.value = UpdateCheckState.Idle
    }
}
