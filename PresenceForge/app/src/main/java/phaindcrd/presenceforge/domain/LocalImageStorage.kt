package phaindcrd.presenceforge.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Copies user-selected images from Android Photo Picker (`content://`) into app-private
 * persistent storage (`filesDir`) with safe downsampling on `Dispatchers.IO`.
 * Avoids broad storage permissions and prevents `SecurityException` after app restarts.
 */
object LocalImageStorage {
    private const val DIR_LOCAL_COVERS = "local_covers"
    private const val DIR_LIBRARY_IMAGES = "library_images"

    suspend fun persistLocalCover(context: Context, sourceUri: Uri, maxDimensionPx: Int = 1080): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bmp = decodeSampledBitmap(context, sourceUri, maxDimensionPx)
                    ?: error("Unable to decode selected image")
                val dir = File(context.filesDir, DIR_LOCAL_COVERS).apply { mkdirs() }
                // Clean up older cover files so app-private storage stays lean.
                dir.listFiles()?.forEach { runCatching { it.delete() } }
                val outFile = File(dir, "cover_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                bmp.recycle()
                Uri.fromFile(outFile)
            }
        }

    fun deleteIfOwnedLocalFile(context: Context, uriString: String) {
        if (!uriString.startsWith("file://")) return
        runCatching {
            val file = File(Uri.parse(uriString).path ?: return)
            val root = context.filesDir.canonicalPath
            if (file.canonicalPath.startsWith(root) && file.exists()) {
                file.delete()
            }
        }
    }

    fun libraryImagesDir(context: Context): File = File(context.filesDir, DIR_LIBRARY_IMAGES).apply { mkdirs() }

    fun decodeSampledBitmap(context: Context, uri: Uri, reqMaxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > reqMaxDim * 2 || bounds.outHeight / sample > reqMaxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

        val maxSide = maxOf(decoded.width, decoded.height)
        if (maxSide <= reqMaxDim) return decoded
        val scale = reqMaxDim.toFloat() / maxSide.toFloat()
        val w = (decoded.width * scale).toInt().coerceAtLeast(1)
        val h = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = Bitmap.createScaledBitmap(decoded, w, h, true)
        if (resized !== decoded) decoded.recycle()
        return resized
    }
}
