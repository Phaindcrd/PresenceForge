package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion
import phaindcrd.presenceforge.ui.theme.clippedClickable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val RICKROLL_URL = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"

enum class AnimeAestheticTheme(val label: String) {
    HYOUKA("Hyouka"),
    CHAINSAW_MAN("Chainsaw Man"),
    LYCORIS_RECOIL("Lycoris Recoil")
}

/**
 * Deterministic tap-sequence tracker for the Update Check Easter egg.
 * Resets cleanly after `timeoutMs` so normal single taps never trigger it.
 */
class EasterEggTapCounter(
    private val requiredTaps: Int = 5,
    private val timeoutMs: Long = 2_500L
) {
    private var count = 0
    private var lastTapMs = 0L

    fun registerTap(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lastTapMs > 0L && (nowMs - lastTapMs) > timeoutMs) {
            count = 0
        }
        lastTapMs = nowMs
        count++
        if (count >= requiredTaps) {
            count = 0
            lastTapMs = 0L
            return true
        }
        return false
    }

    fun reset() {
        count = 0
        lastTapMs = 0L
    }
}

@Composable
fun UpdateEasterEggDialog(onDismiss: () -> Unit) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary

    var selectedAesthetic by remember { mutableStateOf(AnimeAestheticTheme.HYOUKA) }
    var customGifUri by remember { mutableStateOf<Uri?>(null) }
    var linkError by remember { mutableStateOf(false) }

    val gifPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) customGifUri = uri
    }

    val gifImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
            }
            .build()
    }

    // Bounded 4-second gentle anime-inspired visual animation (respects Reduced Motion).
    val animProgress = remember(selectedAesthetic) { Animatable(0f) }
    LaunchedEffect(selectedAesthetic, reduced) {
        if (reduced) {
            animProgress.snapTo(0.6f)
        } else {
            animProgress.snapTo(0f)
            animProgress.animateTo(1f, tween(durationMillis = 4000, easing = LinearEasing))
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
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = semantic.mutedText)
                    }
                }

                // Original anime-inspired visual banner OR optional user-provided local GIF
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(semantic.elevatedSurface)
                ) {
                    if (customGifUri != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(customGifUri).crossfade(true).build(),
                            imageLoader = gifImageLoader,
                            contentDescription = selectedAesthetic.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        OriginalAnimeAestheticCanvas(
                            aesthetic = selectedAesthetic,
                            progress = animProgress.value,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Aesthetic switcher + optional user GIF picker (zero unlicensed bundled clips)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimeAestheticTheme.entries.forEach { style ->
                        FilterChip(
                            selected = customGifUri == null && selectedAesthetic == style,
                            onClick = { customGifUri = null; selectedAesthetic = style },
                            label = { Text(style.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Exact humorous developer message
                Text(
                    text = stringResource(R.string.update_egg_message),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Exact Rickroll clickable link opening official YouTube video safely
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clippedClickable(shape = RoundedCornerShape(12.dp), role = Role.Button) {
                            val opened = runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RICKROLL_URL)))
                            }.isSuccess
                            linkError = !opened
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

                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { gifPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.GifBox, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.update_egg_pick_gif), maxLines = 1)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * Original, lightweight, royalty-free anime-inspired Canvas art:
 * - Hyouka: warm golden afternoon library bokeh & drifting light motes.
 * - Chainsaw Man: amber-crimson kinetic sparks & diagonal energy slashes.
 * - Lycoris Recoil: twilight indigo sky with drifting crimson-pink petals.
 */
@Composable
private fun OriginalAnimeAestheticCanvas(
    aesthetic: AnimeAestheticTheme,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val (bgTop, bgBot, accentA, accentB) = when (aesthetic) {
            AnimeAestheticTheme.HYOUKA -> listOf(Color(0xFF1F2A2E), Color(0xFF3E3427), Color(0xFFF3D28A), Color(0xFF8CD4C4))
            AnimeAestheticTheme.CHAINSAW_MAN -> listOf(Color(0xFF1B1014), Color(0xFF3B151A), Color(0xFFFF6B35), Color(0xFFE63946))
            AnimeAestheticTheme.LYCORIS_RECOIL -> listOf(Color(0xFF14182E), Color(0xFF321B2E), Color(0xFFF25C78), Color(0xFF7AD3E8))
        }
        drawRect(brush = Brush.linearGradient(colors = listOf(bgTop, bgBot)))

        val count = 14
        for (i in 0 until count) {
            val seed = (i * 37 + 13) % 100 / 100f
            val x = ((seed + progress * (0.18f + (i % 3) * 0.06f)) % 1f) * size.width
            val y = (((i * 29) % 100) / 100f + sin((progress * 2 * PI + i).toDouble()).toFloat() * 0.06f) * size.height
            val col = if (i % 2 == 0) accentA else accentB

            when (aesthetic) {
                AnimeAestheticTheme.HYOUKA -> {
                    val r = 8f + (i % 4) * 5f
                    drawCircle(color = col.copy(alpha = 0.28f), radius = r, center = Offset(x, y))
                    drawCircle(color = col.copy(alpha = 0.65f), radius = r * 0.35f, center = Offset(x, y))
                }
                AnimeAestheticTheme.CHAINSAW_MAN -> {
                    val len = 18f + (i % 3) * 12f
                    drawLine(
                        color = col.copy(alpha = 0.72f),
                        start = Offset(x - len, y + len * 0.4f),
                        end = Offset(x + len, y - len * 0.4f),
                        strokeWidth = 3f
                    )
                }
                AnimeAestheticTheme.LYCORIS_RECOIL -> {
                    val angle = progress * 3f + i
                    val dx = cos(angle.toDouble()).toFloat() * 7f
                    val dy = sin(angle.toDouble()).toFloat() * 5f
                    drawLine(
                        color = col.copy(alpha = 0.78f),
                        start = Offset(x - dx, y - dy),
                        end = Offset(x + dx, y + dy),
                        strokeWidth = 5f
                    )
                }
            }
        }
    }
}
