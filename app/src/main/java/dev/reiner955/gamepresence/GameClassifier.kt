package dev.reiner955.gamepresence

/**
 * Combines Android's game category with the user's explicit confirmation.
 * Android does not reliably classify every installed game, so a confirmed
 * package remains recognized on later launches without mislabeling other apps.
 */
internal object GameClassifier {
    fun isGame(
        androidClassifiedAsGame: Boolean,
        packageName: String,
        confirmedGamePackage: String
    ): Boolean {
        if (androidClassifiedAsGame) return true
        return packageName.isNotBlank() &&
            confirmedGamePackage.isNotBlank() &&
            confirmedGamePackage != "manual" &&
            packageName == confirmedGamePackage
    }
}
