package phaindcrd.presenceforge.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import phaindcrd.presenceforge.domain.TemplateArtworkResolver
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import phaindcrd.presenceforge.R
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
    allowFallbackWhileLoading: Boolean = false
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

    var debouncedSource by remember { mutableStateOf(trimmedSource) }
    LaunchedEffect(trimmedSource, kind, remoteDebounceMs) {
        if (kind == ImageSourceKind.REMOTE_HTTPS && remoteDebounceMs > 0L && debouncedSource != trimmedSource) {
            delay(remoteDebounceMs)
        }
        debouncedSource = trimmedSource
    }

    var retryNonce by remember(debouncedSource) { mutableIntStateOf(0) }
    val request = remember(debouncedSource, targetSizePx, retryNonce, reducedMotion, context) {
        ImageRequest.Builder(context)
            .data(debouncedSource)
            .size(targetSizePx)
            .crossfade(!reducedMotion)
            .setParameter("retry", retryNonce, memoryCacheKey = null)
            .build()
    }

    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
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
                    if (targetSizePx >= 128) {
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
