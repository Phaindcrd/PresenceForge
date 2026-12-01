package phaindcrd.presenceforge.ui.settings

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.DarkGreyCard
import phaindcrd.presenceforge.ui.theme.MutedGrey
import phaindcrd.presenceforge.ui.util.DisplayRefreshHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenAutomations: () -> Unit = {},
    onOpenQuests: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    val deviceRates = remember(activity) { activity?.let { DisplayRefreshHelper.getSupportedRefreshRates(it) } ?: listOf(60) }

    var appIdInput by remember(prefs.appId) { mutableStateOf(if (prefs.appId > 0L) prefs.appId.toString() else "") }
    var showRestore by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MutedGrey) }
        }
        item {
            DarkGreyCard {
                Text("Discord Social SDK", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = appIdInput,
                    onValueChange = { appIdInput = it.filter { c -> c.isDigit() } },
                    label = { Text("Discord Application ID") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { viewModel.saveAppId(appIdInput) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Save Application ID")
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Use Real SDK (AAR=${DiscordSdkAndroidBridge.isSdkBundled})", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = prefs.useRealSdk, onCheckedChange = viewModel::setUseRealSdk)
                }
            }
        }
        item {
            DarkGreyCard {
                Text("Appearance & Refresh Rate", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppColorTheme.entries.forEach { t ->
                        FilterChip(selected = prefs.colorThemeKey == t.name, onClick = { viewModel.setColorTheme(t) }, label = { Text(t.label) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Refresh Rate (Screen: ${deviceRates.joinToString("/")} Hz)", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DisplayRefreshHelper.selectableRates.forEach { hz ->
                        FilterChip(selected = prefs.refreshRateHz == hz, onClick = { viewModel.setRefreshRateHz(hz) }, label = { Text(if (hz == 0) "Auto Max" else "$hz Hz") })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Language", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.languageTag == "en", onClick = { viewModel.setLanguage("en") }, label = { Text("English") })
                    FilterChip(selected = prefs.languageTag == "vi", onClick = { viewModel.setLanguage("vi") }, label = { Text("Tiếng Việt") })
                }
            }
        }
        item {
            DarkGreyCard {
                Text("Additional Tools (Optional)", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenAutomations, modifier = Modifier.weight(1f)) { Text("Automations") }
                    OutlinedButton(onClick = onOpenQuests, modifier = Modifier.weight(1f)) { Text("Offline Quests") }
                }
            }
        }
        item {
            DarkGreyCard {
                Text("Data & Privacy", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::exportFullBackup, modifier = Modifier.weight(1f)) { Text("Backup JSON") }
                    OutlinedButton(onClick = { showRestore = true }, modifier = Modifier.weight(1f)) { Text("Restore JSON") }
                }
                TextButton(onClick = { showPrivacy = true }) { Text("On-Device Privacy Policy") }
            }
        }
        item { HealthCheckSection(prefs.appId, prefs.restoreOnBoot, viewModel::setRestoreOnBoot) }
        item { AboutSection() }
    }

    if (showRestore) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestore = false },
            title = { Text("Restore Backup JSON") },
            text = { OutlinedTextField(value = input, onValueChange = { input = it }, minLines = 4, maxLines = 8) },
            confirmButton = { TextButton(onClick = { viewModel.restoreFullBackup(input); showRestore = false }) { Text("Restore") } },
            dismissButton = { TextButton(onClick = { showRestore = false }) { Text("Cancel") } }
        )
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text("Privacy") },
            text = { Text("100% on-device storage. Zero analytics. Uses only official Discord Social SDK local RPC with your Application ID; never asks for tokens or passwords.") },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("OK") } }
        )
    }
}
