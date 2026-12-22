package phaindcrd.presenceforge.ui.quests

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.db.QuestStatus
import phaindcrd.presenceforge.data.db.QuestType
import phaindcrd.presenceforge.ui.theme.*
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestsScreen(viewModel: QuestsViewModel = hiltViewModel()) {
    val semantic = LocalPresenceColors.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val quests by viewModel.quests.collectAsStateWithLifecycle()
    val orbs by viewModel.orbsEntries.collectAsStateWithLifecycle()
    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    val timer by viewModel.activeTimer.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAddQuest by rememberSaveable { mutableStateOf(false) }
    var showAddOrbs by rememberSaveable { mutableStateOf(false) }
    var showAddWish by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteQuestId by rememberSaveable { mutableStateOf<Long?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val endingSoon = remember(quests, now) { quests.filter { it.status in listOf("TODO", "DOING") && it.expireAt in now..(now + 48L * 3_600_000L) } }
    val totalOrbs = remember(orbs) { orbs.sumOf { it.deltaOrbs } }
    val avgOrbs = remember(orbs) { orbs.filter { it.deltaOrbs > 0 }.let { g -> if (g.isEmpty()) 500 else g.sumOf { it.deltaOrbs } / g.size } }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(8.dp))
        PillSegmentRow(
            listOf(stringResource(R.string.quests_tab_quests, quests.size), stringResource(R.string.quests_tab_orbs, totalOrbs)),
            tab,
            { tab = it }
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
            item(key = "quests_header") {
                ThemedCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.quests_tracker_title), fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.quests_tracker_hint), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                        }
                        PresenceSecondaryButton(
                            text = stringResource(R.string.quests_open_discord),
                            onClick = { viewModel.openDiscordApp() }
                        )
                    }
                }
            }
            if (tab == 0) {
                if (endingSoon.isNotEmpty()) {
                    item(key = "quests_ending_soon") {
                        ThemedCard {
                            Text(stringResource(R.string.quests_ending_soon, endingSoon.size), fontWeight = FontWeight.Bold, color = semantic.warning)
                            endingSoon.forEach { q ->
                                val h = ((q.expireAt - now) / 3_600_000L).coerceAtLeast(0)
                                Text("• ${q.title} (${h}h)", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (timer.questId > 0L) {
                    item(key = "quests_active_timer") {
                        ThemedCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                            Text("${stringResource(R.string.section_timer)} · ${timer.title}", fontWeight = FontWeight.Bold)
                            Text("${timer.elapsedSec / 60}m ${timer.elapsedSec % 60}s / ${timer.targetSec / 60}m", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { (timer.elapsedSec.toFloat() / timer.targetSec.coerceAtLeast(1L)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PresenceOutlinedButton(
                                    text = stringResource(if (timer.paused) R.string.notif_action_resume else R.string.notif_action_pause),
                                    onClick = viewModel::toggleTimerPause
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.quests_stop_timer),
                                    onClick = viewModel::stopTimer,
                                    isDestructive = true
                                )
                            }
                        }
                    }
                }
                item(key = "quests_add_btn") {
                    PresencePrimaryButton(
                        text = stringResource(R.string.quests_add_manual),
                        onClick = { showAddQuest = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                items(quests, key = { "quest_${it.id}" }) { q ->
                    val status = runCatching { QuestStatus.valueOf(q.status) }.getOrDefault(QuestStatus.TODO)
                    val hrs = ((q.expireAt - now) / 3_600_000L).coerceAtLeast(0L)
                    ThemedCard {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(q.title, fontWeight = FontWeight.SemiBold); Text("${q.game} · ${q.type} · ${hrs}h", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText) }
                            AssistChip(onClick = { viewModel.cycleStatus(q) }, label = { Text(status.label) })
                        }
                        LinearProgressIndicator(progress = { (q.loggedSec.toFloat() / (q.requiredMin.coerceAtLeast(1) * 60f)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${q.loggedSec / 60}/${q.requiredMin} min", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Spacer(Modifier.weight(1f))
                            PresenceOutlinedButton(text = stringResource(R.string.quests_start_timer), onClick = { viewModel.startTimer(q.id) })
                            IconButton(onClick = { pendingDeleteQuestId = q.id }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                        }
                    }
                }
            } else {
                item(key = "orbs_actions") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PresencePrimaryButton(text = stringResource(R.string.quests_log_orbs), onClick = { showAddOrbs = true }, compact = true, modifier = Modifier.weight(1f))
                        PresenceSecondaryButton(text = stringResource(R.string.quests_add_wishlist), onClick = { showAddWish = true }, modifier = Modifier.weight(1f))
                    }
                }
                items(wishlist, key = { "wish_${it.id}" }) { item ->
                    val rem = (item.costOrbs - totalOrbs).coerceAtLeast(0)
                    val eta = if (rem == 0) 0 else ceil(rem.toDouble() / avgOrbs.coerceAtLeast(1)).toInt()
                    ThemedCard {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(
                                "${item.name} (${item.costOrbs} Orbs)",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.deleteWishlistItem(item.id) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                        }
                        LinearProgressIndicator(progress = { (totalOrbs.toFloat() / item.costOrbs.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = if (rem == 0) stringResource(R.string.quests_ready_redeem) else stringResource(R.string.quests_need_orbs, rem, eta),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText
                        )
                    }
                }
                items(orbs, key = { "orbs_${it.id}" }) { e ->
                    ThemedCard {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(e.note, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(if (e.deltaOrbs > 0) "+${e.deltaOrbs}" else "${e.deltaOrbs}", color = if (e.deltaOrbs > 0) semantic.success else semantic.error, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { viewModel.deleteOrbsEntry(e.id) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteQuestId?.let { qId ->
        val questTitle = quests.firstOrNull { it.id == qId }?.title.orEmpty()
        AlertDialog(
            onDismissRequest = { pendingDeleteQuestId = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(questTitle.ifBlank { "#$qId" }) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteQuest(qId)
                    pendingDeleteQuestId = null
                }) { Text(stringResource(R.string.action_delete), color = semantic.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteQuestId = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showAddQuest) {
        var title by remember { mutableStateOf("") }; var game by remember { mutableStateOf("") }; var type by remember { mutableStateOf(QuestType.PLAY) }
        var mins by remember { mutableStateOf("15") }; var orbsTxt by remember { mutableStateOf("500") }; var days by remember { mutableStateOf("3") }
        AlertDialog(
            onDismissRequest = { showAddQuest = false }, title = { Text(stringResource(R.string.quests_add_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.auto_rule_name)) }, singleLine = true)
                    OutlinedTextField(value = game, onValueChange = { game = it }, label = { Text(stringResource(R.string.quests_game_label)) }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) { QuestType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = mins, onValueChange = { mins = it.filter { c -> c in '0'..'9' } }, label = { Text(stringResource(R.string.quests_min_label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = orbsTxt, onValueChange = { orbsTxt = it.filter { c -> c in '0'..'9' } }, label = { Text("Orbs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = days, onValueChange = { days = it.filter { c -> c in '0'..'9' } }, label = { Text(stringResource(R.string.quests_days_label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.addQuest(
                title = title,
                game = game,
                type = type,
                min = mins.toIntOrNull() ?: 15,
                reward = "",
                orbs = orbsTxt.toIntOrNull() ?: 0,
                days = days.toIntOrNull() ?: 3,
                notes = ""
            ); showAddQuest = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { showAddQuest = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showAddOrbs) {
        var note by remember { mutableStateOf("") }; var delta by remember { mutableStateOf("500") }
        AlertDialog(
            onDismissRequest = { showAddOrbs = false }, title = { Text(stringResource(R.string.quests_log_orbs)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.auto_rule_name)) }, singleLine = true)
                    OutlinedTextField(
                        value = delta,
                        onValueChange = { raw ->
                            val clean = buildString {
                                raw.forEachIndexed { idx, c ->
                                    if (c in '0'..'9' || (c == '-' && idx == 0)) append(c)
                                }
                            }
                            delta = clean
                        },
                        label = { Text("Orbs (+/-)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        singleLine = true
                    )
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.addOrbsEntry(note, delta.toIntOrNull() ?: 0); showAddOrbs = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { showAddOrbs = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showAddWish) {
        var name by remember { mutableStateOf("") }; var cost by remember { mutableStateOf("2000") }
        AlertDialog(
            onDismissRequest = { showAddWish = false }, title = { Text(stringResource(R.string.quests_add_wishlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.auto_rule_name)) }, singleLine = true)
                    OutlinedTextField(value = cost, onValueChange = { cost = it.filter { c -> c in '0'..'9' } }, label = { Text("Orbs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.addWishlistItem(name, cost.toIntOrNull() ?: 1000); showAddWish = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { showAddWish = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
