package com.gamepresencia.app

/**
 * JNI bridge to Discord Social SDK. Native library is loaded only in builds
 * that include the official discord_partner_sdk.aar.
 */
object DiscordPresence {
    fun loadAndStart(applicationId: Long) {
        System.loadLibrary("gamepresencia")
        nativeStart(applicationId)
    }

    fun update(details: String, state: String, startEpochSeconds: Long) {
        nativeUpdatePresence(details, state, startEpochSeconds)
    }

    fun stop() {
        nativeStop()
    }

    private external fun nativeStart(applicationId: Long)
    private external fun nativeUpdatePresence(details: String, state: String, startEpochSeconds: Long)
    private external fun nativeStop()
}
