package phaindcrd.presenceforge.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion
import phaindcrd.presenceforge.ui.theme.PresenceEmphasizedEasing

/**
 * Sleek, GPU-accelerated cold-start overlay for PresenceForge.
 * - Uses pure `graphicsLayer` transforms + a single lightweight orbital Canvas (60-120 FPS safe).
 * - Renders over `PresenceForgeNavHost` while the main workspace initializes underneath.
 * - Tap anywhere to skip immediately; bypasses instantly when Reduced Motion is enabled.
 */
@Composable
fun PresenceStartingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.background
    val onBg = MaterialTheme.colorScheme.onBackground

    var dismissed by remember { mutableStateOf(false) }
    val entrance = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val ringProgress = remember { Animatable(0f) }

    val appIconBitmap = remember(context) {
        runCatching {
            context.packageManager
                .getApplicationIcon(context.applicationInfo)
                .toBitmap(width = 192, height = 192)
                .asImageBitmap()
        }.getOrNull()
    }

    LaunchedEffect(reduced) {
        if (reduced) {
            onFinished()
            return@LaunchedEffect
        }
        launch {
            ringProgress.animateTo(1f, tween(durationMillis = 740, easing = PresenceEmphasizedEasing))
        }
        entrance.animateTo(1f, tween(durationMillis = 440, easing = PresenceEmphasizedEasing))
        delay(280L)
        if (!dismissed) {
            exitAlpha.animateTo(0f, tween(durationMillis = 220, easing = PresenceEmphasizedEasing))
            if (!dismissed) {
                dismissed = true
                onFinished()
            }
        }
    }

    val skipInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(bg)
            .clickable(
                interactionSource = skipInteraction,
                indication = null
            ) {
                if (!dismissed) {
                    dismissed = true
                    onFinished()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Subtle architectural radial ambience + precision orbital ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 1f) return@Canvas
            val p = ringProgress.value
            val center = Offset(size.width * 0.5f, size.height * 0.45f)
            val glowRadius = (size.minDimension * (0.34f + 0.12f * p)).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to primary.copy(alpha = (if (semantic.isDark) 0.16f else 0.10f) * entrance.value),
                    0.55f to primary.copy(alpha = 0.04f * entrance.value),
                    1.0f to Color.Transparent,
                    center = center,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = center
            )

            // Crisp expanding concentric rings
            val ringRadius1 = 56.dp.toPx() + 44.dp.toPx() * p
            val ringAlpha1 = ((1f - p * 0.65f) * 0.28f * entrance.value).coerceIn(0f, 1f)
            drawCircle(
                color = primary.copy(alpha = ringAlpha1),
                radius = ringRadius1,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            val ringRadius2 = 76.dp.toPx() + 72.dp.toPx() * p
            val ringAlpha2 = ((1f - p * 0.8f) * 0.14f * entrance.value).coerceIn(0f, 1f)
            drawCircle(
                color = onBg.copy(alpha = ringAlpha2),
                radius = ringRadius2,
                center = center,
                style = Stroke(width = 0.75.dp.toPx())
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .offset(y = (-24).dp)
                .graphicsLayer {
                    val e = entrance.value
                    alpha = e
                    val s = 0.92f + 0.08f * e
                    scaleX = s
                    scaleY = s
                    translationY = (1f - e) * 24f
                }
        ) {
            // Precision glass emblem container
            Surface(
                color = semantic.cardSurface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, semantic.border),
                shadowElevation = if (semantic.isDark) 0.dp else 6.dp,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    if (appIconBitmap != null) {
                        Image(
                            bitmap = appIconBitmap,
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.app_name),
                            tint = primary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = onBg,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.about_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = semantic.mutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 280.dp)
            )

            Spacer(Modifier.height(22.dp))

            // Slim minimal progress indicator bar
            Canvas(modifier = Modifier.width(108.dp).height(3.dp)) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = semantic.border.copy(alpha = 0.6f),
                    size = size,
                    cornerRadius = r
                )
                val fillW = (size.width * ringProgress.value).coerceIn(0f, size.width)
                if (fillW > 0.5f) {
                    drawRoundRect(
                        color = primary,
                        size = Size(fillW, size.height),
                        cornerRadius = r
                    )
                }
            }
        }

        // Minimal version pill anchored cleanly near the bottom inset
        Surface(
            color = semantic.elevatedSurface.copy(alpha = 0.85f),
            shape = CircleShape,
            border = BorderStroke(0.75.dp, semantic.border),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer { alpha = entrance.value * 0.88f }
        ) {
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = semantic.mutedText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}
