package phaindcrd.presenceforge.domain

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import phaindcrd.presenceforge.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Locale
import java.util.UUID

data class UrlValidationOutcome(val ok: Boolean, val message: String, val mimeType: String = "", val sizeBytes: Long = -1L)

interface ImageHostAdapter {
    val name: String
    suspend fun resolvePublicUrl(input: String): Result<String>
}

class GitHubRawHostAdapter : ImageHostAdapter {
    override val name = "GitHub Raw"
    override suspend fun resolvePublicUrl(input: String): Result<String> = convertToRawUrl(input)

    companion object {
        fun convertToRawUrl(input: String): Result<String> {
            val t = input.trim()
            val conv = when {
                t.startsWith("https://github.com/", ignoreCase = true) && t.contains("/blob/") ->
                    t.replaceFirst("https://github.com/", "https://raw.githubusercontent.com/", ignoreCase = true)
                        .replaceFirst("/blob/", "/")
                t.startsWith("https://github.com/", ignoreCase = true) && t.contains("/raw/") ->
                    t.replaceFirst("https://github.com/", "https://raw.githubusercontent.com/", ignoreCase = true)
                        .replaceFirst("/raw/", "/")
                else -> t
            }
            return if (conv.startsWith("https://raw.githubusercontent.com/", ignoreCase = true)) Result.success(conv)
            else Result.failure(IllegalArgumentException("Paste a GitHub blob or raw URL."))
        }
    }
}

object ImageUrlValidator {
    private val allowed = setOf("image/png", "image/jpeg", "image/webp", "image/gif", "image/avif")

    internal fun isPublicHostAddress(address: InetAddress): Boolean =
        !address.isAnyLocalAddress &&
            !address.isLoopbackAddress &&
            !address.isLinkLocalAddress &&
            !address.isSiteLocalAddress &&
            !address.isMulticastAddress

    suspend fun validate(rawUrl: String): UrlValidationOutcome = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("https://", ignoreCase = true)) {
            return@withContext UrlValidationOutcome(false, "URL must use https://")
        }
        var conn: HttpURLConnection? = null
        try {
            val parsed = URL(url)
            val host = parsed.host
            if (host.isNullOrBlank()) {
                return@withContext UrlValidationOutcome(false, "Invalid URL host")
            }
            val addrs = InetAddress.getAllByName(host)
            if (addrs.isEmpty() || addrs.any { !isPublicHostAddress(it) }) {
                return@withContext UrlValidationOutcome(false, "Private or local network URLs are not allowed")
            }
            conn = (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 6000
                readTimeout = 6000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "PresenceForge-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            val mime = conn.contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
            val len = conn.contentLengthLong
            when {
                code in 300..399 -> UrlValidationOutcome(false, "Redirect (HTTP $code) — paste the direct https:// image URL")
                code !in 200..299 -> UrlValidationOutcome(false, "HTTP $code")
                mime.isEmpty() -> UrlValidationOutcome(false, "Server did not report an image Content-Type")
                mime !in allowed -> UrlValidationOutcome(false, "Unsupported MIME: $mime", mime, len)
                len > 10L * 1024 * 1024 -> UrlValidationOutcome(false, "Too large (>10 MB)", mime, len)
                else -> UrlValidationOutcome(true, "OK · $mime · ${if (len > 0) "${len / 1024} KB" else "size unknown"}", mime, len)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            UrlValidationOutcome(false, "Network error: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }
}

object SquareImageCropper {
    suspend fun cropTo1024Png(context: Context, uri: Uri, zoom: Float = 1f): Result<File> = withContext(Dispatchers.IO) {
        var src: Bitmap? = null
        var sq: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            src = LocalImageStorage.decodeSampledBitmap(context, uri, reqMaxDim = 2048)
                ?: error("Invalid or unreadable image")
            val clampedZoom = zoom.coerceIn(1f, 4f)
            val side = (minOf(src.width, src.height) / clampedZoom).toInt().coerceAtLeast(1)
            val x = ((src.width - side) / 2).coerceAtLeast(0)
            val y = ((src.height - side) / 2).coerceAtLeast(0)
            sq = Bitmap.createBitmap(src, x, y, side, side)
            scaled = Bitmap.createScaledBitmap(sq, 1024, 1024, true)
            val outDir = LocalImageStorage.libraryImagesDir(context)
            val outFile = File(outDir, "pf_icon_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
            val ok = FileOutputStream(outFile).use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!ok) {
                runCatching { outFile.delete() }
                error("Failed to save cropped PNG")
            }
            Result.success(outFile)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            if (scaled != null && scaled !== sq && !scaled.isRecycled) scaled.recycle()
            if (sq != null && sq !== src && !sq.isRecycled) sq.recycle()
            if (src != null && !src.isRecycled) src.recycle()
        }
    }
}
