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
            ?.sortedBy { it.parentFile?.name.orEmpty() }
            .orEmpty()

        assertEquals("Expected 13 locale strings.xml files (default + 12 translations)", 13, stringFiles.size)

        val baseFile = File(resDir, "values/strings.xml")
        val base = parseStringsXml(baseFile)
        assertTrue("Default strings.xml has duplicate keys: ${base.duplicates}", base.duplicates.isEmpty())
        assertTrue("Default strings.xml has unescaped apostrophes: ${base.unescapedApostrophes}", base.unescapedApostrophes.isEmpty())
        assertTrue("Default strings.xml should contain app strings", base.entries.size >= 300)

        for (file in stringFiles) {
            if (file.canonicalPath == baseFile.canonicalPath) continue
            val localeDir = file.parentFile?.name.orEmpty()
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

    @Test
    fun nonEnglishLocalesDoNotLeaveUntranslatedEnglishProse() {
        val resDir = locateResDir()
        val base = parseStringsXml(File(resDir, "values/strings.xml")).entries

        // Properly documented keys that legitimately remain identical to English across one or more locales
        // (proper nouns, acronyms, brand names, technical standards, or true cross-language cognates).
        val intentionallySharedKeys = setOf(
            "app_name",
            "about_android_label",
            "about_sdk_label",
            "about_version_label",
            "about_hl_diagnostics",
            "action_ok",
            "cat_anime_manga",
            "cat_cybercore",
            "cat_dark_fantasy",
            "cat_y2k",
            "diag_badge_ok",
            "diag_badge_error",
            "diag_share_title",
            "health_no",
            "lib_badge_discord_gif",
            "lib_badge_gif",
            "lib_img_badge_url",
            "lib_tab_images",
            "lib_tab_presets",
            "lib_tab_style",
            "nav_studio",
            "notif_action_pause",
            "notif_status_error",
            "quest_notif_session_fallback",
            "settings_app_id",
            "settings_refresh_auto",
            "settings_refresh_hz",
            "settings_sdk_section",
            "status_error_prefix",
            "studio_tab_vars",
            "text_style_compact",
            "theme_cyberpunk_neon",
            "theme_discord_blurple",
            "theme_monochrome",
            "theme_sakura_pastel",
            "theme_synthwave",
            "theme_vaporwave",
            // True Romance-language cognates & unit abbreviations (fr: Public/Console/Possible/Duo, es/fr/it/pt: min/m/s, it: PC / Desktop)
            "act_privacy_public",
            "quest_cert_possible",
            "quest_plat_console",
            "quest_plat_pc",
            "quests_progress_min",
            "quests_timer_progress",
            "studio_party_duo",
            "studio_party_trio"
        )

        val localeFiles = resDir.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("values-") }
            ?.map { File(it, "strings.xml") }
            ?.filter { it.isFile }
            ?.sortedBy { it.parentFile?.name.orEmpty() }
            .orEmpty()

        val suspicious = mutableListOf<String>()
        for (file in localeFiles) {
            val localeDir = file.parentFile?.name.orEmpty()
            val entries = parseStringsXml(file).entries
            for ((key, enVal) in base) {
                if (key in intentionallySharedKeys) continue
                val locVal = entries[key] ?: continue
                if (locVal == enVal && enVal.any { it.isLetter() }) {
                    suspicious += "$localeDir/$key = \"$enVal\""
                }
            }
        }
        assertTrue(
            "Found untranslated English strings in non-English locales (${suspicious.size}):\n${suspicious.take(25).joinToString("\n")}",
            suspicious.isEmpty()
        )
    }

    @Test
    fun defaultStringsXmlContainsNoUnusedKeys() {
        val resDir = locateResDir()
        val mainDir = resDir.parentFile ?: error("Cannot locate app/src/main")
        val baseKeys = parseStringsXml(File(resDir, "values/strings.xml")).entries.keys

        val sourceCorpus = buildString {
            mainDir.walkTopDown()
                .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
                .filterNot { it.parentFile?.name?.startsWith("values") == true }
                .forEach { append(it.readText(Charsets.UTF_8)).append('\n') }
        }

        val unused = baseKeys.filter { key ->
            !sourceCorpus.contains("R.string.$key") && !sourceCorpus.contains("@string/$key")
        }
        assertTrue("Unused string keys found in values/strings.xml: $unused", unused.isEmpty())
    }

    @Test
    fun uiLabelLocalizerCoversAllDomainAndEngineEnums() {
        val loc = phaindcrd.presenceforge.ui.theme.UiLabelLocalizer
        assertEquals(
            phaindcrd.presenceforge.engine.ActivityType.entries.size,
            phaindcrd.presenceforge.engine.ActivityType.entries.map { loc.activityTypeRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.engine.StatusDisplay.entries.size,
            phaindcrd.presenceforge.engine.StatusDisplay.entries.map { loc.statusDisplayRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.engine.PartyPrivacy.entries.size,
            phaindcrd.presenceforge.engine.PartyPrivacy.entries.map { loc.partyPrivacyRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.engine.TimeMode.entries.size,
            phaindcrd.presenceforge.engine.TimeMode.entries.map { loc.timeModeRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.data.db.TriggerType.entries.size,
            phaindcrd.presenceforge.data.db.TriggerType.entries.map { loc.triggerTypeRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.domain.ScheduleDay.entries.size,
            phaindcrd.presenceforge.domain.ScheduleDay.entries.map { loc.scheduleDayRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.data.db.QuestType.entries.size,
            phaindcrd.presenceforge.data.db.QuestType.entries.map { loc.questTypeRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.data.db.QuestPlatform.entries.size,
            phaindcrd.presenceforge.data.db.QuestPlatform.entries.map { loc.questPlatformRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.data.db.QuestSourceKind.entries.size,
            phaindcrd.presenceforge.data.db.QuestSourceKind.entries.map { loc.questSourceRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.data.db.QuestStatus.entries.size,
            phaindcrd.presenceforge.data.db.QuestStatus.entries.map { loc.questStatusRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.domain.VerificationLevel.entries.size,
            phaindcrd.presenceforge.domain.VerificationLevel.entries.map { loc.verificationLevelRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.domain.CauseCertainty.entries.size,
            phaindcrd.presenceforge.domain.CauseCertainty.entries.map { loc.causeCertaintyRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.domain.WorkflowStepState.entries.size,
            phaindcrd.presenceforge.domain.WorkflowStepState.entries.map { loc.workflowStepStateRes(it) }.toSet().size
        )
        assertEquals(
            phaindcrd.presenceforge.domain.ExtractionConfidence.entries.size,
            phaindcrd.presenceforge.domain.ExtractionConfidence.entries.map { loc.extractionConfidenceRes(it) }.toSet().size
        )
    }
}
