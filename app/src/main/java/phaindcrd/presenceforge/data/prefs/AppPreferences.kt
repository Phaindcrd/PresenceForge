package phaindcrd.presenceforge.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import phaindcrd.presenceforge.domain.PresenceTextStyle
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.AppFontFamily
import phaindcrd.presenceforge.ui.theme.ThemeMode

private val Context.dataStore by preferencesDataStore(name = "presenceforge_prefs")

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

data class UserPrefs(
    val appId: Long = DEFAULT_APP_ID,
    val useRealSdk: Boolean = DiscordSdkAndroidBridge.isSdkBundled,
    val showRichPresence: Boolean = false,
    val restoreOnBoot: Boolean = false,
    val lastActivityJson: String = "",
    val languageTag: String = "en",
    val themeModeKey: String = ThemeMode.SYSTEM.name,
    val colorThemeKey: String = AppColorTheme.AMOLED_BLACK.name,
    val fontFamilyKey: String = AppFontFamily.INTER.name,
    val refreshRateHz: Int = 0,
    val customization: CustomizationPrefs = CustomizationPrefs()
) {
    companion object { const val DEFAULT_APP_ID = 0L }
}

class AppPreferences(private val context: Context) {
    private val keyAppId = longPreferencesKey("app_id")
    private val keyUseRealSdk = booleanPreferencesKey("use_real_sdk")
    private val keyShowRichPresence = booleanPreferencesKey("show_rich_presence")
    private val keyRestoreOnBoot = booleanPreferencesKey("restore_on_boot")
    private val keyLastActivity = stringPreferencesKey("last_activity_json")
    private val keyLanguage = stringPreferencesKey("language_tag")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyColorTheme = stringPreferencesKey("color_theme")
    private val keyFontFamily = stringPreferencesKey("font_family")
    private val keyRefreshRate = intPreferencesKey("refresh_rate_hz")

    private val keyGlobalUiScale = intPreferencesKey("cust_global_ui_scale_pct")
    private val keyGlobalCorner = intPreferencesKey("cust_global_corner_dp")
    private val keyPreviewTextStyle = stringPreferencesKey("cust_preview_text_style")

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { d ->
        UserPrefs(
            appId = d[keyAppId] ?: UserPrefs.DEFAULT_APP_ID,
            useRealSdk = d[keyUseRealSdk] ?: DiscordSdkAndroidBridge.isSdkBundled,
            showRichPresence = d[keyShowRichPresence] ?: false,
            restoreOnBoot = d[keyRestoreOnBoot] ?: false,
            lastActivityJson = d[keyLastActivity].orEmpty(),
            languageTag = d[keyLanguage] ?: "en",
            themeModeKey = d[keyThemeMode] ?: ThemeMode.SYSTEM.name,
            colorThemeKey = d[keyColorTheme] ?: AppColorTheme.AMOLED_BLACK.name,
            fontFamilyKey = d[keyFontFamily] ?: AppFontFamily.INTER.name,
            refreshRateHz = d[keyRefreshRate] ?: 0,
            customization = CustomizationPrefs(
                globalUiScalePct = (d[keyGlobalUiScale] ?: CustomizationPrefs.DEFAULT_UI_SCALE_PCT)
                    .coerceIn(CustomizationPrefs.MIN_UI_SCALE_PCT, CustomizationPrefs.MAX_UI_SCALE_PCT),
                globalCornerRadiusDp = (d[keyGlobalCorner] ?: CustomizationPrefs.DEFAULT_CORNER_DP)
                    .coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP),
                previewTextStyleKey = PresenceTextStyle.fromKey(d[keyPreviewTextStyle] ?: PresenceTextStyle.REGULAR.name).name
            )
        )
    }

    suspend fun setAppId(appId: Long) { context.dataStore.edit { it[keyAppId] = appId } }
    suspend fun setUseRealSdk(useReal: Boolean) { context.dataStore.edit { it[keyUseRealSdk] = useReal } }
    suspend fun setShowRichPresence(show: Boolean) { context.dataStore.edit { it[keyShowRichPresence] = show } }
    suspend fun setRestoreOnBoot(enabled: Boolean) { context.dataStore.edit { it[keyRestoreOnBoot] = enabled } }
    suspend fun setLastActivityJson(raw: String) { context.dataStore.edit { it[keyLastActivity] = raw } }
    suspend fun setLanguageTag(tag: String) { context.dataStore.edit { it[keyLanguage] = tag } }
    suspend fun setThemeMode(key: String) { context.dataStore.edit { it[keyThemeMode] = key } }
    suspend fun setColorTheme(key: String) { context.dataStore.edit { it[keyColorTheme] = key } }
    suspend fun setFontFamily(key: String) { context.dataStore.edit { it[keyFontFamily] = key } }
    suspend fun setRefreshRateHz(hz: Int) { context.dataStore.edit { it[keyRefreshRate] = hz } }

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
        /**
         * Sanitizes a user-provided display name for safe, single-line presentation.
         */
        fun sanitizeDisplayName(raw: String): String =
            raw.replace(Regex("[\\r\\n\\t]+"), " ")
                .trim()
                .take(MAX_DISPLAY_NAME_LEN)

        const val MAX_DISPLAY_NAME_LEN = 32
    }
}
