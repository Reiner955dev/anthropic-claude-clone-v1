package dev.reiner955.gamepresence

/** Classifies Android games and packages explicitly confirmed by the user. */
internal object GameClassifier {
    fun isGame(
        androidClassifiedAsGame: Boolean,
        packageName: String,
        confirmedGamePackages: Set<String>
    ): Boolean {
        if (androidClassifiedAsGame) return true
        return packageName.isNotBlank() && packageName in confirmedGamePackages
    }

    fun isGame(
        androidClassifiedAsGame: Boolean,
        packageName: String,
        confirmedGamePackage: String
    ): Boolean = isGame(
        androidClassifiedAsGame,
        packageName,
        if (confirmedGamePackage.isBlank() || confirmedGamePackage == "manual") emptySet()
        else setOf(confirmedGamePackage)
    )
}
