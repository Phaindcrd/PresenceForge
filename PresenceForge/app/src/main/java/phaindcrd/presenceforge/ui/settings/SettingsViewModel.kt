package phaindcrd.presenceforge.ui.settings

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.data.prefs.*
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.AppFontFamily
import phaindcrd.presenceforge.ui.theme.ThemeMode
import javax.inject.Inject

enum class AppIdSaveState { LOADING, IDLE, SAVED, UNSAVED, ERROR }

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
    private val backupManager: FullBackupManager
) : ViewModel() {
    val prefs: StateFlow<UserPrefs> = appPreferences.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, UserPrefs())

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    private val _saveState = MutableStateFlow(AppIdSaveState.LOADING)
    val saveState: StateFlow<AppIdSaveState> = _saveState.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            appPreferences.prefs.collect { p ->
                val firstLoad = !_prefsLoaded.value
                _prefsLoaded.value = true
                if (firstLoad || _saveState.value == AppIdSaveState.LOADING) {
                    _saveState.value = if (AppIdValidator.isConfigured(p.appId)) AppIdSaveState.SAVED else AppIdSaveState.IDLE
                }
            }
        }
    }

    fun onAppIdEdited(currentInput: String) {
        if (!_prefsLoaded.value) return
        val persisted = prefs.value.appId
        val persistedStr = if (persisted > 0L) persisted.toString() else ""
        _saveState.value = when {
            currentInput.trim() == persistedStr && AppIdValidator.isConfigured(persisted) -> AppIdSaveState.SAVED
            currentInput.trim().isEmpty() && persisted == 0L -> AppIdSaveState.IDLE
            else -> AppIdSaveState.UNSAVED
        }
    }

    fun saveAppId(raw: String) = viewModelScope.launch {
        when (val check = AppIdValidator.validate(raw)) {
            is AppIdValidation.Valid -> {
                val previous = prefs.value.appId
                appPreferences.setAppId(check.id)
                _saveState.value = AppIdSaveState.SAVED
                if (previous != check.id && PresenceKeeperService.snapshot.value.status == KeeperPublishStatus.LIVE) {
                    PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_FOREGROUND_SYNC)
                }
            }
            AppIdValidation.Empty -> {
                appPreferences.setAppId(0L)
                _saveState.value = AppIdSaveState.IDLE
                if (PresenceKeeperService.snapshot.value.running) {
                    PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_CLEAR)
                }
            }
            AppIdValidation.InvalidFormat -> _saveState.value = AppIdSaveState.ERROR
        }
    }

    fun checkForUpdates() = viewModelScope.launch {
        if (_updateState.value is UpdateCheckState.Checking) return@launch
        _updateState.value = UpdateCheckState.Checking
        _updateState.value = UpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
    }

    fun setUseRealSdk(useReal: Boolean) = viewModelScope.launch { appPreferences.setUseRealSdk(useReal) }
    fun setRestoreOnBoot(enabled: Boolean) = viewModelScope.launch { appPreferences.setRestoreOnBoot(enabled) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { appPreferences.setThemeMode(mode.name) }
    fun setColorTheme(theme: AppColorTheme) = viewModelScope.launch { appPreferences.setColorTheme(theme.name) }
    fun setFontFamily(font: AppFontFamily) = viewModelScope.launch { appPreferences.setFontFamily(font.name) }
    fun setRefreshRateHz(hz: Int) = viewModelScope.launch { appPreferences.setRefreshRateHz(hz) }

    fun setLanguage(tag: String) = viewModelScope.launch {
        appPreferences.setLanguageTag(tag)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    fun setPreviewScalePct(pct: Int) = viewModelScope.launch { appPreferences.updateCustomization { it.copy(previewScalePct = pct) } }
    fun setCardCornerDp(dp: Int) = viewModelScope.launch { appPreferences.updateCustomization { it.copy(cardCornerDp = dp) } }
    fun setGlassEnabled(enabled: Boolean) = viewModelScope.launch { appPreferences.updateCustomization { it.copy(glassEnabled = enabled) } }
    fun setPreviewDensity(d: PreviewDensity) = viewModelScope.launch { appPreferences.updateCustomization { it.copy(density = d) } }
    fun setLocalCoverOverlayPct(pct: Int) = viewModelScope.launch { appPreferences.updateCustomization { it.copy(localCoverOverlayPct = pct) } }
    fun setPreviewDisplayName(name: String) = viewModelScope.launch {
        appPreferences.updateCustomization { it.copy(previewDisplayName = AppPreferences.sanitizeDisplayName(name)) }
    }

    fun setLocalCoverUri(uri: Uri?) = viewModelScope.launch {
        val prev = prefs.value.customization.localCoverUri
        if (uri == null) {
            LocalImageStorage.deleteIfOwnedLocalFile(context, prev)
            appPreferences.updateCustomization { it.copy(localCoverUri = "") }
            return@launch
        }
        LocalImageStorage.persistLocalCover(context, uri)
            .onSuccess { persistedUri ->
                appPreferences.updateCustomization { it.copy(localCoverUri = persistedUri.toString()) }
                _message.value = null
            }
            .onFailure { err -> _message.value = "Cover image failed: ${err.message}" }
    }

    fun resetCustomization() = viewModelScope.launch {
        LocalImageStorage.deleteIfOwnedLocalFile(context, prefs.value.customization.localCoverUri)
        appPreferences.resetCustomization()
    }

    fun exportFullBackup() = viewModelScope.launch { PresetTransfer.shareText(context, "Full Backup", backupManager.exportAll()) }

    fun restoreFullBackup(raw: String) = viewModelScope.launch {
        backupManager.restoreAll(raw)
            .onSuccess { _message.value = it }
            .onFailure { _message.value = "Restore failed: ${it.message}" }
    }
}
