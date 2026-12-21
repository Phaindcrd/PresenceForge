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
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URL
import java.util.Locale
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocketFactory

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

/**
 * Wraps an [SSLSocketFactory] to defend against DNS-rebinding TOCTOU gaps between pre-connect DNS
 * validation and the actual TLS connection:
 * - On Android's OkHttp-backed [HttpsURLConnection], verifies the connected peer [Socket.getInetAddress]
 *   inside [createSocket(Socket, String, int, boolean)] BEFORE any TLS ClientHello or HTTP bytes are sent.
 * - On standard JVM [HttpsURLConnection], connects directly to the already-validated [pinnedAddress]
 *   while layering TLS over the original hostname to preserve SNI and X.509 hostname verification.
 */
internal class PublicAddressEnforcingSslSocketFactory(
    private val delegate: SSLSocketFactory,
    private val pinnedAddress: InetAddress,
    private val connectTimeoutMs: Int = 6000
) : SSLSocketFactory() {
    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket {
        val remote = s.inetAddress
        if (remote == null || !ImageUrlValidator.isPublicHostAddress(remote)) {
            runCatching { s.close() }
            throw IOException("Blocked connection to non-public IP address")
        }
        return delegate.createSocket(s, host, port, autoClose)
    }

    override fun createSocket(host: String, port: Int): Socket {
        if (!ImageUrlValidator.isPublicHostAddress(pinnedAddress)) {
            throw IOException("Blocked connection to non-public IP address")
        }
        val raw = Socket()
        try {
            raw.connect(InetSocketAddress(pinnedAddress, port), connectTimeoutMs)
            return delegate.createSocket(raw, host, port, true)
        } catch (t: Throwable) {
            runCatching { raw.close() }
            throw t
        }
    }

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket {
        if (!ImageUrlValidator.isPublicHostAddress(pinnedAddress)) {
            throw IOException("Blocked connection to non-public IP address")
        }
        val raw = Socket()
        try {
            raw.bind(InetSocketAddress(localHost, localPort))
            raw.connect(InetSocketAddress(pinnedAddress, port), connectTimeoutMs)
            return delegate.createSocket(raw, host, port, true)
        } catch (t: Throwable) {
            runCatching { raw.close() }
            throw t
        }
    }

    override fun createSocket(host: InetAddress, port: Int): Socket {
        if (!ImageUrlValidator.isPublicHostAddress(host)) {
            throw IOException("Blocked connection to non-public IP address")
        }
        return delegate.createSocket(host, port)
    }

    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket {
        if (!ImageUrlValidator.isPublicHostAddress(address)) {
            throw IOException("Blocked connection to non-public IP address")
        }
        return delegate.createSocket(address, port, localAddress, localPort)
    }
}

object ImageUrlValidator {
    private val allowed = setOf("image/png", "image/jpeg", "image/webp", "image/gif", "image/avif")

    private fun isPublicIpv4Bytes(b0: Int, b1: Int, b2: Int): Boolean {
        if (b0 == 0) return false                                // 0.0.0.0/8 ("this" network)
        if (b0 == 10) return false                               // 10.0.0.0/8 (RFC 1918)
        if (b0 == 100 && b1 in 64..127) return false             // 100.64.0.0/10 (RFC 6598 CGNAT)
        if (b0 == 127) return false                              // 127.0.0.0/8 (loopback)
        if (b0 == 169 && b1 == 254) return false                 // 169.254.0.0/16 (link-local)
        if (b0 == 172 && b1 in 16..31) return false              // 172.16.0.0/12 (RFC 1918)
        if (b0 == 192 && b1 == 0 && (b2 == 0 || b2 == 2)) return false // 192.0.0.0/24, 192.0.2.0/24
        if (b0 == 192 && b1 == 168) return false                 // 192.168.0.0/16 (RFC 1918)
        if (b0 == 198 && (b1 == 18 || b1 == 19)) return false    // 198.18.0.0/15 (benchmark)
        if (b0 == 198 && b1 == 51 && b2 == 100) return false     // 198.51.100.0/24 (TEST-NET-2)
        if (b0 == 203 && b1 == 0 && b2 == 113) return false      // 203.0.113.0/24 (TEST-NET-3)
        if (b0 >= 224) return false                              // 224.0.0.0/4 multicast + 240.0.0.0/4 reserved
        return true
    }

    internal fun isPublicHostAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) return false
        val bytes = address.address
        if (bytes.size == 4) {
            return isPublicIpv4Bytes(bytes[0].toInt() and 0xFF, bytes[1].toInt() and 0xFF, bytes[2].toInt() and 0xFF)
        }
        if (bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF
            // IPv6 Unique Local Address fc00::/7 (RFC 4193)
            if ((b0 and 0xFE) == 0xFC) return false
            // IPv6 Documentation prefix 2001:db8::/32 (RFC 3849)
            if (b0 == 0x20 && b1 == 0x01 && b2 == 0x0D && b3 == 0xB8) return false
            // NAT64 well-known 64:ff9b::/96 (RFC 6052) and local-use 64:ff9b:1::/48 (RFC 8215)
            if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B) {
                val b4 = bytes[4].toInt() and 0xFF
                val b5 = bytes[5].toInt() and 0xFF
                if (b4 == 0x00 && b5 == 0x01) return false // 64:ff9b:1::/48 local-use NAT64
                if ((4..11).all { bytes[it].toInt() == 0 }) {
                    return isPublicIpv4Bytes(bytes[12].toInt() and 0xFF, bytes[13].toInt() and 0xFF, bytes[14].toInt() and 0xFF)
                }
            }
            // IPv4-mapped IPv6 ::ffff:0:0/96
            val isV4Mapped = (0..9).all { bytes[it].toInt() == 0 } &&
                (bytes[10].toInt() and 0xFF) == 0xFF &&
                (bytes[11].toInt() and 0xFF) == 0xFF
            if (isV4Mapped) {
                return isPublicIpv4Bytes(bytes[12].toInt() and 0xFF, bytes[13].toInt() and 0xFF, bytes[14].toInt() and 0xFF)
            }
            // Deprecated IPv4-compatible IPv6 ::w.x.y.z/96
            val isV4Compat = (0..11).all { bytes[it].toInt() == 0 }
            if (isV4Compat) {
                return isPublicIpv4Bytes(bytes[12].toInt() and 0xFF, bytes[13].toInt() and 0xFF, bytes[14].toInt() and 0xFF)
            }
        }
        return true
    }

    internal fun validateHttpsUrlSyntax(rawUrl: String): Result<URL> {
        val url = rawUrl.trim()
        if (!url.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("URL must use https://"))
        }
        if (url.any { it.isWhitespace() || it.isISOControl() }) {
            return Result.failure(IllegalArgumentException("URL contains invalid characters"))
        }
        val parsed = runCatching { URL(url) }.getOrElse {
            return Result.failure(IllegalArgumentException("Malformed URL"))
        }
        if (!parsed.protocol.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("URL must use https://"))
        }
        if (!parsed.userInfo.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("Credentials in image URL are not allowed"))
        }
        if (parsed.host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Invalid URL host"))
        }
        return Result.success(parsed)
    }

    suspend fun validate(rawUrl: String): UrlValidationOutcome = withContext(Dispatchers.IO) {
        val parsed = validateHttpsUrlSyntax(rawUrl).getOrElse { err ->
            return@withContext UrlValidationOutcome(false, err.message ?: "Invalid URL")
        }
        var conn: HttpsURLConnection? = null
        try {
            val addrs = InetAddress.getAllByName(parsed.host)
            if (addrs.isEmpty() || addrs.any { !isPublicHostAddress(it) }) {
                return@withContext UrlValidationOutcome(false, "Private or local network URLs are not allowed")
            }
            val pinnedAddr = addrs.first()
            conn = (parsed.openConnection(Proxy.NO_PROXY) as HttpsURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 6000
                readTimeout = 6000
                instanceFollowRedirects = false
                sslSocketFactory = PublicAddressEnforcingSslSocketFactory(
                    delegate = HttpsURLConnection.getDefaultSSLSocketFactory(),
                    pinnedAddress = pinnedAddr,
                    connectTimeoutMs = 6000
                )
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
