package phaindcrd.presenceforge.ui.auto

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import phaindcrd.presenceforge.data.db.AutomationRuleEntity
import phaindcrd.presenceforge.data.db.PresetEntity
import phaindcrd.presenceforge.data.db.TriggerType
import phaindcrd.presenceforge.domain.ActivePresenceStateResolver
import phaindcrd.presenceforge.domain.AutoEngineStatus
import phaindcrd.presenceforge.domain.AutoPresenceRuleEngine
import phaindcrd.presenceforge.domain.FallbackPolicy
import phaindcrd.presenceforge.domain.PresenceScheduleSpec
import phaindcrd.presenceforge.domain.RuleStatusBadge
import phaindcrd.presenceforge.domain.ScheduleDay
import phaindcrd.presenceforge.service.AutomationCoordinator
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.PresenceOutlinedButton
import phaindcrd.presenceforge.ui.theme.PresencePrimaryButton
import phaindcrd.presenceforge.ui.theme.PresenceSecondaryButton
import phaindcrd.presenceforge.ui.theme.PresenceStatusBadge
import phaindcrd.presenceforge.ui.theme.ThemedCard
import kotlin.math.roundToLong

private fun autoEngineStatusRes(status: AutoEngineStatus): Int = when (status) {
    AutoEngineStatus.DISABLED -> R.string.auto_engine_status_disabled
    AutoEngineStatus.PAUSED_MANUAL_OVERRIDE -> R.string.auto_engine_status_paused_override
    AutoEngineStatus.ACTIVE_RULE -> R.string.auto_engine_status_active_rule
    AutoEngineStatus.ACTIVE_NOW_PLAYING -> R.string.auto_engine_status_now_playing
    AutoEngineStatus.ACTIVE_ROTATION -> R.string.auto_engine_status_rotation
    AutoEngineStatus.FALLBACK_APPLIED -> R.string.auto_engine_status_fallback_applied
    AutoEngineStatus.FALLBACK_CLEARED -> R.string.auto_engine_status_fallback_cleared
    AutoEngineStatus.WAITING_FOR_DATA -> R.string.auto_engine_status_waiting
    AutoEngineStatus.MISSING_PERMISSION -> R.string.auto_engine_status_missing_perm
    AutoEngineStatus.NO_MATCH_KEPT -> R.string.auto_engine_status_no_match
    AutoEngineStatus.INVALID_RULES_ONLY -> R.string.auto_engine_status_invalid_rules
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoScreen(viewModel: AutoViewModel = hiltViewModel()) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cfg by viewModel.config.collectAsStateWithLifecycle()
    val summary by viewModel.activeSummary.collectAsStateWithLifecycle()
    val decision by viewModel.decision.collectAsStateWithLifecycle()
    val manualOverride by viewModel.manualOverride.collectAsStateWithLifecycle()
    val executionHistory by viewModel.executionHistory.collectAsStateWithLifecycle()
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val vars by viewModel.liveVars.collectAsStateWithLifecycle()
    val ruleMessage by viewModel.ruleMessage.collectAsStateWithLifecycle()
    val keeper by PresenceKeeperService.snapshot.collectAsStateWithLifecycle()

    var showAdd by rememberSaveable { mutableStateOf(false) }
    var historyExpanded by rememberSaveable { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutomationRuleEntity?>(null) }
    var deletingRule by remember { mutableStateOf<AutomationRuleEntity?>(null) }
    var hasMediaAccess by remember { mutableStateOf(viewModel.hasMediaAccess()) }
    var hasUsageAccess by remember { mutableStateOf(viewModel.hasUsageAccess()) }
    var draftInterval by remember(cfg.rotationIntervalSec) { mutableFloatStateOf(cfg.rotationIntervalSec.toFloat()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMediaAccess = viewModel.hasMediaAccess()
                hasUsageAccess = viewModel.hasUsageAccess()
                viewModel.refreshVariables()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val presetById = remember(presets) { presets.associateBy { it.id } }
    val diagnosticByRuleId = remember(decision.ruleDiagnostics) {
        decision.ruleDiagnostics.associateBy { it.ruleId }
    }
    val overlappingScheduleIds = remember(rules) {
        PresenceScheduleSpec.detectOverlappingRuleIds(rules)
    }
    val hasTimeScheduleRules = remember(rules) {
        rules.any { it.triggerType == TriggerType.TIME_SCHEDULE.name }
    }

    LazyColumn(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item(key = "auto_engine") {
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.auto_engine_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                        val statusColor = when (decision.status) {
                            AutoEngineStatus.ACTIVE_RULE,
                            AutoEngineStatus.ACTIVE_NOW_PLAYING,
                            AutoEngineStatus.ACTIVE_ROTATION,
                            AutoEngineStatus.FALLBACK_APPLIED -> semantic.success
                            AutoEngineStatus.PAUSED_MANUAL_OVERRIDE,
                            AutoEngineStatus.MISSING_PERMISSION,
                            AutoEngineStatus.WAITING_FOR_DATA -> semantic.warning
                            AutoEngineStatus.INVALID_RULES_ONLY -> semantic.error
                            AutoEngineStatus.DISABLED,
                            AutoEngineStatus.NO_MATCH_KEPT,
                            AutoEngineStatus.FALLBACK_CLEARED -> semantic.mutedText
                        }
                        Text(
                            text = stringResource(R.string.auto_status_label, stringResource(autoEngineStatusRes(decision.status))),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                    Switch(checked = cfg.enabled, onCheckedChange = viewModel::setAutomationEnabled)
                }
                phaindcrd.presenceforge.ui.theme.MotionAwareAnimatedVisibility(visible = cfg.enabled && manualOverride.active) {
                    Surface(
                        color = semantic.warning.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.auto_override_active), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = semantic.warning)
                                if (manualOverride.reason.isNotBlank()) {
                                    Text(manualOverride.reason, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                }
                            }
                            PresencePrimaryButton(
                                text = stringResource(R.string.auto_override_resume),
                                onClick = viewModel::resumeAutomation,
                                compact = true
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PresenceOutlinedButton(text = stringResource(R.string.auto_evaluate_now), onClick = viewModel::runNow)
                    PresenceOutlinedButton(text = stringResource(R.string.auto_refresh_vars), onClick = viewModel::refreshVariables)
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.auto_live_vars, vars), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                ruleMessage?.let { err ->
                    Spacer(Modifier.height(4.dp))
                    Text(err, style = MaterialTheme.typography.labelSmall, color = semantic.error)
                }
            }
        }

        item(key = "auto_fallback") {
            ThemedCard {
                Text(stringResource(R.string.auto_fallback_title), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = cfg.fallbackPolicy == FallbackPolicy.KEEP_CURRENT,
                        onClick = { viewModel.setFallbackPolicy(FallbackPolicy.KEEP_CURRENT) },
                        label = { Text(stringResource(R.string.auto_fallback_keep)) }
                    )
                    FilterChip(
                        selected = cfg.fallbackPolicy == FallbackPolicy.APPLY_DEFAULT_PRESET,
                        onClick = { viewModel.setFallbackPolicy(FallbackPolicy.APPLY_DEFAULT_PRESET) },
                        label = { Text(stringResource(R.string.auto_fallback_preset)) }
                    )
                    FilterChip(
                        selected = cfg.fallbackPolicy == FallbackPolicy.CLEAR_PRESENCE,
                        onClick = { viewModel.setFallbackPolicy(FallbackPolicy.CLEAR_PRESENCE) },
                        label = { Text(stringResource(R.string.auto_fallback_clear)) }
                    )
                }
                Spacer(Modifier.height(4.dp))
                val descRes = when (cfg.fallbackPolicy) {
                    FallbackPolicy.KEEP_CURRENT -> R.string.auto_fallback_desc_keep
                    FallbackPolicy.APPLY_DEFAULT_PRESET -> R.string.auto_fallback_desc_preset
                    FallbackPolicy.CLEAR_PRESENCE -> R.string.auto_fallback_desc_clear
                }
                Text(stringResource(descRes), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                if (cfg.fallbackPolicy == FallbackPolicy.APPLY_DEFAULT_PRESET && presets.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        presets.forEach { p ->
                            FilterChip(
                                selected = cfg.fallbackPresetId == p.id,
                                onClick = { viewModel.setFallbackPreset(p.id) },
                                label = { Text(p.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "auto_now_playing") {
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.auto_now_playing_title), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(checked = cfg.nowPlayingEnabled, onCheckedChange = viewModel::setNowPlayingEnabled)
                }
                OutlinedTextField(value = cfg.nowPlayingDefaultImage, onValueChange = viewModel::setNowPlayingDefaultImage, label = { Text(stringResource(R.string.auto_fallback_image)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PresenceOutlinedButton(
                        text = stringResource(if (hasMediaAccess) R.string.auto_media_on else R.string.auto_grant_media),
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
                    )
                    PresenceOutlinedButton(
                        text = stringResource(if (hasUsageAccess) R.string.auto_usage_on else R.string.auto_grant_usage),
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
                    )
                }
            }
        }

        item(key = "auto_rotation") {
            ThemedCard {
                Text(stringResource(R.string.auto_rotation_title, draftInterval.roundToLong().toInt(), AutomationCoordinator.MIN_ROTATION_SEC.toInt()), fontWeight = FontWeight.SemiBold)
                Slider(
                    value = draftInterval,
                    onValueChange = { draftInterval = it },
                    onValueChangeFinished = { viewModel.setRotationInterval(draftInterval.roundToLong()) },
                    valueRange = AutomationCoordinator.MIN_ROTATION_SEC.toFloat()..600f
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { p -> FilterChip(selected = p.id in cfg.rotationPresetIds, onClick = { viewModel.togglePresetInRotation(p.id) }, label = { Text(p.title) }) }
                }
            }
        }

        item(key = "auto_rules_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.auto_rules_title, rules.size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    PresenceSecondaryButton(
                        text = stringResource(R.string.auto_add_rule),
                        onClick = { showAdd = true },
                        enabled = presets.isNotEmpty()
                    )
                }
                if (hasTimeScheduleRules) {
                    Text(
                        text = stringResource(R.string.auto_schedule_timing_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText
                    )
                }
            }
        }

        items(rules, key = { it.id }) { r ->
            val targetPreset = presetById[r.presetId]
            val diag = diagnosticByRuleId[r.id]
            val scheduleSpec = remember(r.triggerType, r.triggerParam) {
                if (r.triggerType == TriggerType.TIME_SCHEDULE.name) PresenceScheduleSpec.parse(r.triggerParam) else null
            }
            val nextTransition = remember(scheduleSpec, r.enabled, decision) {
                if (scheduleSpec != null && r.enabled) {
                    val nowMs = System.currentTimeMillis()
                    scheduleSpec.computeNextTransition(nowMs)?.let { t ->
                        t.becomingActive to PresenceScheduleSpec.formatTransitionLabel(t, nowMs)
                    }
                } else null
            }
            val hasOverlap = r.id in overlappingScheduleIds
            val ruleBadge = ActivePresenceStateResolver.resolveRuleBadge(r.id, decision, keeper)
            val isHighlighted = ruleBadge == RuleStatusBadge.PUBLISHED || ruleBadge == RuleStatusBadge.MATCHED_NOT_PUBLISHED
            val borderColor = when (ruleBadge) {
                RuleStatusBadge.PUBLISHED -> semantic.success
                RuleStatusBadge.MATCHED_NOT_PUBLISHED -> MaterialTheme.colorScheme.primary
                RuleStatusBadge.PAUSED_OVERRIDE -> semantic.warning
                RuleStatusBadge.NONE -> semantic.border
            }
            Surface(
                color = when (ruleBadge) {
                    RuleStatusBadge.PUBLISHED -> semantic.success.copy(alpha = 0.08f)
                    RuleStatusBadge.MATCHED_NOT_PUBLISHED -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                    else -> semantic.cardSurface
                },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(if (isHighlighted) 1.5.dp else 1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${r.title} (P${r.priority})", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                when (ruleBadge) {
                                    RuleStatusBadge.PUBLISHED -> PresenceStatusBadge(
                                        label = stringResource(R.string.auto_rule_published_badge),
                                        color = semantic.success,
                                        showDot = true
                                    )
                                    RuleStatusBadge.MATCHED_NOT_PUBLISHED -> PresenceStatusBadge(
                                        label = stringResource(R.string.auto_rule_matched_badge),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    RuleStatusBadge.PAUSED_OVERRIDE -> PresenceStatusBadge(
                                        label = stringResource(R.string.auto_rule_paused_badge),
                                        color = semantic.warning
                                    )
                                    RuleStatusBadge.NONE -> Unit
                                }
                                if (hasOverlap) {
                                    PresenceStatusBadge(
                                        label = stringResource(R.string.auto_schedule_overlap_badge),
                                        color = semantic.warning
                                    )
                                }
                            }
                            val triggerLine = if (scheduleSpec != null) {
                                "${scheduleSpec.formatDaysSummary()} · ${scheduleSpec.formatTimeRange()}"
                            } else {
                                "${r.triggerType} ${r.triggerParam}".trim()
                            }
                            Text(triggerLine, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            if (nextTransition != null) {
                                val (becomingActive, whenLabel) = nextTransition
                                Text(
                                    text = stringResource(
                                        if (becomingActive) R.string.auto_schedule_next_start else R.string.auto_schedule_next_end,
                                        whenLabel
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText
                                )
                            }
                            if (targetPreset != null) {
                                Text("→ ${targetPreset.title}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            } else {
                                Text(stringResource(R.string.auto_rule_invalid_preset), style = MaterialTheme.typography.labelSmall, color = semantic.error)
                            }
                            if (diag != null && (!diag.valid || diag.matched)) {
                                Text(diag.detail, style = MaterialTheme.typography.labelSmall, color = if (!diag.valid) semantic.error else semantic.success)
                            }
                        }
                        Switch(checked = r.enabled, onCheckedChange = { viewModel.toggleRule(r.id, it) })
                        IconButton(onClick = { editingRule = r }) { Icon(Icons.Rounded.Edit, stringResource(R.string.auto_edit_rule_title)) }
                        IconButton(onClick = { deletingRule = r }) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
                    }
                }
            }
        }

        item(key = "auto_execution_history") {
            val timeFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US) }
            ThemedCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.auto_history_title, executionHistory.size),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (executionHistory.isNotEmpty()) {
                        TextButton(onClick = viewModel::clearExecutionHistory) {
                            Text(stringResource(R.string.diag_clear_logs))
                        }
                    }
                    PresenceOutlinedButton(
                        text = stringResource(if (historyExpanded) R.string.action_close else R.string.auto_history_toggle),
                        onClick = { historyExpanded = !historyExpanded },
                        compact = true
                    )
                }
                phaindcrd.presenceforge.ui.theme.MotionAwareAnimatedVisibility(visible = historyExpanded) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (executionHistory.isEmpty()) {
                            Text(
                                text = stringResource(R.string.auto_history_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.mutedText
                            )
                        } else {
                            executionHistory.asReversed().take(15).forEach { rec ->
                                val (badgeRes, badgeColor) = when (rec.outcome) {
                                    phaindcrd.presenceforge.domain.SchedulerExecutionOutcome.SUCCEEDED -> R.string.auto_outcome_succeeded to semantic.success
                                    phaindcrd.presenceforge.domain.SchedulerExecutionOutcome.UNVERIFIED -> R.string.auto_outcome_unverified to MaterialTheme.colorScheme.primary
                                    phaindcrd.presenceforge.domain.SchedulerExecutionOutcome.SKIPPED -> R.string.auto_outcome_skipped to semantic.warning
                                    phaindcrd.presenceforge.domain.SchedulerExecutionOutcome.FAILED -> R.string.auto_outcome_failed to semantic.error
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "${timeFmt.format(java.util.Date(rec.timestampMs))} · ${rec.ruleTitle.ifBlank { stringResource(R.string.auto_engine_title) }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = rec.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.mutedText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    PresenceStatusBadge(label = stringResource(badgeRes), color = badgeColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd && presets.isNotEmpty()) {
        RuleEditorDialog(
            dialogTitle = stringResource(R.string.auto_new_rule_title),
            initialRule = null,
            presets = presets,
            onDismiss = { showAdd = false },
            onSave = { title, trig, param, pid, prio ->
                if (viewModel.saveRule(0L, title, trig, param, pid, prio, enabled = true)) {
                    showAdd = false
                }
            }
        )
    }

    editingRule?.let { existing ->
        if (presets.isNotEmpty()) {
            RuleEditorDialog(
                dialogTitle = stringResource(R.string.auto_edit_rule_title),
                initialRule = existing,
                presets = presets,
                onDismiss = { editingRule = null },
                onSave = { title, trig, param, pid, prio ->
                    if (viewModel.saveRule(existing.id, title, trig, param, pid, prio, enabled = existing.enabled)) {
                        editingRule = null
                    }
                }
            )
        }
    }

    deletingRule?.let { rule ->
        AlertDialog(
            onDismissRequest = { deletingRule = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.auto_delete_rule_confirm, rule.title)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRule(rule.id)
                    deletingRule = null
                }) { Text(stringResource(R.string.action_delete), color = semantic.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingRule = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorDialog(
    dialogTitle: String,
    initialRule: AutomationRuleEntity?,
    presets: List<PresetEntity>,
    onDismiss: () -> Unit,
    onSave: (String, TriggerType, String, Long, Int) -> Unit
) {
    val semantic = LocalPresenceColors.current
    val initTrigger = remember(initialRule) {
        initialRule?.let { runCatching { TriggerType.valueOf(it.triggerType) }.getOrNull() } ?: TriggerType.TIME_SCHEDULE
    }
    val initialSchedule = remember(initialRule) {
        if (initTrigger == TriggerType.TIME_SCHEDULE) {
            initialRule?.triggerParam?.let(PresenceScheduleSpec::parse)
        } else null
    }
    var title by remember(initialRule) { mutableStateOf(initialRule?.title.orEmpty()) }
    var trig by remember(initialRule) { mutableStateOf(initTrigger) }
    var selectedDays by remember(initialRule) {
        mutableStateOf(initialSchedule?.days ?: ScheduleDay.ALL)
    }
    var param by remember(initialRule) {
        mutableStateOf(
            when {
                initTrigger == TriggerType.TIME_SCHEDULE -> initialSchedule?.formatTimeRange() ?: "22:00-06:00"
                else -> initialRule?.triggerParam.orEmpty()
            }
        )
    }
    var pid by remember(initialRule, presets) {
        mutableLongStateOf(
            initialRule?.presetId?.takeIf { id -> presets.any { it.id == id } } ?: presets.first().id
        )
    }
    var prio by remember(initialRule) { mutableStateOf((initialRule?.priority ?: 10).toString()) }

    val effectiveParam = remember(trig, param, selectedDays) {
        when (trig) {
            TriggerType.TIME_SCHEDULE -> {
                val range = param.trim()
                val parsedRange = PresenceScheduleSpec.parse(range)
                if (parsedRange != null && selectedDays.isNotEmpty()) {
                    parsedRange.copy(days = selectedDays).formatParam()
                } else {
                    range
                }
            }
            TriggerType.FOREGROUND_APP -> param.trim()
            else -> ""
        }
    }

    val draftValidation = remember(title, trig, effectiveParam, selectedDays, pid, prio, presets) {
        if (trig == TriggerType.TIME_SCHEDULE && selectedDays.isEmpty()) {
            return@remember phaindcrd.presenceforge.domain.RuleValidationIssue("NO_DAYS_SELECTED", "Select at least one day of the week")
        }
        val candidate = AutomationRuleEntity(
            id = initialRule?.id ?: 0L,
            title = title.ifBlank { trig.label },
            triggerType = trig.name,
            triggerParam = effectiveParam,
            presetId = pid,
            priority = prio.toIntOrNull() ?: 10
        )
        AutoPresenceRuleEngine.validateRule(candidate, presets.map { it.id }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.auto_rule_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TriggerType.entries.forEach { t ->
                        FilterChip(
                            selected = trig == t,
                            onClick = {
                                trig = t
                                param = when (t) {
                                    TriggerType.TIME_SCHEDULE -> PresenceScheduleSpec.parse(param)?.formatTimeRange() ?: "22:00-06:00"
                                    TriggerType.FOREGROUND_APP -> if (param.contains(':')) "" else param
                                    else -> ""
                                }
                            },
                            label = { Text(t.label) }
                        )
                    }
                }
                if (trig == TriggerType.TIME_SCHEDULE) {
                    Text(
                        text = stringResource(R.string.auto_schedule_days_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ScheduleDay.entries.forEach { day ->
                            val isSelected = day in selectedDays
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedDays = if (isSelected) selectedDays - day else selectedDays + day
                                },
                                label = { Text(day.shortLabel) }
                            )
                        }
                    }
                }
                if (trig == TriggerType.TIME_SCHEDULE || trig == TriggerType.FOREGROUND_APP) {
                    OutlinedTextField(
                        value = param,
                        onValueChange = { param = it },
                        label = { Text(if (trig == TriggerType.TIME_SCHEDULE) "HH:MM-HH:MM" else stringResource(R.string.about_package_label)) },
                        placeholder = { Text(if (trig == TriggerType.TIME_SCHEDULE) "22:00-06:00" else "com.spotify.music") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    presets.forEach { p ->
                        FilterChip(selected = pid == p.id, onClick = { pid = p.id }, label = { Text(p.title, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                    }
                }
                OutlinedTextField(
                    value = prio,
                    onValueChange = { prio = it.filter { c -> c in '0'..'9' }.take(4) },
                    label = { Text(stringResource(R.string.auto_rule_priority)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                draftValidation?.let { issue ->
                    Text(issue.message, color = semantic.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, trig, effectiveParam, pid, prio.toIntOrNull() ?: 10) },
                enabled = draftValidation == null
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
