package phaindcrd.presenceforge.ui.library

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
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
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val images by viewModel.imageAssets.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showImport by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        PillSegmentRow(listOf("Presets", "Templates", "Images", "Style"), selectedTab, { selectedTab = it })
        ui.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MutedGrey, modifier = Modifier.padding(top = 6.dp)) }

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
                    item { OutlinedTextField(value = ui.searchQuery, onValueChange = viewModel::onSearchChanged, label = { Text("Search presets or tags") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = ui.favoritesOnly, onClick = viewModel::onToggleFavoritesOnly, label = { Text("Favorites") })
                            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(viewModel.exportAllJson())) }) { Text("Export JSON") }
                            OutlinedButton(onClick = { showImport = true }) { Text("Import") }
                        }
                    }
                    item { LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(folders) { f -> FilterChip(selected = ui.selectedFolder == f, onClick = { viewModel.onFolderSelected(f) }, label = { Text(f) }) } } }
                    if (filtered.isEmpty()) {
                        item { Text("No presets yet. Save one from Studio or pick a Template.", color = MutedGrey, style = MaterialTheme.typography.bodySmall) }
                    }
                    items(filtered, key = { it.id }) { p ->
                        DarkGreyCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(p.title, fontWeight = FontWeight.SemiBold); Text(p.folder, style = MaterialTheme.typography.labelSmall, color = MutedGrey) }
                                IconButton(onClick = { viewModel.toggleFavorite(p.id) }) { Icon(if (p.favorite) Icons.Default.Star else Icons.Default.StarBorder, "Favorite", tint = if (p.favorite) WarningAmber else MutedGrey) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(onClick = { onLoadPreset(p) }) { Text("Load") }
                                OutlinedButton(onClick = { viewModel.sharePreset(p) }) { Text("Share") }
                                IconButton(onClick = { qrBitmap = PresetTransfer.generateQrBitmap(viewModel.exportSingleJson(p)) }) { Icon(Icons.Default.QrCode, "QR") }
                                IconButton(onClick = { viewModel.deletePreset(p.id) }) { Icon(Icons.Default.Delete, "Delete") }
                            }
                        }
                    }
                }
            }
            1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                items(BuiltInTemplates.all, key = { it.id }) { tpl ->
                    DarkGreyCard {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tpl.title, fontWeight = FontWeight.SemiBold)
                                Text("${tpl.activity.type.label} · ${tpl.activity.name}", style = MaterialTheme.typography.bodySmall, color = MutedGrey)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(onClick = { onLoadTemplate(tpl.activity) }) { Text("Use") }
                                IconButton(onClick = { viewModel.saveTemplateToLibrary(tpl) }) { Icon(Icons.Default.BookmarkAdd, "Save") }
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
        AlertDialog(onDismissRequest = { qrBitmap = null }, title = { Text("Preset QR Code") }, text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Image(bmp.asImageBitmap(), "QR", Modifier.size(240.dp)) } }, confirmButton = { TextButton(onClick = { qrBitmap = null }) { Text("Close") } })
    }
    if (showImport) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showImport = false }, title = { Text("Import JSON") }, text = { OutlinedTextField(value = raw, onValueChange = { raw = it }, minLines = 4, maxLines = 8) }, confirmButton = { TextButton(onClick = { viewModel.importJson(raw); showImport = false }) { Text("Import") } }, dismissButton = { TextButton(onClick = { showImport = false }) { Text("Cancel") } })
    }
}

@Composable
private fun ImageManagerPane(
    images: List<ImageAssetEntity>, ui: LibraryUiState,
    onValidate: (String, Boolean) -> Unit, onSave: (String, String, Boolean, String) -> Unit,
    onDelete: (Long) -> Unit, onCrop: (android.net.Uri, Float) -> Unit, onApply: (String, Boolean) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var urlOrKey by remember { mutableStateOf("") }
    var ghRaw by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) onCrop(uri, zoom) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            DarkGreyCard {
                Text("Image URL (PNG/JPG/GIF/WebP/AVIF) or Asset Key", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = urlOrKey, onValueChange = { urlOrKey = it }, label = { Text("https:// URL or asset key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Convert GitHub blob -> raw", style = MaterialTheme.typography.bodySmall, color = MutedGrey)
                    Switch(checked = ghRaw, onCheckedChange = { ghRaw = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onValidate(urlOrKey, ghRaw) }, enabled = !ui.isValidatingUrl) { Text(if (ui.isValidatingUrl) "Checking…" else "Validate") }
                    Button(onClick = { onSave(label, urlOrKey, urlOrKey.trim().startsWith("https://"), ui.urlCheckResult?.mimeType.orEmpty()) }) { Text("Save") }
                }
                ui.urlCheckResult?.let { Text(it.message, color = if (it.ok) SuccessGreen else ErrorRed, style = MaterialTheme.typography.bodySmall) }
                if (urlOrKey.startsWith("https://")) {
                    Spacer(Modifier.height(6.dp))
                    AsyncImage(model = urlOrKey, contentDescription = "Preview", contentScale = ContentScale.Crop, modifier = Modifier.size(92.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceElevated))
                }
            }
        }
        item {
            DarkGreyCard {
                Text("1:1 Cropper (1024x1024 PNG)", fontWeight = FontWeight.SemiBold)
                Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 1f..3f)
                OutlinedButton(onClick = { picker.launch("image/*") }) { Text("Pick & Crop Photo") }
            }
        }
        items(images, key = { it.id }) { img ->
            DarkGreyCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (img.isExternalUrl) AsyncImage(model = img.value, contentDescription = img.label, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                    else Icon(Icons.Default.Image, null, Modifier.size(36.dp))
                    Column(Modifier.weight(1f)) { Text(img.label, fontWeight = FontWeight.SemiBold); Text(img.value, style = MaterialTheme.typography.labelSmall, color = MutedGrey, maxLines = 1) }
                    TextButton(onClick = { onApply(img.value, true) }) { Text("Large") }
                    TextButton(onClick = { onApply(img.value, false) }) { Text("Small") }
                    IconButton(onClick = { onDelete(img.id) }) { Icon(Icons.Default.Delete, "Delete") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleHelperPane() {
    val clipboard = LocalClipboardManager.current
    var sample by remember { mutableStateOf("PresenceForge") }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        item { OutlinedTextField(value = sample, onValueChange = { sample = it }, label = { Text("Text to stylize") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        items(UnicodeFontStyle.entries) { style ->
            val out = remember(sample, style) { StyleHelper.transform(sample, style) }
            DarkGreyCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(style.label, style = MaterialTheme.typography.labelSmall, color = MutedGrey); Text(out) }
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(out)) }) { Text("Copy") }
                }
            }
        }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { StyleHelper.separators.forEach { s -> AssistChip(onClick = { clipboard.setText(AnnotatedString(s)) }, label = { Text(s) }) } } }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { StyleHelper.emojis.forEach { e -> AssistChip(onClick = { clipboard.setText(AnnotatedString(e)) }, label = { Text(e) }) } } }
    }
}
