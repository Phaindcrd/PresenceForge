package phaindcrd.presenceforge.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.data.prefs.PreviewDensity
import phaindcrd.presenceforge.domain.AppIdValidator
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.*
import phaindcrd.presenceforge.ui.util.DisplayRefreshHelper

private const val DISCORD_DEV_PORTAL_URL = "https://discord.com/developers/applications"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenAutomations: () -> Unit = {},
    onOpenQuests: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val activity = context as? Activity
    val deviceRates = remember(activity) { activity?.let { DisplayRefreshHelper.getSupportedRefreshRates(it) } ?: listOf(60) }
    val maxDeviceRate = deviceRates.maxOrNull() ?: 60
    val isVi = prefs.languageTag.startsWith("vi")
    val cust = prefs.customization

    var appIdInput by remember(prefs.appId) { mutableStateOf(if (prefs.appId > 0L) prefs.appId.toString() else "") }
    var showGuide by remember { mutableStateOf(prefs.appId <= 0L) }
    var showRestore by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showResetCust by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.setLocalCoverUri(uri)
    }

    val selectedThemeMode = ThemeMode.fromKey(prefs.themeModeKey)
    val selectedColorTheme = AppColorTheme.fromKey(prefs.colorThemeKey)

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText) }
        }

        // 1. Discord Application ID + Saved/Unsaved/Error State + 5-Step Guide
        item {
            ThemedCard(cornerDp = cust.clampedCornerDp) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_sdk_section), fontWeight = FontWeight.SemiBold)
                    SaveStateBadge(saveState = saveState)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = appIdInput,
                    onValueChange = { raw ->
                        val clean = AppIdValidator.sanitize(raw)
                        appIdInput = clean
                        viewModel.onAppIdEdited(clean)
                    },
                    label = { Text(stringResource(R.string.settings_app_id)) },
                    placeholder = { Text("1234567890123456789") },
                    trailingIcon = {
                        IconButton(onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            val clean = AppIdValidator.sanitize(pasted)
                            if (clean.isNotEmpty()) {
                                appIdInput = clean
                                viewModel.onAppIdEdited(clean)
                            }
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.action_paste))
                        }
                    },
                    isError = saveState == AppIdSaveState.ERROR,
                    supportingText = if (saveState == AppIdSaveState.ERROR) {
                        { Text(stringResource(R.string.settings_app_id_invalid), color = semantic.error) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.saveAppId(appIdInput) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text(stringResource(R.string.settings_save_app_id)) }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_DEV_PORTAL_URL))) }
                        },
                        modifier = Modifier.height(48.dp)
                    ) { Text(stringResource(R.string.settings_open_portal)) }
                }

                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showGuide = !showGuide }, contentPadding = PaddingValues(0.dp)) {
                    Icon(if (showGuide) Icons.Default.ExpandLess else Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_appid_guide_toggle))
                }
                AnimatedVisibility(visible = showGuide) {
                    Text(
                        text = stringResource(R.string.settings_appid_guide_steps),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.settings_use_real_sdk, if (DiscordSdkAndroidBridge.isSdkBundled) stringResource(R.string.health_yes) else stringResource(R.string.health_no)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = prefs.useRealSdk, onCheckedChange = viewModel::setUseRealSdk)
                }
            }
        }

        // 2. Appearance & Display (Theme, Color Theme Dropdown, Language Dropdown, Refresh Rate Dropdown)
        item {
            ThemedCard(cornerDp = cust.clampedCornerDp) {
                Text(stringResource(R.string.settings_appearance_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))

                Text(stringResource(R.string.settings_theme_label), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                Spacer(Modifier.height(6.dp))
                val themeModes = listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT)
                PillSegmentRow(
                    items = listOf(
                        stringResource(R.string.settings_theme_system),
                        stringResource(R.string.settings_theme_dark),
                        stringResource(R.string.settings_theme_light)
                    ),
                    selectedIndex = themeModes.indexOf(selectedThemeMode).coerceAtLeast(0),
                    onSelect = { viewModel.setThemeMode(themeModes[it]) }
                )

                Spacer(Modifier.height(12.dp))
                ColorThemeDropdown(selected = selectedColorTheme, isVi = isVi, isDark = semantic.isDark, onSelect = viewModel::setColorTheme)

                Spacer(Modifier.height(10.dp))
                val languages = listOf("vi" to "Tiếng Việt", "en" to "English")
                val selectedLangLabel = languages.firstOrNull { it.first == prefs.languageTag }?.second ?: "English"
                CompactSettingDropdown(
                    label = stringResource(R.string.settings_language_label),
                    selectedLabel = selectedLangLabel,
                    options = languages,
                    onSelect = { (tag, _) -> viewModel.setLanguage(tag) }
                )

                Spacer(Modifier.height(10.dp))
                val autoLabel = stringResource(R.string.settings_refresh_auto, maxDeviceRate.toString())
                val rateOptions = DisplayRefreshHelper.selectableRates.map { hz ->
                    hz to (if (hz == 0) autoLabel else stringResource(R.string.settings_refresh_hz, hz))
                }
                val selectedRateLabel = rateOptions.firstOrNull { it.first == prefs.refreshRateHz }?.second ?: autoLabel
                CompactSettingDropdown(
                    label = stringResource(R.string.settings_refresh_rate_label),
                    selectedLabel = selectedRateLabel,
                    supportingText = stringResource(R.string.settings_refresh_helper, deviceRates.joinToString("/")),
                    options = rateOptions,
                    onSelect = { (hz, _) -> viewModel.setRefreshRateHz(hz) }
                )
            }
        }

        // 3. Deep Decoration & Scale Customization (Sections 8 & 9)
        item {
            ThemedCard(cornerDp = cust.clampedCornerDp) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.cust_section_title), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showResetCust = true }) { Text(stringResource(R.string.action_reset)) }
                }

                // Scale % Slider (80%..120%) + Reset 100%
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.cust_scale_label, cust.previewScalePct), style = MaterialTheme.typography.bodyMedium)
                    if (cust.previewScalePct != 100) {
                        TextButton(onClick = { viewModel.setPreviewScalePct(100) }) { Text("100%") }
                    }
                }
                Slider(
                    value = cust.previewScalePct.toFloat(),
                    onValueChange = { viewModel.setPreviewScalePct(it.toInt()) },
                    valueRange = CustomizationPrefs.MIN_SCALE_PCT.toFloat()..CustomizationPrefs.MAX_SCALE_PCT.toFloat(),
                    steps = 7
                )

                // Card Corner Radius
                Text(stringResource(R.string.cust_corner_label, cust.clampedCornerDp), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                Slider(
                    value = cust.clampedCornerDp.toFloat(),
                    onValueChange = { viewModel.setCardCornerDp(it.toInt()) },
                    valueRange = CustomizationPrefs.MIN_CORNER_DP.toFloat()..CustomizationPrefs.MAX_CORNER_DP.toFloat()
                )

                // Glassmorphism toggle
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.cust_glass_toggle), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = cust.glassEnabled, onCheckedChange = viewModel::setGlassEnabled)
                }

                // Preview Density
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.cust_density_label), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                Spacer(Modifier.height(4.dp))
                val densities = PreviewDensity.entries
                PillSegmentRow(
                    items = densities.map { it.localized(isVi) },
                    selectedIndex = densities.indexOf(cust.density).coerceAtLeast(0),
                    onSelect = { viewModel.setPreviewDensity(densities[it]) }
                )

                // Local Preview Cover (Photo Picker — clearly preview-only)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.cust_local_cover_title), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.cust_pick_cover)) }
                    if (cust.localCoverUri.isNotBlank()) {
                        OutlinedButton(onClick = { viewModel.setLocalCoverUri(null) }) { Text(stringResource(R.string.action_delete)) }
                    }
                }
                if (cust.localCoverUri.isNotBlank()) {
                    Text(stringResource(R.string.cust_overlay_label, cust.localCoverOverlayPct), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    Slider(value = cust.localCoverOverlayPct.toFloat(), onValueChange = { viewModel.setLocalCoverOverlayPct(it.toInt()) }, valueRange = 15f..75f)
                }

                // Local Preview Display Label (Honest note about Discord username)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = cust.previewDisplayName,
                    onValueChange = viewModel::setPreviewDisplayName,
                    label = { Text(stringResource(R.string.cust_preview_label_field)) },
                    supportingText = { Text(stringResource(R.string.cust_preview_label_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 4. Optional Extras
        item {
            ThemedCard(cornerDp = cust.clampedCornerDp) {
                Text(stringResource(R.string.settings_extras_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenAutomations, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.settings_open_auto)) }
                    OutlinedButton(onClick = onOpenQuests, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.settings_open_quests)) }
                }
            }
        }

        // 5. Data & Privacy
        item {
            ThemedCard(cornerDp = cust.clampedCornerDp) {
                Text(stringResource(R.string.settings_data_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::exportFullBackup, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.settings_backup_json)) }
                    OutlinedButton(onClick = { showRestore = true }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.settings_restore_json)) }
                }
                TextButton(onClick = { showPrivacy = true }) { Text(stringResource(R.string.settings_privacy_btn)) }
            }
        }

        item { HealthCheckSection(prefs.appId, prefs.restoreOnBoot, viewModel::setRestoreOnBoot) }
        item { AboutSection() }
    }

    if (showRestore) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestore = false },
            title = { Text(stringResource(R.string.settings_restore_title)) },
            text = { OutlinedTextField(value = input, onValueChange = { input = it }, minLines = 4, maxLines = 8) },
            confirmButton = { TextButton(onClick = { viewModel.restoreFullBackup(input); showRestore = false }) { Text(stringResource(R.string.settings_restore_json)) } },
            dismissButton = { TextButton(onClick = { showRestore = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(stringResource(R.string.settings_privacy_title)) },
            text = { Text(stringResource(R.string.settings_privacy_body)) },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text(stringResource(R.string.action_ok)) } }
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
}

@Composable
private fun SaveStateBadge(saveState: AppIdSaveState) {
    val semantic = LocalPresenceColors.current
    AnimatedContent(targetState = saveState, label = "saveStateBadge") { st ->
        when (st) {
            AppIdSaveState.SAVED -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.background(semantic.success.copy(alpha = 0.16f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = semantic.success, modifier = Modifier.size(14.dp))
                Text(stringResource(R.string.state_saved), color = semantic.success, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            AppIdSaveState.UNSAVED -> Text(
                stringResource(R.string.state_unsaved),
                color = semantic.warning,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
            AppIdSaveState.ERROR -> Text(
                stringResource(R.string.state_save_error),
                color = semantic.error,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
            AppIdSaveState.IDLE -> Spacer(Modifier.size(1.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorThemeDropdown(selected: AppColorTheme, isVi: Boolean, isDark: Boolean, onSelect: (AppColorTheme) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val primaryDot = if (isDark) selected.darkPrimary else selected.lightPrimary

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selected.localizedName(isVi),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.settings_color_theme_label)) },
            leadingIcon = { ThemeSwatchPair(primaryDot, selected.swatchSecondary) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            AppColorTheme.entries.forEach { theme ->
                val pColor = if (isDark) theme.darkPrimary else theme.lightPrimary
                DropdownMenuItem(
                    text = { Text(theme.localizedName(isVi), fontWeight = if (theme == selected) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = { ThemeSwatchPair(pColor, theme.swatchSecondary) },
                    onClick = { onSelect(theme); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatchPair(primary: Color, secondary: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(primary).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape))
        Box(Modifier.size(10.dp).clip(CircleShape).background(secondary).border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> CompactSettingDropdown(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    supportingText: String? = null,
    onSelect: (Pair<T, String>) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            supportingText = supportingText?.let { txt -> { Text(txt) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 260.dp)) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.second, fontWeight = if (option.second == selectedLabel) FontWeight.Bold else FontWeight.Normal) },
                    onClick = { onSelect(option); expanded = false }
                )
            }
        }
    }
}
