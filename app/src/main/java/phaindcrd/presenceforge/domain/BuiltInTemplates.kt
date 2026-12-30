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
     * zero per-keystroke String allocations across the curated preset catalog.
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
    const val CATALOG_VERSION: Int = 11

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
        AestheticTemplate(
            id = "gaming_tournament",
            title = "♛ Tournament Cup (大会モード)",
            folder = "Gaming",
            description = "Playful Gojo victory-dance anime GIF for bracket & weekend cup matches",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "competing", "esports", "tournament"),
            activity = ActivityModel(ActivityType.COMPETING, "♛ 𝑾𝒆𝒆𝒌𝒆𝒏𝒅 𝑪𝒖𝒑 · 𝑩𝑶3 ♛", "✦ bracket round · warming up the diff", state = "「優勝狙い」 · locked in", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "game_esports_desk", largeText = "♛ Weekend Cup · Victory Dance ♛",
                smallImage = "small_controller",
                smallText = "♛ Best of 3"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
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
                smallImage = "avatar_david_cyber",
                smallText = "⌁ David · Sandevistan"
            ),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Cyberpunk Edgerunners fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "game_gameboy_pocket_nights",
            title = "▸ Purple Handheld Run",
            folder = "Retro Gaming",
            description = "Classic translucent purple handheld cartridge nostalgia",
            iconCategory = TemplateIconCategory.GAMING,
            tags = listOf("gaming", "retro", "handheld", "gameboy", "pixel", "nostalgia", "indie"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "▸ 8-Bit Pocket Quest",
                details = "Translucent purple handheld · No saves",
                state = "Chiptune soundtrack · Retro run",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "game_retro_cartridge",
                largeText = "Classic Purple Game Boy Color",
                smallImage = "small_headphones",
                smallText = "Chiptune Audio"
            ),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.RETRO_PIXEL,
            artworkAttribution = "Classic Handheld Gaming Photography (Flickr Public)"
        ),
        AestheticTemplate(
            id = "villain_crimson_throne",
            title = "† Villain Era · Kakugan (覚醒)",
            folder = "Dark Fantasy",
            description = "Iconic red-eye anime mask GIF for poised dark-strategist presence",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("villain", "dark fantasy", "gothic", "quote", "chess"),
            activity = ActivityModel(ActivityType.PLAYING, "† 𝑻𝒉𝒆 𝑸𝒖𝒊𝒆𝒕 𝑴𝒐𝒏𝒂𝒓𝒄𝒉 †", "𖤐 three moves ahead while they sleep", state = "༒ unbothered · 「支配」 ༒", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_goth_kaneki_kakugan", largeText = "† Villain Era · Crimson Eye †",
                smallImage = "avatar_kaneki_mask",
                smallText = "† Kaneki · Ghoul"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "y2k_chrome_heart",
            title = "୨୧ Chrome Heart Y2K (クローム)",
            folder = "Y2K",
            description = "Sparkling Y2K idol wink GIF with glossy cyber-pop energy",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("y2k", "egirl", "eboy", "chrome", "aesthetic"),
            activity = ActivityModel(ActivityType.PLAYING, "୨୧ 𝒄𝒉𝒓𝒐𝒎𝒆 𝒉𝒆𝒂𝒓𝒕 ⋆", "✦ static gloss, silver rings & starry wink ♡", state = "「2000s online」 · don't blink", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_eboy_oshi_ai_wink", largeText = "୨୧ Chrome Heart · Idol Wink ୨୧",
                smallImage = "avatar_oshi_ai_eyes",
                smallText = "★ Starlight Idol"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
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
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.ANIME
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
            id = "grunge_tape_deck",
            title = "🥀 Cassette Grunge (雨の薔薇)",
            folder = "Emo & Grunge",
            description = "Iconic crimson rose in rain puddle anime GIF with analog grunge mood",
            iconCategory = TemplateIconCategory.MUSIC,
            tags = listOf("grunge", "cassette", "alt", "music", "rock"),
            activity = ActivityModel(ActivityType.LISTENING, "🥀 𝒔𝒊𝒅𝒆 𝒃 // 𝒘𝒐𝒓𝒏 𝒕𝒂𝒑𝒆", "⌁ overdriven chords & rain hitting concrete", state = "do not rewind · 「余韻」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_goth_bebop_rose_rain", largeText = "🥀 Cassette Grunge · Rain Rose 🥀", smallImage = "small_cassette", smallText = "Analog Side B"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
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
                smallImage = "gif_gaming_killua_spark",
                smallText = "⚡ Unbothered Spark"
            ),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "chill_tea",
            title = "Midnight Tea",
            folder = "AFK / Break",
            description = "Late-night warm tea & calm relaxation",
            iconCategory = TemplateIconCategory.BREAK,
            tags = listOf("chill", "lifestyle", "tea", "cozy"),
            activity = ActivityModel(ActivityType.PLAYING, "Midnight Tea", "Steeping oolong & unwinding", state = "Slow evening", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "book_rainy_reading", largeText = "❀ Midnight Tea · Oolong ❀",
                smallImage = "small_coffee_cup",
                smallText = "❀ Slow Evening"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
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
                smallImage = "small_camera_lens",
                smallText = "35mm Feature"
            ),
            aestheticCategory = AestheticCategory.CINEMA_FILM,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            artworkAttribution = "Retro theater marquee photography"
        ),
        AestheticTemplate(
            id = "book_antique_leather_folio",
            title = "❦ Antique Leather Folios",
            folder = "Books",
            description = "Gold-leaf spines, vintage film, and dusty dark academia archives",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("books", "reading", "antique", "dark academia", "literature", "archive"),
            activity = ActivityModel(
                type = ActivityType.PLAYING,
                name = "❦ Archival Reading",
                details = "Gold-tooled spines & annotated margins",
                state = "Chapter IV · Quiet study",
                timeMode = TimeMode.COUNT_UP_NOW,
                largeImage = "book_antique_stack",
                largeText = "Antique Leather Books & Vintage Camera",
                smallImage = "small_fountain_pen",
                smallText = "Marginalia"
            ),
            aestheticCategory = AestheticCategory.BOOKS_LITERATURE,
            decorationStyle = AestheticDecorationStyle.DARK_ACADEMIA,
            artworkAttribution = "Antique Leather Books Photography (Flickr Public)"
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
                smallImage = "avatar_bocchi_kita",
                smallText = "★ Kessoku Band"
            ),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.CYBER,
            artworkAttribution = "Bocchi the Rock! fan GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "cyberpunk",
            title = "⚡ Cyberpunk Signal 2099 (電脳)",
            folder = "Aesthetic",
            description = "Neon cyberpunk speedster GIF cruising under electric magenta skies",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("cyberpunk", "neon", "cybercore", "glitch"),
            activity = ActivityModel(ActivityType.PLAYING, "⚡ 𝑵𝑬𝑶𝑵 // 2099 ⚡", "⌁ Sector 07 · rain protocol & chrome dreams", state = "「信号ロック」 · locked in", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_cyber_neon_car", largeText = "⚡ NEON // 2099 · Synth Drive ⚡",
                smallImage = "avatar_lucy_moon",
                smallText = "☾ Lucy · Night City"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "anime_manga_panel",
            title = "🦋 Manga Reader · Midnight Pages",
            folder = "Anime & Manga",
            description = "Crisp Shinobu anime portrait for turning late-night manga chapters",
            iconCategory = TemplateIconCategory.STUDYING,
            tags = listOf("manga", "anime", "reading", "japanese", "panels"),
            activity = ActivityModel(ActivityType.WATCHING, "🦋 漫画 · 𝑳𝒂𝒕𝒆 𝑪𝒉𝒂𝒑𝒕𝒆𝒓𝒔 🦋", "✧ turning black-and-white pages past 1 AM", state = "「ネタバレ禁止」 · no spoilers", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_shinobu_butterfly", largeText = "🦋 漫画 · Late Chapters (蝶) 🦋",
                smallImage = "avatar_shinobu_grace",
                smallText = "🦋 Butterfly Estate"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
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
                smallImage = "avatar_aki_kon",
                smallText = "† Aki · Kon"
            ),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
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
                smallImage = "avatar_zerotwo_pink",
                smallText = "♡ Zero Two"
            ),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.COQUETTE
        ),
        AestheticTemplate(
            id = "sadcore_empty_station",
            title = "☾ Last Train 02:14 (終電)",
            folder = "Emo & Grunge",
            description = "Midnight blue neon skyline window GIF with quiet sadcore quotes",
            iconCategory = TemplateIconCategory.WATCHING,
            tags = listOf("sadcore", "emo", "night", "train", "quote"),
            activity = ActivityModel(ActivityType.WATCHING, "☾ 𝒑𝒍𝒂𝒕𝒇𝒐𝒓𝒎 04 · 02:14 ☾", "✧ watching blue city lights blur past the glass", state = "slow replies tonight ⋆", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_lofi_midnight_window", largeText = "☾ Last Train 02:14 · Blue City ☾",
                smallImage = "avatar_fern_calm",
                smallText = "☾ Quiet Night"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.MINIMAL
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
                smallImage = "avatar_yachiyo_moon",
                smallText = "☾ Moonlit Wish"
            ),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            artworkAttribution = "Curated anime GIF (PresenceForge-assets)"
        ),
        AestheticTemplate(
            id = "minimal",
            title = "Minimal Clean",
            folder = "Aesthetic",
            description = "Ultra-minimal lowercase presence",
            iconCategory = TemplateIconCategory.AESTHETIC,
            tags = listOf("minimal", "clean", "monochrome"),
            activity = ActivityModel(ActivityType.PLAYING, "online.", "quietly here", state = "quiet", largeImage = "anime_shinkai_clouds", largeText = "✧ Minimal Clean · Quiet Sky ✧",
                smallImage = "avatar_frieren_soft",
                smallText = "Quiet Horizon"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "meme_touch_grass",
            title = "🌿 Touching Grass (草を食べる)",
            folder = "Meme & Culture",
            description = "Iconic Bocchi-the-Rock Ryo eating weeds GIF for peak internet humor",
            iconCategory = TemplateIconCategory.TRAVEL,
            tags = listOf("meme", "internet", "afk", "funny", "grass"),
            activity = ActivityModel(ActivityType.PLAYING, "🌿 𝑶𝒖𝒕𝒔𝒊𝒅𝒆.𝒆𝒙𝒆 🌿", "✦ broke & touching grass in 4K HDR", state = "sun too bright · 「草」", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "gif_meme_ryo_weeds", largeText = "🌿 Touching Grass · Ryo Meme 🌿",
                smallImage = "avatar_bocchi_ryo",
                smallText = "🌿 Ryo · Certified"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "travel",
            title = "On The Road",
            folder = "AFK / Break",
            description = "Traveling away from desk status",
            iconCategory = TemplateIconCategory.TRAVEL,
            tags = listOf("travel", "trip", "window"),
            activity = ActivityModel(ActivityType.PLAYING, "Exploring", "Window seat views", state = "Away from desk", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "anime_ghibli_train", largeText = "✧ On The Road · Window Seat ✧",
                smallImage = "avatar_totoro_cozy",
                smallText = "Cozy Journey"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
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
