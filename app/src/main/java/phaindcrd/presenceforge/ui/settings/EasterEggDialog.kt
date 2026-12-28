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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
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
import kotlin.math.tanh

/**
 * Custom synthesized "Digital Forge Ignition" SFX (100% original 44.1 kHz PCM via AudioTrack):
 * 1. Deep sub-bass ignition sweep with harmonic warmth (73.4 Hz -> 220 Hz, 0.00s - 0.34s)
 * 2. Rising crystalline 5-note synth arpeggio (A4 -> C#5 -> E5 -> A5 -> C#6, 0.16s - 0.72s)
 * 3. Lush triumph chord bloom with chorus shimmer (A4/C#5/E5/A5/E6, 0.48s - 1.24s)
 * 4. Dual-octave crystalline lock-in sparkle chime (1760 / 2637 Hz, 0.84s - 1.44s)
 * Mastered through a smooth `tanh` soft-limiter peaking around ~26500 / 32767 for clear,
 * punchy playback on mobile speakers with zero harsh digital clipping.
 */
private object ForgeIgnitionSfxPlayer {
    private const val SAMPLE_RATE = 44100
    private const val MASTER_CEILING = 26500.0

    suspend fun playDigitalForgeIgnition() = withContext(Dispatchers.IO) {
        val totalSec = 1.48
        val totalSamples = (totalSec * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)
        var phaseLow = 0.0

        val arpNotes = doubleArrayOf(440.0, 554.37, 659.25, 880.0, 1108.73)
        val arpStartSec = 0.16
        val arpStepSec = 0.075

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0

            // Stage 1: Sub-bass ignition surge + harmonic punch
            if (t < 0.36) {
                val frac = (t / 0.34).coerceIn(0.0, 1.0)
                val freq = 73.42 + 165.0 * frac * frac
                phaseLow += 2.0 * PI * freq / SAMPLE_RATE
                val env = (1.0 - exp(-t * 60.0)) * exp(-((t - 0.18).coerceAtLeast(0.0)) * 9.5)
                val body = sin(phaseLow) * 0.72 + sin(phaseLow * 2.0) * 0.34 + sin(phaseLow * 3.0) * 0.14
                mix += body * env * 0.82
            }

            // Stage 2: Rising crystalline 5-note FM bell arpeggio
            for (nIdx in arpNotes.indices) {
                val noteStart = arpStartSec + nIdx * arpStepSec
                if (t >= noteStart && t < noteStart + 0.38) {
                    val lt = t - noteStart
                    val freq = arpNotes[nIdx]
                    val env = (1.0 - exp(-lt * 140.0)) * exp(-lt * 8.5)
                    val fmMod = sin(2.0 * PI * (freq * 2.0) * lt) * 0.65 * exp(-lt * 16.0)
                    val bell = sin(2.0 * PI * freq * lt + fmMod) * 0.62 + sin(2.0 * PI * freq * 2.0 * lt) * 0.22
                    mix += bell * env * 0.44
                }
            }

            // Stage 3: Full triumph synth chord bloom with subtle shimmer
            if (t >= 0.46 && t < 1.32) {
                val lt = t - 0.46
                val env = (1.0 - exp(-lt * 26.0)) * exp(-lt * 3.2)
                val shimmer = 0.88 + 0.12 * sin(2.0 * PI * 7.5 * lt)
                val chord = sin(2.0 * PI * 220.0 * lt) * 0.26 +
                    sin(2.0 * PI * 440.0 * lt) * 0.28 +
                    sin(2.0 * PI * 554.37 * lt) * 0.24 +
                    sin(2.0 * PI * 659.25 * lt) * 0.24 +
                    sin(2.0 * PI * 880.0 * lt) * 0.20 +
                    sin(2.0 * PI * 1318.51 * lt) * 0.16
                mix += chord * env * shimmer * 0.68
            }

            // Stage 4: Bright lock-in dual-octave sparkle chime
            if (t >= 0.84) {
                val lt = t - 0.84
                val env = (1.0 - exp(-lt * 120.0)) * exp(-lt * 6.0)
                val ping = sin(2.0 * PI * 1760.0 * lt) * 0.52 +
                    sin(2.0 * PI * 2637.02 * lt) * 0.30 +
                    sin(2.0 * PI * 1318.51 * lt) * 0.26
                mix += ping * env * 0.62
            }

            // Smooth tanh soft-limiter for loud, warm, clip-free mobile speaker output
            val limited = tanh(mix * 1.45) * MASTER_CEILING
            pcm[i] = limited.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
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
            if (!StaticAudioTrackGuard.canWriteStaticData(track.state)) return@withContext
            val writtenSamples = track.write(pcm, 0, pcm.size)
            if (!StaticAudioTrackGuard.canStartPlayback(track.state, writtenSamples, pcm.size)) return@withContext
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
                if (!reduced) {
                    val rayDirections = remember {
                        Array(14) { i ->
                            val angle = (2.0 * PI * i) / 14
                            cos(angle).toFloat() to sin(angle).toFloat()
                        }
                    }
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val p = fireworkProgress.value
                        if (p >= 0.99f) return@Canvas
                        val bursts = arrayOf(
                            Triple(Offset(size.width * 0.24f, size.height * 0.18f), 0.0f, primary),
                            Triple(Offset(size.width * 0.78f, size.height * 0.22f), 0.22f, warm),
                            Triple(Offset(size.width * 0.50f, size.height * 0.12f), 0.45f, secondary)
                        )
                        for (b in bursts) {
                            val center = b.first
                            val delayT = b.second
                            val color = b.third
                            val localT = ((p - delayT) / 0.55f).coerceIn(0f, 1f)
                            if (localT in 0.01f..0.99f) {
                                val alpha = (1f - localT).coerceIn(0f, 1f) * 0.72f
                                val radius = 12f + localT * 92f
                                val gravityY = localT * localT * 24f
                                val particleRadius = 3.5f * (1f - localT * 0.5f)
                                val tint = color.copy(alpha = alpha)
                                for (dir in rayDirections) {
                                    val px = center.x + dir.first * radius
                                    val py = center.y + dir.second * radius + gravityY
                                    drawCircle(color = tint, radius = particleRadius, center = Offset(px, py))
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
                                imageVector = if (!isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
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
                        // Reference R.raw.easter_egg_forge directly so R8 resource shrinking retains it in release builds.
                        val gifRequest = remember(context) {
                            ImageRequest.Builder(context)
                                .data(R.raw.easter_egg_forge)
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
