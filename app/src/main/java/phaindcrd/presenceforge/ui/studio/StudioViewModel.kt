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
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.service.AutomationCoordinator
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.KeeperSnapshot
import phaindcrd.presenceforge.service.PresenceKeeperService
import javax.inject.Inject

data class StudioUiState(
    val activity: ActivityModel = BuiltInTemplates.defaultStudioActivity,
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
    val activeTemplateId: String? = null,
    val activePresetId: Long? = null,
    val activePresetTitle: String? = null,
    val oauthState: DiscordOAuthState = DiscordOAuthState.Idle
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
        get() = keeper.status == KeeperPublishStatus.LIVE &&
            ActivePresenceStateResolver.hasUnpublishedEdits(activity, keeper.publishedActivity)
}

@HiltViewModel
class StudioViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val presetDao: PresetDao,
    private val appPreferences: AppPreferences,
    private val automationCoordinator: AutomationCoordinator,
    private val discordOAuthManager: DiscordOAuthManager,
    private val json: Json
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val undoHistory = PresenceUndoHistory<ActivityModel>(maxEntries = 40, coalesceWindowMs = 750L)
    private var restoredOnce = false
    private var loadedPortalAppId: Long = 0L

    init {
        viewModelScope.launch {
            appPreferences.prefs
                .catch { _ -> _uiState.update { it.copy(prefsLoaded = true) } }
                .collect { p ->
                    _uiState.update { state ->
                        val shouldRestore = !restoredOnce
                        val act = if (shouldRestore) {
                            restoredOnce = true
                            if (p.lastActivityJson.isNotBlank()) {
                                runCatching { json.decodeFromString<ActivityModel>(p.lastActivityJson) }.getOrDefault(state.activity)
                            } else {
                                state.activity
                            }
                        } else state.activity
                        val nextValidation = if (shouldRestore || act != state.activity) {
                            ActivityValidator.validate(act, state.portalAssetUrls.keys)
                        } else {
                            state.validation
                        }
                        state.copy(
                            prefsLoaded = true,
                            userPrefs = p,
                            activity = act,
                            validation = nextValidation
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
        viewModelScope.launch {
            discordOAuthManager.oauthState.collect { st ->
                _uiState.update { it.copy(oauthState = st) }
            }
        }
        viewModelScope.launch {
            presetDao.observeAll()
                .catch { /* keep current Studio draft intact if DB emits transient error */ }
                .collect { presets ->
                    _uiState.update { cur ->
                        val selId = cur.activePresetId ?: return@update cur
                        val match = presets.firstOrNull { it.id == selId }
                        if (match == null) {
                            cur.copy(activePresetId = null, activePresetTitle = null)
                        } else if (match.title != cur.activePresetTitle) {
                            cur.copy(activePresetTitle = match.title)
                        } else {
                            cur
                        }
                    }
                }
        }
    }

    private fun buildStudioPublishSource(cur: StudioUiState, activity: ActivityModel = cur.activity): PublishedPresenceSource = when {
        cur.activePresetId != null -> PublishedPresenceSource(
            kind = PublishedSourceKind.PRESET,
            profileName = cur.activePresetTitle.orEmpty().ifBlank { activity.name },
            presetId = cur.activePresetId
        ).sanitized()
        !cur.activeTemplateId.isNullOrBlank() -> PublishedPresenceSource(
            kind = PublishedSourceKind.TEMPLATE,
            profileName = activity.name.ifBlank { cur.activeTemplateId }
        ).sanitized()
        else -> PublishedPresenceSource(
            kind = PublishedSourceKind.MANUAL_DRAFT,
            profileName = activity.name
        ).sanitized()
    }

    fun beginDiscordOAuth(includePresenceScope: Boolean = true): android.net.Uri? {
        val appId = _uiState.value.userPrefs.appId
        if (!AppIdValidator.isConfigured(appId)) {
            _uiState.update { it.copy(showMissingAppIdDialog = true) }
            return null
        }
        return discordOAuthManager.beginAuthorization(appId, includePresenceScope = includePresenceScope)
    }

    fun refreshConnectedAccount() {
        if (_uiState.value.keeper.status == KeeperPublishStatus.LIVE) {
            PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_REFRESH_ACCOUNT)
        }
        if (_uiState.value.userPrefs.activeLinkedDiscordUser != null) {
            viewModelScope.launch {
                discordOAuthManager.refreshLinkedAccount()
            }
        }
    }

    fun disconnectDiscordAccount() {
        viewModelScope.launch {
            discordOAuthManager.disconnectAccount()
            if (_uiState.value.keeper.running) {
                PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_DISCONNECT_GATEWAY)
            }
        }
    }

    fun clearOAuthError() {
        discordOAuthManager.clearError()
    }

    private fun refreshPortalAssetPreviews(appId: Long) = viewModelScope.launch {
        DiscordPortalAssetsClient.fetchAssets(appId).onSuccess { list ->
            val map = list.associate { it.key to it.previewUrl }
            _uiState.update { state ->
                state.copy(
                    portalAssetUrls = map,
                    validation = ActivityValidator.validate(state.activity, map.keys)
                )
            }
        }
    }

    fun updateActivity(
        coalesceGroup: String? = null,
        transform: (ActivityModel) -> ActivityModel
    ) {
        updateActivityInternal(
            transform = transform,
            clearActiveMarkers = true,
            autoPublishTypeSwitch = true,
            coalesceGroup = coalesceGroup
        )
    }

    private fun updateActivityInternal(
        transform: (ActivityModel) -> ActivityModel,
        clearActiveMarkers: Boolean,
        autoPublishTypeSwitch: Boolean,
        coalesceGroup: String? = null
    ) {
        val cur = _uiState.value.activity
        val upd = transform(cur)
        if (upd == cur) return
        undoHistory.recordBeforeChange(cur, groupKey = coalesceGroup)
        applyEdited(upd, clearActiveMarkers = clearActiveMarkers)

        if (autoPublishTypeSwitch && cur.type != upd.type && _uiState.value.keeper.status == KeeperPublishStatus.LIVE) {
            val latest = _uiState.value
            val v = ActivityValidator.validate(upd, latest.portalAssetUrls.keys)
            if (v.isValid && AppIdValidator.isConfigured(latest.userPrefs.appId)) {
                val src = buildStudioPublishSource(latest, upd)
                PresenceKeeperService.startPublish(
                    context,
                    json.encodeToString(upd),
                    coalesceMs = 80L,
                    publishedSourceJson = json.encodeToString(src)
                )
            }
        }
    }

    fun resetActivity() {
        updateActivityInternal(
            transform = { BuiltInTemplates.defaultStudioActivity },
            clearActiveMarkers = true,
            autoPublishTypeSwitch = false
        )
        _uiState.update { it.copy(statusBanner = null, activeTemplateId = null, activePresetId = null, activePresetTitle = null) }
    }

    fun dismissMissingAppIdDialog() {
        _uiState.update { it.copy(showMissingAppIdDialog = false) }
    }

    fun undo() {
        val p = undoHistory.undo(_uiState.value.activity) ?: return
        applyEdited(p, clearActiveMarkers = false)
    }

    fun redo() {
        val n = undoHistory.redo(_uiState.value.activity) ?: return
        applyEdited(n, clearActiveMarkers = false)
    }

    private fun applyEdited(upd: ActivityModel, clearActiveMarkers: Boolean) {
        _uiState.update {
            it.copy(
                activity = upd,
                validation = ActivityValidator.validate(upd, it.portalAssetUrls.keys),
                canUndo = undoHistory.canUndo,
                canRedo = undoHistory.canRedo,
                activeTemplateId = if (clearActiveMarkers) null else it.activeTemplateId
            )
        }
    }

    fun randomizeArtworkPair() {
        val largePool = BuiltInArtworkUrlResolver.builtInHostedAnimatedKeys.toList() +
            BuiltInArtworkUrlResolver.curatedStaticAnimeKeys
        val smallPool = BuiltInArtworkUrlResolver.curatedSmallPictureKeys
        if (largePool.isEmpty() && smallPool.isEmpty()) return
        val cur = _uiState.value.activity
        val nextLarge = largePool.filter { !it.equals(cur.largeImage, ignoreCase = true) }.randomOrNull()
            ?: largePool.randomOrNull()
            ?: cur.largeImage
        val nextSmall = smallPool.filter {
            !it.equals(cur.smallImage, ignoreCase = true) && !it.equals(nextLarge, ignoreCase = true)
        }.randomOrNull()
            ?: smallPool.randomOrNull()
            ?: cur.smallImage
        updateActivity { it.copy(largeImage = nextLarge, smallImage = nextSmall) }
    }

    fun onToggleRichPresence(enabled: Boolean) {
        if (enabled) applyPresence() else clearPresence()
    }

    fun applyPresence() {
        val cur = _uiState.value
        if (!cur.prefsLoaded) {
            viewModelScope.launch {
                val loaded = runCatching { appPreferences.prefs.first() }.getOrDefault(UserPrefs())
                _uiState.update { it.copy(prefsLoaded = true, userPrefs = loaded) }
                applyPresenceInternal(_uiState.value, overrideReason = "Manual apply")
            }
            return
        }
        applyPresenceInternal(cur, overrideReason = "Manual apply")
    }

    private fun applyPresenceInternal(cur: StudioUiState, overrideReason: String): Boolean {
        if (!AppIdValidator.isConfigured(cur.userPrefs.appId)) {
            _uiState.update { it.copy(showMissingAppIdDialog = true, requestedEnabled = false) }
            return false
        }
        val v = ActivityValidator.validate(cur.activity, cur.portalAssetUrls.keys)
        _uiState.update { it.copy(validation = v) }
        if (!v.isValid) {
            _uiState.update { it.copy(statusBanner = v.errors.first(), requestedEnabled = false) }
            return false
        }
        if (automationCoordinator.config.value.enabled) {
            automationCoordinator.activateManualOverride(reason = overrideReason)
        }
        val src = buildStudioPublishSource(cur)
        val started = PresenceKeeperService.startPublish(
            context,
            json.encodeToString(cur.activity),
            publishedSourceJson = json.encodeToString(src)
        )
        if (!started) {
            _uiState.update {
                it.copy(
                    requestedEnabled = false,
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_err_service_start_fg)
                )
            }
            return false
        }
        _uiState.update { it.copy(requestedEnabled = true, statusBanner = null) }
        return true
    }

    fun clearPresence() {
        _uiState.update { it.copy(requestedEnabled = false, statusBanner = null) }
        PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_CLEAR)
    }

    fun saveAsPreset(title: String, folder: String = "General") {
        val fallbackTitle = _uiState.value.activity.name.ifBlank { context.getString(phaindcrd.presenceforge.R.string.vm_untitled_preset) }
        val normalizedFolder = PresetTransfer.normalizeFolder(folder)
        viewModelScope.launch {
            runCatching {
                val existingTitles = presetDao.observeAll().first().map { it.title }
                val uniqueTitle = PresetTransfer.deduplicateTitle(
                    desired = title.trim().ifEmpty { fallbackTitle },
                    existingTitles = existingTitles
                )
                val now = System.currentTimeMillis()
                val id = presetDao.upsert(
                    PresetEntity(
                        title = uniqueTitle,
                        folder = normalizedFolder,
                        activityJson = json.encodeToString(_uiState.value.activity),
                        createdAt = now,
                        updatedAt = now
                    )
                )
                id to uniqueTitle
            }.onSuccess { (id, uniqueTitle) ->
                _uiState.update {
                    it.copy(
                        activePresetId = id,
                        activePresetTitle = uniqueTitle,
                        statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_preset_saved_folder, uniqueTitle, normalizedFolder)
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        statusBanner = context.getString(
                            phaindcrd.presenceforge.R.string.vm_err_save_failed,
                            e.message ?: e.javaClass.simpleName
                        )
                    )
                }
            }
        }
    }

    fun updateActivePreset(title: String, folder: String = "General") {
        val targetId = _uiState.value.activePresetId
        if (targetId == null) {
            saveAsPreset(title, folder)
            return
        }
        val fallbackTitle = _uiState.value.activePresetTitle.orEmpty()
            .ifBlank { _uiState.value.activity.name }
            .ifBlank { context.getString(phaindcrd.presenceforge.R.string.vm_untitled_preset) }
        val desiredTitle = title.trim().ifEmpty { fallbackTitle }
        val normalizedFolder = PresetTransfer.normalizeFolder(folder)
        viewModelScope.launch {
            runCatching {
                val existing = presetDao.getById(targetId)
                val now = System.currentTimeMillis()
                val updated = if (existing != null) {
                    existing.copy(
                        title = desiredTitle,
                        folder = normalizedFolder,
                        activityJson = json.encodeToString(_uiState.value.activity),
                        updatedAt = now
                    )
                } else {
                    PresetEntity(
                        title = desiredTitle,
                        folder = normalizedFolder,
                        activityJson = json.encodeToString(_uiState.value.activity),
                        createdAt = now,
                        updatedAt = now
                    )
                }
                val id = presetDao.upsert(updated)
                id to desiredTitle
            }.onSuccess { (id, finalTitle) ->
                _uiState.update {
                    it.copy(
                        activePresetId = id,
                        activePresetTitle = finalTitle,
                        statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_preset_updated_folder, finalTitle, normalizedFolder)
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        statusBanner = context.getString(
                            phaindcrd.presenceforge.R.string.vm_err_save_failed,
                            e.message ?: e.javaClass.simpleName
                        )
                    )
                }
            }
        }
    }

    /**
     * Applies a built-in template cleanly: always replaces activity core, timer, party, and artwork
     * fields (preventing stale cover images from lingering) while preserving unrelated user-configured
     * custom buttons/links when the template does not specify them.
     */
    fun loadTemplate(templateId: String, templateActivity: ActivityModel, applyImmediately: Boolean = false) {
        updateActivityInternal(
            transform = { current ->
                templateActivity.copy(
                    buttons = templateActivity.buttons.ifEmpty { current.buttons },
                    detailsUrl = templateActivity.detailsUrl.ifBlank { current.detailsUrl },
                    stateUrl = templateActivity.stateUrl.ifBlank { current.stateUrl }
                )
            },
            clearActiveMarkers = false,
            autoPublishTypeSwitch = false
        )
        _uiState.update { it.copy(activeTemplateId = templateId, activePresetId = null, activePresetTitle = null) }
        val snap = _uiState.value
        val shouldPublish = applyImmediately || snap.keeper.status == KeeperPublishStatus.LIVE
        if (shouldPublish) {
            if (!AppIdValidator.isConfigured(snap.userPrefs.appId)) {
                if (applyImmediately) _uiState.update { it.copy(showMissingAppIdDialog = true) }
                return
            }
            val v = ActivityValidator.validate(snap.activity, snap.portalAssetUrls.keys)
            if (!v.isValid) {
                _uiState.update { it.copy(validation = v, statusBanner = v.errors.first()) }
                return
            }
            if (applyImmediately && automationCoordinator.config.value.enabled) {
                automationCoordinator.activateManualOverride(reason = "Applied template: $templateId")
            }
            val src = buildStudioPublishSource(snap)
            val started = PresenceKeeperService.startPublish(
                context,
                json.encodeToString(snap.activity),
                coalesceMs = 150L,
                publishedSourceJson = json.encodeToString(src)
            )
            if (!started) {
                _uiState.update { it.copy(statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_err_service_start)) }
            } else {
                _uiState.update { it.copy(statusBanner = null) }
            }
        }
    }

    /** Loads a saved preset into the Studio draft without sending anything to Discord. */
    fun loadPreset(entity: PresetEntity) {
        runCatching { json.decodeFromString<ActivityModel>(entity.activityJson) }
            .onSuccess { d ->
                updateActivityInternal(
                    transform = { d },
                    clearActiveMarkers = false,
                    autoPublishTypeSwitch = false
                )
                _uiState.update {
                    it.copy(
                        activeTemplateId = null,
                        activePresetId = entity.id,
                        activePresetTitle = entity.title,
                        statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_preset_loaded_draft, entity.title)
                    )
                }
            }
            .onFailure { e ->
                _uiState.update {
                    it.copy(
                        statusBanner = context.getString(
                            phaindcrd.presenceforge.R.string.vm_err_load_failed,
                            e.message ?: e.javaClass.simpleName
                        )
                    )
                }
            }
    }

    /** Validates and applies a saved preset through the existing Studio/Discord publish pipeline. */
    fun applyPreset(entity: PresetEntity) {
        val decoded = runCatching { json.decodeFromString<ActivityModel>(entity.activityJson) }
            .getOrElse { e ->
                _uiState.update {
                    it.copy(
                        statusBanner = context.getString(
                            phaindcrd.presenceforge.R.string.vm_preset_cannot_apply,
                            entity.title,
                            e.message ?: e.javaClass.simpleName
                        )
                    )
                }
                return
            }
        updateActivityInternal(
            transform = { decoded },
            clearActiveMarkers = false,
            autoPublishTypeSwitch = false
        )
        _uiState.update {
            it.copy(
                activeTemplateId = null,
                activePresetId = entity.id,
                activePresetTitle = entity.title
            )
        }
        val cur = _uiState.value
        if (!cur.prefsLoaded) {
            viewModelScope.launch {
                val loaded = appPreferences.prefs.first()
                _uiState.update { it.copy(prefsLoaded = true, userPrefs = loaded) }
                if (applyPresenceInternal(_uiState.value, overrideReason = "Applied preset: ${entity.title}")) {
                    _uiState.update {
                        it.copy(statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_preset_applying, entity.title))
                    }
                }
            }
            return
        }
        if (applyPresenceInternal(cur, overrideReason = "Applied preset: ${entity.title}")) {
            _uiState.update {
                it.copy(statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_preset_applying, entity.title))
            }
        }
    }
}
