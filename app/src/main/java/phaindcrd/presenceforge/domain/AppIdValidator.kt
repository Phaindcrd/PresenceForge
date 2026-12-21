package phaindcrd.presenceforge.domain

sealed interface AppIdValidation {
    data class Valid(val id: Long) : AppIdValidation
    data object Empty : AppIdValidation
    data object InvalidFormat : AppIdValidation
}

object AppIdValidator {
    private const val MIN_SNOWFLAKE_LEN = 17
    private const val MAX_SNOWFLAKE_LEN = 20

    fun sanitize(raw: String): String = raw.trim().filter { it in '0'..'9' }

    fun validate(raw: String): AppIdValidation {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return AppIdValidation.Empty
        if (cleaned.startsWith('0') || cleaned.any { it !in '0'..'9' }) return AppIdValidation.InvalidFormat
        if (cleaned.length !in MIN_SNOWFLAKE_LEN..MAX_SNOWFLAKE_LEN) return AppIdValidation.InvalidFormat
        val parsed = cleaned.toLongOrNull() ?: return AppIdValidation.InvalidFormat
        return if (isConfigured(parsed)) AppIdValidation.Valid(parsed) else AppIdValidation.InvalidFormat
    }

    fun isConfigured(appId: Long): Boolean =
        appId > 0L && appId.toString().length in MIN_SNOWFLAKE_LEN..MAX_SNOWFLAKE_LEN
}
