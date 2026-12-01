package phaindcrd.presenceforge.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

data class ImageSearchResult(
    val title: String,
    val directImageUrl: String,
    val sourcePageUrl: String,
    val providerName: String
)

/**
 * Clean abstraction for optional future API-backed image search providers (e.g. Unsplash/Pixabay/Wikimedia).
 * No third-party API key is embedded in this client build.
 */
interface ImageSearchProvider {
    val name: String
    val requiresApiKey: Boolean
    suspend fun search(query: String): Result<List<ImageSearchResult>>
}

object ExternalImageSearchLauncher {
    enum class Source(val label: String, val urlTemplate: String) {
        WIKIMEDIA("Wikimedia Commons", "https://commons.wikimedia.org/w/index.php?search=%s&title=Special:MediaSearch&type=image"),
        UNSPLASH("Unsplash", "https://unsplash.com/s/photos/%s"),
        PIXABAY("Pixabay", "https://pixabay.com/images/search/%s/")
    }

    fun buildSearchUrl(source: Source, query: String): String {
        val encoded = URLEncoder.encode(query.trim().ifEmpty { "minimal dark abstract" }, "UTF-8")
        return source.urlTemplate.format(encoded)
    }

    fun openInBrowser(context: Context, source: Source, query: String): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(buildSearchUrl(source, query))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
