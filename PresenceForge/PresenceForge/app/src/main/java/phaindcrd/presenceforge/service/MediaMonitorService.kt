package phaindcrd.presenceforge.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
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
        val publicArt = artUri.takeIf { it.startsWith("https://") } ?: defaultImage
        val now = System.currentTimeMillis() / 1000L
        val pos = (positionMs / 1000L).coerceAtLeast(0L)
        val dur = (durationMs / 1000L).coerceAtLeast(0L)
        return ActivityModel(
            type = ActivityType.LISTENING,
            name = artist.ifBlank { "Music" },
            details = title.ifBlank { "Listening" },
            state = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Now Playing" },
            statusDisplay = StatusDisplay.DETAILS,
            timeMode = if (dur > 5L) TimeMode.START_AND_END else TimeMode.COUNT_UP_NOW,
            startEpoch = if (dur > 5L) (now - pos) else now,
            endEpoch = if (dur > 5L) (now - pos + dur) else null,
            largeImage = publicArt,
            largeText = album.ifBlank { title }
        )
    }
}

class MediaMonitorService : NotificationListenerService() {
    override fun onListenerConnected() { super.onListenerConnected(); refreshSessions(this) }

    companion object {
        private val _nowPlaying = MutableStateFlow<NowPlayingInfo?>(null)
        val nowPlaying: StateFlow<NowPlayingInfo?> = _nowPlaying.asStateFlow()

        fun isNotificationAccessGranted(context: Context): Boolean =
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty().contains(context.packageName)

        fun refreshSessions(context: Context): NowPlayingInfo? {
            if (!isNotificationAccessGranted(context)) { _nowPlaying.value = null; return null }
            val msm = context.getSystemService(MediaSessionManager::class.java) ?: return null
            val controllers = runCatching { msm.getActiveSessions(ComponentName(context, MediaMonitorService::class.java)) }.getOrDefault(emptyList())
            val active = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            val info = active?.let { c ->
                val m = c.metadata
                NowPlayingInfo(
                    title = m?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                    artist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                    album = m?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
                    artUri = m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI) ?: m?.getString(MediaMetadata.METADATA_KEY_ART_URI) ?: "",
                    durationMs = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
                    positionMs = c.playbackState?.position ?: 0L,
                    isPlaying = true
                )
            }
            _nowPlaying.value = info
            return info
        }
    }
}
