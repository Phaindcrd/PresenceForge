package phaindcrd.presenceforge.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import phaindcrd.presenceforge.domain.PresenceTextStyle
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.AppFontFamily
import phaindcrd.presenceforge.ui.theme.ThemeMode
import java.io.IOException

private val Context.dataStore by preferencesDataStore(
    name = "presenceforge_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

@Immutable
data class CustomizationPrefs(
    val globalUiScalePct: Int = DEFAULT_UI_SCALE_PCT,      // 0..200%, default 100%
    val globalCornerRadiusDp: Int = DEFAULT_CORNER_DP,     // 0..28dp, default 14dp
    val previewTextStyleKey: String = PresenceTextStyle.REGULAR.name
) {
    val clampedUiScalePct: Int get() = globalUiScalePct.coerceIn(MIN_UI_SCALE_PCT, MAX_UI_SCALE_PCT)
    val clampedCornerDp: Int get() = globalCornerRadiusDp.coerceIn(MIN_CORNER_DP, MAX_CORNER_DP)
    val previewTextStyle: PresenceTextStyle get() = PresenceTextStyle.fromKey(previewTextStyleKey)

    /**
     * Maps user-selected 0..200% Global UI Scale onto a safe, usable multiplier around the
     * refined compact baseline (`BASELINE_DENSITY_FACTOR = 0.90f` at 100%).
     * - 0%   -> safe minimum visual floor (0.72x baseline) so UI never disappears or locks out Settings.
     * - 100% -> 1.00x refined compact baseline (0.90x raw device density).
     * - 200% -> 1.36x refined compact baseline so layouts stay readable without clipping controls.
     */
    val userScaleMultiplier: Float
        get() = computeUserScaleMultiplier(clampedUiScalePct)

    val effectiveDensityMultiplier: Float
        get() = BASELINE_DENSITY_FACTOR * userScaleMultiplier

    companion object {
        const val MIN_UI_SCALE_PCT = 0
        const val DEFAULT_UI_SCALE_PCT = 100
        const val MAX_UI_SCALE_PCT = 200

        const val MIN_CORNER_DP = 0
        const val DEFAULT_CORNER_DP = 14
        const val MAX_CORNER_DP = 28

        /** Compact refined baseline applied at 100% Global UI Scale (distinct from user scale %). */
        const val BASELINE_DENSITY_FACTOR = 0.90f
        const val SAFE_MIN_USER_MULTIPLIER = 0.72f
        const val SAFE_MAX_USER_MULTIPLIER = 1.36f

        fun computeUserScaleMultiplier(scalePct: Int): Float {
            val pct = scalePct.coerceIn(MIN_UI_SCALE_PCT, MAX_UI_SCALE_PCT)
            return if (pct <= DEFAULT_UI_SCALE_PCT) {
                val frac = pct / DEFAULT_UI_SCALE_PCT.toFloat()
                SAFE_MIN_USER_MULTIPLIER + frac * (1.0f - SAFE_MIN_USER_MULTIPLIER)
            } else {
                val frac = (pct - DEFAULT_UI_SCALE_PCT) / (MAX_UI_SCALE_PCT - DEFAULT_UI_SCALE_PCT).toFloat()
                1.0f + frac * (SAFE_MAX_USER_MULTIPLIER - 1.0f)
            }
        }
    }
}

@Immutable
data class PersistedAutomationPrefs(
    val enabled: Boolean = false,
    val nowPlayingEnabled: Boolean = false,
    val nowPlayingDefaultImage: String = "",
    val rotationPresetIds: List<Long> = emptyList(),
    val rotationIntervalSec: Long = 60L,
    val fallbackPolicyKey: String = "KEEP_CURRENT",
    val fallbackPresetId: Long = 0L
)

@Immutable
data class LinkedDiscordAccountPrefs(
    val appId: Long = 0L,
    val displayName: String = "",
    val username: String = "",
    val userId: String = "",
    val avatarUrl: String = ""
) {
    fun toConnectedUserForApp(currentAppId: Long): phaindcrd.presenceforge.engine.ConnectedDiscordUser? {
        if (currentAppId <= 0L || appId != currentAppId) return null
        if (displayName.isBlank() && username.isBlank()) return null
        return phaindcrd.presenceforge.engine.ConnectedDiscordUser(
            displayName = displayName,
            username = username,
            userId = userId,
            avatarUrl = avatarUrl
        )
    }
}

@Immutable
data class UserPrefs(
    val appId: Long = DEFAULT_APP_ID,
    val useRealSdk: Boolean = DiscordSdkAndroidBridge.isSdkBundled,
    val showRichPresence: Boolean = false,
    val restoreOnBoot: Boolean = false,
    val lastActivityJson: String = "",
    val lastPublishedSourceJson: String = "",
    val languageTag: String = "en",
    val themeModeKey: String = ThemeMode.SYSTEM.name,
    val colorThemeKey: String = AppColorTheme.AMOLED_BLACK.name,
    val fontFamilyKey: String = AppFontFamily.NUNITO.name,
    val refreshRateHz: Int = 0,
    val customization: CustomizationPrefs = CustomizationPrefs(),
    val automation: PersistedAutomationPrefs = PersistedAutomationPrefs(),
    val favoriteTemplateIds: Set<String> = emptySet(),
    val linkedDiscordAccount: LinkedDiscordAccountPrefs = LinkedDiscordAccountPrefs(),
    val schedulerHistoryJson: String = ""
) {
    val activeLinkedDiscordUser: phaindcrd.presenceforge.engine.ConnectedDiscordUser?
        get() = linkedDiscordAccount.toConnectedUserForApp(appId)

    companion object { const val DEFAULT_APP_ID = 0L }
}

class AppPreferences(private val context: Context) {
    private val keyAppId = longPreferencesKey("app_id")
    private val keyUseRealSdk = booleanPreferencesKey("use_real_sdk")
    private val keyShowRichPresence = booleanPreferencesKey("show_rich_presence")
    private val keyRestoreOnBoot = booleanPreferencesKey("restore_on_boot")
    private val keyLastActivity = stringPreferencesKey("last_activity_json")
    private val keyLastPublishedSource = stringPreferencesKey("last_published_source_json")
    private val keyLanguage = stringPreferencesKey("language_tag")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyColorTheme = stringPreferencesKey("color_theme")
    private val keyFontFamily = stringPreferencesKey("font_family")
    private val keyRefreshRate = intPreferencesKey("refresh_rate_hz")

    private val keyGlobalUiScale = intPreferencesKey("cust_global_ui_scale_pct")
    private val keyGlobalCorner = intPreferencesKey("cust_global_corner_dp")
    private val keyPreviewTextStyle = stringPreferencesKey("cust_preview_text_style")
    private val keyFavoriteTemplates = stringSetPreferencesKey("favorite_template_ids")

    private val keyLinkedAppId = longPreferencesKey("linked_discord_app_id")
    private val keyLinkedDisplayName = stringPreferencesKey("linked_discord_display_name")
    private val keyLinkedUsername = stringPreferencesKey("linked_discord_username")
    private val keyLinkedUserId = stringPreferencesKey("linked_discord_user_id")
    private val keyLinkedAvatarUrl = stringPreferencesKey("linked_discord_avatar_url")

    private val keyAutoEnabled = booleanPreferencesKey("auto_enabled")
    private val keyAutoNowPlaying = booleanPreferencesKey("auto_now_playing")
    private val keyAutoNowPlayingImg = stringPreferencesKey("auto_now_playing_img")
    private val keyAutoRotationIds = stringPreferencesKey("auto_rotation_ids")
    private val keyAutoRotationSec = longPreferencesKey("auto_rotation_sec")
    private val keyAutoFallbackPolicy = stringPreferencesKey("auto_fallback_policy")
    private val keyAutoFallbackPresetId = longPreferencesKey("auto_fallback_preset_id")
    private val keySchedulerHistory = stringPreferencesKey("auto_scheduler_history_json")

    val prefs: Flow<UserPrefs> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { d ->
            val rotIds = d[keyAutoRotationIds]
                .orEmpty()
                .split(',')
                .mapNotNull { it.trim().toLongOrNull() }
                .filter { it > 0L }
                .distinct()
            UserPrefs(
                appId = d[keyAppId] ?: UserPrefs.DEFAULT_APP_ID,
                useRealSdk = d[keyUseRealSdk] ?: DiscordSdkAndroidBridge.isSdkBundled,
                showRichPresence = d[keyShowRichPresence] ?: false,
                restoreOnBoot = d[keyRestoreOnBoot] ?: false,
                lastActivityJson = d[keyLastActivity].orEmpty(),
                lastPublishedSourceJson = d[keyLastPublishedSource].orEmpty(),
                languageTag = d[keyLanguage] ?: "en",
                themeModeKey = d[keyThemeMode] ?: ThemeMode.SYSTEM.name,
                colorThemeKey = d[keyColorTheme] ?: AppColorTheme.AMOLED_BLACK.name,
                fontFamilyKey = d[keyFontFamily] ?: AppFontFamily.NUNITO.name,
                refreshRateHz = d[keyRefreshRate] ?: 0,
                customization = CustomizationPrefs(
                    globalUiScalePct = (d[keyGlobalUiScale] ?: CustomizationPrefs.DEFAULT_UI_SCALE_PCT)
                        .coerceIn(CustomizationPrefs.MIN_UI_SCALE_PCT, CustomizationPrefs.MAX_UI_SCALE_PCT),
                    globalCornerRadiusDp = (d[keyGlobalCorner] ?: CustomizationPrefs.DEFAULT_CORNER_DP)
                        .coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP),
                    previewTextStyleKey = PresenceTextStyle.fromKey(d[keyPreviewTextStyle] ?: PresenceTextStyle.REGULAR.name).name
                ),
                automation = PersistedAutomationPrefs(
                    enabled = d[keyAutoEnabled] ?: false,
                    nowPlayingEnabled = d[keyAutoNowPlaying] ?: false,
                    nowPlayingDefaultImage = d[keyAutoNowPlayingImg].orEmpty(),
                    rotationPresetIds = rotIds,
                    rotationIntervalSec = (d[keyAutoRotationSec] ?: 60L).coerceIn(20L, 600L),
                    fallbackPolicyKey = d[keyAutoFallbackPolicy] ?: "KEEP_CURRENT",
                    fallbackPresetId = d[keyAutoFallbackPresetId] ?: 0L
                ),
                favoriteTemplateIds = d[keyFavoriteTemplates].orEmpty(),
                linkedDiscordAccount = LinkedDiscordAccountPrefs(
                    appId = d[keyLinkedAppId] ?: 0L,
                    displayName = d[keyLinkedDisplayName].orEmpty(),
                    username = d[keyLinkedUsername].orEmpty(),
                    userId = d[keyLinkedUserId].orEmpty(),
                    avatarUrl = d[keyLinkedAvatarUrl].orEmpty()
                ),
                schedulerHistoryJson = d[keySchedulerHistory].orEmpty()
            )
        }
        .distinctUntilChanged()

    suspend fun toggleFavoriteTemplate(templateId: String) {
        val clean = templateId.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { d ->
            val current = d[keyFavoriteTemplates].orEmpty().toMutableSet()
            if (!current.add(clean)) current.remove(clean)
            d[keyFavoriteTemplates] = current
        }
    }

    suspend fun setLinkedDiscordAccount(appId: Long, user: phaindcrd.presenceforge.engine.ConnectedDiscordUser) {
        context.dataStore.edit { d ->
            d[keyLinkedAppId] = appId.coerceAtLeast(0L)
            d[keyLinkedDisplayName] = sanitizeDisplayName(user.displayName)
            d[keyLinkedUsername] = sanitizeDisplayName(user.username)
            d[keyLinkedUserId] = user.userId.trim().take(32)
            d[keyLinkedAvatarUrl] = user.avatarUrl.trim().take(300)
        }
    }

    suspend fun clearLinkedDiscordAccount() {
        context.dataStore.edit { d ->
            d.remove(keyLinkedAppId)
            d.remove(keyLinkedDisplayName)
            d.remove(keyLinkedUsername)
            d.remove(keyLinkedUserId)
            d.remove(keyLinkedAvatarUrl)
        }
    }

    suspend fun setAppId(appId: Long) {
        val safeId = appId.coerceAtLeast(0L)
        context.dataStore.edit { d ->
            val prevId = d[keyAppId] ?: UserPrefs.DEFAULT_APP_ID
            d[keyAppId] = safeId
            if (prevId != safeId && (d[keyLinkedAppId] ?: 0L) != safeId) {
                d.remove(keyLinkedAppId)
                d.remove(keyLinkedDisplayName)
                d.remove(keyLinkedUsername)
                d.remove(keyLinkedUserId)
                d.remove(keyLinkedAvatarUrl)
            }
        }
    }
    suspend fun setUseRealSdk(useReal: Boolean) { context.dataStore.edit { it[keyUseRealSdk] = useReal } }
    suspend fun setShowRichPresence(show: Boolean) { context.dataStore.edit { it[keyShowRichPresence] = show } }
    suspend fun setRestoreOnBoot(enabled: Boolean) { context.dataStore.edit { it[keyRestoreOnBoot] = enabled } }
    suspend fun setLastActivityJson(raw: String) {
        if (raw.length <= MAX_LAST_ACTIVITY_CHARS) {
            context.dataStore.edit { it[keyLastActivity] = raw }
        }
    }
    suspend fun setLastPublishedSourceJson(raw: String) {
        if (raw.length <= 2_048) {
            context.dataStore.edit { it[keyLastPublishedSource] = raw }
        }
    }
    suspend fun setLanguageTag(tag: String) { context.dataStore.edit { it[keyLanguage] = tag } }
    suspend fun setThemeMode(key: String) { context.dataStore.edit { it[keyThemeMode] = key } }
    suspend fun setColorTheme(key: String) { context.dataStore.edit { it[keyColorTheme] = key } }
    suspend fun setFontFamily(key: String) { context.dataStore.edit { it[keyFontFamily] = key } }
    suspend fun setRefreshRateHz(hz: Int) { context.dataStore.edit { it[keyRefreshRate] = hz.coerceAtLeast(0) } }

    suspend fun setAutomationPrefs(auto: PersistedAutomationPrefs) {
        context.dataStore.edit { d ->
            d[keyAutoEnabled] = auto.enabled
            d[keyAutoNowPlaying] = auto.nowPlayingEnabled
            d[keyAutoNowPlayingImg] = auto.nowPlayingDefaultImage.trim().take(300)
            d[keyAutoRotationIds] = auto.rotationPresetIds.filter { it > 0L }.distinct().joinToString(",")
            d[keyAutoRotationSec] = auto.rotationIntervalSec.coerceIn(20L, 600L)
            d[keyAutoFallbackPolicy] = auto.fallbackPolicyKey
            d[keyAutoFallbackPresetId] = auto.fallbackPresetId.coerceAtLeast(0L)
        }
    }

    suspend fun setSchedulerHistoryJson(raw: String) {
        if (raw.length <= 16_384) {
            context.dataStore.edit { it[keySchedulerHistory] = raw }
        }
    }

    suspend fun applySafeRestoredSettings(
        themeModeKey: String,
        colorThemeKey: String,
        fontFamilyKey: String,
        languageTag: String,
        refreshRateHz: Int,
        customization: CustomizationPrefs
    ) {
        context.dataStore.edit { d ->
            d[keyThemeMode] = ThemeMode.fromKey(themeModeKey).name
            d[keyColorTheme] = AppColorTheme.fromKey(colorThemeKey).name
            d[keyFontFamily] = AppFontFamily.fromKey(fontFamilyKey).name
            d[keyLanguage] = sanitizeLanguageTag(languageTag)
            d[keyRefreshRate] = refreshRateHz.coerceIn(0, MAX_REFRESH_RATE_HZ)
            d[keyGlobalUiScale] = customization.globalUiScalePct.coerceIn(CustomizationPrefs.MIN_UI_SCALE_PCT, CustomizationPrefs.MAX_UI_SCALE_PCT)
            d[keyGlobalCorner] = customization.globalCornerRadiusDp.coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP)
            d[keyPreviewTextStyle] = PresenceTextStyle.fromKey(customization.previewTextStyleKey).name
        }
    }

    suspend fun updateCustomization(transform: (CustomizationPrefs) -> CustomizationPrefs) {
        context.dataStore.edit { d ->
            val current = CustomizationPrefs(
                globalUiScalePct = d[keyGlobalUiScale] ?: CustomizationPrefs.DEFAULT_UI_SCALE_PCT,
                globalCornerRadiusDp = d[keyGlobalCorner] ?: CustomizationPrefs.DEFAULT_CORNER_DP,
                previewTextStyleKey = d[keyPreviewTextStyle] ?: PresenceTextStyle.REGULAR.name
            )
            val next = transform(current)
            d[keyGlobalUiScale] = next.globalUiScalePct.coerceIn(CustomizationPrefs.MIN_UI_SCALE_PCT, CustomizationPrefs.MAX_UI_SCALE_PCT)
            d[keyGlobalCorner] = next.globalCornerRadiusDp.coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP)
            d[keyPreviewTextStyle] = PresenceTextStyle.fromKey(next.previewTextStyleKey).name
        }
    }

    suspend fun resetCustomization() = updateCustomization { CustomizationPrefs() }

    companion object {
        private val whitespaceRegex = Regex("[\\r\\n\\t]+")

        val SUPPORTED_LANGUAGE_TAGS: Set<String> = setOf(
            "en", "fr", "es", "it", "pt", "ru", "hi", "lo", "km", "vi", "ja", "ko", "zh-CN"
        )

        fun sanitizeLanguageTag(raw: String): String {
            val trimmed = raw.trim()
            return SUPPORTED_LANGUAGE_TAGS.firstOrNull { it.equals(trimmed, ignoreCase = true) } ?: "en"
        }

        /**
         * Sanitizes a user-provided display name for safe, single-line presentation.
         */
        fun sanitizeDisplayName(raw: String): String =
            raw.replace(whitespaceRegex, " ")
                .trim()
                .take(MAX_DISPLAY_NAME_LEN)

        const val MAX_DISPLAY_NAME_LEN = 32
        const val MAX_REFRESH_RATE_HZ = 240
        private const val MAX_LAST_ACTIVITY_CHARS = 32_768
    }
}
