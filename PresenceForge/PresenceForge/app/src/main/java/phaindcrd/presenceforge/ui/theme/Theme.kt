package phaindcrd.presenceforge.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color

val AmoledBlack = Color(0xFF000000)
val SurfaceDark = Color(0xFF111215)
val SurfaceCard = Color(0xFF17181C)
val SurfaceElevated = Color(0xFF22242A)
val HairlineBorder = Color(0xFF2A2D34)
val PillWhite = Color(0xFFF4F5F7)
val MutedGrey = Color(0xFF9EA3AE)
val SuccessGreen = Color(0xFF4CC38A)
val ErrorRed = Color(0xFFE55353)
val WarningAmber = Color(0xFFE0A958)

@Composable
fun PresenceForgeTheme(colorTheme: AppColorTheme = AppColorTheme.SAGE_MINT, content: @Composable () -> Unit) {
    val spec = spring<Color>(stiffness = Spring.StiffnessMediumLow)
    val primary by animateColorAsState(colorTheme.accent, spec, label = "primary")
    val primaryContainer by animateColorAsState(colorTheme.accentSoft, spec, label = "primaryContainer")
    val onPrimary by animateColorAsState(colorTheme.onAccent, spec, label = "onPrimary")

    val scheme = darkColorScheme(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = primaryContainer, onPrimaryContainer = Color(0xFFF2F3F5),
        secondary = primary, onSecondary = onPrimary,
        background = AmoledBlack, onBackground = Color(0xFFF4F5F7),
        surface = SurfaceDark, onSurface = Color(0xFFF4F5F7),
        surfaceVariant = SurfaceCard, onSurfaceVariant = MutedGrey,
        outline = HairlineBorder, error = ErrorRed
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
