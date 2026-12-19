package dev.reiner955.gamepresence

/**
 * JNI adapter for the official Discord Social SDK.
 *
 * The library is loaded only when app/libs/discord_partner_sdk.aar has been
 * supplied and the optional CMake target has been built.
 */
object DiscordNativeBridge {
    private val nativeLibraryLoaded: Boolean = try {
        System.loadLibrary("gamepresence_discord")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    val isAvailable: Boolean
        get() = nativeLibraryLoaded

    fun initialize(applicationId: String): Boolean =
        nativeLibraryLoaded && runCatching { nativeInitialize(applicationId) }.getOrDefault(false)

    fun updatePresence(gameName: String): Boolean =
        nativeLibraryLoaded && runCatching { nativeUpdatePresence(gameName) }.getOrDefault(false)

    @JvmStatic
    private external fun nativeInitialize(applicationId: String): Boolean

    @JvmStatic
    private external fun nativeUpdatePresence(gameName: String): Boolean
}
