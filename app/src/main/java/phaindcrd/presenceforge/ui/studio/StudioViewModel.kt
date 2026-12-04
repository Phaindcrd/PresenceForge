package phaindcrd.presenceforge.ui.studio

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.PresetDao
import phaindcrd.presenceforge.data.db.PresetEntity
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.UserPrefs
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.KeeperSnapshot
import phaindcrd.presenceforge.service.PresenceKeeperService
import javax.inject.Inject

data class StudioUiState(
    val activity: ActivityModel = ActivityModel(name = "PresenceForge", details = "Custom Rich Presence", state = "On Android"),
    val validation: ValidationResult = ValidationResult(),
    val keeper: KeeperSnapshot = KeeperSnapshot(),
    val requestedEnabled: Boolean = false,
    val prefsLoaded: Boolean = false,
    val showMissingAppIdDialog: Boolean = false,
    val statusBanner: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val userPrefs: UserPrefs = UserPrefs(),
    val portalAssetUrls: Map<String, String> = emptyMap(),
    val activeTemplateId: String? = null
) {
    val isBusy: Boolean
        get() = keeper.status == KeeperPublishStatus.CONNECTING ||
            keeper.status == KeeperPublishStatus.PUBLISHING ||
            keeper.status == KeeperPublishStatus.CLEARING

    val isRichPresenceOn: Boolean
        get() = when (keeper.status) {
            KeeperPublishStatus.LIVE,
            KeeperPublishStatus.CONNECTING,
            KeeperPublishStatus.PUBLISHING -> true
            KeeperPublishStatus.CLEARING,
            KeeperPublishStatus.OFF,
            KeeperPublishStatus.PAUSED -> false
            KeeperPublishStatus.ERROR -> keeper.requestedEnabled
        }

    val hasUnpublishedEdits: Boolean
        get() = keeper.status == KeeperPublishStatus.LIVE && keeper.publishedActivity != null && keeper.publishedActivity != activity
}

@HiltViewModel
class StudioViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val presetDao: PresetDao,
    private val appPreferences: AppPreferences,
    private val json: Json
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<ActivityModel>()
    private val redoStack = ArrayDeque<ActivityModel>()
    private var restoredOnce = false
    private var loadedPortalAppId: Long = 0L

    init {
        viewModelScope.launch {
            appPreferences.prefs.collect { p ->
                _uiState.update { state ->
                    val act = if (!restoredOnce && p.lastActivityJson.isNotBlank()) {
                        restoredOnce = true
                        runCatching { json.decodeFromString<ActivityModel>(p.lastActivityJson) }.getOrDefault(state.activity)
                    } else state.activity
                    state.copy(
                        prefsLoaded = true,
                        userPrefs = p,
                        activity = act,
                        validation = ActivityValidator.validate(act)
                    )
                }
                if (AppIdValidator.isConfigured(p.appId) && loadedPortalAppId != p.appId) {
                    loadedPortalAppId = p.appId
                    refreshPortalAssetPreviews(p.appId)
                }
            }
        }
        viewModelScope.launch {
            PresenceKeeperService.snapshot.collect { snap ->
                _uiState.update {
                    it.copy(
                        keeper = snap,
                        requestedEnabled = snap.requestedEnabled
                    )
                }
            }
        }
    }

    private fun refreshPortalAssetPreviews(appId: Long) = viewModelScope.launch {
        DiscordPortalAssetsClient.fetchAssets(appId).onSuccess { list ->
            _uiState.update { state ->
                state.copy(portalAssetUrls = list.associate { it.key to it.previewUrl })
            }
        }
    }

    fun updateActivity(transform: (ActivityModel) -> ActivityModel) {
        val cur = _uiState.value.activity
        val upd = transform(cur)
        if (upd == cur) return
        if (undoStack.size >= 40) undoStack.removeFirst()
        undoStack.addLast(cur)
        redoStack.clear()
        applyEdited(upd)

        // When LIVE and user switches ActivityType (Playing/Listening/Competing/Watching),
        // coalesce rapid switches (180ms) and sync the latest state automatically to Discord.
        if (cur.type != upd.type && _uiState.value.keeper.status == KeeperPublishStatus.LIVE) {
            val v = ActivityValidator.validate(upd)
            if (v.isValid && AppIdValidator.isConfigured(_uiState.value.userPrefs.appId)) {
                PresenceKeeperService.startPublish(context, json.encodeToString(upd), coalesceMs = 180L)
            }
        }
    }

    fun resetActivity() {
        updateActivity { ActivityModel() }
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun dismissMissingAppIdDialog() {
        _uiState.update { it.copy(showMissingAppIdDialog = false) }
    }

    fun undo() {
        val p = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.activity)
        applyEdited(p)
    }

    fun redo() {
        val n = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.activity)
        applyEdited(n)
    }

    private fun applyEdited(upd: ActivityModel) {
        _uiState.update {
            it.copy(
                activity = upd,
                validation = ActivityValidator.validate(upd),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun onToggleRichPresence(enabled: Boolean) {
        if (enabled) applyPresence() else clearPresence()
    }

    fun applyPresence() {
        val cur = _uiState.value
        if (!cur.prefsLoaded) {
            // Wait for DataStore to finish initial read instead of falsely claiming App ID is missing.
            viewModelScope.launch {
                val loaded = appPreferences.prefs.first()
                _uiState.update { it.copy(prefsLoaded = true, userPrefs = loaded) }
                applyPresenceInternal(_uiState.value)
            }
            return
        }
        applyPresenceInternal(cur)
    }

    private fun applyPresenceInternal(cur: StudioUiState) {
        if (!AppIdValidator.isConfigured(cur.userPrefs.appId)) {
            _uiState.update { it.copy(showMissingAppIdDialog = true, requestedEnabled = false) }
            return
        }
        val v = ActivityValidator.validate(cur.activity)
        _uiState.update { it.copy(validation = v) }
        if (!v.isValid) {
            _uiState.update { it.copy(statusBanner = v.errors.first(), requestedEnabled = false) }
            return
        }
        _uiState.update { it.copy(requestedEnabled = true, statusBanner = null) }
        PresenceKeeperService.startPublish(context, json.encodeToString(cur.activity))
    }

    fun clearPresence() {
        _uiState.update { it.copy(requestedEnabled = false, statusBanner = null) }
        PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_CLEAR)
    }

    fun saveAsPreset(title: String) {
        val clean = title.trim().ifEmpty { _uiState.value.activity.name.ifBlank { "Untitled Preset" } }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            presetDao.upsert(
                PresetEntity(
                    title = clean,
                    activityJson = json.encodeToString(_uiState.value.activity),
                    createdAt = now,
                    updatedAt = now
                )
            )
            _uiState.update { it.copy(statusBanner = "Saved \"$clean\"") }
        }
    }


    /**
     * Applies a built-in template cleanly: always replaces activity core, timer, party, and artwork
     * fields (preventing stale cover images from lingering) while preserving unrelated user-configured
     * custom buttons/links when the template does not specify them.
     */
    fun loadTemplate(templateId: String, templateActivity: ActivityModel, applyImmediately: Boolean = false) {
        updateActivity { current ->
            templateActivity.copy(
                buttons = templateActivity.buttons.ifEmpty { current.buttons },
                detailsUrl = templateActivity.detailsUrl.ifBlank { current.detailsUrl },
                stateUrl = templateActivity.stateUrl.ifBlank { current.stateUrl }
            )
        }
        _uiState.update { it.copy(activeTemplateId = templateId) }
        val snap = _uiState.value
        val shouldPublish = applyImmediately || snap.keeper.status == KeeperPublishStatus.LIVE
        if (shouldPublish) {
            if (!AppIdValidator.isConfigured(snap.userPrefs.appId)) {
                if (applyImmediately) _uiState.update { it.copy(showMissingAppIdDialog = true) }
                return
            }
            val v = ActivityValidator.validate(snap.activity)
            if (v.isValid) {
                PresenceKeeperService.startPublish(context, json.encodeToString(snap.activity), coalesceMs = 150L)
            }
        }
    }

    fun loadPreset(entity: PresetEntity) {
        runCatching { json.decodeFromString<ActivityModel>(entity.activityJson) }
            .onSuccess { d ->
                updateActivity { d }
                _uiState.update { it.copy(statusBanner = "Loaded \"${entity.title}\"") }
            }
            .onFailure { e ->
                _uiState.update { it.copy(statusBanner = "Load failed: ${e.message}") }
            }
    }
}
