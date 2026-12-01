package phaindcrd.presenceforge.ui.quests

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.data.db.QuestStatus
import phaindcrd.presenceforge.data.db.QuestType
import phaindcrd.presenceforge.ui.theme.*
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestsScreen(viewModel: QuestsViewModel = hiltViewModel()) {
    val semantic = LocalPresenceColors.current
    val quests by viewModel.quests.collectAsStateWithLifecycle()
    val orbs by viewModel.orbsEntries.collectAsStateWithLifecycle()
    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    val timer by viewModel.activeTimer.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) }
    var showAddQuest by remember { mutableStateOf(false) }
    var showAddOrbs by remember { mutableStateOf(false) }
    var showAddWish by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val endingSoon = remember(quests) { quests.filter { it.status in listOf("TODO", "DOING") && it.expireAt in now..(now + 48L * 3_600_000L) } }
    val totalOrbs = remember(orbs) { orbs.sumOf { it.deltaOrbs } }
    val avgOrbs = remember(orbs) { orbs.filter { it.deltaOrbs > 0 }.let { g -> if (g.isEmpty()) 500 else g.sumOf { it.deltaOrbs } / g.size } }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        PillSegmentRow(listOf("Quests (${quests.size})", "Orbs ($totalOrbs) & Shop"), tab, { tab = it })

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            item {
                ThemedCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Offline Quest Tracker", fontWeight = FontWeight.Bold); Text("Discord: Avatar -> Settings -> Quests", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText) }
                        FilledTonalButton(onClick = { viewModel.openDiscordApp() }) { Text("Open Discord") }
                    }
                }
            }
            if (tab == 0) {
                if (endingSoon.isNotEmpty()) {
                    item {
                        ThemedCard {
                            Text("Ending Soon (<48h): ${endingSoon.size}", fontWeight = FontWeight.Bold, color = semantic.warning)
                            endingSoon.forEach { q -> Text("• ${q.title} (${((q.expireAt - now) / 3_600_000L).coerceAtLeast(0)}h left)", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
                if (timer.questId > 0L) {
                    item {
                        ThemedCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                            Text("Timer · ${timer.title}", fontWeight = FontWeight.Bold)
                            Text("${timer.elapsedSec / 60}m ${timer.elapsedSec % 60}s / ${timer.targetSec / 60}m", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { (timer.elapsedSec.toFloat() / timer.targetSec.coerceAtLeast(1L)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = viewModel::toggleTimerPause) { Text(if (timer.paused) "Resume" else "Pause") }
                                OutlinedButton(onClick = viewModel::stopTimer) { Text("Stop") }
                            }
                        }
                    }
                }
                item { Button(onClick = { showAddQuest = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("+ Add Manual Quest") } }
                items(quests, key = { it.id }) { q ->
                    val status = runCatching { QuestStatus.valueOf(q.status) }.getOrDefault(QuestStatus.TODO)
                    val hrs = ((q.expireAt - now) / 3_600_000L).coerceAtLeast(0L)
                    ThemedCard {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(q.title, fontWeight = FontWeight.SemiBold); Text("${q.game} · ${q.type} · ${hrs}h left", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText) }
                            AssistChip(onClick = { viewModel.cycleStatus(q) }, label = { Text(status.label) })
                        }
                        LinearProgressIndicator(progress = { (q.loggedSec.toFloat() / (q.requiredMin.coerceAtLeast(1) * 60f)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${q.loggedSec / 60}/${q.requiredMin} min", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = { viewModel.startTimer(q.id) }) { Text("Start Timer") }
                            IconButton(onClick = { viewModel.deleteQuest(q.id) }) { Icon(Icons.Default.Delete, "Delete") }
                        }
                    }
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showAddOrbs = true }, modifier = Modifier.weight(1f)) { Text("+ Log Orbs") }
                        FilledTonalButton(onClick = { showAddWish = true }, modifier = Modifier.weight(1f)) { Text("+ Wishlist") }
                    }
                }
                items(wishlist, key = { it.id }) { item ->
                    val rem = (item.costOrbs - totalOrbs).coerceAtLeast(0)
                    val eta = if (rem == 0) 0 else ceil(rem.toDouble() / avgOrbs.coerceAtLeast(1)).toInt()
                    ThemedCard {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("${item.name} (${item.costOrbs} Orbs)", fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { viewModel.deleteWishlistItem(item.id) }) { Icon(Icons.Default.Delete, "Delete") }
                        }
                        LinearProgressIndicator(progress = { (totalOrbs.toFloat() / item.costOrbs.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text(if (rem == 0) "Ready to redeem!" else "Need $rem Orbs (~$eta quests ETA)", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    }
                }
                items(orbs, key = { it.id }) { e ->
                    ThemedCard {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(e.note, modifier = Modifier.weight(1f))
                            Text(if (e.deltaOrbs > 0) "+${e.deltaOrbs}" else "${e.deltaOrbs}", color = if (e.deltaOrbs > 0) semantic.success else semantic.error, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { viewModel.deleteOrbsEntry(e.id) }) { Icon(Icons.Default.Delete, "Delete") }
                        }
                    }
                }
            }
        }
    }

    if (showAddQuest) {
        var title by remember { mutableStateOf("") }; var game by remember { mutableStateOf("") }; var type by remember { mutableStateOf(QuestType.PLAY) }
        var mins by remember { mutableStateOf("15") }; var orbsTxt by remember { mutableStateOf("500") }; var days by remember { mutableStateOf("3") }
        AlertDialog(
            onDismissRequest = { showAddQuest = false }, title = { Text("Add Quest") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = game, onValueChange = { game = it }, label = { Text("Game / Sponsor") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) { QuestType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = mins, onValueChange = { mins = it.filter { c -> c.isDigit() } }, label = { Text("Min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = orbsTxt, onValueChange = { orbsTxt = it.filter { c -> c.isDigit() } }, label = { Text("Orbs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = days, onValueChange = { days = it.filter { c -> c.isDigit() } }, label = { Text("Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.addQuest(title, game, type, mins.toIntOrNull() ?: 15, "", orbsTxt.toIntOrNull() ?: 0, days.toIntOrNull() ?: 3, ""); showAddQuest = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showAddQuest = false }) { Text("Cancel") } }
        )
    }
    if (showAddOrbs) {
        var note by remember { mutableStateOf("") }; var amt by remember { mutableStateOf("500") }
        AlertDialog(onDismissRequest = { showAddOrbs = false }, title = { Text("Log Orbs") }, text = { Column { OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }); OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Delta (+/-)") }) } }, confirmButton = { TextButton(onClick = { viewModel.addOrbsEntry(note, amt.toIntOrNull() ?: 0); showAddOrbs = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showAddOrbs = false }) { Text("Cancel") } })
    }
    if (showAddWish) {
        var name by remember { mutableStateOf("") }; var cost by remember { mutableStateOf("2500") }
        AlertDialog(onDismissRequest = { showAddWish = false }, title = { Text("Add Wishlist") }, text = { Column { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item") }); OutlinedTextField(value = cost, onValueChange = { cost = it.filter { c -> c.isDigit() } }, label = { Text("Cost (Orbs)") }) } }, confirmButton = { TextButton(onClick = { viewModel.addWishlistItem(name, cost.toIntOrNull() ?: 0); showAddWish = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showAddWish = false }) { Text("Cancel") } })
    }
}
