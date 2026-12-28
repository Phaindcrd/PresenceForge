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
import androidx.compose.ui.graphics.drawscope.Stroke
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
import phaindcrd.presenceforge.ui.theme.PresenceStatusBadge
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

sealed interface HealthCheckButtonOutcome {
    data object RunNormalChecks : HealthCheckButtonOutcome
    data class ShowCountdown(val remainingTaps: Int) : HealthCheckButtonOutcome // 3, 2, 1
    data object OpenEasterEggDialog : HealthCheckButtonOutcome
}

/**
 * Session-scoped tap controller for the "Run Checks" Diagnostics Overdrive Easter egg.
 * - Taps 1..3: normal diagnostic checks.
 * - Taps 4..6: runs diagnostics + shows a 3-2-1 taps remaining countdown (matching About Easter egg).
 * - Tap 7: opens the anime GIF Diagnostics Overdrive Easter egg dialog and resets.
 * Resets cleanly after `resetTimeoutMs` of inactivity.
 */
class HealthCheckEasterEggController(
    private val hintStartTap: Int = 4,
    private val openDialogTap: Int = 7,
    private val resetTimeoutMs: Long = 15_000L
) {
    private var tapCount = 0
    private var lastTapMs = 0L

    fun onRunChecksClicked(nowMs: Long = System.currentTimeMillis()): HealthCheckButtonOutcome {
        if (lastTapMs > 0L && (nowMs - lastTapMs) > resetTimeoutMs) {
            tapCount = 0
        }
        lastTapMs = nowMs
        tapCount++
        return when {
            tapCount < hintStartTap -> HealthCheckButtonOutcome.RunNormalChecks
            tapCount < openDialogTap -> HealthCheckButtonOutcome.ShowCountdown(openDialogTap - tapCount)
            else -> {
                tapCount = 0
                lastTapMs = 0L
                HealthCheckButtonOutcome.OpenEasterEggDialog
            }
        }
    }

    fun reset() {
        tapCount = 0
        lastTapMs = 0L
    }
}

/**
 * Custom synthesized 44.1 kHz "Diagnostics Overdrive" anime power-up SFX:
 * Rapid radar telemetry pings (C5 -> E5 -> G5 -> B5) launching into a crisp bright C-major-9
 * power-up fanfare with tanh soft-limiting (~25500 peak / 32767, zero clipping).
 */
private object HealthOverdriveSfxPlayer {
    private const val SAMPLE_RATE = 44100
    private const val MASTER_CEILING = 25500.0

    suspend fun playOverdriveFanfare() = withContext(Dispatchers.IO) {
        val totalSec = 1.32
        val totalSamples = (totalSec * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalSamples)
        val scanNotes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1046.50)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0

            // Rapid rising radar lock-on pings
            for (idx in scanNotes.indices) {
                val start = idx * 0.085
                if (t >= start && t < start + 0.24) {
                    val lt = t - start
                    val freq = scanNotes[idx]
                    val env = (1.0 - exp(-lt * 160.0)) * exp(-lt * 12.0)
                    val tone = sin(2.0 * PI * freq * lt) * 0.65 + sin(2.0 * PI * freq * 2.0 * lt) * 0.28
                    mix += tone * env * 0.56
                }
            }

            // Bright C-major-9 overdrive chord bloom
            if (t >= 0.42) {
                val lt = t - 0.42
                val env = (1.0 - exp(-lt * 34.0)) * exp(-lt * 3.4)
                val pulse = 0.90 + 0.10 * sin(2.0 * PI * 11.0 * lt)
                val chord = sin(2.0 * PI * 261.63 * lt) * 0.28 +
                    sin(2.0 * PI * 523.25 * lt) * 0.28 +
                    sin(2.0 * PI * 659.25 * lt) * 0.24 +
                    sin(2.0 * PI * 783.99 * lt) * 0.22 +
                    sin(2.0 * PI * 1174.66 * lt) * 0.20 +
                    sin(2.0 * PI * 1567.98 * lt) * 0.16
                mix += chord * env * pulse * 0.78
            }

            val limited = tanh(mix * 1.40) * MASTER_CEILING
            pcm[i] = limited.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return@withContext
        val bufferBytes = maxOf(minBuf, pcm.size * 2)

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
            val written = track.write(pcm, 0, pcm.size)
            if (!StaticAudioTrackGuard.canStartPlayback(track.state, written, pcm.size)) return@withContext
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
fun HealthCheckEasterEggDialog(onDismiss: () -> Unit) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val accentSuccess = semantic.success

    var isMuted by rememberSaveable { mutableStateOf(false) }
    var playNonce by rememberSaveable { mutableIntStateOf(1) }
    var lastPlayedNonce by rememberSaveable { mutableIntStateOf(0) }
    val scanProgress = remember { Animatable(0f) }

    LaunchedEffect(reduced) {
        if (!reduced) {
            scanProgress.snapTo(0f)
            scanProgress.animateTo(1f, animationSpec = tween(durationMillis = 2800, easing = LinearEasing))
        } else {
            scanProgress.snapTo(1f)
        }
    }

    LaunchedEffect(isMuted, playNonce) {
        if (!isMuted && playNonce > lastPlayedNonce) {
            lastPlayedNonce = playNonce
            HealthOverdriveSfxPlayer.playOverdriveFanfare()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = semantic.cardSurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, accentSuccess.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .heightIn(max = 620.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (!reduced) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val p = scanProgress.value
                        if (p >= 0.99f) return@Canvas
                        val center = Offset(size.width * 0.5f, size.height * 0.28f)
                        for (ring in 0..2) {
                            val localT = ((p - ring * 0.22f) / 0.56f).coerceIn(0f, 1f)
                            if (localT in 0.01f..0.99f) {
                                val alpha = (1f - localT) * 0.40f
                                drawCircle(
                                    color = accentSuccess.copy(alpha = alpha),
                                    radius = 24f + localT * (size.minDimension * 0.52f),
                                    center = center,
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                        val sweepAngle = p * 2.0 * PI * 2.0
                        val dotX = center.x + cos(sweepAngle).toFloat() * 72f
                        val dotY = center.y + sin(sweepAngle).toFloat() * 72f
                        drawCircle(
                            color = primary.copy(alpha = (1f - p) * 0.75f),
                            radius = 4.dp.toPx(),
                            center = Offset(dotX, dotY)
                        )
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
                                tint = if (!isMuted) accentSuccess else semantic.mutedText
                            )
                        }
                        PresenceStatusBadge(
                            label = stringResource(R.string.diag_egg_badge),
                            color = accentSuccess,
                            showDot = true
                        )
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
                        // Direct R.raw reference ensures R8 resource shrinking preserves the GIF in release builds.
                        val gifRequest = remember(context) {
                            ImageRequest.Builder(context)
                                .data(R.raw.easter_egg_health)
                                .size(640, 360)
                                .crossfade(true)
                                .build()
                        }
                        Surface(
                            color = semantic.elevatedSurface,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, accentSuccess.copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SubcomposeAsyncImage(
                                model = gifRequest,
                                contentDescription = stringResource(R.string.diag_egg_title),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 140.dp, max = 220.dp)
                                    .clip(MaterialTheme.shapes.medium),
                                error = {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(accentSuccess.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accentSuccess, modifier = Modifier.size(32.dp))
                                    }
                                }
                            )
                        }

                        Text(
                            text = stringResource(R.string.diag_egg_title),
                            style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                        )

                        Text(
                            text = stringResource(R.string.diag_egg_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = accentSuccess,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            color = semantic.elevatedSurface.copy(alpha = 0.88f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.diag_egg_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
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
