package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.AppIdValidation
import phaindcrd.presenceforge.domain.AppIdValidator

class AppIdValidatorTest {
    @Test fun acceptsValidDiscordSnowflake() {
        val res = AppIdValidator.validate(" 1234567890123456789 ")
        assertTrue(res is AppIdValidation.Valid)
        assertEquals(1234567890123456789L, (res as AppIdValidation.Valid).id)
        assertTrue(AppIdValidator.isConfigured(res.id))
    }

    @Test fun rejectsEmptyTooShortAndNonNumeric() {
        assertEquals(AppIdValidation.Empty, AppIdValidator.validate("   "))
        assertEquals(AppIdValidation.InvalidFormat, AppIdValidator.validate("12345"))
        assertEquals(AppIdValidation.InvalidFormat, AppIdValidator.validate("12345678901234567a"))
        assertEquals(AppIdValidation.InvalidFormat, AppIdValidator.validate("00000000000000001"))
        assertEquals(AppIdValidation.InvalidFormat, AppIdValidator.validate("١٢٣٤٥٦٧٨٩٠١٢٣٤٥٦٧"))
        assertEquals("123", AppIdValidator.sanitize("a1b2c3١٢"))
        assertFalse(AppIdValidator.isConfigured(0L))
    }
}
