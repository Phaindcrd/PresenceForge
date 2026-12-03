package phaindcrd.presenceforge.ui.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.data.prefs.AppPreferences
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
    val selectedPreviewStyleKey: String = PresenceTextStyle.REGULAR.name,
    val configuredAppId: Long = 0L,
    val portalAssetsState: PortalAssetsResult = PortalAssetsResult.Idle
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
    val presets: StateFlow<List<PresetEntity>> = presetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val imageAssets: StateFlow<List<ImageAssetEntity>> = imageAssetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            appPreferences.prefs.collect { p ->
                val prevAppId = _uiState.value.configuredAppId
                _uiState.update {
                    it.copy(
                        selectedPreviewStyleKey = p.customization.previewTextStyleKey,
                        configuredAppId = p.appId
                    )
                }
                if (AppIdValidator.isConfigured(p.appId) && prevAppId != p.appId) {
                    loadPortalAssets(forceRefresh = false)
                }
            }
        }
    }

    fun loadPortalAssets(forceRefresh: Boolean = true) = viewModelScope.launch {
        val appId = _uiState.value.configuredAppId
        if (!AppIdValidator.isConfigured(appId)) {
            _uiState.update { it.copy(portalAssetsState = PortalAssetsResult.Error("Set a valid Application ID in Settings first.")) }
            return@launch
        }
        _uiState.update { it.copy(portalAssetsState = PortalAssetsResult.Loading) }
        DiscordPortalAssetsClient.fetchAssets(appId, forceRefresh)
            .onSuccess { list -> _uiState.update { it.copy(portalAssetsState = PortalAssetsResult.Success(list)) } }
            .onFailure { err -> _uiState.update { it.copy(portalAssetsState = PortalAssetsResult.Error(err.message ?: "Failed to load Portal assets")) } }
    }

    fun onSearchChanged(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun onFolderSelected(f: String) = _uiState.update { it.copy(selectedFolder = f) }
    fun onToggleFavoritesOnly() = _uiState.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun toggleFavorite(id: Long) = viewModelScope.launch { presetDao.toggleFavorite(id) }
    fun deletePreset(id: Long) = viewModelScope.launch { presetDao.deleteById(id) }

    fun selectPreviewTextStyle(style: PresenceTextStyle) = viewModelScope.launch {
        appPreferences.updateCustomization { it.copy(previewTextStyleKey = style.name) }
    }

    fun saveTemplateToLibrary(t: AestheticTemplate) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        presetDao.upsert(
            PresetEntity(
                title = t.title,
                folder = t.folder,
                tagsJson = json.encodeToString(t.tags),
                activityJson = json.encodeToString(t.activity),
                createdAt = now,
                updatedAt = now
            )
        )
        _uiState.update { it.copy(statusMessage = "Saved \"${t.title}\"") }
    }

    fun exportAllJson(): String = PresetTransfer.encodeBundle(json, presets.value.mapNotNull { e ->
        runCatching {
            ExportedPreset(
                e.title,
                e.folder,
                runCatching { json.decodeFromString<List<String>>(e.tagsJson) }.getOrDefault(emptyList()),
                json.decodeFromString(e.activityJson)
            )
        }.getOrNull()
    })

    fun exportSingleJson(e: PresetEntity): String {
        val act = runCatching { json.decodeFromString<ActivityModel>(e.activityJson) }.getOrDefault(ActivityModel())
        val tags = runCatching { json.decodeFromString<List<String>>(e.tagsJson) }.getOrDefault(emptyList())
        return json.encodeToString(ExportedPreset(e.title, e.folder, tags, act))
    }

    fun importJson(raw: String) = viewModelScope.launch {
        PresetTransfer.decodeBundle(json, raw).onSuccess { list ->
            val now = System.currentTimeMillis()
            list.forEach { item ->
                presetDao.upsert(
                    PresetEntity(
                        title = item.title,
                        folder = item.folder,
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

    fun sharePreset(e: PresetEntity) = PresetTransfer.shareText(context, e.title, exportSingleJson(e))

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
                    label = label.trim().ifEmpty { resolved.substringAfterLast('/').take(24).ifBlank { "Image Asset" } },
                    value = resolved,
                    isExternalUrl = isUrl,
                    mimeType = mime
                )
            )
            _uiState.update { it.copy(statusMessage = "Saved image asset") }
        }
    }

    fun deleteImageAsset(asset: ImageAssetEntity) = viewModelScope.launch {
        LocalImageStorage.deleteIfOwnedLocalFile(context, asset.value)
        imageAssetDao.deleteById(asset.id)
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
