package phaindcrd.presenceforge.domain

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UrlValidationOutcome(val ok: Boolean, val message: String, val mimeType: String = "", val sizeBytes: Long = -1L)

interface ImageHostAdapter {
    val name: String
    suspend fun resolvePublicUrl(input: String): Result<String>
}

class DirectUrlHostAdapter : ImageHostAdapter {
    override val name = "Direct HTTPS URL"
    override suspend fun resolvePublicUrl(input: String): Result<String> =
        if (input.trim().startsWith("https://")) Result.success(input.trim())
        else Result.failure(IllegalArgumentException("URL must start with https://"))
}

class GitHubRawHostAdapter : ImageHostAdapter {
    override val name = "GitHub Raw"
    override suspend fun resolvePublicUrl(input: String): Result<String> {
        val t = input.trim()
        val conv = if (t.startsWith("https://github.com/") && t.contains("/blob/"))
            t.replace("https://github.com/", "https://raw.githubusercontent.com/").replace("/blob/", "/")
        else t
        return if (conv.startsWith("https://raw.githubusercontent.com/")) Result.success(conv)
        else Result.failure(IllegalArgumentException("Paste a GitHub blob or raw URL."))
    }
}

object ImageUrlValidator {
    private val allowed = setOf("image/png", "image/jpeg", "image/webp", "image/gif", "image/avif")

    suspend fun validate(rawUrl: String): UrlValidationOutcome = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("https://")) return@withContext UrlValidationOutcome(false, "URL must use https://")
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 6000
                readTimeout = 6000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            val mime = conn.contentType?.substringBefore(';')?.lowercase().orEmpty()
            val len = conn.contentLengthLong
            conn.disconnect()
            when {
                code !in 200..299 -> UrlValidationOutcome(false, "HTTP $code")
                mime.isNotEmpty() && mime !in allowed -> UrlValidationOutcome(false, "Unsupported MIME: $mime", mime, len)
                len > 10L * 1024 * 1024 -> UrlValidationOutcome(false, "Too large (>10 MB)", mime, len)
                else -> UrlValidationOutcome(true, "OK · $mime · ${if (len > 0) "${len / 1024} KB" else "size unknown"}", mime, len)
            }
        }.getOrElse { UrlValidationOutcome(false, "Network error: ${it.message}") }
    }
}

object SquareImageCropper {
    suspend fun cropTo1024Png(context: Context, uri: Uri, zoom: Float = 1f): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = LocalImageStorage.decodeSampledBitmap(context, uri, reqMaxDim = 2048)
                ?: error("Invalid or unreadable image")
            val clampedZoom = zoom.coerceIn(1f, 4f)
            val side = (minOf(src.width, src.height) / clampedZoom).toInt().coerceAtLeast(1)
            val x = ((src.width - side) / 2).coerceAtLeast(0)
            val y = ((src.height - side) / 2).coerceAtLeast(0)
            val sq = Bitmap.createBitmap(src, x, y, side, side)
            val scaled = Bitmap.createScaledBitmap(sq, 1024, 1024, true)
            val outDir = LocalImageStorage.libraryImagesDir(context)
            val outFile = File(outDir, "pf_icon_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (sq !== src) sq.recycle()
            if (scaled !== sq) scaled.recycle()
            src.recycle()
            outFile
        }
    }
}
