package dev.reiner955.gamepresence

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameClassifierTest {
    @Test
    fun recognizesAppsAndroidClassifiesAsGames() {
        assertTrue(GameClassifier.isGame(true, "com.example.game", ""))
    }

    @Test
    fun remembersAUserConfirmedGamePackage() {
        assertTrue(GameClassifier.isGame(false, "com.example.runner", "com.example.runner"))
    }

    @Test
    fun doesNotClassifyAnUnconfirmedOrdinaryAppAsGame() {
        assertFalse(GameClassifier.isGame(false, "com.openai.chatgpt", ""))
    }

    @Test
    fun doesNotConfuseDifferentPackagesWithTheConfirmedGame() {
        assertFalse(GameClassifier.isGame(false, "com.openai.chatgpt", "com.roblox.client"))
    }

    @Test
    fun ignoresManualPlaceholderAsPackageConfirmation() {
        assertFalse(GameClassifier.isGame(false, "com.openai.chatgpt", "manual"))
    }
}
