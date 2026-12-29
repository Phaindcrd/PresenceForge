package phaindcrd.presenceforge

import android.app.Application
import android.content.ComponentCallbacks2
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.imageLoader
import coil.memory.MemoryCache
import dagger.hilt.android.HiltAndroidApp
import phaindcrd.presenceforge.domain.SafeImageHttpClient
import phaindcrd.presenceforge.ui.components.StaticFirstFrameGifDecoder
import java.io.File

@HiltAndroidApp
class PresenceForgeApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { SafeImageHttpClient.shared }
        .memoryCache {
            MemoryCache.Builder(this)
                // 20% cap stays lean because list thumbnails decode static frame 0 (~15 KB each)
                // while animated previews only decode the active GIF on screen.
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(File(cacheDir, "pf_image_cache"))
                // 160 MB keeps the full hosted GIF + static anime artwork catalog cached on disk
                // so static list cards and animated previews share instant zero-redownload loads.
                .maxSizeBytes(160L * 1024L * 1024L)
                .build()
        }
        // Keep cached artwork usable on disk without re-downloading large 5-8 MB GIFs every 10 minutes
        .respectCacheHeaders(false)
        .components {
            // Static frame-0 decoder runs first when requested (grid/picker thumbnails);
            // animated previews bypass it and fall through to ImageDecoderDecoder/GifDecoder.
            add(StaticFirstFrameGifDecoder.Factory())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(ImageDecoderDecoder.Factory())
            else add(GifDecoder.Factory())
        }
        .crossfade(100)
        .build()

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Clear decoded image cache only under genuine low-memory pressure, not routine Discord app switching
        val criticalRunning = level in ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW..ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        val criticalBackground = level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE
        if (criticalRunning || criticalBackground) {
            runCatching { imageLoader.memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { imageLoader.memoryCache?.clear() }
    }
}
