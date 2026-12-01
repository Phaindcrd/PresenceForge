package phaindcrd.presenceforge.ui.settings

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.*
import phaindcrd.presenceforge.ui.util.DisplayRefreshHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenAutomations: () -> Unit = {},
    onOpenQuests: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val semantic = LocalPresenceColors.current
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    val deviceRates = remember(activity) { activity?.let { DisplayRefreshHelper.getSupportedRefreshRates(it) } ?: listOf(60) }
    val maxDeviceRate = deviceRates.maxOrNull() ?: 60
    val isVi = prefs.languageTag.startsWith("vi")

    var appIdInput by remember(prefs.appId) { mutableStateOf(if (prefs.appId > 0L) prefs.appId.toString() else "") }
    var showRestore by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }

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

        // Discord Social SDK Config
        item {
            ThemedCard {
                Text(stringResource(R.string.settings_sdk_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = appIdInput,
                    onValueChange = { appIdInput = it.filter { c -> c.isDigit() } },
                    label = { Text(stringResource(R.string.settings_app_id)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { viewModel.saveAppId(appIdInput) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.settings_save_app_id))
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

        // Appearance & Display (Independent Theme, Color Theme Dropdown, Language Dropdown, Refresh Rate Dropdown)
        item {
            ThemedCard {
                Text(stringResource(R.string.settings_appearance_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))

                // 1. Theme (Dark / Light / System)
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

                // 2. Color Theme Dropdown (16 palettes with color swatches)
                ColorThemeDropdown(
                    selected = selectedColorTheme,
                    isVi = isVi,
                    isDark = semantic.isDark,
                    onSelect = viewModel::setColorTheme
                )

                Spacer(Modifier.height(10.dp))

                // 3. Language Dropdown (Tiếng Việt / English)
                val languages = listOf("vi" to "Tiếng Việt", "en" to "English")
                val selectedLangLabel = languages.firstOrNull { it.first == prefs.languageTag }?.second ?: "English"
                CompactSettingDropdown(
                    label = stringResource(R.string.settings_language_label),
                    selectedLabel = selectedLangLabel,
                    options = languages,
                    onSelect = { (tag, _) -> viewModel.setLanguage(tag) }
                )

                Spacer(Modifier.height(10.dp))

                // 4. Refresh Rate Dropdown (compact menu preserving DisplayRefreshHelper behavior)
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

        // Optional Extras
        item {
            ThemedCard {
                Text(stringResource(R.string.settings_extras_section), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenAutomations, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.settings_open_auto)) }
                    OutlinedButton(onClick = onOpenQuests, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.settings_open_quests)) }
                }
            }
        }

        // Data & Privacy
        item {
            ThemedCard {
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorThemeDropdown(
    selected: AppColorTheme,
    isVi: Boolean,
    isDark: Boolean,
    onSelect: (AppColorTheme) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val primaryDot = if (isDark) selected.darkPrimary else selected.lightPrimary

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selected.localizedName(isVi),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.settings_color_theme_label)) },
            leadingIcon = { ThemeSwatchPair(primaryDot, selected.swatchSecondary) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp)
        ) {
            AppColorTheme.entries.forEach { theme ->
                val pColor = if (isDark) theme.darkPrimary else theme.lightPrimary
                DropdownMenuItem(
                    text = { Text(theme.localizedName(isVi), fontWeight = if (theme == selected) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = { ThemeSwatchPair(pColor, theme.swatchSecondary) },
                    onClick = {
                        onSelect(theme)
                        expanded = false
                    }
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
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            supportingText = supportingText?.let { txt -> { Text(txt) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 260.dp)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.second, fontWeight = if (option.second == selectedLabel) FontWeight.Bold else FontWeight.Normal) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
