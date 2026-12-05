package phaindcrd.presenceforge.engine

import java.util.Locale

/**
 * Resolves the 46 built-in PresenceForge template artwork keys (`tpl_*`) to their public
 * GitHub Pages PNG URLs at the Discord Social SDK payload boundary.
 *
 * - Keeps `ActivityModel` fields untouched (`tpl_*` keys stay as-is in app state & presets).
 * - Only maps the exact 46 known built-in artwork keys; unknown keys (even starting with `tpl_`)
 *   return `null` so `DiscordAssetSanitizer` preserves normal Discord Portal key behavior.
 */
object BuiltInArtworkUrlResolver {
    const val BASE_URL = "https://phaindcrd.github.io/PresenceForge-assets/assets/"

    val supportedKeys: Set<String> = linkedSetOf(
        "tpl_gaming_ranked",
        "tpl_gaming_coop",
        "tpl_gaming_tournament",
        "tpl_gaming_chill_rpg",
        "tpl_coding",
        "tpl_coding_debug",
        "tpl_coding_ship",
        "tpl_design",
        "tpl_study",
        "tpl_pomodoro",
        "tpl_exam_prep",
        "tpl_reading",
        "tpl_music",
        "tpl_lofi_beats",
        "tpl_drive",
        "tpl_podcast",
        "tpl_rain",
        "tpl_cinema",
        "tpl_anime_binge",
        "tpl_night_owl",
        "tpl_stargaze",
        "tpl_work_focus",
        "tpl_work_meeting",
        "tpl_work_writing",
        "tpl_afk_short",
        "tpl_coffee",
        "tpl_cooking",
        "tpl_workout",
        "tpl_travel",
        "tpl_chill",
        "tpl_cozy",
        "tpl_cyberpunk",
        "tpl_minimal",
        "tpl_badge_party",
        "tpl_badge_timer",
        "tpl_badge_audio",
        "tpl_creative_art",
        "tpl_creative_video",
        "tpl_creative_3d",
        "tpl_creative_beats",
        "tpl_comp_scrims",
        "tpl_comp_speedrun",
        "tpl_minimal_dnd",
        "tpl_minimal_silent",
        "tpl_chill_tea",
        "tpl_badge_code"
    )

    fun normalizeKey(rawKey: String): String = rawKey.trim().lowercase(Locale.ROOT)

    fun isBuiltInArtworkKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() && clean in supportedKeys
    }

    fun resolvePublicUrl(rawKey: String): String? {
        val clean = normalizeKey(rawKey)
        return if (clean in supportedKeys) "$BASE_URL$clean.png" else null
    }
}
