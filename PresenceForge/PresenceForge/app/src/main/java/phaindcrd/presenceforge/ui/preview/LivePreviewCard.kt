package phaindcrd.presenceforge.ui.preview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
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
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.ui.theme.*

@Composable
fun LivePreviewCard(
    activity: ActivityModel,
    isLive: Boolean,
    hasUnpublishedEdits: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier
) {
    var styleIdx by remember { mutableIntStateOf(0) }
    var darkCard by remember { mutableStateOf(true) }
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    val sessionStartSec = remember(activity.timeMode, activity.durationSec) { System.currentTimeMillis() / 1000L }

    // Performance: only tick every second when preview is expanded AND a timer mode is active
    LaunchedEffect(expanded, activity.timeMode) {
        if (!expanded || activity.timeMode == TimeMode.NONE) return@LaunchedEffect
        nowSec = System.currentTimeMillis() / 1000L
        while (true) {
            delay(1000L)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }

    val cardBg = if (darkCard) SurfaceCard else Color(0xFFF2F3F5)
    val innerBg = if (darkCard) SurfaceElevated else Color.White
    val textPrimary = if (darkCard) Color(0xFFF4F5F7) else Color(0xFF060607)
    val textSecondary = if (darkCard) MutedGrey else Color(0xFF4E5058)
    val displayTitle = activity.name.ifBlank { "PresenceForge" }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            // Compact 1-row bar (always visible, never blocks editing)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onToggleExpanded() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AssetThumb(
                    source = activity.largeImage,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${verbFor(activity.type)} $displayTitle".trim(),
                            color = textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(isLive = isLive, hasUnpublishedEdits = hasUnpublishedEdits)
                    }
                    Text(
                        text = activity.details.ifBlank { activity.state.ifBlank { stringResource(R.string.preview_approx_label) } },
                        color = textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse preview" else "Expand preview",
                    tint = textSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(stringResource(R.string.preview_approx_label), style = MaterialTheme.typography.labelSmall, color = textSecondary)
                        IconButton(onClick = { darkCard = !darkCard }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                if (darkCard) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle preview light or dark",
                                tint = textSecondary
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

                    when (styleIdx) {
                        0 -> PopoutPreview(activity, timerText, progress, innerBg, textPrimary, textSecondary)
                        1 -> CompactRowPreview(activity, null, innerBg, textPrimary, textSecondary)
                        else -> CompactRowPreview(activity, "Online · ", innerBg, textPrimary, textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(isLive: Boolean, hasUnpublishedEdits: Boolean) {
    val label = when {
        isLive && hasUnpublishedEdits -> "EDITED"
        isLive -> stringResource(R.string.badge_live)
        else -> "PREVIEW"
    }
    val color = when {
        isLive && hasUnpublishedEdits -> WarningAmber
        isLive -> SuccessGreen
        else -> MutedGrey
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        if (isLive && !hasUnpublishedEdits) {
            val alpha by rememberInfiniteTransition(label = "p").animateFloat(1f, 0.4f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
            Box(Modifier.size(6.dp).alpha(alpha).background(color, CircleShape))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PopoutPreview(a: ActivityModel, timer: String?, progress: Float?, bg: Color, tp: Color, ts: Color) {
    val title = a.name.ifBlank { "PresenceForge" }
    val party = if ((a.partyCur ?: 0) > 0 && (a.partyMax ?: 0) >= (a.partyCur ?: 0)) " (${a.partyCur} of ${a.partyMax})" else ""
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${verbFor(a.type).uppercase()} $title".trim(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ts, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(62.dp)) {
                AssetThumb(a.largeImage, Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer))
                if (a.smallImage.isNotBlank()) {
                    AssetThumb(a.smallImage, Modifier.size(22.dp).align(Alignment.BottomEnd).clip(CircleShape).background(bg).border(2.dp, bg, CircleShape))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = tp, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.details.isNotBlank()) Text(a.details, color = ts, fontSize = 13.sp, textDecoration = if (a.detailsUrl.isNotBlank()) TextDecoration.Underline else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.state.isNotBlank() || party.isNotEmpty()) Text("${a.state}$party".trim(), color = ts, fontSize = 13.sp, textDecoration = if (a.stateUrl.isNotBlank()) TextDecoration.Underline else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (timer != null) Text(timer, color = ts, fontSize = 12.sp)
            }
        }
        if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
        a.buttons.filter { it.label.isNotBlank() }.take(2).forEach { btn ->
            Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF4E5058).copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                Text(btn.label, color = tp, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CompactRowPreview(a: ActivityModel, prefix: String?, bg: Color, tp: Color, ts: Color) {
    val subject = when (a.statusDisplay) {
        StatusDisplay.NAME -> a.name.ifBlank { "PresenceForge" }
        StatusDisplay.STATE -> a.state.ifBlank { a.name.ifBlank { "PresenceForge" } }
        StatusDisplay.DETAILS -> a.details.ifBlank { a.name.ifBlank { "PresenceForge" } }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(38.dp)) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Person, contentDescription = null, tint = Color.White)
            }
            Box(Modifier.size(12.dp).align(Alignment.BottomEnd).clip(CircleShape).background(SuccessGreen).border(2.dp, bg, CircleShape))
        }
        Column(Modifier.weight(1f)) {
            Text("Your Username", color = tp, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("${prefix.orEmpty()}${verbFor(a.type)} $subject".trim(), color = ts, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AssetThumb(source: String, modifier: Modifier) {
    if (source.startsWith("http://") || source.startsWith("https://")) {
        AsyncImage(model = source, contentDescription = "Activity image", contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            Icon(Icons.Default.Image, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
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
