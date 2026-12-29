package phaindcrd.presenceforge

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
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
                .maxSizePercent(0.22)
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
}
