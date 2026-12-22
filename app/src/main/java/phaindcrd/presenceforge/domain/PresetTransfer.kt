package phaindcrd.presenceforge.domain

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import phaindcrd.presenceforge.engine.ActivityModel
import java.util.Locale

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
    const val CURRENT_SCHEMA_VERSION = 1
    private const val MAX_IMPORT_BYTES = 512 * 1024
    private const val MAX_IMPORT_PRESETS = 200
    private const val MAX_QR_BYTES = 2_400

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = false
    }

    fun normalizeTitle(raw: String, fallback: String = "Untitled Preset"): String =
        raw.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(80).ifEmpty { fallback }

    fun normalizeFolder(raw: String): String {
        val cleaned = raw.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(40)
        return if (cleaned.isEmpty() || cleaned.equals("All", ignoreCase = true)) "General" else cleaned
    }

    fun deduplicateTitle(
        desired: String,
        existingTitles: Collection<String>,
        ignoreCurrentTitle: String? = null
    ): String {
        val base = normalizeTitle(desired)
        val used = existingTitles
            .map { it.trim().lowercase(Locale.ROOT) }
            .toMutableSet()
        ignoreCurrentTitle?.trim()?.lowercase(Locale.ROOT)?.let { used.remove(it) }
        if (base.lowercase(Locale.ROOT) !in used) return base
        var idx = 2
        while (idx < 10_000) {
            val suffix = " ($idx)"
            val candidate = (base.take(80 - suffix.length).trimEnd() + suffix)
            if (candidate.lowercase(Locale.ROOT) !in used) return candidate
            idx++
        }
        return "${base.take(70)}_${System.currentTimeMillis() % 10000}"
    }

    fun buildDuplicateTitle(sourceTitle: String, existingTitles: Collection<String>): String {
        val clean = normalizeTitle(sourceTitle)
        val copyBase = if (clean.endsWith(" (Copy)", ignoreCase = true)) clean else "${clean.take(73).trimEnd()} (Copy)"
        return deduplicateTitle(copyBase, existingTitles)
    }

    private fun sanitizeExportedPreset(preset: ExportedPreset): ExportedPreset = preset.copy(
        title = normalizeTitle(preset.title, fallback = "Imported Preset"),
        folder = normalizeFolder(preset.folder),
        tags = preset.tags.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(10),
        activity = FullBackupManager.sanitizeActivityForTransfer(preset.activity)
    )

    fun encodeBundle(json: Json, presets: List<ExportedPreset>): String =
        json.encodeToString(PresetBundle(presets = presets.map(::sanitizeExportedPreset)))

    fun encodeSingle(json: Json, preset: ExportedPreset): String =
        json.encodeToString(sanitizeExportedPreset(preset))

    fun encodeSingleCompact(preset: ExportedPreset): String =
        compactJson.encodeToString(sanitizeExportedPreset(preset))

    fun decodeBundle(json: Json, raw: String): Result<List<ExportedPreset>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "JSON input is empty." }
        require(trimmed.toByteArray(Charsets.UTF_8).size <= MAX_IMPORT_BYTES) { "JSON exceeds 512 KB safety limit." }
        val element = json.parseToJsonElement(trimmed)
        require(element is JsonObject) { "Expected a JSON object for preset import." }
        val decoded = if (element.containsKey("presets")) {
            val bundle = json.decodeFromString<PresetBundle>(trimmed)
            require(bundle.schemaVersion in 1..CURRENT_SCHEMA_VERSION) {
                "Unsupported preset bundle schema version: ${bundle.schemaVersion}."
            }
            bundle.presets
        } else {
            listOf(json.decodeFromString<ExportedPreset>(trimmed))
        }
        require(decoded.isNotEmpty()) { "No presets found in JSON." }
        decoded.take(MAX_IMPORT_PRESETS).map(::sanitizeExportedPreset)
    }

    fun shareText(context: Context, title: String, payload: String): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "PresenceForge: $title")
            putExtra(Intent.EXTRA_TEXT, payload)
        }
        val chooser = Intent.createChooser(intent, "Share").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank() || content.toByteArray(Charsets.UTF_8).size > MAX_QR_BYTES) return null
        return runCatching {
            val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val rowOffset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[rowOffset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }
}
