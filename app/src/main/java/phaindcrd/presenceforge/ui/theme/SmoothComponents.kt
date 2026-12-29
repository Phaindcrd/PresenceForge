package phaindcrd.presenceforge.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

val PresenceEmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

object PresenceDesignTokens {
    val CornerSmall: Dp = 10.dp
    val CornerMedium: Dp = 14.dp
    val CornerCard: Dp = 14.dp
    val SpaceSm: Dp = 6.dp
    val SpaceMd: Dp = 10.dp
    val SpaceLg: Dp = 14.dp
    val ButtonHeight: Dp = 46.dp
    val ButtonHeightCompact: Dp = 40.dp
    val IconSizeSm: Dp = 16.dp
    val IconSizeMd: Dp = 18.dp
    const val MotionExpandMs: Int = 180
    const val MotionCollapseMs: Int = 140
}

private val SmoothExpandEnter: EnterTransition =
    fadeIn(tween(PresenceDesignTokens.MotionExpandMs, easing = PresenceEmphasizedEasing)) +
        expandVertically(tween(PresenceDesignTokens.MotionExpandMs, easing = PresenceEmphasizedEasing))

private val SmoothCollapseExit: ExitTransition =
    fadeOut(tween(PresenceDesignTokens.MotionCollapseMs, easing = PresenceEmphasizedEasing)) +
        shrinkVertically(tween(PresenceDesignTokens.MotionCollapseMs, easing = PresenceEmphasizedEasing))

private val PressScaleSpring = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
private val SliderGlowSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
private val ButtonPaddingCompact = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
private val ButtonPaddingRegular = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
private val OutlinedPaddingCompact = PaddingValues(horizontal = 11.dp, vertical = 0.dp)
private val OutlinedPaddingRegular = PaddingValues(horizontal = 14.dp, vertical = 0.dp)

/**
 * Observes a shared `MutableInteractionSource` so press-scale tracks the control's real pressed
 * state on the GPU render layer without triggering layout passes.
 */
fun Modifier.smoothPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.975f
): Modifier = composed {
    val reduced = LocalReducedMotion.current
    if (reduced) return@composed this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = PressScaleSpring,
        label = "pressScale"
    )
    this.graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Shape-clipped clickable modifier that ensures the Material ripple always respects
 * the visible rounded/circular boundary (preventing harsh rectangular/square flashes).
 */
fun Modifier.clippedClickable(
    shape: Shape? = null,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = composed {
    val resolvedShape = shape ?: MaterialTheme.shapes.small
    val interactionSource = remember { MutableInteractionSource() }
    this
        .clip(resolvedShape)
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true),
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

@Composable
fun MotionAwareAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reduced = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduced) EnterTransition.None else SmoothExpandEnter,
        exit = if (reduced) ExitTransition.None else SmoothCollapseExit
    ) {
        content()
    }
}

@Composable
fun PresencePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    isDestructive: Boolean = false,
    compact: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val semantic = LocalPresenceColors.current
    val interaction = remember { MutableInteractionSource() }
    val container = if (isDestructive) semantic.error else MaterialTheme.colorScheme.primary
    val content = if (isDestructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
    val height = if (compact) PresenceDesignTokens.ButtonHeightCompact else PresenceDesignTokens.ButtonHeight
    val shape = if (compact) MaterialTheme.shapes.small else MaterialTheme.shapes.medium
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = interaction,
        shape = shape,
        contentPadding = if (compact) ButtonPaddingCompact else ButtonPaddingRegular,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = semantic.elevatedSurface,
            disabledContentColor = semantic.mutedText.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .heightIn(min = height)
            .smoothPressScale(interaction)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = if (enabled) content else semantic.mutedText
            )
            Spacer(Modifier.width(8.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(PresenceDesignTokens.IconSizeMd)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PresenceSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val semantic = LocalPresenceColors.current
    val interaction = remember { MutableInteractionSource() }
    val height = if (compact) PresenceDesignTokens.ButtonHeightCompact else PresenceDesignTokens.ButtonHeight
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = interaction,
        shape = MaterialTheme.shapes.small,
        contentPadding = if (compact) ButtonPaddingCompact else ButtonPaddingRegular,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            disabledContainerColor = semantic.elevatedSurface,
            disabledContentColor = semantic.mutedText.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .heightIn(min = height)
            .smoothPressScale(interaction)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.width(6.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(PresenceDesignTokens.IconSizeSm)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PresenceOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    isDestructive: Boolean = false,
    compact: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val semantic = LocalPresenceColors.current
    val interaction = remember { MutableInteractionSource() }
    val height = if (compact) PresenceDesignTokens.ButtonHeightCompact else PresenceDesignTokens.ButtonHeight
    val fg = if (isDestructive) semantic.error else MaterialTheme.colorScheme.onSurface
    val borderColor = when {
        !enabled -> semantic.border.copy(alpha = 0.45f)
        isDestructive -> semantic.error.copy(alpha = 0.55f)
        else -> semantic.border
    }
    val border = remember(borderColor) { BorderStroke(1.dp, borderColor) }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = interaction,
        shape = MaterialTheme.shapes.small,
        border = border,
        contentPadding = if (compact) OutlinedPaddingCompact else OutlinedPaddingRegular,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = fg,
            disabledContentColor = semantic.mutedText.copy(alpha = 0.65f)
        ),
        modifier = modifier
            .heightIn(min = height)
            .smoothPressScale(interaction)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = fg
            )
            Spacer(Modifier.width(6.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(PresenceDesignTokens.IconSizeSm)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PresenceStatusBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    val shape = MaterialTheme.shapes.extraSmall
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(color.copy(alpha = 0.14f), shape)
            .border(0.75.dp, color.copy(alpha = 0.30f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        if (showDot) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ThemedCard(
    modifier: Modifier = Modifier,
    cornerDp: Int? = null,
    containerColor: Color = LocalPresenceColors.current.cardSurface,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalPresenceColors.current
    val customShape = remember(cornerDp) { cornerDp?.let { RoundedCornerShape(it.dp) } }
    val shape = customShape ?: MaterialTheme.shapes.medium
    val effectiveBorderColor = borderColor ?: colors.border
    val border = remember(effectiveBorderColor) { BorderStroke(1.dp, effectiveBorderColor) }
    Surface(
        color = containerColor,
        shape = shape,
        border = border,
        tonalElevation = 0.dp,
        shadowElevation = if (colors.isDark) 0.dp else 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(PresenceDesignTokens.SpaceLg), content = content)
    }
}

@Composable
fun PillSegmentRow(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val globalCorner = LocalCornerRadiusDp.current
    val spec = remember(reduced) { if (reduced) snap<Color>() else spring<Color>(stiffness = Spring.StiffnessMedium) }
    val outerShape = remember(globalCorner) { RoundedCornerShape(globalCorner.dp) }
    val itemShape = remember(globalCorner) { RoundedCornerShape((globalCorner * 0.78f).dp) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(colors.elevatedSurface)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEachIndexed { idx, label ->
            val isSelected = idx == selectedIndex
            val bg by animateColorAsState(if (isSelected) colors.pillActiveBg else Color.Transparent, spec, label = "pillBg")
            val fg by animateColorAsState(if (isSelected) colors.pillActiveFg else colors.mutedText, spec, label = "pillFg")
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .background(bg, itemShape)
                    .semantics { selected = isSelected }
                    .clippedClickable(shape = itemShape, role = Role.Tab) { onSelect(idx) }
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = label,
                    color = fg,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Custom precision slider replacing Material 3's default dotted/oversized-halo slider.
 * Features a clean pill track, zero tick-dot clutter, and a mathematically centered radial press
 * glow + subtle tactile thumb lift on drag.
 */
@Composable
fun PresenceSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    stepSize: Float = 1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val density = LocalDensity.current

    var isPressed by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(1f) }

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val glowProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = if (reduced) snap() else SliderGlowSpring,
        label = "sliderGlow"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1.14f else 1f,
        animationSpec = if (reduced) snap() else SliderGlowSpring,
        label = "sliderThumbScale"
    )

    val thumbPaddingPx = with(density) { 14.dp.toPx() }
    val trackHeightPx = with(density) { 6.dp.toPx() }
    val baseThumbRadiusPx = with(density) { 9.5.dp.toPx() }

    fun snapToRange(raw: Float): Float {
        val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
        if (stepSize <= 0f) return clamped
        val steps = ((clamped - valueRange.start) / stepSize).roundToInt()
        return (valueRange.start + steps * stepSize).coerceIn(valueRange.start, valueRange.endInclusive)
    }

    fun valueForX(x: Float): Float {
        val usable = (widthPx - thumbPaddingPx * 2f).coerceAtLeast(1f)
        val frac = ((x - thumbPaddingPx) / usable).coerceIn(0f, 1f)
        return snapToRange(valueRange.start + frac * span)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                setProgress { target ->
                    if (!enabled) return@setProgress false
                    latestOnValueChange(snapToRange(target))
                    latestOnFinished?.invoke()
                    true
                }
            }
            .pointerInput(enabled, valueRange, stepSize) {
                if (!enabled) return@pointerInput
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    var pointerId = down.id
                    var draggingHorizontally = false
                    var cancelledForScroll = false
                    var committedValue = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                if (!draggingHorizontally && !cancelledForScroll) {
                                    latestOnValueChange(valueForX(down.position.x))
                                    committedValue = true
                                }
                                change.consume()
                                break
                            }
                            val totalDx = kotlin.math.abs(change.position.x - down.position.x)
                            val totalDy = kotlin.math.abs(change.position.y - down.position.y)
                            if (!draggingHorizontally) {
                                if (totalDy > touchSlop && totalDy > totalDx) {
                                    cancelledForScroll = true
                                    break
                                }
                                if (totalDx > touchSlop * 0.5f && totalDx >= totalDy) {
                                    draggingHorizontally = true
                                }
                            }
                            if (draggingHorizontally) {
                                change.consume()
                                latestOnValueChange(valueForX(change.position.x))
                                committedValue = true
                            }
                            pointerId = change.id
                        }
                    } finally {
                        isPressed = false
                        if (committedValue) {
                            latestOnFinished?.invoke()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val trackStart = thumbPaddingPx
            val trackEnd = (size.width - thumbPaddingPx).coerceAtLeast(trackStart + 1f)
            val trackWidth = trackEnd - trackStart
            val thumbX = trackStart + trackWidth * fraction
            val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

            // Inactive track pill
            drawRoundRect(
                color = semantic.elevatedSurface,
                topLeft = Offset(trackStart, centerY - trackHeightPx / 2f),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = corner
            )
            drawRoundRect(
                color = semantic.border.copy(alpha = 0.65f),
                topLeft = Offset(trackStart, centerY - trackHeightPx / 2f),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )

            // Active filled track pill
            val activeWidth = (thumbX - trackStart).coerceAtLeast(0f)
            if (activeWidth > 0.5f) {
                val activeColor = if (enabled) primary else semantic.mutedText.copy(alpha = 0.5f)
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(trackStart, centerY - trackHeightPx / 2f),
                    size = Size(activeWidth, trackHeightPx),
                    cornerRadius = corner
                )
            }

            // Centered soft radial press glow + crisp outer ring (only while pressed/dragging)
            val thumbCenter = Offset(thumbX, centerY)
            if (glowProgress > 0.01f && size.width > 1f && size.height > 1f) {
                val outerGlowRadius = (baseThumbRadiusPx * (1.55f + 0.70f * glowProgress)).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to primary.copy(alpha = 0.34f * glowProgress),
                        0.58f to primary.copy(alpha = 0.14f * glowProgress),
                        1.0f to Color.Transparent,
                        center = thumbCenter,
                        radius = outerGlowRadius
                    ),
                    radius = outerGlowRadius,
                    center = thumbCenter
                )
                drawCircle(
                    color = primary.copy(alpha = 0.42f * glowProgress),
                    radius = baseThumbRadiusPx * thumbScale + 3.dp.toPx(),
                    center = thumbCenter,
                    style = Stroke(width = 1.25.dp.toPx())
                )
            }

            // Precision thumb: crisp rim + primary core + subtle inner highlight
            val thumbRadius = baseThumbRadiusPx * thumbScale
            drawCircle(
                color = surfaceColor,
                radius = thumbRadius + 1.5.dp.toPx(),
                center = thumbCenter
            )
            drawCircle(
                color = if (enabled) primary else semantic.mutedText,
                radius = thumbRadius,
                center = thumbCenter
            )
            drawCircle(
                color = onPrimary.copy(alpha = if (isPressed) 0.96f else 0.85f),
                radius = thumbRadius * 0.34f,
                center = thumbCenter
            )
        }
    }
}
