package phaindcrd.presenceforge.ui.library

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.db.ImageAssetEntity
import phaindcrd.presenceforge.data.db.PresetEntity
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onLoadPreset: (PresetEntity) -> Unit,
    onLoadTemplate: (ActivityModel) -> Unit,
    onApplyImageToStudio: (String, Boolean) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val semantic = LocalPresenceColors.current
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val images by viewModel.imageAssets.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var templateCategory by remember { mutableStateOf("All") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showImport by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        PillSegmentRow(
            items = listOf(
                stringResource(R.string.lib_tab_presets),
                stringResource(R.string.lib_tab_templates),
                stringResource(R.string.lib_tab_images),
                stringResource(R.string.lib_tab_style)
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        ui.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText, modifier = Modifier.padding(top = 6.dp)) }

        when (selectedTab) {
            0 -> {
                val folders = remember(presets) { listOf("All") + presets.map { it.folder }.distinct().sorted() }
                val filtered = remember(presets, ui.searchQuery, ui.selectedFolder, ui.favoritesOnly) {
                    presets.filter { p ->
                        (ui.selectedFolder == "All" || p.folder == ui.selectedFolder) &&
                            (!ui.favoritesOnly || p.favorite) &&
                            (ui.searchQuery.isBlank() || p.title.contains(ui.searchQuery, true) || p.tagsJson.contains(ui.searchQuery, true))
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                    item { OutlinedTextField(value = ui.searchQuery, onValueChange = viewModel::onSearchChanged, label = { Text(stringResource(R.string.lib_search_hint)) }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = ui.favoritesOnly, onClick = viewModel::onToggleFavoritesOnly, label = { Text(stringResource(R.string.lib_favorites)) })
                            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(viewModel.exportAllJson())) }) { Text(stringResource(R.string.lib_export_json)) }
                            OutlinedButton(onClick = { showImport = true }) { Text(stringResource(R.string.lib_import_json)) }
                        }
                    }
                    item { LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(folders) { f -> FilterChip(selected = ui.selectedFolder == f, onClick = { viewModel.onFolderSelected(f) }, label = { Text(f) }) } } }
                    if (filtered.isEmpty()) {
                        item { Text(stringResource(R.string.lib_empty_presets), color = semantic.mutedText, style = MaterialTheme.typography.bodySmall) }
                    }
                    items(filtered, key = { it.id }) { p ->
                        ThemedCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(p.title, fontWeight = FontWeight.SemiBold); Text(p.folder, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText) }
                                IconButton(onClick = { viewModel.toggleFavorite(p.id) }) { Icon(if (p.favorite) Icons.Default.Star else Icons.Default.StarBorder, stringResource(R.string.lib_favorites), tint = if (p.favorite) semantic.warning else semantic.mutedText) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(onClick = { onLoadPreset(p) }) { Text(stringResource(R.string.lib_load)) }
                                OutlinedButton(onClick = { viewModel.sharePreset(p) }) { Text(stringResource(R.string.lib_share)) }
                                IconButton(onClick = { qrBitmap = PresetTransfer.generateQrBitmap(viewModel.exportSingleJson(p)) }) { Icon(Icons.Default.QrCode, stringResource(R.string.lib_qr_title)) }
                                IconButton(onClick = { viewModel.deletePreset(p.id) }) { Icon(Icons.Default.Delete, stringResource(R.string.action_delete)) }
                            }
                        }
                    }
                }
            }
            1 -> {
                val cats = remember { listOf("All") + BuiltInTemplates.all.map { it.folder }.distinct() }
                val shown = remember(templateCategory) {
                    if (templateCategory == "All") BuiltInTemplates.all else BuiltInTemplates.all.filter { it.folder == templateCategory }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(cats) { c -> FilterChip(selected = templateCategory == c, onClick = { templateCategory = c }, label = { Text(c) }) }
                        }
                    }
                    items(shown, key = { it.id }) { tpl ->
                        ThemedCard {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tpl.title, fontWeight = FontWeight.SemiBold)
                                    Text("${tpl.folder} · ${tpl.activity.type.label} · ${tpl.activity.name}", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalButton(onClick = { onLoadTemplate(tpl.activity) }) { Text(stringResource(R.string.lib_use)) }
                                    IconButton(onClick = { viewModel.saveTemplateToLibrary(tpl) }) { Icon(Icons.Default.BookmarkAdd, stringResource(R.string.action_save)) }
                                }
                            }
                        }
                    }
                }
            }
            2 -> ImageManagerPane(images, ui, viewModel::validateImageUrl, viewModel::saveImageAsset, viewModel::deleteImageAsset, viewModel::cropGalleryImage, onApplyImageToStudio)
            else -> StyleHelperPane()
        }
    }

    qrBitmap?.let { bmp ->
        AlertDialog(
            onDismissRequest = { qrBitmap = null },
            title = { Text(stringResource(R.string.lib_qr_title)) },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Image(bmp.asImageBitmap(), stringResource(R.string.lib_qr_title), Modifier.size(240.dp)) } },
            confirmButton = { TextButton(onClick = { qrBitmap = null }) { Text(stringResource(R.string.action_close)) } }
        )
    }
    if (showImport) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text(stringResource(R.string.lib_import_title)) },
            text = { OutlinedTextField(value = raw, onValueChange = { raw = it }, label = { Text(stringResource(R.string.lib_import_hint)) }, minLines = 4, maxLines = 8) },
            confirmButton = { TextButton(onClick = { viewModel.importJson(raw); showImport = false }) { Text(stringResource(R.string.lib_import_json)) } },
            dismissButton = { TextButton(onClick = { showImport = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun ImageManagerPane(
    images: List<ImageAssetEntity>, ui: LibraryUiState,
    onValidate: (String, Boolean) -> Unit, onSave: (String, String, Boolean, String) -> Unit,
    onDelete: (Long) -> Unit, onCrop: (android.net.Uri, Float) -> Unit, onApply: (String, Boolean) -> Unit
) {
    val semantic = LocalPresenceColors.current
    var label by remember { mutableStateOf("") }
    var urlOrKey by remember { mutableStateOf("") }
    var ghRaw by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val context = LocalContext.current
    var searchKeyword by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onCrop(uri, zoom) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            ThemedCard {
                Text(stringResource(R.string.lib_img_header), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text(stringResource(R.string.lib_img_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = urlOrKey, onValueChange = { urlOrKey = it }, label = { Text(stringResource(R.string.lib_img_value)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.lib_img_gh_raw), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    Switch(checked = ghRaw, onCheckedChange = { ghRaw = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onValidate(urlOrKey, ghRaw) }, enabled = !ui.isValidatingUrl) {
                        Text(stringResource(if (ui.isValidatingUrl) R.string.lib_img_checking else R.string.lib_img_validate))
                    }
                    Button(onClick = { onSave(label, urlOrKey, urlOrKey.trim().startsWith("https://"), ui.urlCheckResult?.mimeType.orEmpty()) }) {
                        Text(stringResource(R.string.action_save))
                    }
                }
                ui.urlCheckResult?.let { Text(it.message, color = if (it.ok) semantic.success else semantic.error, style = MaterialTheme.typography.bodySmall) }
                if (urlOrKey.startsWith("https://")) {
                    Spacer(Modifier.height(6.dp))
                    AsyncImage(model = urlOrKey, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(92.dp).clip(RoundedCornerShape(14.dp)).background(semantic.elevatedSurface))
                }
            }
        }
        item {
            ThemedCard {
                Text(stringResource(R.string.lib_img_crop_title), fontWeight = FontWeight.SemiBold)
                Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 1f..3f)
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(stringResource(R.string.lib_img_crop_btn)) }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.lib_img_search_title), fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = searchKeyword, onValueChange = { searchKeyword = it }, label = { Text(stringResource(R.string.lib_img_search_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExternalImageSearchLauncher.Source.entries.forEach { src ->
                        AssistChip(onClick = { ExternalImageSearchLauncher.openInBrowser(context, src, searchKeyword) }, label = { Text(src.label) })
                    }
                }
            }
        }
        items(images, key = { it.id }) { img ->
            ThemedCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (img.isExternalUrl) AsyncImage(model = img.value, contentDescription = img.label, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                    else Icon(Icons.Default.Image, null, Modifier.size(36.dp))
                    Column(Modifier.weight(1f)) { Text(img.label, fontWeight = FontWeight.SemiBold); Text(img.value, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 1) }
                    TextButton(onClick = { onApply(img.value, true) }) { Text(stringResource(R.string.lib_img_set_large)) }
                    TextButton(onClick = { onApply(img.value, false) }) { Text(stringResource(R.string.lib_img_set_small)) }
                    IconButton(onClick = { onDelete(img.id) }) { Icon(Icons.Default.Delete, stringResource(R.string.action_delete)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleHelperPane() {
    val semantic = LocalPresenceColors.current
    val clipboard = LocalClipboardManager.current
    var sample by remember { mutableStateOf("PresenceForge") }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item { OutlinedTextField(value = sample, onValueChange = { sample = it }, label = { Text(stringResource(R.string.lib_style_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        items(UnicodeFontStyle.entries) { style ->
            val out = remember(sample, style) { StyleHelper.transform(sample, style) }
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(style.label, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText); Text(out) }
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(out)) }) { Text(stringResource(R.string.lib_copy)) }
                }
            }
        }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { StyleHelper.separators.forEach { s -> AssistChip(onClick = { clipboard.setText(AnnotatedString(s)) }, label = { Text(s) }) } } }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { StyleHelper.emojis.forEach { e -> AssistChip(onClick = { clipboard.setText(AnnotatedString(e)) }, label = { Text(e) }) } } }
    }
}
