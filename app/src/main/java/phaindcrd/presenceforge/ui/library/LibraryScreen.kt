package phaindcrd.presenceforge.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.flow.distinctUntilChanged
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.db.PresetEntity
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.components.DiscordArtworkComposite
import phaindcrd.presenceforge.ui.components.DiscordArtworkSpec
import phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder
import phaindcrd.presenceforge.ui.preview.LivePreviewCard
import phaindcrd.presenceforge.ui.theme.*

private val SelectableDecorationStyles = AestheticDecorationStyle.entries.filter { it != AestheticDecorationStyle.NONE }
private val GifBadgeFontFamily = FontFamily(Font(R.font.liberation_mono_bold, FontWeight.Bold))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onLoadPreset: (PresetEntity) -> Unit,
    onApplyPreset: (PresetEntity) -> Unit = onLoadPreset,
    onLoadTemplate: (String, ActivityModel, Boolean) -> Unit,
    activeTemplateId: String? = null,
    activePresetId: Long? = null,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val semantic = LocalPresenceColors.current
    val reducedMotion = LocalReducedMotion.current
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val qrPreview by viewModel.qrPreview.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var exportingPreset by remember { mutableStateOf<PresetEntity?>(null) }

    val exportPresetFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = exportingPreset
        exportingPreset = null
        if (uri != null && target != null) {
            viewModel.exportPresetToUri(target, uri)
        }
    }

    val importPresetFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectImportUri(uri)
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val safeTab = selectedTab.coerceIn(0, 1)
    var templateQuery by rememberSaveable { mutableStateOf("") }
    var templateCategoryKey by rememberSaveable { mutableStateOf("ALL") }
    var templateFavoritesOnly by rememberSaveable { mutableStateOf(false) }
    var templateAnimatedOnly by rememberSaveable { mutableStateOf(false) }
    var decorationLevelKey by rememberSaveable { mutableStateOf(DecorationLevel.CLEAN.name) }
    var previewingTemplateId by rememberSaveable { mutableStateOf<String?>(null) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var showCreatePreset by rememberSaveable { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<PresetEntity?>(null) }
    var previewingPreset by remember { mutableStateOf<PresetEntity?>(null) }
    var deletingPreset by remember { mutableStateOf<PresetEntity?>(null) }

    val loadedManifest = (ui.publicArtworkState as? PublicArtworkCatalogState.Loaded)?.manifest
    val animatedIndex = remember(loadedManifest) {
        ArtworkManifestCatalog.buildAnimatedIndex(loadedManifest)
    }
    val decoLevel = remember(decorationLevelKey) { DecorationLevel.fromKey(decorationLevelKey) }
    val presetsListState = rememberLazyListState()
    val tplListState = rememberLazyListState()
    val previewingTemplate = remember(previewingTemplateId) {
        previewingTemplateId?.let { id -> BuiltInTemplates.all.firstOrNull { it.id == id } }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(8.dp))
        PillSegmentRow(
            items = listOf(
                stringResource(R.string.lib_tab_presets),
                stringResource(R.string.lib_tab_templates)
            ),
            selectedIndex = safeTab,
            onSelect = { selectedTab = it }
        )
        ui.statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText, modifier = Modifier.padding(top = 6.dp)) }

        AnimatedContent(
            targetState = safeTab,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (targetState >= initialState) 1 else -1
                    (fadeIn(tween(170, easing = PresenceEmphasizedEasing)) +
                        slideInHorizontally(tween(180, easing = PresenceEmphasizedEasing)) { (it * 0.05f * dir).toInt() }) togetherWith
                        (fadeOut(tween(130, easing = PresenceEmphasizedEasing)) +
                            slideOutHorizontally(tween(170, easing = PresenceEmphasizedEasing)) { -(it * 0.04f * dir).toInt() })
                }
            },
            label = "librarySubTabTransition",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                0 -> {
                    val keeper by PresenceKeeperService.snapshot.collectAsStateWithLifecycle()
                    val folders = remember(presets) {
                        listOf("All") + presets.map { PresetTransfer.normalizeFolder(it.folder) }.distinct().sorted()
                    }
                    LaunchedEffect(folders, ui.selectedFolder) {
                        if (ui.selectedFolder !in folders) viewModel.onFolderSelected("All")
                    }
                    val filtered = remember(presets, ui.searchQuery, ui.selectedFolder, ui.favoritesOnly, ui.sortOrder) {
                        val matching = presets.filter { p ->
                            val normFolder = PresetTransfer.normalizeFolder(p.folder)
                            (ui.selectedFolder == "All" || normFolder == ui.selectedFolder) &&
                                (!ui.favoritesOnly || p.favorite) &&
                                (ui.searchQuery.isBlank() || p.title.contains(ui.searchQuery, true) || p.tagsJson.contains(ui.searchQuery, true))
                        }
                        PresetTransfer.sortPresets(matching, ui.sortOrder)
                    }
                    val copiedJsonMsg = stringResource(R.string.vm_copied_json)
                    LazyColumn(state = presetsListState, verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                        item(key = "preset_search") {
                            OutlinedTextField(
                                value = ui.searchQuery,
                                onValueChange = viewModel::onSearchChanged,
                                label = { Text(stringResource(R.string.lib_search_hint)) },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                trailingIcon = {
                                    if (ui.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.onSearchChanged("") }) {
                                            Icon(Icons.Rounded.Close, stringResource(R.string.action_close), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item(key = "preset_actions") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PresencePrimaryButton(
                                    text = stringResource(R.string.lib_new_preset),
                                    onClick = { showCreatePreset = true },
                                    compact = true,
                                    leadingIcon = Icons.Rounded.Add
                                )
                                FilterChip(selected = ui.favoritesOnly, onClick = viewModel::onToggleFavoritesOnly, label = { Text(stringResource(R.string.lib_favorites), maxLines = 1) })
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.lib_export_json),
                                    onClick = {
                                        clipboard.setText(AnnotatedString(viewModel.exportAllJson()))
                                        viewModel.notifyStatus(copiedJsonMsg)
                                    }
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.lib_import_json),
                                    onClick = { showImport = true }
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.lib_import_file),
                                    onClick = { importPresetFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                                )
                            }
                        }
                        item(key = "preset_sort") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item(key = "sort_recent") {
                                    FilterChip(
                                        selected = ui.sortOrder == PresetSortOrder.RECENTLY_EDITED,
                                        onClick = { viewModel.onSortOrderChanged(PresetSortOrder.RECENTLY_EDITED) },
                                        label = { Text(stringResource(R.string.lib_sort_recent), maxLines = 1) }
                                    )
                                }
                                item(key = "sort_name") {
                                    FilterChip(
                                        selected = ui.sortOrder == PresetSortOrder.NAME_ASC,
                                        onClick = { viewModel.onSortOrderChanged(PresetSortOrder.NAME_ASC) },
                                        label = { Text(stringResource(R.string.lib_sort_name), maxLines = 1) }
                                    )
                                }
                                item(key = "sort_newest") {
                                    FilterChip(
                                        selected = ui.sortOrder == PresetSortOrder.NEWEST_CREATED,
                                        onClick = { viewModel.onSortOrderChanged(PresetSortOrder.NEWEST_CREATED) },
                                        label = { Text(stringResource(R.string.lib_sort_created), maxLines = 1) }
                                    )
                                }
                            }
                        }
                        item(key = "preset_folders") {
                            val allLabel = stringResource(R.string.lib_filter_all)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(folders, key = { "folder_$it" }) { f ->
                                    FilterChip(
                                        selected = ui.selectedFolder == f,
                                        onClick = { viewModel.onFolderSelected(f) },
                                        label = { Text(if (f == "All") allLabel else f) }
                                    )
                                }
                            }
                        }
                        if (filtered.isEmpty()) {
                            item(key = "preset_empty") { Text(stringResource(R.string.lib_empty_presets), color = semantic.mutedText, style = MaterialTheme.typography.bodySmall) }
                        }
                        items(filtered, key = { it.id }, contentType = { "preset" }) { p ->
                            val badge = ActivePresenceStateResolver.resolvePresetBadge(
                                presetId = p.id,
                                selectedPresetId = activePresetId,
                                keeper = keeper
                            )
                            val isPublished = badge == PresetStatusBadge.PUBLISHED
                            val isSelected = badge == PresetStatusBadge.SELECTED
                            val decoded = remember(p.activityJson) { viewModel.decodeActivity(p) }
                            val typeLabel = decoded?.let { stringResource(UiLabelLocalizer.activityTypeRes(it.type)) }
                            Surface(
                                color = when {
                                    isPublished -> semantic.success.copy(alpha = 0.08f)
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                    else -> semantic.cardSurface
                                },
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(
                                    width = if (isPublished || isSelected) 1.5.dp else 1.dp,
                                    color = when {
                                        isPublished -> semantic.success
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> semantic.border
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(p.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                                when (badge) {
                                                    PresetStatusBadge.PUBLISHED -> PresenceStatusBadge(
                                                        label = stringResource(R.string.lib_preset_published_badge),
                                                        color = semantic.success,
                                                        showDot = true
                                                    )
                                                    PresetStatusBadge.SELECTED -> PresenceStatusBadge(
                                                        label = stringResource(R.string.lib_preset_selected_badge),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    PresetStatusBadge.NONE -> Unit
                                                }
                                            }
                                            val subtitle = buildString {
                                                append(PresetTransfer.normalizeFolder(p.folder))
                                                if (decoded != null && typeLabel != null) {
                                                    append(" · ")
                                                    append(typeLabel)
                                                    if (decoded.name.isNotBlank()) {
                                                        append(" · ")
                                                        append(decoded.name)
                                                    }
                                                }
                                            }
                                            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { viewModel.toggleFavorite(p.id) }) {
                                            Icon(if (p.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, stringResource(R.string.lib_favorites), tint = if (p.favorite) semantic.warning else semantic.mutedText)
                                        }
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        PresencePrimaryButton(
                                            text = stringResource(R.string.lib_apply),
                                            onClick = { onApplyPreset(p) },
                                            compact = true
                                        )
                                        PresenceSecondaryButton(
                                            text = stringResource(R.string.lib_load),
                                            onClick = { onLoadPreset(p) }
                                        )
                                        PresenceOutlinedButton(
                                            text = stringResource(R.string.lib_preview_btn),
                                            onClick = { previewingPreset = p }
                                        )
                                        IconButton(onClick = { editingPreset = p }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.lib_edit_preset))
                                        }
                                        IconButton(onClick = { viewModel.duplicatePreset(p) }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.lib_duplicate))
                                        }
                                        IconButton(onClick = {
                                            exportingPreset = p
                                            exportPresetFileLauncher.launch(PresetTransfer.buildExportFilename(p.title))
                                        }) {
                                            Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.lib_export_file))
                                        }
                                        IconButton(onClick = { viewModel.sharePreset(p) }) {
                                            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.lib_share))
                                        }
                                        IconButton(onClick = { viewModel.generateQrAsync(p) }, enabled = !ui.isGeneratingQr) {
                                            Icon(Icons.Rounded.QrCode, contentDescription = stringResource(R.string.lib_qr_title))
                                        }
                                        IconButton(onClick = { deletingPreset = p }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    val selectedCategory = remember(templateCategoryKey) {
                        AestheticCategory.entries.firstOrNull { it.name == templateCategoryKey }
                    }
                    val shown = remember(templateQuery, selectedCategory, templateFavoritesOnly, templateAnimatedOnly, ui.favoriteTemplateIds, animatedIndex) {
                        BuiltInTemplates.filter(
                            query = templateQuery,
                            category = selectedCategory,
                            favoritesOnly = templateFavoritesOnly,
                            animatedOnly = templateAnimatedOnly,
                            favoriteIds = ui.favoriteTemplateIds,
                            animatedIndex = animatedIndex
                        )
                    }
                    val prefetchContext = LocalContext.current
                    LaunchedEffect(shown, tplListState, animatedIndex, prefetchContext) {
                        val loader = prefetchContext.imageLoader
                        val cardPx = DiscordArtworkSpec.CARD.largeTargetPx
                        val smallPx = DiscordArtworkSpec.CARD.smallTargetPx
                        snapshotFlow { tplListState.firstVisibleItemIndex }
                            .distinctUntilChanged()
                            .collect { firstIdx ->
                                runCatching {
                                    // Warm only 3 upcoming cards in static frame-0 mode (~15 KB each) so scrolling
                                    // stays instant without competing with visible card downloads.
                                    val start = (firstIdx - 2).coerceAtLeast(0)
                                    val end = (start + 3).coerceAtMost(shown.size)
                                    for (i in start until end) {
                                        val tpl = shown[i]
                                        val lgUrl = animatedIndex.resolve(tpl)?.publicUrl
                                            ?: BuiltInArtworkUrlResolver.resolvePublicUrl(tpl.activity.largeImage)
                                        if (!lgUrl.isNullOrBlank()) {
                                            loader.enqueue(
                                                ImageRequest.Builder(prefetchContext)
                                                    .data(lgUrl)
                                                    .size(cardPx)
                                                    .allowHardware(true)
                                                    .setParameter(
                                                        StaticFirstFrameGifDecoder.PARAM_STATIC_FIRST_FRAME,
                                                        true,
                                                        memoryCacheKey = StaticFirstFrameGifDecoder.CACHE_VARIANT_STATIC
                                                    )
                                                    .build()
                                            )
                                        }
                                        val smUrl = BuiltInArtworkUrlResolver.resolvePublicUrl(tpl.activity.smallImage)
                                        if (!smUrl.isNullOrBlank()) {
                                            loader.enqueue(
                                                ImageRequest.Builder(prefetchContext)
                                                    .data(smUrl)
                                                    .size(smallPx)
                                                    .allowHardware(true)
                                                    .setParameter(
                                                        StaticFirstFrameGifDecoder.PARAM_STATIC_FIRST_FRAME,
                                                        true,
                                                        memoryCacheKey = StaticFirstFrameGifDecoder.CACHE_VARIANT_STATIC
                                                    )
                                                    .build()
                                            )
                                        }
                                    }
                                }
                            }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = tplListState,
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = 10.dp, bottom = 10.dp)
                        ) {
                            item(key = "tpl_search") {
                                OutlinedTextField(
                                    value = templateQuery,
                                    onValueChange = { templateQuery = it },
                                    placeholder = { Text(stringResource(R.string.lib_tpl_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = if (templateQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { templateQuery = "" }) {
                                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            item(key = "tpl_cats") {
                                val allLabel = stringResource(R.string.lib_filter_all)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item(key = "ALL") {
                                        FilterChip(
                                            selected = selectedCategory == null,
                                            onClick = { templateCategoryKey = "ALL" },
                                            label = { Text(allLabel, maxLines = 1) }
                                        )
                                    }
                                    items(AestheticCategory.entries, key = { it.name }) { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { templateCategoryKey = cat.name },
                                            label = { Text(stringResource(cat.labelRes), maxLines = 1) }
                                        )
                                    }
                                }
                            }
                            item(key = "tpl_controls") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = templateFavoritesOnly,
                                        onClick = { templateFavoritesOnly = !templateFavoritesOnly },
                                        leadingIcon = { Icon(if (templateFavoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarBorder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(stringResource(R.string.lib_favorites), maxLines = 1) }
                                    )
                                    FilterChip(
                                        selected = templateAnimatedOnly,
                                        onClick = { templateAnimatedOnly = !templateAnimatedOnly },
                                        leadingIcon = { Icon(Icons.Rounded.Gif, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        label = { Text(stringResource(R.string.lib_filter_animated), maxLines = 1) }
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = stringResource(R.string.lib_tpl_count, shown.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.mutedText
                                    )
                                }
                            }
                            if (shown.isEmpty()) {
                                item(key = "tpl_empty") {
                                    Surface(
                                        color = semantic.cardSurface,
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(1.dp, semantic.border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = stringResource(R.string.lib_tpl_empty),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.mutedText,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            } else {
                                items(shown, key = { it.id }, contentType = { "template" }) { tpl ->
                                    val isActive = activeTemplateId == tpl.id
                                    val isFav = tpl.id in ui.favoriteTemplateIds
                                    val manifestGif = remember(tpl.id, animatedIndex) {
                                        animatedIndex.resolve(tpl)
                                    }
                                    val decorated = remember(tpl, decoLevel, manifestGif) {
                                        tpl.activityWithManifestArtwork(decoLevel, manifestGif)
                                    }
                                    val cardSurfaceColor = if (isActive) semantic.success.copy(alpha = 0.08f) else semantic.cardSurface
                                    Surface(
                                        color = cardSurfaceColor,
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(
                                            width = if (isActive) 1.5.dp else 1.dp,
                                            color = if (isActive) semantic.success.copy(alpha = 0.72f) else semantic.border
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                val isHostedDiscordGif = manifestGif != null || tpl.hasHostedDiscordGif
                                                DiscordArtworkComposite(
                                                    largeSource = decorated.largeImage,
                                                    largeContentDescription = tpl.title,
                                                    smallSource = decorated.smallImage,
                                                    smallContentDescription = decorated.smallText.ifBlank { null },
                                                    ringColor = if (isActive) semantic.cardSurface else cardSurfaceColor,
                                                    spec = DiscordArtworkSpec.CARD,
                                                    largeFallbackRes = tpl.primaryArtworkRes,
                                                    smallFallbackRes = tpl.secondaryArtworkRes,
                                                    animatedPreviewRes = if (isHostedDiscordGif) null else tpl.animatedPreviewRes,
                                                    showGifBadge = isHostedDiscordGif || tpl.hasAnimatedPreview,
                                                    gifBadgeFontFamily = GifBadgeFontFamily,
                                                    animate = false,
                                                    modifier = Modifier.clippedClickable(
                                                        shape = RoundedCornerShape(DiscordArtworkSpec.CARD.largeCornerDp.dp),
                                                        role = androidx.compose.ui.semantics.Role.Button
                                                    ) { previewingTemplateId = tpl.id }
                                                )
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.weight(1f),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = tpl.title,
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            if (isActive) {
                                                                PresenceStatusBadge(
                                                                    label = stringResource(R.string.lib_template_active_badge),
                                                                    color = semantic.success,
                                                                    showDot = true
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = { viewModel.toggleFavoriteTemplate(tpl.id) },
                                                            modifier = Modifier.size(30.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                                contentDescription = stringResource(R.string.lib_favorites),
                                                                tint = if (isFav) semantic.warning else semantic.mutedText,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                    if (decorated.name.isNotBlank()) {
                                                        Text(
                                                            text = decorated.name,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    val subLine = listOf(decorated.details, decorated.state)
                                                        .filter { it.isNotBlank() }
                                                        .joinToString(" · ")
                                                        .ifBlank { tpl.description }
                                                    Text(
                                                        text = subLine,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = semantic.mutedText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                Arrangement.SpaceBetween,
                                                Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = stringResource(tpl.aestheticCategory.labelRes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = semantic.mutedText,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    IconButton(
                                                        onClick = { viewModel.saveTemplateToLibrary(tpl, decoLevel, decorated) },
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.BookmarkAdd,
                                                            contentDescription = stringResource(R.string.action_save),
                                                            tint = semantic.mutedText,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    PresenceOutlinedButton(
                                                        text = stringResource(R.string.lib_preview_btn),
                                                        onClick = { previewingTemplateId = tpl.id },
                                                        compact = true
                                                    )
                                                    PresencePrimaryButton(
                                                        text = stringResource(R.string.lib_apply_now_btn),
                                                        onClick = { onLoadTemplate(tpl.id, decorated, true) },
                                                        compact = true
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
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
                        }

                        // Docked Unicode Decoration Style bar at bottom so users can toggle styles while browsing any template
                        Surface(
                            color = semantic.cardSurface,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, semantic.border),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.deco_level_title),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText,
                                    fontWeight = FontWeight.Medium
                                )
                                val levels = DecorationLevel.entries
                                PillSegmentRow(
                                    items = levels.map { stringResource(it.labelRes) },
                                    selectedIndex = levels.indexOf(decoLevel).coerceAtLeast(0),
                                    onSelect = { decorationLevelKey = levels[it].name }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    qrPreview?.let { qr ->
        AlertDialog(
            onDismissRequest = viewModel::dismissQr,
            title = { Text("${stringResource(R.string.lib_qr_title)} · ${qr.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Image(qr.bitmap.asImageBitmap(), stringResource(R.string.lib_qr_title), Modifier.size(240.dp)) } },
            confirmButton = { TextButton(onClick = viewModel::dismissQr) { Text(stringResource(R.string.action_close)) } }
        )
    }
    if (showImport) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text(stringResource(R.string.lib_import_title)) },
            text = { OutlinedTextField(value = raw, onValueChange = { raw = it }, label = { Text(stringResource(R.string.lib_import_hint)) }, minLines = 4, maxLines = 8) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.inspectImportText(raw)
                        showImport = false
                    },
                    enabled = raw.isNotBlank()
                ) { Text(stringResource(R.string.lib_import_preview_btn)) }
            },
            dismissButton = { TextButton(onClick = { showImport = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    pendingImport?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::cancelPendingImport,
            title = { Text(stringResource(R.string.lib_import_preview_title)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lib_import_preview_summary, preview.validCount, preview.items.size, preview.schemaVersion),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (preview.collisionCount > 0) {
                        Text(
                            text = stringResource(R.string.lib_import_preview_collisions, preview.collisionCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning
                        )
                    }
                    if (preview.strippedLocalPathCount > 0) {
                        Text(
                            text = stringResource(R.string.lib_import_preview_local_stripped, preview.strippedLocalPathCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning
                        )
                    }
                    preview.items.take(15).forEach { item ->
                        Surface(
                            color = semantic.elevatedSurface,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, if (item.isValid) semantic.border else semantic.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (item.renamedForCollision) "${item.sourceTitle} -> ${item.resolvedTitle}" else item.resolvedTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.folder} · ${stringResource(UiLabelLocalizer.activityTypeRes(item.sanitizedPreset.activity.type))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText
                                )
                                if (!item.isValid) {
                                    Text(
                                        text = item.validationErrors.first(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.error
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmPendingImport,
                    enabled = preview.validCount > 0
                ) { Text(stringResource(R.string.lib_import_confirm, preview.validCount)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelPendingImport) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
    previewingPreset?.let { preset ->
        val decoded = remember(preset.activityJson) { viewModel.decodeActivity(preset) }
        AlertDialog(
            onDismissRequest = { previewingPreset = null },
            title = { Text(preset.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (decoded != null) {
                        LivePreviewCard(
                            activity = decoded,
                            isLive = false,
                            hasUnpublishedEdits = false,
                            connectedUser = null,
                            customization = ui.customization,
                            expanded = true,
                            onToggleExpanded = {},
                            portalAssetUrls = ui.portalAssetUrls,
                            isPresetPreview = true
                        )
                    } else {
                        Text(stringResource(R.string.lib_preset_parse_error), color = semantic.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { previewingPreset = null; onLoadPreset(preset) }) { Text(stringResource(R.string.lib_load)) }
                    Button(onClick = { previewingPreset = null; onApplyPreset(preset) }) { Text(stringResource(R.string.lib_apply)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { previewingPreset = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
    previewingTemplate?.let { tpl ->
        val manifestGif = remember(tpl.id, animatedIndex) { animatedIndex.resolve(tpl) }
        var styleOverride by remember(tpl.id) { mutableStateOf<AestheticDecorationStyle?>(null) }
        var plainFallback by remember(tpl.id) { mutableStateOf(false) }
        val effectiveLevel = if (plainFallback) DecorationLevel.CLEAN else decoLevel
        val effectiveActivity = remember(tpl.id, effectiveLevel, manifestGif, styleOverride, plainFallback) {
            val base = tpl.activityWithManifestArtwork(effectiveLevel, manifestGif, styleOverride)
            if (plainFallback) UnicodeDecorationEngine.toPlainActivity(base) else base
        }
        val isAnimated = manifestGif != null || tpl.hasHostedDiscordGif || tpl.hasAnimatedPreview
        val cardBg = if (semantic.isDark) Color(0xFF1E1F22) else Color(0xFFF2F3F5)
        val innerBg = if (semantic.isDark) Color(0xFF2B2D31) else Color(0xFFFFFFFF)
        val primaryText = if (semantic.isDark) Color(0xFFF2F3F5) else Color(0xFF060607)
        val secondaryText = if (semantic.isDark) Color(0xFFB5BAC1) else Color(0xFF4E5058)
        val verbHeader = when (effectiveActivity.type) {
            ActivityType.LISTENING -> "LISTENING TO"
            ActivityType.WATCHING -> "WATCHING"
            ActivityType.COMPETING -> "COMPETING IN"
            ActivityType.STREAMING -> "STREAMING"
            else -> "PLAYING"
        }
        val previewTimeLabel = remember(effectiveActivity.timeMode, effectiveActivity.durationSec) {
            when (effectiveActivity.timeMode) {
                phaindcrd.presenceforge.engine.TimeMode.NONE -> null
                phaindcrd.presenceforge.engine.TimeMode.COUNTDOWN_DURATION -> {
                    val secs = (effectiveActivity.durationSec ?: 1500L).coerceAtLeast(60L)
                    val hrs = secs / 3600L
                    val mins = (secs % 3600L) / 60L
                    val rem = secs % 60L
                    if (hrs > 0L) "%02d:%02d:%02d left".format(hrs, mins, rem)
                    else "%02d:%02d left".format(mins, rem)
                }
                else -> "00:42 elapsed"
            }
        }

        AlertDialog(
            onDismissRequest = { previewingTemplateId = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tpl.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = stringResource(tpl.aestheticCategory.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Clean Discord-proportioned Rich Presence Preview Card
                    Surface(
                        color = cardBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(innerBg)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = verbHeader,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = secondaryText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DiscordArtworkComposite(
                                    largeSource = effectiveActivity.largeImage,
                                    largeContentDescription = effectiveActivity.largeText.ifBlank { tpl.title },
                                    smallSource = effectiveActivity.smallImage,
                                    smallContentDescription = effectiveActivity.smallText.ifBlank { null },
                                    ringColor = innerBg,
                                    spec = DiscordArtworkSpec.PREVIEW_DIALOG,
                                    largeFallbackRes = tpl.primaryArtworkRes,
                                    smallFallbackRes = tpl.secondaryArtworkRes,
                                    animatedPreviewRes = if (manifestGif != null || tpl.hasHostedDiscordGif) null else tpl.animatedPreviewRes,
                                    showGifBadge = isAnimated,
                                    gifBadgeFontFamily = GifBadgeFontFamily,
                                    animate = true
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = effectiveActivity.name.ifBlank { tpl.title },
                                        color = primaryText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        lineHeight = 18.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (effectiveActivity.details.isNotBlank()) {
                                        Text(
                                            text = effectiveActivity.details,
                                            color = secondaryText,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (effectiveActivity.state.isNotBlank()) {
                                        Text(
                                            text = effectiveActivity.state,
                                            color = secondaryText,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (previewTimeLabel != null) {
                                        Text(
                                            text = previewTimeLabel,
                                            color = secondaryText.copy(alpha = 0.85f),
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live Decoration Level selector directly inside Preview so users can test all 3 tiers immediately
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = stringResource(R.string.deco_level_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText
                        )
                        val levels = DecorationLevel.entries
                        PillSegmentRow(
                            items = levels.map { stringResource(it.labelRes) },
                            selectedIndex = levels.indexOf(effectiveLevel).coerceAtLeast(0),
                            onSelect = { idx ->
                                val picked = levels[idx]
                                decorationLevelKey = picked.name
                                if (picked != DecorationLevel.CLEAN) {
                                    plainFallback = false
                                }
                            }
                        )
                    }

                    // Compact style override rail: selecting any style auto-promotes CLEAN -> MEDIUM for immediate visual feedback
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.deco_style_override_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item(key = "style_default") {
                                FilterChip(
                                    selected = styleOverride == null && !plainFallback,
                                    onClick = {
                                        styleOverride = null
                                        plainFallback = false
                                    },
                                    label = { Text(stringResource(R.string.deco_style_default), maxLines = 1) }
                                )
                            }
                            items(SelectableDecorationStyles, key = { it.name }) { st ->
                                FilterChip(
                                    selected = styleOverride == st && !plainFallback,
                                    onClick = {
                                        styleOverride = st
                                        plainFallback = false
                                        if (decoLevel == DecorationLevel.CLEAN) {
                                            decorationLevelKey = DecorationLevel.MEDIUM.name
                                        }
                                    },
                                    label = { Text(st.displayLabel, maxLines = 1) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.deco_plain_fallback_toggle),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = plainFallback, onCheckedChange = { plainFallback = it })
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { previewingTemplateId = null; onLoadTemplate(tpl.id, effectiveActivity, false) }) { Text(stringResource(R.string.lib_load)) }
                    Button(onClick = { previewingTemplateId = null; onLoadTemplate(tpl.id, effectiveActivity, true) }) { Text(stringResource(R.string.lib_apply)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { previewingTemplateId = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
    if (showCreatePreset) {
        PresetEditorDialog(
            dialogTitle = stringResource(R.string.lib_new_preset),
            initialTitle = "",
            initialFolder = "General",
            initialActivity = BuiltInTemplates.defaultStudioActivity,
            portalKeys = ui.portalAssetUrls.keys,
            onDismiss = { showCreatePreset = false },
            onSave = { title, folder, act ->
                viewModel.createPreset(title, folder, act)
                showCreatePreset = false
            }
        )
    }
    editingPreset?.let { existing ->
        val decoded = remember(existing.activityJson) { viewModel.decodeActivity(existing) ?: ActivityModel() }
        PresetEditorDialog(
            dialogTitle = stringResource(R.string.lib_edit_preset),
            initialTitle = existing.title,
            initialFolder = PresetTransfer.normalizeFolder(existing.folder),
            initialActivity = decoded,
            portalKeys = ui.portalAssetUrls.keys,
            onDismiss = { editingPreset = null },
            onSave = { title, folder, act ->
                viewModel.updatePreset(existing, title, folder, act)
                editingPreset = null
            }
        )
    }
    deletingPreset?.let { preset ->
        AlertDialog(
            onDismissRequest = { deletingPreset = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.lib_delete_preset_confirm, preset.title)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePreset(preset.id)
                    deletingPreset = null
                }) { Text(stringResource(R.string.action_delete), color = semantic.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPreset = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetEditorDialog(
    dialogTitle: String,
    initialTitle: String,
    initialFolder: String,
    initialActivity: ActivityModel,
    portalKeys: Set<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, ActivityModel) -> Unit
) {
    val semantic = LocalPresenceColors.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var folder by remember(initialFolder) { mutableStateOf(initialFolder) }
    var type by remember(initialActivity) { mutableStateOf(initialActivity.type) }
    var name by remember(initialActivity) { mutableStateOf(initialActivity.name) }
    var details by remember(initialActivity) { mutableStateOf(initialActivity.details) }
    var stateText by remember(initialActivity) { mutableStateOf(initialActivity.state) }
    var largeImage by remember(initialActivity) { mutableStateOf(initialActivity.largeImage) }

    val draftActivity = remember(initialActivity, type, name, details, stateText, largeImage) {
        initialActivity.copy(
            type = type,
            name = name,
            details = details,
            state = stateText,
            largeImage = largeImage
        )
    }
    val validation = remember(draftActivity, portalKeys) { ActivityValidator.validate(draftActivity, portalKeys) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.save_dialog_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text(stringResource(R.string.save_dialog_folder_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActivityType.entries.filter { !it.experimental || it == type }.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(stringResource(UiLabelLocalizer.activityTypeRes(t))) }
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.field_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text(stringResource(R.string.field_details)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = stateText, onValueChange = { stateText = it }, label = { Text(stringResource(R.string.field_state)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = largeImage, onValueChange = { largeImage = it }, label = { Text(stringResource(R.string.field_large_image)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                validation.errors.firstOrNull()?.let { err ->
                    Text(err, color = semantic.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, folder, draftActivity) },
                enabled = validation.isValid
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

