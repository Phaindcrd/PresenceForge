package phaindcrd.presenceforge

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.ui.components.ImageSourceClassifier
import phaindcrd.presenceforge.ui.components.ImageSourceKind
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import phaindcrd.presenceforge.ui.preview.PresencePreviewFormatter
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.UnknownHostException
import javax.net.ssl.SSLSocketFactory

class PresetManagerAndPreviewTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun presetTransferNormalizesTitlesFoldersAndDeduplicatesCaseInsensitively() {
        assertEquals("General", PresetTransfer.normalizeFolder("All"))
        assertEquals("General", PresetTransfer.normalizeFolder("  all  "))
        assertEquals("General", PresetTransfer.normalizeFolder("   "))
        assertEquals("Gaming", PresetTransfer.normalizeFolder("  Gaming\n "))

        assertEquals("Untitled Preset", PresetTransfer.normalizeTitle("  \n\t "))
        assertEquals("Night Session", PresetTransfer.normalizeTitle("Night\nSession"))

        val existing = listOf("Coding", "Coding (2)")
        assertEquals("coding (3)", PresetTransfer.deduplicateTitle("coding", existing))
        // Renaming a preset without changing its title keeps its own title
        assertEquals("Coding", PresetTransfer.deduplicateTitle("Coding", existing, ignoreCurrentTitle = "Coding"))

        val dup1 = PresetTransfer.buildDuplicateTitle("Coding", existing)
        assertEquals("Coding (Copy)", dup1)
        val dup2 = PresetTransfer.buildDuplicateTitle("Coding", existing + dup1)
        assertEquals("Coding (Copy) (2)", dup2)
    }

    @Test
    fun presetTransferRejectsUnsupportedSchemaAndOversizedJson() {
        val futureSchema = """{"schemaVersion":99,"presets":[{"title":"X","activity":{"name":"A"}}]}"""
        assertTrue(PresetTransfer.decodeBundle(json, futureSchema).isFailure)

        val nonObject = """[1, 2, 3]"""
        assertTrue(PresetTransfer.decodeBundle(json, nonObject).isFailure)

        val oversized = "{\"presets\":[{\"title\":\"${"a".repeat(600_000)}\",\"activity\":{\"name\":\"X\"}}]}"
        assertTrue(PresetTransfer.decodeBundle(json, oversized).isFailure)
    }

    @Test
    fun previewFormatterReflectsAllSupportedFieldsWithoutTouchingDiscord() {
        val act = ActivityModel(
            type = ActivityType.LISTENING,
            name = "Midnight Mix",
            details = "Lo-Fi Beats",
            detailsUrl = "https://example.com/mix",
            state = "Chilling",
            stateUrl = "https://example.com/state",
            statusDisplay = StatusDisplay.DETAILS,
            timeMode = TimeMode.START_AND_END,
            startEpoch = 1000L,
            endEpoch = 1200L,
            largeImage = "Cover_Key",
            largeText = "Album Art",
            smallImage = "https://cdn.example.com/badge.png",
            smallText = "Verified",
            inviteCoverImage = "https://cdn.example.com/invite.png",
            buttons = listOf(
                ActivityButtonModel("Listen", "https://example.com/1"),
                ActivityButtonModel("Website", "https://example.com/2"),
                ActivityButtonModel("ExtraIgnored", "https://example.com/3")
            ),
            partyCur = 2,
            partyMax = 4
        )

        val preview = PresencePreviewFormatter.format(
            activity = act,
            portalAssetUrls = mapOf("cover_key" to "https://cdn.discordapp.com/app-assets/1/2.png"),
            nowSec = 1050L,
            sessionStartSec = 1000L
        )

        assertEquals("Listening to", preview.verb)
        assertEquals("LISTENING TO Midnight Mix", preview.headerLine)
        assertEquals("Midnight Mix", preview.title)
        assertEquals("Lo-Fi Beats", preview.details)
        assertTrue(preview.detailsHasLink)
        assertEquals("Chilling (2 of 4)", preview.stateWithParty)
        assertTrue(preview.stateHasLink)
        assertEquals("Lo-Fi Beats", preview.compactSubject)
        assertEquals("https://cdn.discordapp.com/app-assets/1/2.png", preview.largeImageSource)
        assertEquals("Album Art", preview.largeTooltip)
        assertEquals("https://cdn.example.com/badge.png", preview.smallImageSource)
        assertEquals("Verified", preview.smallTooltip)
        assertTrue(preview.hasInviteCover)
        assertEquals(listOf("Listen", "Website"), preview.buttons)
        assertEquals("00:50 / 03:20", preview.timerText)
        assertEquals(0.25f, preview.progress ?: -1f, 0.001f)
        assertFalse(preview.hasLocalOnlyArtwork)
        assertFalse(preview.hasCleartextImageUrl)
        assertNull(preview.experimentalNote)
        assertFalse(preview.isEmpty)
    }

    @Test
    fun previewFormatterHandlesEmptyLocalCleartextExperimentalAndLongContentSafely() {
        val emptyPreview = PresencePreviewFormatter.format(ActivityModel())
        assertTrue(emptyPreview.isEmpty)
        assertEquals("PresenceForge", emptyPreview.title)
        assertNull(emptyPreview.timerText)

        val tricky = ActivityModel(
            type = ActivityType.STREAMING,
            name = "N".repeat(200),
            details = "D".repeat(200),
            largeImage = "file:///data/user/0/phaindcrd.presenceforge/files/library_images/a.png",
            smallImage = "http://insecure.example.com/b.png",
            partyCur = 5,
            partyMax = 2 // invalid party must not render "(5 of 2)"
        )
        val preview = PresencePreviewFormatter.format(tricky)
        assertTrue(preview.hasLocalOnlyArtwork)
        assertTrue(preview.hasCleartextImageUrl)
        assertNotNull(preview.experimentalNote)
        assertEquals("", preview.stateWithParty)
    }

    @Test
    fun imageClassifierAndSecurityHelpersEnforceHttpsAndStorageBoundaries() {
        assertEquals(ImageSourceKind.REMOTE_HTTP_CLEARTEXT, ImageSourceClassifier.classify("http://example.com/a.png"))
        assertFalse(ImageSourceClassifier.isRenderableByCoil("http://example.com/a.png"))
        assertTrue(ImageSourceClassifier.isRenderableByCoil("https://example.com/a.png"))

        assertTrue(LocalImageStorage.isPathInsideDirectory("/data/user/0/app/files/library_images/img.png", "/data/user/0/app/files/library_images"))
        assertFalse(LocalImageStorage.isPathInsideDirectory("/data/user/0/app/files/library_images_evil/x.png", "/data/user/0/app/files/library_images"))
        assertFalse(LocalImageStorage.isPathInsideDirectory("/data/user/0/app/files/datastore/prefs.pb", "/data/user/0/app/files/library_images"))

        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("127.0.0.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("192.168.1.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("10.0.0.5")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("0.0.0.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("100.64.0.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("198.18.0.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("fd00::1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("fc00::1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("2001:db8::1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("::ffff:127.0.0.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("::ffff:10.0.0.1")))
        assertTrue(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("93.184.216.34")))
        assertTrue(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("2606:2800:220:1:248:1893:25c8:1946")))

        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://cdn.example.com/icon.png").isSuccess)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("http://cdn.example.com/icon.png").isFailure)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://user:pass@cdn.example.com/icon.png").isFailure)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://cdn.example.com/a b.png").isFailure)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https:///icon.png").isFailure)

        val gh = GitHubRawHostAdapter.convertToRawUrl("https://github.com/user/repo/blob/main/dir/blob/icon.png")
        assertTrue(gh.isSuccess)
        assertEquals("https://raw.githubusercontent.com/user/repo/main/dir/blob/icon.png", gh.getOrThrow())
    }

    @Test
    fun presetTransferStripsLocalFilePathsOnExportAndImport() {
        val raw = ExportedPreset(
            title = "Local Path Preset",
            activity = ActivityModel(
                name = "Test",
                largeImage = "file:///data/user/0/phaindcrd.presenceforge/shared_prefs/secret.xml",
                smallImage = "/storage/emulated/0/DCIM/photo.jpg",
                inviteCoverImage = "https://cdn.example.com/cover.png"
            )
        )
        val encoded = PresetTransfer.encodeBundle(json, listOf(raw))
        assertFalse(encoded.contains("file://"))
        assertFalse(encoded.contains("/storage/"))

        val untrustedJson = """
            {
              "schemaVersion": 1,
              "presets": [{
                "title": "Imported",
                "activity": {
                  "name": "Test",
                  "largeImage": "file:///etc/hosts",
                  "smallImage": "content://com.android.providers/1",
                  "inviteCoverImage": "https://cdn.example.com/safe.png"
                }
              }]
            }
        """.trimIndent()
        val decoded = PresetTransfer.decodeBundle(json, untrustedJson).getOrThrow().single()
        assertEquals("", decoded.activity.largeImage)
        assertEquals("", decoded.activity.smallImage)
        assertEquals("https://cdn.example.com/safe.png", decoded.activity.inviteCoverImage)
    }

    @Test
    fun sslSocketFactoryBlocksDnsRebindingToPrivateIpBeforeTlsHandshake() {
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("64:ff9b::127.0.0.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("64:ff9b::10.0.0.1")))
        assertFalse(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("64:ff9b:1::1")))
        assertTrue(ImageUrlValidator.isPublicHostAddress(InetAddress.getByName("64:ff9b::93.184.216.34")))

        var delegateInvoked = false
        val fakeDelegate = object : SSLSocketFactory() {
            override fun getDefaultCipherSuites(): Array<String> = emptyArray()
            override fun getSupportedCipherSuites(): Array<String> = emptyArray()
            override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket {
                delegateInvoked = true
                return s
            }
            override fun createSocket(host: String, port: Int): Socket = throw UnsupportedOperationException()
            override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket = throw UnsupportedOperationException()
            override fun createSocket(host: InetAddress, port: Int): Socket {
                delegateInvoked = true
                return Socket()
            }
            override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket = throw UnsupportedOperationException()
        }

        val publicAddr = InetAddress.getByName("93.184.216.34")
        val factory = PublicAddressEnforcingSslSocketFactory(fakeDelegate, publicAddr)

        // Simulate DNS rebinding: underlying Socket connected to loopback or RFC1918 IP
        for (reboundIp in listOf("127.0.0.1", "10.0.0.5", "169.254.169.254", "fd00::1", "2002:7f00:0001::1")) {
            delegateInvoked = false
            var socketClosed = false
            val fakeReboundSocket = object : Socket() {
                override fun getInetAddress(): InetAddress = InetAddress.getByName(reboundIp)
                override fun close() { socketClosed = true }
            }
            val thrown = runCatching { factory.createSocket(fakeReboundSocket, "rebind.example.com", 443, true) }.exceptionOrNull()
            assertTrue("Expected IOException for $reboundIp", thrown is IOException)
            assertTrue("Socket must be closed for $reboundIp", socketClosed)
            assertFalse("TLS delegate must NOT be called for $reboundIp", delegateInvoked)

            val directThrown = runCatching { factory.createSocket(InetAddress.getByName(reboundIp), 443) }.exceptionOrNull()
            assertTrue("Expected IOException on direct InetAddress for $reboundIp", directThrown is IOException)
            assertFalse("TLS delegate must NOT be called on direct InetAddress for $reboundIp", delegateInvoked)
        }

        // Public IP socket passes through to delegate
        delegateInvoked = false
        val publicSocket = object : Socket() {
            override fun getInetAddress(): InetAddress = publicAddr
        }
        factory.createSocket(publicSocket, "cdn.example.com", 443, true)
        assertTrue(delegateInvoked)
    }

    @Test
    fun ianaSpecialPurposeIpv4AndIpv6TableDrivenValidation() {
        val ipv4Cases: List<Pair<String, Boolean>> = listOf(
            // Legitimate globally reachable IPv4 addresses (including IANA globally-reachable special blocks)
            "1.1.1.1" to true,
            "8.8.8.8" to true,
            "93.184.216.34" to true,
            "100.63.255.255" to true,
            "100.128.0.1" to true,
            "172.15.255.255" to true,
            "172.32.0.1" to true,
            "192.0.0.9" to true,     // PCP Anycast (RFC 7723, Globally Reachable: True)
            "192.0.0.10" to true,    // TURN Anycast (RFC 8155, Globally Reachable: True)
            "192.31.196.1" to true,  // AS112-v4 (RFC 7535, Globally Reachable: True)
            "192.52.193.1" to true,  // AMT (RFC 7450, Globally Reachable: True)
            "192.88.99.1" to true,   // Returned unicast after RFC 7526 deprecation (except .2)
            "192.175.48.1" to true,  // Direct Delegation AS112 (RFC 7534, Globally Reachable: True)
            "198.17.255.255" to true,
            "198.20.0.1" to true,
            "223.255.255.254" to true,
            // Non-globally-reachable / private / reserved IPv4 addresses
            "0.0.0.0" to false,
            "0.0.0.1" to false,
            "10.0.0.1" to false,
            "100.64.0.1" to false,
            "100.127.255.254" to false,
            "127.0.0.1" to false,
            "169.254.169.254" to false,
            "172.16.0.1" to false,
            "172.31.255.254" to false,
            "192.0.0.1" to false,    // RFC 7335 Service Continuity
            "192.0.0.8" to false,    // RFC 7600 IPv4 dummy
            "192.0.0.170" to false,  // RFC 8880 NAT64/DNS64 discovery
            "192.0.0.171" to false,
            "192.0.2.1" to false,    // TEST-NET-1
            "192.88.99.2" to false,  // RFC 6751 6a44-relay anycast (Globally Reachable: False)
            "192.168.1.1" to false,
            "198.18.0.1" to false,   // Benchmarking
            "198.19.255.254" to false,
            "198.51.100.1" to false, // TEST-NET-2
            "203.0.113.1" to false,  // TEST-NET-3
            "224.0.0.1" to false,    // Multicast
            "240.0.0.1" to false,    // Reserved
            "255.255.255.255" to false
        )
        for ((ip, expected) in ipv4Cases) {
            assertEquals("IPv4 $ip", expected, ImageUrlValidator.isPublicHostAddress(InetAddress.getByName(ip)))
        }

        val ipv6Cases: List<Pair<String, Boolean>> = listOf(
            // Legitimate globally reachable IPv6 addresses
            "2606:2800:220:1:248:1893:25c8:1946" to true,
            "2001:4860:4860::8888" to true,
            "2606:4700:4700::1111" to true,
            "2001:1::1" to true,     // PCP Anycast (RFC 7723)
            "2001:1::2" to true,     // TURN Anycast (RFC 8155)
            "2001:1::3" to true,     // DNS-SD Anycast (RFC 9665)
            "2001:3::1" to true,     // AMT (RFC 7450)
            "2001:4:112::1" to true, // AS112-v6 (RFC 7535)
            "2001:20::1" to true,    // ORCHIDv2 (RFC 7343)
            "2001:30::1" to true,    // Drone Remote ID DETs (RFC 9374)
            "3fff:1000::1" to true,  // Global unicast outside 3fff::/20
            "64:ff9b::93.184.216.34" to true, // Well-Known NAT64 with public IPv4 (RFC 6052)
            // Non-globally-reachable / special-purpose / transition / unallocated IPv6 addresses
            "::" to false,
            "::1" to false,
            "::127.0.0.1" to false,
            "::93.184.216.34" to false,        // Deprecated IPv4-compatible outside 2000::/3
            "::ffff:127.0.0.1" to false,
            "::ffff:10.0.0.1" to false,
            "::ffff:100.64.0.1" to false,
            "64:ff9b::127.0.0.1" to false,
            "64:ff9b::10.0.0.1" to false,
            "64:ff9b::192.0.2.1" to false,
            "64:ff9b:1::1" to false,           // Local-Use NAT64 (RFC 8215)
            "100::1" to false,                 // Discard-Only (RFC 6666)
            "100:0:0:1::1" to false,           // Dummy IPv6 Prefix (RFC 9780)
            "5f00::1" to false,                // Segment Routing SRv6 SIDs (RFC 9602)
            "2001::1" to false,                // Teredo (RFC 4380)
            "2001:1::4" to false,              // Unassigned in 2001::/23
            "2001:2::1" to false,              // Benchmarking (RFC 5180)
            "2001:10::1" to false,             // Deprecated ORCHID (RFC 4843)
            "2001:100::1" to false,            // Unassigned in 2001::/23
            "2001:db8::1" to false,            // Documentation (RFC 3849)
            "2002:7f00:0001::1" to false,      // 6to4 embedding loopback (RFC 3056)
            "2002:5db8:d822::1" to false,      // 6to4 transition (Globally Reachable: N/A)
            "3fff::1" to false,                // Documentation (RFC 9637)
            "3fff:0fff::1" to false,           // End of 3fff::/20
            "fc00::1" to false,                // Unique-Local (RFC 4193)
            "fd00::1" to false,                // Unique-Local (RFC 4193)
            "fe80::1" to false,                // Link-Local (RFC 4291)
            "fec0::1" to false,                // Deprecated Site-Local
            "ff02::1" to false,                // Multicast
            "4000::1" to false                 // Unallocated outside 2000::/3
        )
        for ((ip, expected) in ipv6Cases) {
            assertEquals("IPv6 $ip", expected, ImageUrlValidator.isPublicHostAddress(InetAddress.getByName(ip)))
        }

        // Exercise raw 16-byte IPv4-mapped IPv6 arrays directly (OpenJDK's InetAddress unwraps ::ffff:0:0/96 to 4-byte Inet4Address)
        fun rawV4MappedBytes(a: Int, b: Int, c: Int, d: Int): ByteArray =
            byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0xFF.toByte(), 0xFF.toByte(), a.toByte(), b.toByte(), c.toByte(), d.toByte())
        for ((octets, expected) in listOf(
            intArrayOf(127, 0, 0, 1) to false,
            intArrayOf(10, 0, 0, 1) to false,
            intArrayOf(192, 0, 0, 1) to false,
            intArrayOf(192, 88, 99, 2) to false,
            intArrayOf(192, 0, 0, 9) to true,
            intArrayOf(93, 184, 216, 34) to true
        )) {
            val raw = rawV4MappedBytes(octets[0], octets[1], octets[2], octets[3])
            assertEquals("16-byte ::ffff:${octets.joinToString(".")}", expected, ImageUrlValidator.isPublicIpv6Bytes(raw))
            assertEquals("InetAddress ::ffff:${octets.joinToString(".")}", expected, ImageUrlValidator.isPublicHostAddress(InetAddress.getByAddress(raw)))
        }
    }

    @Test
    fun encodeSingleStripsLocalDevicePathsWhileKeepingPublicUrls() {
        val raw = ExportedPreset(
            title = "Local Cover Test",
            folder = "General",
            tags = listOf("cover"),
            activity = ActivityModel(
                name = "Coding",
                largeImage = "file:///data/user/0/phaindcrd.presenceforge/files/local_covers/cover_1.jpg",
                smallImage = "content://com.android.providers.media.documents/document/image:1",
                inviteCoverImage = "https://cdn.discordapp.com/app-assets/123/456.png"
            )
        )
        val encoded = PresetTransfer.encodeSingle(json, raw)
        assertFalse("Single export must not leak /data/user/0", encoded.contains("/data/user/0"))
        assertFalse("Single export must not leak content://", encoded.contains("content://"))
        assertTrue("Public HTTPS URL should be preserved", encoded.contains("https://cdn.discordapp.com/app-assets/123/456.png"))
    }

    @Test
    fun validateHttpsUrlSyntaxRejectsParserDifferentialsAndNonStandardPorts() {
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://cdn.discordapp.com/app-assets/1/2.png").isSuccess)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://cdn.discordapp.com:443/app-assets/1/2.png").isSuccess)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://cdn.discordapp.com:8443/app-assets/1/2.png").isFailure)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://evil.com\\@cdn.discordapp.com/a.png").isFailure)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("https://user:pass@cdn.discordapp.com/a.png").isFailure)
        assertTrue(ImageUrlValidator.validateHttpsUrlSyntax("http://cdn.discordapp.com/a.png").isFailure)
    }

    @Test
    fun safeImageHttpClientDnsAndSocketFactoryBlockNonPublicAddressesAndBadRequests() {
        // 1. PublicAddressValidatingDns blocks private/loopback/mixed DNS responses and allows public ones
        val publicOnlyDns = PublicAddressValidatingDns(
            object : Dns {
                override fun lookup(hostname: String): List<InetAddress> = listOf(InetAddress.getByName("93.184.216.34"))
            }
        )
        assertEquals(1, publicOnlyDns.lookup("example.com").size)

        val mixedDns = PublicAddressValidatingDns(
            object : Dns {
                override fun lookup(hostname: String): List<InetAddress> =
                    listOf(InetAddress.getByName("93.184.216.34"), InetAddress.getByName("127.0.0.1"))
            }
        )
        var blockedMixed = false
        try {
            mixedDns.lookup("rebind.example")
        } catch (_: UnknownHostException) {
            blockedMixed = true
        }
        assertTrue("DNS returning any non-public IP must be rejected", blockedMixed)

        // 2. PublicAddressEnforcingSocketFactory blocks TCP connect to loopback/private IPs even if DNS was bypassed
        val sf = PublicAddressEnforcingSocketFactory()
        for (privateIp in listOf("127.0.0.1", "10.0.0.1", "169.254.169.254", "100.64.0.1", "::1", "fc00::1")) {
            var blocked = false
            try {
                sf.createSocket().connect(InetSocketAddress(InetAddress.getByName(privateIp), 443), 250)
            } catch (_: IOException) {
                blocked = true
            }
            assertTrue("SocketFactory must block TCP connect to $privateIp", blocked)
        }

        // 3. SafeImageHttpClient wires proxy=NO_PROXY, followSslRedirects=false, SocketFactory, and PublicAddressEnforcingSslSocketFactory
        val client = SafeImageHttpClient.create(dns = publicOnlyDns)
        assertEquals(Proxy.NO_PROXY, client.proxy)
        assertFalse("HTTPS-to-HTTP downgrade redirects must be disabled", client.followSslRedirects)
        assertTrue(client.socketFactory is PublicAddressEnforcingSocketFactory)
        assertTrue(client.sslSocketFactory is PublicAddressEnforcingSslSocketFactory)

        for (badUrl in listOf(
            "http://example.com/a.png",
            "https://user:pass@example.com/a.png",
            "https://example.com:8443/a.png"
        )) {
            var blocked = false
            try {
                client.newCall(Request.Builder().url(badUrl).build()).execute().close()
            } catch (_: IOException) {
                blocked = true
            }
            assertTrue("SafeImageHttpClient must reject $badUrl", blocked)
        }

        // 4. Unpinned PublicAddressEnforcingSslSocketFactory (Coil mode) blocks non-public connected peer sockets before TLS
        var delegateCalled = false
        val recordingDelegate = object : SSLSocketFactory() {
            override fun getDefaultCipherSuites(): Array<String> = emptyArray()
            override fun getSupportedCipherSuites(): Array<String> = emptyArray()
            override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket {
                delegateCalled = true
                return Socket()
            }
            override fun createSocket(host: String?, port: Int): Socket { delegateCalled = true; return Socket() }
            override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket { delegateCalled = true; return Socket() }
            override fun createSocket(host: InetAddress?, port: Int): Socket { delegateCalled = true; return Socket() }
            override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket { delegateCalled = true; return Socket() }
        }
        val coilSslFactory = PublicAddressEnforcingSslSocketFactory(delegate = recordingDelegate, pinnedAddress = null)
        val loopbackSocket = object : Socket() {
            override fun getInetAddress(): InetAddress = InetAddress.getByName("127.0.0.1")
        }
        var blockedTls = false
        try {
            coilSslFactory.createSocket(loopbackSocket, "rebind.example", 443, true)
        } catch (_: IOException) {
            blockedTls = true
        }
        assertTrue("Coil SSLSocketFactory must block non-public peer socket before TLS", blockedTls)
        assertFalse("Delegate TLS handshake must never run for non-public peer", delegateCalled)
    }

    @Test
    fun httpsPublicRequestInterceptorValidatesRedirectsAndContentLength() {
        fun executeStub(code: Int, location: String? = null, contentLength: String? = null): Response {
            val stubClient = OkHttpClient.Builder()
                .followRedirects(false)
                .addInterceptor(SafeImageHttpClient.HttpsPublicRequestInterceptor())
                .addInterceptor { chain ->
                    val b = Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(code)
                        .message("Stub")
                        .body("ok".toResponseBody())
                    location?.let { b.header("Location", it) }
                    contentLength?.let { b.header("Content-Length", it) }
                    b.build()
                }
                .build()
            return stubClient.newCall(Request.Builder().url("https://cdn.example.com/start.png").build()).execute()
        }

        // Valid HTTPS redirect on port 443 without credentials passes interceptor (hop then re-validated by DNS + SocketFactory + SSLSocketFactory)
        executeStub(code = 302, location = "https://cdn2.example.com/final.png").use { resp ->
            assertEquals(302, resp.code)
        }

        // Valid 200 under 10 MB passes
        executeStub(code = 200, contentLength = "1024").use { resp ->
            assertEquals(200, resp.code)
        }

        // Blocked redirects: HTTP downgrade, non-443 port, URL credentials, missing Location
        for (badLoc in listOf(
            "http://cdn.example.com/downgrade.png",
            "https://cdn.example.com:8443/port.png",
            "https://user:pass@cdn.example.com/creds.png",
            null
        )) {
            var blocked = false
            try {
                executeStub(code = 302, location = badLoc).close()
            } catch (_: IOException) {
                blocked = true
            }
            assertTrue("Interceptor must reject 302 redirect to $badLoc", blocked)
        }

        // Blocked oversized Content-Length (> 10 MB)
        var blockedOversized = false
        try {
            executeStub(code = 200, contentLength = (10L * 1024L * 1024L + 1L).toString()).close()
        } catch (_: IOException) {
            blockedOversized = true
        }
        assertTrue("Interceptor must reject Content-Length > 10 MB", blockedOversized)

        // Chunked / missing Content-Length response body exceeding cap must fail when read, while exact cap succeeds
        fun executeStreamStub(payloadBytes: ByteArray, maxBytes: Long): ByteArray {
            val stubClient = OkHttpClient.Builder()
                .followRedirects(false)
                .addInterceptor(SafeImageHttpClient.HttpsPublicRequestInterceptor(maxImageBytes = maxBytes))
                .addInterceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(Buffer().write(payloadBytes).asResponseBody(null, -1L))
                        .build()
                }
                .build()
            return stubClient.newCall(Request.Builder().url("https://cdn.example.com/chunked.png").build())
                .execute()
                .use { it.body!!.bytes() }
        }

        val exactPayload = ByteArray(128) { 0x2A }
        assertEquals(128, executeStreamStub(exactPayload, maxBytes = 128L).size)

        var blockedStreamOverflow = false
        try {
            executeStreamStub(ByteArray(129) { 0x2A }, maxBytes = 128L)
        } catch (_: IOException) {
            blockedStreamOverflow = true
        }
        assertTrue("Streaming body exceeding maxImageBytes without Content-Length header must throw IOException", blockedStreamOverflow)

        // Retired synthetic tpl_* drawables are removed; key classification and local path guards remain intact
        assertNull(TemplateArtworkResolver.resolveDrawableRes("tpl_gaming_ranked"))
        assertEquals(ImageSourceKind.DISCORD_ASSET_KEY, ImageSourceClassifier.classify("tpl_gaming_ranked"))
        assertTrue(LocalImageStorage.isPathInsideDirectory("/data/user/0/pkg/files/library_images/a.png", "/data/user/0/pkg/files/library_images"))
        assertFalse(LocalImageStorage.isPathInsideDirectory("/data/user/0/pkg/files/library_images_evil/a.png", "/data/user/0/pkg/files/library_images"))
    }

    @Test
    fun compactFriendsDmStatusLineNormalizesOnlinePrefixSpacing() {
        // Android aapt2 strips trailing whitespace from unquoted XML strings ("Online · " -> "Online ·")
        assertEquals(
            "Online · Playing Elden Ring",
            PresencePreviewFormatter.formatCompactStatusLine("Playing", "Elden Ring", "Online ·")
        )
        assertEquals(
            "Online · Listening to Midnight Vinyl",
            PresencePreviewFormatter.formatCompactStatusLine("Listening to", "Midnight Vinyl", "Online · ")
        )
        assertEquals(
            "Trực tuyến · Competing in Ranked Cup",
            PresencePreviewFormatter.formatCompactStatusLine("Competing in", "Ranked Cup", "Trực tuyến ·")
        )
        assertEquals(
            "Watching Cinema Night",
            PresencePreviewFormatter.formatCompactStatusLine("Watching", "Cinema Night", null)
        )
        assertEquals(
            "Online",
            PresencePreviewFormatter.formatCompactStatusLine("", "", "Online ·")
        )
    }
}
