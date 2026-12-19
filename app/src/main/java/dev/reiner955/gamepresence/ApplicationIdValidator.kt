package dev.reiner955.gamepresence

/**
 * Pure validation for Discord application IDs (unsigned 64-bit Snowflake strings).
 * Kept free of Android dependencies so it can be unit-tested on the JVM.
 */
object ApplicationIdValidator {
    private const val MAX_UNSIGNED_64 = "18446744073709551615"

    fun isValid(value: String): Boolean {
        if (value.length !in 17..20 || value.any { it !in '0'..'9' }) return false

        // Compare as decimal text to avoid signed Long overflow for unsigned Snowflakes.
        val normalized = value.trimStart('0')
        if (normalized.isEmpty()) return false
        if (normalized.length < MAX_UNSIGNED_64.length) return true
        if (normalized.length > MAX_UNSIGNED_64.length) return false
        return normalized <= MAX_UNSIGNED_64
    }
}
