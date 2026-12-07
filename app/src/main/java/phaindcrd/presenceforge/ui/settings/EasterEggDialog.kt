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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Custom synthesized "Digital Forge Ignition" SFX (100% original PCM via AudioTrack):
 * 1. Core energy ignition sweep (110 Hz -> 220 Hz warm sub-hum, 0.00s - 0.24s)
 * 2. Sparkling layered synth chord bloom (440 / 659.25 / 880 / 1318.5 Hz, 0.20s - 0.68s)
 * 3. Clean digital lock-in startup ping (1046.5 -> 1318.5 Hz, 0.64s - 0.96s)
 * Gain boosted +25% over initial build (~5000 peak / 32767 max, zero clipping).
 * Distinct from UpdateEasterEggSfxPlayer; cancels & releases cleanly.
 */
private object ForgeIgnitionSfxPlayer {
    private const val SAMPLE_RATE = 22050
    private const val PHASE_1_GAIN = 3250.0 // +25% from 2600.0
    private const val PHASE_2_GAIN = 3000.0 // +25% from 2400.0
    private const val PHASE_3_GAIN = 2750.0 // +25% from 2200.0

    suspend fun playDigitalForgeIgnition() = withContext(Dispatchers.IO) {
        val totalSec = 1.05
        val totalSamples = (totalSec * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)
        var phaseLow = 0.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var sample = 0.0

            if (t < 0.28) {
                val frac = (t / 0.26).coerceIn(0.0, 1.0)
                val freq = 110.0 + 130.0 * frac * frac
                phaseLow += 2.0 * PI * freq / SAMPLE_RATE
                val env = (1.0 - exp(-t * 45.0)) * exp(-((t - 0.14).coerceAtLeast(0.0)) * 10.0)
                sample += (sin(phaseLow) * 0.65 + sin(phaseLow * 2.0) * 0.25) * env * PHASE_1_GAIN
            }

            if (t >= 0.18 && t < 0.78) {
                val lt = t - 0.18
                val env = (1.0 - exp(-lt * 22.0)) * exp(-lt * 4.2)
                val shimmer = 0.85 + 0.15 * sin(2.0 * PI * 9.0 * lt)
                val chord = sin(2.0 * PI * 440.0 * lt) * 0.32 +
                    sin(2.0 * PI * 659.25 * lt) * 0.28 +
                    sin(2.0 * PI * 880.0 * lt) * 0.22 +
                    sin(2.0 * PI * 1318.51 * lt) * 0.18
                sample += chord * env * shimmer * PHASE_2_GAIN
            }

            if (t >= 0.62) {
                val lt = t - 0.62
                val env = (1.0 - exp(-lt * 90.0)) * exp(-lt * 7.5)
                val ping = sin(2.0 * PI * 1046.50 * lt) * 0.55 + sin(2.0 * PI * 1567.98 * lt) * 0.30
                sample += ping * env * PHASE_3_GAIN
            }

            pcm[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        val recommendedBufferBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (recommendedBufferBytes <= 0) return@withContext
        val bufferBytes = maxOf(recommendedBufferBytes, pcm.size * 2)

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
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull() ?: return@withContext

        var started = false
        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return@withContext
            val writtenSamples = track.write(pcm, 0, pcm.size)
            if (writtenSamples < 0 || writtenSamples != pcm.size) return@withContext
            track.play()
            started = true
            delay((totalSec * 1000.0).toLong())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
        } finally {
            if (started && track.state == AudioTrack.STATE_INITIALIZED && track.playState != AudioTrack.PLAYSTATE_STOPPED) {
                runCatching { track.stop() }
            }
            runCatching { track.release() }
        }
    }
}

@Composable
fun EasterEggDialog(onDismiss: () -> Unit) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = semantic.success
    val warm = semantic.warning

    var isMuted by rememberSaveable { mutableStateOf(false) }
    var playNonce by rememberSaveable { mutableIntStateOf(1) }
    var lastPlayedNonce by rememberSaveable { mutableIntStateOf(0) }
    val fireworkProgress = remember { Animatable(0f) }

    // Look up dedicated About Easter Egg GIF `res/raw/easter_egg_forge.gif` cleanly at runtime.
    // Coil's application-wide ImageLoader (PresenceForgeApp) decodes animated GIFs via
    // ImageDecoderDecoder (API 28+) / GifDecoder (API 24..27) and releases frames with Compose lifecycle.
    val forgeGifResId = remember(context) {
        context.resources.getIdentifier("easter_egg_forge", "raw", context.packageName)
    }

    LaunchedEffect(reduced) {
        if (!reduced) {
            fireworkProgress.snapTo(0f)
            fireworkProgress.animateTo(1f, animationSpec = tween(durationMillis = 3600, easing = LinearEasing))
        } else {
            fireworkProgress.snapTo(1f)
        }
    }

    LaunchedEffect(isMuted, playNonce) {
        if (!isMuted && playNonce > lastPlayedNonce) {
            lastPlayedNonce = playNonce
            ForgeIgnitionSfxPlayer.playDigitalForgeIgnition()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = semantic.cardSurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .heightIn(max = 640.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (!reduced && fireworkProgress.value < 0.99f) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val p = fireworkProgress.value
                        val bursts = listOf(
                            Triple(Offset(size.width * 0.24f, size.height * 0.18f), 0.0f, primary),
                            Triple(Offset(size.width * 0.78f, size.height * 0.22f), 0.22f, warm),
                            Triple(Offset(size.width * 0.50f, size.height * 0.12f), 0.45f, secondary)
                        )
                        bursts.forEach { (center, delayT, color) ->
                            val localT = ((p - delayT) / 0.55f).coerceIn(0f, 1f)
                            if (localT in 0.01f..0.99f) {
                                val alpha = (1f - localT).coerceIn(0f, 1f) * 0.72f
                                val radius = 12f + localT * 92f
                                val rays = 14
                                for (i in 0 until rays) {
                                    val angle = (2.0 * PI * i) / rays
                                    val px = center.x + (cos(angle) * radius).toFloat()
                                    val py = center.y + (sin(angle) * radius).toFloat() + localT * localT * 24f
                                    drawCircle(color = color.copy(alpha = alpha), radius = 3.5f * (1f - localT * 0.5f), center = Offset(px, py))
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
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

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (forgeGifResId != 0) {
                            val gifRequest = remember(context, forgeGifResId) {
                                ImageRequest.Builder(context)
                                    .data(forgeGifResId)
                                    .size(640, 360)
                                    .crossfade(true)
                                    .build()
                            }
                            Surface(
                                color = semantic.elevatedSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SubcomposeAsyncImage(
                                    model = gifRequest,
                                    contentDescription = stringResource(R.string.easter_egg_title),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 140.dp, max = 220.dp)
                                        .clip(MaterialTheme.shapes.medium),
                                    error = {
                                        Box(
                                            modifier = Modifier.fillMaxSize().background(primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(32.dp))
                                        }
                                    }
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.size(52.dp).background(primary.copy(alpha = 0.16f), MaterialTheme.shapes.medium),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(28.dp))
                            }
                        }

                        Text(
                            text = stringResource(R.string.easter_egg_title),
                            style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                        )

                        Text(
                            text = stringResource(R.string.easter_egg_thanks),
                            style = MaterialTheme.typography.bodyMedium,
                            color = primary,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            color = semantic.elevatedSurface.copy(alpha = 0.88f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onDismiss,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
