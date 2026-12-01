package phaindcrd.presenceforge.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
fun StudioScreen(viewModel: StudioViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val a = state.activity
    val keeper = state.keeper

    var previewExpanded by remember { mutableStateOf(false) }
    var showExperimentalTypes by remember { mutableStateOf(a.type.experimental) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp)
    ) {
        // 1. Compact Visibility Toggle + Live Status Header
        Surface(
            color = SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.toggle_show_presence), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val subColor = when (keeper.status) {
                        KeeperPublishStatus.LIVE -> SuccessGreen
                        KeeperPublishStatus.ERROR -> ErrorRed
                        KeeperPublishStatus.PUBLISHING -> WarningAmber
                        else -> MutedGrey
                    }
                    Text(keeper.statusMessage, style = MaterialTheme.typography.bodySmall, color = subColor, maxLines = 2)
                }
                if (keeper.status == KeeperPublishStatus.PUBLISHING) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                } else {
                    Switch(checked = state.isRichPresenceOn, onCheckedChange = viewModel::onToggleRichPresence)
                }
            }
        }

        // 2. Compact Collapsible Preview (collapsed by default so editor has maximum space)
        LivePreviewCard(
            activity = a,
            isLive = keeper.status == KeeperPublishStatus.LIVE,
            hasUnpublishedEdits = state.hasUnpublishedEdits,
            expanded = previewExpanded,
            onToggleExpanded = { previewExpanded = !previewExpanded },
            modifier = Modifier.padding(bottom = 6.dp)
        )

        // 3. Compact Action Row: Undo / Redo / Save to Presets / Reset
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row {
                IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                    Icon(Icons.Default.Undo, contentDescription = stringResource(R.string.action_undo))
                }
                IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                    Icon(Icons.Default.Redo, contentDescription = stringResource(R.string.action_redo))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = { showSaveDialog = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("Save Preset")
                }
                OutlinedButton(onClick = { showResetDialog = true }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("Reset")
                }
            }
        }

        // Validation / Feedback banners
        state.validation.errors.firstOrNull()?.let { Text(it, color = ErrorRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
        state.validation.warnings.firstOrNull()?.let { Text(it, color = WarningAmber, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
        state.statusBanner?.let { Text(it, color = MutedGrey, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }

        // 4. Scrollable Editor Form (Common fields at top, advanced collapsed)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item(key = "core_text") {
                CollapsibleSection("Core Activity & Text", initiallyExpanded = true) {
                    Text("Supported Activity Types", style = MaterialTheme.typography.labelMedium, color = MutedGrey)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActivityType.entries.filter { !it.experimental }.forEach { t ->
                            FilterChip(selected = a.type == t, onClick = { viewModel.updateActivity { it.copy(type = t) } }, label = { Text(t.label) })
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Experimental SDK types (limited)", style = MaterialTheme.typography.bodySmall, color = MutedGrey)
                        Switch(checked = showExperimentalTypes, onCheckedChange = { showExperimentalTypes = it })
                    }
                    AnimatedVisibility(visible = showExperimentalTypes) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActivityType.entries.filter { it.experimental }.forEach { t ->
                                    FilterChip(selected = a.type == t, onClick = { viewModel.updateActivity { it.copy(type = t) } }, label = { Text("${t.label} (exp)") })
                                }
                            }
                            Text(
                                "Note: Discord Social SDK has no stream_url field for Streaming, and RPC CustomStatus/HangStatus are not Discord account Custom Status or Voice Hang Status. Discord may ignore or coerce these types.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber
                            )
                        }
                    }

                    CountedField("Name (top line override)", a.name, DiscordLimits.NAME_MAX) { v -> viewModel.updateActivity { it.copy(name = v) } }
                    CountedField("Details (line 2, 2-128 chars)", a.details, DiscordLimits.DETAILS_MAX) { v -> viewModel.updateActivity { it.copy(details = v) } }
                    CountedField("State (line 3, 2-128 chars)", a.state, DiscordLimits.STATE_MAX) { v -> viewModel.updateActivity { it.copy(state = v) } }

                    Text("Status line source (member list)", style = MaterialTheme.typography.labelMedium, color = MutedGrey)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusDisplay.entries.forEach { sd ->
                            FilterChip(selected = a.statusDisplay == sd, onClick = { viewModel.updateActivity { it.copy(statusDisplay = sd) } }, label = { Text(sd.label) })
                        }
                    }
                }
            }

            item(key = "artwork") {
                CollapsibleSection("Artwork & Images", initiallyExpanded = false) {
                    Text(
                        "Use a lowercase Discord Developer Portal Art Asset key OR a public https:// image/GIF URL. App Icon/Cover fallback is configured in Discord Developer Portal.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedGrey
                    )
                    ClearableCountedField("Large Image (main square artwork)", a.largeImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity { it.copy(largeImage = v) } }
                    CountedField("Large Image Tooltip (hover text)", a.largeText, DiscordLimits.ASSET_TEXT_MAX) { v -> viewModel.updateActivity { it.copy(largeText = v) } }
                    CountedField("Large Image Click URL (https://)", a.largeUrl, DiscordLimits.ASSET_URL_MAX) { v -> viewModel.updateActivity { it.copy(largeUrl = v) } }

                    ClearableCountedField("Small Image (corner badge)", a.smallImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity { it.copy(smallImage = v) } }
                    CountedField("Small Image Tooltip (hover text)", a.smallText, DiscordLimits.ASSET_TEXT_MAX) { v -> viewModel.updateActivity { it.copy(smallText = v) } }
                    CountedField("Small Image Click URL (https://)", a.smallUrl, DiscordLimits.ASSET_URL_MAX) { v -> viewModel.updateActivity { it.copy(smallUrl = v) } }

                    ClearableCountedField("Invite Cover Banner (Game Invites only)", a.inviteCoverImage, DiscordLimits.ASSET_KEY_MAX) { v -> viewModel.updateActivity { it.copy(inviteCoverImage = v) } }
                }
            }

            item(key = "urls_buttons") {
                CollapsibleSection("Clickable Links & Buttons (Max 2)") {
                    CountedField("Details Click URL (https://)", a.detailsUrl, DiscordLimits.FIELD_URL_MAX) { v -> viewModel.updateActivity { it.copy(detailsUrl = v) } }
                    CountedField("State Click URL (https://)", a.stateUrl, DiscordLimits.FIELD_URL_MAX) { v -> viewModel.updateActivity { it.copy(stateUrl = v) } }
                    Text(stringResource(R.string.hint_buttons_other_users), style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                    val b1 = a.buttons.getOrNull(0) ?: ActivityButtonModel()
                    val b2 = a.buttons.getOrNull(1) ?: ActivityButtonModel()
                    fun saveBtns(f: ActivityButtonModel, s: ActivityButtonModel) {
                        viewModel.updateActivity { it.copy(buttons = listOf(f, s).filter { b -> b.label.isNotBlank() || b.url.isNotBlank() }) }
                    }
                    CountedField("Button 1 Label (1-32)", b1.label, DiscordLimits.BUTTON_LABEL_MAX) { v -> saveBtns(b1.copy(label = v), b2) }
                    CountedField("Button 1 URL (https://)", b1.url, DiscordLimits.BUTTON_URL_MAX) { v -> saveBtns(b1.copy(url = v), b2) }
                    CountedField("Button 2 Label (1-32)", b2.label, DiscordLimits.BUTTON_LABEL_MAX) { v -> saveBtns(b1, b2.copy(label = v)) }
                    CountedField("Button 2 URL (https://)", b2.url, DiscordLimits.BUTTON_URL_MAX) { v -> saveBtns(b1, b2.copy(url = v)) }
                }
            }

            item(key = "timer") {
                CollapsibleSection(stringResource(R.string.section_timer)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeMode.entries.forEach { m -> FilterChip(selected = a.timeMode == m, onClick = { viewModel.updateActivity { it.copy(timeMode = m) } }, label = { Text(m.label) }) }
                    }
                    if (a.timeMode == TimeMode.COUNTDOWN_DURATION || a.timeMode == TimeMode.LOOPING || a.timeMode == TimeMode.START_AND_END) {
                        OutlinedTextField(
                            value = ((a.durationSec ?: 600L) / 60L).toString(),
                            onValueChange = { r -> viewModel.updateActivity { it.copy(durationSec = (r.filter { c -> c.isDigit() }.toLongOrNull() ?: 10L) * 60L) } },
                            label = { Text("Duration (minutes)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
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
                            label = { Text("Start Unix Epoch (seconds)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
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
                            label = { Text("End Unix Epoch (seconds)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item(key = "party") {
                CollapsibleSection(stringResource(R.string.section_party)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = a.partyCur?.toString().orEmpty(), onValueChange = { r -> viewModel.updateActivity { it.copy(partyCur = r.filter { c -> c.isDigit() }.toIntOrNull()) } }, label = { Text("Current") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = a.partyMax?.toString().orEmpty(), onValueChange = { r -> viewModel.updateActivity { it.copy(partyMax = r.filter { c -> c.isDigit() }.toIntOrNull()) } }, label = { Text("Max") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartyPrivacy.entries.forEach { p ->
                            FilterChip(selected = a.partyPrivacy == p, onClick = { viewModel.updateActivity { it.copy(partyPrivacy = p) } }, label = { Text(p.label) })
                        }
                    }
                }
            }
        }

        // 5. Primary CTA: Apply to Discord
        val btnText = when {
            keeper.status == KeeperPublishStatus.PUBLISHING -> stringResource(R.string.action_applying)
            keeper.status == KeeperPublishStatus.ERROR -> stringResource(R.string.action_retry)
            keeper.status == KeeperPublishStatus.LIVE && state.hasUnpublishedEdits -> "Update Live Presence"
            keeper.status == KeeperPublishStatus.LIVE -> "Live · Re-send to Discord"
            else -> "Apply to Discord"
        }
        Button(
            onClick = viewModel::applyPresence,
            enabled = keeper.status != KeeperPublishStatus.PUBLISHING && state.validation.isValid,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (keeper.status == KeeperPublishStatus.ERROR) ErrorRed else MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(50.dp).smoothPressScale()
        ) { Text(btnText, fontWeight = FontWeight.Bold) }
    }

    if (showSaveDialog) {
        var title by remember { mutableStateOf(a.name.ifBlank { "My Preset" }) }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.save_dialog_title)) },
            text = { OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.save_dialog_hint)) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.saveAsPreset(title); showSaveDialog = false }) { Text(stringResource(R.string.save_dialog_confirm)) } },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.save_dialog_cancel)) } }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Editor?") },
            text = { Text("This clears all fields in the editor. Saved presets and your currently live Discord activity are not affected until you apply.") },
            confirmButton = { TextButton(onClick = { viewModel.resetActivity(); showResetDialog = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CollapsibleSection(title: String, initiallyExpanded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    DarkGreyCard(modifier = Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { expanded = !expanded }, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = title)
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp), content = content)
        }
    }
}

@Composable
private fun CountedField(label: String, value: String, maxLen: Int, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) },
        supportingText = { Text("${value.length} / $maxLen", color = if (value.length > maxLen) ErrorRed else MutedGrey) },
        isError = value.length > maxLen, singleLine = true, modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ClearableCountedField(label: String, value: String, maxLen: Int, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear $label")
                }
            }
        },
        supportingText = { Text("${value.length} / $maxLen", color = if (value.length > maxLen) ErrorRed else MutedGrey) },
        isError = value.length > maxLen,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
