package phaindcrd.presenceforge.ui.settings

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.data.db.AutomationRuleDao
import phaindcrd.presenceforge.data.db.PresetDao
import phaindcrd.presenceforge.data.prefs.*
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer
import phaindcrd.presenceforge.service.AutomationCoordinator
import phaindcrd.presenceforge.service.DiagnosticsLogger
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.AppFontFamily
import phaindcrd.presenceforge.ui.theme.ThemeMode
import java.io.ByteArrayOutputStream
import javax.inject.Inject

enum class AppIdSaveState { LOADING, IDLE, SAVED, UNSAVED, ERROR }

data class BackupBanner(val text: String, val isError: Boolean)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
    private val backupManager: FullBackupManager,
    private val presetDao: PresetDao,
    private val ruleDao: AutomationRuleDao,
    private val automationCoordinator: AutomationCoordinator,
    private val json: Json
) : ViewModel() {
    val prefs: StateFlow<UserPrefs> = appPreferences.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, UserPrefs())
    val automationDecision: StateFlow<AutoEvaluationDecision> = automationCoordinator.decision

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    private val _saveState = MutableStateFlow(AppIdSaveState.LOADING)
    val saveState: StateFlow<AppIdSaveState> = _saveState.asStateFlow()

    val updateState: StateFlow<UpdateCheckState> = AppUpdateMonitor.state

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _backupBanner = MutableStateFlow<BackupBanner?>(null)
    val backupBanner: StateFlow<BackupBanner?> = _backupBanner.asStateFlow()

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _pendingRestore = MutableStateFlow<ValidatedBackup?>(null)
    val pendingRestore: StateFlow<ValidatedBackup?> = _pendingRestore.asStateFlow()

    private val _diagCheckRunning = MutableStateFlow(false)
    val diagCheckRunning: StateFlow<Boolean> = _diagCheckRunning.asStateFlow()

    private val _localConfigCheck = MutableStateFlow<Pair<Boolean?, String?>>(null to null)
    val localConfigCheck: StateFlow<Pair<Boolean?, String?>> = _localConfigCheck.asStateFlow()

    private val _artworkCheck = MutableStateFlow<Pair<DiagCheckStatus, String?>>(DiagCheckStatus.UNKNOWN to null)
    val artworkCheck: StateFlow<Pair<DiagCheckStatus, String?>> = _artworkCheck.asStateFlow()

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
        AppUpdateMonitor.checkNow(BuildConfig.VERSION_NAME)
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

    fun setGlobalUiScalePct(pct: Int) = viewModelScope.launch {
        appPreferences.updateCustomization { it.copy(globalUiScalePct = pct) }
    }

    fun setGlobalCornerRadiusDp(dp: Int) = viewModelScope.launch {
        appPreferences.updateCustomization { it.copy(globalCornerRadiusDp = dp) }
    }

    fun resetCustomization() = viewModelScope.launch {
        appPreferences.resetCustomization()
    }

    fun exportFullBackup() = viewModelScope.launch {
        if (_isBackupBusy.value) return@launch
        _isBackupBusy.value = true
        try {
            val payload = withContext(Dispatchers.IO) { backupManager.exportAll() }
            val shared = PresetTransfer.shareText(context, "PresenceForge Backup", payload)
            _backupBanner.value = if (shared) {
                BackupBanner(context.getString(phaindcrd.presenceforge.R.string.vm_backup_shared_msg, FullBackupManager.CURRENT_SCHEMA_VERSION), isError = false)
            } else {
                BackupBanner(context.getString(phaindcrd.presenceforge.R.string.vm_err_no_share_app_backup), isError = true)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _backupBanner.value = BackupBanner(
                context.getString(phaindcrd.presenceforge.R.string.vm_backup_export_failed, t.message ?: t.javaClass.simpleName),
                isError = true
            )
            DiagnosticsLogger.error("BACKUP", "Export share failed: ${t.message}", code = "BACKUP_EXPORT_ERR")
        } finally {
            _isBackupBusy.value = false
        }
    }

    fun exportBackupToUri(uri: Uri) = viewModelScope.launch {
        if (_isBackupBusy.value) return@launch
        _isBackupBusy.value = true
        _backupBanner.value = null
        try {
            val bytes = withContext(Dispatchers.IO) {
                val payload = backupManager.exportAll()
                val encoded = payload.toByteArray(Charsets.UTF_8)
                val out = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IllegalStateException(context.getString(phaindcrd.presenceforge.R.string.vm_err_open_dest_file))
                out.use { stream ->
                    stream.write(encoded)
                    stream.flush()
                }
                encoded.size
            }
            _backupBanner.value = BackupBanner(
                context.getString(
                    phaindcrd.presenceforge.R.string.vm_backup_exported_file,
                    (bytes / 1024).coerceAtLeast(1),
                    FullBackupManager.CURRENT_SCHEMA_VERSION
                ),
                isError = false
            )
            DiagnosticsLogger.info("BACKUP", "Exported backup file ($bytes bytes)", code = "BACKUP_EXPORT_OK")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _backupBanner.value = BackupBanner(
                context.getString(
                    phaindcrd.presenceforge.R.string.vm_err_export_failed,
                    t.message ?: context.getString(phaindcrd.presenceforge.R.string.vm_err_open_dest_file)
                ),
                isError = true
            )
            DiagnosticsLogger.error("BACKUP", "File export failed: ${t.message}", code = "BACKUP_EXPORT_ERR")
        } finally {
            _isBackupBusy.value = false
        }
    }

    fun inspectBackupUri(uri: Uri) = viewModelScope.launch {
        if (_isBackupBusy.value) return@launch
        _isBackupBusy.value = true
        _backupBanner.value = null
        try {
            val validatedResult = withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException(context.getString(phaindcrd.presenceforge.R.string.vm_err_open_src_file))
                val raw = stream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > FullBackupManager.MAX_BACKUP_BYTES) {
                            throw IllegalArgumentException(context.getString(phaindcrd.presenceforge.R.string.vm_err_backup_too_large))
                        }
                        out.write(buf, 0, read)
                    }
                    out.toString(Charsets.UTF_8.name())
                }
                backupManager.parseAndValidate(raw)
            }
            validatedResult
                .onSuccess { validated -> _pendingRestore.value = validated }
                .onFailure { err ->
                    _backupBanner.value = BackupBanner(
                        context.getString(phaindcrd.presenceforge.R.string.vm_backup_validate_failed, err.message ?: err.javaClass.simpleName),
                        isError = true
                    )
                }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _backupBanner.value = BackupBanner(
                context.getString(phaindcrd.presenceforge.R.string.vm_backup_read_failed, t.message ?: t.javaClass.simpleName),
                isError = true
            )
            DiagnosticsLogger.error("BACKUP", "File import read failed: ${t.message}", code = "BACKUP_READ_ERR")
        } finally {
            _isBackupBusy.value = false
        }
    }

    fun inspectBackupJson(raw: String) = viewModelScope.launch {
        if (_isBackupBusy.value) return@launch
        _isBackupBusy.value = true
        _backupBanner.value = null
        try {
            val validatedResult = withContext(Dispatchers.Default) {
                backupManager.parseAndValidate(raw)
            }
            validatedResult
                .onSuccess { validated -> _pendingRestore.value = validated }
                .onFailure { err ->
                    _backupBanner.value = BackupBanner(
                        context.getString(phaindcrd.presenceforge.R.string.vm_backup_validate_failed, err.message ?: err.javaClass.simpleName),
                        isError = true
                    )
                }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            _isBackupBusy.value = false
        }
    }

    fun dismissPendingRestore() {
        _pendingRestore.value = null
    }

    fun confirmRestore(strategy: RestoreConflictStrategy) = viewModelScope.launch {
        if (_isBackupBusy.value) return@launch
        val validated = _pendingRestore.value ?: return@launch
        _pendingRestore.value = null
        _isBackupBusy.value = true
        try {
            val result = withContext(Dispatchers.IO) {
                backupManager.restoreValidated(validated, strategy)
            }
            result.onSuccess { outcome ->
                if (outcome.settingsRestored) {
                    validated.payload.settings?.languageTag?.let { rawTag ->
                        val safeTag = AppPreferences.sanitizeLanguageTag(rawTag)
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(safeTag))
                    }
                }
                val summary = outcome.formatSummary()
                _backupBanner.value = BackupBanner(summary, isError = false)
                DiagnosticsLogger.info("BACKUP", summary, code = "BACKUP_RESTORE_OK")
            }.onFailure { err ->
                _backupBanner.value = BackupBanner(
                    context.getString(phaindcrd.presenceforge.R.string.vm_backup_restore_failed, err.message ?: err.javaClass.simpleName),
                    isError = true
                )
                DiagnosticsLogger.error("BACKUP", "Restore failed: ${err.message}", code = "BACKUP_RESTORE_ERR")
            }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            _isBackupBusy.value = false
        }
    }

    fun retryPresenceSync() {
        val p = prefs.value
        if (!AppIdValidator.isConfigured(p.appId)) {
            _message.value = context.getString(phaindcrd.presenceforge.R.string.vm_err_config_app_id_retry)
            return
        }
        val snap = PresenceKeeperService.snapshot.value
        if (snap.running) {
            PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_FOREGROUND_SYNC)
        } else if (p.lastActivityJson.isNotBlank()) {
            val started = PresenceKeeperService.startPublish(context, p.lastActivityJson)
            if (!started) _message.value = context.getString(phaindcrd.presenceforge.R.string.vm_err_service_start)
        } else {
            _message.value = context.getString(phaindcrd.presenceforge.R.string.vm_err_open_studio_first)
        }
    }

    fun runOnDemandDiagnostics() = viewModelScope.launch {
        if (_diagCheckRunning.value) return@launch
        _diagCheckRunning.value = true
        try {
            val completed = withTimeoutOrNull(10_000L) {
                withContext(Dispatchers.IO) {
                    // 1. Verify Room readability & last activity config integrity
                    val configResult = runCatching {
                        val presetCount = presetDao.observeAll().first().size
                        val ruleCount = ruleDao.observeAll().first().size
                        val savedJson = prefs.value.lastActivityJson
                        val activeActivity = PresenceKeeperService.snapshot.value.publishedActivity
                            ?: savedJson.takeIf { it.isNotBlank() }?.let { json.decodeFromString<ActivityModel>(it) }
                        if (activeActivity != null) {
                            val v = ActivityValidator.validate(activeActivity)
                            if (!v.isValid) {
                                false to "Saved activity invalid: ${v.errors.first()}"
                            } else {
                                true to "Room OK ($presetCount presets, $ruleCount rules) · Draft valid"
                            }
                        } else {
                            true to "Room OK ($presetCount presets, $ruleCount rules)"
                        }
                    }.getOrElse { err ->
                        false to "Storage check error: ${err.message ?: err.javaClass.simpleName}"
                    }
                    _localConfigCheck.value = configResult

                    // 2. Verify active artwork source (if any) without looping network traffic
                    val activeActivity = PresenceKeeperService.snapshot.value.publishedActivity
                        ?: prefs.value.lastActivityJson.takeIf { it.isNotBlank() }?.let {
                            runCatching { json.decodeFromString<ActivityModel>(it) }.getOrNull()
                        }
                    val art = activeActivity?.largeImage?.trim().orEmpty()
                    val artCheck: Pair<DiagCheckStatus, String> = when {
                        art.isEmpty() -> DiagCheckStatus.UNKNOWN to context.getString(phaindcrd.presenceforge.R.string.vm_diag_no_large_image)
                        DiscordAssetSanitizer.isLocalAndroidPath(art) ->
                            DiagCheckStatus.WARNING to context.getString(phaindcrd.presenceforge.R.string.vm_diag_local_image_only)
                        BuiltInArtworkUrlResolver.isKnownPublicArtworkKey(art) -> {
                            val resolved = BuiltInArtworkUrlResolver.resolvePublicUrl(art)
                            if (resolved != null) DiagCheckStatus.OK to "Built-in public artwork ($art)"
                            else DiagCheckStatus.WARNING to "Built-in key unresolved ($art)"
                        }
                        art.startsWith("http://", ignoreCase = true) ->
                            DiagCheckStatus.WARNING to "Uses http://; prefer https:// for Discord media proxy"
                        art.startsWith("https://", ignoreCase = true) -> {
                            val res = ImageUrlValidator.validate(art)
                            if (res.ok) DiagCheckStatus.OK to res.message
                            else DiagCheckStatus.ERROR to res.message
                        }
                        else -> DiagCheckStatus.UNKNOWN to "Discord Portal asset key \"$art\" (not checked remotely)"
                    }
                    _artworkCheck.value = artCheck
                    DiagnosticsLogger.info("DIAG", "Checks done: ${configResult.second} | ${artCheck.second}", code = "DIAG_RUN_OK")
                }
            }
            if (completed == null) {
                _artworkCheck.value = DiagCheckStatus.WARNING to context.getString(phaindcrd.presenceforge.R.string.vm_diag_check_timeout)
                DiagnosticsLogger.warn("DIAG", "On-demand diagnostics check timed out", code = "DIAG_TIMEOUT")
            }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            _diagCheckRunning.value = false
        }
    }
}
