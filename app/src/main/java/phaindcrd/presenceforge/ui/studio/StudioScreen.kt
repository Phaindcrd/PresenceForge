package phaindcrd.presenceforge.ui.studio

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.AccountIdentityStatus
import phaindcrd.presenceforge.domain.ActivePresenceStateResolver
import phaindcrd.presenceforge.domain.AestheticDecorationStyle
import phaindcrd.presenceforge.domain.AppIdValidator
import phaindcrd.presenceforge.domain.ArtworkOrigin
import phaindcrd.presenceforge.domain.DecorationLevel
import phaindcrd.presenceforge.domain.DiscordLimits
import phaindcrd.presenceforge.domain.DiscordOAuthProtocol
import phaindcrd.presenceforge.domain.DiscordOAuthState
import phaindcrd.presenceforge.domain.PresenceComposerHelper
import phaindcrd.presenceforge.domain.PublishedSourceKind
import phaindcrd.presenceforge.domain.StyleHelper
import phaindcrd.presenceforge.domain.TimerRangeError
import phaindcrd.presenceforge.domain.TimerScheduleHelper
import phaindcrd.presenceforge.domain.UnicodeDecorationEngine
import phaindcrd.presenceforge.domain.UnicodeFontCategory
import phaindcrd.presenceforge.domain.UnicodeFontStyle
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.ui.components.GifMicroBadge
import phaindcrd.presenceforge.ui.components.ManagedAsyncImage
import phaindcrd.presenceforge.ui.preview.LivePreviewCard
import phaindcrd.presenceforge.ui.theme.*

private val StandardActivityTypes = ActivityType.entries.filter { !it.experimental }
private val ExperimentalActivityTypes = ActivityType.entries.filter { it.experimental }
private val StudioAuraStyles = AestheticDecorationStyle.entries.filter { it != AestheticDecorationStyle.NONE }
private val StudioGifBadgeFont = FontFamily(Font(R.font.liberation_mono_bold, FontWeight.Bold))
private val StudioQuickFrames: List<Pair<String, Pair<String, String>>> = listOf(
    "「」" to ("「 " to " 」"),
    "『』" to ("『 " to " 』"),
    "⟨⟩" to ("⟨ " to " ⟩"),
    "【】" to ("【 " to " 】"),
    "〖〗" to ("〖 " to " 〗"),
    "《》" to ("《 " to " 》"),
    "〔〕" to ("〔 " to " 〕"),
    "⌜ ⌝" to ("⌜ " to " ⌝"),
    "✦ ✦" to ("✦ " to " ✦"),
    "✧ ✧" to ("✧ " to " ✧"),
    "☾ ☽" to ("☾ " to " ☽"),
    "♡ ♡" to ("♡ " to " ♡"),
    "† †" to ("† " to " †"),
    "୨୧ ୨୧" to ("୨୧ " to " ୨୧"),
    "⋆˙⟡" to ("⋆˙⟡ " to " ⟡˙⋆"),
    "꧁ ꧂" to ("꧁ " to " ꧂"),
    "‧₊˚" to ("‧₊˚ " to " ˚₊‧"),
    "» «" to ("» " to " «"),
    "// //" to ("// " to " //"),
    "【✦】" to ("【✦ " to " ✦】")
)

private data class StudioSymbolPack(
    val key: String,
    val labelRes: Int,
    val items: List<String>
)

private val StudioSymbolPacks: List<StudioSymbolPack> = listOf(
    StudioSymbolPack(
        key = "stars",
        labelRes = R.string.studio_sym_cat_stars,
        items = listOf(
            "✦", "✧", "⋆", "★", "☆", "✩", "✪", "✫", "✬", "✭",
            "✮", "✯", "✰", "✴", "✵", "✶", "✷", "✸", "✹", "✺",
            "☾", "☽", "☀", "☁", "❄", "☄", "⟡"
        )
    ),
    StudioSymbolPack(
        key = "hearts",
        labelRes = R.string.studio_sym_cat_hearts,
        items = listOf(
            "♡", "♥", "❥", "❣", "❦", "❧", "❀", "✿", "❁", "✾",
            "✽", "❃", "⚘", "୨୧", "₊˚", "˚₊", "⊹", "༊", "ʚ", "ɞ"
        )
    ),
    StudioSymbolPack(
        key = "gothic",
        labelRes = R.string.studio_sym_cat_gothic,
        items = listOf(
            "†", "‡", "𖤐", "⛧", "༒", "✟", "✞", "✠", "❖", "◈",
            "◇", "◆", "◊", "☩", "☥", "☬", "☠", "⚔", "♛", "♚"
        )
    ),
    StudioSymbolPack(
        key = "music_game",
        labelRes = R.string.studio_sym_cat_music_game,
        items = listOf(
            "♪", "♫", "♬", "♩", "♭", "♯", "▶", "⏸", "⏭", "⏮",
            "↻", "⚡", "⌖", "⌘", "⌥", "⌬", "⟁", "⟐", "▲", "▼",
            "▸", "◂", "◎", "◉"
        )
    ),
    StudioSymbolPack(
        key = "arrows",
        labelRes = R.string.studio_sym_cat_arrows,
        items = listOf(
            "→", "←", "↑", "↓", "↔", "↕", "↗", "↘", "⟹", "⟸",
            "⇢", "⇠", "➔", "➜", "➢", "➤", "»", "«", "‹", "›",
            "⌜", "⌝", "⌞", "⌟", "┆", "┊"
        )
    ),
    StudioSymbolPack(
        key = "kaomoji",
        labelRes = R.string.studio_sym_cat_kaomoji,
        items = listOf(
            "(｡•̀ᴗ-)✧", "(˘︶˘).｡*♡", "(づ｡◕‿‿◕｡)づ", "(¬‿¬)",
            "(•_•)", "ʕ•ᴥ•ʔ", "(=^･ω･^=)", "(╥﹏╥)",
            "(๑˃ᴗ˂)ﻭ", "(￣^￣)ゞ", "☆⌒(> _ <)", "(つ✧ω✧)つ",
            "(｡•́︿•̀｡)", "✧*｡٩(ˊᗜˋ*)و✧*｡", "( ˘ ³˘)♥", "(╯°□°)╯︵ ┻━┻"
        )
    )
)

internal class StudioPreviewScrollController(
    initialExpanded: Boolean = true,
    private val collapseDownPx: Float = 20f,
    private val expandUpAtTopPx: Float = 36f
) {
    var expanded: Boolean = initialExpanded
        private set
    private var manualCollapsedAtTop: Boolean = false
    private var accumulatedDownPx: Float = 0f
    private var accumulatedUpPx: Float = 0f

    /**
     * Handles vertical scroll deltas from [NestedScrollConnection.onPreScroll]:
     * - Negative [deltaY] (scrolling down into the editor cards below) reliably collapses the
     *   preview once cumulative travel reaches [collapseDownPx], even if the user manually opened
     *   the preview earlier or the list has limited remaining scroll distance.
     * - Positive [deltaY] (scrolling back up) expands the preview only when already at the top
     *   ([isAtTop]) and not explicitly collapsed at the top. Layout-driven offset shifts caused
     *   by collapsing the preview can never bounce it back open.
     */
    fun onPreScrollDelta(deltaY: Float, isAtTop: Boolean): Boolean {
        if (deltaY < 0f) {
            accumulatedUpPx = 0f
            accumulatedDownPx += -deltaY
            if (expanded && accumulatedDownPx >= collapseDownPx) {
                expanded = false
                manualCollapsedAtTop = false
                accumulatedDownPx = 0f
            } else if (!expanded) {
                manualCollapsedAtTop = false
            }
        } else if (deltaY > 0f) {
            accumulatedDownPx = 0f
            if (isAtTop && !expanded && !manualCollapsedAtTop) {
                accumulatedUpPx += deltaY
                if (accumulatedUpPx >= expandUpAtTopPx) {
                    expanded = true
                    accumulatedUpPx = 0f
                }
            } else {
                accumulatedUpPx = 0f
            }
        }
        return expanded
    }

    fun onToggleManual(isAtTop: Boolean): Boolean {
        expanded = !expanded
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        manualCollapsedAtTop = !expanded && isAtTop
        return expanded
    }

    fun syncExpanded(value: Boolean) {
        expanded = value
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    onNavigateToSettings: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val a = state.activity
    val keeper = state.keeper
    val cust = state.userPrefs.customization
    val linkedDiscordUser = state.userPrefs.activeLinkedDiscordUser
    val isAppIdConfigured = AppIdValidator.isConfigured(state.userPrefs.appId)

    val listState = rememberLazyListState()
    var previewExpanded by rememberSaveable { mutableStateOf(true) }
    val previewScrollController = remember { StudioPreviewScrollController(initialExpanded = previewExpanded) }
    LaunchedEffect(previewExpanded) {
        previewScrollController.syncExpanded(previewExpanded)
    }
    val previewNestedScroll = remember(listState, previewScrollController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    val isAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= 4
                    val nextExpanded = previewScrollController.onPreScrollDelta(available.y, isAtTop)
                    if (nextExpanded != previewExpanded) {
                        previewExpanded = nextExpanded
                    }
                }
                return Offset.Zero
            }
        }
    }

    var showExperimentalTypes by rememberSaveable { mutableStateOf(a.type.experimental) }
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showConnectDiscordDialog by rememberSaveable { mutableStateOf(false) }
    var artworkSubTab by rememberSaveable { mutableIntStateOf(0) }
    var showArtworkMoreLinks by rememberSaveable { mutableStateOf(false) }
    var styleSubTab by rememberSaveable { mutableIntStateOf(0) }
    var auraExpressive by rememberSaveable { mutableStateOf(false) }
    var proSubTab by rememberSaveable { mutableIntStateOf(0) }

    var pickingForStart by remember { mutableStateOf<Boolean?>(null) }
    var pendingDateMillis by remember { mutableStateOf<Long?>(null) }

    val timerValidation = remember(a.startEpoch, a.endEpoch, a.timeMode) {
        if (a.timeMode == TimeMode.START_AND_END) TimerScheduleHelper.validateRange(a.startEpoch, a.endEpoch)
        else TimerScheduleHelper.validateRange(null, null)
    }

    val accountIdentity = remember(keeper, linkedDiscordUser) {
        ActivePresenceStateResolver.resolveAccountIdentity(keeper, linkedDiscordUser)
    }
    val publishedSource = remember(keeper) { ActivePresenceStateResolver.resolvePublishedSource(keeper) }

    val livePulse = remember { Animatable(1f) }
    var prevStatus by remember { mutableStateOf(keeper.status) }
    LaunchedEffect(keeper.status) {
        if (!reduced && prevStatus != KeeperPublishStatus.LIVE && keeper.status == KeeperPublishStatus.LIVE) {
            livePulse.animateTo(1.015f, spring(stiffness = Spring.StiffnessMedium))
            livePulse.animateTo(1f, spring(stiffness = Spring.StiffnessLow))
        }
        prevStatus = keeper.status
    }

    Column(modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 14.dp)) {
        // 1. Minimalist Connection & Account Strip
        ThemedCard(
            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp).graphicsLayer { scaleX = livePulse.value; scaleY = livePulse.value }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val (statusText, dotColor, statusIcon) = when (keeper.status) {
                            KeeperPublishStatus.LIVE -> Triple(
                                if (keeper.isSimulatedMode) stringResource(R.string.status_connected_simulated)
                                else stringResource(R.string.status_connected),
                                semantic.success,
                                Icons.Rounded.CheckCircle
                            )
                            KeeperPublishStatus.CONNECTING -> Triple(stringResource(R.string.status_connecting), semantic.warning, Icons.Rounded.Sync)
                            KeeperPublishStatus.PUBLISHING -> Triple(stringResource(R.string.status_publishing), MaterialTheme.colorScheme.primary, Icons.Rounded.Sync)
                            KeeperPublishStatus.CLEARING -> Triple(stringResource(R.string.status_clearing), semantic.mutedText, Icons.Rounded.Sync)
                            KeeperPublishStatus.PAUSED -> Triple(stringResource(R.string.status_paused), semantic.warning, Icons.Rounded.PauseCircle)
                            KeeperPublishStatus.ERROR -> Triple(stringResource(R.string.status_error_prefix, keeper.statusMessage), semantic.error, Icons.Rounded.ErrorOutline)
                            KeeperPublishStatus.OFF -> Triple(stringResource(R.string.status_disconnected), semantic.mutedText, Icons.Rounded.RadioButtonUnchecked)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.toggle_show_presence), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (state.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp, color = dotColor)
                            } else {
                                Icon(statusIcon, contentDescription = null, tint = dotColor, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(statusText, style = MaterialTheme.typography.labelSmall, color = dotColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(checked = state.isRichPresenceOn, onCheckedChange = viewModel::onToggleRichPresence)
                }

                // Compact Discord account bar (verified via SDK IPC or official Discord OAuth2 PKCE)
                if (state.oauthState is DiscordOAuthState.Exchanging) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(11.dp), strokeWidth = 1.6.dp, color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.oauth_linking_progress),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else when (accountIdentity.status) {
                    AccountIdentityStatus.VERIFIED -> {
                        val verifiedUser = accountIdentity.user
                        val avatarUrl = verifiedUser?.avatarUrl
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!avatarUrl.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(semantic.success.copy(alpha = 0.40f), CircleShape)
                                        .padding(1.5.dp)
                                        .clip(CircleShape)
                                ) {
                                    ManagedAsyncImage(
                                        source = avatarUrl,
                                        contentDescription = accountIdentity.displayLabel,
                                        targetSizePx = 128,
                                        showLoadingSpinner = false,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = semantic.success, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = accountIdentity.displayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.success,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (keeper.status == KeeperPublishStatus.LIVE || linkedDiscordUser != null) {
                                IconButton(onClick = viewModel::refreshConnectedAccount, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.connected_account_refresh_cd), tint = semantic.mutedText, modifier = Modifier.size(15.dp))
                                }
                            }
                            if (linkedDiscordUser != null) {
                                IconButton(onClick = viewModel::disconnectDiscordAccount, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.LinkOff, contentDescription = stringResource(R.string.oauth_disconnect_cd), tint = semantic.error.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                    AccountIdentityStatus.LOADING -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(11.dp), strokeWidth = 1.5.dp, color = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.connected_account_loading), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    AccountIdentityStatus.UNAVAILABLE -> {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.PersonOff, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(15.dp))
                            Text(stringResource(R.string.connected_account_unavailable), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (isAppIdConfigured) {
                                TextButton(onClick = { viewModel.clearOAuthError(); showConnectDiscordDialog = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                    Text(stringResource(R.string.oauth_connect_btn), maxLines = 1)
                                }
                            }
                            IconButton(onClick = viewModel::refreshConnectedAccount, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.connected_account_refresh_cd), tint = semantic.mutedText, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                    AccountIdentityStatus.SIMULATED -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Science, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(14.dp))
                            Text(stringResource(R.string.connected_account_simulated), style = MaterialTheme.typography.labelSmall, color = semantic.warning, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    AccountIdentityStatus.DISCONNECTED -> {
                        if (isAppIdConfigured) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(15.dp))
                                    Text(stringResource(R.string.oauth_not_linked_hint), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = { viewModel.clearOAuthError(); showConnectDiscordDialog = true },
                                    shape = MaterialTheme.shapes.small,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.oauth_connect_btn), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                val oauthError = (state.oauthState as? DiscordOAuthState.Error)?.message
                if (!oauthError.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = semantic.error, modifier = Modifier.size(14.dp))
                        Text(oauthError, style = MaterialTheme.typography.labelSmall, color = semantic.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }

                val draftFallback = stringResource(R.string.rp_published_draft_fallback)
                val activePresetLabel = state.activePresetTitle
                val activeInfoLine = when {
                    publishedSource != null -> {
                        val profileName = publishedSource.profileName.ifBlank { draftFallback }
                        val text = when (publishedSource.kind) {
                            PublishedSourceKind.AUTOMATION_RULE -> stringResource(R.string.rp_published_by_rule_label, profileName, publishedSource.ruleTitle.ifBlank { profileName })
                            PublishedSourceKind.AUTOMATION_NOW_PLAYING -> stringResource(R.string.rp_published_now_playing_label, profileName)
                            PublishedSourceKind.AUTOMATION_ROTATION -> stringResource(R.string.rp_published_rotation_label, profileName)
                            PublishedSourceKind.AUTOMATION_FALLBACK -> stringResource(R.string.rp_published_fallback_label, profileName)
                            else -> stringResource(R.string.rp_published_profile_label, profileName)
                        }
                        text to semantic.success
                    }
                    !activePresetLabel.isNullOrBlank() ->
                        stringResource(R.string.rp_editing_profile_label, activePresetLabel) to semantic.mutedText
                    else -> null
                }
                activeInfoLine?.let { (line, tint) ->
                    Text(line, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 2. Scroll-Collapsing Discord Live Preview
        LivePreviewCard(
            activity = a,
            isLive = keeper.status == KeeperPublishStatus.LIVE,
            hasUnpublishedEdits = state.hasUnpublishedEdits,
            connectedUser = accountIdentity.user,
            customization = cust,
            expanded = previewExpanded,
            onToggleExpanded = {
                val isAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= 4
                previewExpanded = previewScrollController.onToggleManual(isAtTop)
            },
            portalAssetUrls = state.portalAssetUrls,
            keeperStatus = keeper.status,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        // 3. Slim Action Bar
        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = viewModel::undo, enabled = state.canUndo, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.action_undo), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = viewModel::redo, enabled = state.canRedo, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.action_redo), modifier = Modifier.size(20.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PresenceSecondaryButton(
                    text = stringResource(R.string.action_save_preset),
                    onClick = { showSaveDialog = true },
                    leadingIcon = Icons.Rounded.BookmarkAdd,
                    compact = true
                )
                PresenceOutlinedButton(
                    text = stringResource(R.string.action_reset),
                    onClick = { showResetDialog = true },
                    compact = true
                )
            }
        }

        state.validation.errors.firstOrNull()?.let { Text(it, color = semantic.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
        if (!timerValidation.isValid && timerValidation.error == TimerRangeError.END_BEFORE_OR_EQUAL_START) {
            Text(stringResource(R.string.timer_err_end_before_start), color = semantic.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp))
        }
        state.validation.warnings.firstOrNull()?.let { Text(it, color = semantic.warning, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
        state.statusBanner?.let { Text(it, color = semantic.mutedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }

        // 4. Clean 4-Card Progressive Editor Form
        val badgeShort = stringResource(R.string.studio_badge_short)
        val artworkSummary = remember(a.largeImage, a.smallImage, badgeShort) {
            val lgTag = when {
                a.largeImage.isBlank() -> null
                BuiltInArtworkUrlResolver.isBuiltInAnimatedKey(a.largeImage) -> "GIF"
                a.largeImage.startsWith("https://", ignoreCase = true) -> "URL"
                else -> "IMG"
            }
            val smTag = when {
                a.smallImage.isBlank() -> null
                BuiltInArtworkUrlResolver.isBuiltInAnimatedKey(a.smallImage) -> "Mini GIF"
                a.smallImage.startsWith("avatar_", ignoreCase = true) -> "Avatar"
                else -> badgeShort
            }
            listOfNotNull(lgTag, smTag).joinToString(" · ")
        }
        val activeTimeModeLabel = stringResource(UiLabelLocalizer.timeModeRes(a.timeMode))
        val proSummary = remember(a.timeMode, activeTimeModeLabel, a.buttons.size, a.partyCur, a.partyMax) {
            buildList {
                if (a.timeMode != TimeMode.NONE) add(activeTimeModeLabel)
                if (a.buttons.isNotEmpty()) add("${a.buttons.size} btn")
                if (a.partyCur != null && a.partyMax != null) add("${a.partyCur}/${a.partyMax}")
            }.joinToString(" · ")
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).nestedScroll(previewNestedScroll),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 10.dp)
        ) {
            // CARD 1 — Core Presence (minimal, distraction-free, with quick status-source & clickable links)
            item(key = "core_text", contentType = "section") {
                var showFieldLinks by rememberSaveable { mutableStateOf(false) }
                val fieldLinkCount = (if (a.detailsUrl.isNotBlank()) 1 else 0) + (if (a.stateUrl.isNotBlank()) 1 else 0)
                CollapsibleSection(
                    title = stringResource(R.string.section_core),
                    icon = Icons.Rounded.EditNote,
                    summary = "${stringResource(UiLabelLocalizer.activityTypeRes(a.type))} · ${stringResource(UiLabelLocalizer.statusDisplayRes(a.statusDisplay))}",
                    initiallyExpanded = true
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StandardActivityTypes, key = { it.name }) { t ->
                            FilterChip(
                                selected = a.type == t,
                                onClick = { viewModel.updateActivity { it.copy(type = t) } },
                                label = { Text(stringResource(UiLabelLocalizer.activityTypeRes(t))) }
                            )
                        }
                        item(key = "exp_toggle") {
                            FilterChip(
                                selected = showExperimentalTypes || a.type.experimental,
                                onClick = { showExperimentalTypes = !showExperimentalTypes },
                                label = { Text(if (showExperimentalTypes) "−" else "+ ${stringResource(R.string.studio_more_types)}") }
                            )
                        }
                    }
                    MotionAwareAnimatedVisibility(visible = showExperimentalTypes) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ExperimentalActivityTypes.forEach { t ->
                                    val tLabel = stringResource(UiLabelLocalizer.activityTypeRes(t))
                                    FilterChip(
                                        selected = a.type == t,
                                        onClick = { viewModel.updateActivity { it.copy(type = t) } },
                                        label = { Text(stringResource(R.string.studio_exp_tag, tLabel)) }
                                    )
                                }
                            }
                            val expSpecificRes = UiLabelLocalizer.experimentalPreviewNoteRes(a.type)
                            Text(
                                text = stringResource(expSpecificRes ?: R.string.hint_experimental_warning),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning
                            )
                        }
                    }

                    CountedField(stringResource(R.string.field_name), a.name, DiscordLimits.NAME_MAX) { v -> viewModel.updateActivity("name") { it.copy(name = v) } }
                    CountedField(stringResource(R.string.field_details), a.details, DiscordLimits.DETAILS_MAX) { v -> viewModel.updateActivity("details") { it.copy(details = v) } }
                    CountedField(stringResource(R.string.field_state), a.state, DiscordLimits.STATE_MAX) { v -> viewModel.updateActivity("state") { it.copy(state = v) } }

                    // Compact quick-controls: Status Display source + 1-tap Details/State swap
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_status_source),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText
                        )
                        if (a.details.isNotBlank() || a.state.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    viewModel.updateActivity {
                                        it.copy(
                                            details = it.state,
                                            state = it.details,
                                            detailsUrl = it.stateUrl,
                                            stateUrl = it.detailsUrl
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(stringResource(R.string.studio_swap_lines), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StatusDisplay.entries, key = { it.name }) { sd ->
                            FilterChip(
                                selected = a.statusDisplay == sd,
                                onClick = { viewModel.updateActivity { it.copy(statusDisplay = sd) } },
                                label = { Text(stringResource(UiLabelLocalizer.statusDisplayRes(sd))) }
                            )
                        }
                    }

                    // Expandable clickable Details/State links
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { showFieldLinks = !showFieldLinks }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = semantic.mutedText, modifier = Modifier.size(15.dp))
                            Text(
                                text = if (fieldLinkCount > 0) "${stringResource(R.string.studio_core_links_toggle)} ($fieldLinkCount)"
                                else stringResource(R.string.studio_core_links_toggle),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (fieldLinkCount > 0) MaterialTheme.colorScheme.primary else semantic.mutedText
                            )
                        }
                        Icon(if (showFieldLinks) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = semantic.mutedText, modifier = Modifier.size(18.dp))
                    }
                    MotionAwareAnimatedVisibility(visible = showFieldLinks) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CountedField(stringResource(R.string.field_details_url), a.detailsUrl, DiscordLimits.FIELD_URL_MAX) { v -> viewModel.updateActivity { it.copy(detailsUrl = v) } }
                            CountedField(stringResource(R.string.field_state_url), a.stateUrl, DiscordLimits.FIELD_URL_MAX) { v -> viewModel.updateActivity { it.copy(stateUrl = v) } }
                        }
                    }
                }
            }

            // CARD 2 — Artwork & Media (Live pair strip + Large | Small segmented sub-tabs)
            item(key = "artwork", contentType = "section") {
                CollapsibleSection(
                    title = stringResource(R.string.section_artwork),
                    icon = Icons.Rounded.PhotoLibrary,
                    summary = artworkSummary.ifBlank { null }
                ) {
                    // Compact visual Large+Small pair preview with 1-tap Randomize & Swap
                    Surface(
                        color = semantic.elevatedSurface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, semantic.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.size(44.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .align(Alignment.TopStart)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, semantic.border, MaterialTheme.shapes.small),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (a.largeImage.isNotBlank()) {
                                        val largePreviewSrc = state.portalAssetUrls[a.largeImage] ?: a.largeImage
                                        ManagedAsyncImage(
                                            source = largePreviewSrc,
                                            contentDescription = a.largeImage,
                                            contentScale = ContentScale.Crop,
                                            targetSizePx = 128,
                                            showLoadingSpinner = false,
                                            showRetryOnError = true,
                                            animate = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Image, contentDescription = null, tint = semantic.mutedText, modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (a.smallImage.isNotBlank()) {
                                    val smallPreviewSrc = state.portalAssetUrls[a.smallImage] ?: a.smallImage
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .align(Alignment.BottomEnd)
                                            .background(semantic.elevatedSurface, CircleShape)
                                            .padding(1.5.dp)
                                            .clip(CircleShape)
                                    ) {
                                        ManagedAsyncImage(
                                            source = smallPreviewSrc,
                                            contentDescription = a.smallImage,
                                            contentScale = ContentScale.Crop,
                                            targetSizePx = 96,
                                            showLoadingSpinner = false,
                                            animate = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                            val largeOrigin = remember(a.largeImage, state.portalAssetUrls) {
                                PresenceComposerHelper.classifyArtworkOrigin(a.largeImage, state.portalAssetUrls.keys)
                            }
                            val (originLabelRes, originTone) = when (largeOrigin) {
                                ArtworkOrigin.BUILT_IN_GIF -> R.string.studio_artwork_origin_gif to MaterialTheme.colorScheme.primary
                                ArtworkOrigin.BUILT_IN_STATIC -> R.string.studio_artwork_origin_static to semantic.success
                                ArtworkOrigin.DISCORD_PORTAL -> R.string.studio_artwork_origin_portal to MaterialTheme.colorScheme.secondary
                                ArtworkOrigin.EXTERNAL_HTTPS -> R.string.studio_artwork_origin_https to MaterialTheme.colorScheme.tertiary
                                ArtworkOrigin.LOCAL_ONLY -> R.string.studio_artwork_origin_local to semantic.warning
                                ArtworkOrigin.CUSTOM_KEY -> R.string.studio_artwork_origin_custom to semantic.mutedText
                                ArtworkOrigin.EMPTY -> null to semantic.mutedText
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = a.largeImage.ifBlank { stringResource(R.string.studio_payload_empty) },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (originLabelRes != null) {
                                        PresenceStatusBadge(label = stringResource(originLabelRes), color = originTone)
                                    }
                                }
                                Text(
                                    text = a.smallImage.ifBlank { stringResource(R.string.studio_tab_small) + ": " + stringResource(R.string.studio_payload_empty) },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = viewModel::randomizeArtworkPair,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Casino, contentDescription = stringResource(R.string.studio_artwork_random_pair), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    viewModel.updateActivity {
                                        it.copy(
                                            largeImage = it.smallImage,
                                            smallImage = it.largeImage,
                                            largeText = it.smallText,
                                            smallText = it.largeText
                                        )
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.SwapVert, contentDescription = stringResource(R.string.studio_artwork_swap), tint = semantic.mutedText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    PillSegmentRow(
                        items = listOf(
                            stringResource(R.string.studio_tab_large),
                            stringResource(R.string.studio_tab_small)
                        ),
                        selectedIndex = artworkSubTab,
                        onSelect = { artworkSubTab = it }
                    )

                    if (artworkSubTab == 0) {
                        var largePickerSource by rememberSaveable { mutableIntStateOf(0) } // 0 = GIFs, 1 = Static, 2 = Portal
                        var largeArtworkQuery by rememberSaveable { mutableStateOf("") }
                        val hasPortalAssets = state.portalAssetUrls.isNotEmpty()
                        if (largePickerSource == 2 && !hasPortalAssets) largePickerSource = 0
                        val largeKeys = remember(largePickerSource, state.portalAssetUrls, largeArtworkQuery) {
                            val sourceKeys = when (largePickerSource) {
                                0 -> BuiltInArtworkUrlResolver.builtInHostedAnimatedKeys.toList()
                                1 -> BuiltInArtworkUrlResolver.curatedStaticAnimeKeys
                                else -> state.portalAssetUrls.keys.sorted()
                            }
                            PresenceComposerHelper.filterArtworkKeys(sourceKeys, largeArtworkQuery)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item("lg_src_gifs") {
                                    FilterChip(selected = largePickerSource == 0, onClick = { largePickerSource = 0 }, label = { Text(stringResource(R.string.studio_artwork_tab_gifs)) })
                                }
                                item("lg_src_static") {
                                    FilterChip(selected = largePickerSource == 1, onClick = { largePickerSource = 1 }, label = { Text(stringResource(R.string.studio_artwork_tab_anime)) })
                                }
                                if (hasPortalAssets) {
                                    item("lg_src_portal") {
                                        FilterChip(
                                            selected = largePickerSource == 2,
                                            onClick = { largePickerSource = 2 },
                                            label = { Text("${stringResource(R.string.studio_artwork_tab_portal)} (${state.portalAssetUrls.size})") }
                                        )
                                    }
                                }
                            }
                            if (a.largeImage.isNotBlank()) {
                                IconButton(
                                    onClick = { viewModel.updateActivity { it.copy(largeImage = "") } },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_delete), tint = semantic.mutedText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        OutlinedTextField(
                            value = largeArtworkQuery,
                            onValueChange = { largeArtworkQuery = it.take(40) },
                            placeholder = { Text(stringResource(R.string.studio_artwork_search_hint), style = MaterialTheme.typography.bodySmall) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (largeArtworkQuery.isNotEmpty()) {
                                    IconButton(onClick = { largeArtworkQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (largeKeys.isEmpty()) {
                            Text(
                                text = stringResource(R.string.studio_artwork_no_match),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(largeKeys, key = { "lg_${largePickerSource}_$it" }) { key ->
                                    val selected = a.largeImage.equals(key, ignoreCase = true)
                                    val isAnim = BuiltInArtworkUrlResolver.isBuiltInAnimatedKey(key)
                                    val imageSrc = if (largePickerSource == 2) state.portalAssetUrls[key].orEmpty() else key
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else semantic.border,
                                                shape = MaterialTheme.shapes.small
                                            )
                                            .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) {
                                                viewModel.updateActivity { it.copy(largeImage = key) }
                                            }
                                    ) {
                                        ManagedAsyncImage(
                                            source = imageSrc,
                                            contentDescription = key,
                                            contentScale = ContentScale.Crop,
                                            targetSizePx = 128,
                                            animate = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (isAnim) {
                                            GifMicroBadge(
                                                fontFamily = StudioGifBadgeFont,
                                                modifier = Modifier.align(Alignment.TopStart)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ClearableCountedField(stringResource(R.string.field_large_image), a.largeImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity("large_image") { it.copy(largeImage = v) } }
                        CountedField(stringResource(R.string.field_large_text), a.largeText, DiscordLimits.ASSET_TEXT_MAX) { v -> viewModel.updateActivity("large_text") { it.copy(largeText = v) } }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { showArtworkMoreLinks = !showArtworkMoreLinks }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.studio_artwork_more_links), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                            Icon(if (showArtworkMoreLinks) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = semantic.mutedText, modifier = Modifier.size(18.dp))
                        }
                        MotionAwareAnimatedVisibility(visible = showArtworkMoreLinks) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CountedField(stringResource(R.string.field_large_url), a.largeUrl, DiscordLimits.ASSET_URL_MAX) { v -> viewModel.updateActivity("large_url") { it.copy(largeUrl = v) } }
                                ClearableCountedField(stringResource(R.string.field_invite_cover), a.inviteCoverImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity("invite_cover") { it.copy(inviteCoverImage = v) } }
                            }
                        }
                    } else {
                        var smallPickerSource by rememberSaveable { mutableIntStateOf(0) } // 0 = Avatars, 1 = Mini GIFs, 2 = Portal
                        var smallArtworkQuery by rememberSaveable { mutableStateOf("") }
                        val hasPortalAssets = state.portalAssetUrls.isNotEmpty()
                        if (smallPickerSource == 2 && !hasPortalAssets) smallPickerSource = 0
                        val smallKeys = remember(smallPickerSource, state.portalAssetUrls, smallArtworkQuery) {
                            val sourceKeys = when (smallPickerSource) {
                                0 -> BuiltInArtworkUrlResolver.curatedSmallPictureKeys.filter {
                                    it.startsWith("small_") || it.startsWith("avatar_")
                                }
                                1 -> BuiltInArtworkUrlResolver.curatedSmallPictureKeys.filter { it.startsWith("gif_") }
                                else -> state.portalAssetUrls.keys.sorted()
                            }
                            PresenceComposerHelper.filterArtworkKeys(sourceKeys, smallArtworkQuery)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item("sm_src_avatars") {
                                    FilterChip(selected = smallPickerSource == 0, onClick = { smallPickerSource = 0 }, label = { Text(stringResource(R.string.studio_artwork_tab_avatars)) })
                                }
                                item("sm_src_minigifs") {
                                    FilterChip(selected = smallPickerSource == 1, onClick = { smallPickerSource = 1 }, label = { Text(stringResource(R.string.studio_artwork_tab_minigifs)) })
                                }
                                if (hasPortalAssets) {
                                    item("sm_src_portal") {
                                        FilterChip(
                                            selected = smallPickerSource == 2,
                                            onClick = { smallPickerSource = 2 },
                                            label = { Text(stringResource(R.string.studio_artwork_tab_portal)) }
                                        )
                                    }
                                }
                            }
                            if (a.smallImage.isNotBlank()) {
                                IconButton(
                                    onClick = { viewModel.updateActivity { it.copy(smallImage = "") } },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_delete), tint = semantic.mutedText, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        OutlinedTextField(
                            value = smallArtworkQuery,
                            onValueChange = { smallArtworkQuery = it.take(40) },
                            placeholder = { Text(stringResource(R.string.studio_artwork_search_hint), style = MaterialTheme.typography.bodySmall) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (smallArtworkQuery.isNotEmpty()) {
                                    IconButton(onClick = { smallArtworkQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (smallKeys.isEmpty()) {
                            Text(
                                text = stringResource(R.string.studio_artwork_no_match),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(smallKeys, key = { "sm_${smallPickerSource}_$it" }) { key ->
                                    val selected = a.smallImage.equals(key, ignoreCase = true)
                                    val isAnim = BuiltInArtworkUrlResolver.isBuiltInAnimatedKey(key)
                                    val imageSrc = if (smallPickerSource == 2) state.portalAssetUrls[key].orEmpty() else key
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .background(if (selected) MaterialTheme.colorScheme.primary else semantic.border, CircleShape)
                                            .padding(if (selected) 2.dp else 1.dp)
                                            .clip(CircleShape)
                                            .clippedClickable(shape = CircleShape, role = Role.Button) {
                                                viewModel.updateActivity { it.copy(smallImage = key) }
                                            }
                                    ) {
                                        ManagedAsyncImage(
                                            source = imageSrc,
                                            contentDescription = key,
                                            contentScale = ContentScale.Crop,
                                            targetSizePx = 128,
                                            showLoadingSpinner = false,
                                            animate = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (isAnim) {
                                            GifMicroBadge(
                                                fontFamily = StudioGifBadgeFont,
                                                modifier = Modifier.align(Alignment.BottomCenter)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ClearableCountedField(stringResource(R.string.field_small_image), a.smallImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity("small_image") { it.copy(smallImage = v) } }
                        CountedField(stringResource(R.string.field_small_text), a.smallText, DiscordLimits.ASSET_TEXT_MAX) { v -> viewModel.updateActivity("small_text") { it.copy(smallText = v) } }
                        CountedField(stringResource(R.string.field_small_url), a.smallUrl, DiscordLimits.ASSET_URL_MAX) { v -> viewModel.updateActivity("small_url") { it.copy(smallUrl = v) } }
                    }
                }
            }

            // CARD 3 — Style & Hyper-Personalization (Fonts | Symbols | Aura | Variables)
            item(key = "text_style", contentType = "section") {
                CollapsibleSection(
                    title = stringResource(R.string.section_text_style),
                    icon = Icons.Rounded.AutoAwesome,
                    summary = stringResource(R.string.studio_tab_fonts)
                ) {
                    var targetFieldIdx by rememberSaveable { mutableIntStateOf(0) } // -1 = All core fields (Name+Details+State)
                    var fontCategoryIdx by rememberSaveable { mutableIntStateOf(0) } // 0 = All, 1 = Classic, 2 = Expressive, 3 = Special
                    val targetLabels = listOf(
                        stringResource(R.string.field_name),
                        stringResource(R.string.field_details),
                        stringResource(R.string.field_state),
                        stringResource(R.string.field_large_text),
                        stringResource(R.string.field_small_text)
                    )
                    val isAllCoreTarget = targetFieldIdx == -1 && styleSubTab == 0
                    val effectiveFieldIdx = if (targetFieldIdx < 0) 0 else targetFieldIdx
                    val currentTargetValue = when {
                        isAllCoreTarget -> listOf(a.name, a.details, a.state).filter { it.isNotBlank() }.joinToString(" · ")
                        effectiveFieldIdx == 0 -> a.name
                        effectiveFieldIdx == 1 -> a.details
                        effectiveFieldIdx == 2 -> a.state
                        effectiveFieldIdx == 3 -> a.largeText
                        else -> a.smallText
                    }
                    val activeTargetLabel = if (isAllCoreTarget) {
                        stringResource(R.string.studio_style_target_all)
                    } else {
                        targetLabels[effectiveFieldIdx]
                    }
                    fun transformTarget(fn: (String, Int) -> String) {
                        viewModel.updateActivity { cur ->
                            if (isAllCoreTarget) {
                                cur.copy(
                                    name = if (cur.name.isNotBlank()) fn(cur.name, DiscordLimits.NAME_MAX) else cur.name,
                                    details = if (cur.details.isNotBlank()) fn(cur.details, DiscordLimits.DETAILS_MAX) else cur.details,
                                    state = if (cur.state.isNotBlank()) fn(cur.state, DiscordLimits.STATE_MAX) else cur.state
                                )
                            } else {
                                when (effectiveFieldIdx) {
                                    0 -> cur.copy(name = fn(cur.name, DiscordLimits.NAME_MAX))
                                    1 -> cur.copy(details = fn(cur.details, DiscordLimits.DETAILS_MAX))
                                    2 -> cur.copy(state = fn(cur.state, DiscordLimits.STATE_MAX))
                                    3 -> cur.copy(largeText = fn(cur.largeText, DiscordLimits.ASSET_TEXT_MAX))
                                    else -> cur.copy(smallText = fn(cur.smallText, DiscordLimits.ASSET_TEXT_MAX))
                                }
                            }
                        }
                    }

                    PillSegmentRow(
                        items = listOf(
                            stringResource(R.string.studio_tab_fonts),
                            stringResource(R.string.studio_tab_symbols),
                            stringResource(R.string.studio_tab_aura),
                            stringResource(R.string.studio_tab_vars)
                        ),
                        selectedIndex = styleSubTab,
                        onSelect = { styleSubTab = it }
                    )

                    if (styleSubTab != 2) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (styleSubTab == 0) {
                                item(key = "tgt_all") {
                                    FilterChip(
                                        selected = targetFieldIdx == -1,
                                        onClick = { targetFieldIdx = -1 },
                                        label = { Text(stringResource(R.string.studio_style_target_all), maxLines = 1) }
                                    )
                                }
                            }
                            items(targetLabels.size, key = { "tgt_$it" }) { idx ->
                                FilterChip(
                                    selected = effectiveFieldIdx == idx && !isAllCoreTarget,
                                    onClick = { targetFieldIdx = idx },
                                    label = { Text(targetLabels[idx], maxLines = 1) }
                                )
                            }
                        }
                        // Inline live target text HUD so styling changes are visible immediately without scrolling up
                        Surface(
                            color = semantic.elevatedSurface,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, semantic.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "${stringResource(R.string.studio_style_live_preview)} · $activeTargetLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentTargetValue.ifBlank { stringResource(R.string.studio_payload_empty) },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = if (currentTargetValue.isBlank()) semantic.mutedText else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (currentTargetValue.isNotBlank()) {
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(currentTargetValue)) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.lib_copy), tint = semantic.mutedText, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }

                    var symbolCategoryIdx by rememberSaveable { mutableIntStateOf(0) }
                    when (styleSubTab) {
                        0 -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item("case_plain") {
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                UnicodeDecorationEngine.truncateSafely(UnicodeDecorationEngine.toPlainFallback(raw), maxLen)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.studio_style_plain_reset)) }
                                    )
                                }
                                item("case_upper") {
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val plain = UnicodeDecorationEngine.toPlainFallback(raw)
                                                UnicodeDecorationEngine.truncateSafely(plain.uppercase(), maxLen)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.studio_case_upper)) }
                                    )
                                }
                                item("case_lower") {
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val plain = UnicodeDecorationEngine.toPlainFallback(raw)
                                                UnicodeDecorationEngine.truncateSafely(plain.lowercase(), maxLen)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.studio_case_lower)) }
                                    )
                                }
                                item("case_title") {
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val plain = UnicodeDecorationEngine.toPlainFallback(raw)
                                                UnicodeDecorationEngine.truncateSafely(StyleHelper.toTitleCase(plain), maxLen)
                                            }
                                        },
                                        label = { Text(stringResource(R.string.studio_case_title)) }
                                    )
                                }
                                item("case_spaced") {
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val plain = UnicodeDecorationEngine.toPlainFallback(raw)
                                                UnicodeDecorationEngine.truncateSafely(StyleHelper.toSpaced(plain), maxLen)
                                            }
                                        },
                                        label = { Text("S p a c e d") }
                                    )
                                }
                            }
                            // Categorized font filters so the list stays tidy and scannable
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val fontCatLabels = listOf(
                                    R.string.studio_font_cat_all,
                                    R.string.studio_font_cat_classic,
                                    R.string.studio_font_cat_expressive,
                                    R.string.studio_font_cat_special
                                )
                                items(fontCatLabels.size, key = { "fcat_$it" }) { idx ->
                                    FilterChip(
                                        selected = fontCategoryIdx == idx,
                                        onClick = { fontCategoryIdx = idx },
                                        label = { Text(stringResource(fontCatLabels[idx]), maxLines = 1) }
                                    )
                                }
                            }
                            val visibleFonts = remember(fontCategoryIdx) {
                                when (fontCategoryIdx) {
                                    1 -> UnicodeFontStyle.entries.filter { it.category == UnicodeFontCategory.CLASSIC }
                                    2 -> UnicodeFontStyle.entries.filter { it.category == UnicodeFontCategory.EXPRESSIVE }
                                    3 -> UnicodeFontStyle.entries.filter { it.category == UnicodeFontCategory.SPECIAL }
                                    else -> UnicodeFontStyle.entries
                                }
                            }
                            val previewSample = remember(currentTargetValue) { currentTargetValue }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                visibleFonts.forEach { font ->
                                    val chipText = remember(previewSample, font) {
                                        StyleHelper.previewChipLabel(previewSample, font)
                                    }
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val plain = UnicodeDecorationEngine.toPlainFallback(raw)
                                                UnicodeDecorationEngine.truncateSafely(StyleHelper.transform(plain, font), maxLen)
                                            }
                                        },
                                        label = { Text(chipText, maxLines = 1) }
                                    )
                                }
                            }
                        }
                        1 -> {
                            Text(stringResource(R.string.studio_style_frames_label), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(StudioQuickFrames, key = { it.first }) { (label, pair) ->
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val trimmed = raw.trim()
                                                if (trimmed.isEmpty()) "${pair.first}${pair.second}".trim()
                                                else UnicodeDecorationEngine.truncateSafely("${pair.first}$trimmed${pair.second}", maxLen)
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            Text(stringResource(R.string.studio_style_dividers_label), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(StyleHelper.separators, key = { it }) { sep ->
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val next = if (raw.isBlank()) sep else "${raw.trimEnd()} $sep "
                                                UnicodeDecorationEngine.truncateSafely(next, maxLen)
                                            }
                                        },
                                        label = { Text(sep) }
                                    )
                                }
                            }
                            Text(stringResource(R.string.studio_style_symbols_label), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(StudioSymbolPacks.indices.toList(), key = { StudioSymbolPacks[it].key }) { idx ->
                                    val pack = StudioSymbolPacks[idx]
                                    FilterChip(
                                        selected = symbolCategoryIdx == idx,
                                        onClick = { symbolCategoryIdx = idx },
                                        label = { Text(stringResource(pack.labelRes)) }
                                    )
                                }
                            }
                            val activePack = StudioSymbolPacks[symbolCategoryIdx.coerceIn(StudioSymbolPacks.indices)]
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                activePack.items.forEach { sym ->
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val next = if (raw.isBlank()) sym else "${raw.trimEnd()} $sym"
                                                UnicodeDecorationEngine.truncateSafely(next, maxLen)
                                            }
                                        },
                                        label = { Text(sym) }
                                    )
                                }
                            }
                        }
                        2 -> {
                            Text(stringResource(R.string.studio_aura_hint), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = !auraExpressive, onClick = { auraExpressive = false }, label = { Text(stringResource(R.string.deco_level_medium)) })
                                FilterChip(selected = auraExpressive, onClick = { auraExpressive = true }, label = { Text(stringResource(R.string.deco_level_expressive)) })
                                AssistChip(
                                    onClick = { viewModel.updateActivity { UnicodeDecorationEngine.toPlainActivity(it) } },
                                    label = { Text(stringResource(R.string.studio_style_plain_reset)) }
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val level = if (auraExpressive) DecorationLevel.EXPRESSIVE else DecorationLevel.MEDIUM
                                StudioAuraStyles.forEach { aura ->
                                    AssistChip(
                                        onClick = {
                                            viewModel.updateActivity { cur ->
                                                val plain = UnicodeDecorationEngine.toPlainActivity(cur)
                                                UnicodeDecorationEngine.decorateActivity(plain, level, aura)
                                            }
                                        },
                                        label = { Text(aura.displayLabel) }
                                    )
                                }
                            }
                        }
                        else -> {
                            val variableHints = remember {
                                listOf(
                                    "{time}" to "21:45",
                                    "{date}" to "Dec 29",
                                    "{battery}" to "85%",
                                    "{charging}" to "⚡",
                                    "{track}" to "Now Playing",
                                    "{artist}" to "Artist",
                                    "{app}" to "App"
                                )
                            }
                            Text(stringResource(R.string.studio_vars_hint), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                variableHints.forEach { (token, example) ->
                                    AssistChip(
                                        onClick = {
                                            transformTarget { raw, maxLen ->
                                                val next = if (raw.isBlank()) token else "${raw.trimEnd()} $token"
                                                UnicodeDecorationEngine.truncateSafely(next, maxLen)
                                            }
                                        },
                                        label = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(token, fontFamily = FontFamily.Monospace)
                                                Text(
                                                    text = example,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = semantic.mutedText
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // CARD 4 — Timing, Links, Party & Pro (consolidated cleanly into 4 sub-tabs with quick presets)
            item(key = "advanced_rp", contentType = "section") {
                CollapsibleSection(
                    title = stringResource(R.string.section_advanced_rp),
                    icon = Icons.Rounded.Tune,
                    summary = proSummary.ifBlank { null }
                ) {
                    PillSegmentRow(
                        items = listOf(
                            stringResource(R.string.section_timer),
                            stringResource(R.string.studio_tab_buttons),
                            stringResource(R.string.section_party),
                            stringResource(R.string.studio_tab_pro)
                        ),
                        selectedIndex = proSubTab,
                        onSelect = { proSubTab = it }
                    )

                    when (proSubTab) {
                        0 -> {
                            val tzLabel = remember { TimerScheduleHelper.currentTimeZoneLabel() }
                            Text(stringResource(R.string.studio_timer_quick_presets), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item("tm_now") {
                                    AssistChip(
                                        onClick = { viewModel.updateActivity { it.copy(timeMode = TimeMode.COUNT_UP_NOW, startEpoch = null, endEpoch = null) } },
                                        label = { Text(stringResource(R.string.studio_timer_quick_elapsed)) }
                                    )
                                }
                                item("tm_pomo") {
                                    AssistChip(
                                        onClick = { viewModel.updateActivity { it.copy(timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 1500L, startEpoch = null, endEpoch = null) } },
                                        label = { Text("25m") }
                                    )
                                }
                                item("tm_1h") {
                                    AssistChip(
                                        onClick = { viewModel.updateActivity { it.copy(timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 3600L, startEpoch = null, endEpoch = null) } },
                                        label = { Text("1h") }
                                    )
                                }
                                item("tm_loop") {
                                    AssistChip(
                                        onClick = { viewModel.updateActivity { it.copy(timeMode = TimeMode.LOOPING, durationSec = 900L, startEpoch = null, endEpoch = null) } },
                                        label = { Text(stringResource(R.string.studio_timer_quick_loop15)) }
                                    )
                                }
                                item("tm_off") {
                                    AssistChip(
                                        onClick = { viewModel.updateActivity { it.copy(timeMode = TimeMode.NONE, startEpoch = null, endEpoch = null) } },
                                        label = { Text(stringResource(R.string.studio_timer_quick_off)) }
                                    )
                                }
                            }
                            Text(stringResource(R.string.timer_timezone_label, tzLabel), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TimeMode.entries.forEach { m ->
                                    FilterChip(
                                        selected = a.timeMode == m,
                                        onClick = {
                                            viewModel.updateActivity {
                                                val keepStart = m == TimeMode.COUNT_UP_PAST || m == TimeMode.START_AND_END
                                                val keepEnd = m == TimeMode.COUNTDOWN_EXACT || m == TimeMode.START_AND_END
                                                it.copy(
                                                    timeMode = m,
                                                    startEpoch = if (keepStart) it.startEpoch else null,
                                                    endEpoch = if (keepEnd) it.endEpoch else null
                                                )
                                            }
                                        },
                                        label = { Text(stringResource(UiLabelLocalizer.timeModeRes(m))) }
                                    )
                                }
                            }
                            if (a.timeMode == TimeMode.COUNTDOWN_DURATION || a.timeMode == TimeMode.LOOPING || a.timeMode == TimeMode.START_AND_END) {
                                var durationDraft by remember(a.timeMode) { mutableStateOf(((a.durationSec ?: 600L) / 60L).toString()) }
                                LaunchedEffect(a.durationSec) {
                                    val extMin = (a.durationSec ?: 600L) / 60L
                                    if (durationDraft.isNotEmpty() && durationDraft.toLongOrNull() != extMin) {
                                        durationDraft = extMin.toString()
                                    }
                                }
                                OutlinedTextField(
                                    value = durationDraft,
                                    onValueChange = { r ->
                                        val clean = r.filter { c -> c in '0'..'9' }.take(5)
                                        durationDraft = clean
                                        val mins = clean.toLongOrNull()
                                        if (mins != null && mins > 0L) {
                                            viewModel.updateActivity { it.copy(durationSec = mins * 60L) }
                                        }
                                    },
                                    label = { Text(stringResource(R.string.field_duration_min)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (a.timeMode == TimeMode.COUNT_UP_PAST || a.timeMode == TimeMode.START_AND_END) {
                                val startFormatted = a.startEpoch?.let { TimerScheduleHelper.formatDateTime(it) } ?: stringResource(R.string.timer_not_set)
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(R.string.timer_start_datetime), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                        Text(startFormatted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    }
                                    FilledTonalButton(onClick = { pickingForStart = true }, shape = MaterialTheme.shapes.small) {
                                        Text(stringResource(R.string.timer_pick_btn))
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AssistChip(onClick = { viewModel.updateActivity { it.copy(startEpoch = System.currentTimeMillis() / 1000L - 1800L) } }, label = { Text("-30m") })
                                    AssistChip(onClick = { viewModel.updateActivity { it.copy(startEpoch = System.currentTimeMillis() / 1000L - 3600L) } }, label = { Text("-1h") })
                                }
                            }
                            if (a.timeMode == TimeMode.COUNTDOWN_EXACT || a.timeMode == TimeMode.START_AND_END) {
                                val endFormatted = a.endEpoch?.let { TimerScheduleHelper.formatDateTime(it) } ?: stringResource(R.string.timer_not_set)
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(R.string.timer_end_datetime), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                        Text(endFormatted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    }
                                    FilledTonalButton(onClick = { pickingForStart = false }, shape = MaterialTheme.shapes.small) {
                                        Text(stringResource(R.string.timer_pick_btn))
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AssistChip(onClick = { viewModel.updateActivity { it.copy(endEpoch = System.currentTimeMillis() / 1000L + 900L) } }, label = { Text("+15m") })
                                    AssistChip(onClick = { viewModel.updateActivity { it.copy(endEpoch = System.currentTimeMillis() / 1000L + 3600L) } }, label = { Text("+1h") })
                                    AssistChip(onClick = { viewModel.updateActivity { it.copy(endEpoch = System.currentTimeMillis() / 1000L + 14400L) } }, label = { Text("+4h") })
                                }
                            }
                            if (!timerValidation.isValid && timerValidation.error == TimerRangeError.END_BEFORE_OR_EQUAL_START) {
                                Text(stringResource(R.string.timer_err_end_before_start), color = semantic.error, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        1 -> {
                            val b1 = a.buttons.getOrNull(0) ?: ActivityButtonModel()
                            val b2 = a.buttons.getOrNull(1) ?: ActivityButtonModel()
                            fun saveBtns(f: ActivityButtonModel, s: ActivityButtonModel) {
                                val next = when {
                                    s.label.isNotBlank() || s.url.isNotBlank() -> listOf(f, s)
                                    f.label.isNotBlank() || f.url.isNotBlank() -> listOf(f)
                                    else -> emptyList()
                                }
                                viewModel.updateActivity { it.copy(buttons = next) }
                            }
                            fun applyQuickButton(label: String, url: String) {
                                if (b1.label.isBlank() && b1.url.isBlank()) {
                                    saveBtns(ActivityButtonModel(label, url), b2)
                                } else {
                                    saveBtns(b1, ActivityButtonModel(label, url))
                                }
                            }
                            Text(stringResource(R.string.studio_btn_quick_presets), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item("btn_gh") { AssistChip(onClick = { applyQuickButton("GitHub", "https://github.com/") }, label = { Text("GitHub") }) }
                                item("btn_sp") { AssistChip(onClick = { applyQuickButton("Spotify", "https://open.spotify.com/") }, label = { Text("Spotify") }) }
                                item("btn_yt") { AssistChip(onClick = { applyQuickButton("YouTube", "https://youtube.com/") }, label = { Text("YouTube") }) }
                                item("btn_dc") { AssistChip(onClick = { applyQuickButton("Discord", "https://discord.gg/") }, label = { Text("Discord") }) }
                                if (a.buttons.size >= 2) {
                                    item("btn_swap") {
                                        AssistChip(
                                            onClick = { saveBtns(b2, b1) },
                                            leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                            label = { Text(stringResource(R.string.studio_artwork_swap)) }
                                        )
                                    }
                                }
                                if (a.buttons.isNotEmpty()) {
                                    item("btn_clr") {
                                        AssistChip(
                                            onClick = { viewModel.updateActivity { it.copy(buttons = emptyList()) } },
                                            label = { Text(stringResource(R.string.action_reset)) }
                                        )
                                    }
                                }
                            }
                            Text(stringResource(R.string.hint_buttons_other_users), style = MaterialTheme.typography.labelSmall, color = semantic.warning)

                            // Grouped Button 1 card
                            Surface(
                                color = semantic.elevatedSurface,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, semantic.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text(stringResource(R.string.studio_btn_slot_label, 1), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        if (b1.label.isNotBlank() || b1.url.isNotBlank()) {
                                            IconButton(onClick = { saveBtns(b2, ActivityButtonModel()) }, modifier = Modifier.size(26.dp)) {
                                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_delete), tint = semantic.mutedText, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                    CountedField(stringResource(R.string.field_btn1_label), b1.label, DiscordLimits.BUTTON_LABEL_MAX) { v -> saveBtns(b1.copy(label = v), b2) }
                                    CountedField(stringResource(R.string.field_btn1_url), b1.url, DiscordLimits.BUTTON_URL_MAX) { v -> saveBtns(b1.copy(url = v), b2) }
                                }
                            }

                            // Grouped Button 2 card
                            Surface(
                                color = semantic.elevatedSurface,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, semantic.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text(stringResource(R.string.studio_btn_slot_label, 2), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        if (b2.label.isNotBlank() || b2.url.isNotBlank()) {
                                            IconButton(onClick = { saveBtns(b1, ActivityButtonModel()) }, modifier = Modifier.size(26.dp)) {
                                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_delete), tint = semantic.mutedText, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                    CountedField(stringResource(R.string.field_btn2_label), b2.label, DiscordLimits.BUTTON_LABEL_MAX) { v -> saveBtns(b1, b2.copy(label = v)) }
                                    CountedField(stringResource(R.string.field_btn2_url), b2.url, DiscordLimits.BUTTON_URL_MAX) { v -> saveBtns(b1, b2.copy(url = v)) }
                                }
                            }
                        }
                        2 -> {
                            Text(stringResource(R.string.studio_party_quick_presets), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item("pty_duo") { AssistChip(onClick = { viewModel.updateActivity { it.copy(partyCur = 1, partyMax = 2) } }, label = { Text(stringResource(R.string.studio_party_duo)) }) }
                                item("pty_trio") { AssistChip(onClick = { viewModel.updateActivity { it.copy(partyCur = 1, partyMax = 3) } }, label = { Text(stringResource(R.string.studio_party_trio)) }) }
                                item("pty_squad") { AssistChip(onClick = { viewModel.updateActivity { it.copy(partyCur = 1, partyMax = 4) } }, label = { Text(stringResource(R.string.studio_party_squad)) }) }
                                item("pty_5") { AssistChip(onClick = { viewModel.updateActivity { it.copy(partyCur = 1, partyMax = 5) } }, label = { Text(stringResource(R.string.studio_party_5stack)) }) }
                                if (a.partyCur != null || a.partyMax != null || a.partyId.isNotBlank()) {
                                    item("pty_clr") {
                                        AssistChip(
                                            onClick = { viewModel.updateActivity { it.copy(partyId = "", partyCur = null, partyMax = null) } },
                                            label = { Text(stringResource(R.string.action_reset)) }
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(modifier = Modifier.weight(1f)) {
                                    CountedField(stringResource(R.string.field_party_id), a.partyId, 128) { v -> viewModel.updateActivity { it.copy(partyId = v) } }
                                }
                                IconButton(
                                    onClick = {
                                        val suffix = (System.currentTimeMillis() % 1_000_000L).toString().padStart(6, '0')
                                        viewModel.updateActivity { it.copy(partyId = "pf_$suffix") }
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = stringResource(R.string.field_party_id), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = a.partyCur?.toString().orEmpty(),
                                    onValueChange = { r -> viewModel.updateActivity { it.copy(partyCur = r.filter { c -> c in '0'..'9' }.toIntOrNull()) } },
                                    label = { Text(stringResource(R.string.field_party_cur)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    leadingIcon = {
                                        IconButton(
                                            onClick = {
                                                viewModel.updateActivity {
                                                    val nextCur = ((it.partyCur ?: 1) - 1).coerceAtLeast(1)
                                                    it.copy(partyCur = nextCur, partyMax = (it.partyMax ?: nextCur).coerceAtLeast(nextCur))
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) { Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                viewModel.updateActivity {
                                                    val nextCur = ((it.partyCur ?: 0) + 1).coerceAtMost(99)
                                                    it.copy(partyCur = nextCur, partyMax = (it.partyMax ?: nextCur).coerceAtLeast(nextCur))
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = a.partyMax?.toString().orEmpty(),
                                    onValueChange = { r -> viewModel.updateActivity { it.copy(partyMax = r.filter { c -> c in '0'..'9' }.toIntOrNull()) } },
                                    label = { Text(stringResource(R.string.field_party_max)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    leadingIcon = {
                                        IconButton(
                                            onClick = {
                                                viewModel.updateActivity {
                                                    val nextMax = ((it.partyMax ?: 2) - 1).coerceAtLeast(1)
                                                    val nextCur = it.partyCur?.coerceAtMost(nextMax)
                                                    it.copy(partyCur = nextCur, partyMax = nextMax)
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) { Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                viewModel.updateActivity {
                                                    val nextMax = ((it.partyMax ?: 1) + 1).coerceAtMost(99)
                                                    it.copy(partyCur = it.partyCur ?: 1, partyMax = nextMax)
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PartyPrivacy.entries.forEach { p ->
                                    FilterChip(
                                        selected = a.partyPrivacy == p,
                                        onClick = { viewModel.updateActivity { it.copy(partyPrivacy = p) } },
                                        label = { Text(stringResource(UiLabelLocalizer.partyPrivacyRes(p))) }
                                    )
                                }
                            }
                        }
                        else -> {
                            Text(stringResource(R.string.studio_platforms_label), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            val platforms = remember {
                                listOf(
                                    "Desktop" to ActivityModel.PLATFORM_DESKTOP,
                                    "Android" to ActivityModel.PLATFORM_ANDROID,
                                    "iOS" to ActivityModel.PLATFORM_IOS
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                platforms.forEach { (label, bit) ->
                                    val enabled = (a.supportedPlatformsMask and bit) != 0
                                    FilterChip(
                                        selected = enabled,
                                        onClick = {
                                            val toggled = if (enabled) (a.supportedPlatformsMask and bit.inv()) else (a.supportedPlatformsMask or bit)
                                            if (toggled != 0) {
                                                viewModel.updateActivity { it.copy(supportedPlatformsMask = toggled) }
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            CountedField(stringResource(R.string.studio_field_join_secret), a.joinSecret, 128) { v -> viewModel.updateActivity { it.copy(joinSecret = v) } }
                            Text(stringResource(R.string.studio_join_secret_hint), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)

                            val emptyLabel = stringResource(R.string.studio_payload_empty)
                            val dynamicVer = BuiltInArtworkUrlResolver.dynamicVersion
                            val resolvedLarge = remember(a.largeImage, dynamicVer) { DiscordAssetSanitizer.sanitizeForDiscordPayload(a.largeImage).ifBlank { emptyLabel } }
                            val resolvedSmall = remember(a.smallImage, dynamicVer) { DiscordAssetSanitizer.sanitizeForDiscordPayload(a.smallImage).ifBlank { emptyLabel } }
                            var payloadCopied by remember(resolvedLarge, resolvedSmall, a.type, a.statusDisplay) { mutableStateOf(false) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.studio_payload_preview_label), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                TextButton(
                                    onClick = {
                                        val summary = "type=${a.type.name}\ndisplay=${a.statusDisplay.name}\nname=${a.name}\ndetails=${a.details}\nstate=${a.state}\nlarge_image=$resolvedLarge\nsmall_image=$resolvedSmall"
                                        clipboard.setText(AnnotatedString(summary))
                                        payloadCopied = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text(stringResource(if (payloadCopied) R.string.oauth_copied_btn else R.string.lib_copy), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Surface(
                                color = semantic.elevatedSurface,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, semantic.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("type=${a.type.name} · display=${a.statusDisplay.name}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = semantic.mutedText)
                                    Text("large=$resolvedLarge", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("small=$resolvedSmall", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Sticky Primary CTA
        val btnText = when {
            state.isBusy -> stringResource(R.string.action_applying)
            keeper.status == KeeperPublishStatus.ERROR -> stringResource(R.string.action_retry)
            keeper.status == KeeperPublishStatus.LIVE && state.hasUnpublishedEdits -> stringResource(R.string.action_update_live)
            keeper.status == KeeperPublishStatus.LIVE -> stringResource(R.string.action_resend_live)
            else -> stringResource(R.string.action_apply)
        }
        PresencePrimaryButton(
            text = btnText,
            onClick = viewModel::applyPresence,
            enabled = state.validation.isValid && timerValidation.isValid,
            loading = state.isBusy,
            isDestructive = keeper.status == KeeperPublishStatus.ERROR,
            leadingIcon = when {
                keeper.status == KeeperPublishStatus.ERROR -> Icons.Rounded.Refresh
                keeper.status == KeeperPublishStatus.LIVE -> Icons.Rounded.Sync
                else -> Icons.Rounded.PlayArrow
            },
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
        )
    }

    val isPickingStart = pickingForStart
    if (isPickingStart != null && pendingDateMillis == null) {
        val initialSec = if (isPickingStart) (a.startEpoch ?: (System.currentTimeMillis() / 1000L)) else (a.endEpoch ?: (System.currentTimeMillis() / 1000L + 3600L))
        val initialUtcMillis = remember(initialSec) { TimerScheduleHelper.toUtcDatePickerMillis(initialSec) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { pickingForStart = null },
            confirmButton = {
                TextButton(onClick = { pendingDateMillis = datePickerState.selectedDateMillis ?: initialUtcMillis }) {
                    Text(stringResource(R.string.timer_next_time))
                }
            },
            dismissButton = { TextButton(onClick = { pickingForStart = null }) { Text(stringResource(R.string.action_cancel)) } }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val pickedDate = pendingDateMillis
    if (isPickingStart != null && pickedDate != null) {
        val initialSec = if (isPickingStart) (a.startEpoch ?: (System.currentTimeMillis() / 1000L)) else (a.endEpoch ?: (System.currentTimeMillis() / 1000L + 3600L))
        val (initH, initM) = remember(initialSec) { TimerScheduleHelper.extractHourMinute(initialSec) }
        val timePickerState = rememberTimePickerState(initialHour = initH, initialMinute = initM, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pendingDateMillis = null; pickingForStart = null },
            title = { Text(stringResource(if (isPickingStart) R.string.timer_start_datetime else R.string.timer_end_datetime)) },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = timePickerState) } },
            confirmButton = {
                TextButton(onClick = {
                    val epoch = TimerScheduleHelper.combineDateAndTime(pickedDate, timePickerState.hour, timePickerState.minute)
                    viewModel.updateActivity { if (isPickingStart) it.copy(startEpoch = epoch) else it.copy(endEpoch = epoch) }
                    pendingDateMillis = null
                    pickingForStart = null
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { pendingDateMillis = null; pickingForStart = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (state.showMissingAppIdDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissMissingAppIdDialog,
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = semantic.warning) },
            title = { Text(stringResource(R.string.missing_appid_title)) },
            text = { Text(stringResource(R.string.missing_appid_body)) },
            confirmButton = {
                PresencePrimaryButton(
                    text = stringResource(R.string.action_go_to_settings),
                    onClick = { viewModel.dismissMissingAppIdDialog(); onNavigateToSettings() },
                    compact = true
                )
            },
            dismissButton = { TextButton(onClick = viewModel::dismissMissingAppIdDialog) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showSaveDialog) {
        val defaultName = stringResource(R.string.studio_default_preset_name)
        val hasActivePreset = state.activePresetId != null
        val initialTitle = state.activePresetTitle.orEmpty().ifBlank { a.name }.ifBlank { defaultName }
        var title by rememberSaveable(showSaveDialog, state.activePresetId) { mutableStateOf(initialTitle) }
        var folder by rememberSaveable { mutableStateOf("General") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.save_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.save_dialog_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text(stringResource(R.string.save_dialog_folder_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (hasActivePreset) {
                        TextButton(onClick = { viewModel.saveAsPreset(title, folder); showSaveDialog = false }) {
                            Text(stringResource(R.string.studio_save_as_new))
                        }
                        TextButton(onClick = { viewModel.updateActivePreset(title, folder); showSaveDialog = false }) {
                            Text(stringResource(R.string.studio_save_update_existing), fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        TextButton(onClick = { viewModel.saveAsPreset(title, folder); showSaveDialog = false }) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_dialog_title)) },
            text = { Text(stringResource(R.string.reset_dialog_body)) },
            confirmButton = { TextButton(onClick = { viewModel.resetActivity(); showResetDialog = false }) { Text(stringResource(R.string.action_reset), color = semantic.error) } },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showConnectDiscordDialog) {
        var copiedRedirect by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showConnectDiscordDialog = false },
            icon = {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = stringResource(R.string.oauth_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.oauth_dialog_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )

                    // Trust & App ID readiness strip
                    Surface(
                        color = semantic.success.copy(alpha = 0.10f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = semantic.success, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.oauth_dialog_security_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Step 1: Copy Redirect URI
                    ConnectGuideStepCard(stepNumber = 1, accent = MaterialTheme.colorScheme.primary) {
                        Text(
                            text = stringResource(R.string.oauth_dialog_step_redirect),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, if (copiedRedirect) semantic.success else semantic.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = DiscordOAuthProtocol.REDIRECT_URI,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(DiscordOAuthProtocol.REDIRECT_URI))
                                        copiedRedirect = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        imageVector = if (copiedRedirect) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = if (copiedRedirect) semantic.success else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(if (copiedRedirect) R.string.oauth_copied_btn else R.string.lib_copy),
                                        color = if (copiedRedirect) semantic.success else MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Step 2: Open Developer Portal + Enable Public Client
                    ConnectGuideStepCard(stepNumber = 2, accent = semantic.warning) {
                        Text(
                            text = stringResource(R.string.oauth_dialog_step_public),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        PresenceOutlinedButton(
                            text = stringResource(R.string.oauth_open_portal_btn),
                            leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = {
                                val portalUrl = DiscordOAuthProtocol.buildPortalOAuth2Url(state.userPrefs.appId)
                                phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUrl(context, portalUrl)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Step 3: Authorize & Social SDK note
                    ConnectGuideStepCard(stepNumber = 3, accent = semantic.success) {
                        Text(
                            text = stringResource(R.string.oauth_dialog_step_sdk),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                showConnectDiscordDialog = false
                                val authUri = viewModel.beginDiscordOAuth(includePresenceScope = false)
                                phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUri(context, authUri)
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(stringResource(R.string.oauth_profile_only_btn), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                PresencePrimaryButton(
                    text = stringResource(R.string.oauth_sign_in_btn),
                    leadingIcon = Icons.AutoMirrored.Rounded.Login,
                    compact = true,
                    onClick = {
                        showConnectDiscordDialog = false
                        val authUri = viewModel.beginDiscordOAuth(includePresenceScope = true)
                        phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUri(context, authUri)
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showConnectDiscordDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun ConnectGuideStepCard(
    stepNumber: Int,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    val semantic = LocalPresenceColors.current
    Surface(
        color = semantic.elevatedSurface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, semantic.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .background(accent.copy(alpha = 0.16f), CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
            ) {
                Text(
                    text = stepNumber.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )
        }
    }
}

@Composable
private fun CollapsibleSection(
    title: String,
    icon: ImageVector? = null,
    summary: String? = null,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val semantic = LocalPresenceColors.current
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    ThemedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!expanded && !summary.isNullOrBlank()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = title,
                    tint = semantic.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        MotionAwareAnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp), content = content)
        }
    }
}

@Composable
private fun CountedField(label: String, value: String, maxLen: Int, onValueChange: (String) -> Unit) {
    val semantic = LocalPresenceColors.current
    val showCounter = value.isNotEmpty() || value.length > maxLen
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = if (showCounter) {
            { Text("${value.length} / $maxLen", color = if (value.length > maxLen) semantic.error else semantic.mutedText) }
        } else null,
        isError = value.length > maxLen,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ClearableCountedField(label: String, value: String, maxLen: Int, onValueChange: (String) -> Unit) {
    val semantic = LocalPresenceColors.current
    val showCounter = value.isNotEmpty() || value.length > maxLen
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) { Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.action_delete)) }
            }
        },
        supportingText = if (showCounter) {
            { Text("${value.length} / $maxLen", color = if (value.length > maxLen) semantic.error else semantic.mutedText) }
        } else null,
        isError = value.length > maxLen,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
