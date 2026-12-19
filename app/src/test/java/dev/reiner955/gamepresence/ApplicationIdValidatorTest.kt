package dev.reiner955.gamepresence

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApplicationIdValidatorTest {
    @Test
    fun acceptsNumericIdsWithSupportedLengths() {
        assertTrue(ApplicationIdValidator.isValid("12345678901234567"))
        assertTrue(ApplicationIdValidator.isValid("123456789012345678"))
        assertTrue(ApplicationIdValidator.isValid("12345678901234567890"))
    }

    @Test
    fun rejectsIdsOutsideSupportedLengths() {
        assertFalse(ApplicationIdValidator.isValid(""))
        assertFalse(ApplicationIdValidator.isValid("1234567890123456"))
        assertFalse(ApplicationIdValidator.isValid("123456789012345678901"))
    }

    @Test
    fun rejectsNonNumericAndWhitespaceValues() {
        assertFalse(ApplicationIdValidator.isValid("1234567890123456x"))
        assertFalse(ApplicationIdValidator.isValid(" 12345678901234567"))
        assertFalse(ApplicationIdValidator.isValid("12345678901234567 "))
        assertFalse(ApplicationIdValidator.isValid("１２３４５６７８９０１２３４５６７"))
    }

    @Test
    fun rejectsLeadingZerosAndZeroOnlyIds() {
        assertFalse(ApplicationIdValidator.isValid("012345678901234567"))
        assertFalse(ApplicationIdValidator.isValid("00000000000000000000"))
    }

    @Test
    fun enforcesUnsigned64BitSnowflakeRange() {
        assertTrue(ApplicationIdValidator.isValid("18446744073709551615"))
        assertFalse(ApplicationIdValidator.isValid("18446744073709551616"))
    }
}
