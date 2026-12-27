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
    SEASONAL_EXPERIMENTAL(R.string.cat_seasonal_experimental)
}

@Immutable
data class AestheticTemplate(
    val id: String,
    val title: String,
    val folder: String,
    val description: String,
    val iconCategory: TemplateIconCategory,
    @DrawableRes val primaryArtworkRes: Int,
    @DrawableRes val secondaryArtworkRes: Int? = null,
    val tags: List<String>,
    val activity: ActivityModel,
    val aestheticCategory: AestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
    val decorationStyle: AestheticDecorationStyle = AestheticDecorationStyle.MINIMAL,
    @RawRes val animatedPreviewRes: Int? = null,
    val artworkAttribution: String = "PresenceForge Original (MIT)"
) {
    val hasAnimatedPreview: Boolean get() = animatedPreviewRes != null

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
        return if (manifestGif != null) base.copy(largeImage = manifestGif.id) else base
    }
}

object BuiltInTemplates {
    const val CATALOG_VERSION: Int = 2

    val all: List<AestheticTemplate> = listOf(
        // =========================================================================
        // 1. E-BOY / E-GIRL / Y2K (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "y2k_chrome_heart",
            title = "Chrome Heart Y2K",
            folder = "Y2K",
            description = "Glossy chrome Y2K presence with starlight rhythm",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_cyberpunk,
            tags = listOf("y2k", "egirl", "eboy", "chrome", "aesthetic"),
            activity = ActivityModel(ActivityType.PLAYING, "chrome heart", "static gloss & silver rings", state = "2000s online", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cyberpunk", largeText = "Chrome Heart"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K,
            animatedPreviewRes = R.raw.anim_dreamcore_wave
        ),
        AestheticTemplate(
            id = "egirl_midnight_ribbon",
            title = "Midnight Ribbon",
            folder = "Y2K",
            description = "Soft gothic-cute late night chat mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_chill,
            tags = listOf("egirl", "soft", "y2k", "night", "ribbon"),
            activity = ActivityModel(ActivityType.LISTENING, "midnight ribbon", "headset glow · soft static", state = "say hi maybe", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_chill", largeText = "Midnight Ribbon"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "eboy_static_chain",
            title = "Static Chain",
            folder = "Y2K",
            description = "Monochrome skater & late-night alt mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_minimal,
            tags = listOf("eboy", "alt", "monochrome", "y2k", "skater"),
            activity = ActivityModel(ActivityType.PLAYING, "static chain", "silver rings · midnight audio", state = "do not perceive me", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_minimal", largeText = "Static Chain"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "y2k_cyber_angel",
            title = "Cyber Angel 00",
            folder = "Y2K",
            description = "Metallic angelcore Y2K signal with elapsed timer",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_stargaze,
            tags = listOf("y2k", "angelcore", "cyber", "aesthetic"),
            activity = ActivityModel(ActivityType.WATCHING, "cyber angel 00", "dial-up halo · 99% loaded", state = "drifting online", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_stargaze", largeText = "Cyber Angel"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K,
            animatedPreviewRes = R.raw.anim_dreamcore_wave
        ),
        AestheticTemplate(
            id = "y2k_gloss_radio",
            title = "CD Walkman 2004",
            folder = "Y2K",
            description = "Nostalgic portable CD player listening vibe",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_music,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("y2k", "music", "retro", "cd", "nostalgia"),
            activity = ActivityModel(ActivityType.LISTENING, "Track 07.mp3", "burned CD · anti-skip on", state = "wired earbuds", statusDisplay = StatusDisplay.DETAILS, timeMode = TimeMode.START_AND_END, durationSec = 204, largeImage = "tpl_music", largeText = "CD Walkman", smallImage = "tpl_badge_audio", smallText = "Audio"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "egirl_pixel_crush",
            title = "Pixel Heartbeat",
            folder = "Y2K",
            description = "Cute pixel-pop Y2K gaming status",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_creative_art,
            tags = listOf("egirl", "pixel", "y2k", "cute", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "pixel heartbeat", "pink LEDs & late queue", state = "afk getting boba", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_art", largeText = "Pixel Heartbeat"),
            aestheticCategory = AestheticCategory.EBOY_EGIRL_Y2K,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),

        // =========================================================================
        // 2. EMO / GRUNGE / SADCORE / DARK ACADEMIA (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "emo_static_rain",
            title = "Static Rain",
            folder = "Emo & Grunge",
            description = "Quiet rainy-window emo reflection",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_rain,
            tags = listOf("emo", "sadcore", "rain", "night", "quote"),
            activity = ActivityModel(ActivityType.LISTENING, "static rain", "some nights stay louder in silence", state = "headphones at max", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_rain", largeText = "Static Rain"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            animatedPreviewRes = R.raw.anim_lofi_rain
        ),
        AestheticTemplate(
            id = "grunge_tape_deck",
            title = "Cassette Grunge",
            folder = "Emo & Grunge",
            description = "Lo-fi analog guitar fuzz & worn denim mood",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_lofi_beats,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("grunge", "cassette", "alt", "music", "rock"),
            activity = ActivityModel(ActivityType.LISTENING, "side b // worn tape", "overdriven chords & basement echo", state = "do not rewind", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_lofi_beats", largeText = "Cassette Grunge", smallImage = "tpl_badge_audio", smallText = "Tape"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "sadcore_empty_station",
            title = "Last Train 02:14",
            folder = "Emo & Grunge",
            description = "Atmospheric late-night sadcore transit quote",
            iconCategory = TemplateIconCategory.WATCHING,
            primaryArtworkRes = R.drawable.tpl_night_owl,
            tags = listOf("sadcore", "emo", "night", "train", "quote"),
            activity = ActivityModel(ActivityType.WATCHING, "platform 04", "watching sodium lamps blur past", state = "slow replies tonight", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_night_owl", largeText = "Last Train"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            animatedPreviewRes = R.raw.anim_lofi_rain
        ),
        AestheticTemplate(
            id = "dark_academia_library",
            title = "Candlelit Archive",
            folder = "Dark Academia",
            description = "Old leather volumes, fountain pens & espresso",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_reading,
            tags = listOf("dark academia", "books", "study", "classic", "quote"),
            activity = ActivityModel(ActivityType.WATCHING, "Archive IV", "marginalia in faded ink", state = "lost between chapters", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_reading", largeText = "Candlelit Archive"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "dark_academia_ink",
            title = "Midnight Essay",
            folder = "Dark Academia",
            description = "Classic study & philosophy draft timer",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_work_writing,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("dark academia", "writing", "coffee", "study"),
            activity = ActivityModel(ActivityType.PLAYING, "Fountain Pen Draft", "autumn rain against tall glass", state = "black coffee cold", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 2700, largeImage = "tpl_work_writing", largeText = "Midnight Essay", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "emo_midnight_diary",
            title = "Unsent Drafts",
            folder = "Emo & Grunge",
            description = "Minimal emo quote for quiet late hours",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_minimal_silent,
            tags = listOf("emo", "quote", "diary", "sadcore", "minimal"),
            activity = ActivityModel(ActivityType.PLAYING, "unsent drafts", "rewriting thoughts I never send", state = "offline in spirit", timeMode = TimeMode.NONE, largeImage = "tpl_minimal_silent", largeText = "Unsent Drafts"),
            aestheticCategory = AestheticCategory.EMO_GRUNGE_DARK_ACADEMIA,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),

        // =========================================================================
        // 3. CYBERCORE / GLITCH / NEON / CYBERPUNK (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "cyberpunk",
            title = "Cyberpunk Signal",
            folder = "Aesthetic",
            description = "Futuristic stylized presence",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_cyberpunk,
            tags = listOf("cyberpunk", "neon", "cybercore", "glitch"),
            activity = ActivityModel(ActivityType.PLAYING, "NEON // 2099", "Sector 07 • Rain protocol", state = "Signal locked", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cyberpunk", largeText = "Cyberpunk Signal"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            animatedPreviewRes = R.raw.anim_cyberpunk_grid
        ),
        AestheticTemplate(
            id = "cyber_neural_link",
            title = "Neural Uplink",
            folder = "Cybercore",
            description = "High-contrast terminal uplink status",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_coding,
            secondaryArtworkRes = R.drawable.tpl_badge_code,
            tags = listOf("cybercore", "terminal", "neon", "tech", "hacker"),
            activity = ActivityModel(ActivityType.PLAYING, "NODE_09 // LINK", "syncing encrypted telemetry", state = "latency 4ms", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_coding", largeText = "Neural Uplink", smallImage = "tpl_badge_code", smallText = "Sys"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            animatedPreviewRes = R.raw.anim_cyberpunk_grid
        ),
        AestheticTemplate(
            id = "cyber_glitch_protocol",
            title = "Glitch Frame",
            folder = "Cybercore",
            description = "CRT signal distortion & neon cybercore quote",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_creative_3d,
            tags = listOf("glitch", "cybercore", "neon", "crt", "synth"),
            activity = ActivityModel(ActivityType.WATCHING, "ERR // 404_SOUL", "rendering neon reflections in rain", state = "packet loss 0%", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_3d", largeText = "Glitch Frame"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            animatedPreviewRes = R.raw.anim_cyberpunk_grid
        ),
        AestheticTemplate(
            id = "cyber_chrome_drift",
            title = "Neon Overpass",
            folder = "Cybercore",
            description = "Midnight cyber highway listening session",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_drive,
            tags = listOf("cyberpunk", "drive", "synthwave", "neon"),
            activity = ActivityModel(ActivityType.LISTENING, "OUTRUN // 03:00", "wet asphalt under magenta signs", state = "cruise control", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_drive", largeText = "Neon Overpass"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            animatedPreviewRes = R.raw.anim_cyberpunk_grid
        ),
        AestheticTemplate(
            id = "cyber_netrunner_ops",
            title = "Ghost in Subnets",
            folder = "Cybercore",
            description = "Stealth cybercore deck presence",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_coding_debug,
            tags = listOf("cybercore", "netrunner", "cyberpunk", "code"),
            activity = ActivityModel(ActivityType.PLAYING, "SUBNET // ZERO", "tracing neon breadcrumbs", state = "firewall active", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_coding_debug", largeText = "Ghost in Subnets"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "cyber_synth_horizon",
            title = "Synthwave Horizon",
            folder = "Cybercore",
            description = "Retro-futuristic laser grid audio mood",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_creative_beats,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("synthwave", "neon", "cyberpunk", "music"),
            activity = ActivityModel(ActivityType.LISTENING, "LASER GRID FM", "analog arpeggios till sunrise", state = "stereo wide", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_beats", largeText = "Synthwave Horizon", smallImage = "tpl_badge_audio", smallText = "FM"),
            aestheticCategory = AestheticCategory.CYBERCORE_NEON,
            decorationStyle = AestheticDecorationStyle.CYBER,
            animatedPreviewRes = R.raw.anim_cyberpunk_grid
        ),

        // =========================================================================
        // 4. ANIME / MANGA / WAIFU / HUSBANDO (6 presets — 100% original lines)
        // =========================================================================
        AestheticTemplate(
            id = "anime_binge",
            title = "Series Marathon",
            folder = "Watching",
            description = "Binge-watching episodes with timer",
            iconCategory = TemplateIconCategory.WATCHING,
            primaryArtworkRes = R.drawable.tpl_anime_binge,
            tags = listOf("anime", "series", "watch", "marathon"),
            activity = ActivityModel(ActivityType.WATCHING, "Episode Marathon", "One more episode…", state = "Cozy watch", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_anime_binge", largeText = "Series Marathon"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            animatedPreviewRes = R.raw.anim_anime_sakura
        ),
        AestheticTemplate(
            id = "anime_sakura_blade",
            title = "Sakura Moonlit",
            folder = "Anime & Manga",
            description = "Original Japanese-accented moonlit sakura mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_stargaze,
            tags = listOf("anime", "sakura", "japanese", "aesthetic", "waifu"),
            activity = ActivityModel(ActivityType.WATCHING, "桜夜 · Sakura Night", "drifting petals under quiet moonlight", state = "静かな夜", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_stargaze", largeText = "Sakura Moonlit"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            animatedPreviewRes = R.raw.anim_anime_sakura
        ),
        AestheticTemplate(
            id = "anime_tokyo_midnight",
            title = "Midnight Convenience",
            folder = "Anime & Manga",
            description = "Slice-of-life late-night neon alleyway vibe",
            iconCategory = TemplateIconCategory.WATCHING,
            primaryArtworkRes = R.drawable.tpl_night_owl,
            tags = listOf("anime", "slice of life", "tokyo", "japanese", "night"),
            activity = ActivityModel(ActivityType.WATCHING, "深夜の散歩", "vending machine glow & warm canned coffee", state = "episode 12 vibe", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_night_owl", largeText = "Midnight Walk"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            animatedPreviewRes = R.raw.anim_anime_sakura
        ),
        AestheticTemplate(
            id = "anime_manga_panel",
            title = "Manga Reader",
            folder = "Anime & Manga",
            description = "Late-night chapter binge with monochrome panel vibe",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_reading,
            tags = listOf("manga", "anime", "reading", "japanese", "panels"),
            activity = ActivityModel(ActivityType.WATCHING, "漫画 · Late Chapters", "turning black-and-white pages past 1 AM", state = "no spoilers please", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_reading", largeText = "Manga Reader"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME
        ),
        AestheticTemplate(
            id = "anime_starlight_oath",
            title = "Protagonist Arc",
            folder = "Anime & Manga",
            description = "Original shonen-inspired training arc motivation",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_workout,
            tags = listOf("anime", "shonen", "husbando", "arc", "quote"),
            activity = ActivityModel(ActivityType.COMPETING, "Training Arc · 第2章", "quiet progress before the finale", state = "powering up", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_workout", largeText = "Protagonist Arc"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            animatedPreviewRes = R.raw.anim_anime_sakura
        ),
        AestheticTemplate(
            id = "anime_rooftop_breeze",
            title = "After-School Rooftop",
            folder = "Anime & Manga",
            description = "Golden-hour wind & nostalgic OST presence",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_cozy,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("anime", "ost", "sunset", "waifu", "japanese"),
            activity = ActivityModel(ActivityType.LISTENING, "放課後 · Golden Hour", "anime OSTs & rooftop breeze", state = "replay on", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cozy", largeText = "After-School Rooftop", smallImage = "tpl_badge_audio", smallText = "OST"),
            aestheticCategory = AestheticCategory.ANIME_MANGA,
            decorationStyle = AestheticDecorationStyle.ANIME,
            animatedPreviewRes = R.raw.anim_anime_sakura
        ),

        // =========================================================================
        // 5. DARK FANTASY / VILLAIN / GOTHIC (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "gothic_cathedral_bell",
            title = "Obsidian Bell",
            folder = "Dark Fantasy",
            description = "Gothic midnight spire & silver moonlight mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_stargaze,
            tags = listOf("gothic", "dark fantasy", "midnight", "moon", "aesthetic"),
            activity = ActivityModel(ActivityType.WATCHING, "Obsidian Spire", "moonlight across carved stone", state = "vigil until dawn", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_stargaze", largeText = "Obsidian Bell"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            animatedPreviewRes = R.raw.anim_gothic_stars
        ),
        AestheticTemplate(
            id = "villain_crimson_throne",
            title = "Villain Era",
            folder = "Dark Fantasy",
            description = "Poised dark-fantasy strategist quote",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_minimal_dnd,
            tags = listOf("villain", "dark fantasy", "gothic", "quote", "chess"),
            activity = ActivityModel(ActivityType.PLAYING, "The Quiet Monarch", "three moves ahead in the dark", state = "unbothered", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_minimal_dnd", largeText = "Villain Era"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            animatedPreviewRes = R.raw.anim_gothic_stars
        ),
        AestheticTemplate(
            id = "dark_fantasy_eclipse",
            title = "Ashen Eclipse",
            folder = "Dark Fantasy",
            description = "Soulslike atmospheric bonfire & eclipse presence",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_gaming_chill_rpg,
            tags = listOf("dark fantasy", "eclipse", "rpg", "gothic", "bonfire"),
            activity = ActivityModel(ActivityType.PLAYING, "Ashen Eclipse", "resting beside fading embers", state = "boss fog ahead", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_gaming_chill_rpg", largeText = "Ashen Eclipse"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            animatedPreviewRes = R.raw.anim_gothic_stars
        ),
        AestheticTemplate(
            id = "gothic_velvet_oath",
            title = "Velvet Requiem",
            folder = "Dark Fantasy",
            description = "Nocturnal gothic symphony listening status",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_music,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("gothic", "dark", "classical", "music", "vampire"),
            activity = ActivityModel(ActivityType.LISTENING, "Velvet Requiem", "pipe organ & midnight strings", state = "candlelight only", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_music", largeText = "Velvet Requiem", smallImage = "tpl_badge_audio", smallText = "Audio"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "villain_shadow_ledger",
            title = "Shadow Archive",
            folder = "Dark Fantasy",
            description = "Cryptic gothic quote for nocturnal focus",
            iconCategory = TemplateIconCategory.WORKING,
            primaryArtworkRes = R.drawable.tpl_work_focus,
            tags = listOf("villain", "gothic", "dark", "focus", "quote"),
            activity = ActivityModel(ActivityType.PLAYING, "Shadow Ledger", "plotting in peaceful silence", state = "do not summon", timeMode = TimeMode.NONE, largeImage = "tpl_work_focus", largeText = "Shadow Archive"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC
        ),
        AestheticTemplate(
            id = "dark_fantasy_astral_blade",
            title = "Astral Warden",
            folder = "Dark Fantasy",
            description = "Celestial dark-fantasy wanderer status",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_night_owl,
            tags = listOf("dark fantasy", "astral", "stars", "gothic"),
            activity = ActivityModel(ActivityType.PLAYING, "Astral Warden", "walking the edge of starlight", state = "oath unbroken", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_night_owl", largeText = "Astral Warden"),
            aestheticCategory = AestheticCategory.DARK_FANTASY_GOTHIC,
            decorationStyle = AestheticDecorationStyle.GOTHIC,
            animatedPreviewRes = R.raw.anim_gothic_stars
        ),

        // =========================================================================
        // 6. GAMING / RANKED GRIND / ESPORTS / FPS (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "gaming_ranked",
            title = "Ranked Grind",
            folder = "Gaming",
            description = "Competitive queue with 5-player party counter",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_gaming_ranked,
            secondaryArtworkRes = R.drawable.tpl_badge_party,
            tags = listOf("gaming", "ranked", "esports", "fps"),
            activity = ActivityModel(ActivityType.PLAYING, "Ranked Session", "Climbing the ladder", state = "In Queue", partyCur = 1, partyMax = 5, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_gaming_ranked", largeText = "Ranked Grind", smallImage = "tpl_badge_party", smallText = "Party"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING,
            animatedPreviewRes = R.raw.anim_gaming_neon
        ),
        AestheticTemplate(
            id = "gaming_coop",
            title = "Co-op Night",
            folder = "Gaming",
            description = "Squad lobby with open 2/4 party status",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_gaming_coop,
            secondaryArtworkRes = R.drawable.tpl_badge_party,
            tags = listOf("gaming", "party", "squad", "coop"),
            activity = ActivityModel(ActivityType.PLAYING, "Co-op Lobby", "Running missions with friends", state = "Open party", partyCur = 2, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_gaming_coop", largeText = "Co-op Night", smallImage = "tpl_badge_party", smallText = "Party"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "gaming_tournament",
            title = "Tournament Match",
            folder = "Gaming",
            description = "Competing status for bracket & cup matches",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_gaming_tournament,
            tags = listOf("gaming", "competing", "esports", "tournament"),
            activity = ActivityModel(ActivityType.COMPETING, "Weekend Cup", "Bracket round • Best of 3", state = "Warming up", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_gaming_tournament", largeText = "Tournament Match"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING,
            animatedPreviewRes = R.raw.anim_gaming_neon
        ),
        AestheticTemplate(
            id = "comp_scrims",
            title = "Team Scrims",
            folder = "Gaming",
            description = "5v5 practice scrims with full squad lobby",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_comp_scrims,
            secondaryArtworkRes = R.drawable.tpl_badge_party,
            tags = listOf("gaming", "competitive", "esports", "scrims"),
            activity = ActivityModel(ActivityType.COMPETING, "Scrim Lobby", "Map review & strategy", state = "5v5 Practice", partyCur = 5, partyMax = 5, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_comp_scrims", largeText = "Team Scrims", smallImage = "tpl_badge_party", smallText = "Party"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING,
            animatedPreviewRes = R.raw.anim_gaming_neon
        ),
        AestheticTemplate(
            id = "comp_speedrun",
            title = "Speedrun PB",
            folder = "Gaming",
            description = "Chasing a new personal best split",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_comp_speedrun,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("gaming", "speedrun", "pb", "competitive"),
            activity = ActivityModel(ActivityType.COMPETING, "Speedrun Attempt", "Any% • Chasing PB", state = "On gold pace", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_comp_speedrun", largeText = "Speedrun PB", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "gaming_fps_aimlab",
            title = "FPS Warmup",
            folder = "Gaming",
            description = "Sharp aim drills & zero-tilt one-liner",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_gaming_ranked,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("fps", "aim", "gaming", "esports", "warmup"),
            activity = ActivityModel(ActivityType.PLAYING, "Aim Warmup", "Crosshair crisp · Comms clean", state = "Ready to clutch", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 900, largeImage = "tpl_gaming_ranked", largeText = "FPS Warmup", smallImage = "tpl_badge_timer", smallText = "15m"),
            aestheticCategory = AestheticCategory.GAMING_ESPORTS,
            decorationStyle = AestheticDecorationStyle.GAMING,
            animatedPreviewRes = R.raw.anim_gaming_neon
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
            primaryArtworkRes = R.drawable.tpl_gaming_chill_rpg,
            tags = listOf("gaming", "story", "rpg", "indie"),
            activity = ActivityModel(ActivityType.PLAYING, "Adventure Mode", "Exploring side quests", state = "No spoilers", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_gaming_chill_rpg", largeText = "Story Mode RPG"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "rhythm_full_combo",
            title = "Full Combo Run",
            folder = "Rhythm & Indie",
            description = "High-BPM rhythm accuracy chase",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_creative_beats,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("rhythm", "gaming", "bpm", "combo", "music"),
            activity = ActivityModel(ActivityType.COMPETING, "Rhythm Session", "Chasing 99.5% Full Combo", state = "180 BPM locked in", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_beats", largeText = "Full Combo Run", smallImage = "tpl_badge_audio", smallText = "BPM"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.GAMING,
            animatedPreviewRes = R.raw.anim_gaming_neon
        ),
        AestheticTemplate(
            id = "indie_pixel_odyssey",
            title = "Pixel Dungeon",
            folder = "Rhythm & Indie",
            description = "Handcrafted 16-bit indie adventure mood",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_creative_art,
            tags = listOf("indie", "pixel", "roguelike", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "Indie Run", "One more room before bed", state = "100% achievements", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_art", largeText = "Pixel Dungeon"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "retro_crt_arcade",
            title = "CRT Arcade 1996",
            folder = "Rhythm & Indie",
            description = "Classic arcade cabinet & pixel scanlines vibe",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_cyberpunk,
            tags = listOf("retro", "arcade", "crt", "gaming", "classic"),
            activity = ActivityModel(ActivityType.PLAYING, "ARCADE // 1P", "Insert coin · Chasing high score", state = "Scanlines ON", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cyberpunk", largeText = "CRT Arcade"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.CYBER,
            animatedPreviewRes = R.raw.anim_cyberpunk_grid
        ),
        AestheticTemplate(
            id = "rhythm_bpm_rush",
            title = "Late-Night Charting",
            folder = "Rhythm & Indie",
            description = "Practicing expert beatmaps with focus",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_music,
            tags = listOf("rhythm", "beatmap", "music", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "Expert Chart", "Sight-reading stream patterns", state = "Zero misses so far", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_music", largeText = "Expert Chart"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "indie_cozy_farm",
            title = "Cozy Valley",
            folder = "Rhythm & Indie",
            description = "Relaxed cozy indie sim evening",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_cozy,
            tags = listOf("indie", "cozy", "farming", "relax", "gaming"),
            activity = ActivityModel(ActivityType.PLAYING, "Cozy Valley", "Watering crops & fishing at dusk", state = "Zero stress", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cozy", largeText = "Cozy Valley"),
            aestheticCategory = AestheticCategory.RHYTHM_INDIE_RETRO,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),

        // =========================================================================
        // 8. LO-FI / MUSIC / NIGHT DRIVE (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "music",
            title = "Music Drift",
            folder = "Music",
            description = "Listening status with track progress bar",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_music,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("music", "lofi", "synthwave"),
            activity = ActivityModel(ActivityType.LISTENING, "Midnight Playlist", "Lo-Fi & Synthwave", state = "Headphones on", statusDisplay = StatusDisplay.DETAILS, timeMode = TimeMode.START_AND_END, durationSec = 210, largeImage = "tpl_music", largeText = "Music Drift", smallImage = "tpl_badge_audio", smallText = "Audio"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            animatedPreviewRes = R.raw.anim_lofi_rain
        ),
        AestheticTemplate(
            id = "lofi_beats",
            title = "Lo-Fi Radio",
            folder = "Music",
            description = "Continuous chillhop listening presence",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_lofi_beats,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("lofi", "study", "music", "chillhop"),
            activity = ActivityModel(ActivityType.LISTENING, "Lo-Fi Beats", "Chillhop to relax/code to", state = "24/7 vibe", statusDisplay = StatusDisplay.STATE, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_lofi_beats", largeText = "Lo-Fi Radio", smallImage = "tpl_badge_audio", smallText = "Audio"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            animatedPreviewRes = R.raw.anim_lofi_rain
        ),
        AestheticTemplate(
            id = "drive",
            title = "Night Drive",
            folder = "Music",
            description = "Late-night cruising playlist presence",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_drive,
            tags = listOf("drive", "night", "music", "road"),
            activity = ActivityModel(ActivityType.LISTENING, "Night Drive", "Cruising under streetlights", state = "No destination", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_drive", largeText = "Night Drive"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL,
            animatedPreviewRes = R.raw.anim_cyberpunk_grid
        ),
        AestheticTemplate(
            id = "podcast",
            title = "Podcast Walk",
            folder = "Music",
            description = "Listening to episodes while walking",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_podcast,
            tags = listOf("podcast", "walk", "music", "audio"),
            activity = ActivityModel(ActivityType.LISTENING, "Podcast", "Evening walk & episodes", state = "Stepping outside", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_podcast", largeText = "Podcast Walk"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "rain",
            title = "Rainy Day Audio",
            folder = "Music",
            description = "Ambient rain soundscape listening mode",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_rain,
            tags = listOf("rain", "cozy", "lofi", "ambient"),
            activity = ActivityModel(ActivityType.LISTENING, "Rain & Thunder", "Ambient rain sounds", state = "Peaceful", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_rain", largeText = "Rainy Day Audio"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            animatedPreviewRes = R.raw.anim_lofi_rain
        ),
        AestheticTemplate(
            id = "creative_beats",
            title = "Beat Making",
            folder = "Creative",
            description = "Producing tracks & mixing drums",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_creative_beats,
            secondaryArtworkRes = R.drawable.tpl_badge_audio,
            tags = listOf("music", "creative", "producer", "lofi"),
            activity = ActivityModel(ActivityType.LISTENING, "DAW Session", "Mixing beats & synths", state = "128 BPM groove", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_beats", largeText = "Beat Making", smallImage = "tpl_badge_audio", smallText = "Audio"),
            aestheticCategory = AestheticCategory.LOFI_MUSIC_DRIVE,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),

        // =========================================================================
        // 9. ROMANTIC / SOFT / DREAMCORE (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "chill",
            title = "Chill Vibes",
            folder = "Aesthetic",
            description = "Relaxed open-DMs presence",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_chill,
            tags = listOf("chill", "relax", "soft", "aesthetic"),
            activity = ActivityModel(ActivityType.PLAYING, "Chill Mode", "Taking it slow", state = "DMs open", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_chill", largeText = "Chill Vibes"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "cozy",
            title = "Cozy Evening",
            folder = "Aesthetic",
            description = "Warm evening wind-down status",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_cozy,
            tags = listOf("cozy", "warm", "soft", "evening"),
            activity = ActivityModel(ActivityType.PLAYING, "Cozy Evening", "Warm tea & soft lamp", state = "Unwinding", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cozy", largeText = "Cozy Evening"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "stargaze",
            title = "Stargazing",
            folder = "Watching",
            description = "Calm night-sky offline mood",
            iconCategory = TemplateIconCategory.WATCHING,
            primaryArtworkRes = R.drawable.tpl_stargaze,
            tags = listOf("space", "night", "dreamcore", "soft"),
            activity = ActivityModel(ActivityType.WATCHING, "Night Sky", "Counting constellations", state = "Offline mind", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_stargaze", largeText = "Stargazing"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            animatedPreviewRes = R.raw.anim_dreamcore_wave
        ),
        AestheticTemplate(
            id = "soft_moonlit_letters",
            title = "Moonlit Notes",
            folder = "Romantic & Soft",
            description = "Gentle romantic quote under soft moonlight",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_chill_tea,
            tags = listOf("romantic", "soft", "love", "quote", "moon"),
            activity = ActivityModel(ActivityType.WATCHING, "Moonlit Notes", "keeping a quiet place warm for you", state = "always a message away", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_chill_tea", largeText = "Moonlit Notes"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            animatedPreviewRes = R.raw.anim_dreamcore_wave
        ),
        AestheticTemplate(
            id = "dreamcore_cloud_stair",
            title = "Cloud Liminal",
            folder = "Romantic & Soft",
            description = "Surreal pastel dreamcore horizon mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_design,
            tags = listOf("dreamcore", "pastel", "liminal", "soft", "aesthetic"),
            activity = ActivityModel(ActivityType.WATCHING, "Pastel Horizon", "somewhere between awake and dreaming", state = "drifting slowly", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_design", largeText = "Cloud Liminal"),
            aestheticCategory = AestheticCategory.ROMANTIC_SOFT_DREAMCORE,
            decorationStyle = AestheticDecorationStyle.SOFT,
            animatedPreviewRes = R.raw.anim_dreamcore_wave
        ),
        AestheticTemplate(
            id = "romantic_two_headphones",
            title = "Shared Earbud",
            folder = "Romantic & Soft",
            description = "Sweet two-person late-night playlist mood",
            iconCategory = TemplateIconCategory.MUSIC,
            primaryArtworkRes = R.drawable.tpl_music,
            secondaryArtworkRes = R.drawable.tpl_badge_party,
            tags = listOf("romantic", "music", "couple", "soft", "quote"),
            activity = ActivityModel(ActivityType.LISTENING, "Our Late Playlist", "same song, different skies", state = "listening together", partyCur = 2, partyMax = 2, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_music", largeText = "Shared Earbud", smallImage = "tpl_badge_party", smallText = "Duo"),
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
            primaryArtworkRes = R.drawable.tpl_minimal,
            tags = listOf("minimal", "clean", "monochrome"),
            activity = ActivityModel(ActivityType.PLAYING, "online.", "quietly here", state = "quiet", largeImage = "tpl_minimal", largeText = "Minimal Clean"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "minimal_dnd",
            title = "Do Not Disturb",
            folder = "Aesthetic",
            description = "Clean quiet status for uninterrupted work",
            iconCategory = TemplateIconCategory.WORKING,
            primaryArtworkRes = R.drawable.tpl_minimal_dnd,
            tags = listOf("minimal", "focus", "monochrome", "dnd"),
            activity = ActivityModel(ActivityType.PLAYING, "Busy", "Heads down · Replies later", state = "Quiet mode", timeMode = TimeMode.NONE, largeImage = "tpl_minimal_dnd", largeText = "Do Not Disturb"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "minimal_silent",
            title = "Silent Focus",
            folder = "Aesthetic",
            description = "Minimal distraction-free deep focus block",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_minimal_silent,
            tags = listOf("minimal", "study", "focus", "clean"),
            activity = ActivityModel(ActivityType.PLAYING, "Focus", "One task at a time", state = "No notifications", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_minimal_silent", largeText = "Silent Focus"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "coding",
            title = "Late Night Coding",
            folder = "Coding",
            description = "Active Android & Kotlin development session",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_coding,
            secondaryArtworkRes = R.drawable.tpl_badge_code,
            tags = listOf("coding", "dev", "minimal", "kotlin"),
            activity = ActivityModel(ActivityType.PLAYING, "Code Studio", "Building Android apps", state = "Kotlin + Compose", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_coding", largeText = "Late Night Coding", smallImage = "tpl_badge_code", smallText = "Coding"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "coding_debug",
            title = "Bug Hunting",
            folder = "Coding",
            description = "Deep debugging status with elapsed timer",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_coding_debug,
            secondaryArtworkRes = R.drawable.tpl_badge_code,
            tags = listOf("coding", "debug", "dev"),
            activity = ActivityModel(ActivityType.PLAYING, "Debugging", "Tracking down edge cases", state = "Coffee powered", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_coding_debug", largeText = "Bug Hunting", smallImage = "tpl_badge_code", smallText = "Coding"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "coding_ship",
            title = "Shipping Release",
            folder = "Coding",
            description = "Release preparation & build verification",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_coding_ship,
            tags = listOf("coding", "release", "dev"),
            activity = ActivityModel(ActivityType.PLAYING, "Release Prep", "Testing final build", state = "Almost live", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_coding_ship", largeText = "Shipping Release"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "design",
            title = "Design Sprint",
            folder = "Coding",
            description = "UI layout iteration and prototyping",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_design,
            tags = listOf("design", "ui", "minimal", "creative"),
            activity = ActivityModel(ActivityType.PLAYING, "Creative Lab", "Refining UI layouts", state = "In flow state", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_design", largeText = "Design Sprint"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "study",
            title = "Deep Study",
            folder = "Studying",
            description = "25-minute countdown Pomodoro block",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_study,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("study", "focus", "pomodoro"),
            activity = ActivityModel(ActivityType.PLAYING, "Study Session", "Pomodoro • 25 min block", state = "Do not disturb", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1500, largeImage = "tpl_study", largeText = "Deep Study", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "pomodoro",
            title = "Loop Pomodoro",
            folder = "Studying",
            description = "Auto-looping 25-minute focus sprints",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_pomodoro,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("pomodoro", "study", "focus"),
            activity = ActivityModel(ActivityType.PLAYING, "Focus Loop", "25m Sprint • Auto-loop", state = "Deep work", timeMode = TimeMode.LOOPING, durationSec = 1500, largeImage = "tpl_pomodoro", largeText = "Loop Pomodoro", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "exam_prep",
            title = "Exam Review",
            folder = "Studying",
            description = "Practice sets & slow replies indicator",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_exam_prep,
            tags = listOf("study", "exam", "focus"),
            activity = ActivityModel(ActivityType.PLAYING, "Exam Prep", "Reviewing notes & practice sets", state = "Slow replies", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_exam_prep", largeText = "Exam Review"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "reading",
            title = "Reading Hour",
            folder = "Studying",
            description = "Quiet reading session with elapsed time",
            iconCategory = TemplateIconCategory.STUDYING,
            primaryArtworkRes = R.drawable.tpl_reading,
            tags = listOf("books", "reading", "minimal"),
            activity = ActivityModel(ActivityType.WATCHING, "Reading", "Chapter by chapter", state = "Quiet mode", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_reading", largeText = "Reading Hour"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "work_focus",
            title = "Deep Work",
            folder = "Working",
            description = "Heads-down productivity indicator",
            iconCategory = TemplateIconCategory.WORKING,
            primaryArtworkRes = R.drawable.tpl_work_focus,
            tags = listOf("work", "focus", "clean"),
            activity = ActivityModel(ActivityType.PLAYING, "Work Mode", "Heads down on tasks", state = "Reply after meeting", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_work_focus", largeText = "Deep Work"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "work_meeting",
            title = "In a Meeting",
            folder = "Working",
            description = "30-minute countdown while on a call",
            iconCategory = TemplateIconCategory.WORKING,
            primaryArtworkRes = R.drawable.tpl_work_meeting,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("work", "call", "meeting"),
            activity = ActivityModel(ActivityType.PLAYING, "Team Sync", "On a call right now", state = "Ping if urgent", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800, largeImage = "tpl_work_meeting", largeText = "In a Meeting", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "work_writing",
            title = "Writing Docs",
            folder = "Working",
            description = "Drafting notes and organizing ideas",
            iconCategory = TemplateIconCategory.WORKING,
            primaryArtworkRes = R.drawable.tpl_work_writing,
            tags = listOf("work", "docs", "writing"),
            activity = ActivityModel(ActivityType.PLAYING, "Drafting Notes", "Writing & organizing ideas", state = "Focused", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_work_writing", largeText = "Writing Docs"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "creative_art",
            title = "Digital Illustration",
            folder = "Creative",
            description = "Drawing & painting session with elapsed timer",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_creative_art,
            tags = listOf("art", "creative", "drawing"),
            activity = ActivityModel(ActivityType.PLAYING, "Art Canvas", "Sketching & coloring", state = "Pen tablet active", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_art", largeText = "Digital Illustration"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "creative_video",
            title = "Video Editing",
            folder = "Creative",
            description = "Cutting timeline & color grading project",
            iconCategory = TemplateIconCategory.WATCHING,
            primaryArtworkRes = R.drawable.tpl_creative_video,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("video", "creative", "editing"),
            activity = ActivityModel(ActivityType.PLAYING, "Timeline Studio", "Editing & color grading", state = "Rendering soon", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_video", largeText = "Video Editing", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "creative_3d",
            title = "3D Modeling",
            folder = "Creative",
            description = "Sculpting meshes & lighting scenes",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_creative_3d,
            tags = listOf("3d", "creative", "modeling"),
            activity = ActivityModel(ActivityType.PLAYING, "3D Viewport", "Modeling & shading", state = "Polishing geometry", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_creative_3d", largeText = "3D Modeling"),
            aestheticCategory = AestheticCategory.MINIMALIST_CLEAN,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),

        // =========================================================================
        // 11. MEME-INSPIRED / INTERNET CULTURE (6 presets)
        // =========================================================================
        AestheticTemplate(
            id = "meme_touch_grass",
            title = "Touching Grass",
            folder = "Meme & Culture",
            description = "Self-aware outdoor break status",
            iconCategory = TemplateIconCategory.TRAVEL,
            primaryArtworkRes = R.drawable.tpl_travel,
            tags = listOf("meme", "internet", "afk", "funny", "grass"),
            activity = ActivityModel(ActivityType.PLAYING, "Outside.exe", "Touching grass in 4K HDR", state = "Sun too bright", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_travel", largeText = "Touching Grass"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "meme_braincell_loading",
            title = "Single Braincell",
            folder = "Meme & Culture",
            description = "Playful internet-culture buffering status",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_afk_short,
            tags = listOf("meme", "funny", "internet", "buffering"),
            activity = ActivityModel(ActivityType.PLAYING, "Braincell.dll", "Buffering at 99% since morning", state = "Powered by snacks", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_afk_short", largeText = "Buffering"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "meme_npc_dialogue",
            title = "Side Quest NPC",
            folder = "Meme & Culture",
            description = "Lighthearted RPG NPC humor",
            iconCategory = TemplateIconCategory.GAMING,
            primaryArtworkRes = R.drawable.tpl_gaming_coop,
            tags = listOf("meme", "npc", "gaming", "funny", "internet"),
            activity = ActivityModel(ActivityType.PLAYING, "Side Quest NPC", "Press E to hear questionable advice", state = "Idle animation", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_gaming_coop", largeText = "NPC Mode"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "meme_main_character",
            title = "Plot Twist Pending",
            folder = "Meme & Culture",
            description = "Dramatic internet-era one-liner",
            iconCategory = TemplateIconCategory.WATCHING,
            primaryArtworkRes = R.drawable.tpl_cinema,
            tags = listOf("meme", "internet", "quote", "funny"),
            activity = ActivityModel(ActivityType.WATCHING, "Season 2026", "Skipping filler episodes", state = "Character development", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cinema", largeText = "Plot Twist"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.Y2K
        ),
        AestheticTemplate(
            id = "meme_zero_sleep",
            title = "4 AM Decisions",
            folder = "Meme & Culture",
            description = "Relatable late-night caffeine presence",
            iconCategory = TemplateIconCategory.BREAK,
            primaryArtworkRes = R.drawable.tpl_coffee,
            tags = listOf("meme", "coffee", "night", "sleep", "funny"),
            activity = ActivityModel(ActivityType.PLAYING, "Sleep Schedule", "Error: file not found", state = "Iced coffee #3", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_coffee", largeText = "4 AM Decisions"),
            aestheticCategory = AestheticCategory.MEME_INTERNET,
            decorationStyle = AestheticDecorationStyle.CYBER
        ),
        AestheticTemplate(
            id = "meme_alt_tab_pro",
            title = "47 Open Tabs",
            folder = "Meme & Culture",
            description = "Internet multitasker energy",
            iconCategory = TemplateIconCategory.CODING,
            primaryArtworkRes = R.drawable.tpl_coding_debug,
            tags = listOf("meme", "internet", "tabs", "tech", "funny"),
            activity = ActivityModel(ActivityType.PLAYING, "Browser Tabs", "47 open · finding which plays audio", state = "RAM crying softly", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_coding_debug", largeText = "47 Open Tabs"),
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
            primaryArtworkRes = R.drawable.tpl_cinema,
            secondaryArtworkRes = R.drawable.tpl_badge_party,
            tags = listOf("movies", "watch", "party"),
            activity = ActivityModel(ActivityType.WATCHING, "Cinema Night", "Popcorn ready", state = "No spoilers!", partyCur = 1, partyMax = 4, timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cinema", largeText = "Movie Night", smallImage = "tpl_badge_party", smallText = "Party"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "night_owl",
            title = "Night Owl",
            folder = "Watching",
            description = "Late-night city lights mood presence",
            iconCategory = TemplateIconCategory.WATCHING,
            primaryArtworkRes = R.drawable.tpl_night_owl,
            tags = listOf("night", "aesthetic", "city"),
            activity = ActivityModel(ActivityType.WATCHING, "3 AM Thoughts", "City lights & quiet streets", state = "Awake past midnight", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_night_owl", largeText = "Night Owl"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT,
            animatedPreviewRes = R.raw.anim_lofi_rain
        ),
        AestheticTemplate(
            id = "afk_short",
            title = "Quick AFK",
            folder = "AFK / Break",
            description = "10-minute away countdown timer",
            iconCategory = TemplateIconCategory.BREAK,
            primaryArtworkRes = R.drawable.tpl_afk_short,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("afk", "break", "timer"),
            activity = ActivityModel(ActivityType.PLAYING, "Away From Phone", "Stepped away briefly", state = "Back in 10m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 600, largeImage = "tpl_afk_short", largeText = "Quick AFK", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.NONE
        ),
        AestheticTemplate(
            id = "coffee",
            title = "Coffee Break",
            folder = "AFK / Break",
            description = "15-minute café recharge status",
            iconCategory = TemplateIconCategory.BREAK,
            primaryArtworkRes = R.drawable.tpl_coffee,
            secondaryArtworkRes = R.drawable.tpl_badge_timer,
            tags = listOf("coffee", "chill", "break"),
            activity = ActivityModel(ActivityType.PLAYING, "Café Break", "Iced latte in hand", state = "Back in 15m", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 900, largeImage = "tpl_coffee", largeText = "Coffee Break", smallImage = "tpl_badge_timer", smallText = "Timer"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "cooking",
            title = "Kitchen Mode",
            folder = "AFK / Break",
            description = "30-minute cooking countdown",
            iconCategory = TemplateIconCategory.BREAK,
            primaryArtworkRes = R.drawable.tpl_cooking,
            tags = listOf("food", "cozy", "cooking"),
            activity = ActivityModel(ActivityType.PLAYING, "Cooking", "Trying a new recipe", state = "Hands busy!", timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1800, largeImage = "tpl_cooking", largeText = "Kitchen Mode"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "workout",
            title = "Gym Session",
            folder = "AFK / Break",
            description = "Active training & workout session",
            iconCategory = TemplateIconCategory.FITNESS,
            primaryArtworkRes = R.drawable.tpl_workout,
            tags = listOf("workout", "fitness", "gym"),
            activity = ActivityModel(ActivityType.COMPETING, "Workout", "Push day • High energy", state = "Hydrating", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_workout", largeText = "Gym Session"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.GAMING
        ),
        AestheticTemplate(
            id = "travel",
            title = "On The Road",
            folder = "AFK / Break",
            description = "Traveling away from desk status",
            iconCategory = TemplateIconCategory.TRAVEL,
            primaryArtworkRes = R.drawable.tpl_travel,
            tags = listOf("travel", "trip", "window"),
            activity = ActivityModel(ActivityType.PLAYING, "Exploring", "Window seat views", state = "Away from desk", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_travel", largeText = "On The Road"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.MINIMAL
        ),
        AestheticTemplate(
            id = "chill_tea",
            title = "Midnight Tea",
            folder = "AFK / Break",
            description = "Late-night warm tea & calm relaxation",
            iconCategory = TemplateIconCategory.BREAK,
            primaryArtworkRes = R.drawable.tpl_chill_tea,
            tags = listOf("chill", "lifestyle", "tea", "cozy"),
            activity = ActivityModel(ActivityType.PLAYING, "Midnight Tea", "Steeping oolong & unwinding", state = "Slow evening", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_chill_tea", largeText = "Midnight Tea"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "seasonal_autumn_amber",
            title = "Autumn Amber",
            folder = "Seasonal",
            description = "Crisp October leaves & warm cinnamon mood",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_cozy,
            tags = listOf("seasonal", "autumn", "fall", "amber", "cozy"),
            activity = ActivityModel(ActivityType.WATCHING, "Autumn Dusk", "golden leaves & spiced cider", state = "sweater weather", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_cozy", largeText = "Autumn Amber"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT
        ),
        AestheticTemplate(
            id = "seasonal_winter_frost",
            title = "Winter Solitude",
            folder = "Seasonal",
            description = "Quiet snowfall & frosted window glass",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_rain,
            tags = listOf("seasonal", "winter", "snow", "frost", "calm"),
            activity = ActivityModel(ActivityType.WATCHING, "First Snowfall", "frost patterns on quiet glass", state = "staying warm", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_rain", largeText = "Winter Solitude"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.SOFT,
            animatedPreviewRes = R.raw.anim_lofi_rain
        ),
        AestheticTemplate(
            id = "seasonal_sakura_spring",
            title = "Spring Petals",
            folder = "Seasonal",
            description = "Fresh spring breeze & blossom avenue",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_chill,
            tags = listOf("seasonal", "spring", "sakura", "blossom", "soft"),
            activity = ActivityModel(ActivityType.WATCHING, "Spring Breeze", "blossom petals along the canal", state = "fresh start", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_chill", largeText = "Spring Petals"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.ANIME,
            animatedPreviewRes = R.raw.anim_anime_sakura
        ),
        AestheticTemplate(
            id = "experimental_void_signal",
            title = "Liminal Frequency",
            folder = "Experimental",
            description = "Abstract radio-static experimental aesthetic",
            iconCategory = TemplateIconCategory.AESTHETIC,
            primaryArtworkRes = R.drawable.tpl_stargaze,
            tags = listOf("experimental", "liminal", "void", "radio", "aesthetic"),
            activity = ActivityModel(ActivityType.LISTENING, "FREQ // 108.4", "tuning between midnight stations", state = "signal fading", timeMode = TimeMode.COUNT_UP_NOW, largeImage = "tpl_stargaze", largeText = "Liminal Frequency"),
            aestheticCategory = AestheticCategory.SEASONAL_EXPERIMENTAL,
            decorationStyle = AestheticDecorationStyle.CYBER,
            animatedPreviewRes = R.raw.anim_dreamcore_wave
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
