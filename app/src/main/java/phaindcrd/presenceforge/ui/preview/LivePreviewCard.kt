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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import phaindcrd.presenceforge.domain.PreviewStatusBadge
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.ui.components.DiscordArtworkComposite
import phaindcrd.presenceforge.ui.components.DiscordArtworkSpec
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
    modifier: Modifier = Modifier,
    portalAssetUrls: Map<String, String> = emptyMap(),
    isPresetPreview: Boolean = false,
    keeperStatus: KeeperPublishStatus = if (isLive) KeeperPublishStatus.LIVE else KeeperPublishStatus.OFF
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
                .heightIn(min = 44.dp)
                .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) { onToggleExpanded() }
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ManagedAsyncImage(
                source = baseData.largeImageSource,
                contentDescription = baseData.largeTooltip.ifBlank { null },
                targetSizePx = 192,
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
                    StatusPill(
                        badge = when {
                            isPresetPreview -> PreviewStatusBadge.PRESET
                            keeperStatus == KeeperPublishStatus.LIVE && hasUnpublishedEdits -> PreviewStatusBadge.EDITED
                            keeperStatus == KeeperPublishStatus.LIVE -> PreviewStatusBadge.LIVE
                            keeperStatus == KeeperPublishStatus.CONNECTING ||
                                keeperStatus == KeeperPublishStatus.PUBLISHING ||
                                keeperStatus == KeeperPublishStatus.CLEARING -> PreviewStatusBadge.SYNCING
                            keeperStatus == KeeperPublishStatus.PAUSED -> PreviewStatusBadge.PAUSED
                            keeperStatus == KeeperPublishStatus.ERROR -> PreviewStatusBadge.ERROR
                            else -> PreviewStatusBadge.PREVIEW
                        }
                    )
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        PillSegmentRow(
                            items = listOf(
                                stringResource(R.string.preview_tab_popout),
                                stringResource(R.string.preview_tab_member),
                                stringResource(R.string.preview_tab_dm)
                            ),
                            selectedIndex = styleIdx,
                            onSelect = { styleIdx = it }
                        )
                    }
                    IconButton(onClick = { previewDarkOverride = !previewDark }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            if (previewDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.preview_toggle_mode_cd),
                            tint = semantic.mutedText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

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

                // Surface only actionable warnings (local-only artwork, cleartext URL, experimental types) to keep preview clean
                val localArtNote = if (baseData.hasLocalOnlyArtwork) stringResource(R.string.preview_note_local_artwork) else null
                val cleartextNote = if (baseData.hasCleartextImageUrl) stringResource(R.string.preview_note_cleartext_url) else null
                val localizedExperimentalNote = when (activity.type) {
                    ActivityType.STREAMING -> stringResource(R.string.preview_note_exp_streaming)
                    ActivityType.CUSTOM_STATUS -> stringResource(R.string.preview_note_exp_custom)
                    ActivityType.HANG_STATUS -> stringResource(R.string.preview_note_exp_hang)
                    else -> null
                }
                val warnings = listOfNotNull(localArtNote, cleartextNote, localizedExperimentalNote)
                if (warnings.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        warnings.forEach { note ->
                            Text(
                                text = "• $note",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(badge: PreviewStatusBadge) {
    val semantic = LocalPresenceColors.current
    val (label, color, showDot) = when (badge) {
        PreviewStatusBadge.PRESET -> Triple(stringResource(R.string.preview_badge_preset), MaterialTheme.colorScheme.primary, false)
        PreviewStatusBadge.LIVE -> Triple(stringResource(R.string.preview_badge_live), semantic.success, true)
        PreviewStatusBadge.EDITED -> Triple(stringResource(R.string.preview_badge_edited), semantic.warning, true)
        PreviewStatusBadge.SYNCING -> Triple(stringResource(R.string.status_publishing), MaterialTheme.colorScheme.primary, true)
        PreviewStatusBadge.PAUSED -> Triple(stringResource(R.string.status_paused), semantic.warning, false)
        PreviewStatusBadge.ERROR -> Triple(stringResource(R.string.notif_status_error), semantic.error, true)
        PreviewStatusBadge.PREVIEW -> Triple(stringResource(R.string.preview_badge_draft), semantic.mutedText, false)
    }
    PresenceStatusBadge(
        label = label,
        color = color,
        showDot = showDot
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
            Box(Modifier.size(28.dp)) {
                if (avatarUrl.isNotBlank()) {
                    ManagedAsyncImage(
                        source = avatarUrl,
                        contentDescription = userLabel,
                        targetSizePx = 192,
                        showLoadingSpinner = false,
                        modifier = Modifier.size(26.dp).align(Alignment.Center).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
                    )
                } else {
                    Box(Modifier.size(26.dp).align(Alignment.Center).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
                    }
                }
                Box(
                    Modifier
                        .size(11.dp)
                        .align(Alignment.BottomEnd)
                        .background(bg, CircleShape)
                        .padding(1.5.dp)
                        .background(Color(0xFF23A55A), CircleShape)
                )
            }
            Text(userLabel, color = tp, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
        Text(
            text = baseData.headerLine,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = ts,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DiscordArtworkComposite(
                largeSource = baseData.largeImageSource,
                largeContentDescription = baseData.largeTooltip.ifBlank { null },
                smallSource = baseData.smallImageSource,
                smallContentDescription = baseData.smallTooltip.ifBlank { null },
                ringColor = bg,
                spec = DiscordArtworkSpec.STUDIO_POPOUT,
                animate = true
            )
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
    val cleanStatus = remember(data.verb, data.compactSubject, prefix) {
        PresencePreviewFormatter.formatCompactStatusLine(
            verb = data.verb,
            compactSubject = data.compactSubject,
            onlinePrefix = prefix
        )
    }
    val styledStatus = remember(cleanStatus, prefix, textStyle) {
        val cleanOnline = prefix?.trim()?.trimEnd('·', '•', '-', ' ')?.trim().orEmpty()
        val activitySpan = SpanStyle(
            fontWeight = previewFontWeight(textStyle, FontWeight.Normal),
            fontStyle = previewFontStyle(textStyle),
            fontFamily = previewFontFamilyOverride(textStyle),
            letterSpacing = previewLetterSpacing(textStyle)
        )
        buildAnnotatedString {
            if (cleanOnline.isNotEmpty() && cleanStatus.startsWith("$cleanOnline · ")) {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                    append(cleanOnline)
                }
                append(" · ")
                withStyle(activitySpan) {
                    append(cleanStatus.removePrefix("$cleanOnline · "))
                }
            } else {
                withStyle(activitySpan) {
                    append(cleanStatus)
                }
            }
        }
    }
    val compactTextStyle = LocalTextStyle.current.copy(
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(bg).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(38.dp)) {
            val onlineColor = LocalPresenceColors.current.success
            if (avatarUrl.isNotBlank()) {
                ManagedAsyncImage(
                    source = avatarUrl,
                    contentDescription = userLabel,
                    targetSizePx = 192,
                    showLoadingSpinner = false,
                    modifier = Modifier.size(36.dp).align(Alignment.Center).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)
                )
            } else {
                Box(Modifier.size(36.dp).align(Alignment.Center).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Box(
                Modifier
                    .size(13.dp)
                    .align(Alignment.BottomEnd)
                    .background(bg, CircleShape)
                    .padding(2.dp)
                    .background(onlineColor, CircleShape)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = userLabel,
                color = tp,
                style = compactTextStyle,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = styledStatus,
                color = ts,
                style = compactTextStyle,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
