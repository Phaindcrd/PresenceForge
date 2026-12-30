package phaindcrd.presenceforge.ui.quests

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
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
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestsScreen(viewModel: QuestsViewModel = hiltViewModel()) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val quests by viewModel.quests.collectAsStateWithLifecycle()
    val orbs by viewModel.orbsEntries.collectAsStateWithLifecycle()
    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    val timer by viewModel.activeTimer.collectAsStateWithLifecycle()
    val ws by viewModel.workspace.collectAsStateWithLifecycle()
    val events by viewModel.questEvents.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = Quests, 1 = Schedule, 2 = Diagnostics, 3 = Orbs
    var showAddQuest by rememberSaveable { mutableStateOf(false) }
    var showImportQuests by rememberSaveable { mutableStateOf(false) }
    var showAddOrbs by rememberSaveable { mutableStateOf(false) }
    var showAddWish by rememberSaveable { mutableStateOf(false) }
    var detailQuestId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDeleteQuestId by rememberSaveable { mutableStateOf<Long?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = System.currentTimeMillis()
                viewModel.recheckActivitySignals()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val totalOrbs = remember(orbs) { orbs.sumOf { it.deltaOrbs } }
    val avgOrbs = remember(orbs) { orbs.filter { it.deltaOrbs > 0 }.let { g -> if (g.isEmpty()) 500 else g.sumOf { it.deltaOrbs } / g.size } }
    val slotTimeFmt = remember { SimpleDateFormat("EEE HH:mm", Locale.getDefault()) }

    val filteredQuests = remember(quests, ws.searchQuery, ws.statusFilter, ws.platformFilter, ws.urgentOnly, now) {
        quests.filter { q ->
            val st = QuestStatus.fromKey(q.status)
            val matchesQuery = ws.searchQuery.isBlank() ||
                q.title.contains(ws.searchQuery, ignoreCase = true) ||
                q.game.contains(ws.searchQuery, ignoreCase = true)
            val matchesStatus = ws.statusFilter == "ALL" || st.name == ws.statusFilter
            val matchesPlatform = ws.platformFilter == "ALL" || QuestPlatform.fromKey(q.platform).name == ws.platformFilter
            val matchesUrgent = !ws.urgentOnly || (st != QuestStatus.DONE && st != QuestStatus.CLAIMED && q.expireAt in now..(now + 48L * 3_600_000L))
            matchesQuery && matchesStatus && matchesPlatform && matchesUrgent
        }
    }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(8.dp))
        PillSegmentRow(
            items = listOf(
                stringResource(R.string.quests_tab_quests, quests.size),
                stringResource(R.string.quests_tab_schedule),
                stringResource(R.string.quests_tab_diagnostics),
                stringResource(R.string.quests_tab_orbs, totalOrbs)
            ),
            selectedIndex = tab.coerceIn(0, 3),
            onSelect = { tab = it }
        )

        ws.statusBanner?.let { banner ->
            Text(
                text = banner,
                style = MaterialTheme.typography.labelSmall,
                color = semantic.mutedText,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            item(key = "quests_header") {
                ThemedCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

            when (tab) {
                0 -> {
                    // Quest Intelligence summary & transparent Next Recommendation
                    if (ws.intelligence.totalQuests > 0) {
                        item(key = "quests_intelligence") {
                            val intel = ws.intelligence
                            ThemedCard {
                                Text(stringResource(R.string.quests_intel_title), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = stringResource(
                                        R.string.quests_intel_stats,
                                        intel.activeQuests,
                                        intel.confirmedCompleted,
                                        intel.expiredMissed,
                                        intel.totalLoggedMinutes.toInt()
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText
                                )
                                intel.recommendedNext?.let { rec ->
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = stringResource(R.string.quests_intel_recommended, rec.title),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = rec.explanation,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.mutedText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val endingSoon = quests.filter { q ->
                        val st = QuestStatus.fromKey(q.status)
                        st != QuestStatus.DONE && st != QuestStatus.CLAIMED && q.expireAt in now..(now + 48L * 3_600_000L)
                    }
                    if (endingSoon.isNotEmpty()) {
                        item(key = "quests_ending_soon") {
                            ThemedCard {
                                Text(stringResource(R.string.quests_ending_soon, endingSoon.size), fontWeight = FontWeight.Bold, color = semantic.warning)
                                endingSoon.forEach { q ->
                                    val h = ((q.expireAt - now) / 3_600_000L).coerceAtLeast(0L)
                                    Text("• ${q.title} (${h}h)", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    // Active Quest Workflow card
                    ws.activeWorkflow?.let { wf ->
                        item(key = "quests_active_workflow") {
                            ThemedCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.quests_workflow_active, wf.questTitle),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    PresenceStatusBadge(
                                        label = stringResource(if (wf.paused) R.string.quests_wf_paused else R.string.quests_wf_running),
                                        color = if (wf.paused) semantic.warning else semantic.success
                                    )
                                }
                                wf.currentStep?.let { st ->
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${st.title} (${st.state.name})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (st.detail.isNotBlank()) {
                                        Text(st.detail, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        PresencePrimaryButton(
                                            text = stringResource(R.string.quests_wf_complete_step),
                                            onClick = { viewModel.completeActiveWorkflowStep(st.stepId) },
                                            compact = true
                                        )
                                        PresenceOutlinedButton(
                                            text = stringResource(if (wf.paused) R.string.notif_action_resume else R.string.notif_action_pause),
                                            onClick = viewModel::pauseOrResumeWorkflow,
                                            compact = true
                                        )
                                        PresenceOutlinedButton(
                                            text = stringResource(R.string.action_cancel),
                                            onClick = viewModel::cancelActiveWorkflow,
                                            isDestructive = true,
                                            compact = true
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active Local Stopwatch banner
                    if (timer.questId > 0L) {
                        item(key = "quests_active_timer") {
                            ThemedCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                                Text("${stringResource(R.string.section_timer)} · ${timer.title}", fontWeight = FontWeight.Bold)
                                Text("${timer.elapsedSec / 60}m ${timer.elapsedSec % 60}s / ${timer.targetSec / 60}m", style = MaterialTheme.typography.bodySmall)
                                LinearProgressIndicator(
                                    progress = { (timer.elapsedSec.toFloat() / timer.targetSec.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PresenceOutlinedButton(
                                        text = stringResource(if (timer.paused) R.string.notif_action_resume else R.string.notif_action_pause),
                                        onClick = viewModel::toggleTimerPause,
                                        compact = true
                                    )
                                    PresenceOutlinedButton(
                                        text = stringResource(R.string.quests_stop_timer),
                                        onClick = viewModel::stopTimer,
                                        isDestructive = true,
                                        compact = true
                                    )
                                }
                            }
                        }
                    }

                    // Search, Filters & Import/Export Actions
                    item(key = "quests_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = ws.searchQuery,
                                onValueChange = viewModel::onSearchChanged,
                                label = { Text(stringResource(R.string.quests_search_hint)) },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PresencePrimaryButton(
                                    text = stringResource(R.string.quests_add_manual),
                                    onClick = { showAddQuest = true },
                                    compact = true,
                                    leadingIcon = Icons.Rounded.Add
                                )
                                FilterChip(
                                    selected = ws.urgentOnly,
                                    onClick = viewModel::onToggleUrgentOnly,
                                    label = { Text(stringResource(R.string.quests_filter_urgent)) }
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.lib_import_json),
                                    onClick = { showImportQuests = true },
                                    compact = true
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.quests_export_csv),
                                    onClick = { clipboard.setText(AnnotatedString(viewModel.exportQuestsCsv())) },
                                    compact = true
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.lib_export_json),
                                    onClick = { clipboard.setText(AnnotatedString(viewModel.exportQuestsJson())) },
                                    compact = true
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item("plat_all") {
                                    FilterChip(
                                        selected = ws.platformFilter == "ALL",
                                        onClick = { viewModel.onPlatformFilterChanged("ALL") },
                                        label = { Text(stringResource(R.string.lib_filter_all)) }
                                    )
                                }
                                items(QuestPlatform.entries, key = { "plat_${it.name}" }) { plat ->
                                    FilterChip(
                                        selected = ws.platformFilter == plat.name,
                                        onClick = { viewModel.onPlatformFilterChanged(plat.name) },
                                        label = { Text(plat.label) }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredQuests.isEmpty()) {
                        item(key = "quests_empty") {
                            ThemedCard {
                                Text(stringResource(R.string.quests_empty_hint), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                            }
                        }
                    }

                    items(filteredQuests, key = { "quest_${it.id}" }) { q ->
                        val status = QuestStatus.fromKey(q.status)
                        val platform = QuestPlatform.fromKey(q.platform)
                        val source = QuestSourceKind.fromKey(q.sourceKind)
                        val obs = ws.observations[q.id]
                        val hrs = ((q.expireAt - now) / 3_600_000L).coerceAtLeast(0L)
                        val expired = q.expireAt <= now

                        ThemedCard {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(q.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${q.game.ifBlank { platform.label }} · ${platform.label} · ${if (expired) "Expired" else "${hrs}h left"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (expired) semantic.error else semantic.mutedText
                                    )
                                }
                                AssistChip(onClick = { viewModel.cycleStatus(q) }, label = { Text(status.label) })
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                PresenceStatusBadge(label = source.label, color = semantic.mutedText)
                                if (obs != null) {
                                    val obsColor = when (obs.level) {
                                        VerificationLevel.DISCORD_COMPLETION_CONFIRMED -> semantic.success
                                        VerificationLevel.REQUIREMENT_POTENTIALLY_SATISFIED -> semantic.warning
                                        VerificationLevel.ACTIVITY_OBSERVED -> MaterialTheme.colorScheme.primary
                                        VerificationLevel.APP_DETECTED -> MaterialTheme.colorScheme.secondary
                                        VerificationLevel.UNAVAILABLE -> semantic.mutedText
                                    }
                                    PresenceStatusBadge(label = obs.level.label, color = obsColor)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { (q.loggedSec.toFloat() / (q.requiredMin.coerceAtLeast(1) * 60f)).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${q.loggedSec / 60}/${q.requiredMin} min",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.quests_details_btn),
                                    onClick = { detailQuestId = q.id },
                                    compact = true
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.quests_start_workflow),
                                    onClick = { viewModel.startWorkflow(q) },
                                    compact = true
                                )
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.quests_start_timer),
                                    onClick = { viewModel.startTimer(q.id) },
                                    compact = true
                                )
                                if (q.packageName.isNotBlank()) {
                                    IconButton(onClick = { viewModel.launchTargetApp(q) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.PlayArrow, stringResource(R.string.quests_launch_app), modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { pendingDeleteQuestId = q.id }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Multi-Quest Scheduler Tab (isolated from Rich Presence Scheduler)
                    item(key = "quest_sched_controls") {
                        ThemedCard {
                            Text(stringResource(R.string.quests_sched_title), fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.quests_sched_note), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Spacer(Modifier.height(8.dp))
                            PresencePrimaryButton(
                                text = stringResource(R.string.quests_sched_auto_btn),
                                onClick = viewModel::autoScheduleActiveQuests,
                                compact = true
                            )
                        }
                    }
                    if (ws.schedulePlan.conflicts.isNotEmpty()) {
                        item(key = "quest_sched_conflicts") {
                            ThemedCard {
                                Text(
                                    text = stringResource(R.string.quests_sched_conflicts_title, ws.schedulePlan.conflicts.size),
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.warning
                                )
                                ws.schedulePlan.conflicts.forEach { c ->
                                    Text("• ${c.explanation}", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                }
                            }
                        }
                    }
                    if (ws.schedulePlan.plannedSlots.isEmpty()) {
                        item(key = "quest_sched_empty") {
                            ThemedCard {
                                Text(stringResource(R.string.quests_sched_empty), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                            }
                        }
                    } else {
                        items(ws.schedulePlan.plannedSlots, key = { "qslot_${it.questId}" }) { slot ->
                            ThemedCard {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("#${slot.urgencyRank} · ${slot.title}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${slotTimeFmt.format(Date(slot.startAtMs))} - ${slotTimeFmt.format(Date(slot.endAtMs))} (${slot.remainingMin}m)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.mutedText
                                        )
                                        if (slot.requiresManualAction) {
                                            Text(
                                                text = stringResource(R.string.quests_sched_manual_note),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.warning
                                            )
                                        }
                                    }
                                    if (slot.isMissedWindow) {
                                        PresenceStatusBadge(label = stringResource(R.string.quests_sched_missed), color = semantic.error)
                                    }
                                    IconButton(onClick = { viewModel.clearQuestSchedule(slot.questId) }) {
                                        Icon(Icons.Rounded.Close, stringResource(R.string.action_delete))
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Quest Failure Analyzer & Bounded Event Log Tab
                    item(key = "quest_diag_actions") {
                        ThemedCard {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(stringResource(R.string.quests_diag_title), fontWeight = FontWeight.Bold)
                                    Text(stringResource(R.string.quests_diag_subtitle), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                }
                                PresenceOutlinedButton(
                                    text = stringResource(R.string.quests_recheck_btn),
                                    onClick = viewModel::recheckActivitySignals,
                                    compact = true
                                )
                            }
                        }
                    }
                    if (ws.diagnosticIssues.isEmpty()) {
                        item(key = "quest_diag_ok") {
                            ThemedCard {
                                Text(stringResource(R.string.quests_diag_none), style = MaterialTheme.typography.bodySmall, color = semantic.success)
                            }
                        }
                    } else {
                        items(ws.diagnosticIssues, key = { "qdiag_${it.questId}_${it.code}" }) { issue ->
                            val tone = when (issue.certainty) {
                                CauseCertainty.CONFIRMED -> semantic.error
                                CauseCertainty.POSSIBLE -> semantic.warning
                                CauseCertainty.UNKNOWN -> semantic.mutedText
                            }
                            ThemedCard {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(issue.questTitle, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    PresenceStatusBadge(label = issue.certainty.name, color = tone)
                                }
                                Text(issue.summary, style = MaterialTheme.typography.bodySmall, color = tone)
                                Text(issue.recoveryHint, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                if (issue.action != QuestRecoveryAction.NONE) {
                                    Spacer(Modifier.height(4.dp))
                                    val labelRes = when (issue.action) {
                                        QuestRecoveryAction.OPEN_USAGE_ACCESS -> R.string.diag_open_usage
                                        QuestRecoveryAction.OPEN_DISCORD -> R.string.quests_open_discord
                                        QuestRecoveryAction.RECHECK_SIGNALS -> R.string.quests_recheck_btn
                                        QuestRecoveryAction.RESCHEDULE_SLOT -> R.string.quests_sched_auto_btn
                                        QuestRecoveryAction.NONE -> R.string.quests_recheck_btn
                                    }
                                    PresenceOutlinedButton(
                                        text = stringResource(labelRes),
                                        onClick = {
                                            when (issue.action) {
                                                QuestRecoveryAction.OPEN_USAGE_ACCESS -> runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                                                QuestRecoveryAction.OPEN_DISCORD -> viewModel.openDiscordApp()
                                                QuestRecoveryAction.RECHECK_SIGNALS -> viewModel.recheckActivitySignals()
                                                QuestRecoveryAction.RESCHEDULE_SLOT -> viewModel.autoScheduleActiveQuests()
                                                QuestRecoveryAction.NONE -> Unit
                                            }
                                        },
                                        compact = true
                                    )
                                }
                            }
                        }
                    }
                    item(key = "quest_event_log") {
                        ThemedCard {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text(stringResource(R.string.quests_events_title, events.size), fontWeight = FontWeight.SemiBold)
                                if (events.isNotEmpty()) {
                                    TextButton(onClick = viewModel::clearQuestEvents) {
                                        Text(stringResource(R.string.diag_clear_logs))
                                    }
                                }
                            }
                            if (events.isEmpty()) {
                                Text(stringResource(R.string.diag_logs_empty), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                            } else {
                                events.asReversed().take(25).forEach { e ->
                                    val col = when (e.severity) {
                                        QuestLogSeverity.ERROR -> semantic.error
                                        QuestLogSeverity.WARN -> semantic.warning
                                        QuestLogSeverity.INFO -> semantic.mutedText
                                    }
                                    Text("${e.formattedTime} [${e.code}] ${e.message}", style = MaterialTheme.typography.labelSmall, color = col)
                                }
                            }
                        }
                    }
                }

                else -> {
                    // Orbs Ledger & Shop Wishlist Tab (preserved intact)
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
    }

    // Quest Detail & Structured Requirement Checklist Dialog
    detailQuestId?.let { qId ->
        val q = quests.firstOrNull { it.id == qId }
        if (q != null) {
            val steps = remember(q.checklistJson, q.id) {
                QuestRequirementAnalyzer.decodeChecklist(q.checklistJson).ifEmpty {
                    QuestRequirementAnalyzer.buildDefaultChecklist(
                        q.title,
                        q.game,
                        runCatching { QuestType.valueOf(q.type) }.getOrDefault(QuestType.PLAY),
                        QuestPlatform.fromKey(q.platform),
                        q.requiredMin
                    )
                }
            }
            val obs = ws.observations[q.id]
            AlertDialog(
                onDismissRequest = { detailQuestId = null },
                title = { Text(q.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (obs != null) {
                            Text("${obs.level.label}: ${obs.note}", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                        Text(stringResource(R.string.quests_checklist_title), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        steps.forEach { st ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = st.completed,
                                    onCheckedChange = { viewModel.toggleChecklistStep(q, st.id) }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(st.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    val sub = buildString {
                                        append(st.confidence.name)
                                        if (st.note.isNotBlank()) append(" · ").append(st.note)
                                    }
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.markCompletedConfirmed(q)
                        detailQuestId = null
                    }) { Text(stringResource(R.string.quests_confirm_done_btn)) }
                },
                dismissButton = {
                    TextButton(onClick = { detailQuestId = null }) { Text(stringResource(R.string.action_close)) }
                }
            )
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

    // Add Quest Dialog with built-in Paste-to-Analyze Quest Requirement Analyzer
    if (showAddQuest) {
        var rawDesc by remember { mutableStateOf("") }
        var analyzeWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
        var analyzedSteps by remember { mutableStateOf<List<QuestRequirementStep>?>(null) }
        var title by remember { mutableStateOf("") }
        var game by remember { mutableStateOf("") }
        var pkg by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(QuestType.PLAY) }
        var platform by remember { mutableStateOf(QuestPlatform.ANDROID) }
        var mins by remember { mutableStateOf("15") }
        var orbsTxt by remember { mutableStateOf("500") }
        var days by remember { mutableStateOf("3") }
        AlertDialog(
            onDismissRequest = { showAddQuest = false },
            title = { Text(stringResource(R.string.quests_add_title)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = rawDesc,
                        onValueChange = { rawDesc = it },
                        label = { Text(stringResource(R.string.quests_paste_analyze_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PresenceOutlinedButton(
                        text = stringResource(R.string.quests_analyze_btn),
                        onClick = {
                            val proposal = QuestRequirementAnalyzer.analyzeDescription(rawDesc)
                            title = proposal.suggestedTitle
                            game = proposal.suggestedGame
                            type = proposal.suggestedType
                            platform = proposal.suggestedPlatform
                            mins = proposal.suggestedDurationMin.toString()
                            if (proposal.suggestedOrbs > 0) orbsTxt = proposal.suggestedOrbs.toString()
                            analyzedSteps = proposal.steps
                            analyzeWarnings = proposal.warnings
                        },
                        enabled = rawDesc.isNotBlank(),
                        compact = true
                    )
                    analyzeWarnings.forEach { w ->
                        Text(w, style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.auto_rule_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = game, onValueChange = { game = it }, label = { Text(stringResource(R.string.quests_game_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        QuestPlatform.entries.forEach { p ->
                            FilterChip(selected = platform == p, onClick = { platform = p }, label = { Text(p.label) })
                        }
                    }
                    if (platform == QuestPlatform.ANDROID) {
                        OutlinedTextField(
                            value = pkg,
                            onValueChange = { pkg = it },
                            label = { Text(stringResource(R.string.quests_package_optional)) },
                            placeholder = { Text("com.example.game") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        QuestType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = mins, onValueChange = { mins = it.filter { c -> c in '0'..'9' } }, label = { Text(stringResource(R.string.quests_min_label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = orbsTxt, onValueChange = { orbsTxt = it.filter { c -> c in '0'..'9' } }, label = { Text("Orbs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = days, onValueChange = { days = it.filter { c -> c in '0'..'9' } }, label = { Text(stringResource(R.string.quests_days_label)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addQuest(
                            title = title,
                            game = game,
                            type = type,
                            platform = platform,
                            packageName = pkg,
                            min = mins.toIntOrNull() ?: 15,
                            reward = "",
                            orbs = orbsTxt.toIntOrNull() ?: 0,
                            days = days.toIntOrNull() ?: 3,
                            notes = rawDesc,
                            checklist = analyzedSteps
                        )
                        showAddQuest = false
                    },
                    enabled = title.isNotBlank()
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAddQuest = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (showImportQuests) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportQuests = false },
            title = { Text(stringResource(R.string.lib_import_json)) },
            text = { OutlinedTextField(value = raw, onValueChange = { raw = it }, minLines = 4, maxLines = 8, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.importQuestsJson(raw)
                        showImportQuests = false
                    },
                    enabled = raw.isNotBlank()
                ) { Text(stringResource(R.string.lib_import_json)) }
            },
            dismissButton = { TextButton(onClick = { showImportQuests = false }) { Text(stringResource(R.string.action_cancel)) } }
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
            confirmButton = { TextButton(onClick = { viewModel.addWishlistItem(name, cost.toIntOrNull() ?: 0); showAddWish = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { showAddWish = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
