package phaindcrd.presenceforge.ui.library

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.db.ImageAssetEntity
import phaindcrd.presenceforge.data.db.PresetEntity
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.ui.components.ImageSourceClassifier
import phaindcrd.presenceforge.ui.components.ImageSourceKind
import phaindcrd.presenceforge.ui.components.ManagedAsyncImage
import phaindcrd.presenceforge.ui.preview.previewFontFamilyOverride
import phaindcrd.presenceforge.ui.preview.previewFontStyle
import phaindcrd.presenceforge.ui.preview.previewFontWeight
import phaindcrd.presenceforge.ui.preview.previewLetterSpacing
import phaindcrd.presenceforge.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onLoadPreset: (PresetEntity) -> Unit,
    onLoadTemplate: (String, ActivityModel, Boolean) -> Unit,
    activeTemplateId: String? = null,
    onApplyImageToStudio: (String, Boolean) -> Unit,
    onApplyStyledTextToStudio: (String) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val semantic = LocalPresenceColors.current
    val reducedMotion = LocalReducedMotion.current
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val images by viewModel.imageAssets.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var templateCategory by rememberSaveable { mutableStateOf("All") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showImport by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(8.dp))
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

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (targetState >= initialState) 1 else -1
                    (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(190, easing = FastOutSlowInEasing)) { (it * 0.06f * dir).toInt() }) togetherWith
                        (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -(it * 0.05f * dir).toInt() })
                }
            },
            label = "librarySubTabTransition",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                0 -> {
                    val folders = remember(presets) { listOf("All") + presets.map { it.folder }.distinct().sorted() }
                    val filtered = remember(presets, ui.searchQuery, ui.selectedFolder, ui.favoritesOnly) {
                        presets.filter { p ->
                            (ui.selectedFolder == "All" || p.folder == ui.selectedFolder) &&
                                (!ui.favoritesOnly || p.favorite) &&
                                (ui.searchQuery.isBlank() || p.title.contains(ui.searchQuery, true) || p.tagsJson.contains(ui.searchQuery, true))
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                        item(key = "preset_search") {
                            OutlinedTextField(
                                value = ui.searchQuery,
                                onValueChange = viewModel::onSearchChanged,
                                label = { Text(stringResource(R.string.lib_search_hint)) },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item(key = "preset_actions") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(selected = ui.favoritesOnly, onClick = viewModel::onToggleFavoritesOnly, label = { Text(stringResource(R.string.lib_favorites), maxLines = 1) })
                                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(viewModel.exportAllJson())) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.lib_export_json), maxLines = 1) }
                                OutlinedButton(onClick = { showImport = true }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.lib_import_json), maxLines = 1) }
                            }
                        }
                        item(key = "preset_folders") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(folders, key = { it }) { f -> FilterChip(selected = ui.selectedFolder == f, onClick = { viewModel.onFolderSelected(f) }, label = { Text(f) }) }
                            }
                        }
                        if (filtered.isEmpty()) {
                            item(key = "preset_empty") { Text(stringResource(R.string.lib_empty_presets), color = semantic.mutedText, style = MaterialTheme.typography.bodySmall) }
                        }
                        items(filtered, key = { it.id }) { p ->
                            ThemedCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.title, fontWeight = FontWeight.SemiBold)
                                        Text(p.folder, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                    }
                                    IconButton(onClick = { viewModel.toggleFavorite(p.id) }) {
                                        Icon(if (p.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, stringResource(R.string.lib_favorites), tint = if (p.favorite) semantic.warning else semantic.mutedText)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FilledTonalButton(onClick = { onLoadPreset(p) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.lib_load), maxLines = 1) }
                                    OutlinedButton(onClick = { viewModel.sharePreset(p) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.lib_share), maxLines = 1) }
                                    IconButton(onClick = { qrBitmap = PresetTransfer.generateQrBitmap(viewModel.exportSingleJson(p)) }) { Icon(Icons.Rounded.QrCode, stringResource(R.string.lib_qr_title)) }
                                    IconButton(onClick = { viewModel.deletePreset(p.id) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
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
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                        item(key = "tpl_discord_note") {
                            Surface(
                                color = semantic.elevatedSurface,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, semantic.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                                    Text(
                                        text = stringResource(R.string.lib_template_discord_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.mutedText
                                    )
                                }
                            }
                        }
                        item(key = "tpl_cats") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(cats, key = { it }) { c ->
                                    FilterChip(selected = templateCategory == c, onClick = { templateCategory = c }, label = { Text(c) })
                                }
                            }
                        }
                        items(shown, key = { it.id }) { tpl ->
                            val isActive = activeTemplateId == tpl.id
                            Surface(
                                color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else semantic.cardSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) MaterialTheme.colorScheme.primary else semantic.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Box(modifier = Modifier.size(60.dp)) {
                                            Image(
                                                painter = painterResource(id = tpl.primaryArtworkRes),
                                                contentDescription = tpl.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.small)
                                            )
                                            tpl.secondaryArtworkRes?.let { badgeRes ->
                                                Image(
                                                    painter = painterResource(id = badgeRes),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .align(Alignment.BottomEnd)
                                                        .clip(CircleShape)
                                                        .border(2.dp, semantic.cardSurface, CircleShape)
                                                )
                                            }
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(tpl.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                Text(
                                                    text = tpl.activity.type.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraSmall).padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = "${tpl.activity.name} · ${tpl.activity.details}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        if (isActive) {
                                            Text(stringResource(R.string.lib_template_active_badge), style = MaterialTheme.typography.labelSmall, color = semantic.success, fontWeight = FontWeight.Bold)
                                        } else {
                                            Spacer(Modifier.width(1.dp))
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(onClick = { viewModel.saveTemplateToLibrary(tpl) }) {
                                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.action_save))
                                            }
                                            OutlinedButton(onClick = { onLoadTemplate(tpl.id, tpl.activity, false) }, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(horizontal = 12.dp)) {
                                                Text(stringResource(R.string.lib_preview_btn), maxLines = 1)
                                            }
                                            Button(onClick = { onLoadTemplate(tpl.id, tpl.activity, true) }, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(horizontal = 14.dp)) {
                                                Text(stringResource(R.string.lib_apply_now_btn), maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> ImageManagerPane(
                    images = images, ui = ui,
                    onValidate = viewModel::validateImageUrl,
                    onSave = viewModel::saveImageAsset,
                    onDelete = viewModel::deleteImageAsset,
                    onCrop = viewModel::cropGalleryImage,
                    onRefreshPortal = { viewModel.loadPortalAssets(true) },
                    onApply = onApplyImageToStudio
                )
                else -> StyleHelperPane(
                    selectedStyle = PresenceTextStyle.fromKey(ui.selectedPreviewStyleKey),
                    onSelectPreviewStyle = viewModel::selectPreviewTextStyle,
                    onApplyToStudio = onApplyStyledTextToStudio
                )
            }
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

private fun templateCategoryIcon(category: TemplateIconCategory): ImageVector = when (category) {
    TemplateIconCategory.GAMING -> Icons.Rounded.SportsEsports
    TemplateIconCategory.CODING -> Icons.Rounded.Code
    TemplateIconCategory.STUDYING -> Icons.Rounded.MenuBook
    TemplateIconCategory.MUSIC -> Icons.Rounded.Headphones
    TemplateIconCategory.WATCHING -> Icons.Rounded.Movie
    TemplateIconCategory.WORKING -> Icons.Rounded.Work
    TemplateIconCategory.BREAK -> Icons.Rounded.Coffee
    TemplateIconCategory.FITNESS -> Icons.Rounded.FitnessCenter
    TemplateIconCategory.TRAVEL -> Icons.Rounded.FlightTakeoff
    TemplateIconCategory.AESTHETIC -> Icons.Rounded.AutoAwesome
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImageManagerPane(
    images: List<ImageAssetEntity>,
    ui: LibraryUiState,
    onValidate: (String, Boolean) -> Unit,
    onSave: (String, String, Boolean, String) -> Unit,
    onDelete: (ImageAssetEntity) -> Unit,
    onCrop: (android.net.Uri, Float) -> Unit,
    onRefreshPortal: () -> Unit,
    onApply: (String, Boolean) -> Unit
) {
    val semantic = LocalPresenceColors.current
    var label by remember { mutableStateOf("") }
    var urlOrKey by remember { mutableStateOf("") }
    var ghRaw by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var previewAsset by remember { mutableStateOf<ImageAssetEntity?>(null) }
    val context = LocalContext.current
    var searchKeyword by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onCrop(uri, zoom)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
        item(key = "img_portal_assets") {
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lib_portal_title), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.lib_portal_subtitle), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    }
                    OutlinedButton(onClick = onRefreshPortal, shape = MaterialTheme.shapes.small) {
                        Text(stringResource(R.string.lib_portal_refresh), maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (val ps = ui.portalAssetsState) {
                    PortalAssetsResult.Idle -> Text(stringResource(R.string.lib_portal_idle), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    PortalAssetsResult.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.lib_portal_loading), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    }
                    is PortalAssetsResult.Error -> Text(ps.message, style = MaterialTheme.typography.bodySmall, color = semantic.error)
                    is PortalAssetsResult.Success -> {
                        if (ps.assets.isEmpty()) {
                            Text(stringResource(R.string.lib_portal_empty), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ps.assets, key = { it.id }) { asset ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .width(84.dp)
                                            .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { onApply(asset.key, true) }
                                            .padding(4.dp)
                                    ) {
                                        ManagedAsyncImage(
                                            source = asset.previewUrl,
                                            contentDescription = asset.key,
                                            targetSizePx = 160,
                                            showRetryOnError = true,
                                            modifier = Modifier.size(60.dp).clip(MaterialTheme.shapes.small)
                                        )
                                        Text(asset.key, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "img_add_card") {
            ThemedCard {
                Text(stringResource(R.string.lib_img_header), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text(stringResource(R.string.lib_img_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = urlOrKey, onValueChange = { urlOrKey = it }, label = { Text(stringResource(R.string.lib_img_value)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.lib_img_gh_raw), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText, modifier = Modifier.weight(1f))
                    Switch(checked = ghRaw, onCheckedChange = { ghRaw = it })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onValidate(urlOrKey, ghRaw) }, enabled = !ui.isValidatingUrl, shape = MaterialTheme.shapes.small) {
                        Text(stringResource(if (ui.isValidatingUrl) R.string.lib_img_checking else R.string.lib_img_validate), maxLines = 1)
                    }
                    Button(
                        onClick = { onSave(label, urlOrKey, ghRaw, ui.urlCheckResult?.mimeType.orEmpty()); label = ""; urlOrKey = "" },
                        enabled = urlOrKey.isNotBlank(),
                        shape = MaterialTheme.shapes.small
                    ) { Text(stringResource(R.string.action_save), maxLines = 1) }
                }
                ui.urlCheckResult?.let { Text(it.message, color = if (it.ok) semantic.success else semantic.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
                if (ImageSourceClassifier.isRenderableByCoil(urlOrKey)) {
                    Spacer(Modifier.height(8.dp))
                    ManagedAsyncImage(urlOrKey, label.ifBlank { null }, targetSizePx = 256, showRetryOnError = true, modifier = Modifier.size(92.dp).clip(MaterialTheme.shapes.small))
                }
            }
        }
        // Dedicated 1:1 Cropper card – separated from external image search so Pixabay never crowds buttons
        item(key = "img_crop_card") {
            ThemedCard {
                Text(stringResource(R.string.lib_img_crop_title), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.lib_img_local_note), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.lib_img_zoom_label, String.format("%.1fx", zoom)), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    if (zoom > 1.05f) {
                        TextButton(onClick = { zoom = 1f }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("1.0x")
                        }
                    }
                }
                Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 1f..3f)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !ui.isCroppingImage,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (ui.isCroppingImage) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(R.string.lib_img_crop_btn), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        // Dedicated External Image Search card – FlowRow ensures Wikimedia Commons, Unsplash, and Pixabay never wrap awkwardly
        item(key = "img_external_search_card") {
            ThemedCard {
                Text(stringResource(R.string.lib_img_search_title), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = searchKeyword,
                    onValueChange = { searchKeyword = it },
                    label = { Text(stringResource(R.string.lib_img_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExternalImageSearchLauncher.Source.entries.forEach { src ->
                        AssistChip(
                            onClick = { ExternalImageSearchLauncher.openInBrowser(context, src, searchKeyword) },
                            shape = MaterialTheme.shapes.small,
                            label = {
                                Text(
                                    text = src.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
        if (images.isEmpty()) {
            item(key = "img_empty") { Text(stringResource(R.string.lib_img_empty), color = semantic.mutedText, style = MaterialTheme.typography.bodySmall) }
        }
        items(images, key = { it.id }) { img ->
            val kind = remember(img.value) { ImageSourceClassifier.classify(img.value) }
            val kindBadge = when (kind) {
                ImageSourceKind.REMOTE_HTTPS -> stringResource(R.string.lib_img_badge_url)
                ImageSourceKind.LOCAL_URI -> stringResource(R.string.lib_img_badge_local)
                else -> stringResource(R.string.lib_img_badge_key)
            }
            ThemedCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ManagedAsyncImage(
                        source = img.value, contentDescription = img.label, targetSizePx = 160, showRetryOnError = true,
                        modifier = Modifier.size(50.dp).clip(MaterialTheme.shapes.small).clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Image) { previewAsset = img }
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(img.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text(
                                text = kindBadge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraSmall).padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        Text(img.value, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = { onApply(img.value, true) }) { Text(stringResource(R.string.lib_img_set_large), maxLines = 1) }
                    TextButton(onClick = { onApply(img.value, false) }) { Text(stringResource(R.string.lib_img_set_small), maxLines = 1) }
                    IconButton(onClick = { onDelete(img) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                }
            }
        }
    }

    previewAsset?.let { asset ->
        AlertDialog(
            onDismissRequest = { previewAsset = null },
            title = { Text(asset.label) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ManagedAsyncImage(
                        source = asset.value, contentDescription = asset.label, contentScale = ContentScale.Fit, targetSizePx = 720, showRetryOnError = true,
                        modifier = Modifier.fillMaxWidth().height(240.dp).clip(MaterialTheme.shapes.medium)
                    )
                    Text(asset.value, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            },
            confirmButton = { TextButton(onClick = { previewAsset = null }) { Text(stringResource(R.string.action_close)) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleHelperPane(
    selectedStyle: PresenceTextStyle,
    onSelectPreviewStyle: (PresenceTextStyle) -> Unit,
    onApplyToStudio: (String) -> Unit
) {
    val semantic = LocalPresenceColors.current
    val clipboard = LocalClipboardManager.current
    val isVi = LocalContext.current.resources.configuration.locales[0]?.language == "vi"
    var sample by remember { mutableStateOf("PresenceForge – Custom Status") }

    val previewOnlyStyles = remember { PresenceTextStyle.entries.filter { !it.isDiscordPublishable } }
    val discordTextStyles = remember { PresenceTextStyle.entries.filter { it.isDiscordPublishable } }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
        item(key = "style_input") {
            OutlinedTextField(value = sample, onValueChange = { sample = it }, label = { Text(stringResource(R.string.lib_style_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item(key = "style_preview_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.style_group_preview_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.style_group_preview_desc), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
            }
        }
        items(previewOnlyStyles, key = { it.name }) { style ->
            val isSelected = selectedStyle == style
            val shape = MaterialTheme.shapes.medium
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else semantic.cardSurface,
                shape = shape,
                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else semantic.border),
                modifier = Modifier.fillMaxWidth().semantics { selected = isSelected }.clippedClickable(shape = shape, role = Role.RadioButton) { onSelectPreviewStyle(style) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(style.localizedLabel(isVi), style = MaterialTheme.typography.labelSmall, color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.mutedText, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                        Text(
                            text = sample.ifBlank { "PresenceForge" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = previewFontWeight(style, FontWeight.Normal),
                            fontStyle = previewFontStyle(style),
                            fontFamily = previewFontFamilyOverride(style),
                            letterSpacing = previewLetterSpacing(style),
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSelected) {
                        Text(stringResource(R.string.style_active_badge), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
        item(key = "style_discord_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.style_group_discord_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.style_group_discord_desc), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
            }
        }
        items(discordTextStyles, key = { it.name }) { style ->
            val out = remember(sample, style) { StyleHelper.transformText(sample.ifBlank { "PresenceForge" }, style) }
            val isSelected = selectedStyle == style
            val shape = MaterialTheme.shapes.medium
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else semantic.cardSurface,
                shape = shape,
                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else semantic.border),
                modifier = Modifier.fillMaxWidth().semantics { selected = isSelected }.clippedClickable(shape = shape, role = Role.RadioButton) { onSelectPreviewStyle(style) }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(style.localizedLabel(isVi), style = MaterialTheme.typography.labelSmall, color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.mutedText, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                        if (isSelected) Text(stringResource(R.string.style_active_badge), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Text(out, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(out)) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.lib_copy), maxLines = 1) }
                        FilledTonalButton(onClick = { onApplyToStudio(out) }, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.style_use_in_studio), maxLines = 1) }
                    }
                }
            }
        }
        item(key = "style_separators") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.style_separators_title), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StyleHelper.separators.forEach { s -> AssistChip(onClick = { clipboard.setText(AnnotatedString(s)) }, label = { Text(s) }) }
                }
            }
        }
    }
}
