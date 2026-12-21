package phaindcrd.presenceforge.ui.preview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
    val reduced = LocalReducedMotion.current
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

    ThemedCard(
        modifier = modifier.then(if (reduced) Modifier else Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)))
    ) {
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

        AnimatedVisibility(visible = expanded) {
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
                            textStyle = textStyle,
                            bg = discordInnerBg,
                            tp = discordTextPrimary,
                            ts = discordTextSecondary
                        )
                        1 -> CompactRowPreview(
                            data = baseData,
                            userLabel = previewUserName,
                            textStyle = textStyle,
                            prefix = null,
                            bg = discordInnerBg,
                            tp = discordTextPrimary,
                            ts = discordTextSecondary
                        )
                        else -> CompactRowPreview(
                            data = baseData,
                            userLabel = previewUserName,
                            textStyle = textStyle,
                            prefix = "Online · ",
                            bg = discordInnerBg,
                            tp = discordTextPrimary,
                            ts = discordTextSecondary
                        )
                    }
                }

                // Transparent preview notices (tooltips, local-only artwork, experimental types)
                val notes = remember(baseData) {
                    buildList {
                        if (baseData.largeTooltip.isNotEmpty() || baseData.smallTooltip.isNotEmpty()) {
                            val parts = listOfNotNull(
                                baseData.largeTooltip.takeIf { it.isNotEmpty() }?.let { "Large: $it" },
                                baseData.smallTooltip.takeIf { it.isNotEmpty() }?.let { "Small: $it" }
                            )
                            add("Tooltips · ${parts.joinToString(" · ")}")
                        }
                        if (baseData.hasInviteCover) {
                            add("Invite cover configured (shown on Discord invites, not profile popout)")
                        }
                        if (baseData.hasLocalOnlyArtwork) {
                            add("Local image shown in app preview only; upload to https:// or Discord Portal for Discord.")
                        }
                        if (baseData.hasCleartextImageUrl) {
                            add("http:// artwork URLs are blocked in app preview; prefer https://.")
                        }
                        baseData.experimentalNote?.let { add(it) }
                    }
                }
                if (notes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        notes.forEach { note ->
                            Text(
                                text = "• $note",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (baseData.hasLocalOnlyArtwork || baseData.hasCleartextImageUrl || baseData.experimentalNote != null) {
                                    semantic.warning
                                } else {
                                    semantic.mutedText
                                }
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        if (!isPresetPreview && isLive && !hasUnpublishedEdits) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LivePopoutPreview(
    activity: ActivityModel,
    baseData: PresencePreviewData,
    sessionStartSec: Long,
    userLabel: String,
    textStyle: PresenceTextStyle,
    bg: Color,
    tp: Color,
    ts: Color
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowSec by remember(activity.timeMode, sessionStartSec) {
        mutableLongStateOf(System.currentTimeMillis() / 1000L)
    }

    LaunchedEffect(activity.timeMode, lifecycleOwner) {
        if (activity.timeMode == TimeMode.NONE) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            nowSec = System.currentTimeMillis() / 1000L
            while (true) {
                delay(1000L)
                nowSec = System.currentTimeMillis() / 1000L
            }
        }
    }

    val timer = remember(activity, nowSec, sessionStartSec) {
        PresencePreviewFormatter.computeTimer(activity, nowSec, sessionStartSec)
    }
    val progress = remember(activity, nowSec, sessionStartSec) {
        PresencePreviewFormatter.computeProgress(activity, nowSec, sessionStartSec)
    }

    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(bg).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(26.dp)) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(15.dp))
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
                if (timer != null) Text(timer, color = ts, fontSize = 11.sp)
            }
        }
        if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.extraSmall))
        }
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
            Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Box(Modifier.size(11.dp).align(Alignment.BottomEnd).clip(CircleShape).background(Color(0xFF23A55A)).border(2.dp, bg, CircleShape))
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
