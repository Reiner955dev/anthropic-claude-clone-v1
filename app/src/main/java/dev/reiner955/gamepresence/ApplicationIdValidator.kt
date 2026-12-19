package dev.reiner955.gamepresence

/**
 * Pure validation for Discord application IDs (unsigned 64-bit Snowflake strings).
 * Kept free of Android dependencies so it can be unit-tested on the JVM.
 */
object ApplicationIdValidator {
    private const val MAX_UNSIGNED_64 = "18446744073709551615"

    fun isValid(value: String): Boolean {
        if (value.length !in 17..20 || value[0] == '0' ||
            value.any { it !in '0'..'9' }
        ) return false

        // Compare as decimal text to avoid signed Long overflow for unsigned Snowflakes.
        if (value.length < MAX_UNSIGNED_64.length) return true
        if (value.length > MAX_UNSIGNED_64.length) return false
        return value <= MAX_UNSIGNED_64
    }
}
