package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.clippedClickable
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val RICKROLL_URL = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"

sealed interface UpdateButtonOutcome {
    data object RunNormalUpdateCheck : UpdateButtonOutcome
    data class ShowEasterEggStage(val stage: Int) : UpdateButtonOutcome // 1..4
    data object OpenEasterEggDialog : UpdateButtonOutcome
}

/**
 * Session-scoped controller for the "Check for updates" button Easter egg.
 * - Taps 1..3: normal update check.
 * - Tap 4: "Hey."
 * - Tap 5: "Stop."
 * - Tap 6: "Please, bro..."
 * - Tap 7: "What more do you want? It's already the latest version!"
 * - Tap 8+: opens the full Easter Egg dialog with the attached GIF, auto-played SFX, and Rickroll link.
 * Resets cleanly after `resetTimeoutMs` of inactivity.
 */
class UpdateEasterEggController(
    private val easterEggThreshold: Int = 4,
    private val resetTimeoutMs: Long = 15_000L
) {
    private var tapCount = 0
    private var lastTapMs = 0L

    fun onCheckUpdatesClicked(nowMs: Long = System.currentTimeMillis()): UpdateButtonOutcome {
        if (lastTapMs > 0L && (nowMs - lastTapMs) > resetTimeoutMs) {
            tapCount = 0
        }
        lastTapMs = nowMs
        tapCount++
        return when {
            tapCount < easterEggThreshold -> UpdateButtonOutcome.RunNormalUpdateCheck
            tapCount == easterEggThreshold -> UpdateButtonOutcome.ShowEasterEggStage(1)
            tapCount == easterEggThreshold + 1 -> UpdateButtonOutcome.ShowEasterEggStage(2)
            tapCount == easterEggThreshold + 2 -> UpdateButtonOutcome.ShowEasterEggStage(3)
            tapCount == easterEggThreshold + 3 -> UpdateButtonOutcome.ShowEasterEggStage(4)
            else -> UpdateButtonOutcome.OpenEasterEggDialog
        }
    }

    fun reset() {
        tapCount = 0
        lastTapMs = 0L
    }
}

/**
 * Backward-compatible tap counter helper kept for unit tests and secondary triggers.
 */
class EasterEggTapCounter(
    private val requiredTaps: Int = 5,
    private val timeoutMs: Long = 2_500L
) {
    private var count = 0
    private var lastTapMs = 0L

    fun registerTap(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastTapMs > 0L && (nowMs - lastTapMs) > timeoutMs) count = 0
        lastTapMs = nowMs
        count++
        if (count >= requiredTaps) {
            count = 0; lastTapMs = 0L; return true
        }
        return false
    }

    fun reset() { count = 0; lastTapMs = 0L }
}

/**
 * Original synthesized playful pop/chime SFX (pure PCM via AudioTrack, 100% original & royalty-free).
 * Auto-plays when UpdateEasterEggDialog opens, respects mute toggle, and releases cleanly on close.
 */
private object UpdateEasterEggSfxPlayer {
    private const val SAMPLE_RATE = 22050

    suspend fun playPlayfulChime() = withContext(Dispatchers.IO) {
        val notesHz = doubleArrayOf(587.33, 739.99, 880.00, 1174.66) // D5 - F#5 - A5 - D6 bright playful cadence
        val stepSec = 0.14
        val tailSec = 0.45
        val totalSamples = ((notesHz.size * stepSec + tailSec) * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)

        for (nIdx in notesHz.indices) {
            val start = (nIdx * stepSec * SAMPLE_RATE).toInt()
            val freq = notesHz[nIdx]
            for (i in start until totalSamples) {
                val t = (i - start).toDouble() / SAMPLE_RATE
                val env = exp(-t * 6.0) * (1.0 - exp(-t * 110.0))
                val tone = sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)
                val mixed = pcm[i] + (tone * env * 3200.0).toInt()
                pcm[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(pcm.size * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return@withContext

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val waitMs = ((totalSamples.toDouble() / SAMPLE_RATE) * 1000.0).toLong()
            val t0 = System.currentTimeMillis()
            while (isActive && System.currentTimeMillis() - t0 < waitMs) {
                Thread.sleep(30L)
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}

@Composable
fun UpdateEasterEggDialog(onDismiss: () -> Unit) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary

    var isMuted by remember { mutableStateOf(false) }
    var playNonce by remember { mutableIntStateOf(1) }
    var linkError by remember { mutableStateOf(false) }
    var lastOpenMs by remember { mutableLongStateOf(0L) }

    // Auto-play SFX when dialog opens; cancels and releases cleanly on mute or dismiss.
    LaunchedEffect(isMuted, playNonce) {
        if (!isMuted && playNonce > 0) {
            UpdateEasterEggSfxPlayer.playPlayfulChime()
        }
    }

    val gifImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
            }
            .build()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = semantic.cardSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 400.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.update_egg_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { isMuted = !isMuted; if (!isMuted) playNonce++ }) {
                            Icon(
                                imageVector = if (!isMuted) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.easter_egg_sound_cd),
                                tint = if (!isMuted) primary else semantic.mutedText
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = semantic.mutedText)
                        }
                    }
                }

                // User-attached Hyouka GIF displayed in clean 16:9 proportion without distortion
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(R.raw.easter_egg_update)
                        .crossfade(true)
                        .build(),
                    imageLoader = gifImageLoader,
                    contentDescription = stringResource(R.string.update_egg_title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(semantic.elevatedSurface)
                )

                Text(
                    text = stringResource(R.string.update_egg_stage_4),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Clickable Rickroll link preserving "Vex Sideo", guarded against rapid double-launch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clippedClickable(shape = RoundedCornerShape(12.dp), role = Role.Button) {
                            val now = System.currentTimeMillis()
                            if (now - lastOpenMs > 1200L) {
                                lastOpenMs = now
                                val opened = runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RICKROLL_URL)))
                                }.isSuccess
                                linkError = !opened
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.update_egg_rickroll_label),
                        color = primary,
                        textDecoration = TextDecoration.Underline,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                }

                if (linkError) {
                    Text(
                        text = stringResource(R.string.update_egg_no_browser),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.warning,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
