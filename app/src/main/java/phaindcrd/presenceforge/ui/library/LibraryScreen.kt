package phaindcrd.presenceforge.ui.library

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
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
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.ui.components.ImageSourceClassifier
import phaindcrd.presenceforge.ui.components.ImageSourceKind
import phaindcrd.presenceforge.ui.components.ManagedAsyncImage
import phaindcrd.presenceforge.ui.preview.LivePreviewCard
import phaindcrd.presenceforge.domain.ActivePresenceStateResolver
import phaindcrd.presenceforge.domain.PresetStatusBadge
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.preview.previewFontFamilyOverride
import phaindcrd.presenceforge.ui.preview.previewFontStyle
import phaindcrd.presenceforge.ui.preview.previewFontWeight
import phaindcrd.presenceforge.ui.preview.previewLetterSpacing
import phaindcrd.presenceforge.ui.theme.*
import java.util.Locale

private val PreviewOnlyTextStyles = PresenceTextStyle.entries.filter { !it.isDiscordPublishable }
private val DiscordPublishableTextStyles = PresenceTextStyle.entries.filter { it.isDiscordPublishable }
private val SelectableDecorationStyles = AestheticDecorationStyle.entries.filter { it != AestheticDecorationStyle.NONE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    onLoadPreset: (PresetEntity) -> Unit,
    onApplyPreset: (PresetEntity) -> Unit = onLoadPreset,
    onLoadTemplate: (String, ActivityModel, Boolean) -> Unit,
    activeTemplateId: String? = null,
    activePresetId: Long? = null,
    onApplyImageToStudio: (String, Boolean) -> Unit,
    onApplyStyledTextToStudio: (String) -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val semantic = LocalPresenceColors.current
    val reducedMotion = LocalReducedMotion.current
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val images by viewModel.imageAssets.collectAsStateWithLifecycle()
    val qrPreview by viewModel.qrPreview.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var templateQuery by rememberSaveable { mutableStateOf("") }
    var templateCategoryKey by rememberSaveable { mutableStateOf("ALL") }
    var templateFavoritesOnly by rememberSaveable { mutableStateOf(false) }
    var templateAnimatedOnly by rememberSaveable { mutableStateOf(false) }
    var decorationLevelKey by rememberSaveable { mutableStateOf(DecorationLevel.CLEAN.name) }
    var previewingTemplate by remember { mutableStateOf<AestheticTemplate?>(null) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var showCreatePreset by rememberSaveable { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<PresetEntity?>(null) }
    var previewingPreset by remember { mutableStateOf<PresetEntity?>(null) }
    var deletingPreset by remember { mutableStateOf<PresetEntity?>(null) }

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
                    val keeper by PresenceKeeperService.snapshot.collectAsStateWithLifecycle()
                    val folders = remember(presets) {
                        listOf("All") + presets.map { PresetTransfer.normalizeFolder(it.folder) }.distinct().sorted()
                    }
                    LaunchedEffect(folders, ui.selectedFolder) {
                        if (ui.selectedFolder !in folders) viewModel.onFolderSelected("All")
                    }
                    val filtered = remember(presets, ui.searchQuery, ui.selectedFolder, ui.favoritesOnly) {
                        presets.filter { p ->
                            val normFolder = PresetTransfer.normalizeFolder(p.folder)
                            (ui.selectedFolder == "All" || normFolder == ui.selectedFolder) &&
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
                                PresencePrimaryButton(
                                    text = stringResource(R.string.lib_new_preset),
                                    onClick = { showCreatePreset = true },
                                    compact = true,
                                    leadingIcon = Icons.Rounded.Add
                                )
                                FilterChip(selected = ui.favoritesOnly, onClick = viewModel::onToggleFavoritesOnly, label = { Text(stringResource(R.string.lib_favorites), maxLines = 1) })
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.lib_export_json),
                                    onClick = { clipboard.setText(AnnotatedString(viewModel.exportAllJson())) }
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.lib_import_json),
                                    onClick = { showImport = true }
                                )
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
                                                if (decoded != null) {
                                                    append(" · ")
                                                    append(decoded.type.label)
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
                1 -> {
                    val loadedManifest = (ui.publicArtworkState as? PublicArtworkCatalogState.Loaded)?.manifest
                    val animatedIndex = remember(loadedManifest) {
                        ArtworkManifestCatalog.buildAnimatedIndex(loadedManifest)
                    }
                    val selectedCategory = remember(templateCategoryKey) {
                        AestheticCategory.entries.firstOrNull { it.name == templateCategoryKey }
                    }
                    val decoLevel = remember(decorationLevelKey) { DecorationLevel.fromKey(decorationLevelKey) }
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
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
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
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.deco_level_title),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.mutedText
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
                                Surface(
                                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else semantic.cardSurface,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) MaterialTheme.colorScheme.primary else semantic.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Box(modifier = Modifier.size(64.dp)) {
                                                val isHostedDiscordGif = manifestGif != null || tpl.hasHostedDiscordGif
                                                ManagedAsyncImage(
                                                    source = decorated.largeImage,
                                                    contentDescription = tpl.title,
                                                    contentScale = ContentScale.Crop,
                                                    targetSizePx = 128,
                                                    fallbackDrawableRes = tpl.primaryArtworkRes,
                                                    animatedPreviewRes = if (isHostedDiscordGif) null else tpl.animatedPreviewRes,
                                                    modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.small)
                                                )
                                                if (isHostedDiscordGif || tpl.hasAnimatedPreview) {
                                                    Text(
                                                        text = stringResource(
                                                            if (isHostedDiscordGif) R.string.lib_badge_discord_gif else R.string.lib_badge_gif
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier
                                                            .align(Alignment.TopStart)
                                                            .padding(3.dp)
                                                            .background(
                                                                if (isHostedDiscordGif) semantic.success.copy(alpha = 0.92f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                                                MaterialTheme.shapes.extraSmall
                                                            )
                                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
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
                                                    PresenceStatusBadge(
                                                        label = stringResource(tpl.aestheticCategory.labelRes),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    text = listOf(decorated.name, decorated.details, decorated.state).filter { it.isNotBlank() }.joinToString(" · "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(onClick = { viewModel.toggleFavoriteTemplate(tpl.id) }) {
                                                Icon(
                                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                    contentDescription = stringResource(R.string.lib_favorites),
                                                    tint = if (isFav) semantic.warning else semantic.mutedText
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
                                                IconButton(onClick = { viewModel.saveTemplateToLibrary(tpl, decoLevel, decorated) }) {
                                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.action_save))
                                                }
                                                PresenceOutlinedButton(
                                                    text = stringResource(R.string.lib_preview_btn),
                                                    onClick = { previewingTemplate = tpl }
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
                    }
                }
                2 -> ImageManagerPane(
                    images = images, ui = ui,
                    onValidate = viewModel::validateImageUrl,
                    onSave = viewModel::saveImageAsset,
                    onDelete = viewModel::deleteImageAsset,
                    onCrop = viewModel::cropGalleryImage,
                    onRefreshPortal = { viewModel.loadPortalAssets(true) },
                    onRefreshPublicCatalog = viewModel::refreshPublicArtworkCatalog,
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
            confirmButton = { TextButton(onClick = { viewModel.importJson(raw); showImport = false }) { Text(stringResource(R.string.lib_import_json)) } },
            dismissButton = { TextButton(onClick = { showImport = false }) { Text(stringResource(R.string.action_cancel)) } }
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
        val loadedManifest = (ui.publicArtworkState as? PublicArtworkCatalogState.Loaded)?.manifest
        val manifestGif = remember(tpl, loadedManifest) {
            ArtworkManifestCatalog.resolveAnimatedAssetForTemplate(tpl, loadedManifest)
        }
        val decoLevel = DecorationLevel.fromKey(decorationLevelKey)
        var styleOverride by remember(tpl.id) { mutableStateOf<AestheticDecorationStyle?>(null) }
        var plainFallback by remember(tpl.id) { mutableStateOf(false) }
        val effectiveActivity = remember(tpl, decoLevel, loadedManifest, styleOverride, plainFallback) {
            val base = tpl.activityWithManifestArtwork(decoLevel, loadedManifest, styleOverride)
            if (plainFallback) UnicodeDecorationEngine.toPlainActivity(base) else base
        }
        val discordPayloadImage = remember(effectiveActivity.largeImage) {
            phaindcrd.presenceforge.engine.DiscordAssetSanitizer.sanitizeForDiscordPayload(effectiveActivity.largeImage)
        }
        AlertDialog(
            onDismissRequest = { previewingTemplate = null },
            title = { Text(tpl.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LivePreviewCard(
                        activity = effectiveActivity,
                        isLive = false,
                        hasUnpublishedEdits = false,
                        connectedUser = null,
                        customization = ui.customization,
                        expanded = true,
                        onToggleExpanded = {},
                        portalAssetUrls = ui.portalAssetUrls,
                        isPresetPreview = true
                    )
                    Text(
                        text = stringResource(R.string.deco_style_override_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "style_default") {
                            FilterChip(
                                selected = styleOverride == null,
                                onClick = { styleOverride = null },
                                label = { Text(stringResource(R.string.deco_style_default), maxLines = 1) }
                            )
                        }
                        items(SelectableDecorationStyles, key = { it.name }) { st ->
                            FilterChip(
                                selected = styleOverride == st,
                                onClick = { styleOverride = st },
                                label = { Text(st.displayLabel, maxLines = 1) }
                            )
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
                    if (discordPayloadImage.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.lib_tpl_discord_asset_target, discordPayloadImage),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = stringResource(R.string.lib_tpl_attribution, manifestGif?.attribution ?: tpl.artworkAttribution),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText
                    )
                    if (tpl.hasAnimatedPreview && manifestGif == null && !tpl.hasHostedDiscordGif) {
                        Text(
                            text = stringResource(R.string.lib_tpl_animated_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { previewingTemplate = null; onLoadTemplate(tpl.id, effectiveActivity, false) }) { Text(stringResource(R.string.lib_load)) }
                    Button(onClick = { previewingTemplate = null; onLoadTemplate(tpl.id, effectiveActivity, true) }) { Text(stringResource(R.string.lib_apply)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { previewingTemplate = null }) { Text(stringResource(R.string.action_close)) }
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
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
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
    onRefreshPublicCatalog: () -> Unit,
    onApply: (String, Boolean) -> Unit
) {
    val semantic = LocalPresenceColors.current
    var label by remember { mutableStateOf("") }
    var urlOrKey by remember { mutableStateOf("") }
    var ghRaw by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var previewAsset by remember { mutableStateOf<ImageAssetEntity?>(null) }
    var previewPublicEntry by remember { mutableStateOf<ManifestArtworkEntry?>(null) }
    var deletingImage by remember { mutableStateOf<ImageAssetEntity?>(null) }
    val context = LocalContext.current
    var searchKeyword by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onCrop(uri, zoom)
    }

    val resolvedPreviewSource = remember(urlOrKey, ghRaw) {
        if (ghRaw) GitHubRawHostAdapter.convertToRawUrl(urlOrKey).getOrElse { urlOrKey.trim() } else urlOrKey.trim()
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
        item(key = "img_public_catalog") {
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lib_public_catalog_title), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.lib_public_catalog_subtitle), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    }
                    OutlinedButton(onClick = onRefreshPublicCatalog, shape = MaterialTheme.shapes.small) {
                        Text(stringResource(R.string.lib_portal_refresh), maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (val ps = ui.publicArtworkState) {
                    PublicArtworkCatalogState.Idle,
                    PublicArtworkCatalogState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.lib_portal_loading), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    }
                    is PublicArtworkCatalogState.Loaded -> {
                        val animatedCount = remember(ps.manifest) { ps.manifest.assets.count { it.isAnimatedGifOrWebp } }
                        val ordered = remember(ps.manifest) {
                            ps.manifest.assets.sortedByDescending { it.isAnimatedGifOrWebp }
                        }
                        Text(
                            text = when {
                                !ps.fromRemoteManifest -> stringResource(R.string.lib_public_catalog_offline)
                                animatedCount == 0 -> stringResource(R.string.lib_public_catalog_gif_pending)
                                else -> stringResource(R.string.lib_public_catalog_synced, ps.manifest.assets.size, animatedCount)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (animatedCount > 0) semantic.success else semantic.mutedText
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ordered, key = { it.id }) { entry ->
                                val fallbackRes = remember(entry.id) { TemplateArtworkResolver.resolveDrawableRes(entry.id) }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .width(84.dp)
                                        .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { previewPublicEntry = entry }
                                        .padding(4.dp)
                                ) {
                                    Box(modifier = Modifier.size(60.dp)) {
                                        ManagedAsyncImage(
                                            source = if (fallbackRes != null) entry.id else entry.publicUrl,
                                            contentDescription = entry.id,
                                            targetSizePx = 160,
                                            fallbackDrawableRes = fallbackRes,
                                            modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.small)
                                        )
                                        if (entry.isAnimatedGifOrWebp) {
                                            Text(
                                                text = stringResource(R.string.lib_badge_discord_gif),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(2.dp)
                                                    .background(semantic.success.copy(alpha = 0.92f), MaterialTheme.shapes.extraSmall)
                                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(entry.id, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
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
                if (ImageSourceClassifier.isRenderableByCoil(resolvedPreviewSource)) {
                    Spacer(Modifier.height(8.dp))
                    ManagedAsyncImage(resolvedPreviewSource, label.ifBlank { null }, targetSizePx = 256, showRetryOnError = true, modifier = Modifier.size(92.dp).clip(MaterialTheme.shapes.small))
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
                    Text(stringResource(R.string.lib_img_zoom_label, String.format(Locale.ROOT, "%.1fx", zoom)), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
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
        items(images, key = { it.id }, contentType = { "image" }) { img ->
            val kind = remember(img.value) { ImageSourceClassifier.classify(img.value) }
            val kindBadge = when (kind) {
                ImageSourceKind.REMOTE_HTTPS, ImageSourceKind.REMOTE_HTTP_CLEARTEXT -> stringResource(R.string.lib_img_badge_url)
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
                    IconButton(onClick = { deletingImage = img }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                }
            }
        }
    }

    previewPublicEntry?.let { entry ->
        val fallbackRes = remember(entry.id) { TemplateArtworkResolver.resolveDrawableRes(entry.id) }
        AlertDialog(
            onDismissRequest = { previewPublicEntry = null },
            title = { Text(entry.id, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ManagedAsyncImage(
                        source = if (fallbackRes != null) entry.id else entry.publicUrl,
                        contentDescription = entry.id,
                        contentScale = ContentScale.Fit,
                        targetSizePx = 512,
                        fallbackDrawableRes = fallbackRes,
                        showRetryOnError = true,
                        modifier = Modifier.fillMaxWidth().height(200.dp).clip(MaterialTheme.shapes.medium)
                    )
                    Text(
                        text = stringResource(R.string.lib_tpl_discord_asset_target, entry.publicUrl),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.lib_tpl_attribution, entry.attribution),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { onApply(entry.id, false); previewPublicEntry = null }) { Text(stringResource(R.string.lib_img_set_small)) }
                    Button(onClick = { onApply(entry.id, true); previewPublicEntry = null }) { Text(stringResource(R.string.lib_img_set_large)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { previewPublicEntry = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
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

    deletingImage?.let { asset ->
        AlertDialog(
            onDismissRequest = { deletingImage = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.lib_delete_image_confirm, asset.label)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(asset)
                    deletingImage = null
                }) { Text(stringResource(R.string.action_delete), color = semantic.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingImage = null }) { Text(stringResource(R.string.action_cancel)) }
            }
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
    var sample by rememberSaveable { mutableStateOf("PresenceForge – Custom Status") }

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
        items(PreviewOnlyTextStyles, key = { it.name }, contentType = { "style_preview" }) { style ->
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
                        Text(stringResource(style.labelRes), style = MaterialTheme.typography.labelSmall, color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.mutedText, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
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
        items(DiscordPublishableTextStyles, key = { it.name }, contentType = { "style_discord" }) { style ->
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
                        Text(stringResource(style.labelRes), style = MaterialTheme.typography.labelSmall, color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.mutedText, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                        if (isSelected) Text(stringResource(R.string.style_active_badge), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Text(out, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PresenceOutlinedButton(text = stringResource(R.string.lib_copy), onClick = { clipboard.setText(AnnotatedString(out)) })
                        PresenceSecondaryButton(text = stringResource(R.string.style_use_in_studio), onClick = { onApplyToStudio(out) })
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
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.style_curated_symbols_title), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UnicodeDecorationEngine.curatedSymbols.forEach { sym ->
                        AssistChip(onClick = { clipboard.setText(AnnotatedString(sym)) }, label = { Text(sym) })
                    }
                }
            }
        }
    }
}
