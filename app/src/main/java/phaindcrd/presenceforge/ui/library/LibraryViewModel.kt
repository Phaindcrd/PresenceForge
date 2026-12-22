package phaindcrd.presenceforge.ui.library

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
import javax.inject.Inject

data class LibraryUiState(
    val searchQuery: String = "",
    val selectedFolder: String = "All",
    val favoritesOnly: Boolean = false,
    val statusMessage: String? = null,
    val urlCheckResult: UrlValidationOutcome? = null,
    val isValidatingUrl: Boolean = false,
    val isCroppingImage: Boolean = false,
    val isGeneratingQr: Boolean = false,
    val selectedPreviewStyleKey: String = PresenceTextStyle.REGULAR.name,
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
    private val imageAssetDao: ImageAssetDao,
    private val appPreferences: AppPreferences,
    private val json: Json
) : ViewModel() {
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    private val _qrPreview = MutableStateFlow<QrPreviewState?>(null)
    val qrPreview: StateFlow<QrPreviewState?> = _qrPreview.asStateFlow()

    val presets: StateFlow<List<PresetEntity>> = presetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val imageAssets: StateFlow<List<ImageAssetEntity>> = imageAssetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshPublicArtworkCatalog()
        viewModelScope.launch {
            appPreferences.prefs.collect { p ->
                val prevAppId = _uiState.value.configuredAppId
                _uiState.update {
                    it.copy(
                        selectedPreviewStyleKey = p.customization.previewTextStyleKey,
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
            _uiState.update { it.copy(statusMessage = "Created \"$uniqueTitle\"") }
        }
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
            _uiState.update { it.copy(statusMessage = "Updated \"$uniqueTitle\"") }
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
        _uiState.update { it.copy(statusMessage = "Duplicated as \"$dupTitle\"") }
    }

    fun selectPreviewTextStyle(style: PresenceTextStyle) = viewModelScope.launch {
        appPreferences.updateCustomization { it.copy(previewTextStyleKey = style.name) }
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
        _uiState.update { it.copy(statusMessage = "Saved \"$uniqueTitle\"") }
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
            _uiState.update { it.copy(statusMessage = "Imported ${list.size} preset(s)") }
        }.onFailure { err ->
            _uiState.update { it.copy(statusMessage = "Import failed: ${err.message}") }
        }
    }

    fun sharePreset(e: PresetEntity) {
        val ok = PresetTransfer.shareText(context, e.title, exportSingleJson(e))
        if (!ok) {
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_err_no_share_app_preset)) }
        }
    }

    fun validateImageUrl(raw: String, ghRaw: Boolean) = viewModelScope.launch {
        _uiState.update { it.copy(isValidatingUrl = true, urlCheckResult = null) }
        val target = if (ghRaw) GitHubRawHostAdapter().resolvePublicUrl(raw).getOrElse { raw.trim() } else raw.trim()
        _uiState.update { it.copy(isValidatingUrl = false, urlCheckResult = ImageUrlValidator.validate(target)) }
    }

    fun saveImageAsset(label: String, rawValue: String, ghRaw: Boolean, mime: String = "") {
        val trimmed = rawValue.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val resolved = if (ghRaw) GitHubRawHostAdapter().resolvePublicUrl(trimmed).getOrElse { trimmed } else trimmed
            val isUrl = resolved.startsWith("https://", ignoreCase = true) || resolved.startsWith("http://", ignoreCase = true)
            imageAssetDao.upsert(
                ImageAssetEntity(
                    label = label.trim().ifEmpty { resolved.substringAfterLast('/').take(24).ifBlank { context.getString(phaindcrd.presenceforge.R.string.vm_default_image_asset) } },
                    value = resolved,
                    isExternalUrl = isUrl,
                    mimeType = mime
                )
            )
            _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_msg_image_saved), urlCheckResult = null) }
        }
    }

    fun deleteImageAsset(asset: ImageAssetEntity) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            LocalImageStorage.deleteIfOwnedLocalFile(context, asset.value)
        }
        imageAssetDao.deleteById(asset.id)
        _uiState.update { it.copy(statusMessage = context.getString(phaindcrd.presenceforge.R.string.vm_msg_image_deleted)) }
    }

    fun cropGalleryImage(uri: Uri, zoom: Float) = viewModelScope.launch {
        _uiState.update { it.copy(isCroppingImage = true, statusMessage = null) }
        SquareImageCropper.cropTo1024Png(context, uri, zoom)
            .onSuccess { f ->
                val fileUri = Uri.fromFile(f).toString()
                imageAssetDao.upsert(
                    ImageAssetEntity(
                        label = f.nameWithoutExtension.take(24),
                        value = fileUri,
                        isExternalUrl = false,
                        mimeType = "image/png"
                    )
                )
                _uiState.update {
                    it.copy(
                        isCroppingImage = false,
                        statusMessage = "Saved 1024x1024 PNG to Library (${f.name})"
                    )
                }
            }
            .onFailure { e ->
                _uiState.update { it.copy(isCroppingImage = false, statusMessage = "Image import failed: ${e.message}") }
            }
    }
}
