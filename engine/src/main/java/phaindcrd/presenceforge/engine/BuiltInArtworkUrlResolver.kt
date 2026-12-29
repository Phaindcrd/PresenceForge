package phaindcrd.presenceforge.engine

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Resolves curated PresenceForge artwork keys (hosted GIFs, curated photography, fine-art
 * masterpieces, anime illustrations, and portraits) plus validated dynamic entries from
 * `Phaindcrd/PresenceForge-assets/manifest.json` to their public GitHub Pages HTTPS URLs.
 *
 * - Legacy synthetic `tpl_*` and `badge_*` keys (removed from the host repo) are transparently
 *   remapped to authentic non-AI photography/fine-art assets so older saved user presets remain
 *   valid without ever displaying synthetic generated graphics.
 * - Unknown keys return `null` so `DiscordAssetSanitizer` preserves normal Discord Developer
 *   Portal asset key behavior without inventing URLs.
 */
object BuiltInArtworkUrlResolver {
    const val BASE_URL = "https://phaindcrd.github.io/PresenceForge-assets/assets/"
    const val MANIFEST_URL = "https://phaindcrd.github.io/PresenceForge-assets/manifest.json"
    private const val DISCORD_ASSET_URL_MAX = 300

    private val safeKeyRegex = Regex("^[a-z0-9][a-z0-9_-]{1,63}$")
    private val safeRelPathRegex = Regex("^[a-z0-9][a-z0-9/_-]*\\.(png|gif|webp|avif)$")
    private val dynamicMappings = ConcurrentHashMap<String, String>()
    private val dynamicVersionCounter = AtomicLong(0L)

    /** Monotonically incremented whenever dynamic manifest entries are registered or cleared. */
    val dynamicVersion: Long
        get() = dynamicVersionCounter.get()

    /**
     * Authentic hosted artwork hosted in `Phaindcrd/PresenceForge-assets` (GitHub Pages):
     * - 73 curated animated GIFs + 2 owner frames
     * - 28 real photography & museum public-domain fine art scenes (Game, Music, Art, Film, Books)
     * - 12 real photography close-ups for Discord `small_image`
     * - 36 static anime illustrations + 24 anime character portraits
     * Zero synthetic `tpl_*` or `badge_*` graphics.
     */
    val builtInHostedPaths: Map<String, String> = linkedMapOf(
        // Authentic museum fine art & photography scenes (Game, Music, Painting, Film, Books)
        "art_starry_night" to "curated/art_starry_night.png",
        "art_great_wave" to "curated/art_great_wave.png",
        "art_wheat_cypresses" to "curated/art_wheat_cypresses.png",
        "art_impressionist_garden" to "curated/art_impressionist_garden.png",
        "art_moonlight_sea" to "curated/art_moonlight_sea.png",
        "art_oil_palette" to "curated/art_oil_palette.png",
        "art_classical_marble" to "curated/art_classical_marble.png",
        "art_degas_ballet" to "curated/art_degas_ballet.png",
        "art_dutch_portrait" to "curated/art_dutch_portrait.png",
        "art_monet_cliffs" to "curated/art_monet_cliffs.png",
        "art_turner_sea" to "curated/art_turner_sea.png",
        "art_ukiyoe_rain" to "curated/art_ukiyoe_rain.png",
        "game_controller" to "curated/game_controller.png",
        "game_retro_arcade" to "curated/game_retro_arcade.png",
        "game_mech_keyboard" to "curated/game_mech_keyboard.png",
        "game_chess_board" to "curated/game_chess_board.png",
        "game_retro_handheld" to "curated/game_retro_handheld.png",
        "game_rpg_dice" to "curated/game_rpg_dice.png",
        "game_esports_desk" to "curated/game_esports_desk.png",
        "game_retro_cartridge" to "curated/game_retro_cartridge.png",
        "game_atari_cartridge" to "curated/game_atari_cartridge.png",
        "game_tabletop_board" to "curated/game_tabletop_board.png",
        "music_vinyl_turntable" to "curated/music_vinyl_turntable.png",
        "music_electric_guitar" to "curated/music_electric_guitar.png",
        "music_grand_piano" to "curated/music_grand_piano.png",
        "music_analog_synth" to "curated/music_analog_synth.png",
        "music_cassette_tape" to "curated/music_cassette_tape.png",
        "music_concert_stage" to "curated/music_concert_stage.png",
        "music_classical_violin" to "curated/music_classical_violin.png",
        "music_jazz_sax" to "curated/music_jazz_sax.png",
        "music_acoustic_folk" to "curated/music_acoustic_folk.png",
        "music_dj_mixer" to "curated/music_dj_mixer.png",
        "music_studio_mic" to "curated/music_studio_mic.png",
        "film_cinema_projector" to "curated/film_cinema_projector.png",
        "film_clapperboard" to "curated/film_clapperboard.png",
        "film_movie_theater" to "curated/film_movie_theater.png",
        "film_neon_marquee" to "curated/film_neon_marquee.png",
        "film_35mm_reel" to "curated/film_35mm_reel.png",
        "film_cozy_marquee" to "curated/film_cozy_marquee.png",
        "film_spotlight_stage" to "curated/film_spotlight_stage.png",
        "film_strip_negative" to "curated/film_strip_negative.png",
        "film_studio_lens" to "curated/film_studio_lens.png",
        "film_leica_rangefinder" to "curated/film_leica_rangefinder.png",
        "book_classic_library" to "curated/book_classic_library.png",
        "book_open_reading" to "curated/book_open_reading.png",
        "book_coffee_study" to "curated/book_coffee_study.png",
        "book_vintage_typewriter" to "curated/book_vintage_typewriter.png",
        "book_cozy_bookshop" to "curated/book_cozy_bookshop.png",
        "book_antique_stack" to "curated/book_antique_stack.png",
        "book_bookstore_aisle" to "curated/book_bookstore_aisle.png",
        "book_fountain_pen" to "curated/book_fountain_pen.png",
        "book_library_desk" to "curated/book_library_desk.png",
        "book_poetry_journal" to "curated/book_poetry_journal.png",
        "book_rainy_reading" to "curated/book_rainy_reading.png",

        // Authentic 256x256 real photography close-ups for Discord small_image
        "small_controller" to "curated-small/small_controller.png",
        "small_vinyl" to "curated-small/small_vinyl.png",
        "small_piano" to "curated-small/small_piano.png",
        "small_guitar" to "curated-small/small_guitar.png",
        "small_palette" to "curated-small/small_palette.png",
        "small_film_reel" to "curated-small/small_film_reel.png",
        "small_open_book" to "curated-small/small_open_book.png",
        "small_coffee_cup" to "curated-small/small_coffee_cup.png",
        "small_chess_knight" to "curated-small/small_chess_knight.png",
        "small_headphones" to "curated-small/small_headphones.png",
        "small_cassette" to "curated-small/small_cassette.png",
        "small_moon_night" to "curated-small/small_moon_night.png",
        "small_camera_lens" to "curated-small/small_camera_lens.png",
        "small_dice" to "curated-small/small_dice.png",
        "small_fountain_pen" to "curated-small/small_fountain_pen.png",
        "small_violin" to "curated-small/small_violin.png",

        // Cosmic Princess Kaguya! (超かぐや姫！) animated GIF collection
        "gif_anime_cpk_kaguya_peace" to "gif/anime/cpk_kaguya_peace.gif",
        "gif_anime_cpk_yachiyo_bridge" to "gif/anime/cpk_yachiyo_bridge.gif",
        "gif_anime_cpk_yachiyo_night" to "gif/anime/cpk_yachiyo_night.gif",
        "gif_anime_cpk_yachiyo_moonlight" to "gif/anime/cpk_yachiyo_moonlight.gif",
        "gif_anime_cpk_trio_stage" to "gif/anime/cpk_trio_stage_glow_v2.gif",
        "gif_eboy_cpk_kaguya_catphones" to "gif/eboy-egirl/cpk_kaguya_catphones.gif",
        "gif_cyber_cpk_kaguya_stage" to "gif/cybercore/cpk_kaguya_stage.gif",
        "gif_cyber_cpk_idol_dance" to "gif/cybercore/cpk_neon_idol_dance.gif",
        "gif_soft_cpk_yachiyo_jellyfish" to "gif/romantic-soft/cpk_yachiyo_jellyfish_v2.gif",
        "gif_gaming_cpk_coder" to "gif/gaming/cpk_late_night_coder.gif",
        "gif_retro_cpk_kitchen" to "gif/minimal-retro/cpk_cozy_kitchen.gif",
        "gif_lofi_cpk_tatami" to "gif/lofi-dreamcore/cpk_twilight_tatami.gif",
        "cpk_yachiyo_torii" to "cpk_yachiyo_torii.png",
        "cpk_yachiyo_mendako" to "cpk_yachiyo_mendako.png",

        // Curated web GIF collection
        "gif_anime_oshi_ruby" to "gif/anime/oshi_ruby_starlight.gif",
        "gif_anime_ds_butterfly" to "gif/anime/demon_slayer_butterfly.gif",
        "gif_eboy_makima_pop" to "gif/eboy-egirl/anime_makima_pop_v2.gif",
        "gif_eboy_oshi_ai_eyes" to "gif/eboy-egirl/oshi_ai_star_eyes.gif",
        "gif_eboy_oshi_ai_wink" to "gif/eboy-egirl/oshi_ai_wink_idol.gif",
        "gif_goth_crimson_rain" to "gif/emo-gothic/anime_crimson_rain_v2.gif",
        "gif_goth_csm_aki" to "gif/emo-gothic/chainsaw_aki_kon.gif",
        "gif_goth_csm_makima" to "gif/emo-gothic/chainsaw_makima_crimson.gif",
        "gif_goth_bebop_rose_rain" to "gif/emo-gothic/cowboy_bebop_rose_rain.gif",
        "gif_goth_crescent_moon" to "gif/emo-gothic/crescent_moon_clouds.gif",
        "gif_goth_monochrome_ink" to "gif/emo-gothic/gothic_monochrome_ink.gif",
        "gif_goth_kaneki_bw" to "gif/emo-gothic/tokyo_ghoul_kaneki_bw.gif",
        "gif_goth_kaneki_kakugan" to "gif/emo-gothic/tokyo_ghoul_kakugan.gif",
        "gif_gaming_gojo_void" to "gif/gaming/gojo_unlimited_void.gif",
        "gif_gaming_anime_controller" to "gif/gaming/anime_gamer_controller.gif",
        "gif_cyber_neon_car" to "gif/cybercore/cyberpunk_neon_car.gif",
        "gif_cyber_edgerunners" to "gif/cybercore/edgerunners_david.gif",
        "gif_cyber_lucy_moon" to "gif/cybercore/edgerunners_lucy_moon.gif",
        "gif_cyber_moon_earth" to "gif/cybercore/edgerunners_moon_earth.gif",
        "gif_lofi_purple_rain" to "gif/lofi-dreamcore/lofi_purple_rain_city.gif",
        "gif_lofi_90s_night_drive" to "gif/lofi-dreamcore/retro_90s_night_drive.gif",
        "gif_lofi_golden_sunset" to "gif/lofi-dreamcore/anime_golden_sunset.gif",
        "gif_lofi_rainy_coffee" to "gif/lofi-dreamcore/rainy_window_coffee.gif",
        "gif_lofi_midnight_window" to "gif/lofi-dreamcore/midnight_city_window.gif",
        "gif_lofi_study_desk" to "gif/lofi-dreamcore/lofi_girl_study_desk.gif",
        "gif_lofi_purple_snow" to "gif/lofi-dreamcore/purple_snow_alley.gif",
        "gif_rhythm_bocchi_guitar" to "gif/rhythm-indie/bocchi_guitar_solo.gif",
        "gif_rhythm_kita_sparkle" to "gif/rhythm-indie/bocchi_kita_sparkle.gif",
        "gif_rhythm_pastel_chibi" to "gif/rhythm-indie/pastel_chibi_singing.gif",
        "gif_soft_frieren_petals" to "gif/romantic-soft/frieren_blue_petals.gif",
        "gif_soft_sakura_rain" to "gif/romantic-soft/sakura_rain_petals_v2.gif",
        "gif_soft_yourname_comet" to "gif/romantic-soft/yourname_comet_sky_v2.gif",
        "gif_soft_yourname_meteor" to "gif/romantic-soft/yourname_meteor_wish.gif",
        "gif_soft_moon_sakura" to "gif/romantic-soft/full_moon_sakura_night.gif",
        "gif_soft_shooting_stars" to "gif/romantic-soft/pastel_shooting_stars.gif",
        "gif_retro_space_cowboy" to "gif/minimal-retro/space_cowboy_retro_v2.gif",
        "gif_retro_sakura_latte" to "gif/minimal-retro/sakura_latte_cup.gif",
        "gif_retro_steaming_coffee" to "gif/minimal-retro/retro_steaming_coffee.gif",
        "gif_meme_ryo_weeds" to "gif/meme-seasonal/bocchi_ryo_weeds.gif",
        "gif_meme_anya_stage" to "gif/meme-seasonal/anya_spotlight_stage.gif",
        "gif_meme_gojo_dance" to "gif/meme-seasonal/gojo_vibe_dance.gif",
        "gif_chibi_bocchi_panic" to "gif/rhythm-indie/chibi_bocchi_panic.gif",
        "gif_chibi_anya_heh" to "gif/meme-seasonal/chibi_anya_heh_v2.gif",
        "gif_chibi_fern_pout" to "gif/anime/chibi_fern_pout.gif",
        "gif_eboy_zerotwo_smile" to "gif/eboy-egirl/anime_zero_two_smile.gif",
        "gif_eboy_marin_smile" to "gif/eboy-egirl/anime_marin_smile.gif",
        "gif_gaming_killua_spark" to "gif/gaming/anime_killua_spark.gif",
        "gif_soft_howl_stars" to "gif/romantic-soft/anime_howl_stars.gif",
        "gif_lofi_pixel_ramen" to "gif/lofi-dreamcore/pixel_rain_ramen.gif",
        "gif_rhythm_anime_dance" to "gif/rhythm-indie/anime_dance_vibe.gif",
        "gif_soft_anime_happy" to "gif/romantic-soft/anime_happy_glow.gif",
        "gif_soft_anime_smile" to "gif/romantic-soft/anime_warm_smile.gif",
        "gif_eboy_anime_wink" to "gif/eboy-egirl/anime_star_wink.gif",
        "gif_anime_friendly_wave" to "gif/anime/anime_friendly_wave.gif",
        "gif_lofi_anime_think" to "gif/lofi-dreamcore/anime_deep_think.gif",
        "gif_soft_anime_blush" to "gif/romantic-soft/anime_shy_blush.gif",
        "gif_lofi_anime_sleep" to "gif/lofi-dreamcore/anime_midnight_sleep.gif",
        "gif_meme_anime_laugh" to "gif/meme-seasonal/anime_bright_laugh.gif",
        "gif_eboy_anime_smug" to "gif/eboy-egirl/anime_smug_grin.gif",
        "gif_goth_anime_stare" to "gif/emo-gothic/anime_intense_stare.gif",
        "gif_meme_anime_shrug" to "gif/meme-seasonal/anime_casual_shrug.gif",
        "gif_retro_anime_nod" to "gif/minimal-retro/anime_calm_nod.gif",
        "gif_gaming_anime_yeet" to "gif/gaming/anime_clutch_yeet.gif",
        "gif_retro_anime_nom" to "gif/minimal-retro/anime_cozy_nom.gif",
        "gif_cyber_anime_lurk" to "gif/cybercore/anime_shadow_lurk.gif",
        "gif_gaming_anime_gg" to "gif/gaming/anime_gg_thumbsup.gif",
        "gif_lofi_anime_bored" to "gif/lofi-dreamcore/anime_late_bored.gif",
        "gif_lofi_anime_yawn" to "gif/lofi-dreamcore/anime_sleepy_yawn.gif",
        "gif_eboy_anime_pout" to "gif/eboy-egirl/anime_cute_pout.gif",
        "gif_gaming_anime_duo" to "gif/gaming/anime_duo_highfive.gif",
        "gif_meme_anime_facepalm" to "gif/meme-seasonal/anime_tilt_facepalm.gif",
        "gif_goth_anime_tears" to "gif/emo-gothic/anime_rain_tears.gif",
        "gif_cyber_anime_dash" to "gif/cybercore/anime_neon_dash.gif",

        // High-clarity 512x512 static anime artwork PNGs (36 unique scenes)
        "anime_anya_cruise" to "anime/anime_anya_cruise_v2.png",
        "anime_frieren_forest" to "anime/anime_frieren_forest.png",
        "anime_frieren_stars" to "anime/anime_frieren_stars.png",
        "anime_ghibli_train" to "anime/anime_ghibli_train_v2.png",
        "anime_gojo_six_eyes" to "anime/anime_gojo_six_eyes.png",
        "anime_kaguya_blush" to "anime/anime_kaguya_blush.png",
        "anime_kaguya_silhouette" to "anime/anime_kaguya_silhouette.png",
        "anime_lucy_cyber_dive" to "anime/anime_lucy_cyber_dive.png",
        "anime_miku_stage" to "anime/anime_miku_stage_v2.png",
        "anime_shinkai_clouds" to "anime/anime_shinkai_clouds.png",
        "anime_shinobu_butterfly" to "anime/anime_shinobu_butterfly.png",
        "anime_sukuna_shrine" to "anime/anime_sukuna_shrine_v2.png",
        "anime_tokyo_neon_street" to "anime/anime_tokyo_neon_street.png",
        "anime_totoro_rain" to "anime/anime_totoro_rain.png",
        "anime_violet_snowfall" to "anime/anime_violet_snowfall_v2.png",
        "anime_yourname_twilight" to "anime/anime_yourname_twilight.png",
        "anime_neko_moonlight" to "anime/anime_neko_moonlight.png",
        "anime_neko_pastel" to "anime/anime_neko_pastel.png",
        "anime_neko_midnight" to "anime/anime_neko_midnight.png",
        "anime_neko_sakura" to "anime/anime_neko_sakura.png",
        "anime_neko_cyber" to "anime/anime_neko_cyber.png",
        "anime_kitsune_shrine" to "anime/anime_kitsune_shrine.png",
        "anime_kitsune_twilight" to "anime/anime_kitsune_twilight.png",
        "anime_kitsune_lantern" to "anime/anime_kitsune_lantern.png",
        "anime_kitsune_snow" to "anime/anime_kitsune_snow.png",
        "anime_kitsune_amber" to "anime/anime_kitsune_amber.png",
        "anime_starlight_girl" to "anime/anime_starlight_girl.png",
        "anime_neon_portrait" to "anime/anime_neon_portrait.png",
        "anime_velvet_night" to "anime/anime_velvet_night.png",
        "anime_dream_ribbon" to "anime/anime_dream_ribbon.png",
        "anime_studio_vibe" to "anime/anime_studio_vibe.png",
        "anime_blade_monochrome" to "anime/anime_blade_monochrome.png",
        "anime_cyber_strategist" to "anime/anime_cyber_strategist.png",
        "anime_midnight_jacket" to "anime/anime_midnight_jacket.png",
        "anime_silver_gaze" to "anime/anime_silver_gaze.png",
        "anime_quiet_coffee" to "anime/anime_quiet_coffee.png",

        // Natural 256x256 face-centered anime character portrait avatars (24 portraits)
        "avatar_kaguya_peace" to "avatar/avatar_kaguya_peace.png",
        "avatar_yachiyo_smile" to "avatar/avatar_yachiyo_smile_v2.png",
        "avatar_yachiyo_moon" to "avatar/avatar_yachiyo_moon_v2.png",
        "avatar_kaguya_catphones" to "avatar/avatar_kaguya_catphones_v2.png",
        "avatar_oshi_ai_eyes" to "avatar/avatar_oshi_ai_eyes_v2.png",
        "avatar_oshi_ai_wink" to "avatar/avatar_oshi_ai_wink.png",
        "avatar_oshi_ruby" to "avatar/avatar_oshi_ruby_v2.png",
        "avatar_bocchi_kita" to "avatar/avatar_bocchi_kita_v2.png",
        "avatar_bocchi_ryo" to "avatar/avatar_bocchi_ryo.png",
        "avatar_gojo_void" to "avatar/avatar_gojo_void.png",
        "avatar_aki_kon" to "avatar/avatar_aki_kon_v2.png",
        "avatar_kaneki_mask" to "avatar/avatar_kaneki_mask_v2.png",
        "avatar_lucy_moon" to "avatar/avatar_lucy_moon_v2.png",
        "avatar_david_cyber" to "avatar/avatar_david_cyber_v2.png",
        "avatar_makima_pastel" to "avatar/avatar_makima_pastel_v2.png",
        "avatar_frieren_soft" to "avatar/avatar_frieren_soft_v2.png",
        "avatar_shinobu_grace" to "avatar/avatar_shinobu_grace_v2.png",
        "avatar_violet_snow" to "avatar/avatar_violet_snow_v2.png",
        "avatar_totoro_cozy" to "avatar/avatar_totoro_cozy_v2.png",
        "avatar_lofi_girl" to "avatar/avatar_lofi_girl_v2.png",
        "avatar_marin_smile" to "avatar/avatar_marin_smile.png",
        "avatar_zerotwo_pink" to "avatar/avatar_zerotwo_pink.png",
        "avatar_killua_spark" to "avatar/avatar_killua_spark.png",
        "avatar_fern_calm" to "avatar/avatar_fern_calm.png"
    )

    /**
     * Backwards-compatibility redirect table for legacy saved user presets that still reference
     * retired synthetic `tpl_*` or `badge_*` keys, mapping each to an authentic non-AI hosted asset.
     */
    val legacyKeyRedirects: Map<String, String> = mapOf(
        "tpl_gaming_ranked" to "game_controller",
        "tpl_gaming_coop" to "game_retro_arcade",
        "tpl_gaming_tournament" to "game_mech_keyboard",
        "tpl_gaming_chill_rpg" to "game_rpg_dice",
        "tpl_coding" to "game_mech_keyboard",
        "tpl_coding_debug" to "game_mech_keyboard",
        "tpl_coding_ship" to "game_mech_keyboard",
        "tpl_design" to "art_oil_palette",
        "tpl_study" to "book_classic_library",
        "tpl_pomodoro" to "book_coffee_study",
        "tpl_exam_prep" to "book_open_reading",
        "tpl_reading" to "book_open_reading",
        "tpl_music" to "music_vinyl_turntable",
        "tpl_lofi_beats" to "music_vinyl_turntable",
        "tpl_drive" to "music_cassette_tape",
        "tpl_podcast" to "music_analog_synth",
        "tpl_rain" to "art_moonlight_sea",
        "tpl_cinema" to "film_movie_theater",
        "tpl_anime_binge" to "anime_yourname_twilight",
        "tpl_night_owl" to "art_starry_night",
        "tpl_stargaze" to "art_starry_night",
        "tpl_work_focus" to "book_classic_library",
        "tpl_work_meeting" to "book_coffee_study",
        "tpl_work_writing" to "book_vintage_typewriter",
        "tpl_afk_short" to "book_coffee_study",
        "tpl_coffee" to "book_coffee_study",
        "tpl_cooking" to "book_coffee_study",
        "tpl_workout" to "music_concert_stage",
        "tpl_travel" to "art_great_wave",
        "tpl_chill" to "art_impressionist_garden",
        "tpl_cozy" to "book_cozy_bookshop",
        "tpl_cyberpunk" to "game_retro_arcade",
        "tpl_minimal" to "book_vintage_typewriter",
        "tpl_badge_party" to "small_controller",
        "tpl_badge_timer" to "small_coffee_cup",
        "tpl_badge_audio" to "small_vinyl",
        "tpl_creative_art" to "art_oil_palette",
        "tpl_creative_video" to "film_cinema_projector",
        "tpl_creative_3d" to "film_clapperboard",
        "tpl_creative_beats" to "music_analog_synth",
        "tpl_comp_scrims" to "game_controller",
        "tpl_comp_speedrun" to "game_retro_handheld",
        "tpl_minimal_dnd" to "small_moon_night",
        "tpl_minimal_silent" to "small_moon_night",
        "tpl_chill_tea" to "small_coffee_cup",
        "tpl_badge_code" to "small_headphones",
        "badge_live_pulse" to "small_headphones",
        "badge_moon_crescent" to "small_moon_night",
        "badge_star_sparkle" to "small_moon_night",
        "badge_heart_neon" to "small_coffee_cup",
        "badge_sakura_petal" to "small_open_book",
        "badge_headset_glow" to "small_headphones",
        "badge_gamepad_rgb" to "small_controller",
        "badge_crown_gold" to "small_chess_knight",
        "badge_katana_crimson" to "small_controller",
        "badge_cyber_bolt" to "small_cassette",
        "badge_coffee_cozy" to "small_coffee_cup",
        "badge_vinyl_lofi" to "small_vinyl",
        "badge_torii_red" to "small_palette",
        "badge_ghost_cute" to "small_moon_night"
    )

    val supportedKeys: Set<String> = emptySet()

    val builtInHostedAnimatedKeys: Set<String> = builtInHostedPaths
        .filterValues { it.endsWith(".gif") || it.endsWith(".webp") || it.endsWith(".avif") }
        .keys

    /** Curated non-anime photography details + face-centered anime avatars + close-up mini-GIFs for Studio's Small Picture picker. */
    val curatedSmallPictureKeys: List<String> = listOf(
        "small_controller",
        "small_vinyl",
        "small_piano",
        "small_guitar",
        "small_palette",
        "small_film_reel",
        "small_open_book",
        "small_coffee_cup",
        "small_chess_knight",
        "small_headphones",
        "small_cassette",
        "small_moon_night",
        "small_camera_lens",
        "small_dice",
        "small_fountain_pen",
        "small_violin",
        "gif_chibi_bocchi_panic",
        "gif_chibi_anya_heh",
        "gif_chibi_fern_pout",
        "gif_rhythm_pastel_chibi",
        "gif_eboy_makima_pop",
        "gif_eboy_zerotwo_smile",
        "gif_eboy_marin_smile",
        "gif_gaming_killua_spark",
        "gif_eboy_oshi_ai_wink",
        "gif_eboy_anime_wink",
        "gif_eboy_anime_smug",
        "gif_eboy_anime_pout",
        "gif_soft_anime_blush",
        "gif_gaming_anime_gg",
        "gif_meme_anime_laugh",
        "gif_anime_cpk_kaguya_peace",
        "gif_rhythm_kita_sparkle",
        "gif_meme_ryo_weeds",
        "avatar_yachiyo_smile",
        "avatar_kaguya_peace",
        "avatar_kaguya_catphones",
        "avatar_yachiyo_moon",
        "avatar_marin_smile",
        "avatar_zerotwo_pink",
        "avatar_killua_spark",
        "avatar_fern_calm",
        "avatar_oshi_ai_eyes",
        "avatar_oshi_ai_wink",
        "avatar_oshi_ruby",
        "avatar_bocchi_kita",
        "avatar_bocchi_ryo",
        "avatar_gojo_void",
        "avatar_aki_kon",
        "avatar_kaneki_mask",
        "avatar_lucy_moon",
        "avatar_david_cyber",
        "avatar_makima_pastel",
        "avatar_frieren_soft",
        "avatar_shinobu_grace",
        "avatar_violet_snow",
        "avatar_totoro_cozy",
        "avatar_lofi_girl"
    )

    /** Curated static scenes (museum art, photography for game/music/film/books, and anime illustrations) for Studio's Static picker. */
    val curatedStaticAnimeKeys: List<String> = builtInHostedPaths.keys
        .filter {
            it.startsWith("art_") ||
                it.startsWith("game_") ||
                it.startsWith("music_") ||
                it.startsWith("film_") ||
                it.startsWith("book_") ||
                it.startsWith("anime_")
        }

    fun normalizeKey(rawKey: String): String = rawKey.trim().lowercase(Locale.ROOT)

    fun isBuiltInArtworkKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() && clean in legacyKeyRedirects
    }

    fun isBuiltInHostedKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() && (clean in builtInHostedPaths || clean in legacyKeyRedirects)
    }

    fun isBuiltInAnimatedKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() && clean in builtInHostedAnimatedKeys
    }

    fun isKnownPublicArtworkKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() &&
            (clean in builtInHostedPaths || clean in legacyKeyRedirects || dynamicMappings.containsKey(clean))
    }

    fun isValidHostedAssetUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith(BASE_URL) || trimmed.length > DISCORD_ASSET_URL_MAX) return false
        if (trimmed.any { it.isWhitespace() || it.isISOControl() } || trimmed.contains("..") || trimmed.contains('@') || trimmed.contains('?') || trimmed.contains('#')) {
            return false
        }
        val relPath = trimmed.removePrefix(BASE_URL)
        return !relPath.contains("//") && safeRelPathRegex.matches(relPath)
    }

    /**
     * Replaces dynamic manifest artwork mappings with validated key -> hosted URL pairs.
     * Rejects synthetic `tpl_*` / `badge_*` keys, traversal paths, and non-allowlisted hosts.
     */
    fun registerDynamicEntries(entries: Map<String, String>): Int {
        val validated = LinkedHashMap<String, String>()
        for ((rawKey, rawUrl) in entries) {
            val cleanKey = normalizeKey(rawKey)
            val cleanUrl = rawUrl.trim()
            if (cleanKey in legacyKeyRedirects) continue
            if (!safeKeyRegex.matches(cleanKey)) continue
            if (!isValidHostedAssetUrl(cleanUrl)) continue
            validated[cleanKey] = cleanUrl
        }
        dynamicMappings.clear()
        dynamicMappings.putAll(validated)
        dynamicVersionCounter.incrementAndGet()
        return validated.size
    }

    fun clearDynamicEntries() {
        dynamicMappings.clear()
        dynamicVersionCounter.incrementAndGet()
    }

    fun dynamicKeys(): Set<String> = dynamicMappings.keys.toSet()

    fun resolveDynamicPublicUrl(rawKey: String): String? {
        val clean = normalizeKey(rawKey)
        if (clean.isEmpty()) return null
        val target = legacyKeyRedirects[clean] ?: clean
        return dynamicMappings[target] ?: builtInHostedPaths[target]?.let { "$BASE_URL$it" }
    }

    fun resolvePublicUrl(rawKey: String): String? {
        val clean = normalizeKey(rawKey)
        if (clean.isEmpty()) return null
        val target = legacyKeyRedirects[clean] ?: clean
        dynamicMappings[target]?.let { return it }
        return builtInHostedPaths[target]?.let { "$BASE_URL$it" }
    }
}
