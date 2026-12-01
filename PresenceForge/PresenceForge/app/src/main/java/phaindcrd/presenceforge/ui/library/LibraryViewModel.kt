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
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import javax.inject.Inject

data class LibraryUiState(
    val searchQuery: String = "",
    val selectedFolder: String = "All",
    val favoritesOnly: Boolean = false,
    val statusMessage: String? = null,
    val urlCheckResult: UrlValidationOutcome? = null,
    val isValidatingUrl: Boolean = false
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val presetDao: PresetDao,
    private val imageAssetDao: ImageAssetDao,
    private val json: Json
) : ViewModel() {
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()
    val presets: StateFlow<List<PresetEntity>> = presetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val imageAssets: StateFlow<List<ImageAssetEntity>> = imageAssetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onSearchChanged(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun onFolderSelected(f: String) = _uiState.update { it.copy(selectedFolder = f) }
    fun onToggleFavoritesOnly() = _uiState.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun toggleFavorite(id: Long) = viewModelScope.launch { presetDao.toggleFavorite(id) }
    fun deletePreset(id: Long) = viewModelScope.launch { presetDao.deleteById(id) }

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
        val target = if (ghRaw) GitHubRawHostAdapter().resolvePublicUrl(raw).getOrElse { raw } else raw.trim()
        _uiState.update { it.copy(isValidatingUrl = false, urlCheckResult = ImageUrlValidator.validate(target)) }
    }

    fun saveImageAsset(label: String, value: String, isUrl: Boolean, mime: String = "") {
        if (value.isBlank()) return
        viewModelScope.launch {
            imageAssetDao.upsert(
                ImageAssetEntity(
                    label = label.trim().ifEmpty { value.take(24) },
                    value = value.trim(),
                    isExternalUrl = isUrl,
                    mimeType = mime
                )
            )
            _uiState.update { it.copy(statusMessage = "Saved image asset") }
        }
    }

    fun deleteImageAsset(id: Long) = viewModelScope.launch { imageAssetDao.deleteById(id) }

    fun cropGalleryImage(uri: Uri, zoom: Float) = viewModelScope.launch {
        SquareImageCropper.cropTo1024Png(context, uri, zoom)
            .onSuccess { f -> _uiState.update { it.copy(statusMessage = "Cropped 1024x1024 PNG ready (${f.name})") } }
            .onFailure { e -> _uiState.update { it.copy(statusMessage = "Crop failed: ${e.message}") } }
    }
}
