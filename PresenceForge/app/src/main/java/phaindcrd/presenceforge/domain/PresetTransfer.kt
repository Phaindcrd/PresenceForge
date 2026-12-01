package phaindcrd.presenceforge.domain

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import phaindcrd.presenceforge.engine.ActivityModel

@Serializable
data class ExportedPreset(
    val title: String,
    val folder: String = "General",
    val tags: List<String> = emptyList(),
    val activity: ActivityModel
)

@Serializable
data class PresetBundle(
    val schemaVersion: Int = 1,
    val presets: List<ExportedPreset>
)

object PresetTransfer {
    private const val MAX_IMPORT_BYTES = 512 * 1024
    private const val MAX_IMPORT_PRESETS = 200

    fun encodeBundle(json: Json, presets: List<ExportedPreset>): String =
        json.encodeToString(PresetBundle(presets = presets))

    fun decodeBundle(json: Json, raw: String): Result<List<ExportedPreset>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "JSON input is empty." }
        require(trimmed.length <= MAX_IMPORT_BYTES) { "JSON exceeds 512 KB safety limit." }
        val element = json.parseToJsonElement(trimmed)
        val decoded = if (element is JsonObject && element.containsKey("presets")) {
            json.decodeFromString<PresetBundle>(trimmed).presets
        } else {
            listOf(json.decodeFromString<ExportedPreset>(trimmed))
        }
        require(decoded.isNotEmpty()) { "No presets found in JSON." }
        decoded.take(MAX_IMPORT_PRESETS).map { item ->
            item.copy(
                title = item.title.trim().take(80).ifEmpty { "Imported Preset" },
                folder = item.folder.trim().take(40).ifEmpty { "General" }
            )
        }
    }

    fun shareText(context: Context, title: String, payload: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "PresenceForge: $title")
            putExtra(Intent.EXTRA_TEXT, payload)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? = runCatching {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        bmp
    }.getOrNull()
}
