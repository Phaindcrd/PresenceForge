package phaindcrd.presenceforge.ui.theme

import android.os.Build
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object PresenceDesignTokens {
    val CornerSmall: Dp = 12.dp
    val CornerMedium: Dp = 18.dp
    val CornerCard: Dp = 20.dp
    val SpaceSm: Dp = 8.dp
    val SpaceMd: Dp = 12.dp
    val SpaceLg: Dp = 16.dp
}

fun Modifier.smoothPressScale(pressedScale: Float = 0.97f): Modifier = composed {
    val reduced = LocalReducedMotion.current
    if (reduced) return@composed this
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )
    this.graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun ThemedCard(
    modifier: Modifier = Modifier,
    cornerDp: Int = 20,
    containerColor: Color = LocalPresenceColors.current.cardSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalPresenceColors.current
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(cornerDp.dp),
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = if (colors.isDark) 0.dp else 1.dp,
        shadowElevation = if (colors.isDark) 0.dp else 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(PresenceDesignTokens.SpaceLg), content = content)
    }
}

/**
 * Controlled glassmorphism surface:
 * - Uses soft translucent fill + theme accent sheen + subtle hairline border.
 * - Applies RenderEffect blur only on a dedicated backdrop layer on Android 12+ when enabled & not Reduced Motion,
 *   keeping all foreground text razor sharp.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerDp: Int = 20,
    glassEnabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(cornerDp.dp)
    val useBlurBackdrop = glassEnabled && !reduced && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val bgBrush = if (glassEnabled) {
        Brush.linearGradient(
            colors = listOf(
                colors.cardSurface.copy(alpha = if (colors.isDark) 0.86f else 0.92f),
                accent.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
            )
        )
    } else {
        Brush.linearGradient(listOf(colors.cardSurface, colors.cardSurface))
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (glassEnabled) accent.copy(alpha = if (colors.isDark) 0.35f else 0.25f) else colors.border,
            colors.border
        )
    )

    Surface(
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(1.dp, borderBrush),
        tonalElevation = if (colors.isDark) 0.dp else 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth().clip(shape)) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(bgBrush)
                    .then(if (useBlurBackdrop) Modifier.blur(18.dp) else Modifier)
            )
            content()
        }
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
    val spec = if (reduced) snap<Color>() else spring<Color>(stiffness = Spring.StiffnessMedium)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.elevatedSurface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by animateColorAsState(if (selected) colors.pillActiveBg else Color.Transparent, spec, label = "pillBg")
            val fg by animateColorAsState(if (selected) colors.pillActiveFg else colors.mutedText, spec, label = "pillFg")
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bg)
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = label,
                    color = fg,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}
