package phaindcrd.presenceforge.ui.settings

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Self-contained gentle chime synthesizer (pure PCM sine/bell harmonics, 100% original & royalty-free).
 * Respects system media volume, never auto-plays loudly, and releases AudioTrack cleanly on dispose.
 */
private object EasterEggChimePlayer {
    private const val SAMPLE_RATE = 22050

    suspend fun playGentleChime() = withContext(Dispatchers.IO) {
        val notesHz = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 - E5 - G5 - C6 soft arpeggio
        val noteDurSec = 0.24
        val tailSec = 0.65
        val totalSamples = ((notesHz.size * noteDurSec + tailSec) * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)

        for (nIdx in notesHz.indices) {
            val startSample = (nIdx * noteDurSec * SAMPLE_RATE).toInt()
            val freq = notesHz[nIdx]
            for (i in startSample until totalSamples) {
                val t = (i - startSample).toDouble() / SAMPLE_RATE
                val env = exp(-t * 4.5) * (1.0 - exp(-t * 80.0))
                val tone = sin(2.0 * PI * freq * t) + 0.3 * sin(4.0 * PI * freq * t)
                val mixed = pcm[i] + (tone * env * 3400.0).toInt()
                pcm[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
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
            val start = System.currentTimeMillis()
            while (isActive && System.currentTimeMillis() - start < waitMs) {
                Thread.sleep(40L)
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}

@Composable
fun EasterEggDialog(onDismiss: () -> Unit) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = semantic.success
    val warm = semantic.warning

    // Unmuted by default so SFX auto-plays immediately when the Easter egg opens.
    var isMuted by remember { mutableStateOf(false) }
    var playNonce by remember { mutableIntStateOf(1) }
    val fireworkProgress = remember { Animatable(0f) }

    LaunchedEffect(reduced) {
        if (!reduced) {
            fireworkProgress.snapTo(0f)
            fireworkProgress.animateTo(1f, animationSpec = tween(durationMillis = 3600, easing = LinearEasing))
        } else {
            fireworkProgress.snapTo(1f)
        }
    }

    // Automatically cancels and releases AudioTrack when muted or when dialog closes.
    LaunchedEffect(isMuted, playNonce) {
        if (!isMuted && playNonce > 0) {
            EasterEggChimePlayer.playGentleChime()
        }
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
                .widthIn(max = 420.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Bounded theme-synchronized fireworks layer
                if (!reduced && fireworkProgress.value < 0.99f) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val p = fireworkProgress.value
                        val bursts = listOf(
                            Triple(Offset(size.width * 0.24f, size.height * 0.20f), 0.0f, primary),
                            Triple(Offset(size.width * 0.78f, size.height * 0.24f), 0.22f, warm),
                            Triple(Offset(size.width * 0.50f, size.height * 0.14f), 0.45f, secondary)
                        )
                        bursts.forEach { (center, delayT, color) ->
                            val localT = ((p - delayT) / 0.55f).coerceIn(0f, 1f)
                            if (localT in 0.01f..0.99f) {
                                val alpha = (1f - localT).coerceIn(0f, 1f) * 0.75f
                                val radius = 12f + localT * 96f
                                val rays = 14
                                for (i in 0 until rays) {
                                    val angle = (2.0 * PI * i) / rays
                                    val px = center.x + (cos(angle) * radius).toFloat()
                                    val py = center.y + (sin(angle) * radius).toFloat() + localT * localT * 26f
                                    drawCircle(color = color.copy(alpha = alpha), radius = 3.6f * (1f - localT * 0.5f), center = Offset(px, py))
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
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

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(primary.copy(alpha = 0.16f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(28.dp))
                    }

                    Text(
                        text = stringResource(R.string.easter_egg_title),
                        style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )

                    Text(
                        text = stringResource(R.string.easter_egg_thanks),
                        style = MaterialTheme.typography.bodyMedium,
                        color = primary,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        color = semantic.elevatedSurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.easter_egg_story_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.easter_egg_story_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.easter_egg_body),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.mutedText,
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
