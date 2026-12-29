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
import java.io.File

@HiltAndroidApp
class PresenceForgeApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { SafeImageHttpClient.shared }
        .memoryCache {
            MemoryCache.Builder(this)
                // 15% cap keeps animated GIF frame decoding safe from OOM on 3-6 GB Android devices
                .maxSizePercent(0.15)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(File(cacheDir, "pf_image_cache"))
                // 96 MB keeps the full animated GIF + static anime template catalog cached on disk
                // so scrolling templates stays instant without re-downloading evicted GIFs.
                .maxSizeBytes(96L * 1024L * 1024L)
                .build()
        }
        // Honor GitHub Pages Cache-Control (max-age=600) + ETag/Last-Modified revalidation so
        // images stay fast on disk/memory cache while in-place artwork replacements propagate cleanly.
        .respectCacheHeaders(true)
        .components {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) add(ImageDecoderDecoder.Factory())
            else add(GifDecoder.Factory())
        }
        .crossfade(100)
        .build()

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            runCatching { imageLoader.memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { imageLoader.memoryCache?.clear() }
    }
}
