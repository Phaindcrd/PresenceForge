package phaindcrd.presenceforge.ui.preview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.data.prefs.PreviewDensity
import phaindcrd.presenceforge.engine.*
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
    modifier: Modifier = Modifier
) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    var styleIdx by remember { mutableIntStateOf(0) }
    var previewDarkOverride by remember { mutableStateOf<Boolean?>(null) }
    val previewDark = previewDarkOverride ?: semantic.isDark

    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    val sessionStartSec = remember(activity.timeMode, activity.durationSec) { System.currentTimeMillis() / 1000L }

    LaunchedEffect(expanded, activity.timeMode) {
        if (!expanded || activity.timeMode == TimeMode.NONE) return@LaunchedEffect
        nowSec = System.currentTimeMillis() / 1000L
        while (true) {
            delay(1000L)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }

    val scale = customization.clampedScale
    val padDp = when (customization.density) {
        PreviewDensity.COMPACT -> 8.dp
        PreviewDensity.STANDARD -> 12.dp
        PreviewDensity.COZY -> 15.dp
    }

    val discordOuterBg = if (previewDark) Color(0xFF1E1F22) else Color(0xFFF2F3F5)
    val discordInnerBg = if (previewDark) Color(0xFF2B2D31) else Color(0xFFFFFFFF)
    val discordTextPrimary = if (previewDark) Color(0xFFF2F3F5) else Color(0xFF060607)
    val discordTextSecondary = if (previewDark) Color(0xFFB5BAC1) else Color(0xFF4E5058)

    val hasAnyContent = activity.name.isNotBlank() || activity.details.isNotBlank() || activity.state.isNotBlank()
    val displayTitle = activity.name.ifBlank { "PresenceForge" }

    GlassSurface(
        cornerDp = customization.clampedCornerDp,
        glassEnabled = customization.glassEnabled,
        modifier = modifier.then(if (reduced) Modifier else Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clickable { onToggleExpanded() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AssetThumb(
                    source = activity.largeImage,
                    modifier = Modifier
                        .size((36 * scale).dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${verbFor(activity.type)} $displayTitle".trim(),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (13 * scale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(isLive = isLive, hasUnpublishedEdits = hasUnpublishedEdits)
                    }
                    Text(
                        text = if (hasAnyContent) {
                            activity.details.ifBlank { activity.state.ifBlank { stringResource(R.string.preview_approx_label) } }
                        } else {
                            stringResource(R.string.preview_empty_hint)
                        },
                        color = semantic.mutedText,
                        fontSize = (11 * scale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = stringResource(if (expanded) R.string.preview_collapse_cd else R.string.preview_expand_cd),
                    tint = semantic.mutedText
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(
                            text = "${stringResource(R.string.preview_approx_label)} · ${customization.previewScalePct}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText
                        )
                        IconButton(onClick = { previewDarkOverride = !previewDark }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (previewDark) Icons.Default.LightMode else Icons.Default.DarkMode,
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

                    val timerText = computeTimer(activity, nowSec, sessionStartSec)
                    val progress = computeProgress(activity, nowSec, sessionStartSec)

                    // Optional Local Preview Cover Backdrop (clearly preview-only)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(discordOuterBg)
                    ) {
                        if (customization.localCoverUri.isNotBlank()) {
                            AsyncImage(
                                model = customization.localCoverUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color.Black.copy(alpha = customization.clampedOverlayAlpha))
                            )
                        }
                        Box(modifier = Modifier.padding(padDp)) {
                            when (styleIdx) {
                                0 -> PopoutPreview(
                                    a = activity,
                                    timer = timerText,
                                    progress = progress,
                                    scale = scale,
                                    bg = if (customization.localCoverUri.isNotBlank()) discordInnerBg.copy(alpha = 0.86f) else discordInnerBg,
                                    tp = discordTextPrimary,
                                    ts = discordTextSecondary
                                )
                                1 -> CompactRowPreview(
                                    a = activity,
                                    user = connectedUser,
                                    customLabel = customization.previewDisplayName,
                                    prefix = null,
                                    scale = scale,
                                    bg = discordInnerBg,
                                    tp = discordTextPrimary,
                                    ts = discordTextSecondary
                                )
                                else -> CompactRowPreview(
                                    a = activity,
                                    user = connectedUser,
                                    customLabel = customization.previewDisplayName,
                                    prefix = "Online · ",
                                    scale = scale,
                                    bg = discordInnerBg,
                                    tp = discordTextPrimary,
                                    ts = discordTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(isLive: Boolean, hasUnpublishedEdits: Boolean) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val label = when {
        isLive && hasUnpublishedEdits -> stringResource(R.string.preview_badge_edited)
        isLive -> stringResource(R.string.preview_badge_live)
        else -> stringResource(R.string.preview_badge_draft)
    }
    val color = when {
        isLive && hasUnpublishedEdits -> semantic.warning
        isLive -> semantic.success
        else -> semantic.mutedText
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        if (isLive && !hasUnpublishedEdits) {
            val alpha = if (reduced) 1f else rememberInfiniteTransition(label = "p")
                .animateFloat(1f, 0.4f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a").value
            Box(Modifier.size(6.dp).alpha(alpha).background(color, CircleShape))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PopoutPreview(a: ActivityModel, timer: String?, progress: Float?, scale: Float, bg: Color, tp: Color, ts: Color) {
    val title = a.name.ifBlank { "PresenceForge" }
    val party = if ((a.partyCur ?: 0) > 0 && (a.partyMax ?: 0) >= (a.partyCur ?: 0)) " (${a.partyCur} of ${a.partyMax})" else ""
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "${verbFor(a.type).uppercase()} $title".trim(),
            fontSize = (10.5f * scale).sp,
            fontWeight = FontWeight.Bold,
            color = ts,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size((62 * scale).dp)) {
                AssetThumb(a.largeImage, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer))
                if (a.smallImage.isNotBlank()) {
                    AssetThumb(
                        a.smallImage,
                        Modifier.size((22 * scale).dp).align(Alignment.BottomEnd).clip(CircleShape).background(bg).border(2.dp, bg, CircleShape)
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = tp, fontWeight = FontWeight.SemiBold, fontSize = (14 * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.details.isNotBlank()) {
                    Text(
                        text = a.details, color = ts, fontSize = (12.5f * scale).sp,
                        textDecoration = if (a.detailsUrl.isNotBlank()) TextDecoration.Underline else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (a.state.isNotBlank() || party.isNotEmpty()) {
                    Text(
                        text = "${a.state}$party".trim(), color = ts, fontSize = (12.5f * scale).sp,
                        textDecoration = if (a.stateUrl.isNotBlank()) TextDecoration.Underline else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                if (timer != null) Text(timer, color = ts, fontSize = (11.5f * scale).sp)
            }
        }
        if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
        }
        a.buttons.filter { it.label.isNotBlank() }.take(2).forEach { btn ->
            Box(
                modifier = Modifier.fillMaxWidth().height((34 * scale).dp).clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF4E5058).copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Text(btn.label, color = tp, fontSize = (12 * scale).sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CompactRowPreview(
    a: ActivityModel,
    user: ConnectedDiscordUser?,
    customLabel: String,
    prefix: String?,
    scale: Float,
    bg: Color,
    tp: Color,
    ts: Color
) {
    val subject = when (a.statusDisplay) {
        StatusDisplay.NAME -> a.name.ifBlank { "PresenceForge" }
        StatusDisplay.STATE -> a.state.ifBlank { a.name.ifBlank { "PresenceForge" } }
        StatusDisplay.DETAILS -> a.details.ifBlank { a.name.ifBlank { "PresenceForge" } }
    }
    // Real connected Discord user always takes priority over local preview label
    val userLabel = user?.displayName?.ifBlank { user.username }
        ?: customLabel.ifBlank { "Discord User" }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size((38 * scale).dp)) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Box(Modifier.size(12.dp).align(Alignment.BottomEnd).clip(CircleShape).background(Color(0xFF23A55A)).border(2.dp, bg, CircleShape))
        }
        Column(Modifier.weight(1f)) {
            Text(userLabel, color = tp, fontWeight = FontWeight.SemiBold, fontSize = (14 * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${prefix.orEmpty()}${verbFor(a.type)} $subject".trim(), color = ts, fontSize = (12 * scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AssetThumb(source: String, modifier: Modifier) {
    if (source.startsWith("http://") || source.startsWith("https://")) {
        AsyncImage(model = source, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f), modifier = Modifier.size(20.dp))
        }
    }
}

private fun verbFor(t: ActivityType): String = when (t) {
    ActivityType.PLAYING -> "Playing"; ActivityType.STREAMING -> "Streaming"; ActivityType.LISTENING -> "Listening to"
    ActivityType.WATCHING -> "Watching"; ActivityType.CUSTOM_STATUS -> ""; ActivityType.COMPETING -> "Competing in"; ActivityType.HANG_STATUS -> "Hanging out:"
}

private fun computeTimer(a: ActivityModel, now: Long, start: Long): String? = when (a.timeMode) {
    TimeMode.NONE -> null
    TimeMode.COUNT_UP_NOW -> "${fmt((now - start).coerceAtLeast(0))} elapsed"
    TimeMode.COUNT_UP_PAST -> "${fmt((now - (a.startEpoch ?: start)).coerceAtLeast(0))} elapsed"
    TimeMode.COUNTDOWN_DURATION -> "${fmt((start + (a.durationSec ?: 600L) - now).coerceAtLeast(0))} left"
    TimeMode.COUNTDOWN_EXACT -> "${fmt(((a.endEpoch ?: (start + 600L)) - now).coerceAtLeast(0))} left"
    TimeMode.LOOPING -> { val d = (a.durationSec ?: 600L).coerceAtLeast(60L); "${fmt(d - ((now - start).coerceAtLeast(0) % d))} left (loop)" }
    TimeMode.START_AND_END -> { val s = a.startEpoch ?: start; val e = a.endEpoch ?: (s + (a.durationSec ?: 180L)); val tot = (e - s).coerceAtLeast(1); "${fmt((now - s).coerceIn(0, tot))} / ${fmt(tot)}" }
}

private fun computeProgress(a: ActivityModel, now: Long, start: Long): Float? {
    if (a.timeMode != TimeMode.START_AND_END) return null
    val s = a.startEpoch ?: start; val e = a.endEpoch ?: (s + (a.durationSec ?: 180L))
    return ((now - s).toFloat() / (e - s).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
}

private fun fmt(sec: Long): String {
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
