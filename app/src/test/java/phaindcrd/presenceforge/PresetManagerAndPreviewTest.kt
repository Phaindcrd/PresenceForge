package phaindcrd.presenceforge

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.ui.components.ImageSourceClassifier
import phaindcrd.presenceforge.ui.components.ImageSourceKind
import phaindcrd.presenceforge.ui.preview.PresencePreviewFormatter
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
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
        for (reboundIp in listOf("127.0.0.1", "10.0.0.5", "169.254.169.254", "fd00::1")) {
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
        }

        // Public IP socket passes through to delegate
        delegateInvoked = false
        val publicSocket = object : Socket() {
            override fun getInetAddress(): InetAddress = publicAddr
        }
        factory.createSocket(publicSocket, "cdn.example.com", 443, true)
        assertTrue(delegateInvoked)
    }
}
