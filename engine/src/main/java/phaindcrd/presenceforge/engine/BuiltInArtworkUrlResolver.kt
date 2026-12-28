package phaindcrd.presenceforge.engine

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves the 46 built-in PresenceForge template artwork keys (`tpl_*`) and any validated
 * dynamic artwork entries loaded from `Phaindcrd/PresenceForge-assets/manifest.json` to their
 * public GitHub Pages HTTPS URLs at the Discord Social SDK payload boundary.
 *
 * - Keeps `ActivityModel` fields untouched (`tpl_*` and manifest keys stay as-is in app state & presets).
 * - Built-in 46 PNG keys are immutable and cannot be overridden by dynamic manifest registrations.
 * - Unknown keys (even starting with `tpl_` or `gif_`) return `null` so `DiscordAssetSanitizer`
 *   preserves normal Discord Developer Portal key behavior without inventing URLs.
 */
object BuiltInArtworkUrlResolver {
    const val BASE_URL = "https://phaindcrd.github.io/PresenceForge-assets/assets/"
    const val MANIFEST_URL = "https://phaindcrd.github.io/PresenceForge-assets/manifest.json"
    private const val DISCORD_ASSET_URL_MAX = 300

    private val safeKeyRegex = Regex("^[a-z0-9][a-z0-9_-]{1,63}$")
    private val safeRelPathRegex = Regex("^[a-z0-9][a-z0-9/_-]*\\.(png|gif|webp|avif)$")
    private val dynamicMappings = ConcurrentHashMap<String, String>()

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

    /**
     * Verified public animated GIFs and owner-uploaded artwork hosted directly in
     * `Phaindcrd/PresenceForge-assets` (GitHub Pages). Pre-registered so curated GIF presets
     * resolve immediately offline/on cold start without waiting for `manifest.json` sync, while
     * `dynamicMappings` remains able to load future manifest additions without app updates.
     */
    val builtInHostedPaths: Map<String, String> = linkedMapOf(
        // Cosmic Princess Kaguya! (超かぐや姫！) collection
        "gif_anime_cpk_kaguya_peace" to "gif/anime/cpk_kaguya_peace.gif",
        "gif_anime_cpk_yachiyo_bridge" to "gif/anime/cpk_yachiyo_bridge.gif",
        "gif_anime_cpk_yachiyo_night" to "gif/anime/cpk_yachiyo_night.gif",
        "gif_anime_cpk_yachiyo_moonlight" to "gif/anime/cpk_yachiyo_moonlight.gif",
        "gif_eboy_cpk_kaguya_catphones" to "gif/eboy-egirl/cpk_kaguya_catphones.gif",
        "gif_cyber_cpk_kaguya_stage" to "gif/cybercore/cpk_kaguya_stage.gif",
        "gif_soft_cpk_yachiyo_jellyfish" to "gif/romantic-soft/cpk_yachiyo_jellyfish.gif",
        "cpk_yachiyo_torii" to "cpk_yachiyo_torii.png",
        "cpk_yachiyo_mendako" to "cpk_yachiyo_mendako.png",
        // Curated aesthetic anime GIF collection
        "gif_soft_frieren_petals" to "gif/romantic-soft/frieren_blue_petals.gif",
        "gif_soft_sakura_rain" to "gif/romantic-soft/sakura_rain_petals.gif",
        "gif_anime_oshi_ruby" to "gif/anime/oshi_ruby_starlight.gif",
        "gif_gaming_gojo_void" to "gif/gaming/gojo_unlimited_void.gif",
        "gif_gaming_anime_controller" to "gif/gaming/anime_gamer_controller.gif",
        "gif_cyber_neon_car" to "gif/cybercore/cyberpunk_neon_car.gif",
        "gif_cyber_edgerunners" to "gif/cybercore/edgerunners_david.gif",
        "gif_lofi_purple_rain" to "gif/lofi-dreamcore/lofi_purple_rain_city.gif",
        "gif_lofi_90s_night_drive" to "gif/lofi-dreamcore/retro_90s_night_drive.gif",
        "gif_rhythm_bocchi_guitar" to "gif/rhythm-indie/bocchi_guitar_solo.gif",
        "gif_goth_crimson_rain" to "gif/emo-gothic/anime_crimson_rain.gif"
    )

    val builtInHostedAnimatedKeys: Set<String> = builtInHostedPaths
        .filterValues { it.endsWith(".gif") || it.endsWith(".webp") || it.endsWith(".avif") }
        .keys

    fun normalizeKey(rawKey: String): String = rawKey.trim().lowercase(Locale.ROOT)

    fun isBuiltInArtworkKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() && clean in supportedKeys
    }

    fun isBuiltInHostedKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() && clean in builtInHostedPaths
    }

    fun isBuiltInAnimatedKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() && clean in builtInHostedAnimatedKeys
    }

    fun isKnownPublicArtworkKey(rawKey: String): Boolean {
        val clean = normalizeKey(rawKey)
        return clean.isNotEmpty() &&
            (clean in supportedKeys || clean in builtInHostedPaths || dynamicMappings.containsKey(clean))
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
     * Built-in 46 PNG keys are never overwritten; invalid keys or non-allowlisted URLs are ignored.
     * Returns the number of accepted dynamic mappings.
     */
    fun registerDynamicEntries(entries: Map<String, String>): Int {
        val validated = LinkedHashMap<String, String>()
        for ((rawKey, rawUrl) in entries) {
            val cleanKey = normalizeKey(rawKey)
            val cleanUrl = rawUrl.trim()
            if (cleanKey in supportedKeys) continue
            if (!safeKeyRegex.matches(cleanKey)) continue
            if (!isValidHostedAssetUrl(cleanUrl)) continue
            validated[cleanKey] = cleanUrl
        }
        dynamicMappings.clear()
        dynamicMappings.putAll(validated)
        return validated.size
    }

    fun clearDynamicEntries() {
        dynamicMappings.clear()
    }

    fun dynamicKeys(): Set<String> = dynamicMappings.keys.toSet()

    fun resolveDynamicPublicUrl(rawKey: String): String? {
        val clean = normalizeKey(rawKey)
        if (clean.isEmpty() || clean in supportedKeys) return null
        return dynamicMappings[clean] ?: builtInHostedPaths[clean]?.let { "$BASE_URL$it" }
    }

    fun resolvePublicUrl(rawKey: String): String? {
        val clean = normalizeKey(rawKey)
        if (clean.isEmpty()) return null
        if (clean in supportedKeys) return "$BASE_URL$clean.png"
        builtInHostedPaths[clean]?.let { return "$BASE_URL$it" }
        return dynamicMappings[clean]
    }
}
