package phaindcrd.presenceforge.domain

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.engine.*
import java.util.Locale

enum class TemplateIconCategory {
    GAMING, CODING, STUDYING, MUSIC, WATCHING, WORKING, BREAK, FITNESS, TRAVEL, AESTHETIC
}

enum class AestheticCategory(@StringRes val labelRes: Int) {
    EBOY_EGIRL_Y2K(R.string.cat_y2k),
    EMO_GRUNGE_DARK_ACADEMIA(R.string.cat_emo_grunge),
    CYBERCORE_NEON(R.string.cat_cybercore),
    ANIME_MANGA(R.string.cat_anime_manga),
    DARK_FANTASY_GOTHIC(R.string.cat_dark_fantasy),
    GAMING_ESPORTS(R.string.cat_gaming_esports),
    RHYTHM_INDIE_RETRO(R.string.cat_rhythm_indie),
    LOFI_MUSIC_DRIVE(R.string.cat_lofi_music),
    ROMANTIC_SOFT_DREAMCORE(R.string.cat_romantic_dreamcore),
    MINIMALIST_CLEAN(R.string.cat_minimalist_clean),
    MEME_INTERNET(R.string.cat_meme_internet),
    SEASONAL_EXPERIMENTAL(R.string.cat_seasonal_experimental),
    FINE_ART_PAINTING(R.string.cat_fine_art),
    CINEMA_FILM(R.string.cat_cinema_film),
    BOOKS_LITERATURE(R.string.cat_books_literature)
}

@Immutable
data class AestheticTemplate(
    val id: String,
    val title: String,
    val folder: String,
    val description: String,
    val iconCategory: TemplateIconCategory,
    @DrawableRes val primaryArtworkRes: Int? = null,
    @DrawableRes val secondaryArtworkRes: Int? = null,
    val tags: List<String>,
    val activity: ActivityModel,
    val aestheticCategory: AestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
    val decorationStyle: AestheticDecorationStyle = AestheticDecorationStyle.MINIMAL,
    @RawRes val animatedPreviewRes: Int? = null,
    val artworkAttribution: String = "PresenceForge Original (MIT)"
) {
    val hasHostedDiscordGif: Boolean
        get() = BuiltInArtworkUrlResolver.isBuiltInAnimatedKey(activity.largeImage) ||
            ImageUrlValidator.isLikelyAnimatedUrl(activity.largeImage)

    val hasAnimatedPreview: Boolean get() = hasHostedDiscordGif || animatedPreviewRes != null

    /**
     * Pre-lowercased searchable corpus computed lazily once so typing in Library search does
     * zero per-keystroke String allocations across the 89-preset catalog.
     */
    internal val searchBlob: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        buildString(192) {
            append(title).append('\n')
            append(description).append('\n')
            append(folder).append('\n')
            append(aestheticCategory.name).append('\n')
            append(decorationStyle.displayLabel).append('\n')
            append(artworkAttribution).append('\n')
            for (tag in tags) append(tag).append(' ')
            append('\n')
            append(activity.name).append('\n')
            append(activity.details).append('\n')
            append(activity.state).append('\n')
            append(activity.largeImage)
        }.lowercase(Locale.ROOT)
    }

    fun decoratedActivity(
        level: DecorationLevel,
        styleOverride: AestheticDecorationStyle? = null
    ): ActivityModel = UnicodeDecorationEngine.decorateActivity(
        activity = activity,
        level = level,
        style = styleOverride ?: decorationStyle
    )

    fun activityWithManifestArtwork(
        level: DecorationLevel,
        manifest: ArtworkManifest?,
        styleOverride: AestheticDecorationStyle? = null
    ): ActivityModel = activityWithManifestArtwork(
        level = level,
        manifestGif = ArtworkManifestCatalog.resolveAnimatedAssetForTemplate(this, manifest),
        styleOverride = styleOverride
    )

    fun activityWithManifestArtwork(
        level: DecorationLevel,
        manifestGif: ManifestArtworkEntry?,
        styleOverride: AestheticDecorationStyle? = null
    ): ActivityModel {
        val base = decoratedActivity(level, styleOverride)
        if (manifestGif == null) return base
        val explicitMatch = manifestGif.presetIds.any { it.equals(id, ignoreCase = true) }
        val matchesDeclaredKey = BuiltInArtworkUrlResolver.normalizeKey(base.largeImage) ==
            BuiltInArtworkUrlResolver.normalizeKey(manifestGif.id)
        return if (explicitMatch || matchesDeclaredKey) base.copy(largeImage = manifestGif.id) else base
    }
}

object BuiltInTemplates {
    const val CATALOG_VERSION: Int = 9

    /**
     * Expressive default Rich Presence shown when the user has not customized or loaded a preset yet.
     * Uses a live-hosted animated GIF from `Phaindcrd/PresenceForge-assets` with zero validation warnings.
     */
    val defaultStudioActivity: ActivityModel = ActivityModel(
        type = ActivityType.PLAYING,
        name = "✦ PresenceForge ✦",
        details = "☾ forging midnight aura · 「超かぐや姫」",
        state = "✧ live custom presence ⋆",
        timeMode = TimeMode.COUNT_UP_NOW,
        largeImage = "gif_anime_cpk_yachiyo_bridge",
        largeText = "✦ PresenceForge · Yachiyo ✦",
        smallImage = "avatar_kaguya_peace",
        smallText = "☾ Tsukuyomi · Live"
    )

    val all: List<AestheticTemplate> = listOf(
        // =========================================================================
        // 0. COSMIC PRINCESS KAGUYA! (超かぐや姫！) & TRENDING ANIME GIF SHOWCASE (14 presets)
        // =========================================================================
        AestheticTemplate(
            id = "aes_cpk_kaguya_peace",
            title = "✦ Kaguya Peace Sign (超かぐや姫)",
            folder = "Cosmic Kaguya",
            description = "Gyaru double-peace Kaguya GIF with viral main-character energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("kaguya", "cosmic princess kaguya", "anime", "gif", "y2k", "gyaru", "trending"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "✦ 輝耀 · 𝑲𝒂𝒈𝒖𝒚𝒂 ✦",
                details = "୨୧ double peace · main character energy ♡",
                state = "「超かぐや姫」 ⋆ 24/7 unbothered",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_anime_cpk_kaguya_peace",
                largeText = "✧ 輝耀 · Cosmic Princess ✧",
                smallImage = "avatar_yachiyo_smile",
                smallText = "✦ Main Character"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.Y2K,
            artworkAttribution = "Cosmic Princess Kaguya! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_yachiyo_bridge",
            title = "☾ Yachiyo Lantern Bridge (月見ヤチヨ)",
            folder = "Cosmic Kaguya",
            description = "Blushing Yachiyo under glowing crimson lanterns on the Tsukuyomi bridge",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("yachiyo", "kaguya", "cosmic princess kaguya", "anime", "gif", "soft", "lanterns"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "☾ 月見ヤチヨ · 𝑻𝒔𝒖𝒌𝒖𝒚𝒐𝒎𝒊 ☾",
                details = "✦ blushing under red lanterns & moonlight ♡",
                state = "『今夜もここにいるよ』 ⋆ soft smile",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_anime_cpk_yachiyo_bridge",
                largeText = "☾ 月見ヤチヨ · Lantern Bridge ☾",
                smallImage = "avatar_kaguya_peace",
                smallText = "☾ Tsukuyomi Night"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            artworkAttribution = "Cosmic Princess Kaguya! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_yachiyo_torii",
            title = "⛩ Tsukuyomi Torii Promise (鳥居の約束)",
            folder = "Cosmic Kaguya",
            description = "Moonlit floating sakura & crimson shrine promise GIF",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("yachiyo", "kaguya", "iroha", "torii", "cosmic princess kaguya", "anime", "romantic"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "⛩ 𝑻𝒔𝒖𝒌𝒖𝒚𝒐𝒎𝒊 𝑻𝒐𝒓𝒊𝒊 ⛩",
                details = "✧ hands intertwined beneath a thousand petals",
                state = "「月と約束」 ⋆ don't let go tonight ♡",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_soft_moon_sakura",
                largeText = "⛩ 鳥居の約束 · Moonlit Sakura ⛩",
                smallImage = "avatar_yachiyo_smile",
                smallText = "⛩ Shrine Promise"
            ),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.ANIME,
            artworkAttribution = "Owner-uploaded Cosmic Princess Kaguya! frame (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_yachiyo_mendako",
            title = "⋆ Yachiyo Twilight Tatami (星屑の夜)",
            folder = "Cosmic Kaguya",
            description = "Cozy sunset tatami hideout GIF from Cosmic Princess Kaguya!",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("yachiyo", "mendako", "fushi", "cosmic princess kaguya", "anime", "cute", "cozy"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "⋆ 𝒀𝒂𝒄𝒉𝒊𝒚𝒐 · 星屑の夜 ⋆",
                details = "♡ warm twilight room · soft laughter & stars",
                state = "「今夜はゆっくり」 ✧ cozy anime hours",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_lofi_cpk_tatami",
                largeText = "⋆ ヤチヨ · Twilight Tatami ⋆",
                smallImage = "avatar_violet_snow",
                smallText = "⋆ Starlit Cozy"
            ),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            artworkAttribution = "Owner-uploaded Cosmic Princess Kaguya! frame (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_yachiyo_night",
            title = "✧ Yachiyo Starry Waltz (月夜の舞)",
            folder = "Cosmic Kaguya",
            description = "Animated Yachiyo dancing weightlessly beneath the starry Tsukuyomi sky",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("yachiyo", "cosmic princess kaguya", "anime", "gif", "night", "stars"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "✧ 𝑴𝒐𝒐𝒏𝒍𝒊𝒕 𝑾𝒂𝒍𝒕𝒛 · ヤチヨ ✧",
                details = "☾ spinning through starlight until dawn",
                state = "⋆ weightless in Tsukuyomi ⋆",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_anime_cpk_yachiyo_night",
                largeText = "✧ ヤチヨ · Starry Waltz ✧",
                smallImage = "avatar_kaguya_peace",
                smallText = "✧ Weightless"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            artworkAttribution = "Cosmic Princess Kaguya! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_kaguya_catphones",
            title = "⌁ Kaguya Neon Catphones (Y2K ギャル)",
            folder = "Cosmic Kaguya",
            description = "Animated Kaguya wearing glowing cat-ear headphones for late-night Y2K sessions",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("kaguya", "cosmic princess kaguya", "y2k", "egirl", "catphones", "gif", "music"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "⌁ 𝑵𝒆𝒐𝒏 𝑪𝒂𝒕𝒑𝒉𝒐𝒏𝒆𝒔 · 輝耀 ⌁",
                details = "♡ volume max · ignoring every ping rn",
                state = "୨୧ gyaru mode · late night queue ⋆",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_eboy_cpk_kaguya_catphones",
                largeText = "⌁ 輝耀 · Neon Catphones ⌁",
                smallImage = "avatar_marin_smile",
                smallText = "♫ Volume 100%"
            ),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K,
            artworkAttribution = "Cosmic Princess Kaguya! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_kaguya_stage",
            title = "⚡ Cosmic Idol Stage (ライブ演出)",
            folder = "Cosmic Kaguya",
            description = "Electric cyan neon concert spotlight GIF from Cosmic Princess Kaguya!",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("kaguya", "idol", "concert", "cybercore", "neon", "gif", "anime"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "⚡ 𝑪𝒐𝒔𝒎𝒊𝒄 𝑺𝒕𝒂𝒈𝒆 · 超かぐや ⚡",
                details = "✦ neon spotlight · bass shaking the sky",
                state = "「アンコール」 ⌁ encore never ends",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_cyber_cpk_kaguya_stage",
                largeText = "⚡ 超かぐや · Neon Stage ⚡",
                smallImage = "avatar_lucy_moon",
                smallText = "⚡ Live Encore"
            ),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Cosmic Princess Kaguya! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_yachiyo_moonlight",
            title = "☾ Yachiyo Lunar Gaze (月の瞳)",
            folder = "Cosmic Kaguya",
            description = "Luminous moonlight close-up of Yachiyo with soft poetic midnight mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("yachiyo", "moonlight", "anime", "gif", "dreamcore", "aesthetic"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "☾ 𝑳𝒖𝒏𝒂𝒓 𝑮𝒂𝒛𝒆 · 月見 ☾",
                details = "✧ staring softly past the edge of midnight",
                state = "『静かな月夜』 · lost in thought",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_anime_cpk_yachiyo_moonlight",
                largeText = "☾ 月見 · Lunar Gaze ☾",
                smallImage = "avatar_frieren_soft",
                smallText = "☾ 02:00 AM Gaze"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            artworkAttribution = "Cosmic Princess Kaguya! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cpk_yachiyo_jellyfish",
            title = "✧ Moonlit Jellyfish Drift (海月の夢)",
            folder = "Cosmic Kaguya",
            description = "Dreamcore animated GIF of Yachiyo drifting on glowing jellyfish under the moon",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("yachiyo", "jellyfish", "dreamcore", "soft", "gif", "anime"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "✧ 𝑱𝒆𝒍𝒍𝒚𝒇𝒊𝒔𝒉 𝑫𝒓𝒊𝒇𝒕 · 夢幻 ✧",
                details = "☾ floating above neon waves with no gravity",
                state = "♡ dreaming past 03:00 AM ⋆",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_soft_cpk_yachiyo_jellyfish",
                largeText = "✧ 海月の夢 · Jellyfish Drift ✧",
                smallImage = "avatar_shinobu_grace",
                smallText = "♡ Zero Gravity"
            ),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            artworkAttribution = "Cosmic Princess Kaguya! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_anime_frieren_petals",
            title = "✦ Blue Moonflowers (蒼月草)",
            folder = "Anime GIFs",
            description = "Bittersweet Frieren blue flower petals blowing gently across twilight",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("frieren", "anime", "gif", "petals", "nostalgia", "quote", "soft"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "✦ 𝑭𝒓𝒊𝒆𝒓𝒆𝒏 · 蒼月草 ✦",
                details = "✧ a thousand years pass like falling petals",
                state = "「また会える日まで」 · quiet nostalgia",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_soft_frieren_petals",
                largeText = "✦ 蒼月草 · Blue Moonflowers ✦",
                smallImage = "avatar_shinobu_grace",
                smallText = "❀ Eternal Journey"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            artworkAttribution = "Frieren fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_anime_gojo_void",
            title = "† Unlimited Void (無量空処)",
            folder = "Anime GIFs",
            description = "Viral Domain Expansion anime GIF for locked-in ranked & clutch sessions",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gojo", "jjk", "domain", "anime", "gif", "gaming", "ranked", "trending"),
            activity = ActivityModel(
                type = ActivityType.COMPETING,
                name = "† 𝑼𝒏𝒍𝒊𝒎𝒊𝒕𝒆𝒅 𝑽𝒐𝒊𝒅 · 無量空処 †",
                details = "𖤐 throughout heaven & earth · locked in",
                state = "༒ domain active · zero mercy ༒",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_gaming_gojo_void",
                largeText = "† 無量空処 · Unlimited Void †",
                smallImage = "avatar_killua_spark",
                smallText = "♛ The Honored One"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Jujutsu Kaisen fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_anime_oshi_starlight",
            title = "★ Starlight Idol Eyes (星の瞳)",
            folder = "Anime GIFs",
            description = "Golden sunset shimmer & starry idol eyes animated GIF",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("oshi no ko", "ruby", "idol", "anime", "gif", "starlight", "trending"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "★ 𝑺𝒕𝒂𝒓𝒍𝒊𝒈𝒉𝒕 𝑰𝒅𝒐𝒍 · 星の瞳 ★",
                details = "♡ golden sunset glow & eyes full of stars",
                state = "「一番星」 ✧ chasing the spotlight",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_anime_oshi_ruby",
                largeText = "★ 星の瞳 · Starlight Ruby ★",
                smallImage = "avatar_shinobu_grace",
                smallText = "★ First Star Idol"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.Y2K,
            artworkAttribution = "Oshi no Ko fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_anime_bocchi_guitar",
            title = "⚡ Midnight Guitar Riff (結束バンド)",
            folder = "Anime GIFs",
            description = "Animated electric guitar shred GIF for late-night rhythm & indie rock",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("bocchi", "guitar", "rock", "anime", "gif", "rhythm", "music"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "⚡ 𝑴𝒊𝒅𝒏𝒊𝒈𝒉𝒕 𝑹𝒊𝒇𝒇 · 結束 ⚡",
                details = "⌁ socially anxious · shredding in the dark",
                state = "「ギターヒーロー」 ⋆ amp at 11",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_rhythm_bocchi_guitar",
                largeText = "⚡ 結束バンド · Guitar Hero ⚡",
                smallImage = "gif_rhythm_pastel_chibi",
                smallText = "⚡ Amp at 11"
            ),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Bocchi the Rock! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_anime_cyber_edgerunner",
            title = "⌁ Night City Edgerunner (サイバー)",
            folder = "Anime GIFs",
            description = "High-voltage Edgerunners animated GIF with cyberware overdrive quotes",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("cyberpunk", "edgerunners", "anime", "gif", "neon", "glitch", "trending"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "⌁ 𝑵𝒊𝒈𝒉𝒕 𝑪𝒊𝒕𝒚 · 𝑬𝒅𝒈𝒆𝒓𝒖𝒏𝒏𝒆𝒓 ⌁",
                details = "⚡ sandevistan active · chasing the moon",
                state = "「月へ行く」 ⋆ no future, only chrome",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_cyber_edgerunners",
                largeText = "⌁ サイバー · Sandevistan ⌁",
                smallImage = "avatar_killua_spark",
                smallText = "⚡ Chrome Overdrive"
            ),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Cyberpunk Edgerunners fan GIF (PresenceForge-assets)"
        ),

        // =========================================================================
        // 0B. VIRAL ANIME GIF EXPANSION (7 fresh curated GIFs + status badges)
        // =========================================================================
        AestheticTemplate(
            id = "aes_anime_ds_butterfly",
            title = "🦋 Crimson Butterfly (胡蝶の舞)",
            folder = "Anime GIFs",
            description = "Glowing crimson butterfly anime GIF with hauntingly graceful poetry",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("demon slayer", "butterfly", "shinobu", "anime", "gif", "crimson", "trending"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "🦋 胡蝶の舞 · 𝑪𝒓𝒊𝒎𝒔𝒐𝒏 🦋",
                details = "✦ floating softly through crimson lantern glow",
                state = "「美しい夜」 ⋆ quiet venom",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_anime_ds_butterfly",
                largeText = "🦋 Crimson Butterfly Glow 🦋",
                smallImage = "avatar_marin_smile",
                smallText = "❀ Graceful Drift"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_goth_csm_aki",
            title = "† Fox Contract · Kon (コン)",
            folder = "Anime GIFs",
            description = "Iconic Chainsaw Man Aki 'Kon' animated GIF with dark cool energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("chainsaw man", "aki", "kon", "anime", "gif", "dark", "gothic", "trending"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "† 𝑲𝒐𝒏 · 狐の契約 †",
                details = "𖤐 calm voice · lethal precision in the shadows",
                state = "「コン。」 ༒ contract active",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_goth_csm_aki",
                largeText = "† Aki · Fox Contract †",
                smallImage = "avatar_gojo_void",
                smallText = "⚔ Contract ON"
            ),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_goth_csm_makima",
            title = "𖤐 Crimson Control (支配)",
            folder = "Anime GIFs",
            description = "Dark crimson gothic gesture GIF for poised villain-era presence",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("chainsaw man", "makima", "villain", "gothic", "anime", "gif", "crimson"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "𖤐 𝑪𝒓𝒊𝒎𝒔𝒐𝒏 𝑪𝒐𝒏𝒕𝒓𝒐𝒍 · 支配 𖤐",
                details = "† silent gaze · every piece already moved",
                state = "༒ kneel or step aside ༒",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_goth_csm_makima",
                largeText = "𖤐 Crimson Control 𖤐",
                smallImage = "avatar_kaneki_mask",
                smallText = "† Villain Era"
            ),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_soft_yourname_comet",
            title = "☄ Tiamat Comet Sky (君の名は。)",
            folder = "Anime GIFs",
            description = "Breathtaking anime comet night sky GIF with nostalgic longing quotes",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("your name", "comet", "mitsuha", "anime", "gif", "romantic", "sky", "trending"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "☄ 君の名は · 𝑻𝒊𝒂𝒎𝒂𝒕 𝑺𝒌𝒚 ☄",
                details = "✧ searching the night sky for a name I almost forgot",
                state = "「また会える」 ⋆ twilight miracle",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_soft_yourname_comet",
                largeText = "☄ Tiamat Comet Night ☄",
                smallImage = "avatar_yachiyo_smile",
                smallText = "✦ Starlit Wish"
            ),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_eboy_oshi_ai_eyes",
            title = "★ Starry Idol Eyes (星野アイ)",
            folder = "Anime GIFs",
            description = "Hypnotic glittering galaxy-star idol eyes GIF with viral Y2K sparkle",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("oshi no ko", "ai", "idol", "eyes", "anime", "gif", "y2k", "trending"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "★ 星野アイ · 𝑺𝒕𝒂𝒓 𝑬𝒚𝒆𝒔 ★",
                details = "♡ sparkling lies & galaxies inside her gaze",
                state = "「アイドル」 ✧ center stage forever",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_eboy_oshi_ai_eyes",
                largeText = "★ Starry Idol Gaze ★",
                smallImage = "avatar_zerotwo_pink",
                smallText = "♡ Center Stage"
            ),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_cyber_lucy_moon",
            title = "☾ Lucy · Moonlit Dream (月の夢)",
            folder = "Anime GIFs",
            description = "Cyberpunk Edgerunners Lucy on the moon GIF with emotional synth aura",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("cyberpunk", "lucy", "moon", "edgerunners", "anime", "gif", "cybercore", "trending"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "☾ 𝑳𝒖𝒄𝒚 · 𝑴𝒐𝒐𝒏𝒍𝒊𝒕 𝑫𝒓𝒆𝒂𝒎 ☾",
                details = "✧ warmth of the sun on the quiet lunar surface",
                state = "「君と月へ」 ⌁ I really want to stay",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_cyber_lucy_moon",
                largeText = "☾ Lucy · Lunar Sun ☾",
                smallImage = "avatar_killua_spark",
                smallText = "☾ Moon Dream"
            ),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "aes_meme_anya_stage",
            title = "✦ Waku Waku Stage (わくわく)",
            folder = "Anime GIFs",
            description = "Dramatic Anya spotlight anime meme GIF with main-character comedy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anya", "spy x family", "waku waku", "meme", "anime", "gif", "funny", "trending"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "✦ 𝑾𝒂𝒌𝒖 𝑾𝒂𝒌𝒖 · わくわく ✦",
                details = "★ stepping into the spotlight with zero plan",
                state = "「ピーナッツ大好き」 ✧ chaotic cute",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_meme_anya_stage",
                largeText = "✦ Anya · Spotlight Stage ✦",
                smallImage = "gif_chibi_bocchi_panic",
                smallText = "★ Waku Waku"
            ),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),

        // =========================================================================
        // 1. E-BOY / E-GIRL / Y2K (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "y2k_chrome_heart",
            title = "୨୧ Chrome Heart Y2K (クローム)",
            folder = "Y2K",
            description = "Sparkling Y2K idol wink GIF with glossy cyber-pop energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("y2k", "egirl", "eboy", "chrome", "aesthetic"),
            activity = ActivityModel(ActivityType.PLAYING, "୨୧ 𝒄𝒉𝒓𝒐𝒎𝒆 𝒉𝒆𝒂𝒓𝒕 ⋆", "✦ static gloss, silver rings & starry wink ♡", state = "「2000s online」 · don't blink", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_eboy_oshi_ai_wink", largeText = "୨୧ Chrome Heart · Idol Wink ୨୧",
                smallImage = "avatar_kaguya_catphones",
                smallText = "♡ 2000s Online"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "egirl_midnight_ribbon",
            title = "♡ Midnight Ribbon (ミッドナイト)",
            folder = "Y2K",
            description = "Pastel neon anime chibi GIF for cozy late-night chats",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("egirl", "soft", "y2k", "night", "ribbon"),
            activity = ActivityModel(ActivityType.LISTENING, "♡ 𝒎𝒊𝒅𝒏𝒊𝒈𝒉𝒕 𝒓𝒊𝒃𝒃𝒐𝒏 ✧", "୨୧ headset glow · sweet chaos after 1 AM", state = "say hi maybe ⋆｡°✩", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_eboy_makima_pop", largeText = "♡ Midnight Ribbon · Pastel Pop ♡",
                smallImage = "avatar_kaguya_catphones",
                smallText = "♡ Soft Static"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "eboy_static_chain",
            title = "† Static Chain (モノクロ)",
            folder = "Y2K",
            description = "Monochrome gothic ink GIF for late-night alt energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("eboy", "alt", "monochrome", "y2k", "skater"),
            activity = ActivityModel(ActivityType.PLAYING, "† 𝒔𝒕𝒂𝒕𝒊𝒄 𝒄𝒉𝒂𝒊𝒏 †", "⛓ silver rings · basslines & monochrome ink", state = "do not perceive me ⛧", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_goth_monochrome_ink", largeText = "† Static Chain · Monochrome †",
                smallImage = "avatar_makima_pastel",
                smallText = "† Alt Midnight"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "y2k_cyber_angel",
            title = "✦ Cyber Angel 00 (サイバー天使)",
            folder = "Y2K",
            description = "Glowing pink cyber-idol stage dance GIF with Y2K halo vibes",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("y2k", "angelcore", "cyber", "aesthetic"),
            activity = ActivityModel(ActivityType.WATCHING, "✦ 𝒄𝒚𝒃𝒆𝒓 𝒂𝒏𝒈𝒆𝒍 00 ✦", "⌁ dial-up halo · neon pulse at 99% loaded", state = "drifting online ⋆ ೃ༄", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_cyber_cpk_idol_dance", largeText = "✦ Cyber Angel 00 · Neon Halo ✦",
                smallImage = "gif_gaming_killua_spark",
                smallText = "✦ 99% Loaded"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "y2k_gloss_radio",
            title = "♫ CD Walkman 2004 (ウォークマン)",
            folder = "Y2K",
            description = "Nostalgic 2000s portable CD listening vibe with crisp anime duo art",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("y2k", "music", "retro", "cd", "nostalgia"),
            activity = ActivityModel(ActivityType.LISTENING, "♫ 𝑻𝒓𝒂𝒄𝒌 07.𝒎𝒑3 ⋆", "✦ burned CD · wired earbuds & nostalgia", state = "「replay all」 ✧ volume up", statusDisplay = StatusDisplay.DETAILS, timeMode = TimeMode.START_AND_END, durationSec = 204, largeImage = "anime_kaguya_silhouette", largeText = "♫ CD Walkman 2004 · Duo ♫", smallImage = "gif_eboy_marin_smile", smallText = "♫ Anti-Skip ON"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "egirl_pixel_crush",
            title = "♡ Pixel Heartbeat (ピクセル恋)",
            folder = "Y2K",
            description = "Cute anime blush portrait for pink-LED late-night queues",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("egirl", "pixel", "y2k", "cute", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "♡ 𝒑𝒊𝒙𝒆𝒍 𝒉𝒆𝒂𝒓𝒕𝒃𝒆𝒂𝒕 ♡", "୨୧ pink LEDs, iced matcha & cozy queue", state = "afk getting boba ⋆｡°✩", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_kaguya_blush", largeText = "♡ Pixel Heartbeat · Soft Blush ♡",
                smallImage = "gif_eboy_zerotwo_smile",
                smallText = "♡ AFK Boba"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),

        // =========================================================================
        // 2. EMO / GRUNGE / SADCORE / DARK ACADEMIA (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "emo_static_rain",
            title = "† Static Rain (静かな雨)",
            folder = "Emo & Grunge",
            description = "Atmospheric crimson-shadow emo anime GIF for quiet rainy nights",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("emo", "sadcore", "rain", "night", "quote"),
            activity = ActivityModel(ActivityType.LISTENING, "† 𝒔𝒕𝒂𝒕𝒊𝒄 𝒓𝒂𝒊𝒏 †", "☾ some nights stay louder in complete silence", state = "headphones at max ⋆", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_goth_crimson_rain", largeText = "† Static Rain · Crimson Shadow †",
                smallImage = "avatar_kaneki_mask",
                smallText = "† Rain & Silence"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "grunge_tape_deck",
            title = "🥀 Cassette Grunge (雨の薔薇)",
            folder = "Emo & Grunge",
            description = "Iconic crimson rose in rain puddle anime GIF with analog grunge mood",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("grunge", "cassette", "alt", "music", "rock"),
            activity = ActivityModel(ActivityType.LISTENING, "🥀 𝒔𝒊𝒅𝒆 𝒃 // 𝒘𝒐𝒓𝒏 𝒕𝒂𝒑𝒆", "⌁ overdriven chords & rain hitting concrete", state = "do not rewind · 「余韻」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_goth_bebop_rose_rain", largeText = "🥀 Cassette Grunge · Rain Rose 🥀", smallImage = "avatar_bocchi_kita", smallText = "♫ Side B Tape"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "sadcore_empty_station",
            title = "☾ Last Train 02:14 (終電)",
            folder = "Emo & Grunge",
            description = "Midnight blue neon skyline window GIF with quiet sadcore quotes",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("sadcore", "emo", "night", "train", "quote"),
            activity = ActivityModel(ActivityType.WATCHING, "☾ 𝒑𝒍𝒂𝒕𝒇𝒐𝒓𝒎 04 · 02:14 ☾", "✧ watching blue city lights blur past the glass", state = "slow replies tonight ⋆", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_midnight_window", largeText = "☾ Last Train 02:14 · Blue City ☾",
                smallImage = "avatar_aki_kon",
                smallText = "☾ Slow Replies"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "dark_academia_library",
            title = "✦ Candlelit Archive (冬の書斎)",
            folder = "Dark Academia",
            description = "Poetic winter anime snowfall artwork for deep reading & dark academia",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("dark academia", "books", "study", "classic", "quote"),
            activity = ActivityModel(ActivityType.WATCHING, "✦ 𝑨𝒓𝒄𝒉𝒊𝒗𝒆 𝑰𝑽 · 栞 ✦", "✧ marginalia in faded ink while snow falls", state = "lost between chapters ⋆", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_violet_snowfall", largeText = "✦ Candlelit Archive · Snowfall ✦",
                smallImage = "avatar_makima_pastel",
                smallText = "✦ Chapter IV"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "dark_academia_ink",
            title = "✧ Rainy Essay Draft (雨の書斎)",
            folder = "Dark Academia",
            description = "Lush Makoto-style rainy green pavilion art with 45m focus countdown",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("dark academia", "writing", "coffee", "study"),
            activity = ActivityModel(ActivityType.PLAYING, "✧ 𝑭𝒐𝒖𝒏𝒕𝒂𝒊𝒏 𝑷𝒆𝒏 𝑫𝒓𝒂𝒇𝒕 ✧", "☾ autumn rain against tall quiet glass", state = "black coffee gone cold", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 2700, largeImage = "anime_shinkai_clouds", largeText = "✧ Midnight Essay · Rain Pavilion ✧", smallImage = "avatar_makima_pastel", smallText = "☕ Black Coffee"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "emo_midnight_diary",
            title = "† Unsent Drafts (届かない言葉)",
            folder = "Emo & Grunge",
            description = "Monochrome Tokyo Ghoul emo anime GIF for 3 AM unspoken thoughts",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("emo", "quote", "diary", "sadcore", "minimal"),
            activity = ActivityModel(ActivityType.PLAYING, "† 𝒖𝒏𝒔𝒆𝒏𝒕 𝒅𝒓𝒂𝒇𝒕𝒔 †", "⛧ rewriting thoughts I'll never press send on", state = "offline in spirit ⋆", timeMode = TimeMode.NONE, largeImage = "gif_goth_kaneki_bw", largeText = "† Unsent Drafts · Monochrome †",
                smallImage = "avatar_kaneki_mask",
                smallText = "† Offline Spirit"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),

        // =========================================================================
        // 3. CYBERCORE / GLITCH / NEON / CYBERPUNK (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "cyberpunk",
            title = "⚡ Cyberpunk Signal 2099 (電脳)",
            folder = "Aesthetic",
            description = "Neon cyberpunk speedster GIF cruising under electric magenta skies",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("cyberpunk", "neon", "cybercore", "glitch"),
            activity = ActivityModel(ActivityType.PLAYING, "⚡ 𝑵𝑬𝑶𝑵 // 2099 ⚡", "⌁ Sector 07 · rain protocol & chrome dreams", state = "「信号ロック」 · locked in", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_cyber_neon_car", largeText = "⚡ NEON // 2099 · Synth Drive ⚡",
                smallImage = "avatar_gojo_void",
                smallText = "⚡ Signal Locked"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "cyber_neural_link",
            title = "⌁ Neural Uplink · Night Coder",
            folder = "Cybercore",
            description = "Glowing dark-room anime coder/gamer GIF with encrypted terminal aura",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("cybercore", "terminal", "neon", "tech", "hacker"),
            activity = ActivityModel(ActivityType.PLAYING, "⌁ 𝑵𝑶𝑫𝑬_09 // 𝑼𝑷𝑳𝑰𝑵𝑲 ⌁", "✦ syncing midnight telemetry · dual monitors", state = "latency 4ms · 「接続中」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_gaming_cpk_coder", largeText = "⌁ NODE_09 // Late Night Link ⌁", smallImage = "avatar_david_cyber", smallText = "⌁ 4ms Ping"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "cyber_glitch_protocol",
            title = "☾ Glitch Frame · Lunar Horizon",
            folder = "Cybercore",
            description = "Edgerunners moon & Earth animated GIF with emotional cybercore quote",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("glitch", "cybercore", "neon", "crt", "synth"),
            activity = ActivityModel(ActivityType.WATCHING, "☾ 𝑬𝑹𝑹 // 404_𝑺𝑶𝑼𝑳 ☾", "✧ promised we'd watch Earth from the moon", state = "「月の向こう」 · 0% packet loss", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_cyber_moon_earth", largeText = "☾ ERR // 404_SOUL · Moonlit ☾",
                smallImage = "avatar_lucy_moon",
                smallText = "☾ Lunar Signal"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "cyber_chrome_drift",
            title = "⚡ Neo-Tokyo Overpass (ネオ東京)",
            folder = "Cybercore",
            description = "Iconic crimson-laser cyber Tokyo skyline artwork for synthwave nights",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("cyberpunk", "drive", "synthwave", "neon"),
            activity = ActivityModel(ActivityType.LISTENING, "⚡ 𝑶𝑼𝑻𝑹𝑼𝑵 // 03:00 ⚡", "⌁ wet asphalt beneath crimson skyscraper lasers", state = "cruise control · 「疾走」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_tokyo_neon_street", largeText = "⚡ Neo-Tokyo Overpass (ネオ東京)",
                smallImage = "avatar_lucy_moon",
                smallText = "⚡ Outrun 03:00"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "cyber_netrunner_ops",
            title = "⌁ Ghost in Subnets (ネットランナー)",
            folder = "Cybercore",
            description = "Crisp Edgerunners neon sky-dive artwork for stealth netrunner status",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("cybercore", "netrunner", "cyberpunk", "code"),
            activity = ActivityModel(ActivityType.PLAYING, "⌁ 𝑺𝑼𝑩𝑵𝑬𝑻 // 𝒁𝑬𝑹𝑶 ⌁", "✦ diving past black-ice · neon breadcrumbs", state = "firewall active · zero trace", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_lucy_cyber_dive", largeText = "⌁ Ghost in Subnets · Cyber Dive ⌁",
                smallImage = "avatar_gojo_void",
                smallText = "⚡ Firewall ON"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "cyber_synth_horizon",
            title = "✦ Space Cowboy Synth FM (宇宙)",
            folder = "Cybercore",
            description = "Retro pink-violet 'See You Space Cowboy' GIF for analog synth sessions",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("synthwave", "neon", "cyberpunk", "music"),
            activity = ActivityModel(ActivityType.LISTENING, "✦ 𝑺𝑷𝑨𝑪𝑬 𝑪𝑶𝑾𝑩𝑶𝒀 𝑭𝑴 ✦", "✧ analog arpeggios drifting across starlight", state = "「また会おう」 · stereo wide", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_retro_space_cowboy", largeText = "✦ Space Cowboy FM · Synthwave ✦", smallImage = "avatar_david_cyber", smallText = "♫ Stereo Wide"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),

        // =========================================================================
        // 4. ANIME / MANGA / WAIFU / HUSBANDO (6 presets — 100% original lines)
        // =========================================================================
        AestheticTemplate(
            id = "anime_binge",
            title = "★ Series Marathon (一気見)",
            folder = "Watching",
            description = "Vibrant 3-idol anime stage GIF for late-night episode marathons",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("anime", "series", "watch", "marathon"),
            activity = ActivityModel(ActivityType.WATCHING, "★ 𝑬𝒑𝒊𝒔𝒐𝒅𝒆 𝑴𝒂𝒓𝒂𝒕𝒉𝒐𝒏 ★", "✦ 'just one more episode' at 02:30 AM", state = "「一気見中」 · no spoilers!", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_anime_cpk_trio_stage", largeText = "★ Episode Marathon · Trio Live ★",
                smallImage = "avatar_oshi_ai_wink",
                smallText = "★ Ep. 12 Live"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_sakura_blade",
            title = "❀ Sakura Moonlit (桜の雨)",
            folder = "Anime & Manga",
            description = "Drifting pink sakura petals anime GIF with serene Japanese poetry",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anime", "sakura", "japanese", "aesthetic", "waifu"),
            activity = ActivityModel(ActivityType.WATCHING, "❀ 桜夜 · 𝑺𝒂𝒌𝒖𝒓𝒂 𝑵𝒊𝒈𝒉𝒕 ❀", "✧ drifting petals beneath quiet midnight skies", state = "「静かな夜」 ⋆ soft breeze", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_soft_sakura_rain", largeText = "❀ 桜夜 · Sakura Rain Petals ❀",
                smallImage = "avatar_violet_snow",
                smallText = "❀ Quiet Night"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_tokyo_midnight",
            title = "☾ Midnight Alleyway (深夜の散歩)",
            folder = "Anime & Manga",
            description = "Dreamy purple snowy Japanese alleyway GIF with vending-machine nostalgia",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("anime", "slice of life", "tokyo", "japanese", "night"),
            activity = ActivityModel(ActivityType.WATCHING, "☾ 深夜の散歩 · 𝑻𝒐𝒌𝒚𝒐 ☾", "✦ warm canned coffee & soft falling snow", state = "「誰にも邪魔されない夜」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_purple_snow", largeText = "☾ 深夜の散歩 · Purple Alley ☾",
                smallImage = "gif_chibi_fern_pout",
                smallText = "☾ Ep. 12 Vibe"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_manga_panel",
            title = "🦋 Manga Reader · Midnight Pages",
            folder = "Anime & Manga",
            description = "Crisp Shinobu anime portrait for turning late-night manga chapters",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("manga", "anime", "reading", "japanese", "panels"),
            activity = ActivityModel(ActivityType.WATCHING, "🦋 漫画 · 𝑳𝒂𝒕𝒆 𝑪𝒉𝒂𝒑𝒕𝒆𝒓𝒔 🦋", "✧ turning black-and-white pages past 1 AM", state = "「ネタバレ禁止」 · no spoilers", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_shinobu_butterfly", largeText = "🦋 漫画 · Late Chapters (蝶) 🦋",
                smallImage = "gif_anime_cpk_kaguya_peace",
                smallText = "✧ Ch. 248"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_starlight_oath",
            title = "✦ Protagonist Arc (覚醒編)",
            folder = "Anime & Manga",
            description = "Ultra-crisp luminous blue Six Eyes artwork for locked-in training arcs",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anime", "shonen", "husbando", "arc", "quote"),
            activity = ActivityModel(ActivityType.COMPETING, "✦ 𝑻𝒓𝒂𝒊𝒏𝒊𝒏𝒈 𝑨𝒓𝒄 · 覚醒 ✦", "⚡ quiet discipline before the season finale", state = "「限界突破」 · powering up", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_gojo_six_eyes", largeText = "✦ Protagonist Arc · Six Eyes ✦",
                smallImage = "avatar_yachiyo_moon",
                smallText = "✦ Arc II"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_rooftop_breeze",
            title = "✧ After-School Sunset (放課後)",
            folder = "Anime & Manga",
            description = "Warm golden anime sunset silhouette GIF for nostalgic OST replay",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("anime", "ost", "sunset", "waifu", "japanese"),
            activity = ActivityModel(ActivityType.LISTENING, "✧ 放課後 · 𝑮𝒐𝒍𝒅𝒆𝒏 𝑯𝒐𝒖𝒓 ✧", "♡ warm rooftop breeze & anime OST on loop", state = "「夕焼け」 ⋆ replay on", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_golden_sunset", largeText = "✧ 放課後 · Golden Sunset ✧", smallImage = "avatar_oshi_ruby", smallText = "♫ Anime OST"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),

        // =========================================================================
        // 5. DARK FANTASY / VILLAIN / GOTHIC (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "gothic_cathedral_bell",
            title = "☾ Obsidian Bell (黒曜の月)",
            folder = "Dark Fantasy",
            description = "Glowing crescent moon behind night clouds GIF for gothic midnight mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("gothic", "dark fantasy", "midnight", "moon", "aesthetic"),
            activity = ActivityModel(ActivityType.WATCHING, "☾ 𝑶𝒃𝒔𝒊𝒅𝒊𝒂𝒏 𝑺𝒑𝒊𝒓𝒆 ☾", "† silver moonlight carving across dark stone", state = "「夜明けまで」 · vigil active", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_goth_crescent_moon", largeText = "☾ Obsidian Spire · Crescent ☾",
                smallImage = "avatar_aki_kon",
                smallText = "☾ Vigil"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "villain_crimson_throne",
            title = "† Villain Era · Kakugan (覚醒)",
            folder = "Dark Fantasy",
            description = "Iconic red-eye anime mask GIF for poised dark-strategist presence",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("villain", "dark fantasy", "gothic", "quote", "chess"),
            activity = ActivityModel(ActivityType.PLAYING, "† 𝑻𝒉𝒆 𝑸𝒖𝒊𝒆𝒕 𝑴𝒐𝒏𝒂𝒓𝒄𝒉 †", "𖤐 three moves ahead while they sleep", state = "༒ unbothered · 「支配」 ༒", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_goth_kaneki_kakugan", largeText = "† Villain Era · Crimson Eye †",
                smallImage = "avatar_aki_kon",
                smallText = "† Checkmate"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "dark_fantasy_eclipse",
            title = "⛧ Ashen Eclipse (紅蓮の夜)",
            folder = "Dark Fantasy",
            description = "Dramatic crimson night-battle anime artwork for soulslike/boss sessions",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("dark fantasy", "eclipse", "rpg", "gothic", "bonfire"),
            activity = ActivityModel(ActivityType.PLAYING, "⛧ 𝑨𝒔𝒉𝒆𝒏 𝑬𝒄𝒍𝒊𝒑𝒔𝒆 ⛧", "† resting beside fading crimson embers", state = "boss fog ahead · 「決戦」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_sukuna_shrine", largeText = "⛧ Ashen Eclipse · Shibuya Fire ⛧",
                smallImage = "avatar_kaneki_mask",
                smallText = "⚔ Boss Fog"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "gothic_velvet_oath",
            title = "☾ Velvet Requiem (星夜の鎮魂歌)",
            folder = "Dark Fantasy",
            description = "Serene starlit anime portrait for nocturnal symphony & cello playlists",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("gothic", "dark", "classical", "music", "vampire"),
            activity = ActivityModel(ActivityType.LISTENING, "☾ 𝑽𝒆𝒍𝒗𝒆𝒕 𝑹𝒆𝒒𝒖𝒊𝒆𝒎 ☾", "✧ strings echoing beneath an endless sky", state = "「夜想曲」 · nocturnal loop", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_frieren_stars", largeText = "☾ Velvet Requiem · Starry Void ☾", smallImage = "avatar_makima_pastel", smallText = "♫ Nocturne"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "villain_shadow_ledger",
            title = "✦ Shadow Ledger (森の秘録)",
            folder = "Dark Fantasy",
            description = "Mystical glowing blue anime forest artwork for peaceful stealth mode",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("villain", "gothic", "dark", "focus", "quote"),
            activity = ActivityModel(ActivityType.PLAYING, "✦ 𝑺𝒉𝒂𝒅𝒐𝒘 𝑳𝒆𝒅𝒈𝒆𝒓 ✦", "☾ plotting quietly in emerald silence", state = "do not summon ⋆", timeMode = TimeMode.NONE, largeImage = "anime_frieren_forest", largeText = "✦ Shadow Ledger · Forest Ruins ✦", smallImage = "avatar_shinobu_grace", smallText = "† Do Not Summon"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "dark_fantasy_astral_blade",
            title = "☄ Astral Warden (星影の誓い)",
            folder = "Dark Fantasy",
            description = "Luminous twilight comet sky anime art for celestial dark-fantasy vibes",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("dark fantasy", "astral", "stars", "gothic"),
            activity = ActivityModel(ActivityType.PLAYING, "☄ 𝑨𝒔𝒕𝒓𝒂𝒍 𝑾𝒂𝒓𝒅𝒆𝒏 ☄", "✧ walking the razor edge of starlight", state = "「誓い」 · oath unbroken", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_yourname_twilight", largeText = "☄ Astral Warden · Comet Oath ☄",
                smallImage = "avatar_oshi_ai_eyes",
                smallText = "✦ Oath Unbroken"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),

        // =========================================================================
        // 6. GAMING / RANKED GRIND / ESPORTS / FPS (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "gaming_ranked",
            title = "♛ Ranked Grind (ランク戦)",
            folder = "Gaming",
            description = "Animated anime gamer controller GIF with 5-stack party counter",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "ranked", "esports", "fps"),
            activity = ActivityModel(ActivityType.PLAYING, "♛ 𝑹𝒂𝒏𝒌𝒆𝒅 𝑺𝒆𝒔𝒔𝒊𝒐𝒏 ♛", "⚡ climbing elo · zero tilt, pure mechanics", state = "「連勝中」 · in queue", partyCur = 1, partyMax = 5, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_gaming_anime_controller", largeText = "♛ Ranked Grind · Anime Clutch ♛", smallImage = "avatar_kaguya_catphones", smallText = "♛ In Queue"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "gaming_coop",
            title = "✦ Co-op Squad Night (マルチ)",
            folder = "Gaming",
            description = "Vibrant anime duo street-cruise art for chill 2/4 co-op missions",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "party", "squad", "coop"),
            activity = ActivityModel(ActivityType.PLAYING, "✦ 𝑪𝒐-𝒐𝒑 𝑳𝒐𝒃𝒃𝒚 ✦", "♡ running late missions with the squad", state = "open party · join up!", partyCur = 2, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_anya_cruise", largeText = "✦ Co-op Night · Squad Cruise ✦", smallImage = "avatar_gojo_void", smallText = "✦ Open Party"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "gaming_tournament",
            title = "♛ Tournament Cup (大会モード)",
            folder = "Gaming",
            description = "Playful Gojo victory-dance anime GIF for bracket & weekend cup matches",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "competing", "esports", "tournament"),
            activity = ActivityModel(ActivityType.COMPETING, "♛ 𝑾𝒆𝒆𝒌𝒆𝒏𝒅 𝑪𝒖𝒑 · 𝑩𝑶3 ♛", "✦ bracket round · warming up the diff", state = "「優勝狙い」 · locked in", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_meme_gojo_dance", largeText = "♛ Weekend Cup · Victory Dance ♛",
                smallImage = "avatar_david_cyber",
                smallText = "♛ Best of 3"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "comp_scrims",
            title = "Team Scrims",
            folder = "Gaming",
            description = "5v5 practice scrims with full squad lobby",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "competitive", "esports", "scrims"),
            activity = ActivityModel(ActivityType.COMPETING, "Scrim Lobby", "Map review & strategy", state = "5v5 Practice", partyCur = 5, partyMax = 5, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_cyber_strategist", largeText = "⚡ 5v5 Scrims · Eagle Vision ⚡", smallImage = "avatar_kaguya_catphones", smallText = "⚡ 5v5 Scrim"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "comp_speedrun",
            title = "Speedrun PB",
            folder = "Gaming",
            description = "Chasing a new personal best split",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "speedrun", "pb", "competitive"),
            activity = ActivityModel(ActivityType.COMPETING, "Speedrun Attempt", "Any% • Chasing PB", state = "On gold pace", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_silver_gaze", largeText = "⚡ Speedrun PB · Gold Split ⚡", smallImage = "gif_gaming_killua_spark", smallText = "⚡ Gold Pace"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "gaming_fps_aimlab",
            title = "FPS Warmup",
            folder = "Gaming",
            description = "Sharp aim drills & zero-tilt one-liner",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("fps", "aim", "gaming", "esports", "warmup"),
            activity = ActivityModel(ActivityType.PLAYING, "Aim Warmup", "Crosshair crisp · Comms clean", state = "Ready to clutch", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 900, largeImage = "gif_gaming_anime_yeet", largeText = "⌁ FPS Aim Warmup · 240Hz ⌁", smallImage = "avatar_gojo_void", smallText = "⌁ 15m Warmup"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),

        // =========================================================================
        // 7. RHYTHM GAMES / INDIE GAMES / RETRO GAMING (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "gaming_chill_rpg",
            title = "Story Mode RPG",
            folder = "Gaming",
            description = "Single-player campaign with elapsed timer",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "story", "rpg", "indie"),
            activity = ActivityModel(ActivityType.PLAYING, "Adventure Mode", "Exploring side quests", state = "No spoilers", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_studio_vibe", largeText = "✧ Story Mode RPG · Side Quests ✧",
                smallImage = "avatar_bocchi_ryo",
                smallText = "✧ No Spoilers"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "rhythm_full_combo",
            title = "★ Full Combo Run (フルコンボ)",
            folder = "Rhythm & Indie",
            description = "Sparkling Kita Bocchi-the-Rock GIF for high-BPM rhythm accuracy runs",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("rhythm", "gaming", "bpm", "combo", "music"),
            activity = ActivityModel(ActivityType.COMPETING, "★ 𝑭𝒖𝒍𝒍 𝑪𝒐𝒎𝒃𝒐 𝑹𝒖𝒏 ★", "✦ chasing 99.8% accuracy · hands flying", state = "180 BPM · 「キラキラ」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_rhythm_kita_sparkle", largeText = "★ Full Combo Run · Kita Aura ★", smallImage = "avatar_bocchi_kita", smallText = "★ 180 BPM"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "indie_pixel_odyssey",
            title = "Pixel Dungeon",
            folder = "Rhythm & Indie",
            description = "Handcrafted 16-bit indie adventure mood",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("indie", "pixel", "roguelike", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "Indie Run", "One more room before bed", state = "100% achievements", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_ghibli_train", largeText = "✧ Pixel Odyssey · Ocean Train ✧",
                smallImage = "gif_rhythm_kita_sparkle",
                smallText = "✧ 100% Run"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "retro_crt_arcade",
            title = "CRT Arcade 1996",
            folder = "Rhythm & Indie",
            description = "Classic arcade cabinet & pixel scanlines vibe",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("retro", "arcade", "crt", "gaming", "classic"),
            activity = ActivityModel(ActivityType.PLAYING, "ARCADE // 1P", "Insert coin · Chasing high score", state = "Scanlines ON", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_rhythm_anime_dance", largeText = "⚡ CRT Arcade 1996 · 1P ⚡",
                smallImage = "gif_gaming_killua_spark",
                smallText = "⚡ Insert Coin"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "rhythm_bpm_rush",
            title = "♡ Late-Night Charting (音ゲー)",
            folder = "Rhythm & Indie",
            description = "Cute pastel singing chibi anime GIF for sight-reading expert beatmaps",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("rhythm", "beatmap", "music", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "♡ 𝑬𝒙𝒑𝒆𝒓𝒕 𝑪𝒉𝒂𝒓𝒕 · 200 𝑩𝑷𝑴 ♡", "✧ sight-reading stream patterns past midnight", state = "zero misses so far ⋆", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_rhythm_pastel_chibi", largeText = "♡ Expert Chart · Singing Chibi ♡",
                smallImage = "gif_chibi_bocchi_panic",
                smallText = "♫ Zero Misses"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "indie_cozy_farm",
            title = "Cozy Valley",
            folder = "Rhythm & Indie",
            description = "Relaxed cozy indie sim evening",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("indie", "cozy", "farming", "relax", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "Cozy Valley", "Watering crops & fishing at dusk", state = "Zero stress", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_totoro_rain", largeText = "❀ Cozy Valley · Rainy Dusk ❀",
                smallImage = "avatar_totoro_cozy",
                smallText = "❀ Zero Stress"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),

        // =========================================================================
        // 8. LO-FI / MUSIC / NIGHT DRIVE (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "music",
            title = "♫ Midnight Study Radio (音楽)",
            folder = "Music",
            description = "Iconic lo-fi anime study desk & cat GIF with live track progress bar",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "lofi", "synthwave"),
            activity = ActivityModel(ActivityType.LISTENING, "♫ 𝑴𝒊𝒅𝒏𝒊𝒈𝒉𝒕 𝑷𝒍𝒂𝒚𝒍𝒊𝒔𝒕 ♫", "☾ warm desk lamp, rain & chillhop loops", state = "headphones on · 「集中」", statusDisplay = StatusDisplay.DETAILS, timeMode = TimeMode.START_AND_END, durationSec = 210, largeImage = "gif_lofi_study_desk", largeText = "♫ Lo-Fi Study Desk · Headphones ♫", smallImage = "avatar_totoro_cozy", smallText = "♫ Playing Now"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "lofi_beats",
            title = "Lo-Fi Radio",
            folder = "Music",
            description = "Continuous chillhop listening presence",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("lofi", "study", "music", "chillhop"),
            activity = ActivityModel(ActivityType.LISTENING, "Lo-Fi Beats", "Chillhop to relax/code to", state = "24/7 vibe", statusDisplay = StatusDisplay.STATE, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_purple_rain", largeText = "☾ Lo-Fi Purple Rain City ☾", smallImage = "avatar_totoro_cozy", smallText = "♫ 24/7 Chill"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "drive",
            title = "Night Drive",
            folder = "Music",
            description = "Late-night cruising playlist presence",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("drive", "night", "music", "road"),
            activity = ActivityModel(ActivityType.LISTENING, "Night Drive", "Cruising under streetlights", state = "No destination", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_90s_night_drive", largeText = "☾ 90s Night Drive · Headlights ☾",
                smallImage = "avatar_lofi_girl",
                smallText = "☾ Midnight Road"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "podcast",
            title = "Podcast Walk",
            folder = "Music",
            description = "Listening to episodes while walking",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("podcast", "walk", "music", "audio"),
            activity = ActivityModel(ActivityType.LISTENING, "Podcast", "Evening walk & episodes", state = "Stepping outside", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_neko_midnight", largeText = "♫ Evening Train Podcast ♫",
                smallImage = "avatar_bocchi_ryo",
                smallText = "♫ Audio Walk"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "rain",
            title = "☕ Rainy Window Audio (雨音)",
            folder = "Music",
            description = "Cozy anime rainy window cafe cup GIF for peaceful ambient rain focus",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("rain", "cozy", "lofi", "ambient"),
            activity = ActivityModel(ActivityType.LISTENING, "☕ 𝑹𝒂𝒊𝒏 & 𝑻𝒉𝒖𝒏𝒅𝒆𝒓 ☕", "✧ droplets on cafe glass · warm cup in hand", state = "「雨の日」 · peaceful mode", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_rainy_coffee", largeText = "☕ Rainy Window Coffee · ASMR ☕",
                smallImage = "avatar_fern_calm",
                smallText = "☕ Rain Sounds"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "creative_beats",
            title = "Beat Making",
            folder = "Creative",
            description = "Producing tracks & mixing drums",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "creative", "producer", "lofi"),
            activity = ActivityModel(ActivityType.LISTENING, "DAW Session", "Mixing beats & synths", state = "128 BPM groove", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_anime_think", largeText = "⚡ DAW Beat Making · 128 BPM ⚡", smallImage = "avatar_oshi_ruby", smallText = "♫ Mixing Live"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),

        // =========================================================================
        // 9. ROMANTIC / SOFT / DREAMCORE (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "chill",
            title = "❀ Sakura Latte Chill (まったり)",
            folder = "Aesthetic",
            description = "Aesthetic sakura-blossom coffee cup GIF for soft open-DMs relaxation",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("chill", "relax", "soft", "aesthetic"),
            activity = ActivityModel(ActivityType.PLAYING, "❀ 𝑪𝒉𝒊𝒍𝒍 𝑴𝒐𝒅𝒆 · 桜ラテ ❀", "♡ taking life slow · sweet blossom breeze", state = "DMs open ⋆｡°✩", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_retro_sakura_latte", largeText = "❀ Sakura Latte · Chill Vibes ❀",
                smallImage = "avatar_shinobu_grace",
                smallText = "♡ DMs Open"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "cozy",
            title = "☕ Cozy Evening · Slice of Life",
            folder = "Aesthetic",
            description = "Warm slice-of-life anime kitchen GIF for relaxed evening wind-down",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("cozy", "warm", "soft", "evening"),
            activity = ActivityModel(ActivityType.PLAYING, "☕ 𝑪𝒐𝒛𝒚 𝑬𝒗𝒆𝒏𝒊𝒏𝒈 ☕", "✧ warm tea, soft lamp & zero rush tonight", state = "「のんびり」 · unwinding", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_retro_cpk_kitchen", largeText = "☕ Cozy Anime Evening (おうち)",
                smallImage = "avatar_marin_smile",
                smallText = "☕ Unwinding"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "stargaze",
            title = "☄ Stargazing · Shooting Stars",
            folder = "Watching",
            description = "Dreamy pastel pink-lavender meteor shower GIF for calm night-sky mood",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("space", "night", "dreamcore", "soft"),
            activity = ActivityModel(ActivityType.WATCHING, "☄ 𝑵𝒊𝒈𝒉𝒕 𝑺𝒌𝒚 · 流れ星 ☄", "✧ counting constellations & quiet wishes", state = "offline mind ⋆｡°✩", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_soft_shooting_stars", largeText = "☄ Pastel Shooting Stars (流れ星)",
                smallImage = "avatar_oshi_ruby",
                smallText = "☄ Make a Wish"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "soft_moonlit_letters",
            title = "☄ Moonlit Notes (星に願いを)",
            folder = "Romantic & Soft",
            description = "Emotional Your Name meteor sky GIF with tender late-night quote",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("romantic", "soft", "love", "quote", "moon"),
            activity = ActivityModel(ActivityType.WATCHING, "☄ 𝑴𝒐𝒐𝒏𝒍𝒊𝒕 𝑵𝒐𝒕𝒆𝒔 ☄", "♡ keeping a quiet corner warm for you", state = "always a message away ⋆", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_soft_yourname_meteor", largeText = "☄ Moonlit Notes · Meteor Wish ☄",
                smallImage = "gif_eboy_makima_pop",
                smallText = "♡ Always Here"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "dreamcore_cloud_stair",
            title = "Cloud Liminal",
            folder = "Romantic & Soft",
            description = "Surreal pastel dreamcore horizon mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("dreamcore", "pastel", "liminal", "soft", "aesthetic"),
            activity = ActivityModel(ActivityType.WATCHING, "Pastel Horizon", "somewhere between awake and dreaming", state = "drifting slowly", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_neko_sakura", largeText = "✧ Cloud Liminal · Starfield ✧",
                smallImage = "avatar_marin_smile",
                smallText = "✧ Dreaming"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "romantic_two_headphones",
            title = "Shared Earbud",
            folder = "Romantic & Soft",
            description = "Sweet two-person late-night playlist mood",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("romantic", "music", "couple", "soft", "quote"),
            activity = ActivityModel(ActivityType.LISTENING, "Our Late Playlist", "same song, different skies", state = "listening together", partyCur = 2, partyMax = 2, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_kitsune_lantern", largeText = "♡ Shared Earbud · Same Sky ♡", smallImage = "avatar_oshi_ai_wink", smallText = "♡ Duo 2/2"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),

        // =========================================================================
        // 10. MINIMALIST / CLEAN / MONOCHROME & FOCUS (17 presets — all legacy preserved)
        // =========================================================================
        AestheticTemplate(
            id = "minimal",
            title = "Minimal Clean",
            folder = "Aesthetic",
            description = "Ultra-minimal lowercase presence",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("minimal", "clean", "monochrome"),
            activity = ActivityModel(ActivityType.PLAYING, "online.", "quietly here", state = "quiet", largeImage = "anime_shinkai_clouds", largeText = "✧ Minimal Clean · Quiet Sky ✧",
                smallImage = "gif_rhythm_pastel_chibi",
                smallText = "● Online"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "minimal_dnd",
            title = "Do Not Disturb",
            folder = "Aesthetic",
            description = "Clean quiet status for uninterrupted work",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("minimal", "focus", "monochrome", "dnd"),
            activity = ActivityModel(ActivityType.PLAYING, "Busy", "Heads down · Replies later", state = "Quiet mode", timeMode = TimeMode.NONE, largeImage = "anime_violet_snowfall", largeText = "☾ Do Not Disturb · Frost ☾",
                smallImage = "avatar_fern_calm",
                smallText = "☾ Quiet Mode"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "minimal_silent",
            title = "Silent Focus",
            folder = "Aesthetic",
            description = "Minimal distraction-free deep focus block",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("minimal", "study", "focus", "clean"),
            activity = ActivityModel(ActivityType.PLAYING, "Focus", "One task at a time", state = "No notifications", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_totoro_rain", largeText = "✦ Silent Focus · Rain ✦",
                smallImage = "avatar_fern_calm",
                smallText = "✦ No Pings"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "coding",
            title = "Late Night Coding",
            folder = "Coding",
            description = "Active Android & Kotlin development session",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("coding", "dev", "minimal", "kotlin"),
            activity = ActivityModel(ActivityType.PLAYING, "Code Studio", "Building Android apps", state = "Kotlin + Compose", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_gaming_cpk_coder", largeText = "⌁ Late Night Coding · Kotlin ⌁", smallImage = "avatar_gojo_void", smallText = "⌁ Building"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "coding_debug",
            title = "Bug Hunting",
            folder = "Coding",
            description = "Deep debugging status with elapsed timer",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("coding", "debug", "dev"),
            activity = ActivityModel(ActivityType.PLAYING, "Debugging", "Tracking down edge cases", state = "Coffee powered", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_tokyo_neon_street", largeText = "⚡ Bug Hunting · Midnight ⚡", smallImage = "avatar_david_cyber", smallText = "⚡ Debugging"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "coding_ship",
            title = "Shipping Release",
            folder = "Coding",
            description = "Release preparation & build verification",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("coding", "release", "dev"),
            activity = ActivityModel(ActivityType.PLAYING, "Release Prep", "Testing final build", state = "Almost live", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_lucy_cyber_dive", largeText = "✦ Shipping Release · Launch ✦",
                smallImage = "avatar_david_cyber",
                smallText = "✦ Ready"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "design",
            title = "Design Sprint",
            folder = "Coding",
            description = "UI layout iteration and prototyping",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("design", "ui", "minimal", "creative"),
            activity = ActivityModel(ActivityType.PLAYING, "Creative Lab", "Refining UI layouts", state = "In flow state", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_kaguya_silhouette", largeText = "✧ Design Sprint · Studio ✧",
                smallImage = "avatar_lofi_girl",
                smallText = "✧ In Flow"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "study",
            title = "Deep Study",
            folder = "Studying",
            description = "25-minute countdown Pomodoro block",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("study", "focus", "pomodoro"),
            activity = ActivityModel(ActivityType.PLAYING, "Study Session", "Pomodoro • 25 min block", state = "Do not disturb", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1500, largeImage = "gif_lofi_study_desk", largeText = "✦ Deep Study · 25m Pomodoro ✦", smallImage = "avatar_yachiyo_moon", smallText = "☕ 25m Block"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "pomodoro",
            title = "Loop Pomodoro",
            folder = "Studying",
            description = "Auto-looping 25-minute focus sprints",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("pomodoro", "study", "focus"),
            activity = ActivityModel(ActivityType.PLAYING, "Focus Loop", "25m Sprint • Auto-loop", state = "Deep work", timeMode = TimeMode.LOOPING, durationSec = 1500, largeImage = "anime_shinkai_clouds", largeText = "✧ Loop Pomodoro · Focus ✧", smallImage = "avatar_oshi_ai_wink", smallText = "✧ Auto-Loop"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "exam_prep",
            title = "Exam Review",
            folder = "Studying",
            description = "Practice sets & slow replies indicator",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("study", "exam", "focus"),
            activity = ActivityModel(ActivityType.PLAYING, "Exam Prep", "Reviewing notes & practice sets", state = "Slow replies", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_frieren_forest", largeText = "✦ Exam Review · Notes ✦",
                smallImage = "avatar_bocchi_ryo",
                smallText = "✦ Slow Replies"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "reading",
            title = "Reading Hour",
            folder = "Studying",
            description = "Quiet reading session with elapsed time",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("books", "reading", "minimal"),
            activity = ActivityModel(ActivityType.WATCHING, "Reading", "Chapter by chapter", state = "Quiet mode", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_retro_anime_nom", largeText = "✧ Reading Hour · Chapters ✧",
                smallImage = "avatar_aki_kon",
                smallText = "✧ Quiet"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "work_focus",
            title = "Deep Work",
            folder = "Working",
            description = "Heads-down productivity indicator",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("work", "focus", "clean"),
            activity = ActivityModel(ActivityType.PLAYING, "Work Mode", "Heads down on tasks", state = "Reply after meeting", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_tokyo_neon_street", largeText = "✦ Deep Work · Heads Down ✦",
                smallImage = "avatar_kaguya_peace",
                smallText = "✦ Focused"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "work_meeting",
            title = "In a Meeting",
            folder = "Working",
            description = "30-minute countdown while on a call",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("work", "call", "meeting"),
            activity = ActivityModel(ActivityType.PLAYING, "Team Sync", "On a call right now", state = "Ping if urgent", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800, largeImage = "anime_ghibli_train", largeText = "● In a Meeting · 30m ●", smallImage = "avatar_fern_calm", smallText = "● On Call"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "work_writing",
            title = "Writing Docs",
            folder = "Working",
            description = "Drafting notes and organizing ideas",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("work", "docs", "writing"),
            activity = ActivityModel(ActivityType.PLAYING, "Drafting Notes", "Writing & organizing ideas", state = "Focused", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_soft_anime_blush", largeText = "✧ Writing Docs · Drafts ✧",
                smallImage = "avatar_totoro_cozy",
                smallText = "✧ Drafting"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "creative_art",
            title = "Digital Illustration",
            folder = "Creative",
            description = "Drawing & painting session with elapsed timer",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("art", "creative", "drawing"),
            activity = ActivityModel(ActivityType.PLAYING, "Art Canvas", "Sketching & coloring", state = "Pen tablet active", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_kaguya_blush", largeText = "✦ Digital Art · Canvas ✦",
                smallImage = "avatar_zerotwo_pink",
                smallText = "✦ Drawing"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "creative_video",
            title = "Video Editing",
            folder = "Creative",
            description = "Cutting timeline & color grading project",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("video", "creative", "editing"),
            activity = ActivityModel(ActivityType.PLAYING, "Timeline Studio", "Editing & color grading", state = "Rendering soon", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_yourname_twilight", largeText = "✦ Video Editing · Grading ✦", smallImage = "gif_rhythm_pastel_chibi", smallText = "✦ Rendering"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "creative_3d",
            title = "3D Modeling",
            folder = "Creative",
            description = "Sculpting meshes & lighting scenes",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("3d", "creative", "modeling"),
            activity = ActivityModel(ActivityType.PLAYING, "3D Viewport", "Modeling & shading", state = "Polishing geometry", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_retro_anime_nod", largeText = "⚡ 3D Viewport · Shaders ⚡",
                smallImage = "avatar_lucy_moon",
                smallText = "⚡ Shading"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),

        // =========================================================================
        // 11. MEME-INSPIRED / INTERNET CULTURE (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "meme_touch_grass",
            title = "🌿 Touching Grass (草を食べる)",
            folder = "Meme & Culture",
            description = "Iconic Bocchi-the-Rock Ryo eating weeds GIF for peak internet humor",
            iconCategory = TemplateIconCategory.TRAVEL,
            tags = listOf("meme", "internet", "afk", "funny", "grass"),
            activity = ActivityModel(ActivityType.PLAYING, "🌿 𝑶𝒖𝒕𝒔𝒊𝒅𝒆.𝒆𝒙𝒆 🌿", "✦ broke & touching grass in 4K HDR", state = "sun too bright · 「草」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_meme_ryo_weeds", largeText = "🌿 Touching Grass · Ryo Meme 🌿",
                smallImage = "avatar_kaguya_catphones",
                smallText = "🌿 4K HDR Grass"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "meme_braincell_loading",
            title = "✦ Single Braincell (脳みそ1%)",
            folder = "Meme & Culture",
            description = "Cute chaotic pastel Miku plushie art for buffering braincell hours",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("meme", "funny", "internet", "buffering"),
            activity = ActivityModel(ActivityType.PLAYING, "✦ 𝑩𝒓𝒂𝒊𝒏𝒄𝒆𝒍𝒍.𝒅𝒍𝒍 ✦", "୨୧ buffering at 99% since 08:00 AM", state = "powered by snacks ♡", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_miku_stage", largeText = "✦ Single Braincell · Plushie ✦",
                smallImage = "gif_chibi_anya_heh",
                smallText = "✦ 99% Buffering"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "meme_npc_dialogue",
            title = "Side Quest NPC",
            folder = "Meme & Culture",
            description = "Lighthearted RPG NPC humor",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("meme", "npc", "gaming", "funny", "internet"),
            activity = ActivityModel(ActivityType.PLAYING, "Side Quest NPC", "Press E to hear questionable advice", state = "Idle animation", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_meme_anime_laugh", largeText = "✦ Side Quest NPC · Idle ✦",
                smallImage = "gif_meme_ryo_weeds",
                smallText = "✦ Press E"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "meme_main_character",
            title = "Plot Twist Pending",
            folder = "Meme & Culture",
            description = "Dramatic internet-era one-liner",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("meme", "internet", "quote", "funny"),
            activity = ActivityModel(ActivityType.WATCHING, "Season 2026", "Skipping filler episodes", state = "Character development", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_meme_anime_shrug", largeText = "★ Plot Twist Pending · Stage ★",
                smallImage = "avatar_bocchi_ryo",
                smallText = "★ Main Character"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "meme_zero_sleep",
            title = "☕ 4 AM Decisions (睡眠不足)",
            folder = "Meme & Culture",
            description = "Retro 90s anime steaming coffee cups GIF for peak 4 AM caffeine lore",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("meme", "coffee", "night", "sleep", "funny"),
            activity = ActivityModel(ActivityType.PLAYING, "☕ 𝑺𝒍𝒆𝒆𝒑_𝑺𝒄𝒉𝒆𝒅𝒖𝒍𝒆.𝒆𝒙𝒆 ☕", "✦ Error 404: sleep not found tonight", state = "iced coffee #3 · 「徹夜」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_retro_steaming_coffee", largeText = "☕ 4 AM Decisions · Coffee #3 ☕",
                smallImage = "avatar_bocchi_ryo",
                smallText = "☕ Zero Sleep"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "meme_alt_tab_pro",
            title = "47 Open Tabs",
            folder = "Meme & Culture",
            description = "Internet multitasker energy",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("meme", "internet", "tabs", "tech", "funny"),
            activity = ActivityModel(ActivityType.PLAYING, "Browser Tabs", "47 open · finding which plays audio", state = "RAM crying softly", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_meme_anime_facepalm", largeText = "⚡ 47 Open Tabs · RAM Crying ⚡",
                smallImage = "gif_gaming_killua_spark",
                smallText = "⚡ 99% RAM"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),

        // =========================================================================
        // 12. SEASONAL & EXPERIMENTAL AESTHETICS + LIFESTYLE (12 presets)
        // =========================================================================
        AestheticTemplate(
            id = "cinema",
            title = "Movie Night",
            folder = "Watching",
            description = "Watch party status with 1/4 seats",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("movies", "watch", "party"),
            activity = ActivityModel(ActivityType.WATCHING, "Cinema Night", "Popcorn ready", state = "No spoilers!", partyCur = 1, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_kitsune_snow", largeText = "★ Movie Night · Watch Party ★", smallImage = "avatar_shinobu_grace", smallText = "★ 1/4 Seats"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "night_owl",
            title = "Night Owl",
            folder = "Watching",
            description = "Late-night city lights mood presence",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("night", "aesthetic", "city"),
            activity = ActivityModel(ActivityType.WATCHING, "3 AM Thoughts", "City lights & quiet streets", state = "Awake past midnight", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_soft_anime_happy", largeText = "☾ 3 AM Night Owl · Skyline ☾",
                smallImage = "avatar_violet_snow",
                smallText = "☾ Past 3 AM"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "afk_short",
            title = "Quick AFK",
            folder = "AFK / Break",
            description = "10-minute away countdown timer",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("afk", "break", "timer"),
            activity = ActivityModel(ActivityType.PLAYING, "Away From Phone", "Stepped away briefly", state = "Back in 10m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 600, largeImage = "anime_kitsune_twilight", largeText = "👻 Quick AFK · Back in 10m 👻", smallImage = "avatar_yachiyo_moon", smallText = "👻 Back Soon"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "coffee",
            title = "Coffee Break",
            folder = "AFK / Break",
            description = "15-minute café recharge status",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("coffee", "chill", "break"),
            activity = ActivityModel(ActivityType.PLAYING, "Café Break", "Iced latte in hand", state = "Back in 15m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 900, largeImage = "gif_lofi_anime_sleep", largeText = "☕ Café Break · 15m Recharge ☕", smallImage = "avatar_lofi_girl", smallText = "☕ Iced Latte"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "cooking",
            title = "Kitchen Mode",
            folder = "AFK / Break",
            description = "30-minute cooking countdown",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("food", "cozy", "cooking"),
            activity = ActivityModel(ActivityType.PLAYING, "Cooking", "Trying a new recipe", state = "Hands busy!", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800, largeImage = "gif_retro_cpk_kitchen", largeText = "✦ Kitchen Mode · Cooking ✦",
                smallImage = "avatar_totoro_cozy",
                smallText = "✦ Hands Busy"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "workout",
            title = "Gym Session",
            folder = "AFK / Break",
            description = "Active training & workout session",
            iconCategory = TemplateIconCategory.FITNESS,
            tags = listOf("workout", "fitness", "gym"),
            activity = ActivityModel(ActivityType.COMPETING, "Workout", "Push day • High energy", state = "Hydrating", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_sukuna_shrine", largeText = "⚡ Gym Session · Push Day ⚡",
                smallImage = "avatar_killua_spark",
                smallText = "⚡ High Energy"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "travel",
            title = "On The Road",
            folder = "AFK / Break",
            description = "Traveling away from desk status",
            iconCategory = TemplateIconCategory.TRAVEL,
            tags = listOf("travel", "trip", "window"),
            activity = ActivityModel(ActivityType.PLAYING, "Exploring", "Window seat views", state = "Away from desk", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_ghibli_train", largeText = "✧ On The Road · Window Seat ✧",
                smallImage = "avatar_lucy_moon",
                smallText = "✧ Away"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "chill_tea",
            title = "Midnight Tea",
            folder = "AFK / Break",
            description = "Late-night warm tea & calm relaxation",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("chill", "lifestyle", "tea", "cozy"),
            activity = ActivityModel(ActivityType.PLAYING, "Midnight Tea", "Steeping oolong & unwinding", state = "Slow evening", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_retro_sakura_latte", largeText = "❀ Midnight Tea · Oolong ❀",
                smallImage = "gif_eboy_makima_pop",
                smallText = "❀ Slow Evening"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "seasonal_autumn_amber",
            title = "Autumn Amber",
            folder = "Seasonal",
            description = "Crisp October leaves & warm cinnamon mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("seasonal", "autumn", "fall", "amber", "cozy"),
            activity = ActivityModel(ActivityType.WATCHING, "Autumn Dusk", "golden leaves & spiced cider", state = "sweater weather", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_golden_sunset", largeText = "✧ Autumn Dusk · Amber Sky ✧",
                smallImage = "avatar_fern_calm",
                smallText = "✧ Sweater Weather"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "seasonal_winter_frost",
            title = "Winter Solitude",
            folder = "Seasonal",
            description = "Quiet snowfall & frosted window glass",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("seasonal", "winter", "snow", "frost", "calm"),
            activity = ActivityModel(ActivityType.WATCHING, "First Snowfall", "frost patterns on quiet glass", state = "staying warm", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_dream_ribbon", largeText = "❄ Winter Solitude · Snowfall ❄",
                smallImage = "avatar_shinobu_grace",
                smallText = "❄ Staying Warm"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "seasonal_sakura_spring",
            title = "Spring Petals",
            folder = "Seasonal",
            description = "Fresh spring breeze & blossom avenue",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("seasonal", "spring", "sakura", "blossom", "soft"),
            activity = ActivityModel(ActivityType.WATCHING, "Spring Breeze", "blossom petals along the canal", state = "fresh start", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_soft_moon_sakura", largeText = "❀ Spring Petals · Full Moon ❀",
                smallImage = "avatar_violet_snow",
                smallText = "❀ Fresh Start"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "experimental_void_signal",
            title = "Liminal Frequency",
            folder = "Experimental",
            description = "Abstract radio-static experimental aesthetic",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("experimental", "liminal", "void", "radio", "aesthetic"),
            activity = ActivityModel(ActivityType.LISTENING, "FREQ // 108.4", "tuning between midnight stations", state = "signal fading", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_cyber_lucy_moon", largeText = "☾ FREQ // 108.4 · Lunar Void ☾",
                smallImage = "avatar_violet_snow",
                smallText = "☾ Tuning..."),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "eboy_zerotwo_darling",
            title = "Zero Two · Darling",
            folder = "E-Boy / E-Girl",
            description = "Playful pink-haired anime smile with expressive Y2K heart aura",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anime", "zerotwo", "darling", "y2k", "pink", "gif", "viral"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "♡ 𝒟𝒶𝓇𝓁𝒾𝓃𝑔 · 002 ♡",
                "✧ smile bright, hearts faster ⋆",
                state = "「 caught in your orbit 」",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_eboy_zerotwo_smile",
                largeText = "♡ Zero Two · Darling Smile ♡",
                smallImage = "gif_eboy_makima_pop",
                smallText = "♡ 002 · Vibing"
            ),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.COQUETTE
        ),
        AestheticTemplate(
            id = "eboy_marin_sunbeam",
            title = "Marin · Cosplay Glow",
            folder = "E-Boy / E-Girl",
            description = "Radiant Marin smile with warm Y2K sparkle energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anime", "marin", "cosplay", "egirl", "smile", "gif", "trending"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "✧ 𝑀𝒶𝓇𝒾𝓃 · 𝒢𝓁𝑜𝓌 ✧",
                "「 living in main-character sunlight 」",
                state = "⋆ fitting room · outfit check ♡",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_eboy_marin_smile",
                largeText = "✧ Marin · Cosplay Daylight ✧",
                smallImage = "avatar_oshi_ai_wink",
                smallText = "✧ Main Character"
            ),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "gaming_killua_godspeed",
            title = "Killua · Godspeed",
            folder = "Gaming",
            description = "Crackling lightning aura for high-APM clutches and ranked streaks",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "killua", "lightning", "godspeed", "esports", "ranked", "gif"),
            activity = ActivityModel(
                ActivityType.COMPETING,
                "⚡ 𝒢𝑜𝒹𝓈𝓅𝑒𝑒𝒹 · 0ms ⚡",
                "【 0.01s reaction · lightning pace 】",
                state = "▸ ranked clutch · no hesitation ◂",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_gaming_killua_spark",
                largeText = "⚡ Killua · Lightning Reflex ⚡",
                smallImage = "avatar_gojo_void",
                smallText = "⚡ Godspeed Mode"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "soft_howl_starfall",
            title = "Howl · Falling Stars",
            folder = "Romantic / Soft",
            description = "Dreamy starlight sky & quiet midnight promise",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anime", "howl", "stars", "dreamcore", "romantic", "soft", "gif"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "☾ 𝑆𝑡𝑎𝑟𝑓𝑎𝑙𝑙 · 𝑀𝑒𝑎𝑑𝑜𝑤 ☽",
                "♡ catching falling stars before dawn ⋆",
                state = "✧ a heart is a heavy burden ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_soft_howl_stars",
                largeText = "☾ Starfall Sky · Dreamcore ☽",
                smallImage = "avatar_violet_snow",
                smallText = "♡ Wishing on Stars"
            ),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "lofi_pixel_ramen_rain",
            title = "Midnight Pixel Ramen",
            folder = "Lo-Fi / Music",
            description = "Warm neon ramen stall in rainy pixel night",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("lofi", "pixel", "ramen", "rain", "cozy", "night", "gif"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "『 𝑅𝑎𝑚𝑒𝑛 · 02:30 AM 』",
                "☾ rain on neon awnings · warm broth ⋆",
                state = "♪ vinyl crackle & city drizzle",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_lofi_pixel_ramen",
                largeText = "『 Midnight Ramen · Pixel Rain 』",
                smallImage = "avatar_violet_snow",
                smallText = "☾ Steaming Bowl"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.LOFI_NIGHT
        ),
        AestheticTemplate(
            id = "rhythm_bocchi_panic_chibi",
            title = "Bocchi · Social Battery 0%",
            folder = "Rhythm / Indie",
            description = "Relatable chibi Bocchi meltdown when voice chat pings unexpectedly",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("bocchi", "chibi", "introvert", "anime", "panic", "gif", "meme"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "『 𝐵𝑜𝑐𝑐ℎ𝑖 · 𝑆𝑜𝑐𝑖𝑎𝑙 0% 』",
                "▸ hiding behind guitar amp · send help ◂",
                state = "⋆ introvert recharging in closet ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_chibi_bocchi_panic",
                largeText = "『 Bocchi · Chibi Panic 』",
                smallImage = "avatar_oshi_ai_wink",
                smallText = "⋆ Battery 1%"
            ),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.RETRO_PIXEL
        ),
        AestheticTemplate(
            id = "meme_anya_smug_heh",
            title = "Anya · Heh Mode",
            folder = "Meme / Internet",
            description = "Iconic smug chibi grin for chaotic Discord lobby energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anya", "heh", "smug", "meme", "chibi", "anime", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "✦ 𝐻𝑒ℎ. · 𝑀𝑖𝑛𝑑 𝑅𝑒𝑎𝑑𝑒𝑟 ✦",
                "「 saw your search history · waku waku 」",
                state = "⋆ peanuts acquired · chaos armed ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_chibi_anya_heh",
                largeText = "✦ Anya · Heh Face ✦",
                smallImage = "avatar_bocchi_ryo",
                smallText = "✦ Waku Waku"
            ),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_fern_pout_watch",
            title = "Fern · Quiet Pout",
            folder = "Anime / Manga",
            description = "Cute chibi Fern pout when you stay up past midnight again",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("fern", "frieren", "pout", "chibi", "anime", "gif", "cute"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "「 𝐹𝑒𝑟𝑛 · 𝑀𝑖𝑑𝑛𝑖𝑔ℎ𝑡 𝑃𝑜𝑢𝑡 」",
                "☾ staying up way too late again... ⋆",
                state = "✧ grumpy mage watching silently ♡",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_chibi_fern_pout",
                largeText = "「 Fern · Chibi Pout 」",
                smallImage = "avatar_yachiyo_smile",
                smallText = "☾ Go To Sleep"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_frieren_star_journey",
            title = "Frieren · Beyond Stars",
            folder = "Anime / Manga",
            description = "Quiet thousand-year journey beneath an endless starlit sky",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("frieren", "anime", "stars", "fantasy", "calm", "quote"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "☾ 𝐵𝑒𝑦𝑜𝑛𝑑 𝐽𝑜𝑢𝑟𝑛𝑒𝑦'𝑠 𝐸𝑛𝑑 ☽",
                "✦ collecting small spells & quiet memories ✦",
                state = "「 ten years felt like a heartbeat 」",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_neko_moonlight",
                largeText = "☾ Frieren · Starlit Sky ☽",
                smallImage = "avatar_kaguya_peace",
                smallText = "✦ Collecting Spells"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "cyber_edgerunners_sandevistan",
            title = "Sandevistan · Overclock",
            folder = "Cybercore",
            description = "Neon Night City adrenaline with chromed-out cyberpunk energy",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("cyberpunk", "david", "edgerunners", "sandevistan", "neon", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "⟨ 𝑆𝐴𝑁𝐷𝐸𝑉𝐼𝑆𝑇𝐴𝑁 // 99% ⟩",
                "⌁ chrome humming · Night City after dark ⌁",
                state = "▸ time slowed · neon trails ◂",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_cyber_anime_lurk",
                largeText = "⟨ David · Night City Overclock ⟩",
                smallImage = "gif_gaming_killua_spark",
                smallText = "⌁ To The Moon"
            ),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "dark_fantasy_sukuna_domain",
            title = "Malevolent Shrine",
            folder = "Dark Fantasy",
            description = "Crimson shrine & cursed-energy sovereign aesthetic",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("dark", "fantasy", "sukuna", "shrine", "villain", "gothic", "anime"),
            activity = ActivityModel(
                ActivityType.COMPETING,
                "꧁ 𝑀𝑎𝑙𝑒𝑣𝑜𝑙𝑒𝑛𝑡 𝑆ℎ𝑟𝑖𝑛𝑒 ꧂",
                "† stand proud, you are strong 𖤐",
                state = "༒ domain expansion · 200m radius ༒",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_blade_monochrome",
                largeText = "꧁ Crimson Shrine · Domain ꧂",
                smallImage = "avatar_kaneki_mask",
                smallText = "† Cursed Energy"
            ),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.ROYAL_ORNATE
        ),
        AestheticTemplate(
            id = "emo_kaneki_silence",
            title = "Kaneki · Monochrome Rain",
            folder = "Emo / Grunge",
            description = "Stark black-and-white reflection with quiet midnight melancholy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("emo", "grunge", "kaneki", "monochrome", "dark", "gif"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "† 1000 − 7 · 𝑆𝑖𝑙𝑒𝑛𝑐𝑒 †",
                "𖤐 counting down in the dark · headphones on",
                state = "† unraveling slowly · DND †",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_goth_anime_stare",
                largeText = "† Kaneki · Monochrome †",
                smallImage = "avatar_aki_kon",
                smallText = "† Offline Mind"
            ),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "coding_midnight_compiler",
            title = "Midnight Ship & Coffee",
            folder = "Coding",
            description = "Late-night shipping sprint with zero distractions & clean commits",
            iconCategory = TemplateIconCategory.CODING,
            tags = listOf("coding", "dev", "kotlin", "git", "midnight", "focus", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "⟨ 𝑀𝑖𝑑𝑛𝑖𝑔ℎ𝑡 𝐵𝑢𝑖𝑙𝑑 // 03:14 ⟩",
                "⌁ refactoring at 3AM · zero warnings ⌁",
                state = "▸ git push · tests green ◂",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_cyber_anime_dash",
                largeText = "⟨ Late-Night Coder · Shipping ⟩",
                smallImage = "avatar_david_cyber",
                smallText = "⌁ Compiling..."
            ),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "gaming_fps_radiant_climb",
            title = "Aim Lab · Immortal Climb",
            folder = "Gaming",
            description = "Locked-in FPS warmups and competitive solo queue grind",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "fps", "valorant", "ranked", "esports", "grind", "gif"),
            activity = ActivityModel(
                ActivityType.COMPETING,
                "【 𝑅𝑎𝑛𝑘𝑒𝑑 𝐺𝑟𝑖𝑛𝑑 · 𝐿𝑜𝑐𝑘𝑒𝑑 𝐼𝑛 】",
                "▸ crosshair locked · one more win ◂",
                state = "⚡ comms on · clutch rounds only",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_gaming_anime_gg",
                largeText = "【 Competitive Grind · Live 】",
                smallImage = "gif_gaming_killua_spark",
                smallText = "▸ Peak Form"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "romantic_yourname_twilight",
            title = "Kataware-Doki · Dusk",
            folder = "Romantic / Soft",
            description = "Magic hour twilight sky when two timelines cross",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("romantic", "yourname", "twilight", "comet", "anime", "gif"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "♡ 𝐾𝑎𝑡𝑎𝑤𝑎𝑟𝑒-𝐷𝑜𝑘𝑖 · 𝐷𝑢𝑠𝑘 ♡",
                "☾ searching for someone across twilight ⋆",
                state = "✧ write your name on my palm ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_soft_anime_smile",
                largeText = "♡ Twilight Comet · Magic Hour ♡",
                smallImage = "avatar_marin_smile",
                smallText = "♡ Magic Hour"
            ),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "lofi_rainy_totoro_stop",
            title = "Rainy Bus Stop · Cozy",
            folder = "Lo-Fi / Music",
            description = "Gentle umbrella rain & nostalgic studio calm",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("lofi", "totoro", "rain", "ghibli", "cozy", "chill"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "☾ 𝑅𝑎𝑖𝑛𝑦 𝐵𝑢𝑠 𝑆𝑡𝑜𝑝 · 𝐶ℎ𝑖𝑙𝑙 ☽",
                "♪ raindrops on umbrella · slow evening",
                state = "⋆ waiting for the night bus ♡",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_midnight_jacket",
                largeText = "☾ Rainy Bus Stop · Cozy ☽",
                smallImage = "avatar_yachiyo_moon",
                smallText = "☾ Rain Sounds"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.LOFI_NIGHT
        ),
        AestheticTemplate(
            id = "rhythm_miku_encore",
            title = "Miku · Hologram Encore",
            folder = "Rhythm / Indie",
            description = "Electric teal concert lights & 180 BPM rhythm chart",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("rhythm", "miku", "vocaloid", "concert", "stage", "anime"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "✦ 𝐻𝑜𝑙𝑜𝑔𝑟𝑎𝑚 𝐸𝑛𝑐𝑜𝑟𝑒 · 180 BPM ✦",
                "「 glowsticks up · full combo streak 」",
                state = "♪ rhythm charts & teal stage lights ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_neko_pastel",
                largeText = "✦ Vocaloid Stage · Encore ✦",
                smallImage = "avatar_oshi_ai_eyes",
                smallText = "♪ Full Combo"
            ),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "minimal_shinkai_clouds",
            title = "Summer Clouds · Quiet",
            folder = "Minimalist",
            description = "Clean crisp clouds & distraction-free serene focus",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("minimal", "clean", "clouds", "summer", "calm", "aesthetic"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "· 𝑆𝑢𝑚𝑚𝑒𝑟 𝐶𝑙𝑜𝑢𝑑𝑠 ·",
                "quiet afternoon · clear horizon",
                state = "· slow breathing · offline soon ·",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_kitsune_amber",
                largeText = "· Clear Sky · Minimal ·",
                smallImage = "avatar_frieren_soft",
                smallText = "· Serene"
            ),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "anime_kaguya_moon_trio",
            title = "Tsukuyomi · Starlight Trio",
            folder = "Anime / Manga",
            description = "Cosmic Princess Kaguya stage shimmer & iridescent night vibes",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("kaguya", "yachiyo", "tsukuyomi", "anime", "idol", "gif"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "✦ 「超かぐや姫」 𝑆𝑡𝑎𝑔𝑒 ✦",
                "☾ moonlit chorus · iridescent spotlight ⋆",
                state = "✧ live from Tsukuyomi world ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_anime_friendly_wave",
                largeText = "✦ Cosmic Princess Kaguya · Live ✦",
                smallImage = "gif_anime_cpk_kaguya_peace",
                smallText = "✦ Tsukuyomi Live"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "seasonal_tokyo_neon_rain",
            title = "Tokyo Midnight Walk",
            folder = "Seasonal",
            description = "Neon-lit rainy alleyways & unhurried midnight stroll",
            iconCategory = TemplateIconCategory.TRAVEL,
            tags = listOf("seasonal", "tokyo", "neon", "rain", "night", "city", "anime"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "☾ 𝑇𝑜𝑘𝑦𝑜 · 01:45 AM ☽",
                "「 wet asphalt & glowing vending machines 」",
                state = "⋆ headphones on · wandering slow ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_neon_portrait",
                largeText = "☾ Tokyo Neon · Midnight ☽",
                smallImage = "avatar_yachiyo_moon",
                smallText = "☾ Night Walk"
            ),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.LOFI_NIGHT
        )        ,
        // =========================================================================
        // 13. EXPANDED SIGNATURE COLLECTION (20 curated templates — 150 total)
        // =========================================================================
        AestheticTemplate(
            id = "emo_velvet_static",
            title = "Velvet Rose Static",
            folder = "Emo & Dark",
            description = "Crimson rose rain, static noise & bittersweet midnight thoughts",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("emo", "grunge", "rose", "rain", "sadcore", "gif", "anime"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "† 𝑉𝑒𝑙𝑣𝑒𝑡 𝑆𝑡𝑎𝑡𝑖𝑐 †",
                "「 crimson petals on cracked glass 」",
                state = "⋆ headphones maxed · disappearing ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_goth_anime_tears",
                largeText = "† Rose Rain · Sadcore †",
                smallImage = "avatar_aki_kon",
                smallText = "† Late Hours"
            ),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "emo_ink_cathedral",
            title = "Monochrome Ink Notes",
            folder = "Emo & Dark",
            description = "Black-and-white manga ink mood for quiet introspection",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("emo", "monochrome", "manga", "ink", "dark academia", "gif"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "❦ 𝐼𝑛𝑘 & 𝑆𝑖𝑙𝑒𝑛𝑐𝑒 ❦",
                "「 pages stained with 2am ink 」",
                state = "† unreadable · do not disturb †",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_velvet_night",
                largeText = "❦ Monochrome Ink ❦",
                smallImage = "avatar_kaneki_mask",
                smallText = "❦ Quiet Arc"
            ),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.DARK_ACADEMIA
        ),
        AestheticTemplate(
            id = "emo_rainy_library",
            title = "Dark Academia Library",
            folder = "Emo & Dark",
            description = "Snowy parchment letters, candle glow & quiet study chapters",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("dark academia", "study", "books", "snow", "aesthetic", "anime"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "❦ 𝑂𝑙𝑑 𝐿𝑖𝑏𝑟𝑎𝑟𝑦 · 𝐶ℎ. 𝐼𝑉 ❦",
                "「 footnotes, tea & winter glass 」",
                state = "⋆ memorizing forgotten verses ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_neko_cyber",
                largeText = "❦ Winter Archive ❦",
                smallImage = "avatar_fern_calm",
                smallText = "❦ Study Mode"
            ),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.DARK_ACADEMIA
        ),
        AestheticTemplate(
            id = "emo_crimson_afterhours",
            title = "Crimson Rain Afterhours",
            folder = "Emo & Dark",
            description = "Moody crimson rainloop for late-night grunge playlists",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("emo", "grunge", "crimson", "rain", "night", "gif"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "† 𝐶𝑟𝑖𝑚𝑠𝑜𝑛 𝐴𝑓𝑡𝑒𝑟ℎ𝑜𝑢𝑟𝑠 †",
                "「 static fuzz & echoing chords 」",
                state = "𖤐 awake past 03:00 again 𖤐",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_goth_crimson_rain",
                largeText = "† Crimson Rain †",
                smallImage = "avatar_makima_pastel",
                smallText = "𖤐 Afterhours"
            ),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "lofi_midnight_vinyl",
            title = "Midnight Vinyl Spin",
            folder = "Lo-Fi & Night",
            description = "Warm needle crackle & rainy city window lo-fi loop",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("lofi", "vinyl", "music", "rain", "chill", "gif"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "☾ 𝑀𝑖𝑑𝑛𝑖𝑔ℎ𝑡 𝑉𝑖𝑛𝑦𝑙 ☽",
                "「 85 bpm crackle · city rain 」",
                state = "⋆ side B spinning slow ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_lofi_anime_bored",
                largeText = "☾ Lo-Fi Vinyl · Rainy Cafe ☽",
                smallImage = "avatar_lofi_girl",
                smallText = "♪ Side B"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.LOFI_NIGHT
        ),
        AestheticTemplate(
            id = "lofi_rain_station",
            title = "Last Train Over Sea",
            folder = "Lo-Fi & Night",
            description = "Nostalgic ocean railway silhouette & acoustic drift",
            iconCategory = TemplateIconCategory.TRAVEL,
            tags = listOf("lofi", "train", "nostalgia", "ghibli", "chill", "anime"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "☾ 𝐿𝑎𝑠𝑡 𝑇𝑟𝑎𝑖𝑛 · 𝑆𝑒𝑎 𝐿𝑖𝑛𝑒 ☽",
                "「 water mirrors & passing lamps 」",
                state = "⋆ no destination tonight ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_quiet_coffee",
                largeText = "☾ Ocean Railway ☽",
                smallImage = "avatar_totoro_cozy",
                smallText = "☾ Window Seat"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.LOFI_NIGHT
        ),
        AestheticTemplate(
            id = "lofi_golden_balcony",
            title = "Golden Hour Study Desk",
            folder = "Lo-Fi & Night",
            description = "Amber sunset breeze, notebook sketches & warm chillhop",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("lofi", "sunset", "golden hour", "study", "cozy", "gif"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "✦ 𝐺𝑜𝑙𝑑𝑒𝑛 𝐻𝑜𝑢𝑟 𝐷𝑒𝑠𝑘 ✦",
                "「 warm breeze & amber chords 」",
                state = "⋆ slow focus · iced tea ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_lofi_anime_yawn",
                largeText = "✦ Golden Sunset · Lo-Fi ✦",
                smallImage = "avatar_yachiyo_smile",
                smallText = "✦ Sunset Chill"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.LOFI_NIGHT
        ),
        AestheticTemplate(
            id = "meme_afk_braincell",
            title = "Last Braincell Buffering",
            folder = "Meme & Chaos",
            description = "Chaotic Bocchi panic GIF for 1% mental battery days",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("meme", "bocchi", "panic", "chaos", "funny", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "⚡ 𝐵𝑟𝑎𝑖𝑛𝑐𝑒𝑙𝑙.𝑒𝑥𝑒 ⚡",
                "「 buffering at 1% · send snacks 」",
                state = "⋆ socially rebooting... 99% ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_eboy_anime_smug",
                largeText = "⚡ Certified Panic Mode ⚡",
                smallImage = "avatar_bocchi_ryo",
                smallText = "⚡ 0 IQ Left"
            ),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "meme_gojo_vibe_check",
            title = "Unbothered Vibe Check",
            folder = "Meme & Chaos",
            description = "Dancing Gojo meme loop for peak carefree Discord status",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("meme", "gojo", "dance", "viral", "funny", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "✧ 𝑁𝑎ℎ, 𝐼'𝑑 𝑉𝑖𝑏𝑒 ✧",
                "「 zero stress · max aura 」",
                state = "⋆ dodging responsibilities 100% ✦",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_meme_gojo_dance",
                largeText = "✧ Vibe Check Passed ✧",
                smallImage = "avatar_gojo_void",
                smallText = "✧ Unbothered"
            ),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "meme_delulu_arc",
            title = "Main Character Delulu",
            folder = "Meme & Chaos",
            description = "Smug Anya stage GIF for unapologetic main-character lore",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("meme", "anya", "heh", "delulu", "viral", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "✦ 𝐻𝑒ℎ · 𝑃𝑙𝑜𝑡 𝐴𝑟𝑚𝑜𝑟 ✦",
                "「 delulu is the solulu ♡ 」",
                state = "⋆ peanut budget critically low ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_meme_anya_stage",
                largeText = "✦ Smug Energy · Peak ✦",
                smallImage = "gif_chibi_anya_heh",
                smallText = "✦ Heh."
            ),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.COQUETTE
        ),
        AestheticTemplate(
            id = "gaming_clutch_1v5",
            title = "1v5 Clutch Lock-In",
            folder = "Gaming & Esports",
            description = "Electric Killua lightning GIF for sweat-mode ranked clutches",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "clutch", "fps", "ranked", "esports", "gif"),
            activity = ActivityModel(
                ActivityType.COMPETING,
                "【 1𝑣5 · 𝐿𝑂𝐶𝐾𝐸𝐷 𝐼𝑁 】",
                "▸ overtime · comms silent ⚡",
                state = "✦ 144Hz tunnel vision · clutch or kick ✦",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_gaming_anime_duo",
                largeText = "【 Godspeed Clutch 】",
                smallImage = "avatar_gojo_void",
                smallText = "⚡ Overtime"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "gaming_aimlab_zen",
            title = "Warmup & Aim Routine",
            folder = "Gaming & Esports",
            description = "Clean competitive warmup session before ranked queue",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "aim", "fps", "warmup", "esports", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "【 𝐴𝑖𝑚 𝑊𝑎𝑟𝑚𝑢𝑝 · 100% 】",
                "▸ flicks & micro-tracking · no whiff",
                state = "⋆ queue opens in 10m ▸",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_gaming_anime_controller",
                largeText = "【 Ranked Warmup 】",
                smallImage = "avatar_killua_spark",
                smallText = "▸ Warmup"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "gaming_midnight_scrims",
            title = "Midnight Duo Scrims",
            folder = "Gaming & Esports",
            description = "Late-night duo queue grind with clean cyber-esports vibe",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "duo", "scrims", "night", "ranked", "gif"),
            activity = ActivityModel(
                ActivityType.COMPETING,
                "【 𝑀𝑖𝑑𝑛𝑖𝑔ℎ𝑡 𝑆𝑐𝑟𝑖𝑚𝑠 】",
                "▸ duo queue · win streak active",
                state = "⋆ one more win before sleep ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_gaming_cpk_coder",
                largeText = "【 Late-Night Lobby 】",
                smallImage = "avatar_david_cyber",
                smallText = "▸ Duo Queue"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "rhythm_osu_bpm220",
            title = "220 BPM Stream Map",
            folder = "Rhythm & Indie",
            description = "High-BPM rhythm grind with energetic live guitar loop",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("rhythm", "osu", "bpm", "guitar", "indie", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "『 220 𝐵𝑃𝑀 · 𝑆𝑆 𝑅𝑢𝑛 』",
                "▸ 99.4% acc · fingers flying ♪",
                state = "✦ chasing full combo · no choke ✦",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_rhythm_bocchi_guitar",
                largeText = "『 Live Rhythm Stream 』",
                smallImage = "avatar_bocchi_kita",
                smallText = "♪ 220 BPM"
            ),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.RETRO_PIXEL
        ),
        AestheticTemplate(
            id = "rhythm_arcade_token",
            title = "Neon Arcade Highscore",
            folder = "Rhythm & Indie",
            description = "Retro synthwave drift for arcade & indie night sessions",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("retro", "arcade", "synthwave", "indie", "neon", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "『 𝐼𝑁𝑆𝐸𝑅𝑇 𝐶𝑂𝐼𝑁 · 𝑃1 』",
                "▸ neon cabinet · stage 09 clear",
                state = "⋆ chasing top 1 leaderboard ✧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_cyber_neon_car",
                largeText = "『 Retro Arcade · 1998 』",
                smallImage = "avatar_zerotwo_pink",
                smallText = "▸ P1 Ready"
            ),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.RETRO_PIXEL
        ),
        AestheticTemplate(
            id = "gothic_eclipse_vow",
            title = "Blood Moon Eclipse",
            folder = "Dark Fantasy",
            description = "Ominous crimson villain-arc GIF with ornate gothic framing",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("gothic", "dark fantasy", "villain", "eclipse", "anime", "gif"),
            activity = ActivityModel(
                ActivityType.PLAYING,
                "꧁ 𝐸𝑐𝑙𝑖𝑝𝑠𝑒 𝑉𝑜𝑤 ꧂",
                "† beneath a scarlet crescent †",
                state = "⛧ villain arc · zero mercy ⛧",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_kitsune_shrine",
                largeText = "꧁ Crimson Dominion ꧂",
                smallImage = "avatar_makima_pastel",
                smallText = "⛧ Eclipse"
            ),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.ROYAL_ORNATE
        ),
        AestheticTemplate(
            id = "gothic_obsidian_throne",
            title = "Obsidian Kakugan",
            folder = "Dark Fantasy",
            description = "Dark Tokyo Ghoul intensity for midnight phantom energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("gothic", "kaneki", "dark fantasy", "villain", "gif"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "† 𝑂𝑏𝑠𝑖𝑑𝑖𝑎𝑛 𝑇ℎ𝑟𝑜𝑛𝑒 †",
                "「 counting down from 1000 」",
                state = "𖤐 shadow realm · untouchable 𖤐",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_goth_kaneki_kakugan",
                largeText = "† Midnight Kakugan †",
                smallImage = "avatar_kaneki_mask",
                smallText = "† Phantom"
            ),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "eboy_chrome_heart",
            title = "Chrome Heart Y2K",
            folder = "E-Boy / Y2K",
            description = "Bold Y2K pop-art GIF with cyber-angel chrome typography",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("y2k", "eboy", "egirl", "chrome", "aesthetic", "gif"),
            activity = ActivityModel(
                ActivityType.LISTENING,
                "✧ 𝐶ℎ𝑟𝑜𝑚𝑒 𝐻𝑒𝑎𝑟𝑡 · 𝑌2𝐾 ✧",
                "「 hyperpop · silver chains ⋆ 」",
                state = "♡ too wired to sleep ♡",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_eboy_anime_wink",
                largeText = "✧ Y2K Chrome Pop ✧",
                smallImage = "avatar_kaguya_catphones",
                smallText = "✧ Wired"
            ),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "egirl_starlight_y2k",
            title = "Starlight Idol Eyes",
            folder = "E-Boy / Y2K",
            description = "Sparkling idol-eye GIF with coquette ribbons & Y2K shimmer",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("egirl", "y2k", "coquette", "idol", "oshi no ko", "gif"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "୨୧ 𝑆𝑡𝑎𝑟𝑙𝑖𝑔ℎ𝑡 𝐿𝑖𝑒𝑠 ୨୧",
                "「 sparkling eyes · spotlight on ♡ 」",
                state = "✧ 100% pure idol aura ⋆",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "gif_eboy_anime_pout",
                largeText = "୨୧ Starlight Spotlight ୨୧",
                smallImage = "avatar_oshi_ruby",
                smallText = "♡ Spotlight"
            ),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.COQUETTE
        ),
        AestheticTemplate(
            id = "anime_moonlit_encore",
            title = "Tsukuyomi Trio Encore",
            folder = "Cosmic Kaguya",
            description = "Electric stage trio GIF celebrating live anime concert nights",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("anime", "kaguya", "concert", "stage", "idol", "gif"),
            activity = ActivityModel(
                ActivityType.WATCHING,
                "✦ 𝑇𝑠𝑢𝑘𝑢𝑦𝑜𝑚𝑖 · 𝐸𝑛𝑐𝑜𝑟𝑒 ✦",
                "「 glowsticks high · final chorus ♪ 」",
                state = "✧ moonlight stage · live now ⋆",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "anime_starlight_girl",
                largeText = "✦ Tsukuyomi Live Stage ✦",
                smallImage = "avatar_oshi_ai_wink",
                smallText = "♪ Encore"
            ),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        )
        ,
        // =========================================================================
        // 13. FINE ART & PAINTING (6 curated museum & gallery presets)
        // =========================================================================
        AestheticTemplate(
            id = "art_starry_night_gallery",
            title = "✦ Starry Night Nocturne",
            folder = "Fine Art",
            description = "Vincent van Gogh's 1889 swirling indigo night sky over Saint-Remy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("art", "painting", "van gogh", "starry night", "museum", "gallery", "oil"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "✦ The Starry Night (1889)",
                details = "Saint-Remy midnight brushstrokes",
                state = "Oil on canvas · Quiet gallery",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "art_starry_night",
                largeText = "Vincent van Gogh · 1889",
                smallImage = "small_moon_night",
                smallText = "Midnight Gallery"
            ),
            aestheticCategory = AestheticCategory.FINE_ART_PAINTING,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "The Starry Night - Vincent van Gogh (Public Domain)"
        ),
        AestheticTemplate(
            id = "art_great_wave_ukiyoe",
            title = "☾ The Great Wave off Kanagawa",
            folder = "Fine Art",
            description = "Katsushika Hokusai's iconic Edo woodblock print of crashing indigo waves",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("art", "painting", "hokusai", "wave", "ukiyo-e", "japanese art", "woodblock"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "☾ Kanagawa · Ukiyo-e",
                details = "Thirty-Six Views of Mount Fuji",
                state = "Indigo woodblock · Timeless tide",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "art_great_wave",
                largeText = "Katsushika Hokusai · The Met CC0",
                smallImage = "small_palette",
                smallText = "Woodblock Print"
            ),
            aestheticCategory = AestheticCategory.FINE_ART_PAINTING,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Under the Wave off Kanagawa - Katsushika Hokusai (The Met, CC0)"
        ),
        AestheticTemplate(
            id = "art_monet_water_lilies",
            title = "❀ Monet's Giverny Pond",
            folder = "Fine Art",
            description = "Claude Monet's tranquil impressionist water lilies floating at dusk",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("art", "painting", "monet", "impressionism", "water lilies", "garden", "soft"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "❀ Water Lilies · Giverny",
                details = "Soft reflections on still water",
                state = "Impressionist calm · Oil study",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "art_impressionist_garden",
                largeText = "Claude Monet · Cleveland Museum CC0",
                smallImage = "small_palette",
                smallText = "Impressionism"
            ),
            aestheticCategory = AestheticCategory.FINE_ART_PAINTING,
            decorationStyle = AestheticDecorationStyle.SOFT,
            artworkAttribution = "Water Lilies (Agapanthus) - Claude Monet (Cleveland Museum of Art, CC0)"
        ),
        AestheticTemplate(
            id = "art_van_gogh_cypresses",
            title = "☀ Golden Wheat & Cypresses",
            folder = "Fine Art",
            description = "Sunlit Provence wind and rolling clouds by Vincent van Gogh",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("art", "painting", "van gogh", "cypresses", "landscape", "provence", "summer"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "☀ Provence Canvas",
                details = "Golden wheat fields & tall cypresses",
                state = "Warm ochre light · Museum archive",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "art_wheat_cypresses",
                largeText = "Wheat Field with Cypresses · The Met CC0",
                smallImage = "small_palette",
                smallText = "Post-Impressionism"
            ),
            aestheticCategory = AestheticCategory.FINE_ART_PAINTING,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Wheat Field with Cypresses - Vincent van Gogh (The Met, CC0)"
        ),
        AestheticTemplate(
            id = "art_moonlight_seascape",
            title = "✧ Nocturne by the Sea",
            folder = "Fine Art",
            description = "Atmospheric 19th-century oil seascape under silver storm clouds",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("art", "painting", "seascape", "nocturne", "ocean", "oil painting", "moody"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "✧ Silver Coast Nocturne",
                details = "Drifting clouds above quiet waves",
                state = "19th-century oil gallery",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "art_moonlight_sea",
                largeText = "Point Judith · Cleveland Museum CC0",
                smallImage = "small_moon_night",
                smallText = "Nocturne"
            ),
            aestheticCategory = AestheticCategory.FINE_ART_PAINTING,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Point Judith, Rhode Island - Martin Johnson Heade (Cleveland Museum of Art, CC0)"
        ),
        AestheticTemplate(
            id = "art_studio_oil_easel",
            title = "❖ Late-Night Paint Studio",
            folder = "Fine Art",
            description = "Fresh pigments, worn brushes, and quiet sketching hours at the easel",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("art", "painting", "sketching", "studio", "oil paint", "brushes", "creative"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "❖ Atelier · Oil & Canvas",
                details = "Mixing pigments · Color study",
                state = "Hands stained with ultramarine",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "art_oil_palette",
                largeText = "Studio Easel & Pigments",
                smallImage = "small_coffee_cup",
                smallText = "Studio Break"
            ),
            aestheticCategory = AestheticCategory.FINE_ART_PAINTING,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Artist studio pigments photography"
        ),

        // =========================================================================
        // 14. CINEMA & FILM (6 curated movie & analog photography presets)
        // =========================================================================
        AestheticTemplate(
            id = "film_midnight_screening",
            title = "▶ Midnight Theater Screening",
            folder = "Cinema",
            description = "Velvet theater rows, dimmed lights, and an uninterrupted director's cut",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("film", "cinema", "movie", "theater", "screening", "watching", "director cut"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "▶ Midnight Screening",
                details = "Director's Cut · Lights dimmed",
                state = "Row G · Phones on silent",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "film_movie_theater",
                largeText = "Classic Cinema Hall",
                smallImage = "small_film_reel",
                smallText = "35mm Feature"
            ),
            aestheticCategory = AestheticCategory.CINEMA_FILM,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Classic cinema theater photography"
        ),
        AestheticTemplate(
            id = "film_35mm_projector_booth",
            title = "◎ 35mm Projection Booth",
            folder = "Cinema",
            description = "Warm projector hum and classic 24fps celluloid cinema nostalgia",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("film", "cinema", "projector", "35mm", "vintage", "celluloid", "classic"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "◎ 24fps Celluloid",
                details = "Classic film archive · Reel II",
                state = "Warm grain & silver screen",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "film_cinema_projector",
                largeText = "Vintage 35mm Movie Projector",
                smallImage = "small_film_reel",
                smallText = "Reel 2/4"
            ),
            aestheticCategory = AestheticCategory.CINEMA_FILM,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "1920s 35mm cinema projector (Wikimedia Commons, CC BY-SA 4.0)"
        ),
        AestheticTemplate(
            id = "film_neon_marquee_show",
            title = "✦ Retro Marquee Double Feature",
            folder = "Cinema",
            description = "Glowing small-town neon theater marquee for a Friday night double feature",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("film", "cinema", "marquee", "neon", "double feature", "movie night"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "✦ Late Double Feature",
                details = "Neon marquee · Classic noir night",
                state = "Intermission · Fresh popcorn",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "film_neon_marquee",
                largeText = "Retro Theater Marquee",
                smallImage = "small_coffee_cup",
                smallText = "Late Show"
            ),
            aestheticCategory = AestheticCategory.CINEMA_FILM,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Retro theater marquee photography"
        ),
        AestheticTemplate(
            id = "film_indie_camera_set",
            title = "⌖ Indie Film Production",
            folder = "Cinema",
            description = "Multi-lens vintage movie camera framing scenes and color-grading cuts",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("film", "cinema", "camera", "filmmaking", "editing", "indie", "director"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "⌖ On Set · Take 4",
                details = "Framing 16mm & color grading",
                state = "Quiet on set · Rolling",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "film_clapperboard",
                largeText = "Vintage Multi-Lens Movie Camera",
                smallImage = "small_headphones",
                smallText = "Sound Check"
            ),
            aestheticCategory = AestheticCategory.CINEMA_FILM,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Vintage movie camera photography"
        ),
        AestheticTemplate(
            id = "film_analog_lens_darkroom",
            title = "☾ 35mm Analog Stills",
            folder = "Cinema",
            description = "Manual prime lenses, ISO 400 film rolls, and slow nocturnal photography",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("film", "analog", "35mm", "photography", "camera", "lens", "darkroom"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "☾ Analog · ISO 400",
                details = "Sorting 35mm negatives & lenses",
                state = "Manual focus · Warm grain",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "film_35mm_reel",
                largeText = "Vintage 35mm Lenses & Film",
                smallImage = "small_moon_night",
                smallText = "Night Roll"
            ),
            aestheticCategory = AestheticCategory.CINEMA_FILM,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Vintage 35mm lenses photography"
        ),
        AestheticTemplate(
            id = "film_weekend_trilogy",
            title = "✧ Cozy Trilogy Marathon",
            folder = "Cinema",
            description = "Blanket, headphones, and three back-to-back films all Sunday evening",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("film", "movie", "marathon", "trilogy", "weekend", "cozy", "watching"),
            activity = ActivityModel(
                type = ActivityType.WATCHING,
                name = "✧ Sunday Film Marathon",
                details = "Part II of III · No spoilers",
                state = "Headphones on · Do not disturb",
                timeMode = TimeMode.COUNTDOWN_DURATION,
                durationSec = 7200L,
                largeImage = "film_movie_theater",
                largeText = "Trilogy Watchlist",
                smallImage = "small_headphones",
                smallText = "Surround Audio"
            ),
            aestheticCategory = AestheticCategory.CINEMA_FILM,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Classic cinema theater photography"
        ),

        // =========================================================================
        // 15. BOOKS & LITERATURE (6 curated reading, library & writing presets)
        // =========================================================================
        AestheticTemplate(
            id = "book_historic_library_hall",
            title = "✦ Quiet Archives · Library",
            folder = "Books",
            description = "Floor-to-ceiling wooden shelves and hours of focused reading in silence",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("books", "reading", "library", "study", "dark academia", "literature", "quiet"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "✦ Quiet Library Hall",
                details = "Deep reading · Annotated edition",
                state = "Pages turning · Offline mode",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "book_classic_library",
                largeText = "Historic Wooden Library",
                smallImage = "small_open_book",
                smallText = "Reading"
            ),
            aestheticCategory = AestheticCategory.BOOKS_LITERATURE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Historic library hall (Wikimedia Commons, CC BY-SA 4.0)"
        ),
        AestheticTemplate(
            id = "book_midnight_one_more_chapter",
            title = "☾ One More Chapter · 2 AM",
            folder = "Books",
            description = "Warm reading lamp glowing in the dark while promising just one last chapter",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("books", "reading", "novel", "midnight", "chapter", "lamp", "cozy"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "☾ Midnight Chapter",
                details = "Just one more chapter before sleep",
                state = "Warm lamplight · Page 248",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "book_open_reading",
                largeText = "Illuminated Open Book",
                smallImage = "small_moon_night",
                smallText = "Late Reader"
            ),
            aestheticCategory = AestheticCategory.BOOKS_LITERATURE,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Illuminated open book photography"
        ),
        AestheticTemplate(
            id = "book_cafe_latte_novel",
            title = "☕ Cafe & Paperback Afternoon",
            folder = "Books",
            description = "Corner cafe table, warm latte, and getting lost inside a paperback",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("books", "reading", "coffee", "cafe", "paperback", "cozy", "afternoon"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "☕ Corner Cafe Reading",
                details = "Hot latte & dog-eared paperback",
                state = "Slow afternoon · No rush",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "book_coffee_study",
                largeText = "Cafe Reading Session",
                smallImage = "small_coffee_cup",
                smallText = "Warm Latte"
            ),
            aestheticCategory = AestheticCategory.BOOKS_LITERATURE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Cafe reading photography"
        ),
        AestheticTemplate(
            id = "book_typewriter_manuscript",
            title = "❖ Drafting on Typewriter",
            folder = "Books",
            description = "Crisp monochrome typewriter keys clicking through a late-night manuscript",
            iconCategory = TemplateIconCategory.WORKING,
            tags = listOf("books", "writing", "typewriter", "author", "manuscript", "novel", "poetry"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "❖ Manuscript · Draft II",
                details = "Writing Chapter VII · Word by word",
                state = "Mechanical keys · Quiet desk",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "book_vintage_typewriter",
                largeText = "Vintage Mechanical Typewriter",
                smallImage = "small_open_book",
                smallText = "Writing"
            ),
            aestheticCategory = AestheticCategory.BOOKS_LITERATURE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Vintage typewriter keys photography"
        ),
        AestheticTemplate(
            id = "book_secondhand_bookshop",
            title = "✧ Secondhand Bookshop Hunt",
            folder = "Books",
            description = "Browsing crammed wooden shelves for forgotten essays and vintage paperbacks",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("books", "bookshop", "bookstore", "literature", "vintage", "shelves"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "✧ Indie Bookshop",
                details = "Hunting rare paperbacks & essays",
                state = "Smell of old ink & cedar",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "book_cozy_bookshop",
                largeText = "Independent Bookshop Shelves",
                smallImage = "small_coffee_cup",
                smallText = "Browsing"
            ),
            aestheticCategory = AestheticCategory.BOOKS_LITERATURE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Independent bookshop shelves photography"
        ),
        AestheticTemplate(
            id = "book_literature_pomodoro",
            title = "◎ Deep Study · 45m Focus",
            folder = "Books",
            description = "Structured reading timer for research papers, classics, and exam notes",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("books", "study", "pomodoro", "focus", "research", "library", "reading"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "◎ Deep Study Session",
                details = "Reading notes & margin highlights",
                state = "Focus timer running · Silent",
                timeMode = TimeMode.COUNTDOWN_DURATION,
                durationSec = 2700L,
                largeImage = "book_classic_library",
                largeText = "Quiet Study Archive",
                smallImage = "small_coffee_cup",
                smallText = "45m Focus"
            ),
            aestheticCategory = AestheticCategory.BOOKS_LITERATURE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Historic library hall (Wikimedia Commons, CC BY-SA 4.0)"
        ),

        // =========================================================================
        // 16. GAMING & TABLETOP (6 non-anime hardware, arcade, chess & RPG presets)
        // =========================================================================
        AestheticTemplate(
            id = "game_console_story_mode",
            title = "▶ Console Story Mode",
            folder = "Gaming",
            description = "Classic DualShock controller in hand for an immersive single-player campaign",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("game", "gaming", "console", "playstation", "controller", "story mode", "campaign"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "▶ Campaign · Hard Mode",
                details = "Exploring side quests & boss fights",
                state = "Controller plugged in · No spoilers",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "game_controller",
                largeText = "Console Gaming Session",
                smallImage = "small_headphones",
                smallText = "Voice Chat"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING,
            artworkAttribution = "PlayStation controller photography"
        ),
        AestheticTemplate(
            id = "game_neon_arcade_highscore",
            title = "⚡ Neon Arcade · High Score",
            folder = "Gaming",
            description = "Glowing retro arcade cabinets and chasing #1 on the local leaderboard",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("game", "gaming", "arcade", "retro", "neon", "high score", "joystick"),
            activity = ActivityModel(
                type = ActivityType.COMPETING,
                name = "⚡ Insert Coin · Arcade",
                details = "Chasing #1 on the cabinet board",
                state = "1 credit left · Combo x48",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "game_retro_arcade",
                largeText = "Neon Retro Arcade Cabinets",
                smallImage = "small_controller",
                smallText = "Player 1"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Retro arcade cabinets (Wikimedia Commons, CC BY-SA 4.0)"
        ),
        AestheticTemplate(
            id = "game_custom_keeb_ranked",
            title = "⌖ Custom Keeb · Ranked Queue",
            folder = "Gaming",
            description = "Tactile mechanical keyboard switches locked in for late-night ranked matches",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("game", "gaming", "keyboard", "mechanical", "ranked", "esports", "pc"),
            activity = ActivityModel(
                type = ActivityType.COMPETING,
                name = "⌖ Ranked Matchmaking",
                details = "In Queue · Comms locked in",
                state = "Duo Queue · Road to Top 1%",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "game_mech_keyboard",
                largeText = "Custom Mechanical Keyboard",
                smallImage = "small_headphones",
                smallText = "In Comms",
                partyCur = 2,
                partyMax = 5
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING,
            artworkAttribution = "Custom mechanical keyboard photography"
        ),
        AestheticTemplate(
            id = "game_grandmaster_chess",
            title = "♛ Chess · Rapid 10+0",
            folder = "Gaming",
            description = "Classic wooden chess pieces and tactical endgame calculation",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("game", "chess", "board game", "strategy", "rapid", "tactics", "tabletop"),
            activity = ActivityModel(
                type = ActivityType.COMPETING,
                name = "♛ Rapid Chess · 10+0",
                details = "Sicilian Defense · Endgame study",
                state = "Thinking 4 moves ahead",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "game_chess_board",
                largeText = "Wooden Chess Match",
                smallImage = "small_chess_knight",
                smallText = "White to Move"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Wooden chess board (Wikimedia Commons, CC BY-SA 4.0)"
        ),
        AestheticTemplate(
            id = "game_retro_handheld_club",
            title = "◈ 8-Bit Handheld Nostalgia",
            folder = "Gaming",
            description = "Classic pocket cartridges, chiptune soundtracks, and retro pixel adventures",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("game", "gaming", "retro", "gameboy", "handheld", "nintendo", "pixel", "8-bit"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "◈ Pocket Cartridge",
                details = "8-bit adventure · Fresh batteries",
                state = "Save slot #1 · Retro night",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "game_retro_handheld",
                largeText = "Classic Retro Handheld Collection",
                smallImage = "small_controller",
                smallText = "Retro Mode"
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Retro handheld consoles (Wikimedia Commons, CC0)"
        ),
        AestheticTemplate(
            id = "game_tabletop_d20_rpg",
            title = "⚔ Tabletop RPG · Roll D20",
            folder = "Gaming",
            description = "Character sheets, polyhedral dice, and a Friday night tabletop campaign",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("game", "rpg", "dnd", "d20", "tabletop", "dice", "fantasy", "campaign"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "⚔ Roll for Initiative",
                details = "Campaign Session XII · Tavern quest",
                state = "Praying for a Natural 20",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "game_rpg_dice",
                largeText = "D20 Polyhedral Tabletop Die",
                smallImage = "small_chess_knight",
                smallText = "Party of 4",
                partyCur = 4,
                partyMax = 4
            ),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Polyhedral D20 die photography"
        ),

        // =========================================================================
        // 17. MUSIC & AUDIO (6 non-anime vinyl, guitar, piano, synth & live presets)
        // =========================================================================
        AestheticTemplate(
            id = "music_vinyl_midnight_spin",
            title = "♪ Midnight Vinyl · 33 RPM",
            folder = "Music",
            description = "Warm analog vinyl crackle spinning late into the evening on a wooden deck",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "vinyl", "turntable", "record", "analog", "jazz", "lofi", "listening"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "♪ Midnight Vinyl · Side A",
                details = "33⅓ RPM · Warm analog crackle",
                state = "Full album · No skips",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "music_vinyl_turntable",
                largeText = "Wooden Turntable & Vinyl LP",
                smallImage = "small_vinyl",
                smallText = "Now Spinning"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Vinyl turntable photography"
        ),
        AestheticTemplate(
            id = "music_electric_guitar_riff",
            title = "⚡ Late-Night Guitar Riffs",
            folder = "Music",
            description = "Monochrome live electric guitar energy, overdrive pedals, and amp practice",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "guitar", "rock", "indie", "band", "live", "riff", "practice"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "⚡ Overdrive & Reverb",
                details = "Writing riffs · Tube amp warmed up",
                state = "Drop D tuning · Volume at 8",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "music_electric_guitar",
                largeText = "Live Electric Guitar",
                smallImage = "small_guitar",
                smallText = "6-String"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Live electric guitar photography"
        ),
        AestheticTemplate(
            id = "music_grand_piano_nocturne",
            title = "♫ Grand Piano Nocturnes",
            folder = "Music",
            description = "Quiet evening Chopin and Debussy sessions across ivory and ebony keys",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "piano", "classical", "chopin", "debussy", "nocturne", "keys"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "♫ Nocturnes in E-Flat",
                details = "Solo grand piano · Soft pedal",
                state = "Classical evening · Unhurried",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "music_grand_piano",
                largeText = "Steinway Grand Piano Keys",
                smallImage = "small_piano",
                smallText = "88 Keys"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Steinway grand piano photography"
        ),
        AestheticTemplate(
            id = "music_modular_synth_lab",
            title = "⌬ Analog Synth Studio",
            folder = "Music",
            description = "Patch cables, warm oscillators, and late-night beat production sessions",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "synth", "synthesizer", "electronic", "producer", "beats", "studio"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "⌬ Modular Synth Lab",
                details = "118 BPM · Patching analog basslines",
                state = "Mastering mix · Studio monitors",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "music_analog_synth",
                largeText = "Live Modular Synthesizer Setup",
                smallImage = "small_headphones",
                smallText = "Mixing"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Modular synthesizer stage photography"
        ),
        AestheticTemplate(
            id = "music_walkman_cassette_tape",
            title = "✧ Cassette Mixtape · Side B",
            folder = "Music",
            description = "Vintage portable cassette player with a hand-labeled 90s road-trip mixtape",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "cassette", "walkman", "retro", "mixtape", "90s", "analog"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "✧ Side B · Mixtape '98",
                details = "Auto-reverse · Lo-fi tape hiss",
                state = "Rewinding favorite track",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "music_cassette_tape",
                largeText = "Vintage Portable Cassette Player",
                smallImage = "small_cassette",
                smallText = "Tape Deck"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Vintage cassette player photography"
        ),
        AestheticTemplate(
            id = "music_live_stage_encore",
            title = "✦ Live Concert · Encore",
            folder = "Music",
            description = "Golden stage lights, acoustic guitars, and singing along during the encore",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("music", "concert", "live", "stage", "festival", "indie", "encore"),
            activity = ActivityModel(
                type = ActivityType.LISTENING,
                name = "✦ Live Session · Encore",
                details = "Golden stage lights · Acoustic set",
                state = "Singing the last chorus",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "music_concert_stage",
                largeText = "Live Concert Stage Lights",
                smallImage = "small_guitar",
                smallText = "Live Set"
            ),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Live concert stage photography"
        )
    )

    fun filter(
        query: String = "",
        category: AestheticCategory? = null,
        favoritesOnly: Boolean = false,
        animatedOnly: Boolean = false,
        favoriteIds: Set<String> = emptySet(),
        manifest: ArtworkManifest? = null,
        animatedIndex: AnimatedArtworkIndex? = null
    ): List<AestheticTemplate> {
        val q = query.trim().lowercase(Locale.ROOT)
        val index = animatedIndex ?: ArtworkManifestCatalog.buildAnimatedIndex(manifest)
        return all.filter { tpl ->
            if (category != null && tpl.aestheticCategory != category) return@filter false
            if (favoritesOnly && tpl.id !in favoriteIds) return@filter false
            val manifestGif = if (animatedOnly || q.isNotEmpty()) index.resolve(tpl) else null
            if (animatedOnly && !tpl.hasAnimatedPreview && manifestGif == null) return@filter false
            if (q.isEmpty()) return@filter true
            tpl.searchBlob.contains(q) ||
                (manifestGif != null && (manifestGif.id.lowercase(Locale.ROOT).contains(q) || manifestGif.originalFilename.lowercase(Locale.ROOT).contains(q)))
        }
    }
}
