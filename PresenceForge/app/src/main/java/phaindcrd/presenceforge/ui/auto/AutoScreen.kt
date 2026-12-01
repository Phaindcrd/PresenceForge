package phaindcrd.presenceforge.ui.auto

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.data.db.TriggerType
import phaindcrd.presenceforge.service.AutomationCoordinator
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.ThemedCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoScreen(viewModel: AutoViewModel = hiltViewModel()) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val cfg by viewModel.config.collectAsStateWithLifecycle()
    val summary by viewModel.activeSummary.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var vars by remember { mutableStateOf(viewModel.previewVariables()) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 14.dp)) {
        item {
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Automation Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text(summary, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText) }
                    Switch(checked = cfg.enabled, onCheckedChange = viewModel::setAutomationEnabled)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::runNow) { Text("Evaluate Now") }
                    OutlinedButton(onClick = { vars = viewModel.previewVariables() }) { Text("Refresh Vars") }
                }
                Spacer(Modifier.height(6.dp))
                Text("Live vars: $vars", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
            }
        }
        item {
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Now Playing -> Listening", fontWeight = FontWeight.SemiBold)
                    Switch(checked = cfg.nowPlayingEnabled, onCheckedChange = viewModel::setNowPlayingEnabled)
                }
                OutlinedTextField(value = cfg.nowPlayingDefaultImage, onValueChange = viewModel::setNowPlayingDefaultImage, label = { Text("Fallback image") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text(if (viewModel.hasMediaAccess()) "Media: ON" else "Grant Media") }
                    OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text(if (viewModel.hasUsageAccess()) "App Access: ON" else "Grant App Access") }
                }
            }
        }
        item {
            ThemedCard {
                Text("Rotation Playlist (${cfg.rotationIntervalSec}s, min ${AutomationCoordinator.MIN_ROTATION_SEC}s)", fontWeight = FontWeight.SemiBold)
                Slider(value = cfg.rotationIntervalSec.toFloat(), onValueChange = { viewModel.setRotationInterval(it.toLong()) }, valueRange = AutomationCoordinator.MIN_ROTATION_SEC.toFloat()..600f)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { p -> FilterChip(selected = p.id in cfg.rotationPresetIds, onClick = { viewModel.togglePresetInRotation(p.id) }, label = { Text(p.title) }) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Rules (${rules.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = { showAdd = true }, enabled = presets.isNotEmpty()) { Text("+ Add Rule") }
            }
        }
        items(rules, key = { it.id }) { r ->
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("${r.title} (P${r.priority})", fontWeight = FontWeight.SemiBold); Text("${r.triggerType} ${r.triggerParam}".trim(), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText) }
                    Switch(checked = r.enabled, onCheckedChange = { viewModel.toggleRule(r.id, it) })
                    IconButton(onClick = { viewModel.deleteRule(r.id) }) { Icon(Icons.Default.Delete, "Delete") }
                }
            }
        }
    }

    if (showAdd && presets.isNotEmpty()) {
        var title by remember { mutableStateOf("") }; var trig by remember { mutableStateOf(TriggerType.TIME_SCHEDULE) }
        var param by remember { mutableStateOf("22:00-06:00") }; var pid by remember { mutableLongStateOf(presets.first().id) }; var prio by remember { mutableStateOf("10") }
        AlertDialog(
            onDismissRequest = { showAdd = false }, title = { Text("New Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Name") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) { TriggerType.entries.forEach { t -> FilterChip(selected = trig == t, onClick = { trig = t }, label = { Text(t.label) }) } }
                    if (trig == TriggerType.TIME_SCHEDULE || trig == TriggerType.FOREGROUND_APP) OutlinedTextField(value = param, onValueChange = { param = it }, label = { Text(if (trig == TriggerType.TIME_SCHEDULE) "HH:MM-HH:MM" else "Package") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) { presets.take(6).forEach { p -> FilterChip(selected = pid == p.id, onClick = { pid = p.id }, label = { Text(p.title) }) } }
                    OutlinedTextField(value = prio, onValueChange = { prio = it.filter { c -> c.isDigit() } }, label = { Text("Priority") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.addRule(title, trig, param, pid, prio.toIntOrNull() ?: 10); showAdd = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
