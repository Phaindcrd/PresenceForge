package phaindcrd.presenceforge.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object PresenceDesignTokens {
    val CornerSmall: Dp = 10.dp
    val CornerMedium: Dp = 14.dp
    val CornerCard: Dp = 14.dp
    val SpaceSm: Dp = 6.dp
    val SpaceMd: Dp = 10.dp
    val SpaceLg: Dp = 14.dp
}

/**
 * Observes a shared `MutableInteractionSource` so press-scale actually tracks the control's
 * real pressed state instead of creating an isolated, unused interaction source.
 */
fun Modifier.smoothPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.98f
): Modifier = composed {
    val reduced = LocalReducedMotion.current
    if (reduced) return@composed this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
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
fun ThemedCard(
    modifier: Modifier = Modifier,
    cornerDp: Int? = null,
    containerColor: Color = LocalPresenceColors.current.cardSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalPresenceColors.current
    val shape = if (cornerDp != null) RoundedCornerShape(cornerDp.dp) else MaterialTheme.shapes.medium
    Surface(
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, colors.border),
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
    val spec = if (reduced) snap<Color>() else spring<Color>(stiffness = Spring.StiffnessMedium)
    val outerShape = RoundedCornerShape(globalCorner.dp)
    val itemShape = RoundedCornerShape((globalCorner * 0.78f).dp)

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
