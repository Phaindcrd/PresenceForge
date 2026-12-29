package phaindcrd.presenceforge

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer
import phaindcrd.presenceforge.ui.preview.PresencePreviewFormatter
import java.io.File

class ArtworkManifestPipelineTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun locateBaselineManifest(): File {
        val candidates = listOf(
            File("tools/assets-pipeline/baseline-manifest.json"),
            File("../tools/assets-pipeline/baseline-manifest.json")
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate tools/assets-pipeline/baseline-manifest.json from ${File("").absolutePath}")
    }

    @Test
    fun baselineManifestParsesCleanlyAndCoversAllBuiltInHostedAssets() {
        val raw = locateBaselineManifest().readText(Charsets.UTF_8)
        val parsed = ArtworkManifestCatalog.parseAndValidate(raw).getOrThrow()

        assertEquals(1, parsed.schemaVersion)
        assertEquals(BuiltInArtworkUrlResolver.BASE_URL, parsed.baseUrl)
        assertEquals(BuiltInArtworkUrlResolver.builtInHostedPaths.size, parsed.assets.size)
        assertEquals(BuiltInArtworkUrlResolver.builtInHostedPaths.keys, parsed.assets.map { it.id }.toSet())
        assertTrue(parsed.assets.none { it.id.startsWith("tpl_") || it.id.startsWith("badge_") })
        assertTrue(parsed.assets.any { it.isAnimatedGifOrWebp })
    }

    @Test
    fun dynamicPersonalGifManifestMapsToPresetPreviewAndDiscordPayloadWithoutCodeChanges() {
        val sampleManifestJson = """
            {
              "schemaVersion": 1,
              "baseUrl": "https://phaindcrd.github.io/PresenceForge-assets/assets/",
              "updatedAt": "2026-12-22T22:00:00Z",
              "assets": [
                {
                  "id": "gif_anime_sakura_owner",
                  "path": "gif/anime/sakura_owner.gif",
                  "originalFilename": "sakura_loop.gif",
                  "format": "gif",
                  "animated": true,
                  "frameCount": 24,
                  "width": 512,
                  "height": 512,
                  "sizeBytes": 420000,
                  "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                  "categories": ["anime"],
                  "presetIds": ["anime_sakura_blade"],
                  "attribution": "Owner Personal Archive",
                  "permission": "owner-authorized-public"
                }
              ]
            }
        """.trimIndent()

        try {
            val manifest = ArtworkManifestCatalog.parseAndValidate(sampleManifestJson).getOrThrow()
            val synced = ArtworkManifestCatalog.syncToResolver(manifest)
            assertEquals(1, synced)

            val tpl = BuiltInTemplates.all.first { it.id == "anime_sakura_blade" }
            val resolvedEntry = ArtworkManifestCatalog.resolveAnimatedAssetForTemplate(tpl, manifest)
            assertNotNull(resolvedEntry)
            assertEquals("gif_anime_sakura_owner", resolvedEntry!!.id)

            // ActivityModel keeps compact manifest key while preview and Discord payload resolve to HTTPS GIF URL
            val act = tpl.activityWithManifestArtwork(DecorationLevel.MEDIUM, manifest)
            assertEquals("gif_anime_sakura_owner", act.largeImage)
            assertTrue(ActivityValidator.validate(act).isValid)

            val expectedUrl = "https://phaindcrd.github.io/PresenceForge-assets/assets/gif/anime/sakura_owner.gif"
            assertEquals(expectedUrl, DiscordAssetSanitizer.sanitizeForDiscordPayload(act.largeImage))

            val preview = PresencePreviewFormatter.format(act)
            assertEquals(expectedUrl, preview.largeImageSource)
            assertFalse(preview.hasLocalOnlyArtwork)

            // Search and animated filter find the manifest-linked template
            assertTrue(BuiltInTemplates.filter(query = "sakura_loop.gif", manifest = manifest).any { it.id == tpl.id })
            assertTrue(BuiltInTemplates.filter(animatedOnly = true, manifest = manifest).any { it.id == tpl.id })

            // Round-trips cleanly through PresetTransfer without schema change
            val encoded = PresetTransfer.encodeSingle(json, ExportedPreset(tpl.title, tpl.folder, tpl.tags, act))
            val decoded = PresetTransfer.decodeBundle(json, encoded).getOrThrow()
            assertEquals(act, decoded.first().activity)
        } finally {
            BuiltInArtworkUrlResolver.clearDynamicEntries()
        }
    }

    @Test
    fun malformedDuplicateStaticOrOversizedManifestsAreRejectedSafely() {
        val baseEntry = """
            {
              "id": "gif_test_1",
              "path": "gif/anime/test_1.gif",
              "format": "gif",
              "animated": true,
              "frameCount": 8,
              "width": 512,
              "height": 512,
              "sizeBytes": 120000,
              "sha256": "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
              "attribution": "Owner",
              "permission": "owner-authorized-public"
            }
        """.trimIndent()

        // Unsupported schemaVersion
        assertTrue(ArtworkManifestCatalog.parseAndValidate("""{"schemaVersion":99,"baseUrl":"${BuiltInArtworkUrlResolver.BASE_URL}","assets":[$baseEntry]}""").isFailure)

        // Wrong host baseUrl
        assertTrue(ArtworkManifestCatalog.parseAndValidate("""{"schemaVersion":1,"baseUrl":"https://evil.example.com/assets/","assets":[$baseEntry]}""").isFailure)

        // Duplicate IDs
        assertTrue(ArtworkManifestCatalog.parseAndValidate("""{"schemaVersion":1,"baseUrl":"${BuiltInArtworkUrlResolver.BASE_URL}","assets":[$baseEntry,$baseEntry]}""").isFailure)

        // Static GIF pretending to be animated (frameCount = 1)
        val fakeAnimated = baseEntry.replace("\"frameCount\": 8", "\"frameCount\": 1")
        assertTrue(ArtworkManifestCatalog.parseAndValidate("""{"schemaVersion":1,"baseUrl":"${BuiltInArtworkUrlResolver.BASE_URL}","assets":[$fakeAnimated]}""").isFailure)

        // Path traversal
        val traversal = baseEntry.replace("gif/anime/test_1.gif", "gif/anime/../../evil.gif")
        assertTrue(ArtworkManifestCatalog.parseAndValidate("""{"schemaVersion":1,"baseUrl":"${BuiltInArtworkUrlResolver.BASE_URL}","assets":[$traversal]}""").isFailure)

        // Exceeds 8 MiB budget
        val oversized = baseEntry.replace("120000", "9000000")
        assertTrue(ArtworkManifestCatalog.parseAndValidate("""{"schemaVersion":1,"baseUrl":"${BuiltInArtworkUrlResolver.BASE_URL}","assets":[$oversized]}""").isFailure)

        // Missing attribution
        val noAttr = baseEntry.replace("\"Owner\"", "\"\"")
        assertTrue(ArtworkManifestCatalog.parseAndValidate("""{"schemaVersion":1,"baseUrl":"${BuiltInArtworkUrlResolver.BASE_URL}","assets":[$noAttr]}""").isFailure)
    }

    @Test
    fun animatedArtworkIndexPrioritizesPresetIdThenAssetIdAndNeverSilentlyAssignsUnrelatedCategoryGif() {
        val catEntry = ManifestArtworkEntry(
            id = "gif_anime_category_default",
            path = "gif/anime/category_default.gif",
            originalFilename = "cat_loop.gif",
            format = "gif",
            animated = true,
            frameCount = 12,
            width = 512,
            height = 512,
            sizeBytes = 120_000L,
            categories = listOf("anime")
        )
        val directEntry = ManifestArtworkEntry(
            id = "gif_anime_sakura_direct",
            path = "gif/anime/sakura_direct.gif",
            originalFilename = "direct_sakura.gif",
            format = "gif",
            animated = true,
            frameCount = 16,
            width = 512,
            height = 512,
            sizeBytes = 140_000L,
            categories = listOf("anime"),
            presetIds = listOf("anime_sakura_blade")
        )
        val kaguyaTpl = BuiltInTemplates.all.first { it.id == "aes_cpk_kaguya_peace" }
        val assetIdEntry = ManifestArtworkEntry(
            id = kaguyaTpl.activity.largeImage,
            path = "gif/anime/cpk_kaguya_peace.gif",
            originalFilename = "cpk_kaguya_peace.gif",
            format = "gif",
            animated = true,
            frameCount = 24,
            width = 512,
            height = 512,
            sizeBytes = 180_000L,
            categories = listOf("anime")
        )
        val manifest = ArtworkManifest(
            schemaVersion = 1,
            baseUrl = BuiltInArtworkUrlResolver.BASE_URL,
            assets = listOf(catEntry, directEntry, assetIdEntry)
        )
        val index = ArtworkManifestCatalog.buildAnimatedIndex(manifest)
        val sakuraTpl = BuiltInTemplates.all.first { it.id == "anime_sakura_blade" }
        val staticAnimeTpl = BuiltInTemplates.all.first {
            it.aestheticCategory == AestheticCategory.ANIME_MANGA &&
                it.id != "anime_sakura_blade" &&
                !it.hasHostedDiscordGif
        }

        // Priority 1: Explicit presetIds match takes precedence
        assertEquals(directEntry.id, index.resolve(sakuraTpl)?.id)
        assertTrue(index.hasExplicitPresetBinding(sakuraTpl.id))

        // Priority 2: Exact asset.id match resolves animated template deterministically without presetIds
        assertEquals(assetIdEntry.id, index.resolve(kaguyaTpl)?.id)
        assertFalse(index.hasExplicitPresetBinding(kaguyaTpl.id))

        // Deterministic null when no exact match exists: category-only GIF MUST NOT hijack static anime template
        assertNull(index.resolve(staticAnimeTpl))
        assertEquals(
            staticAnimeTpl.activity.largeImage,
            staticAnimeTpl.activityWithManifestArtwork(DecorationLevel.CLEAN, manifest).largeImage
        )
        // Explicit opt-in category fallback remains available when callers deliberately request it
        assertEquals(catEntry.id, index.resolveCategoryFallback(AestheticCategory.ANIME_MANGA)?.id)

        // Animated-only filter MUST NOT falsely include static PNG templates when manifest has category GIFs
        val animatedFiltered = BuiltInTemplates.filter(animatedOnly = true, animatedIndex = index)
        assertFalse(
            "Static anime template '${staticAnimeTpl.id}' must not be marked animated by category fallback",
            animatedFiltered.any { it.id == staticAnimeTpl.id }
        )

        // Empty index always resolves to null
        assertNull(AnimatedArtworkIndex.EMPTY.resolve(sakuraTpl))

        // Search by originalFilename finds only the explicitly matched preset
        val filteredByIndex = BuiltInTemplates.filter(query = "direct_sakura.gif", animatedIndex = index)
        assertEquals(listOf(sakuraTpl.id), filteredByIndex.map { it.id })
    }

    @Test
    fun offlineFallbackManifestPreservesAllBuiltInHostedAssetsAndNeverOverridesTemplates() {
        val offlineManifest = ArtworkManifestCatalog.builtInFallbackManifest()
        assertEquals(BuiltInArtworkUrlResolver.builtInHostedPaths.size, offlineManifest.assets.size)
        assertEquals(BuiltInArtworkUrlResolver.builtInHostedPaths.keys, offlineManifest.assets.map { it.id }.toSet())
        assertTrue(offlineManifest.assets.none { it.isAnimatedGifOrWebp })
        assertTrue(offlineManifest.assets.all { BuiltInArtworkUrlResolver.builtInHostedPaths[it.id] == it.path })

        val offlineIndex = ArtworkManifestCatalog.buildAnimatedIndex(offlineManifest)
        assertTrue(offlineIndex.isEmpty)
        BuiltInTemplates.all.forEach { tpl ->
            assertNull("Offline fallback must not emit spurious animated overrides for ${tpl.id}", offlineIndex.resolve(tpl))
            val act = tpl.activityWithManifestArtwork(DecorationLevel.CLEAN, offlineManifest)
            assertEquals(tpl.activity.largeImage, act.largeImage)
        }
    }
}
