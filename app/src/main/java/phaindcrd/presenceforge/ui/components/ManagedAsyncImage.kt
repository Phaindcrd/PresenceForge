package phaindcrd.presenceforge.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.TemplateArtworkResolver
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion

enum class ImageSourceKind { EMPTY, REMOTE_HTTPS, REMOTE_HTTP_CLEARTEXT, LOCAL_URI, DISCORD_ASSET_KEY }

object ImageSourceClassifier {
    fun classify(raw: String): ImageSourceKind {
        val v = raw.trim()
        return when {
            v.isEmpty() -> ImageSourceKind.EMPTY
            v.startsWith("https://", ignoreCase = true) -> ImageSourceKind.REMOTE_HTTPS
            v.startsWith("http://", ignoreCase = true) -> ImageSourceKind.REMOTE_HTTP_CLEARTEXT
            v.startsWith("file://", ignoreCase = true) || v.startsWith("content://", ignoreCase = true) ->
                ImageSourceKind.LOCAL_URI
            else -> ImageSourceKind.DISCORD_ASSET_KEY
        }
    }

    fun isRenderableByCoil(raw: String): Boolean {
        val kind = classify(raw)
        return kind == ImageSourceKind.REMOTE_HTTPS || kind == ImageSourceKind.LOCAL_URI
    }
}

object ManagedImageFallbackPolicy {
    /**
     * Prevents flashing an unrelated legacy `tpl_*` fallback drawable while a remote HTTPS or
     * local image is loading. Callers must opt in explicitly via [allowFallbackWhileLoading]
     * if they want the fallback painted during the loading phase.
     */
    fun shouldShowFallbackWhileLoading(
        kind: ImageSourceKind,
        hasFallbackDrawable: Boolean,
        allowFallbackWhileLoading: Boolean = false
    ): Boolean {
        if (!hasFallbackDrawable) return false
        return when (kind) {
            ImageSourceKind.REMOTE_HTTPS, ImageSourceKind.LOCAL_URI -> allowFallbackWhileLoading
            ImageSourceKind.EMPTY, ImageSourceKind.DISCORD_ASSET_KEY, ImageSourceKind.REMOTE_HTTP_CLEARTEXT -> true
        }
    }

    /**
     * Preserves legitimate offline/error fallback when a remote load fails and inline retry UI
     * is not requested.
     */
    fun shouldShowFallbackOnError(
        hasFallbackDrawable: Boolean,
        showRetryOnError: Boolean
    ): Boolean = hasFallbackDrawable && !showRetryOnError

    /**
     * Resolves a bundled local drawable resource only when the source is an explicit bundled
     * `DISCORD_ASSET_KEY` (e.g. legacy `tpl_*` saved preset) or `EMPTY` key, never masking a
     * resolved remote HTTPS artwork URL.
     */
    fun resolveBundledDrawableForKey(
        effectiveSource: String,
        kind: ImageSourceKind,
        fallbackDrawableRes: Int?
    ): Int? = when (kind) {
        ImageSourceKind.DISCORD_ASSET_KEY -> TemplateArtworkResolver.resolveDrawableRes(effectiveSource) ?: fallbackDrawableRes
        ImageSourceKind.EMPTY -> fallbackDrawableRes
        else -> null
    }
}

/**
 * Shared Coil image component with:
 * - Explicit target pixel sizing to prevent decoding full-res images into small thumbnails.
 * - Debounced remote HTTPS loading so typing URLs does not trigger continuous network requests.
 * - Graceful cleartext `http://` rejection aligned with `cleartextTrafficPermitted="false"`.
 * - Neutral loading surface for remote artwork (never flashing unrelated legacy fallback drawables),
 *   while preserving offline/error fallback and optional inline Retry action.
 */
@Composable
fun ManagedAsyncImage(
    source: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetSizePx: Int = 256,
    showRetryOnError: Boolean = false,
    remoteDebounceMs: Long = 300L,
    @androidx.annotation.DrawableRes fallbackDrawableRes: Int? = null,
    @androidx.annotation.RawRes animatedPreviewRes: Int? = null,
    allowFallbackWhileLoading: Boolean = false,
    filterQuality: FilterQuality = FilterQuality.High,
    showLoadingSpinner: Boolean = true
) {
    val semantic = LocalPresenceColors.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val dynamicArtworkVersion = phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver.dynamicVersion
    val effectiveSource = remember(source, dynamicArtworkVersion) {
        val trimmed = source.trim()
        if (ImageSourceClassifier.classify(trimmed) == ImageSourceKind.DISCORD_ASSET_KEY) {
            phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver.resolveDynamicPublicUrl(trimmed) ?: trimmed
        } else {
            trimmed
        }
    }
    val kind = remember(effectiveSource) { ImageSourceClassifier.classify(effectiveSource) }

    val bundledDrawableRes = remember(effectiveSource, kind, fallbackDrawableRes) {
        ManagedImageFallbackPolicy.resolveBundledDrawableForKey(effectiveSource, kind, fallbackDrawableRes)
    }

    // If an explicit in-app animated preview raw GIF resource is supplied and motion is enabled,
    // render it locally via Coil's ImageDecoderDecoder/GifDecoder (never sent as a local path to Discord).
    if (animatedPreviewRes != null && !reducedMotion && (kind == ImageSourceKind.EMPTY || kind == ImageSourceKind.DISCORD_ASSET_KEY)) {
        val rawRequest = remember(animatedPreviewRes, targetSizePx, context) {
            ImageRequest.Builder(context)
                .data(animatedPreviewRes)
                .size(targetSizePx)
                .crossfade(false)
                .build()
        }
        SubcomposeAsyncImage(
            model = rawRequest,
            contentDescription = contentDescription,
            contentScale = contentScale,
            filterQuality = filterQuality,
            modifier = modifier,
            loading = {
                if (bundledDrawableRes != null) {
                    Image(
                        painter = painterResource(id = bundledDrawableRes),
                        contentDescription = contentDescription,
                        contentScale = contentScale,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(semantic.elevatedSurface)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            error = {
                if (bundledDrawableRes != null) {
                    Image(
                        painter = painterResource(id = bundledDrawableRes),
                        contentDescription = contentDescription,
                        contentScale = contentScale,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(semantic.elevatedSurface)) {
                        Icon(Icons.Rounded.Image, contentDescription = contentDescription, tint = semantic.mutedText, modifier = Modifier.size(20.dp))
                    }
                }
            }
        )
        return
    }

    if (kind == ImageSourceKind.DISCORD_ASSET_KEY && bundledDrawableRes != null) {
        Image(
            painter = painterResource(id = bundledDrawableRes),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
        return
    }
    if (kind == ImageSourceKind.EMPTY || kind == ImageSourceKind.DISCORD_ASSET_KEY) {
        if (bundledDrawableRes != null) {
            Image(
                painter = painterResource(id = bundledDrawableRes),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }
    if (kind == ImageSourceKind.REMOTE_HTTP_CLEARTEXT) {
        if (fallbackDrawableRes != null) {
            Image(
                painter = painterResource(id = fallbackDrawableRes),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.background(semantic.elevatedSurface)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = stringResource(R.string.lib_img_load_error),
                    tint = semantic.warning,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }

    val trimmedSource = effectiveSource
    val blockedSource = remember(trimmedSource, kind, context) {
        when (kind) {
            ImageSourceKind.LOCAL_URI ->
                !phaindcrd.presenceforge.domain.LocalImageStorage.isOwnedLocalImageUri(context, trimmedSource)
            ImageSourceKind.REMOTE_HTTPS ->
                phaindcrd.presenceforge.domain.ImageUrlValidator.validateHttpsUrlSyntax(trimmedSource).isFailure
            else -> false
        }
    }
    if (blockedSource) {
        if (fallbackDrawableRes != null) {
            Image(
                painter = painterResource(id = fallbackDrawableRes),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.background(semantic.elevatedSurface)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = stringResource(R.string.lib_img_load_error),
                    tint = semantic.warning,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }

    val effectiveDebounceMs = if (trimmedSource.startsWith(phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver.BASE_URL)) 0L else remoteDebounceMs
    var debouncedSource by remember { mutableStateOf(trimmedSource) }
    LaunchedEffect(trimmedSource, kind, effectiveDebounceMs) {
        if (kind == ImageSourceKind.REMOTE_HTTPS && effectiveDebounceMs > 0L && debouncedSource != trimmedSource) {
            delay(effectiveDebounceMs)
        }
        debouncedSource = trimmedSource
    }

    var retryNonce by remember(debouncedSource) { mutableIntStateOf(0) }
    val isLikelyAnimated = remember(debouncedSource) {
        val low = debouncedSource.lowercase()
        low.endsWith(".gif") || low.endsWith(".webp") || low.endsWith(".avif")
    }
    val request = remember(debouncedSource, targetSizePx, retryNonce, reducedMotion, isLikelyAnimated, context) {
        ImageRequest.Builder(context)
            .data(debouncedSource)
            .size(targetSizePx)
            .allowHardware(!isLikelyAnimated)
            .crossfade(if (reducedMotion) 0 else 100)
            .setParameter("retry", retryNonce, memoryCacheKey = null)
            .build()
    }

    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        filterQuality = filterQuality,
        modifier = modifier,
        loading = {
            if (ManagedImageFallbackPolicy.shouldShowFallbackWhileLoading(
                    kind = kind,
                    hasFallbackDrawable = fallbackDrawableRes != null,
                    allowFallbackWhileLoading = allowFallbackWhileLoading
                ) && fallbackDrawableRes != null
            ) {
                Image(
                    painter = painterResource(id = fallbackDrawableRes),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().background(semantic.elevatedSurface)
                ) {
                    if (showLoadingSpinner && targetSizePx >= 128) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        error = {
            if (ManagedImageFallbackPolicy.shouldShowFallbackOnError(
                    hasFallbackDrawable = fallbackDrawableRes != null,
                    showRetryOnError = showRetryOnError
                ) && fallbackDrawableRes != null
            ) {
                Image(
                    painter = painterResource(id = fallbackDrawableRes),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().background(semantic.elevatedSurface)
                ) {
                    if (showRetryOnError) {
                        IconButton(onClick = { retryNonce++ }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.action_retry),
                                tint = semantic.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.BrokenImage,
                            contentDescription = stringResource(R.string.lib_img_load_error),
                            tint = semantic.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    )
}

/**
 * Authentic Discord Rich Presence large + small artwork proportions:
 * - Rounded-square large artwork (~15% corner radius).
 * - Circular small badge whose inner image diameter is ~31–33% of the large artwork side,
 *   surrounded by a crisp cutout ring matching the card surface and overhanging 3–4dp at the
 *   bottom-right corner (never painting a border on top of an already-clipped image, which avoids
 *   anti-aliasing edge bleed).
 * - Decodes small artwork at full 256px native resolution with [FilterQuality.High] so circular
 *   character avatars stay razor-sharp on high-DPI displays.
 */
data class DiscordArtworkSpec(
    val largeSizeDp: Float,
    val largeCornerDp: Float,
    val smallInnerDp: Float,
    val ringWidthDp: Float,
    val overhangDp: Float,
    val largeTargetPx: Int,
    val smallTargetPx: Int
) {
    val smallTotalDp: Float get() = smallInnerDp + ringWidthDp * 2f
    val containerSizeDp: Float get() = largeSizeDp + overhangDp
    val innerToLargeRatio: Float get() = smallInnerDp / largeSizeDp

    companion object {
        val CARD = DiscordArtworkSpec(
            largeSizeDp = 64f,
            largeCornerDp = 10f,
            smallInnerDp = 20f,
            ringWidthDp = 2.5f,
            overhangDp = 3f,
            largeTargetPx = 224,
            smallTargetPx = 256
        )
        val STUDIO_POPOUT = DiscordArtworkSpec(
            largeSizeDp = 72f,
            largeCornerDp = 11f,
            smallInnerDp = 23f,
            ringWidthDp = 3f,
            overhangDp = 4f,
            largeTargetPx = 288,
            smallTargetPx = 256
        )
        val PREVIEW_DIALOG = DiscordArtworkSpec(
            largeSizeDp = 80f,
            largeCornerDp = 12f,
            smallInnerDp = 26f,
            ringWidthDp = 3f,
            overhangDp = 4f,
            largeTargetPx = 320,
            smallTargetPx = 256
        )
    }
}

@Composable
fun DiscordArtworkComposite(
    largeSource: String,
    largeContentDescription: String?,
    smallSource: String,
    smallContentDescription: String?,
    ringColor: Color,
    spec: DiscordArtworkSpec,
    modifier: Modifier = Modifier,
    @androidx.annotation.DrawableRes largeFallbackRes: Int? = null,
    @androidx.annotation.DrawableRes smallFallbackRes: Int? = null,
    @androidx.annotation.RawRes animatedPreviewRes: Int? = null,
    showGifBadge: Boolean = false,
    gifBadgeFontFamily: FontFamily = FontFamily.Monospace
) {
    val hasSmall = smallSource.isNotBlank() || smallFallbackRes != null
    val boxSize: Dp = if (hasSmall) spec.containerSizeDp.dp else spec.largeSizeDp.dp
    Box(modifier = modifier.size(boxSize)) {
        Box(
            modifier = Modifier
                .size(spec.largeSizeDp.dp)
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(spec.largeCornerDp.dp))
        ) {
            ManagedAsyncImage(
                source = largeSource,
                contentDescription = largeContentDescription,
                contentScale = ContentScale.Crop,
                targetSizePx = spec.largeTargetPx,
                fallbackDrawableRes = largeFallbackRes,
                animatedPreviewRes = animatedPreviewRes,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
            if (showGifBadge) {
                Text(
                    text = stringResource(R.string.lib_badge_gif),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = gifBadgeFontFamily,
                        fontSize = 8.sp,
                        lineHeight = 8.5.sp,
                        letterSpacing = 0.5.sp,
                        fontWeight = FontWeight.Black,
                        shadow = Shadow(
                            color = Color(0xF5000000),
                            offset = Offset(0.6f, 1.0f),
                            blurRadius = 2.6f
                        )
                    ),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 4.dp, top = 2.5.dp)
                )
            }
        }
        if (hasSmall) {
            // Solid outer cutout circle + padding completely prevents anti-aliasing edge bleed around the small avatar.
            Box(
                modifier = Modifier
                    .size(spec.smallTotalDp.dp)
                    .align(Alignment.BottomEnd)
                    .background(ringColor, CircleShape)
                    .padding(spec.ringWidthDp.dp)
                    .clip(CircleShape)
            ) {
                ManagedAsyncImage(
                    source = smallSource,
                    contentDescription = smallContentDescription,
                    contentScale = ContentScale.Crop,
                    targetSizePx = spec.smallTargetPx,
                    fallbackDrawableRes = smallFallbackRes,
                    filterQuality = FilterQuality.High,
                    showLoadingSpinner = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
