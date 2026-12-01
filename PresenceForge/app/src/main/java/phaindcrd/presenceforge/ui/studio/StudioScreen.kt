package phaindcrd.presenceforge.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.DiscordLimits
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.ui.preview.LivePreviewCard
import phaindcrd.presenceforge.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    onNavigateToSettings: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val a = state.activity
    val keeper = state.keeper
    val cust = state.userPrefs.customization

    val listState = rememberLazyListState()
    val isScrolledDown by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 48 }
    }
    var userPinnedExpanded by remember { mutableStateOf<Boolean?>(null) }
    val previewExpanded = userPinnedExpanded ?: !isScrolledDown

    var showExperimentalTypes by remember { mutableStateOf(a.type.experimental) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val livePulse = remember { Animatable(1f) }
    var prevStatus by remember { mutableStateOf(keeper.status) }
    LaunchedEffect(keeper.status) {
        if (!reduced && prevStatus != KeeperPublishStatus.LIVE && keeper.status == KeeperPublishStatus.LIVE) {
            livePulse.animateTo(1.02f, spring(stiffness = Spring.StiffnessMedium))
            livePulse.animateTo(1f, spring(stiffness = Spring.StiffnessLow))
        }
        prevStatus = keeper.status
    }

    Column(modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        GlassSurface(
            cornerDp = cust.clampedCornerDp,
            glassEnabled = cust.glassEnabled,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp).graphicsLayer { scaleX = livePulse.value; scaleY = livePulse.value }
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.toggle_show_presence), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val (statusText, dotColor) = when (keeper.status) {
                            KeeperPublishStatus.LIVE -> (
                                if (keeper.isSimulatedMode) stringResource(R.string.status_connected_simulated)
                                else stringResource(R.string.status_connected)
                            ) to semantic.success
                            KeeperPublishStatus.CONNECTING -> stringResource(R.string.status_connecting) to semantic.warning
                            KeeperPublishStatus.PUBLISHING -> stringResource(R.string.status_publishing) to semantic.warning
                            KeeperPublishStatus.CLEARING -> stringResource(R.string.status_clearing) to semantic.mutedText
                            KeeperPublishStatus.PAUSED -> stringResource(R.string.status_paused) to semantic.mutedText
                            KeeperPublishStatus.ERROR -> stringResource(R.string.status_error_prefix, keeper.statusMessage) to semantic.error
                            KeeperPublishStatus.OFF -> stringResource(R.string.status_disconnected) to semantic.mutedText
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = dotColor)
                            } else {
                                Box(Modifier.size(8.dp).background(dotColor, CircleShape))
                            }
                            Text(statusText, style = MaterialTheme.typography.bodySmall, color = dotColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Switch(checked = state.isRichPresenceOn, onCheckedChange = viewModel::onToggleRichPresence)
                }

                if (keeper.status == KeeperPublishStatus.LIVE && !keeper.isSimulatedMode) {
                    val user = keeper.connectedUser
                    val fallbackUsername = stringResource(R.string.fallback_username)
                    val accountLabel = user?.formattedLabel?.ifBlank { fallbackUsername } ?: fallbackUsername
                    Text(
                        text = stringResource(R.string.connected_account_label, accountLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (user != null) MaterialTheme.colorScheme.primary else semantic.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        LivePreviewCard(
            activity = a,
            isLive = keeper.status == KeeperPublishStatus.LIVE,
            hasUnpublishedEdits = state.hasUnpublishedEdits,
            connectedUser = keeper.connectedUser,
            customization = cust,
            expanded = previewExpanded,
            onToggleExpanded = { userPinnedExpanded = !previewExpanded },
            modifier = Modifier.padding(bottom = 6.dp)
        )

        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row {
                IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                    Icon(Icons.Rounded.Undo, contentDescription = stringResource(R.string.action_undo))
                }
                IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                    Icon(Icons.Rounded.Redo, contentDescription = stringResource(R.string.action_redo))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = { showSaveDialog = true }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(stringResource(R.string.action_save_preset))
                }
                OutlinedButton(onClick = { showResetDialog = true }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text(stringResource(R.string.action_reset))
                }
            }
        }

        state.validation.errors.firstOrNull()?.let { Text(it, color = semantic.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
        state.validation.warnings.firstOrNull()?.let { Text(it, color = semantic.warning, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
        state.statusBanner?.let { Text(it, color = semantic.mutedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }

        LazyColumn(state = listState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            item(key = "core_text") {
                CollapsibleSection(stringResource(R.string.section_core), cust.clampedCornerDp, initiallyExpanded = true) {
                    Text(stringResource(R.string.label_supported_types), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActivityType.entries.filter { !it.experimental }.forEach { t ->
                            FilterChip(selected = a.type == t, onClick = { viewModel.updateActivity { it.copy(type = t) } }, label = { Text(t.label) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(stringResource(R.string.label_experimental_types), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                        Switch(checked = showExperimentalTypes, onCheckedChange = { showExperimentalTypes = it })
                    }
                    AnimatedVisibility(visible = showExperimentalTypes) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActivityType.entries.filter { it.experimental }.forEach { t ->
                                    FilterChip(selected = a.type == t, onClick = { viewModel.updateActivity { it.copy(type = t) } }, label = { Text("${t.label} (exp)") })
                                }
                            }
                            Text(stringResource(R.string.hint_experimental_warning), style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                        }
                    }
                    CountedField(stringResource(R.string.field_name), a.name, DiscordLimits.NAME_MAX) { v -> viewModel.updateActivity { it.copy(name = v) } }
                    CountedField(stringResource(R.string.field_details), a.details, DiscordLimits.DETAILS_MAX) { v -> viewModel.updateActivity { it.copy(details = v) } }
                    CountedField(stringResource(R.string.field_state), a.state, DiscordLimits.STATE_MAX) { v -> viewModel.updateActivity { it.copy(state = v) } }
                    Text(stringResource(R.string.label_status_source), style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusDisplay.entries.forEach { sd ->
                            FilterChip(selected = a.statusDisplay == sd, onClick = { viewModel.updateActivity { it.copy(statusDisplay = sd) } }, label = { Text(sd.label) })
                        }
                    }
                }
            }
            item(key = "artwork") {
                CollapsibleSection(stringResource(R.string.section_artwork), cust.clampedCornerDp) {
                    Text(stringResource(R.string.hint_artwork), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    ClearableCountedField(stringResource(R.string.field_large_image), a.largeImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity { it.copy(largeImage = v) } }
                    CountedField(stringResource(R.string.field_large_text), a.largeText, DiscordLimits.ASSET_TEXT_MAX) { v -> viewModel.updateActivity { it.copy(largeText = v) } }
                    CountedField(stringResource(R.string.field_large_url), a.largeUrl, DiscordLimits.ASSET_URL_MAX) { v -> viewModel.updateActivity { it.copy(largeUrl = v) } }
                    ClearableCountedField(stringResource(R.string.field_small_image), a.smallImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity { it.copy(smallImage = v) } }
                    CountedField(stringResource(R.string.field_small_text), a.smallText, DiscordLimits.ASSET_TEXT_MAX) { v -> viewModel.updateActivity { it.copy(smallText = v) } }
                    CountedField(stringResource(R.string.field_small_url), a.smallUrl, DiscordLimits.ASSET_URL_MAX) { v -> viewModel.updateActivity { it.copy(smallUrl = v) } }
                    ClearableCountedField(stringResource(R.string.field_invite_cover), a.inviteCoverImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity { it.copy(inviteCoverImage = v) } }
                }
            }
            item(key = "urls_buttons") {
                CollapsibleSection(stringResource(R.string.section_links_buttons), cust.clampedCornerDp) {
                    CountedField(stringResource(R.string.field_details_url), a.detailsUrl, DiscordLimits.FIELD_URL_MAX) { v -> viewModel.updateActivity { it.copy(detailsUrl = v) } }
                    CountedField(stringResource(R.string.field_state_url), a.stateUrl, DiscordLimits.FIELD_URL_MAX) { v -> viewModel.updateActivity { it.copy(stateUrl = v) } }
                    Text(stringResource(R.string.hint_buttons_other_users), style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                    val b1 = a.buttons.getOrNull(0) ?: ActivityButtonModel()
                    val b2 = a.buttons.getOrNull(1) ?: ActivityButtonModel()
                    fun saveBtns(f: ActivityButtonModel, s: ActivityButtonModel) {
                        viewModel.updateActivity { it.copy(buttons = listOf(f, s).filter { b -> b.label.isNotBlank() || b.url.isNotBlank() }) }
                    }
                    CountedField(stringResource(R.string.field_btn1_label), b1.label, DiscordLimits.BUTTON_LABEL_MAX) { v -> saveBtns(b1.copy(label = v), b2) }
                    CountedField(stringResource(R.string.field_btn1_url), b1.url, DiscordLimits.BUTTON_URL_MAX) { v -> saveBtns(b1.copy(url = v), b2) }
                    CountedField(stringResource(R.string.field_btn2_label), b2.label, DiscordLimits.BUTTON_LABEL_MAX) { v -> saveBtns(b1, b2.copy(label = v)) }
                    CountedField(stringResource(R.string.field_btn2_url), b2.url, DiscordLimits.BUTTON_URL_MAX) { v -> saveBtns(b1, b2.copy(url = v)) }
                }
            }
            item(key = "timer") {
                CollapsibleSection(stringResource(R.string.section_timer), cust.clampedCornerDp) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeMode.entries.forEach { m -> FilterChip(selected = a.timeMode == m, onClick = { viewModel.updateActivity { it.copy(timeMode = m) } }, label = { Text(m.label) }) }
                    }
                    if (a.timeMode == TimeMode.COUNTDOWN_DURATION || a.timeMode == TimeMode.LOOPING || a.timeMode == TimeMode.START_AND_END) {
                        OutlinedTextField(
                            value = ((a.durationSec ?: 600L) / 60L).toString(),
                            onValueChange = { r -> viewModel.updateActivity { it.copy(durationSec = (r.filter { c -> c.isDigit() }.toLongOrNull() ?: 10L) * 60L) } },
                            label = { Text(stringResource(R.string.field_duration_min)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (a.timeMode == TimeMode.COUNT_UP_PAST || a.timeMode == TimeMode.START_AND_END) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(onClick = { viewModel.updateActivity { it.copy(startEpoch = System.currentTimeMillis() / 1000L - 1800L) } }, label = { Text("-30m") })
                            AssistChip(onClick = { viewModel.updateActivity { it.copy(startEpoch = System.currentTimeMillis() / 1000L - 3600L) } }, label = { Text("-1h") })
                        }
                        OutlinedTextField(
                            value = a.startEpoch?.toString().orEmpty(),
                            onValueChange = { r -> viewModel.updateActivity { it.copy(startEpoch = r.filter { c -> c.isDigit() }.toLongOrNull()) } },
                            label = { Text(stringResource(R.string.field_start_epoch)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (a.timeMode == TimeMode.COUNTDOWN_EXACT || a.timeMode == TimeMode.START_AND_END) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(onClick = { viewModel.updateActivity { it.copy(endEpoch = System.currentTimeMillis() / 1000L + 900L) } }, label = { Text("+15m") })
                            AssistChip(onClick = { viewModel.updateActivity { it.copy(endEpoch = System.currentTimeMillis() / 1000L + 3600L) } }, label = { Text("+1h") })
                        }
                        OutlinedTextField(
                            value = a.endEpoch?.toString().orEmpty(),
                            onValueChange = { r -> viewModel.updateActivity { it.copy(endEpoch = r.filter { c -> c.isDigit() }.toLongOrNull()) } },
                            label = { Text(stringResource(R.string.field_end_epoch)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            item(key = "party") {
                CollapsibleSection(stringResource(R.string.section_party), cust.clampedCornerDp) {
                    CountedField(stringResource(R.string.field_party_id), a.partyId, 128) { v -> viewModel.updateActivity { it.copy(partyId = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = a.partyCur?.toString().orEmpty(), onValueChange = { r -> viewModel.updateActivity { it.copy(partyCur = r.filter { c -> c.isDigit() }.toIntOrNull()) } }, label = { Text(stringResource(R.string.field_party_cur)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = a.partyMax?.toString().orEmpty(), onValueChange = { r -> viewModel.updateActivity { it.copy(partyMax = r.filter { c -> c.isDigit() }.toIntOrNull()) } }, label = { Text(stringResource(R.string.field_party_max)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartyPrivacy.entries.forEach { p ->
                            FilterChip(selected = a.partyPrivacy == p, onClick = { viewModel.updateActivity { it.copy(partyPrivacy = p) } }, label = { Text(p.label) })
                        }
                    }
                }
            }
        }

        val ctaInteraction = remember { MutableInteractionSource() }
        val btnText = when {
            state.isBusy -> stringResource(R.string.action_applying)
            keeper.status == KeeperPublishStatus.ERROR -> stringResource(R.string.action_retry)
            keeper.status == KeeperPublishStatus.LIVE && state.hasUnpublishedEdits -> stringResource(R.string.action_update_live)
            keeper.status == KeeperPublishStatus.LIVE -> stringResource(R.string.action_resend_live)
            else -> stringResource(R.string.action_apply)
        }
        Button(
            onClick = viewModel::applyPresence,
            enabled = !state.isBusy && state.validation.isValid,
            interactionSource = ctaInteraction,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (keeper.status == KeeperPublishStatus.ERROR) semantic.error else MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(50.dp).smoothPressScale(ctaInteraction)
        ) { Text(btnText, fontWeight = FontWeight.Bold) }
    }

    if (state.showMissingAppIdDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissMissingAppIdDialog,
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = semantic.warning) },
            title = { Text(stringResource(R.string.missing_appid_title)) },
            text = { Text(stringResource(R.string.missing_appid_body)) },
            confirmButton = {
                Button(onClick = { viewModel.dismissMissingAppIdDialog(); onNavigateToSettings() }) { Text(stringResource(R.string.action_go_to_settings)) }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissMissingAppIdDialog) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showSaveDialog) {
        var title by remember { mutableStateOf(a.name.ifBlank { "My Preset" }) }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.save_dialog_title)) },
            text = { OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.save_dialog_hint)) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.saveAsPreset(title); showSaveDialog = false }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_dialog_title)) },
            text = { Text(stringResource(R.string.reset_dialog_body)) },
            confirmButton = { TextButton(onClick = { viewModel.resetActivity(); showResetDialog = false }) { Text(stringResource(R.string.action_reset)) } },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun CollapsibleSection(title: String, cornerDp: Int, initiallyExpanded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val reduced = LocalReducedMotion.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    ThemedCard(cornerDp = cornerDp, modifier = if (reduced) Modifier else Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clippedClickable(shape = RoundedCornerShape(12.dp), role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = title)
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp), content = content)
        }
    }
}

@Composable
private fun CountedField(label: String, value: String, maxLen: Int, onValueChange: (String) -> Unit) {
    val semantic = LocalPresenceColors.current
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) },
        supportingText = { Text("${value.length} / $maxLen", color = if (value.length > maxLen) semantic.error else semantic.mutedText) },
        isError = value.length > maxLen, singleLine = true, modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ClearableCountedField(label: String, value: String, maxLen: Int, onValueChange: (String) -> Unit) {
    val semantic = LocalPresenceColors.current
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) { Icon(Icons.Rounded.Clear, contentDescription = "Clear $label") }
            }
        },
        supportingText = { Text("${value.length} / $maxLen", color = if (value.length > maxLen) semantic.error else semantic.mutedText) },
        isError = value.length > maxLen, singleLine = true, modifier = Modifier.fillMaxWidth()
    )
}
