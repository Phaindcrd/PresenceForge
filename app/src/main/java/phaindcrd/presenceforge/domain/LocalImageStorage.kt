package phaindcrd.presenceforge.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.CancellationException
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
            try {
                val bmp = decodeSampledBitmap(context, sourceUri, maxDimensionPx)
                    ?: error("Unable to decode selected image")
                try {
                    val dir = File(context.filesDir, DIR_LOCAL_COVERS).apply { mkdirs() }
                    val outFile = File(dir, "cover_${System.currentTimeMillis()}.jpg")
                    val ok = FileOutputStream(outFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    if (!ok) {
                        runCatching { outFile.delete() }
                        error("Failed to write cover image")
                    }
                    dir.listFiles()?.filter { it != outFile }?.forEach { runCatching { it.delete() } }
                    Result.success(Uri.fromFile(outFile))
                } finally {
                    if (!bmp.isRecycled) bmp.recycle()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    internal fun isPathInsideDirectory(candidateCanonicalPath: String, directoryCanonicalPath: String): Boolean {
        val prefix = if (directoryCanonicalPath.endsWith(File.separator)) {
            directoryCanonicalPath
        } else {
            directoryCanonicalPath + File.separator
        }
        return candidateCanonicalPath.startsWith(prefix)
    }

    fun isOwnedLocalImageUri(context: Context, uriString: String): Boolean {
        val trimmed = uriString.trim()
        if (!trimmed.startsWith("file://", ignoreCase = true)) return false
        return runCatching {
            val rawPath = Uri.parse(trimmed).path ?: return false
            val file = File(rawPath)
            val targetPath = file.canonicalPath
            val allowedRoots = listOf(
                File(context.filesDir, DIR_LIBRARY_IMAGES).canonicalPath,
                File(context.filesDir, DIR_LOCAL_COVERS).canonicalPath
            )
            allowedRoots.any { isPathInsideDirectory(targetPath, it) } && file.isFile
        }.getOrDefault(false)
    }

    fun deleteIfOwnedLocalFile(context: Context, uriString: String) {
        if (!isOwnedLocalImageUri(context, uriString)) return
        runCatching {
            val file = File(Uri.parse(uriString.trim()).path ?: return)
            file.delete()
        }
    }

    fun libraryImagesDir(context: Context): File = File(context.filesDir, DIR_LIBRARY_IMAGES).apply { mkdirs() }

    fun decodeSampledBitmap(context: Context, uri: Uri, reqMaxDim: Int): Bitmap? {
        val safeMaxDim = reqMaxDim.coerceAtLeast(64)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > safeMaxDim * 2 || bounds.outHeight / sample > safeMaxDim * 2) {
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
        if (maxSide <= safeMaxDim) return decoded
        val scale = safeMaxDim.toFloat() / maxSide.toFloat()
        val w = (decoded.width * scale).toInt().coerceAtLeast(1)
        val h = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = try {
            Bitmap.createScaledBitmap(decoded, w, h, true)
        } catch (t: Throwable) {
            decoded.recycle()
            throw t
        }
        if (resized !== decoded) decoded.recycle()
        return resized
    }
}
