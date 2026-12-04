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

enum class PreviewDensity(val labelEn: String, val labelVi: String) {
    COMPACT("Compact", "Gọn"),
    STANDARD("Standard", "Tiêu chuẩn"),
    COZY("Cozy", "Thoáng");

    fun localized(isVi: Boolean): String = if (isVi) labelVi else labelEn

    companion object {
        fun fromKey(key: String): PreviewDensity = entries.firstOrNull { it.name == key } ?: STANDARD
    }
}

data class CustomizationPrefs(
    val previewScalePct: Int = 90,          // 80..120%
    val cardCornerDp: Int = 20,              // 12..26dp
    val glassEnabled: Boolean = true,
    val density: PreviewDensity = PreviewDensity.STANDARD,
    val localCoverUri: String = "",          // Local preview-only cover image
    val localCoverOverlayPct: Int = 38,      // 15..75%
    val previewDisplayName: String = "",     // Local preview-only display label (max 32 chars)
    val previewTextStyleKey: String = PresenceTextStyle.REGULAR.name
) {
    val clampedScale: Float get() = previewScalePct.coerceIn(MIN_SCALE_PCT, MAX_SCALE_PCT) / 100f
    val clampedCornerDp: Int get() = cardCornerDp.coerceIn(MIN_CORNER_DP, MAX_CORNER_DP)
    val clampedOverlayAlpha: Float get() = localCoverOverlayPct.coerceIn(15, 75) / 100f
    val previewTextStyle: PresenceTextStyle get() = PresenceTextStyle.fromKey(previewTextStyleKey)

    companion object {
        const val MIN_SCALE_PCT = 80
        const val MAX_SCALE_PCT = 120
        const val MIN_CORNER_DP = 12
        const val MAX_CORNER_DP = 26
        const val MAX_DISPLAY_NAME_LEN = 32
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

    private val keyPreviewScale = intPreferencesKey("cust_preview_scale_pct")
    private val keyCardCorner = intPreferencesKey("cust_card_corner_dp")
    private val keyGlassEnabled = booleanPreferencesKey("cust_glass_enabled")
    private val keyDensity = stringPreferencesKey("cust_preview_density")
    private val keyLocalCover = stringPreferencesKey("cust_local_cover_uri")
    private val keyCoverOverlay = intPreferencesKey("cust_cover_overlay_pct")
    private val keyPreviewName = stringPreferencesKey("cust_preview_display_name")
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
                previewScalePct = (d[keyPreviewScale] ?: 90).coerceIn(CustomizationPrefs.MIN_SCALE_PCT, CustomizationPrefs.MAX_SCALE_PCT),
                cardCornerDp = (d[keyCardCorner] ?: 20).coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP),
                glassEnabled = d[keyGlassEnabled] ?: true,
                density = PreviewDensity.fromKey(d[keyDensity] ?: PreviewDensity.STANDARD.name),
                localCoverUri = d[keyLocalCover].orEmpty(),
                localCoverOverlayPct = (d[keyCoverOverlay] ?: 38).coerceIn(15, 75),
                previewDisplayName = d[keyPreviewName].orEmpty().take(CustomizationPrefs.MAX_DISPLAY_NAME_LEN),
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
                previewScalePct = d[keyPreviewScale] ?: 90,
                cardCornerDp = d[keyCardCorner] ?: 20,
                glassEnabled = d[keyGlassEnabled] ?: true,
                density = PreviewDensity.fromKey(d[keyDensity] ?: PreviewDensity.STANDARD.name),
                localCoverUri = d[keyLocalCover].orEmpty(),
                localCoverOverlayPct = d[keyCoverOverlay] ?: 38,
                previewDisplayName = d[keyPreviewName].orEmpty(),
                previewTextStyleKey = d[keyPreviewTextStyle] ?: PresenceTextStyle.REGULAR.name
            )
            val next = transform(current)
            d[keyPreviewScale] = next.previewScalePct.coerceIn(CustomizationPrefs.MIN_SCALE_PCT, CustomizationPrefs.MAX_SCALE_PCT)
            d[keyCardCorner] = next.cardCornerDp.coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP)
            d[keyGlassEnabled] = next.glassEnabled
            d[keyDensity] = next.density.name
            d[keyLocalCover] = next.localCoverUri
            d[keyCoverOverlay] = next.localCoverOverlayPct.coerceIn(15, 75)
            d[keyPreviewName] = sanitizeDisplayName(next.previewDisplayName)
            d[keyPreviewTextStyle] = PresenceTextStyle.fromKey(next.previewTextStyleKey).name
        }
    }

    suspend fun resetCustomization() = updateCustomization { CustomizationPrefs() }

    companion object {
        fun sanitizeDisplayName(raw: String): String =
            raw.replace(Regex("[\\r\\n\\t]+"), " ")
                .trim()
                .take(CustomizationPrefs.MAX_DISPLAY_NAME_LEN)
    }
}
