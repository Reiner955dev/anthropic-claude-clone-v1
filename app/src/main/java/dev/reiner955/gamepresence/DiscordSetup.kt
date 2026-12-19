package dev.reiner955.gamepresence

import android.content.Context
import android.content.pm.PackageManager

/**
 * Local Discord setup helpers.
 *
 * This class never reads Discord user tokens or passwords. Rich Presence publishing
 * is delegated to the official Discord Social SDK native library once its AAR is added.
 */
object DiscordSetup {
    const val DISCORD_PACKAGE = "com.discord"
    const val KEY_APPLICATION_ID = "discord_application_id"
    const val DEFAULT_APPLICATION_ID = ""
    const val LEGACY_SAMPLE_APPLICATION_ID = "1583915878624395316"

    fun isInstalled(context: Context): Boolean = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(DISCORD_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }

    fun isValidApplicationId(value: String): Boolean =
        ApplicationIdValidator.isValid(value)
}
