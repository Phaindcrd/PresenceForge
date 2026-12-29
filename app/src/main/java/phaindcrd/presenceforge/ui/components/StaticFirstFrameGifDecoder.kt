package phaindcrd.presenceforge.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.decode.ImageSource
import coil.fetch.SourceResult
import coil.request.Options
import coil.size.pxOrElse
import kotlinx.coroutines.runInterruptible
import okio.BufferedSource
import java.io.IOException

/**
 * Lightweight Coil decoder that decodes ONLY frame 0 of a GIF or animated WebP as a static
 * downsampled [BitmapDrawable] when [PARAM_STATIC_FIRST_FRAME] is enabled on the request.
 *
 * This lets template grids and picker strips display real GIF artwork reliably with ~20x lower
 * memory and zero frame-decoding stutter, while keeping the raw GIF bytes in Coil's shared
 * DiskCache so opening a Preview or Studio Live Preview plays the full animation immediately.
 */
class StaticFirstFrameGifDecoder(
    private val source: ImageSource,
    private val options: Options
) : Decoder {

    override suspend fun decode(): DecodeResult = runInterruptible {
        try {
            val file = source.file().toFile()
            val targetW = options.size.width.pxOrElse { 256 }.coerceAtLeast(1)
            val targetH = options.size.height.pxOrElse { 256 }.coerceAtLeast(1)

            val useHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                options.config == Bitmap.Config.HARDWARE
            val bitmap: Bitmap = decodeFirstFrame(file.absolutePath, targetW, targetH, useHardware)
                ?: throw IOException("Failed to decode static first frame from ${file.name}")

            DecodeResult(
                drawable = BitmapDrawable(options.context.resources, bitmap),
                isSampled = true
            )
        } finally {
            runCatching { source.close() }
        }
    }

    private fun decodeFirstFrame(
        path: String,
        targetW: Int,
        targetH: Int,
        allowHardware: Boolean
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val imgSource = ImageDecoder.createSource(java.io.File(path))
                ImageDecoder.decodeBitmap(imgSource) { decoder, info, _ ->
                    val (dstW, dstH) = computeTargetSize(
                        srcW = info.size.width,
                        srcH = info.size.height,
                        maxW = targetW,
                        maxH = targetH
                    )
                    decoder.setTargetSize(dstW, dstH)
                    decoder.allocator = if (allowHardware) {
                        ImageDecoder.ALLOCATOR_HARDWARE
                    } else {
                        ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                    decoder.isMutableRequired = false
                }
            }.getOrNull()
            if (decoded != null) return decoded
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, targetW, targetH)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    class Factory : Decoder.Factory {
        override fun create(
            result: SourceResult,
            options: Options,
            imageLoader: ImageLoader
        ): Decoder? {
            if (options.parameters.value<Boolean>(PARAM_STATIC_FIRST_FRAME) != true) {
                return null
            }
            if (!isAnimatedContainerHeader(result.source.source())) {
                return null
            }
            return StaticFirstFrameGifDecoder(result.source, options)
        }

        private fun isAnimatedContainerHeader(source: BufferedSource): Boolean {
            return runCatching {
                val peek = source.peek()
                if (!peek.request(12L)) return@runCatching false
                val header = peek.readByteArray(12L)
                isGifOrWebpHeader(header)
            }.getOrDefault(false)
        }
    }

    companion object {
        const val PARAM_STATIC_FIRST_FRAME = "pf_static_first_frame"
        const val CACHE_VARIANT_STATIC = "static"
        const val CACHE_VARIANT_ANIMATED = "anim"

        /**
         * Identifies GIF87a / GIF89a or RIFF..WEBP binary headers without consuming the stream.
         */
        fun isGifOrWebpHeader(header: ByteArray): Boolean {
            if (header.size >= 6) {
                val isGif = header[0] == 'G'.code.toByte() &&
                    header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() &&
                    header[3] == '8'.code.toByte() &&
                    (header[4] == '7'.code.toByte() || header[4] == '9'.code.toByte()) &&
                    header[5] == 'a'.code.toByte()
                if (isGif) return true
            }
            if (header.size >= 12) {
                val isRiff = header[0] == 'R'.code.toByte() &&
                    header[1] == 'I'.code.toByte() &&
                    header[2] == 'F'.code.toByte() &&
                    header[3] == 'F'.code.toByte()
                val isWebp = header[8] == 'W'.code.toByte() &&
                    header[9] == 'E'.code.toByte() &&
                    header[10] == 'B'.code.toByte() &&
                    header[11] == 'P'.code.toByte()
                if (isRiff && isWebp) return true
            }
            return false
        }

        /**
         * Computes aspect-preserving target dimensions bounded by [maxW] x [maxH] without upscaling.
         */
        fun computeTargetSize(srcW: Int, srcH: Int, maxW: Int, maxH: Int): Pair<Int, Int> {
            if (srcW <= 0 || srcH <= 0) return maxW.coerceAtLeast(1) to maxH.coerceAtLeast(1)
            val safeMaxW = maxW.coerceAtLeast(1)
            val safeMaxH = maxH.coerceAtLeast(1)
            if (srcW <= safeMaxW && srcH <= safeMaxH) return srcW to srcH
            val scale = minOf(safeMaxW.toFloat() / srcW.toFloat(), safeMaxH.toFloat() / srcH.toFloat())
            val dstW = (srcW * scale).toInt().coerceIn(1, safeMaxW)
            val dstH = (srcH * scale).toInt().coerceIn(1, safeMaxH)
            return dstW to dstH
        }

        /**
         * Power-of-two downsampling factor for [BitmapFactory.Options.inSampleSize].
         */
        fun computeSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
            if (srcW <= 0 || srcH <= 0 || reqW <= 0 || reqH <= 0) return 1
            var sample = 1
            val halfW = srcW / 2
            val halfH = srcH / 2
            while ((halfW / sample) >= reqW && (halfH / sample) >= reqH) {
                sample *= 2
            }
            return sample.coerceAtLeast(1)
        }
    }
}
