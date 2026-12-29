package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.service.NowPlayingInfo
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class SecurityAndServiceHardeningTest {

    @Test
    fun nowPlayingArtUriRejectsUnsafePrivateAndMalformedUrlsWhileAllowingPublicHttps() {
        val fallback = "gif_lofi_rain"
        val unsafeUris = listOf(
            "http://cdn.example.com/art.png",
            "https://127.0.0.1/art.png",
            "https://192.168.1.10/art.png",
            "https://10.0.0.2/art.png",
            "https://localhost/art.png",
            "https://user:pass@cdn.example.com/art.png",
            "https://cdn.example.com:8443/art.png",
            "content://media/external/images/media/1",
            "file:///data/user/0/phaindcrd.presenceforge/files/cover.png",
            "https://cdn.example.com/art.png\nInjected"
        )

        for (bad in unsafeUris) {
            val info = NowPlayingInfo(
                title = "Midnight Rain",
                artist = "Lofi Artist",
                album = "Night Tape",
                artUri = bad,
                durationMs = 180_000L,
                positionMs = 30_000L,
                isPlaying = true
            )
            val act = info.toListeningActivity(fallback)
            assertEquals("Unsafe artUri should fall back cleanly: $bad", fallback, act.largeImage)
        }

        val validUrl = "https://i.scdn.co/image/ab67616d0000b273abcdef1234567890"
        val validAct = NowPlayingInfo(
            title = "Midnight Rain",
            artist = "Lofi Artist",
            album = "Night Tape",
            artUri = "  $validUrl  ",
            durationMs = 180_000L,
            positionMs = 30_000L,
            isPlaying = true
        ).toListeningActivity(fallback)
        assertEquals(validUrl, validAct.largeImage)
    }

    @Test
    fun androidBackupAndDataExtractionRulesExcludePrivateAppData() {
        val resDir = listOf(File("src/main/res"), File("app/src/main/res"))
            .firstOrNull { File(it, "xml/data_extraction_rules.xml").isFile }
            ?: error("Could not locate app/src/main/res/xml/data_extraction_rules.xml")

        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }

        val extractionDoc = factory.newDocumentBuilder().parse(File(resDir, "xml/data_extraction_rules.xml"))
        assertEquals(1, extractionDoc.getElementsByTagName("cloud-backup").length)
        assertEquals(1, extractionDoc.getElementsByTagName("device-transfer").length)
        assertTrue(extractionDoc.getElementsByTagName("exclude").length >= 2)
        assertEquals(0, extractionDoc.getElementsByTagName("include").length)

        val backupDoc = factory.newDocumentBuilder().parse(File(resDir, "xml/backup_rules.xml"))
        assertTrue(backupDoc.getElementsByTagName("exclude").length >= 1)
        assertEquals(0, backupDoc.getElementsByTagName("include").length)
    }
}
