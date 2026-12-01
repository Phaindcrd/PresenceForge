package phaindcrd.presenceforge.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.*

object DiagnosticsLogger {
    private const val MAX_LINES = 200
    private val lock = Any()
    private val buffer = ArrayDeque<String>(MAX_LINES)
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun info(tag: String, msg: String) = append("I", tag, msg)
    fun error(tag: String, msg: String) { _lastError.value = "[$tag] $msg"; append("E", tag, msg) }
    fun clearError() { _lastError.value = null }
    fun exportText(): String = synchronized(lock) { buffer.joinToString("\n") }

    private fun append(level: String, tag: String, msg: String) {
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        synchronized(lock) {
            if (buffer.size >= MAX_LINES) buffer.removeFirst()
            buffer.addLast("$ts [$level/$tag] $msg")
        }
    }
}
