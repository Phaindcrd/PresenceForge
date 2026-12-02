package phaindcrd.presenceforge.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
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

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String) : UpdateCheckState
    data class UpdateAvailable(val release: UpdateReleaseInfo) : UpdateCheckState
    data class Failed(val reason: String) : UpdateCheckState
}

object SemVerComparator {
    fun normalize(raw: String): String = raw.trim().removePrefix("v").removePrefix("V")

    fun parseParts(raw: String): List<Int>? {
        val clean = normalize(raw).substringBefore('-').substringBefore('+')
        if (clean.isEmpty()) return null
        val segments = clean.split('.')
        val nums = segments.map { it.toIntOrNull() ?: return null }
        return if (nums.isEmpty()) null else nums
    }

    /** Returns > 0 if candidate > current, 0 if equal, < 0 if older, null if invalid. */
    fun compare(candidate: String, current: String): Int? {
        val a = parseParts(candidate) ?: return null
        val b = parseParts(current) ?: return null
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }
}

object UpdateChecker {
    const val REPO_RELEASES_API = "https://api.github.com/repos/Phaindcrd/PresenceForge/releases/latest"
    const val REPO_RELEASES_WEB = "https://github.com/Phaindcrd/PresenceForge/releases"
    private val json = Json { ignoreUnknownKeys = true }

    fun evaluateReleaseJson(currentVersion: String, rawJson: String): UpdateCheckState {
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull()
            ?: return UpdateCheckState.Failed("Invalid release metadata received.")
        val tag = dto.tagName.trim()
        val cmp = SemVerComparator.compare(tag, currentVersion)
            ?: return UpdateCheckState.Failed("Invalid version format in release metadata.")
        return if (cmp > 0) {
            val url = dto.htmlUrl.trim().takeIf { it.startsWith("https://github.com/") } ?: REPO_RELEASES_WEB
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

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckState = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(REPO_RELEASES_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "PresenceForge-Android/$currentVersion")
            }
            val code = conn.responseCode
            val body = try {
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } finally {
                conn.disconnect()
            }
            when {
                code in 200..299 -> evaluateReleaseJson(currentVersion, body)
                code == 404 -> UpdateCheckState.UpToDate(SemVerComparator.normalize(currentVersion))
                code == 403 || code == 429 -> UpdateCheckState.Failed("GitHub API rate limit reached. Try again later.")
                else -> UpdateCheckState.Failed("Update server returned HTTP $code.")
            }
        }.getOrElse { err ->
            UpdateCheckState.Failed(err.message ?: "Unable to reach update server.")
        }
    }
}
