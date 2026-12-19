package dev.reiner955.gamepresence

/**
 * Pure validation for Discord application IDs (Snowflake numeric strings).
 * Kept free of Android dependencies so it can be unit-tested on the JVM.
 */
object ApplicationIdValidator {
    fun isValid(value: String): Boolean =
        value.length in 17..20 && value.all { it in '0'..'9' }
}
