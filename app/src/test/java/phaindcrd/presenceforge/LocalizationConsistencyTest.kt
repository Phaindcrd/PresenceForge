package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Repeatable JVM validation test for all 13 Android locale resource files.
 * Guards against missing/extra/duplicate keys, empty translations, unescaped apostrophes,
 * and mismatched printf format placeholders across locales.
 */
class LocalizationConsistencyTest {

    // Matches actual Android/Java printf format specifiers (e.g. %s, %1$s, %d, %2$d, %.1f) without matching prose like "100% on-device"
    private val formatSpecRegex = Regex("""%(?:(\d+)\$)?[-#+0,(]*\d*(?:\.\d+)?([sSdDfF])""")
    private val unescapedApostropheRegex = Regex("""(?<!\\)'""")

    private fun locateResDir(): File {
        val candidates = listOf(
            File("src/main/res"),
            File("app/src/main/res")
        )
        return candidates.firstOrNull { File(it, "values/strings.xml").isFile }
            ?: error("Could not locate app/src/main/res from working directory ${File("").absolutePath}")
    }

    private fun extractFormatSpecifiers(text: String): List<Pair<Int, Char>> {
        val out = mutableListOf<Pair<Int, Char>>()
        var autoPos = 1
        for (match in formatSpecRegex.findAll(text)) {
            val idxStr = match.groupValues[1]
            val typeChar = match.groupValues[2].first().lowercaseChar()
            val pos = if (idxStr.isNotEmpty()) idxStr.toInt() else autoPos++
            out += pos to typeChar
        }
        return out.distinct().sortedWith(compareBy<Pair<Int, Char>> { it.first }.thenBy { it.second })
    }

    private data class ParsedStrings(
        val entries: Map<String, String>,
        val duplicates: List<String>,
        val unescapedApostrophes: List<String>
    )

    private fun parseStringsXml(file: File): ParsedStrings {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val doc = factory.newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val entries = LinkedHashMap<String, String>()
        val duplicates = mutableListOf<String>()
        val badApos = mutableListOf<String>()

        for (i in 0 until nodes.length) {
            val elem = nodes.item(i) as Element
            val name = elem.getAttribute("name")
            val value = elem.textContent.orEmpty()
            if (entries.put(name, value) != null) {
                duplicates += name
            }
            val trimmed = value.trim()
            val isQuoted = trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2
            if (!isQuoted && unescapedApostropheRegex.containsMatchIn(value)) {
                badApos += name
            }
        }
        return ParsedStrings(entries, duplicates, badApos)
    }

    @Test
    fun allThirteenLocalesHaveKeyParityValidXmlEscapingAndCompatiblePlaceholders() {
        val resDir = locateResDir()
        val stringFiles = resDir.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("values") }
            ?.map { File(it, "strings.xml") }
            ?.filter { it.isFile }
            ?.sortedBy { it.parentFile.name }
            .orEmpty()

        assertEquals("Expected 13 locale strings.xml files (default + 12 translations)", 13, stringFiles.size)

        val baseFile = File(resDir, "values/strings.xml")
        val base = parseStringsXml(baseFile)
        assertTrue("Default strings.xml has duplicate keys: ${base.duplicates}", base.duplicates.isEmpty())
        assertTrue("Default strings.xml has unescaped apostrophes: ${base.unescapedApostrophes}", base.unescapedApostrophes.isEmpty())
        assertTrue("Default strings.xml should contain app strings", base.entries.size >= 300)

        for (file in stringFiles) {
            if (file.canonicalPath == baseFile.canonicalPath) continue
            val localeDir = file.parentFile.name
            val parsed = parseStringsXml(file)

            assertTrue("$localeDir has duplicate keys: ${parsed.duplicates}", parsed.duplicates.isEmpty())
            assertTrue("$localeDir has unescaped apostrophes: ${parsed.unescapedApostrophes}", parsed.unescapedApostrophes.isEmpty())

            val missing = base.entries.keys - parsed.entries.keys
            val extra = parsed.entries.keys - base.entries.keys
            assertTrue("$localeDir missing keys: $missing", missing.isEmpty())
            assertTrue("$localeDir extra keys: $extra", extra.isEmpty())

            for ((key, baseVal) in base.entries) {
                val locVal = parsed.entries.getValue(key)
                if (baseVal.isNotBlank()) {
                    assertTrue("$localeDir/$key must not be blank", locVal.isNotBlank())
                }
                assertEquals(
                    "Placeholder mismatch in $localeDir/$key",
                    extractFormatSpecifiers(baseVal),
                    extractFormatSpecifiers(locVal)
                )
            }
        }
    }
}
