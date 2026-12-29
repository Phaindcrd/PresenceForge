package phaindcrd.presenceforge.ui.preview

import androidx.compose.runtime.Immutable
import phaindcrd.presenceforge.domain.PresenceTextStyle
import phaindcrd.presenceforge.domain.StyleHelper
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer
import phaindcrd.presenceforge.engine.StatusDisplay
import phaindcrd.presenceforge.engine.TimeMode
import java.util.Locale

@Immutable
data class PresencePreviewData(
    val verb: String,
    val headerLine: String,
    val title: String,
    val details: String,
    val detailsHasLink: Boolean,
    val stateWithParty: String,
    val stateHasLink: Boolean,
    val compactSubject: String,
    val largeImageSource: String,
    val largeTooltip: String,
    val smallImageSource: String,
    val smallTooltip: String,
    val hasInviteCover: Boolean,
    val buttons: List<String>,
    val timerText: String?,
    val progress: Float?,
    val hasLocalOnlyArtwork: Boolean,
    val hasCleartextImageUrl: Boolean,
    val experimentalNote: String?,
    val isEmpty: Boolean
)

/**
 * Pure, deterministic Rich Presence preview formatter decoupled from Compose UI and Discord SDK.
 * Computes preview fields strictly from [ActivityModel] without triggering any SDK or network calls.
 */
object PresencePreviewFormatter {
    fun format(
        activity: ActivityModel,
        portalAssetUrls: Map<String, String> = emptyMap(),
        textStyle: PresenceTextStyle = PresenceTextStyle.REGULAR,
        nowSec: Long = System.currentTimeMillis() / 1000L,
        sessionStartSec: Long = nowSec
    ): PresencePreviewData {
        val normalizedPortal = if (portalAssetUrls.isEmpty()) emptyMap() else {
            portalAssetUrls.entries.associate { (k, v) -> k.trim().lowercase(Locale.ROOT) to v }
        }
        val resolvedLarge = resolveImage(activity.largeImage, normalizedPortal)
        val resolvedSmall = resolveImage(activity.smallImage, normalizedPortal)

        val verb = verbFor(activity.type)
        val rawTitle = activity.name.ifBlank { "PresenceForge" }
        val styledTitle = StyleHelper.transformText(rawTitle, textStyle)
        val styledDetails = StyleHelper.transformText(activity.details.trim(), textStyle)

        val cur = activity.partyCur
        val max = activity.partyMax
        val partySuffix = if (cur != null && max != null && cur >= 1 && max >= cur) {
            " ($cur of $max)"
        } else {
            ""
        }
        val styledState = StyleHelper.transformText("${activity.state.trim()}$partySuffix".trim(), textStyle)

        val rawCompactSubject = when (activity.statusDisplay) {
            StatusDisplay.NAME -> rawTitle
            StatusDisplay.STATE -> activity.state.ifBlank { rawTitle }
            StatusDisplay.DETAILS -> activity.details.ifBlank { rawTitle }
        }
        val compactSubject = StyleHelper.transformText(rawCompactSubject, textStyle)

        val hasLocalOnly = DiscordAssetSanitizer.isLocalAndroidPath(activity.largeImage) ||
            DiscordAssetSanitizer.isLocalAndroidPath(activity.smallImage) ||
            DiscordAssetSanitizer.isLocalAndroidPath(activity.inviteCoverImage)

        val hasCleartext = resolvedLarge.trim().startsWith("http://", ignoreCase = true) ||
            resolvedSmall.trim().startsWith("http://", ignoreCase = true)

        val experimentalNote = when (activity.type) {
            ActivityType.STREAMING -> "Streaming has no stream_url in Social SDK; Discord may omit the purple badge."
            ActivityType.CUSTOM_STATUS -> "CustomStatus via RPC may be ignored or shown as a regular activity by Discord."
            ActivityType.HANG_STATUS -> "HangStatus via RPC may be coerced or ignored by Discord."
            else -> null
        }

        val visibleButtons = activity.buttons
            .map { it.label.trim() }
            .filter { it.isNotEmpty() }
            .take(2)

        val isEmpty = activity.name.isBlank() && activity.details.isBlank() && activity.state.isBlank()

        return PresencePreviewData(
            verb = verb,
            headerLine = "${verb.uppercase(Locale.ROOT)} $styledTitle".trim(),
            title = styledTitle,
            details = styledDetails,
            detailsHasLink = activity.detailsUrl.isNotBlank(),
            stateWithParty = styledState,
            stateHasLink = activity.stateUrl.isNotBlank(),
            compactSubject = compactSubject,
            largeImageSource = resolvedLarge,
            largeTooltip = activity.largeText.trim(),
            smallImageSource = resolvedSmall,
            smallTooltip = activity.smallText.trim(),
            hasInviteCover = activity.inviteCoverImage.isNotBlank(),
            buttons = visibleButtons,
            timerText = computeTimer(activity, nowSec, sessionStartSec),
            progress = computeProgress(activity, nowSec, sessionStartSec),
            hasLocalOnlyArtwork = hasLocalOnly,
            hasCleartextImageUrl = hasCleartext,
            experimentalNote = experimentalNote,
            isEmpty = isEmpty
        )
    }

    fun verbFor(t: ActivityType): String = when (t) {
        ActivityType.PLAYING -> "Playing"
        ActivityType.STREAMING -> "Streaming"
        ActivityType.LISTENING -> "Listening to"
        ActivityType.WATCHING -> "Watching"
        ActivityType.CUSTOM_STATUS -> ""
        ActivityType.COMPETING -> "Competing in"
        ActivityType.HANG_STATUS -> "Hanging out:"
    }

    /**
     * Formats the compact Member List / Friends & DM status line with crisp spacing even when
     * Android XML string resources strip trailing whitespace from [onlinePrefix] (e.g. `"Online ·"`).
     */
    fun formatCompactStatusLine(
        verb: String,
        compactSubject: String,
        onlinePrefix: String? = null
    ): String {
        val activityLine = listOf(verb.trim(), compactSubject.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        val cleanOnline = onlinePrefix
            ?.trim()
            ?.trimEnd('·', '•', '-', ' ')
            ?.trim()
            .orEmpty()
        return when {
            cleanOnline.isNotEmpty() && activityLine.isNotEmpty() -> "$cleanOnline · $activityLine"
            cleanOnline.isNotEmpty() -> cleanOnline
            else -> activityLine
        }
    }

    fun computeTimer(a: ActivityModel, now: Long, start: Long): String? = when (a.timeMode) {
        TimeMode.NONE -> null
        TimeMode.COUNT_UP_NOW -> "${formatDuration((now - start).coerceAtLeast(0L))} elapsed"
        TimeMode.COUNT_UP_PAST -> "${formatDuration((now - (a.startEpoch ?: start)).coerceAtLeast(0L))} elapsed"
        TimeMode.COUNTDOWN_DURATION -> "${formatDuration((start + (a.durationSec ?: 600L).coerceAtLeast(1L) - now).coerceAtLeast(0L))} left"
        TimeMode.COUNTDOWN_EXACT -> "${formatDuration(((a.endEpoch ?: (start + 600L)) - now).coerceAtLeast(0L))} left"
        TimeMode.LOOPING -> {
            val d = (a.durationSec ?: 600L).coerceAtLeast(60L)
            "${formatDuration(d - ((now - start).coerceAtLeast(0L) % d))} left (loop)"
        }
        TimeMode.START_AND_END -> {
            val s = a.startEpoch ?: start
            val e = a.endEpoch ?: (s + (a.durationSec ?: 180L).coerceAtLeast(1L))
            val tot = (e - s).coerceAtLeast(1L)
            "${formatDuration((now - s).coerceIn(0L, tot))} / ${formatDuration(tot)}"
        }
    }

    fun computeProgress(a: ActivityModel, now: Long, start: Long): Float? {
        if (a.timeMode != TimeMode.START_AND_END) return null
        val s = a.startEpoch ?: start
        val e = a.endEpoch ?: (s + (a.durationSec ?: 180L).coerceAtLeast(1L))
        return ((now - s).toFloat() / (e - s).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    }

    private fun resolveImage(raw: String, portalUrls: Map<String, String>): String {
        val key = raw.trim().lowercase(Locale.ROOT)
        return phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver.resolveDynamicPublicUrl(key)
            ?: portalUrls[key]
            ?: raw
    }

    private fun formatDuration(sec: Long): String {
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return if (h > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", m, s)
        }
    }
}
