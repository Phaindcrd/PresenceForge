package phaindcrd.presenceforge.domain

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import phaindcrd.presenceforge.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.SocketAddress
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.security.KeyStore
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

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
 * - On OkHttp-backed [HttpsURLConnection] and Coil's OkHttpClient, verifies the connected peer
 *   [Socket.getInetAddress] inside [createSocket(Socket, String, int, boolean)] BEFORE any TLS
 *   ClientHello or HTTP bytes are sent.
 * - On standard JVM [HttpsURLConnection] when [pinnedAddress] is supplied, connects directly to
 *   the already-validated [pinnedAddress] while layering TLS over the original hostname to preserve
 *   SNI and X.509 hostname verification.
 */
internal class PublicAddressEnforcingSslSocketFactory(
    private val delegate: SSLSocketFactory,
    private val pinnedAddress: InetAddress? = null,
    private val connectTimeoutMs: Int = 6000
) : SSLSocketFactory() {
    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    private fun resolveTargetAddress(host: String): InetAddress {
        val pinned = pinnedAddress
        if (pinned != null) {
            if (!ImageUrlValidator.isPublicHostAddress(pinned)) {
                throw IOException("Blocked connection to non-public IP address")
            }
            return pinned
        }
        val addrs = InetAddress.getAllByName(host)
        if (addrs.isEmpty() || addrs.any { !ImageUrlValidator.isPublicHostAddress(it) }) {
            throw IOException("Blocked connection to non-public IP address")
        }
        return addrs.first()
    }

    override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket {
        val remote = s.inetAddress
        if (remote == null || !ImageUrlValidator.isPublicHostAddress(remote)) {
            runCatching { s.close() }
            throw IOException("Blocked connection to non-public IP address")
        }
        return delegate.createSocket(s, host, port, autoClose)
    }

    override fun createSocket(host: String, port: Int): Socket {
        val target = resolveTargetAddress(host)
        val raw = Socket()
        try {
            raw.connect(InetSocketAddress(target, port), connectTimeoutMs)
            return delegate.createSocket(raw, host, port, true)
        } catch (t: Throwable) {
            runCatching { raw.close() }
            throw t
        }
    }

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket {
        val target = resolveTargetAddress(host)
        val raw = Socket()
        try {
            raw.bind(InetSocketAddress(localHost, localPort))
            raw.connect(InetSocketAddress(target, port), connectTimeoutMs)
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

    /**
     * Checks IPv4 address octets against the IANA IPv4 Special-Purpose Address Registry (RFC 6890 / RFC 8190).
     * Rejects blocks where Globally Reachable is False (or multicast/broadcast/reserved), while
     * preserving explicitly globally reachable allocations (e.g. 192.0.0.9/32, 192.0.0.10/32,
     * 192.31.196.0/24, 192.52.193.0/24, 192.175.48.0/24).
     */
    private fun isPublicIpv4Bytes(b0: Int, b1: Int, b2: Int, b3: Int): Boolean {
        if (b0 == 0) return false                                // 0.0.0.0/8 ("This network", RFC 791)
        if (b0 == 10) return false                               // 10.0.0.0/8 (Private-Use, RFC 1918)
        if (b0 == 100 && b1 in 64..127) return false             // 100.64.0.0/10 (Shared Address Space / CGNAT, RFC 6598)
        if (b0 == 127) return false                              // 127.0.0.0/8 (Loopback, RFC 1122)
        if (b0 == 169 && b1 == 254) return false                 // 169.254.0.0/16 (Link-Local, RFC 3927)
        if (b0 == 172 && b1 in 16..31) return false              // 172.16.0.0/12 (Private-Use, RFC 1918)
        if (b0 == 192 && b1 == 0 && b2 == 0) {                   // 192.0.0.0/24 (IETF Protocol Assignments, RFC 6890)
            return b3 == 9 || b3 == 10                           // Only PCP (192.0.0.9) & TURN (192.0.0.10) anycast are Globally Reachable
        }
        if (b0 == 192 && b1 == 0 && b2 == 2) return false        // 192.0.2.0/24 (TEST-NET-1, RFC 5737)
        if (b0 == 192 && b1 == 88 && b2 == 99 && b3 == 2) return false // 192.88.99.2/32 (6a44-relay anycast, RFC 6751)
        if (b0 == 192 && b1 == 168) return false                 // 192.168.0.0/16 (Private-Use, RFC 1918)
        if (b0 == 198 && (b1 == 18 || b1 == 19)) return false    // 198.18.0.0/15 (Benchmarking, RFC 2544)
        if (b0 == 198 && b1 == 51 && b2 == 100) return false     // 198.51.100.0/24 (TEST-NET-2, RFC 5737)
        if (b0 == 203 && b1 == 0 && b2 == 113) return false      // 203.0.113.0/24 (TEST-NET-3, RFC 5737)
        if (b0 >= 224) return false                              // 224.0.0.0/4 multicast + 240.0.0.0/4 reserved + 255.255.255.255/32 broadcast
        return true
    }

    /**
     * Checks IPv6 address bytes against IANA IPv6 Global Unicast (2000::/3) and the IANA IPv6
     * Special-Purpose Address Registry (RFC 6890 / RFC 8190 / RFC 9602 / RFC 9637 / RFC 9780).
     */
    internal fun isPublicIpv6Bytes(bytes: ByteArray): Boolean {
        fun u8(idx: Int): Int = bytes[idx].toInt() and 0xFF
        val b0 = u8(0)
        val b1 = u8(1)
        val b2 = u8(2)
        val b3 = u8(3)

        // IPv4-mapped IPv6 ::ffff:0:0/96 (dual-stack representation: judge by embedded IPv4)
        val isV4Mapped = (0..9).all { bytes[it].toInt() == 0 } && u8(10) == 0xFF && u8(11) == 0xFF
        if (isV4Mapped) {
            return isPublicIpv4Bytes(u8(12), u8(13), u8(14), u8(15))
        }

        // Well-Known NAT64 prefix 64:ff9b::/96 (RFC 6052 — Globally Reachable when embedded IPv4 is public)
        val isWellKnownNat64 = b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B && (4..11).all { bytes[it].toInt() == 0 }
        if (isWellKnownNat64) {
            return isPublicIpv4Bytes(u8(12), u8(13), u8(14), u8(15))
        }

        // Everything outside IANA Global Unicast 2000::/3 is non-global:
        // covers ::/128, ::1/128, ::w.x.y.z/96, 64:ff9b:1::/48, 100::/64 (Discard-Only),
        // 100:0:0:1::/64 (Dummy RFC 9780), 5f00::/16 (SRv6 RFC 9602), fc00::/7 (ULA),
        // fe80::/10 (Link-Local), fec0::/10 (Site-Local), ff00::/8 (Multicast), and unallocated IETF space.
        if ((b0 and 0xE0) != 0x20) return false

        // 2001::/23 (IETF Protocol Assignments, RFC 2928 — Globally Reachable: False unless specifically allocated)
        if (b0 == 0x20 && b1 == 0x01 && (b2 and 0xFE) == 0x00) {
            val isAnycast1 = b2 == 0x00 && b3 == 0x01 && (4..14).all { bytes[it].toInt() == 0 } && u8(15) in 1..3
            val isAmt = b2 == 0x00 && b3 == 0x03
            val isAs112V6 = b2 == 0x00 && b3 == 0x04 && u8(4) == 0x01 && u8(5) == 0x12
            val isOrchidV2 = b2 == 0x00 && (b3 and 0xF0) == 0x20
            val isDroneDet = b2 == 0x00 && (b3 and 0xF0) == 0x30
            return isAnycast1 || isAmt || isAs112V6 || isOrchidV2 || isDroneDet
        }

        // 2001:db8::/32 (Documentation, RFC 3849)
        if (b0 == 0x20 && b1 == 0x01 && b2 == 0x0D && b3 == 0xB8) return false

        // 2002::/16 (6to4 transition prefix, RFC 3056 — Globally Reachable: N/A, embeds IPv4)
        if (b0 == 0x20 && b1 == 0x02) return false

        // 3fff::/20 (Documentation, RFC 9637)
        if (b0 == 0x3F && b1 == 0xFF && (b2 and 0xF0) == 0x00) return false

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
        return when (bytes.size) {
            4 -> isPublicIpv4Bytes(
                bytes[0].toInt() and 0xFF,
                bytes[1].toInt() and 0xFF,
                bytes[2].toInt() and 0xFF,
                bytes[3].toInt() and 0xFF
            )
            16 -> isPublicIpv6Bytes(bytes)
            else -> false
        }
    }

    private val animatedMimeTypes: Set<String> = setOf("image/gif", "image/webp", "image/avif")
    private val animatedExtensions: List<String> = listOf(".gif", ".webp", ".avif")

    fun isAnimatedMimeType(mimeType: String?): Boolean {
        val clean = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return clean in animatedMimeTypes
    }

    /**
     * Returns true only if [rawUrl] passes strict HTTPS syntax validation and points to a path
     * ending in a Discord-supported animated image extension (.gif, .webp, .avif).
     */
    fun isLikelyAnimatedUrl(rawUrl: String): Boolean {
        val parsed = validateHttpsUrlSyntax(rawUrl).getOrNull() ?: return false
        val path = parsed.path.orEmpty().lowercase(Locale.ROOT)
        return animatedExtensions.any { path.endsWith(it) }
    }

    internal fun validateHttpsUrlSyntax(rawUrl: String): Result<URL> {
        val url = rawUrl.trim()
        if (!url.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("URL must use https://"))
        }
        if (url.any { it.isWhitespace() || it.isISOControl() } || url.contains('\\')) {
            return Result.failure(IllegalArgumentException("URL contains invalid characters"))
        }
        val parsed = runCatching { URL(url) }.getOrElse {
            return Result.failure(IllegalArgumentException("Malformed URL"))
        }
        val uri = runCatching { URI(url) }.getOrElse {
            return Result.failure(IllegalArgumentException("Malformed URL"))
        }
        if (!parsed.protocol.equals("https", ignoreCase = true) || !uri.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("URL must use https://"))
        }
        if (!parsed.userInfo.isNullOrEmpty() || !uri.rawUserInfo.isNullOrEmpty()) {
            return Result.failure(IllegalArgumentException("Credentials in image URL are not allowed"))
        }
        if (parsed.port != -1 && parsed.port != 443) {
            return Result.failure(IllegalArgumentException("Only standard HTTPS port 443 is allowed"))
        }
        val host = parsed.host.orEmpty()
        if (host.isBlank() || !host.equals(uri.host, ignoreCase = true)) {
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

/**
 * Custom OkHttp [Dns] that rejects any hostname resolving to a non-globally-reachable IPv4/IPv6
 * address (loopback, RFC 1918 private, CGNAT, link-local, ULA, metadata, documentation, etc.)
 * before a TCP socket is opened.
 */
internal class PublicAddressValidatingDns(
    private val delegate: Dns = Dns.SYSTEM,
    private val cacheTtlMs: Long = 60_000L,
    private val nowMsProvider: () -> Long = { System.currentTimeMillis() }
) : Dns {
    private data class CachedEntry(val addresses: List<InetAddress>, val expiresAtMs: Long)
    private val cache = ConcurrentHashMap<String, CachedEntry>()

    override fun lookup(hostname: String): List<InetAddress> {
        val key = hostname.lowercase(Locale.ROOT)
        val now = nowMsProvider()
        if (cacheTtlMs > 0L) {
            val hit = cache[key]
            if (hit != null && hit.expiresAtMs > now && hit.addresses.isNotEmpty()) {
                return hit.addresses
            }
        }
        val addresses = delegate.lookup(hostname)
        if (addresses.isEmpty() || addresses.any { !ImageUrlValidator.isPublicHostAddress(it) }) {
            cache.remove(key)
            throw UnknownHostException("Blocked non-public address resolution for $hostname")
        }
        if (cacheTtlMs > 0L && cache.size < 64) {
            cache[key] = CachedEntry(addresses, now + cacheTtlMs)
        }
        return addresses
    }
}

/**
 * Custom [SocketFactory] whose sockets verify the peer [InetSocketAddress] against
 * [ImageUrlValidator.isPublicHostAddress] inside [Socket.connect] BEFORE any TCP SYN packets
 * are sent, eliminating DNS-rebinding TOCTOU gaps across OkHttp connections and redirects.
 */
internal class PublicAddressEnforcingSocketFactory : SocketFactory() {
    private class ValidatingSocket : Socket() {
        override fun connect(endpoint: SocketAddress?) {
            verifyEndpoint(endpoint)
            super.connect(endpoint)
        }

        override fun connect(endpoint: SocketAddress?, timeout: Int) {
            verifyEndpoint(endpoint)
            super.connect(endpoint, timeout)
        }

        private fun verifyEndpoint(endpoint: SocketAddress?) {
            val inet = endpoint as? InetSocketAddress
                ?: throw IOException("Blocked non-IP socket destination")
            val addr = inet.address
            if (addr == null || !ImageUrlValidator.isPublicHostAddress(addr)) {
                throw IOException("Blocked TCP connection to non-public IP address")
            }
        }
    }

    override fun createSocket(): Socket = ValidatingSocket()

    override fun createSocket(host: String, port: Int): Socket {
        val addrs = InetAddress.getAllByName(host)
        if (addrs.isEmpty() || addrs.any { !ImageUrlValidator.isPublicHostAddress(it) }) {
            throw IOException("Blocked TCP connection to non-public IP address")
        }
        return ValidatingSocket().apply { connect(InetSocketAddress(addrs.first(), port)) }
    }

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket {
        val addrs = InetAddress.getAllByName(host)
        if (addrs.isEmpty() || addrs.any { !ImageUrlValidator.isPublicHostAddress(it) }) {
            throw IOException("Blocked TCP connection to non-public IP address")
        }
        return ValidatingSocket().apply {
            bind(InetSocketAddress(localHost, localPort))
            connect(InetSocketAddress(addrs.first(), port))
        }
    }

    override fun createSocket(host: InetAddress, port: Int): Socket {
        if (!ImageUrlValidator.isPublicHostAddress(host)) {
            throw IOException("Blocked TCP connection to non-public IP address")
        }
        return ValidatingSocket().apply { connect(InetSocketAddress(host, port)) }
    }

    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket {
        if (!ImageUrlValidator.isPublicHostAddress(address)) {
            throw IOException("Blocked TCP connection to non-public IP address")
        }
        return ValidatingSocket().apply {
            bind(InetSocketAddress(localAddress, localPort))
            connect(InetSocketAddress(address, port))
        }
    }
}

/**
 * Builds a hardened OkHttpClient for Coil remote image loading:
 * - Enforces HTTPS-only, empty userInfo, standard port 443, and no URL parser differentials on every request & redirect hop.
 * - Blocks HTTPS -> HTTP protocol downgrades (`followSslRedirects(false)`).
 * - Bypasses local proxies (`Proxy.NO_PROXY`).
 * - Validates resolved IPv4/IPv6 addresses in both [PublicAddressValidatingDns] and [PublicAddressEnforcingSocketFactory].
 * - Enforces bounded timeouts and rejects responses advertising > 10 MB payloads.
 */
object SafeImageHttpClient {
    private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L

    internal fun validateHttpUrl(url: okhttp3.HttpUrl) {
        if (!url.isHttps) {
            throw IOException("Blocked non-HTTPS image request")
        }
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) {
            throw IOException("Blocked image request containing URL credentials")
        }
        if (url.port != 443) {
            throw IOException("Blocked image request on non-standard port ${url.port}")
        }
    }

    private class ByteLimitedResponseBody(
        private val delegate: ResponseBody,
        private val maxBytes: Long
    ) : ResponseBody() {
        private val limitedSource: BufferedSource by lazy {
            object : ForwardingSource(delegate.source()) {
                private var totalRead = 0L

                override fun read(sink: Buffer, byteCount: Long): Long {
                    if (totalRead > maxBytes) {
                        throw IOException("Blocked oversized image response (>$maxBytes bytes)")
                    }
                    val remaining = maxBytes - totalRead
                    val toRead = if (remaining < Long.MAX_VALUE) minOf(byteCount, remaining + 1L) else byteCount
                    val read = super.read(sink, toRead)
                    if (read > 0L) {
                        totalRead += read
                        if (totalRead > maxBytes) {
                            throw IOException("Blocked oversized image response (>$maxBytes bytes)")
                        }
                    }
                    return read
                }
            }.buffer()
        }

        override fun contentType(): MediaType? = delegate.contentType()
        override fun contentLength(): Long = delegate.contentLength()
        override fun source(): BufferedSource = limitedSource
        override fun close() = delegate.close()
    }

    internal class HttpsPublicRequestInterceptor(
        private val maxImageBytes: Long = MAX_IMAGE_BYTES
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            validateHttpUrl(req.url)
            val resp = chain.proceed(req)
            if (resp.isRedirect) {
                val loc = resp.header("Location")
                val target = loc?.let { req.url.resolve(it) }
                if (target == null) {
                    resp.close()
                    throw IOException("Blocked malformed image redirect")
                }
                try {
                    validateHttpUrl(target)
                } catch (e: IOException) {
                    resp.close()
                    throw e
                }
                return resp
            }
            val contentLen = resp.header("Content-Length")?.toLongOrNull()
            if (contentLen != null && contentLen > maxImageBytes) {
                resp.close()
                throw IOException("Blocked oversized image response ($contentLen bytes)")
            }
            val body = resp.body
            if (body != null && body !is ByteLimitedResponseBody) {
                return resp.newBuilder()
                    .body(ByteLimitedResponseBody(body, maxImageBytes))
                    .build()
            }
            return resp
        }
    }

    private fun defaultX509TrustManager(): X509TrustManager {
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tmf.init(null as KeyStore?)
        return tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    val shared: OkHttpClient by lazy { create() }

    fun create(dns: Dns = PublicAddressValidatingDns()): OkHttpClient {
        val guard = HttpsPublicRequestInterceptor()
        val sslFactory = PublicAddressEnforcingSslSocketFactory(
            delegate = HttpsURLConnection.getDefaultSSLSocketFactory(),
            pinnedAddress = null,
            connectTimeoutMs = 12_000
        )
        val dispatcher = Dispatcher().apply {
            // Moderate per-host concurrency prevents 12+ simultaneous 5-8 MB GIFs from starving each other into timeouts
            maxRequests = 24
            maxRequestsPerHost = 6
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .proxy(Proxy.NO_PROXY)
            .dns(dns)
            .socketFactory(PublicAddressEnforcingSocketFactory())
            .sslSocketFactory(sslFactory, defaultX509TrustManager())
            .followRedirects(true)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .addInterceptor(guard)
            .addNetworkInterceptor(guard)
            .build()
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
