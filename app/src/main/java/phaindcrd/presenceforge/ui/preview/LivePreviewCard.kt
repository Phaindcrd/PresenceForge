package phaindcrd.presenceforge.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.domain.PresenceTextStyle
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.ui.components.ManagedAsyncImage
import phaindcrd.presenceforge.ui.theme.*

@Composable
fun LivePreviewCard(
    activity: ActivityModel,
    isLive: Boolean,
    hasUnpublishedEdits: Boolean,
    connectedUser: ConnectedDiscordUser?,
    customization: CustomizationPrefs,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    portalAssetUrls: Map<String, String> = emptyMap(),
    isPresetPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    val semantic = LocalPresenceColors.current
    var styleIdx by rememberSaveable { mutableIntStateOf(0) }
    var previewDarkOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val previewDark = previewDarkOverride ?: semantic.isDark

    val textStyle = customization.previewTextStyle
    val discordOuterBg = if (previewDark) Color(0xFF1E1F22) else Color(0xFFF2F3F5)
    val discordInnerBg = if (previewDark) Color(0xFF2B2D31) else Color(0xFFFFFFFF)
    val discordTextPrimary = if (previewDark) Color(0xFFF2F3F5) else Color(0xFF060607)
    val discordTextSecondary = if (previewDark) Color(0xFFB5BAC1) else Color(0xFF4E5058)

    val fallbackUsername = stringResource(R.string.fallback_username)
    val previewUserName = connectedUser?.displayName?.ifBlank { connectedUser.username }?.ifBlank { fallbackUsername }
        ?: fallbackUsername

    val sessionStartSec = remember(activity.timeMode, activity.durationSec) { System.currentTimeMillis() / 1000L }
    val baseData = remember(activity, portalAssetUrls, textStyle, sessionStartSec) {
        PresencePreviewFormatter.format(
            activity = activity,
            portalAssetUrls = portalAssetUrls,
            textStyle = textStyle,
            nowSec = sessionStartSec,
            sessionStartSec = sessionStartSec
        )
    }

    ThemedCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { onToggleExpanded() }
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ManagedAsyncImage(
                source = baseData.largeImageSource,
                contentDescription = baseData.largeTooltip.ifBlank { null },
                targetSizePx = 128,
                modifier = Modifier.size(34.dp).clip(MaterialTheme.shapes.small)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${baseData.verb} ${baseData.title}".trim(),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = previewFontWeight(textStyle, FontWeight.SemiBold),
                        fontStyle = previewFontStyle(textStyle),
                        fontFamily = previewFontFamilyOverride(textStyle),
                        letterSpacing = previewLetterSpacing(textStyle),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(isLive = isLive, hasUnpublishedEdits = hasUnpublishedEdits, isPresetPreview = isPresetPreview)
                }
                Text(
                    text = if (!baseData.isEmpty) {
                        baseData.details.ifBlank {
                            baseData.stateWithParty.ifBlank { stringResource(R.string.preview_approx_label) }
                        }
                    } else {
                        stringResource(R.string.preview_empty_hint)
                    },
                    color = semantic.mutedText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = stringResource(if (expanded) R.string.preview_collapse_cd else R.string.preview_expand_cd),
                tint = semantic.mutedText
            )
        }

        MotionAwareAnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.preview_approx_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { previewDarkOverride = !previewDark }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            if (previewDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.preview_toggle_mode_cd),
                            tint = semantic.mutedText
                        )
                    }
                }

                PillSegmentRow(
                    items = listOf(
                        stringResource(R.string.preview_tab_popout),
                        stringResource(R.string.preview_tab_member),
                        stringResource(R.string.preview_tab_dm)
                    ),
                    selectedIndex = styleIdx,
                    onSelect = { styleIdx = it }
                )

                val previewAvatarUrl = connectedUser?.avatarUrl.orEmpty()
                val onlinePrefix = stringResource(R.string.preview_online_prefix)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(discordOuterBg)
                        .padding(10.dp)
                ) {
                    when (styleIdx) {
                        0 -> LivePopoutPreview(
                            activity = activity,
                            baseData = baseData,
                            sessionStartSec = sessionStartSec,
                            userLabel = previewUserName,
                            avatarUrl = previewAvatarUrl,
                            textStyle = textStyle,
                            bg = discordInnerBg,
                            tp = discordTextPrimary,
                            ts = discordTextSecondary
                        )
                        1 -> CompactRowPreview(
                            data = baseData,
                            userLabel = previewUserName,
                            avatarUrl = previewAvatarUrl,
                            textStyle = textStyle,
                            prefix = null,
                            bg = discordInnerBg,
                            tp = discordTextPrimary,
                            ts = discordTextSecondary
                        )
                        else -> CompactRowPreview(
                            data = baseData,
                            userLabel = previewUserName,
                            avatarUrl = previewAvatarUrl,
                            textStyle = textStyle,
                            prefix = onlinePrefix,
                            bg = discordInnerBg,
                            tp = discordTextPrimary,
                            ts = discordTextSecondary
                        )
                    }
                }

                // Transparent preview notices (localized tooltips, local-only artwork, experimental types)
                val largeNote = baseData.largeTooltip.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.preview_note_large, it) }
                val smallNote = baseData.smallTooltip.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.preview_note_small, it) }
                val tooltipLine = listOfNotNull(largeNote, smallNote)
                    .takeIf { it.isNotEmpty() }
                    ?.let { stringResource(R.string.preview_note_tooltips, it.joinToString(" · ")) }
                val inviteCoverNote = if (baseData.hasInviteCover) stringResource(R.string.preview_note_invite_cover) else null
                val localArtNote = if (baseData.hasLocalOnlyArtwork) stringResource(R.string.preview_note_local_artwork) else null
                val cleartextNote = if (baseData.hasCleartextImageUrl) stringResource(R.string.preview_note_cleartext_url) else null
                val localizedExperimentalNote = when (activity.type) {
                    ActivityType.STREAMING -> stringResource(R.string.preview_note_exp_streaming)
                    ActivityType.CUSTOM_STATUS -> stringResource(R.string.preview_note_exp_custom)
                    ActivityType.HANG_STATUS -> stringResource(R.string.preview_note_exp_hang)
                    else -> null
                }
                val notes = listOfNotNull(
                    tooltipLine?.let { it to false },
                    inviteCoverNote?.let { it to false },
                    localArtNote?.let { it to true },
                    cleartextNote?.let { it to true },
                    localizedExperimentalNote?.let { it to true }
                )
                if (notes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        notes.forEach { (note, isWarning) ->
                            Text(
                                text = "• $note",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isWarning) semantic.warning else semantic.mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(isLive: Boolean, hasUnpublishedEdits: Boolean, isPresetPreview: Boolean = false) {
    val semantic = LocalPresenceColors.current
    val label = when {
        isPresetPreview -> stringResource(R.string.preview_badge_preset)
        isLive && hasUnpublishedEdits -> stringResource(R.string.preview_badge_edited)
        isLive -> stringResource(R.string.preview_badge_live)
        else -> stringResource(R.string.preview_badge_draft)
    }
    val color = when {
        isPresetPreview -> MaterialTheme.colorScheme.primary
        isLive && hasUnpublishedEdits -> semantic.warning
        isLive -> semantic.success
        else -> semantic.mutedText
    }
    PresenceStatusBadge(
        label = label,
        color = color,
        showDot = !isPresetPreview && isLive && !hasUnpublishedEdits
    )
}

@Composable
private fun rememberLifecycleTimerEpoch(timeMode: TimeMode, sessionStartSec: Long): State<Long> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val nowSec = remember(timeMode, sessionStartSec) {
        mutableLongStateOf(System.currentTimeMillis() / 1000L)
    }
    LaunchedEffect(timeMode, lifecycleOwner) {
        if (timeMode == TimeMode.NONE) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            nowSec.longValue = System.currentTimeMillis() / 1000L
            while (true) {
                delay(1000L)
                nowSec.longValue = System.currentTimeMillis() / 1000L
            }
        }
    }
    return nowSec
}

@Composable
private fun LivePopoutTimerText(
    activity: ActivityModel,
    sessionStartSec: Long,
    color: Color
) {
    if (activity.timeMode == TimeMode.NONE) return
    val nowSec by rememberLifecycleTimerEpoch(activity.timeMode, sessionStartSec)
    val timer = remember(activity, nowSec, sessionStartSec) {
        PresencePreviewFormatter.computeTimer(activity, nowSec, sessionStartSec)
    }
    if (timer != null) {
        Text(timer, color = color, fontSize = 11.sp)
    }
}

@Composable
private fun LivePopoutProgressBar(
    activity: ActivityModel,
    sessionStartSec: Long
) {
    if (activity.timeMode != TimeMode.START_AND_END) return
    val nowSec by rememberLifecycleTimerEpoch(activity.timeMode, sessionStartSec)
    val progress = remember(activity, nowSec, sessionStartSec) {
        PresencePreviewFormatter.computeProgress(activity, nowSec, sessionStartSec)
    }
    if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.extraSmall)
        )
    }
}

@Composable
private fun LivePopoutPreview(
    activity: ActivityModel,
    baseData: PresencePreviewData,
    sessionStartSec: Long,
    userLabel: String,
    avatarUrl: String,
    textStyle: PresenceTextStyle,
    bg: Color,
    tp: Color,
    ts: Color
) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(bg).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(26.dp)) {
                if (avatarUrl.isNotBlank()) {
                    ManagedAsyncImage(
                        source = avatarUrl,
                        contentDescription = userLabel,
                        targetSizePx = 96,
                        modifier = Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
                    )
                } else {
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
                    }
                }
                Box(Modifier.size(9.dp).align(Alignment.BottomEnd).clip(CircleShape).background(Color(0xFF23A55A)).border(1.5.dp, bg, CircleShape))
            }
            Text(userLabel, color = tp, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
        Text(
            text = baseData.headerLine,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = ts,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(58.dp)) {
                ManagedAsyncImage(
                    source = baseData.largeImageSource,
                    contentDescription = baseData.largeTooltip.ifBlank { null },
                    targetSizePx = 192,
                    modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.small)
                )
                if (baseData.smallImageSource.isNotBlank()) {
                    ManagedAsyncImage(
                        source = baseData.smallImageSource,
                        contentDescription = baseData.smallTooltip.ifBlank { null },
                        targetSizePx = 96,
                        modifier = Modifier.size(21.dp).align(Alignment.BottomEnd).clip(CircleShape).background(bg).border(2.dp, bg, CircleShape)
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = baseData.title, color = tp,
                    fontWeight = previewFontWeight(textStyle, FontWeight.SemiBold),
                    fontStyle = previewFontStyle(textStyle),
                    fontFamily = previewFontFamilyOverride(textStyle),
                    letterSpacing = previewLetterSpacing(textStyle),
                    fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (baseData.details.isNotBlank()) {
                    Text(
                        text = baseData.details, color = ts,
                        fontWeight = previewFontWeight(textStyle, FontWeight.Normal),
                        fontStyle = previewFontStyle(textStyle),
                        fontFamily = previewFontFamilyOverride(textStyle),
                        letterSpacing = previewLetterSpacing(textStyle),
                        fontSize = 12.sp,
                        textDecoration = if (baseData.detailsHasLink) TextDecoration.Underline else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (baseData.stateWithParty.isNotBlank()) {
                    Text(
                        text = baseData.stateWithParty, color = ts,
                        fontWeight = previewFontWeight(textStyle, FontWeight.Normal),
                        fontStyle = previewFontStyle(textStyle),
                        fontFamily = previewFontFamilyOverride(textStyle),
                        letterSpacing = previewLetterSpacing(textStyle),
                        fontSize = 12.sp,
                        textDecoration = if (baseData.stateHasLink) TextDecoration.Underline else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                LivePopoutTimerText(activity = activity, sessionStartSec = sessionStartSec, color = ts)
            }
        }
        LivePopoutProgressBar(activity = activity, sessionStartSec = sessionStartSec)
        baseData.buttons.forEach { btnLabel ->
            Box(
                modifier = Modifier.fillMaxWidth().height(32.dp).clip(MaterialTheme.shapes.extraSmall).background(Color(0xFF4E5058).copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Text(btnLabel, color = tp, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CompactRowPreview(
    data: PresencePreviewData,
    userLabel: String,
    avatarUrl: String,
    textStyle: PresenceTextStyle,
    prefix: String?,
    bg: Color,
    tp: Color,
    ts: Color
) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(bg).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(36.dp)) {
            val onlineColor = LocalPresenceColors.current.success
            if (avatarUrl.isNotBlank()) {
                ManagedAsyncImage(
                    source = avatarUrl,
                    contentDescription = userLabel,
                    targetSizePx = 128,
                    modifier = Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
                )
            } else {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Box(Modifier.size(11.dp).align(Alignment.BottomEnd).clip(CircleShape).background(onlineColor).border(2.dp, bg, CircleShape))
        }
        Column(Modifier.weight(1f)) {
            Text(userLabel, color = tp, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = "${prefix.orEmpty()}${data.verb} ${data.compactSubject}".trim(),
                color = ts,
                fontWeight = previewFontWeight(textStyle, FontWeight.Normal),
                fontStyle = previewFontStyle(textStyle),
                fontFamily = previewFontFamilyOverride(textStyle),
                letterSpacing = previewLetterSpacing(textStyle),
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun previewFontWeight(style: PresenceTextStyle, defaultWeight: FontWeight): FontWeight = when (style) {
    PresenceTextStyle.LIGHT -> FontWeight.Light
    PresenceTextStyle.REGULAR -> FontWeight.Normal
    PresenceTextStyle.MEDIUM -> FontWeight.Medium
    PresenceTextStyle.SEMIBOLD -> FontWeight.SemiBold
    PresenceTextStyle.BOLD -> FontWeight.Bold
    else -> defaultWeight
}

fun previewFontStyle(style: PresenceTextStyle): FontStyle =
    if (style == PresenceTextStyle.ITALIC) FontStyle.Italic else FontStyle.Normal

fun previewFontFamilyOverride(style: PresenceTextStyle): FontFamily? =
    if (style == PresenceTextStyle.MONOSPACE) FontFamily.Monospace else null

fun previewLetterSpacing(style: PresenceTextStyle): TextUnit = when (style) {
    PresenceTextStyle.COMPACT -> (-0.4).sp
    PresenceTextStyle.SPACED -> 1.8.sp
    else -> TextUnit.Unspecified
}
