package phaindcrd.presenceforge.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class PresenceSemanticColors(
    val isDark: Boolean,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val border: Color,
    val mutedText: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val pillActiveBg: Color,
    val pillActiveFg: Color
)

private val DarkSemantic = PresenceSemanticColors(
    isDark = true,
    cardSurface = Color(0xFF16181C),
    elevatedSurface = Color(0xFF21242B),
    border = Color(0xFF2A2E37),
    mutedText = Color(0xFF9EA4B0),
    success = Color(0xFF4CC38A),
    warning = Color(0xFFE8B054),
    error = Color(0xFFEF6060),
    pillActiveBg = Color(0xFFF3F4F6),
    pillActiveFg = Color(0xFF0E1014)
)

private val LightSemantic = PresenceSemanticColors(
    isDark = false,
    cardSurface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFF0F2F6),
    border = Color(0xFFDCDFE6),
    mutedText = Color(0xFF5A606E),
    success = Color(0xFF1A8A54),
    warning = Color(0xFFB36D09),
    error = Color(0xFFC83232),
    pillActiveBg = Color(0xFF181A20),
    pillActiveFg = Color(0xFFFFFFFF)
)

val LocalPresenceColors = staticCompositionLocalOf { DarkSemantic }
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun PresenceForgeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorTheme: AppColorTheme = AppColorTheme.SAGE_MINT,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val reducedMotion = rememberReducedMotion()
    val colorSpec = if (reducedMotion) snap<Color>() else spring<Color>(stiffness = Spring.StiffnessMediumLow)

    val targetPrimary = if (isDark) colorTheme.darkPrimary else colorTheme.lightPrimary
    val targetOnPrimary = if (isDark) colorTheme.darkOnPrimary else colorTheme.lightOnPrimary
    val targetContainer = if (isDark) colorTheme.darkContainer else colorTheme.lightContainer
    val semantic = if (isDark) DarkSemantic else LightSemantic

    val primary by animateColorAsState(targetPrimary, colorSpec, label = "primary")
    val onPrimary by animateColorAsState(targetOnPrimary, colorSpec, label = "onPrimary")
    val primaryContainer by animateColorAsState(targetContainer, colorSpec, label = "primaryContainer")
    val bg by animateColorAsState(if (isDark) Color(0xFF090A0C) else Color(0xFFF4F5F8), colorSpec, label = "bg")
    val surface by animateColorAsState(if (isDark) Color(0xFF111317) else Color(0xFFFFFFFF), colorSpec, label = "surface")

    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFFF3F4F6),
            secondary = primary,
            onSecondary = onPrimary,
            background = bg,
            onBackground = Color(0xFFF3F4F6),
            surface = surface,
            onSurface = Color(0xFFF3F4F6),
            surfaceVariant = semantic.cardSurface,
            onSurfaceVariant = semantic.mutedText,
            outline = semantic.border,
            error = semantic.error
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF14171F),
            secondary = primary,
            onSecondary = onPrimary,
            background = bg,
            onBackground = Color(0xFF14171F),
            surface = surface,
            onSurface = Color(0xFF14171F),
            surfaceVariant = semantic.elevatedSurface,
            onSurfaceVariant = semantic.mutedText,
            outline = semantic.border,
            error = semantic.error
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalPresenceColors provides semantic,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
