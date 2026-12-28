package phaindcrd.presenceforge.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs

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

private val DefaultDarkSemantic = PresenceSemanticColors(
    isDark = true,
    cardSurface = Color(0xFF181C24),
    elevatedSurface = Color(0xFF222732),
    border = Color(0xFF2D3340),
    mutedText = Color(0xFF9AA3B2),
    success = Color(0xFF4CC38A),
    warning = Color(0xFFE8B054),
    error = Color(0xFFEF6060),
    pillActiveBg = Color(0xFFEDF1F7),
    pillActiveFg = Color(0xFF101318)
)

val LocalPresenceColors = compositionLocalOf { DefaultDarkSemantic }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalCornerRadiusDp = staticCompositionLocalOf { CustomizationPrefs.DEFAULT_CORNER_DP }

private val SystemScriptFallbackLangs = setOf("hi", "lo", "km", "ja", "ko", "zh")

fun buildPresenceShapes(cornerDp: Int): Shapes {
    val c = cornerDp.coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP)
    return Shapes(
        extraSmall = RoundedCornerShape((c * 0.35f).dp),
        small = RoundedCornerShape((c * 0.65f).dp),
        medium = RoundedCornerShape(c.dp),
        large = RoundedCornerShape((c * 1.15f).coerceAtMost(32f).dp),
        extraLarge = RoundedCornerShape((c * 1.35f).coerceAtMost(36f).dp)
    )
}

private fun readReducedMotionSetting(context: android.content.Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reduced by remember(context) { mutableStateOf(readReducedMotionSetting(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduced = readReducedMotionSetting(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return reduced
}

@Composable
fun PresenceForgeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorTheme: AppColorTheme = AppColorTheme.MIDNIGHT_GRAPHITE,
    fontFamily: AppFontFamily = AppFontFamily.NUNITO,
    uiScalePct: Int = CustomizationPrefs.DEFAULT_UI_SCALE_PCT,
    cornerRadiusDp: Int = CustomizationPrefs.DEFAULT_CORNER_DP,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val reducedMotion = rememberReducedMotion()
    val colorSpec = remember(reducedMotion) {
        if (reducedMotion) snap<Color>() else spring<Color>(stiffness = Spring.StiffnessMediumLow)
    }

    val p = remember(colorTheme, isDark) { colorTheme.palette(isDark) }
    val primary by animateColorAsState(p.primary, colorSpec, label = "primary")
    val onPrimary by animateColorAsState(p.onPrimary, colorSpec, label = "onPrimary")
    val primaryContainer by animateColorAsState(p.primaryContainer, colorSpec, label = "primaryContainer")
    val bg by animateColorAsState(p.background, colorSpec, label = "bg")
    val surface by animateColorAsState(p.surface, colorSpec, label = "surface")
    val cardSurface by animateColorAsState(p.cardSurface, colorSpec, label = "cardSurface")
    val elevatedSurface by animateColorAsState(p.elevatedSurface, colorSpec, label = "elevatedSurface")
    val border by animateColorAsState(p.border, colorSpec, label = "border")

    val semantic = remember(isDark, cardSurface, elevatedSurface, border, p) {
        PresenceSemanticColors(
            isDark = isDark,
            cardSurface = cardSurface,
            elevatedSurface = elevatedSurface,
            border = border,
            mutedText = p.mutedText,
            success = if (isDark) Color(0xFF4CC38A) else Color(0xFF15804A),
            warning = if (isDark) Color(0xFFE8B054) else Color(0xFFA86407),
            error = if (isDark) Color(0xFFEF6060) else Color(0xFFC52C2C),
            pillActiveBg = p.pillActiveBg,
            pillActiveFg = p.pillActiveFg
        )
    }

    val scheme = remember(isDark, primary, onPrimary, primaryContainer, bg, surface, cardSurface, elevatedSurface, border, p, semantic.error) {
        if (isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = p.onPrimaryContainer,
                secondary = primary,
                onSecondary = onPrimary,
                secondaryContainer = primaryContainer,
                onSecondaryContainer = p.onPrimaryContainer,
                background = bg,
                onBackground = p.onSurface,
                surface = surface,
                onSurface = p.onSurface,
                surfaceVariant = cardSurface,
                onSurfaceVariant = p.mutedText,
                outline = border,
                outlineVariant = border.copy(alpha = 0.6f),
                error = semantic.error,
                onError = Color(0xFF2B0707)
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = p.onPrimaryContainer,
                secondary = primary,
                onSecondary = onPrimary,
                secondaryContainer = primaryContainer,
                onSecondaryContainer = p.onPrimaryContainer,
                background = bg,
                onBackground = p.onSurface,
                surface = surface,
                onSurface = p.onSurface,
                surfaceVariant = elevatedSurface,
                onSurfaceVariant = p.mutedText,
                outline = border,
                outlineVariant = border.copy(alpha = 0.6f),
                error = semantic.error,
                onError = Color.White
            )
        }
    }

    val activeLang = LocalConfiguration.current.locales[0]?.language.orEmpty()
    // Bundled Latin/Vietnamese/Cyrillic fonts fall back safely to Android system Noto fonts for Indic/SEA/CJK scripts.
    val requiresSystemScriptFallback = activeLang in SystemScriptFallbackLangs
    val typography = remember(fontFamily, requiresSystemScriptFallback) {
        val resolved = if (requiresSystemScriptFallback) FontFamily.Default else fontFamily.toComposeFontFamily()
        buildPresenceTypography(resolved)
    }

    val clampedCorner = cornerRadiusDp.coerceIn(CustomizationPrefs.MIN_CORNER_DP, CustomizationPrefs.MAX_CORNER_DP)
    val shapes = remember(clampedCorner) { buildPresenceShapes(clampedCorner) }

    val baseDensity = LocalDensity.current
    val effectiveDensity = remember(baseDensity, uiScalePct) {
        val multiplier = CustomizationPrefs.BASELINE_DENSITY_FACTOR *
            CustomizationPrefs.computeUserScaleMultiplier(uiScalePct)
        Density(
            density = (baseDensity.density * multiplier).coerceAtLeast(1f),
            fontScale = baseDensity.fontScale
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, isDark) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalDensity provides effectiveDensity,
        LocalPresenceColors provides semantic,
        LocalReducedMotion provides reducedMotion,
        LocalCornerRadiusDp provides clampedCorner
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
