package phaindcrd.presenceforge.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import phaindcrd.presenceforge.engine.*

data class NowPlayingInfo(
    val title: String, val artist: String, val album: String, val artUri: String,
    val durationMs: Long, val positionMs: Long, val isPlaying: Boolean
) {
    fun toListeningActivity(defaultImage: String): ActivityModel {
        val publicArt = artUri.trim().takeIf { DiscordAssetSanitizer.isSafeExternalHttpsUrl(it) } ?: defaultImage
        val now = System.currentTimeMillis() / 1000L
        val dur = (durationMs / 1000L).coerceAtLeast(0L)
        val pos = (positionMs / 1000L).coerceIn(0L, if (dur > 0L) dur else Long.MAX_VALUE)
        val safeName = clampField(artist.ifBlank { "Music" }, "Music")
        val safeDetails = clampField(title.ifBlank { "Listening" }, "Listening")
        val rawState = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Now Playing" }
        val safeState = clampField(rawState, "Now Playing")
        val safeLargeText = clampField(album.ifBlank { title }, "Music")
        return ActivityModel(
            type = ActivityType.LISTENING,
            name = safeName,
            details = safeDetails,
            state = safeState,
            statusDisplay = StatusDisplay.DETAILS,
            timeMode = if (dur > 5L) TimeMode.START_AND_END else TimeMode.COUNT_UP_NOW,
            startEpoch = if (dur > 5L) (now - pos) else now,
            endEpoch = if (dur > 5L) (now - pos + dur) else null,
            largeImage = publicArt,
            largeText = safeLargeText
        )
    }

    private fun clampField(value: String, fallback: String): String {
        val trimmed = value.trim().take(128)
        return if (trimmed.length >= 2) trimmed else fallback
    }
}

class MediaMonitorService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshSessions(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _nowPlaying.value = null
    }

    companion object {
        private val _nowPlaying = MutableStateFlow<NowPlayingInfo?>(null)
        val nowPlaying: StateFlow<NowPlayingInfo?> = _nowPlaying.asStateFlow()

        fun isNotificationAccessGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
            if (enabled.isBlank()) return false
            val target = ComponentName(context, MediaMonitorService::class.java)
            return enabled.split(':').any { raw ->
                val cn = ComponentName.unflattenFromString(raw.trim())
                cn != null && cn.packageName == target.packageName && cn.className == target.className
            }
        }

        fun refreshSessions(context: Context): NowPlayingInfo? {
            if (!isNotificationAccessGranted(context)) { _nowPlaying.value = null; return null }
            val msm = context.getSystemService(MediaSessionManager::class.java) ?: return null
            val controllers = runCatching { msm.getActiveSessions(ComponentName(context, MediaMonitorService::class.java)) }.getOrDefault(emptyList())
            val active = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            val info = active?.let { c ->
                val m = c.metadata
                val ps = c.playbackState
                val basePos = (ps?.position ?: 0L).coerceAtLeast(0L)
                val updatedAt = ps?.lastPositionUpdateTime ?: 0L
                val speed = (ps?.playbackSpeed ?: 1f).coerceAtLeast(0f)
                val extrapolated = if (updatedAt > 0L) {
                    val deltaMs = (SystemClock.elapsedRealtime() - updatedAt).coerceAtLeast(0L)
                    basePos + (deltaMs * speed).toLong()
                } else {
                    basePos
                }
                val durMs = (m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
                NowPlayingInfo(
                    title = m?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                    artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                    album = m?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
                    artUri = m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI) ?: m?.getString(MediaMetadata.METADATA_KEY_ART_URI) ?: "",
                    durationMs = durMs,
                    positionMs = if (durMs > 0L) extrapolated.coerceIn(0L, durMs) else extrapolated,
                    isPlaying = true
                )
            }
            _nowPlaying.value = info
            return info
        }
    }
}
