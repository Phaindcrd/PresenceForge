package phaindcrd.presenceforge.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.domain.AppIdValidator
import phaindcrd.presenceforge.domain.ProjectLinks
import phaindcrd.presenceforge.domain.RestoreConflictStrategy
import phaindcrd.presenceforge.domain.UpdateCheckState
import phaindcrd.presenceforge.domain.UpdateChecker
import phaindcrd.presenceforge.domain.UpdateVersionTone
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.*
import phaindcrd.presenceforge.ui.util.DisplayRefreshHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val DISCORD_DEV_PORTAL_URL = "https://discord.com/developers/applications"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val prefsLoaded by viewModel.prefsLoaded.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val backupBanner by viewModel.backupBanner.collectAsStateWithLifecycle()
    val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestore.collectAsStateWithLifecycle()
    val diagCheckRunning by viewModel.diagCheckRunning.collectAsStateWithLifecycle()
    val localConfigCheck by viewModel.localConfigCheck.collectAsStateWithLifecycle()
    val artworkCheck by viewModel.artworkCheck.collectAsStateWithLifecycle()
    val automationDecision by viewModel.automationDecision.collectAsStateWithLifecycle()

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }
    val importDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.inspectBackupUri(uri)
    }

    val activity = context as? Activity
    val deviceRates = remember(activity) { activity?.let { DisplayRefreshHelper.getSupportedRefreshRates(it) } ?: listOf(60) }
    val maxDeviceRate = deviceRates.maxOrNull() ?: 60
    val cust = prefs.customization

    var appIdInput by rememberSaveable { mutableStateOf("") }
    var appIdInitialized by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(prefsLoaded, prefs.appId) {
        if (prefsLoaded && (!appIdInitialized || saveState == AppIdSaveState.SAVED || saveState == AppIdSaveState.IDLE)) {
            appIdInitialized = true
            appIdInput = if (prefs.appId > 0L) prefs.appId.toString() else ""
        }
    }
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var colorExpanded by rememberSaveable { mutableStateOf(false) }
    var fontExpanded by rememberSaveable { mutableStateOf(false) }
    var customizationExpanded by rememberSaveable { mutableStateOf(true) }
    var showRestore by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var showResetCust by rememberSaveable { mutableStateOf(false) }
    val updateEggController = remember { UpdateEasterEggController(easterEggThreshold = 4, resetTimeoutMs = 15_000L) }
    var updateEggStage by rememberSaveable { mutableIntStateOf(0) }
    var showUpdateEasterEgg by rememberSaveable { mutableStateOf(false) }

    var draftUiScale by remember(cust.clampedUiScalePct) { mutableFloatStateOf(cust.clampedUiScalePct.toFloat()) }
    var draftCorner by remember(cust.clampedCornerDp) { mutableFloatStateOf(cust.clampedCornerDp.toFloat()) }

    val selectedThemeMode = ThemeMode.fromKey(prefs.themeModeKey)
    val selectedColorTheme = AppColorTheme.fromKey(prefs.colorThemeKey)
    val selectedFont = AppFontFamily.fromKey(prefs.fontFamilyKey)

    LazyColumn(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        item(key = "settings_header") {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText) }
        }

        // 1. Discord Application ID
        item(key = "settings_appid") {
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_sdk_section), fontWeight = FontWeight.SemiBold)
                    SaveStateBadge(saveState = saveState)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = appIdInput,
                    onValueChange = { raw -> val clean = AppIdValidator.sanitize(raw); appIdInput = clean; viewModel.onAppIdEdited(clean) },
                    label = { Text(stringResource(R.string.settings_app_id)) },
                    placeholder = { Text("1234567890123456789") },
                    trailingIcon = {
                        IconButton(onClick = {
                            val clean = AppIdValidator.sanitize(clipboard.getText()?.text.orEmpty())
                            if (clean.isNotEmpty()) { appIdInput = clean; viewModel.onAppIdEdited(clean) }
                        }) { Icon(Icons.Rounded.ContentPaste, contentDescription = stringResource(R.string.action_paste)) }
                    },
                    isError = saveState == AppIdSaveState.ERROR,
                    supportingText = if (saveState == AppIdSaveState.ERROR) { { Text(stringResource(R.string.settings_app_id_invalid), color = semantic.error) } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PresencePrimaryButton(
                        text = stringResource(R.string.settings_save_app_id),
                        onClick = { viewModel.saveAppId(appIdInput) },
                        compact = true,
                        modifier = Modifier.weight(1f)
                    )
                    PresenceOutlinedButton(
                        text = stringResource(R.string.settings_open_portal),
                        onClick = { phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUrl(context, DISCORD_DEV_PORTAL_URL) }
                    )
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { showGuide = !showGuide }, contentPadding = PaddingValues(0.dp)) {
                    Icon(if (showGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_appid_guide_toggle))
                }
                MotionAwareAnimatedVisibility(visible = showGuide) {
                    val guideRaw = stringResource(R.string.settings_appid_guide_steps)
                    val portalAnchor = "Discord Developer Portal"
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val guideAnnotated = remember(guideRaw, primaryColor) {
                        buildAnnotatedString {
                            val idx = guideRaw.indexOf(portalAnchor)
                            if (idx >= 0) {
                                append(guideRaw.substring(0, idx))
                                pushLink(
                                    LinkAnnotation.Clickable(
                                        tag = "discord_portal",
                                        styles = TextLinkStyles(
                                            style = SpanStyle(
                                                color = primaryColor,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = TextDecoration.Underline
                                            )
                                        ),
                                        linkInteractionListener = {
                                            phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUrl(context, DISCORD_DEV_PORTAL_URL)
                                        }
                                    )
                                )
                                append(portalAnchor)
                                pop()
                                append(guideRaw.substring(idx + portalAnchor.length))
                            } else {
                                append(guideRaw)
                            }
                        }
                    }
                    Text(
                        text = guideAnnotated,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.settings_use_real_sdk, if (DiscordSdkAndroidBridge.isSdkBundled) stringResource(R.string.health_yes) else stringResource(R.string.health_no)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = prefs.useRealSdk, onCheckedChange = viewModel::setUseRealSdk)
                }
            }
        }

        // 2. Appearance: Theme Mode, Color Theme, Font, Languages, Refresh Rate
        item(key = "settings_appearance") {
            ThemedCard {
                Text(stringResource(R.string.settings_appearance_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))

                Text(stringResource(R.string.settings_theme_label), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                Spacer(Modifier.height(6.dp))
                val themeModes = listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT)
                PillSegmentRow(
                    items = listOf(stringResource(R.string.settings_theme_system), stringResource(R.string.settings_theme_dark), stringResource(R.string.settings_theme_light)),
                    selectedIndex = themeModes.indexOf(selectedThemeMode).coerceAtLeast(0),
                    onSelect = { viewModel.setThemeMode(themeModes[it]) }
                )

                Spacer(Modifier.height(10.dp))
                val curPal = selectedColorTheme.palette(semantic.isDark)
                Surface(
                    color = semantic.elevatedSurface,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, if (colorExpanded) MaterialTheme.colorScheme.primary else semantic.border),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { colorExpanded = !colorExpanded }
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(14.dp).clip(CircleShape).background(curPal.background).border(1.dp, curPal.border, CircleShape))
                                Box(Modifier.size(14.dp).clip(CircleShape).background(curPal.primary))
                                Box(Modifier.size(10.dp).clip(CircleShape).background(selectedColorTheme.swatchSecondary))
                            }
                            Column {
                                Text(stringResource(R.string.settings_color_theme_label), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                Text(stringResource(selectedColorTheme.nameRes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Icon(if (colorExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = stringResource(R.string.settings_color_theme_label), tint = semantic.mutedText)
                    }
                }
                MotionAwareAnimatedVisibility(visible = colorExpanded) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 2,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        AppColorTheme.entries.forEach { theme ->
                            val pal = theme.palette(semantic.isDark)
                            val isSelected = theme == selectedColorTheme
                            val tileShape = MaterialTheme.shapes.small
                            Surface(
                                color = pal.cardSurface,
                                shape = tileShape,
                                border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, if (isSelected) pal.primary else pal.border),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp).semantics { selected = isSelected }.clippedClickable(shape = tileShape, role = Role.RadioButton) {
                                    viewModel.setColorTheme(theme)
                                    colorExpanded = false
                                }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(Modifier.size(12.dp).clip(CircleShape).background(pal.background).border(1.dp, pal.border, CircleShape))
                                        Box(Modifier.size(12.dp).clip(CircleShape).background(pal.primary))
                                    }
                                    Text(stringResource(theme.nameRes), color = pal.onSurface, style = MaterialTheme.typography.labelMedium, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                val currentFontFamily = remember(selectedFont) { selectedFont.toComposeFontFamily() }
                Surface(
                    color = semantic.elevatedSurface,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, if (fontExpanded) MaterialTheme.colorScheme.primary else semantic.border),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { fontExpanded = !fontExpanded }
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_font_label), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(stringResource(selectedFont.nameRes), fontFamily = currentFontFamily, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(if (fontExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = stringResource(R.string.settings_font_label), tint = semantic.mutedText)
                    }
                }
                MotionAwareAnimatedVisibility(visible = fontExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                        AppFontFamily.entries.forEach { font ->
                            val isSelected = font == selectedFont
                            val rowShape = MaterialTheme.shapes.small
                            val composeFamily = remember(font) { font.toComposeFontFamily() }
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else semantic.cardSurface,
                                shape = rowShape,
                                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else semantic.border),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { selected = isSelected }.clippedClickable(shape = rowShape, role = Role.RadioButton) {
                                    viewModel.setFontFamily(font)
                                    fontExpanded = false
                                }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(font.nameRes), fontFamily = composeFamily, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(stringResource(font.sampleRes), fontFamily = composeFamily, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (isSelected) Icon(Icons.Rounded.CheckCircle, contentDescription = stringResource(R.string.state_saved), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                val languages = remember {
                    listOf(
                        "en" to "English",
                        "fr" to "Français",
                        "es" to "Español",
                        "it" to "Italiano",
                        "pt" to "Português",
                        "ru" to "Русский",
                        "hi" to "हिन्दी",
                        "lo" to "ລາວ",
                        "km" to "ខ្មែរ",
                        "vi" to "Tiếng Việt",
                        "ja" to "日本語",
                        "ko" to "한국어",
                        "zh-CN" to "简体中文"
                    )
                }
                val selectedLangLabel = languages.firstOrNull { it.first == prefs.languageTag }?.second ?: "English"
                CompactSettingDropdown(stringResource(R.string.settings_language_label), selectedLangLabel, languages) { (tag, _) -> viewModel.setLanguage(tag) }

                Spacer(Modifier.height(8.dp))
                val autoLabel = stringResource(R.string.settings_refresh_auto, maxDeviceRate.toString())
                val rateOptions = DisplayRefreshHelper.selectableRates.map { hz -> hz to (if (hz == 0) autoLabel else stringResource(R.string.settings_refresh_hz, hz)) }
                val selectedRateLabel = rateOptions.firstOrNull { it.first == prefs.refreshRateHz }?.second ?: autoLabel
                CompactSettingDropdown(
                    label = stringResource(R.string.settings_refresh_rate_label),
                    selectedLabel = selectedRateLabel,
                    supportingText = stringResource(R.string.settings_refresh_helper_effective, deviceRates.joinToString("/"), DisplayRefreshHelper.resolveEffectiveRefreshRate(deviceRates, prefs.refreshRateHz)),
                    options = rateOptions,
                    onSelect = { (hz, _) -> viewModel.setRefreshRateHz(hz) }
                )
            }
        }

        // 3. Global UI Scale (0..200%, default 100%) & Global Corner Radius (0..28dp, default 14dp)
        item(key = "settings_customization") {
            ThemedCard {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { customizationExpanded = !customizationExpanded }.padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.cust_section_title), fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showResetCust = true }) { Text(stringResource(R.string.action_reset)) }
                        Icon(if (customizationExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = stringResource(R.string.cust_section_title), tint = semantic.mutedText)
                    }
                }
                MotionAwareAnimatedVisibility(visible = customizationExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        val scalePct = draftUiScale.roundToInt()
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(stringResource(R.string.cust_scale_label, scalePct), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            if (scalePct != CustomizationPrefs.DEFAULT_UI_SCALE_PCT) {
                                TextButton(onClick = {
                                    draftUiScale = CustomizationPrefs.DEFAULT_UI_SCALE_PCT.toFloat()
                                    viewModel.setGlobalUiScalePct(CustomizationPrefs.DEFAULT_UI_SCALE_PCT)
                                }) { Text("${CustomizationPrefs.DEFAULT_UI_SCALE_PCT}%") }
                            }
                        }
                        PresenceSlider(
                            value = draftUiScale,
                            onValueChange = { draftUiScale = it },
                            onValueChangeFinished = { viewModel.setGlobalUiScalePct(draftUiScale.roundToInt()) },
                            valueRange = CustomizationPrefs.MIN_UI_SCALE_PCT.toFloat()..CustomizationPrefs.MAX_UI_SCALE_PCT.toFloat(),
                            stepSize = 5f
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(85, 100, 115, 130).forEach { presetPct ->
                                FilterChip(
                                    selected = scalePct == presetPct,
                                    onClick = {
                                        draftUiScale = presetPct.toFloat()
                                        viewModel.setGlobalUiScalePct(presetPct)
                                    },
                                    label = { Text("$presetPct%") }
                                )
                            }
                        }
                        Text(
                            text = if (scalePct == 0) stringResource(R.string.cust_scale_zero_hint) else stringResource(R.string.cust_scale_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (scalePct == 0) semantic.warning else semantic.mutedText
                        )

                        Spacer(Modifier.height(6.dp))
                        val cornerDp = draftCorner.roundToInt()
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(stringResource(R.string.cust_corner_label, cornerDp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            if (cornerDp != CustomizationPrefs.DEFAULT_CORNER_DP) {
                                TextButton(onClick = {
                                    draftCorner = CustomizationPrefs.DEFAULT_CORNER_DP.toFloat()
                                    viewModel.setGlobalCornerRadiusDp(CustomizationPrefs.DEFAULT_CORNER_DP)
                                }) { Text("${CustomizationPrefs.DEFAULT_CORNER_DP}dp") }
                            }
                        }
                        PresenceSlider(
                            value = draftCorner,
                            onValueChange = { draftCorner = it },
                            onValueChangeFinished = { viewModel.setGlobalCornerRadiusDp(draftCorner.roundToInt()) },
                            valueRange = CustomizationPrefs.MIN_CORNER_DP.toFloat()..CustomizationPrefs.MAX_CORNER_DP.toFloat(),
                            stepSize = 1f
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(6, 14, 22).forEach { presetDp ->
                                FilterChip(
                                    selected = cornerDp == presetDp,
                                    onClick = {
                                        draftCorner = presetDp.toFloat()
                                        viewModel.setGlobalCornerRadiusDp(presetDp)
                                    },
                                    label = { Text("${presetDp}dp") }
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.cust_corner_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText
                        )
                    }
                }
            }
        }

        // 4. Check for Updates (GitHub Releases - no auto-install)
        item(key = "settings_updates") {
            val versionTone = UpdateChecker.resolveVersionTone(updateState)
            val availableRelease = (updateState as? UpdateCheckState.UpdateAvailable)?.release
            val hasUpdate = availableRelease != null
            val versionTag = "v${BuildConfig.VERSION_NAME}"
            val pillLabel = if (availableRelease != null) {
                "$versionTag → v${availableRelease.version}"
            } else {
                versionTag
            }
            val pillBg = when (versionTone) {
                UpdateVersionTone.OUTDATED -> semantic.warning.copy(alpha = 0.16f)
                UpdateVersionTone.LATEST, UpdateVersionTone.NEUTRAL -> semantic.elevatedSurface
            }
            val pillBorder = when (versionTone) {
                UpdateVersionTone.OUTDATED -> semantic.warning.copy(alpha = 0.55f)
                UpdateVersionTone.LATEST, UpdateVersionTone.NEUTRAL -> semantic.border
            }
            val pillTextColor = when (versionTone) {
                UpdateVersionTone.OUTDATED -> semantic.warning
                UpdateVersionTone.LATEST, UpdateVersionTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val dotColor = when (versionTone) {
                UpdateVersionTone.OUTDATED -> semantic.warning
                UpdateVersionTone.LATEST -> semantic.success
                UpdateVersionTone.NEUTRAL -> null
            }

            ThemedCard(
                borderColor = if (hasUpdate) semantic.warning.copy(alpha = 0.65f) else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.update_section_title),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = pillBg,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, pillBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (dotColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (hasUpdate) 7.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                    Text(
                                        text = pillLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (hasUpdate) FontWeight.Bold else FontWeight.Medium,
                                        color = pillTextColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        when (val us = updateState) {
                            UpdateCheckState.Idle -> Text(
                                text = stringResource(R.string.update_status_idle),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            UpdateCheckState.Checking -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp
                                )
                                Text(
                                    text = stringResource(R.string.update_checking),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            is UpdateCheckState.UpToDate -> Text(
                                text = stringResource(R.string.update_status_latest),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            is UpdateCheckState.NoReleases -> Text(
                                text = stringResource(R.string.update_status_no_releases),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            is UpdateCheckState.Failed -> Text(
                                text = stringResource(R.string.update_failed, us.reason),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            is UpdateCheckState.UpdateAvailable -> Text(
                                text = stringResource(R.string.update_available_title, us.release.version),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.warning,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (updateState is UpdateCheckState.UpdateAvailable) {
                                updateEggStage = 0
                                viewModel.checkForUpdates()
                            } else {
                                when (val outcome = updateEggController.onCheckUpdatesClicked()) {
                                    UpdateButtonOutcome.RunNormalUpdateCheck -> {
                                        updateEggStage = 0
                                        viewModel.checkForUpdates()
                                    }
                                    is UpdateButtonOutcome.ShowEasterEggStage -> {
                                        updateEggStage = outcome.stage
                                    }
                                    UpdateButtonOutcome.OpenEasterEggDialog -> {
                                        updateEggStage = 4
                                        showUpdateEasterEgg = true
                                    }
                                }
                            }
                        },
                        enabled = updateState !is UpdateCheckState.Checking,
                        border = if (hasUpdate) BorderStroke(1.dp, semantic.warning.copy(alpha = 0.65f)) else null,
                        colors = if (hasUpdate) {
                            ButtonDefaults.outlinedButtonColors(contentColor = semantic.warning)
                        } else {
                            ButtonDefaults.outlinedButtonColors()
                        },
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(if (updateState is UpdateCheckState.Checking) R.string.update_checking else R.string.update_check_btn),
                            maxLines = 1
                        )
                    }
                }

                if (updateEggStage in 1..4) {
                    val stageRes = when (updateEggStage) {
                        1 -> R.string.update_egg_stage_1
                        2 -> R.string.update_egg_stage_2
                        3 -> R.string.update_egg_stage_3
                        else -> R.string.update_egg_stage_4
                    }
                    Text(
                        text = stringResource(stageRes),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (availableRelease != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = semantic.warning.copy(alpha = 0.10f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (availableRelease.publishedDate.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.update_published_date, availableRelease.publishedDate),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText
                                )
                            }
                            if (availableRelease.releaseNotes.isNotBlank()) {
                                Text(
                                    text = availableRelease.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = {
                                    phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUrl(
                                        context,
                                        availableRelease.releaseUrl
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.warning,
                                    contentColor = Color(0xFF1A1200)
                                ),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdateAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.update_view_release),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Data & Privacy
        item(key = "settings_data") {
            ThemedCard {
                Text(stringResource(R.string.settings_data_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.backup_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.mutedText
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                            exportDocLauncher.launch("presenceforge-backup-$dateStamp.json")
                        },
                        enabled = !isBackupBusy,
                        shape = MaterialTheme.shapes.small
                    ) { Text(stringResource(R.string.backup_export_file), maxLines = 1) }
                    FilledTonalButton(
                        onClick = { importDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        enabled = !isBackupBusy,
                        shape = MaterialTheme.shapes.small
                    ) { Text(stringResource(R.string.backup_import_file), maxLines = 1) }
                    OutlinedButton(
                        onClick = viewModel::exportFullBackup,
                        enabled = !isBackupBusy,
                        shape = MaterialTheme.shapes.small
                    ) { Text(stringResource(R.string.backup_share_json), maxLines = 1) }
                    OutlinedButton(
                        onClick = { showRestore = true },
                        enabled = !isBackupBusy,
                        shape = MaterialTheme.shapes.small
                    ) { Text(stringResource(R.string.backup_paste_json), maxLines = 1) }
                }
                if (isBackupBusy) {
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.diag_running), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    }
                }
                backupBanner?.let { banner ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = banner.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (banner.isError) semantic.error else semantic.success
                    )
                }
                TextButton(onClick = { showPrivacy = true }) { Text(stringResource(R.string.settings_privacy_btn)) }
            }
        }

        item(key = "settings_health") {
            HealthCheckSection(
                appId = prefs.appId,
                restoreOnBoot = prefs.restoreOnBoot,
                onToggleRestoreOnBoot = viewModel::setRestoreOnBoot,
                useRealSdk = prefs.useRealSdk,
                diagCheckRunning = diagCheckRunning,
                localConfigCheck = localConfigCheck,
                artworkCheck = artworkCheck,
                automationSummary = automationDecision.summary,
                onRunDiagnostics = viewModel::runOnDemandDiagnostics,
                onRetrySync = viewModel::retryPresenceSync
            )
        }
        item(key = "settings_about") { AboutSection() }
    }

    if (showRestore) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestore = false },
            title = { Text(stringResource(R.string.settings_restore_title)) },
            text = { OutlinedTextField(value = input, onValueChange = { input = it }, minLines = 4, maxLines = 8, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.inspectBackupJson(input)
                        showRestore = false
                    },
                    enabled = input.isNotBlank()
                ) { Text(stringResource(R.string.settings_restore_json)) }
            },
            dismissButton = { TextButton(onClick = { showRestore = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    pendingRestore?.let { validated ->
        val summary = validated.summary
        var strategy by remember(validated) { mutableStateOf(RestoreConflictStrategy.MERGE) }
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingRestore,
            title = { Text(stringResource(R.string.backup_preview_title)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Schema v${summary.schemaVersion}${summary.sourceAppVersion?.let { " · App v$it" }.orEmpty()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• Presets: ${summary.presetCount}\n• Rules: ${summary.ruleCount}\n• Quests: ${summary.questCount}\n• Orbs ledger: ${summary.orbsCount}\n• Wishlist: ${summary.wishlistCount}" +
                            if (summary.includesSafeSettings) "\n• UI settings: Included" else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                    summary.notes.forEach { note ->
                        Text("• $note", style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.RadioButton) { strategy = RestoreConflictStrategy.MERGE }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        RadioButton(selected = strategy == RestoreConflictStrategy.MERGE, onClick = { strategy = RestoreConflictStrategy.MERGE })
                        Column(Modifier.weight(1f).padding(top = 6.dp)) {
                            Text(stringResource(R.string.backup_strategy_merge), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.backup_strategy_merge_desc), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.RadioButton) { strategy = RestoreConflictStrategy.REPLACE }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        RadioButton(selected = strategy == RestoreConflictStrategy.REPLACE, onClick = { strategy = RestoreConflictStrategy.REPLACE })
                        Column(Modifier.weight(1f).padding(top = 6.dp)) {
                            Text(
                                stringResource(R.string.backup_strategy_replace),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (strategy == RestoreConflictStrategy.REPLACE) semantic.error else MaterialTheme.colorScheme.onSurface
                            )
                            Text(stringResource(R.string.backup_strategy_replace_desc), style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmRestore(strategy) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (strategy == RestoreConflictStrategy.REPLACE) semantic.error else MaterialTheme.colorScheme.primary
                    )
                ) { Text(stringResource(R.string.backup_confirm_restore)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingRestore) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(stringResource(R.string.settings_privacy_title)) },
            text = { Text(stringResource(R.string.settings_privacy_body)) },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text(stringResource(R.string.action_ok)) } },
            dismissButton = {
                TextButton(onClick = {
                    showPrivacy = false
                    phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUrl(context, ProjectLinks.PRIVACY_POLICY)
                }) { Text(stringResource(R.string.about_link_privacy)) }
            }
        )
    }
    if (showResetCust) {
        AlertDialog(
            onDismissRequest = { showResetCust = false },
            title = { Text(stringResource(R.string.cust_reset_title)) },
            text = { Text(stringResource(R.string.cust_reset_body)) },
            confirmButton = { TextButton(onClick = { viewModel.resetCustomization(); showResetCust = false }) { Text(stringResource(R.string.action_reset)) } },
            dismissButton = { TextButton(onClick = { showResetCust = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showUpdateEasterEgg) {
        UpdateEasterEggDialog(onDismiss = {
            updateEggController.reset()
            updateEggStage = 0
            showUpdateEasterEgg = false
        })
    }
}

@Composable
private fun SaveStateBadge(saveState: AppIdSaveState) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    AnimatedContent(
        targetState = saveState,
        transitionSpec = {
            if (reduced) EnterTransition.None togetherWith ExitTransition.None
            else fadeIn(tween(150)) togetherWith fadeOut(tween(120))
        },
        label = "saveStateBadge"
    ) { st ->
        when (st) {
            AppIdSaveState.SAVED -> PresenceStatusBadge(label = stringResource(R.string.state_saved), color = semantic.success, showDot = true)
            AppIdSaveState.UNSAVED -> PresenceStatusBadge(label = stringResource(R.string.state_unsaved), color = semantic.warning)
            AppIdSaveState.ERROR -> PresenceStatusBadge(label = stringResource(R.string.state_save_error), color = semantic.error)
            AppIdSaveState.LOADING, AppIdSaveState.IDLE -> Spacer(Modifier.size(1.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> CompactSettingDropdown(
    label: String, selectedLabel: String, options: List<Pair<T, String>>,
    supportingText: String? = null, onSelect: (Pair<T, String>) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedLabel, onValueChange = {}, readOnly = true,
            label = { Text(label) }, supportingText = supportingText?.let { txt -> { Text(txt) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 260.dp)) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option.second, fontWeight = if (option.second == selectedLabel) FontWeight.Bold else FontWeight.Normal) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}
