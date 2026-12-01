package phaindcrd.presenceforge.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.ThemeMode

private val Context.dataStore by preferencesDataStore(name = "presenceforge_prefs")

data class UserPrefs(
    val appId: Long = DEFAULT_APP_ID,
    val useRealSdk: Boolean = DiscordSdkAndroidBridge.isSdkBundled,
    val showRichPresence: Boolean = false,
    val restoreOnBoot: Boolean = false,
    val lastActivityJson: String = "",
    val languageTag: String = "en",
    val themeModeKey: String = ThemeMode.SYSTEM.name,
    val colorThemeKey: String = AppColorTheme.SAGE_MINT.name,
    val refreshRateHz: Int = 0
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
    private val keyRefreshRate = intPreferencesKey("refresh_rate_hz")

    val prefs: Flow<UserPrefs> = context.dataStore.data.map { data ->
        UserPrefs(
            appId = data[keyAppId] ?: UserPrefs.DEFAULT_APP_ID,
            useRealSdk = data[keyUseRealSdk] ?: DiscordSdkAndroidBridge.isSdkBundled,
            showRichPresence = data[keyShowRichPresence] ?: false,
            restoreOnBoot = data[keyRestoreOnBoot] ?: false,
            lastActivityJson = data[keyLastActivity].orEmpty(),
            languageTag = data[keyLanguage] ?: "en",
            themeModeKey = data[keyThemeMode] ?: ThemeMode.SYSTEM.name,
            colorThemeKey = data[keyColorTheme] ?: AppColorTheme.SAGE_MINT.name,
            refreshRateHz = data[keyRefreshRate] ?: 0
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
    suspend fun setRefreshRateHz(hz: Int) { context.dataStore.edit { it[keyRefreshRate] = hz } }
}
