package phaindcrd.presenceforge.ui.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.UserPrefs
import phaindcrd.presenceforge.domain.FullBackupManager
import phaindcrd.presenceforge.domain.PresetTransfer
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.ThemeMode
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
    private val backupManager: FullBackupManager
) : ViewModel() {
    val prefs: StateFlow<UserPrefs> = appPreferences.prefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefs())
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun saveAppId(raw: String) = viewModelScope.launch {
        appPreferences.setAppId(raw.filter { it.isDigit() }.toLongOrNull() ?: 0L)
        _message.value = context.getString(R.string.settings_app_id_saved)
    }

    fun setUseRealSdk(useReal: Boolean) = viewModelScope.launch { appPreferences.setUseRealSdk(useReal) }
    fun setRestoreOnBoot(enabled: Boolean) = viewModelScope.launch { appPreferences.setRestoreOnBoot(enabled) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { appPreferences.setThemeMode(mode.name) }
    fun setColorTheme(theme: AppColorTheme) = viewModelScope.launch { appPreferences.setColorTheme(theme.name) }
    fun setRefreshRateHz(hz: Int) = viewModelScope.launch { appPreferences.setRefreshRateHz(hz) }

    fun setLanguage(tag: String) = viewModelScope.launch {
        appPreferences.setLanguageTag(tag)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    fun exportFullBackup() = viewModelScope.launch {
        PresetTransfer.shareText(context, "Full Backup", backupManager.exportAll())
    }

    fun restoreFullBackup(raw: String) = viewModelScope.launch {
        backupManager.restoreAll(raw)
            .onSuccess { _message.value = it }
            .onFailure { _message.value = "Restore failed: ${it.message}" }
    }
}
