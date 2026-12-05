package phaindcrd.presenceforge.domain

import androidx.annotation.DrawableRes
import phaindcrd.presenceforge.R
import java.util.Locale

/**
 * Resolves built-in preset template asset keys (e.g. `tpl_gaming_ranked`, `tpl_badge_party`)
 * to their bundled local drawable previews while keeping the exact lowercase asset key inside
 * `ActivityModel.largeImage` / `smallImage`.
 *
 * IMPORTANT Discord Rich Presence SDK limitation:
 * Bundled Android drawables only render inside PresenceForge's local preview. For Discord to
 * display an image on a real user profile, the key must either be uploaded under the user's
 * own Discord Developer Portal Application (Rich Presence -> Art Assets) or replaced with a
 * direct public `https://` image URL.
 */
object TemplateArtworkResolver {
    private val keyToDrawable: Map<String, Int> = mapOf(
        "tpl_gaming_ranked" to R.drawable.tpl_gaming_ranked,
        "tpl_gaming_coop" to R.drawable.tpl_gaming_coop,
        "tpl_gaming_tournament" to R.drawable.tpl_gaming_tournament,
        "tpl_gaming_chill_rpg" to R.drawable.tpl_gaming_chill_rpg,
        "tpl_coding" to R.drawable.tpl_coding,
        "tpl_coding_debug" to R.drawable.tpl_coding_debug,
        "tpl_coding_ship" to R.drawable.tpl_coding_ship,
        "tpl_design" to R.drawable.tpl_design,
        "tpl_study" to R.drawable.tpl_study,
        "tpl_pomodoro" to R.drawable.tpl_pomodoro,
        "tpl_exam_prep" to R.drawable.tpl_exam_prep,
        "tpl_reading" to R.drawable.tpl_reading,
        "tpl_music" to R.drawable.tpl_music,
        "tpl_lofi_beats" to R.drawable.tpl_lofi_beats,
        "tpl_drive" to R.drawable.tpl_drive,
        "tpl_podcast" to R.drawable.tpl_podcast,
        "tpl_rain" to R.drawable.tpl_rain,
        "tpl_cinema" to R.drawable.tpl_cinema,
        "tpl_anime_binge" to R.drawable.tpl_anime_binge,
        "tpl_night_owl" to R.drawable.tpl_night_owl,
        "tpl_stargaze" to R.drawable.tpl_stargaze,
        "tpl_work_focus" to R.drawable.tpl_work_focus,
        "tpl_work_meeting" to R.drawable.tpl_work_meeting,
        "tpl_work_writing" to R.drawable.tpl_work_writing,
        "tpl_afk_short" to R.drawable.tpl_afk_short,
        "tpl_coffee" to R.drawable.tpl_coffee,
        "tpl_cooking" to R.drawable.tpl_cooking,
        "tpl_workout" to R.drawable.tpl_workout,
        "tpl_travel" to R.drawable.tpl_travel,
        "tpl_chill" to R.drawable.tpl_chill,
        "tpl_cozy" to R.drawable.tpl_cozy,
        "tpl_cyberpunk" to R.drawable.tpl_cyberpunk,
        "tpl_minimal" to R.drawable.tpl_minimal,
        "tpl_badge_party" to R.drawable.tpl_badge_party,
        "tpl_badge_timer" to R.drawable.tpl_badge_timer,
        "tpl_badge_audio" to R.drawable.tpl_badge_audio,
        "tpl_creative_art" to R.drawable.tpl_creative_art,
        "tpl_creative_video" to R.drawable.tpl_creative_video,
        "tpl_creative_3d" to R.drawable.tpl_creative_3d,
        "tpl_creative_beats" to R.drawable.tpl_creative_beats,
        "tpl_comp_scrims" to R.drawable.tpl_comp_scrims,
        "tpl_comp_speedrun" to R.drawable.tpl_comp_speedrun,
        "tpl_minimal_dnd" to R.drawable.tpl_minimal_dnd,
        "tpl_minimal_silent" to R.drawable.tpl_minimal_silent,
        "tpl_chill_tea" to R.drawable.tpl_chill_tea,
        "tpl_badge_code" to R.drawable.tpl_badge_code
    )

    @DrawableRes
    fun resolveDrawableRes(rawKey: String): Int? {
        val clean = rawKey.trim().lowercase(Locale.ROOT)
        if (clean.isEmpty()) return null
        return keyToDrawable[clean]
    }

    fun isBundledTemplateKey(rawKey: String): Boolean = resolveDrawableRes(rawKey) != null
}
