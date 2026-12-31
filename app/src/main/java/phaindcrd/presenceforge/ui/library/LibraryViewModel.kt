package phaindcrd.presenceforge.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.service.DiagnosticsLogger
import java.io.ByteArrayOutputStream
import javax.inject.Inject

data class LibraryUiState(
    val searchQuery: String = "",
    val selectedFolder: String = "All",
    val favoritesOnly: Boolean = false,
    val sortOrder: PresetSortOrder = PresetSortOrder.RECENTLY_EDITED,
    val statusMessage: String? = null,
    val isGeneratingQr: Boolean = false,
    val customization: CustomizationPrefs = CustomizationPrefs(),
    val configuredAppId: Long = 0L,
    val portalAssetsState: PortalAssetsResult = PortalAssetsResult.Idle,
    val portalAssetUrls: Map<String, String> = emptyMap(),
    val favoriteTemplateIds: Set<String> = emptySet(),
    val publicArtworkState: PublicArtworkCatalogState = PublicArtworkCatalogState.Idle
)

data class QrPreviewState(
    val title: String,
    val bitmap: Bitmap
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val presetDao: PresetDao,
    private val appPreferences: AppPreferences,
    private val json: Json
) : ViewModel() {
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private val _qrPreview = MutableStateFlow<QrPreviewState?>(null)
    val qrPreview: StateFlow<QrPreviewState?> = _qrPreview.asStateFlow()
    private val _pendingImport = MutableStateFlow<PresetImportPreview?>(null)
    val pendingImport: StateFlow<PresetImportPreview?> = _pendingImport.asStateFlow()

    val presets: StateFlow<List<PresetEntity>> = presetDao.observeAll()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshPublicArtworkCatalog()
        viewModelScope.launch {
            appPreferences.prefs
                .catch { /* keep default state on transient prefs error */ }
                .collect { p ->
                    val prevAppId = _uiState.value.configuredAppId
                    _uiState.update {
                        it.copy(
                            customization = p.customization,
                            configuredAppId = p.appId,
                            favoriteTemplateIds = p.favoriteTemplateIds
                        )
                    }
                    if (AppIdValidator.isConfigured(p.appId) && prevAppId != p.appId) {
                        loadPortalAssets(forceRefresh = false)
                    }
                }
        }
    }

    fun refreshPublicArtworkCatalog() = viewModelScope.launch {
        _uiState.update { it.copy(publicArtworkState = PublicArtworkCatalogState.Loading) }
        val loaded = ArtworkManifestCatalog.fetchAndSync()
        _uiState.update { it.copy(publicArtworkState = loaded) }
    }

    fun toggleFavoriteTemplate(templateId: String) = viewModelScope.launch {
        appPreferences.toggleFavoriteTemplate(templateId)
    }

    fun loadPortalAssets(forceRefresh: Boolean = true) = viewModelScope.launch {
        val appId = _uiState.value.configuredAppId
        if (!AppIdValidator.isConfigured(appId)) {
            _uiState.update { it.copy(portalAssetsState = PortalAssetsResult.Error(context.getString(phaindcrd.presenceforge.R.string.vm_err_set_app_id_first))) }
            return@launch
        }
        _uiState.update { it.copy(portalAssetsState = PortalAssetsResult.Loading) }
        DiscordPortalAssetsClient.fetchAssets(appId, forceRefresh)
            .onSuccess { list ->
                _uiState.update {
                    it.copy(
                        portalAssetsState = PortalAssetsResult.Success(list),
                        portalAssetUrls = list.associate { a -> a.key to a.previewUrl }
                    )
                }
            }
            .onFailure { err -> _uiState.update { it.copy(portalAssetsState = PortalAssetsResult.Error(err.message ?: context.getString(phaindcrd.presenceforge.R.string.vm_err_load_portal_assets))) } }
    }

    fun onSearchChanged(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun onFolderSelected(f: String) = _uiState.update { it.copy(selectedFolder = f) }
    fun onToggleFavoritesOnly() = _uiState.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun onSortOrderChanged(order: PresetSortOrder) = _uiState.update { it.copy(sortOrder = order) }
    fun toggleFavorite(id: Long) = viewModelScope.launch { presetDao.toggleFavorite(id) }
    fun deletePreset(id: Long) = viewModelScope.launch {
        presetDao.deleteById(id)
        val auto = appPreferences.prefs.first().automation
        val cleanedRot = auto.rotationPresetIds.filter { it != id }
        val fallbackRemoved = auto.fallbackPresetId == id
        if (cleanedRot.size != auto.rotationPresetIds.size || fallbackRemoved) {
            val nextPolicy = if (fallbackRemoved && FallbackPolicy.fromKey(auto.fallbackPolicyKey) == FallbackPolicy.APPLY_DEFAULT_PRESET) {
                FallbackPolicy.KEEP_CURRENT.name
            } else {
                auto.fallbackPolicyKey
            }
            appPreferences.setAutomationPrefs(
                auto.copy(
                    rotationPresetIds = cleanedRot,
                    fallbackPresetId = if (fallbackRemoved) 0L else auto.fallbackPresetId,
                    fallbackPolicyKey = nextPolicy
                )
            )
        }
        _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_msg_preset_deleted)) }
    }

    fun decodeActivity(entity: PresetEntity): ActivityModel? =
        runCatching { json.decodeFromString<ActivityModel>(entity.activityJson) }.getOrNull()

    fun createPreset(title: String, folder: String, activity: ActivityModel) {
        val v = ActivityValidator.validate(activity, _uiState.value.portalAssetUrls.keys)
        if (!v.isValid) {
            _uiState.update { it.copy(statusMessage = v.errors.first()) }
            return
        }
        viewModelScope.launch {
            val existingTitles = presetDao.observeAll().first().map { it.title }
            val uniqueTitle = PresetTransfer.deduplicateTitle(
                desired = title.ifBlank { activity.name.ifBlank { context.getString(phaindcrd.presenceforge.R.string.vm_untitled_preset) } },
                existingTitles = existingTitles
            )
            val cleanFolder = PresetTransfer.normalizeFolder(folder)
            val now = System.currentTimeMillis()
            presetDao.upsert(
                PresetEntity(
                    title = uniqueTitle,
                    folder = cleanFolder,
                    activityJson = json.encodeToString(activity),
                    createdAt = now,
                    updatedAt = now
                )
            )
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_preset_created, uniqueTitle)) }
        }
    }

    fun notifyStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    /**
     * Edits only the persisted preset row; never mutates the active Studio draft or live Discord presence.
     */
    fun updatePreset(existing: PresetEntity, newTitle: String, newFolder: String, updatedActivity: ActivityModel) {
        val v = ActivityValidator.validate(updatedActivity, _uiState.value.portalAssetUrls.keys)
        if (!v.isValid) {
            _uiState.update { it.copy(statusMessage = v.errors.first()) }
            return
        }
        viewModelScope.launch {
            val existingTitles = presetDao.observeAll().first().map { it.title }
            val uniqueTitle = PresetTransfer.deduplicateTitle(
                desired = newTitle.ifBlank { existing.title },
                existingTitles = existingTitles,
                ignoreCurrentTitle = existing.title
            )
            val cleanFolder = PresetTransfer.normalizeFolder(newFolder)
            presetDao.upsert(
                existing.copy(
                    title = uniqueTitle,
                    folder = cleanFolder,
                    activityJson = json.encodeToString(updatedActivity),
                    updatedAt = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_preset_updated, uniqueTitle)) }
        }
    }

    fun duplicatePreset(entity: PresetEntity) = viewModelScope.launch {
        val existingTitles = presetDao.observeAll().first().map { it.title }
        val dupTitle = PresetTransfer.buildDuplicateTitle(entity.title, existingTitles)
        val now = System.currentTimeMillis()
        presetDao.upsert(
            entity.copy(
                id = 0,
                title = dupTitle,
                folder = PresetTransfer.normalizeFolder(entity.folder),
                favorite = false,
                createdAt = now,
                updatedAt = now
            )
        )
        _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_preset_duplicated, dupTitle)) }
    }

    fun saveTemplateToLibrary(
        t: AestheticTemplate,
        decorationLevel: DecorationLevel = DecorationLevel.CLEAN,
        activityOverride: ActivityModel? = null
    ) = viewModelScope.launch {
        val existingTitles = presetDao.observeAll().first().map { it.title }
        val uniqueTitle = PresetTransfer.deduplicateTitle(t.title, existingTitles)
        val now = System.currentTimeMillis()
        presetDao.upsert(
            PresetEntity(
                title = uniqueTitle,
                folder = PresetTransfer.normalizeFolder(t.folder),
                tagsJson = json.encodeToString(t.tags),
                activityJson = json.encodeToString(activityOverride ?: t.decoratedActivity(decorationLevel)),
                createdAt = now,
                updatedAt = now
            )
        )
        _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_preset_saved, uniqueTitle)) }
    }

    fun exportAllJson(): String = PresetTransfer.encodeBundle(json, presets.value.mapNotNull { e ->
        runCatching {
            ExportedPreset(
                e.title,
                PresetTransfer.normalizeFolder(e.folder),
                runCatching { json.decodeFromString<List<String>>(e.tagsJson) }.getOrDefault(emptyList()),
                json.decodeFromString(e.activityJson)
            )
        }.getOrNull()
    })

    fun exportSingleJson(e: PresetEntity): String {
        val act = runCatching { json.decodeFromString<ActivityModel>(e.activityJson) }.getOrDefault(ActivityModel())
        val tags = runCatching { json.decodeFromString<List<String>>(e.tagsJson) }.getOrDefault(emptyList())
        return PresetTransfer.encodeSingle(json, ExportedPreset(e.title, PresetTransfer.normalizeFolder(e.folder), tags, act))
    }

    fun generateQrAsync(e: PresetEntity) = viewModelScope.launch {
        _uiState.update { it.copy(isGeneratingQr = true) }
        val act = runCatching { json.decodeFromString<ActivityModel>(e.activityJson) }.getOrDefault(ActivityModel())
        val tags = runCatching { json.decodeFromString<List<String>>(e.tagsJson) }.getOrDefault(emptyList())
        val compact = PresetTransfer.encodeSingleCompact(ExportedPreset(e.title, PresetTransfer.normalizeFolder(e.folder), tags, act))
        val bmp = withContext(Dispatchers.Default) {
            PresetTransfer.generateQrBitmap(compact)
        }
        _uiState.update { it.copy(isGeneratingQr = false) }
        if (bmp != null) {
            _qrPreview.value = QrPreviewState(e.title, bmp)
        } else {
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_err_qr_too_large)) }
        }
    }

    fun dismissQr() {
        _qrPreview.value = null
    }

    fun exportPresetToUri(e: PresetEntity, uri: Uri) = viewModelScope.launch {
        try {
            val payload = exportSingleJson(e)
            withContext(Dispatchers.IO) {
                val out = context.contentResolver.openOutputStream(uri, "wt")
                    ?: error(context.getString(phaindcrd.presenceforge.R.string.vm_err_open_dest_file))
                out.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            }
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.lib_export_file_saved, e.title)) }
            DiagnosticsLogger.info("PRESET", "Exported preset '${e.title}' to SAF JSON file", code = "PRESET_EXPORT_OK")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_err_export_failed, msg)) }
            DiagnosticsLogger.error("PRESET", "Preset SAF export failed: $msg", code = "PRESET_EXPORT_ERR")
        }
    }

    fun inspectImportText(raw: String) = viewModelScope.launch {
        val existingTitles = presetDao.observeAll().first().map { it.title }
        val portalKeys = _uiState.value.portalAssetUrls.keys
        val inspected = withContext(Dispatchers.Default) {
            PresetTransfer.inspectImport(json, raw, existingTitles, portalKeys)
        }
        inspected.onSuccess { preview ->
            _pendingImport.value = preview
        }.onFailure { err ->
            val msg = err.message ?: err.javaClass.simpleName
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_err_import_failed, msg)) }
            DiagnosticsLogger.error("PRESET", "Preset import inspection failed: $msg", code = "PRESET_IMPORT_ERR")
        }
    }

    fun inspectImportUri(uri: Uri) = viewModelScope.launch {
        try {
            val raw = withContext(Dispatchers.IO) {
                val input = context.contentResolver.openInputStream(uri)
                    ?: error(context.getString(phaindcrd.presenceforge.R.string.vm_err_open_selected_file))
                input.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        total += read
                        require(total <= PresetTransfer.MAX_IMPORT_BYTES) {
                            "File exceeds 512 KB safety limit."
                        }
                        out.write(buf, 0, read)
                    }
                    out.toString(Charsets.UTF_8.name())
                }
            }
            inspectImportText(raw)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val msg = t.message ?: t.javaClass.simpleName
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_err_import_failed, msg)) }
            DiagnosticsLogger.error("PRESET", "Preset SAF read failed: $msg", code = "PRESET_IMPORT_ERR")
        }
    }

    fun cancelPendingImport() {
        _pendingImport.value = null
    }

    fun confirmPendingImport() = viewModelScope.launch {
        val preview = _pendingImport.value ?: return@launch
        val validItems = preview.items.filter { it.isValid }
        if (validItems.isEmpty()) {
            _pendingImport.value = null
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.lib_import_none_valid)) }
            return@launch
        }
        val existingTitles = presetDao.observeAll().first().map { it.title }.toMutableList()
        val now = System.currentTimeMillis()
        validItems.forEach { item ->
            val uniqueTitle = PresetTransfer.deduplicateTitle(item.sanitizedPreset.title, existingTitles)
            existingTitles += uniqueTitle
            presetDao.upsert(
                PresetEntity(
                    title = uniqueTitle,
                    folder = PresetTransfer.normalizeFolder(item.sanitizedPreset.folder),
                    tagsJson = json.encodeToString(item.sanitizedPreset.tags),
                    activityJson = json.encodeToString(item.sanitizedPreset.activity),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        _pendingImport.value = null
        _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.lib_import_done, validItems.size)) }
        DiagnosticsLogger.info("PRESET", "Imported ${validItems.size} preset(s) via preview confirmation", code = "PRESET_IMPORT_OK")
    }

    fun importJson(raw: String) = viewModelScope.launch {
        val decoded = withContext(Dispatchers.Default) {
            PresetTransfer.decodeBundle(json, raw)
        }
        decoded.onSuccess { list ->
            val existingTitles = presetDao.observeAll().first().map { it.title }.toMutableList()
            val now = System.currentTimeMillis()
            list.forEach { item ->
                val uniqueTitle = PresetTransfer.deduplicateTitle(item.title, existingTitles)
                existingTitles += uniqueTitle
                presetDao.upsert(
                    PresetEntity(
                        title = uniqueTitle,
                        folder = PresetTransfer.normalizeFolder(item.folder),
                        tagsJson = json.encodeToString(item.tags),
                        activityJson = json.encodeToString(item.activity),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.lib_import_done, list.size)) }
        }.onFailure { err ->
            val msg = err.message ?: err.javaClass.simpleName
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_err_import_failed, msg)) }
            DiagnosticsLogger.error("PRESET", "Preset import failed: $msg", code = "PRESET_IMPORT_ERR")
        }
    }

    fun sharePreset(e: PresetEntity) {
        val ok = PresetTransfer.shareText(context, e.title, exportSingleJson(e))
        if (!ok) {
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_err_no_share_app_preset)) }
        }
    }
}
