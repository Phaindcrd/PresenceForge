package phaindcrd.presenceforge.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DiagSeverity { INFO, WARN, ERROR }

enum class DiagnosticsLogFilter {
    ALL,
    ERRORS,
    WARNINGS,
    SYNC,
    AUTO,
    PRESET
}

data class DiagnosticsEntry(
    val timestampMs: Long,
    val formattedTime: String,
    val severity: DiagSeverity,
    val tag: String,
    val code: String,
    val message: String
)

object DiagnosticsLogger {
    const val MAX_LINES = 200
    private const val MAX_MESSAGE_LEN = 240

    private val sensitivePairRegex = Regex(
        """(?i)(bearer\s+[a-z0-9._\-~+/]+=*|(?:access_?token|refresh_?token|bot_?token|password|passwd|secret|api_?key|authorization)\s*[:=]\s*[^\s,;]+)""",
    )
    private val discordTokenRegex = Regex("""\b[MN][A-Za-z\d_-]{23,36}\.[A-Za-z\d_-]{6}\.[A-Za-z\d_-]{27,}\b""")
    private val urlCredsRegex = Regex("""(?i)(https?://)[^@\s/]+@""")
    private val privateDataPathRegex = Regex("""(?:file://)?/data/(?:user/\d+|data)/[^\s,;'"\])]+""")

    private val lock = Any()
    private val buffer = ArrayDeque<DiagnosticsEntry>(MAX_LINES)
    private val _entries = MutableStateFlow<List<DiagnosticsEntry>>(emptyList())
    val entries: StateFlow<List<DiagnosticsEntry>> = _entries.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _lastPublishAttemptAtMs = MutableStateFlow<Long?>(null)
    val lastPublishAttemptAtMs: StateFlow<Long?> = _lastPublishAttemptAtMs.asStateFlow()

    private val _lastPublishedAtMs = MutableStateFlow<Long?>(null)
    val lastPublishedAtMs: StateFlow<Long?> = _lastPublishedAtMs.asStateFlow()

    fun info(tag: String, msg: String, code: String = "INFO") =
        append(DiagSeverity.INFO, tag, code, msg)

    fun warn(tag: String, msg: String, code: String = "WARN") =
        append(DiagSeverity.WARN, tag, code, msg)

    fun error(tag: String, msg: String, code: String = "ERR") {
        val safe = redactSensitive(msg)
        _lastError.value = "[$tag/$code] $safe"
        append(DiagSeverity.ERROR, tag, code, safe)
    }

    fun markPublishAttempt(nowMs: Long = System.currentTimeMillis()) {
        _lastPublishAttemptAtMs.value = nowMs
    }

    fun markPublished(nowMs: Long = System.currentTimeMillis()) {
        _lastPublishedAtMs.value = nowMs
    }

    fun filterEntries(
        entries: List<DiagnosticsEntry>,
        filter: DiagnosticsLogFilter
    ): List<DiagnosticsEntry> = when (filter) {
        DiagnosticsLogFilter.ALL -> entries
        DiagnosticsLogFilter.ERRORS -> entries.filter { it.severity == DiagSeverity.ERROR }
        DiagnosticsLogFilter.WARNINGS -> entries.filter { it.severity == DiagSeverity.WARN || it.severity == DiagSeverity.ERROR }
        DiagnosticsLogFilter.SYNC -> entries.filter {
            it.tag.equals("SDK", true) || it.tag.equals("Gateway", true) || it.tag.equals("Keeper", true) || it.tag.equals("OAuth", true)
        }
        DiagnosticsLogFilter.AUTO -> entries.filter {
            it.tag.equals("AUTO", true) || it.tag.equals("SCHED", true) || it.tag.equals("BOOT", true)
        }
        DiagnosticsLogFilter.PRESET -> entries.filter {
            it.tag.equals("PRESET", true) || it.tag.equals("BACKUP", true) || it.tag.equals("DIAG", true)
        }
    }

    fun clearError() {
        _lastError.value = null
    }

    fun clearLogs() {
        synchronized(lock) {
            buffer.clear()
            _entries.value = emptyList()
        }
        _lastError.value = null
    }

    fun exportText(header: String = ""): String = synchronized(lock) {
        val body = buffer.joinToString("\n") { e ->
            "${e.formattedTime} [${e.severity.name.first()}/${e.tag}/${e.code}] ${e.message}"
        }
        if (header.isBlank()) body else "$header\n\n$body".trim()
    }

    internal fun redactSensitive(raw: String): String {
        val singleLine = raw.replace(Regex("[\\r\\n]+"), " ").trim()
        val noTokens = discordTokenRegex.replace(singleLine, "[REDACTED_TOKEN]")
        val noSecrets = sensitivePairRegex.replace(noTokens, "[REDACTED]")
        val noUrlCreds = urlCredsRegex.replace(noSecrets, "$1[REDACTED]@")
        val noPrivatePaths = privateDataPathRegex.replace(noUrlCreds, "[REDACTED_PATH]")
        return if (noPrivatePaths.length > MAX_MESSAGE_LEN) {
            noPrivatePaths.take(MAX_MESSAGE_LEN - 1) + "…"
        } else {
            noPrivatePaths
        }
    }

    private fun append(severity: DiagSeverity, tag: String, code: String, msg: String) {
        val nowMs = System.currentTimeMillis()
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(nowMs))
        val entry = DiagnosticsEntry(
            timestampMs = nowMs,
            formattedTime = ts,
            severity = severity,
            tag = tag.take(24),
            code = code.take(32),
            message = redactSensitive(msg)
        )
        synchronized(lock) {
            if (buffer.size >= MAX_LINES) buffer.removeFirst()
            buffer.addLast(entry)
            _entries.value = buffer.toList()
        }
    }
}
