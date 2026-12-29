package com.gamepresencia.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private var hasUsageAccess by mutableStateOf(false)
    private var discordInstalled by mutableStateOf(false)
    private var detectedGame by mutableStateOf("Todavía no se detecta ningún juego")
    private var lastChecked by mutableStateOf("Pulsa Detectar ahora para comprobar")
    private var discordSdkStatus by mutableStateOf("SDK oficial no incluido en este proyecto")
    private var lastGamePackage: String? = null
    private var gameStartedAtSeconds: Long = System.currentTimeMillis() / 1000L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshStatus()
        initializeDiscordSdk()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF9B7BFF),
                secondary = Color(0xFF55D6E8)
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF080B16)) {
                    Column(
                        Modifier.fillMaxSize().padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("GAME PRESENCIA", color = Color(0xFFB9A5FF), fontSize = 13.sp)
                        Text("Tu actividad,\nrepresentada.", color = Color.White, fontSize = 30.sp)
                        Text(
                            "Detecta el juego que tienes abierto y comparte tu actividad en Discord.",
                            color = Color(0xFFABB3C8)
                        )

                        Card(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF171D30))
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("DISCORD RICH PRESENCE", color = Color(0xFF55D6E8), fontSize = 12.sp)
                                Text(
                                    if (discordInstalled) "Discord está instalado" else "Falta instalar Discord",
                                    color = Color.White, fontSize = 19.sp
                                )
                                Text(
                                    if (discordInstalled)
                                        "Abre Discord e inicia sesión en su aplicación oficial. No compartas tu contraseña con Game Presencia."
                                    else
                                        "Instala Discord y abre tu cuenta desde su aplicación oficial.",
                                    color = Color(0xFFABB3C8), fontSize = 13.sp
                                )
                                Button(onClick = { openDiscord() }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (discordInstalled) "Abrir Discord" else "Buscar Discord en Play Store")
                                }
                                Text(discordSdkStatus, color = Color(0xFFFFCF80), fontSize = 12.sp)
                            }
                        }

                        Card(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF171D30))
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("DETECCIÓN DE JUEGOS", color = Color(0xFF55D6E8), fontSize = 12.sp)
                                Text(
                                    if (hasUsageAccess) "Permiso concedido" else "Falta activar el permiso",
                                    color = Color.White, fontSize = 19.sp
                                )
                                Text(detectedGame, color = Color(0xFFD5D9E8))
                                Text(lastChecked, color = Color(0xFF8993AC), fontSize = 12.sp)
                                Button(
                                    onClick = {
                                        if (!hasUsageAccess) {
                                            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                        } else {
                                            detectForegroundApp()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (hasUsageAccess) "Detectar ahora" else "Activar acceso de uso")
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { refreshStatus(); if (hasUsageAccess) detectForegroundApp() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Actualizar estado") }

                        Text(
                            "Privacidad: no solicita contraseñas ni lee mensajes. La detección utiliza el permiso de acceso de uso que tú autorizas.",
                            color = Color(0xFF8993AC), fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }

    private fun initializeDiscordSdk() {
        if (!BuildConfig.DISCORD_SDK_ENABLED) {
            discordSdkStatus = "Pendiente: falta app/libs/discord_partner_sdk.aar. Rich Presence no está activo."
            return
        }

        try {
            val sdkInit = Class.forName("com.discord.socialsdk.DiscordSocialSdkInit")
            sdkInit.getMethod("setEngineActivity", android.app.Activity::class.java).invoke(null, this)
            DiscordPresence.loadAndStart(1526664152536580196L)
            discordSdkStatus = "SDK oficial cargado. Esperando una actividad de juego."
        } catch (error: Exception) {
            discordSdkStatus = "No se pudo iniciar el SDK: ${error.javaClass.simpleName}"
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onDestroy() {
        if (BuildConfig.DISCORD_SDK_ENABLED) {
            runCatching { DiscordPresence.stop() }
        }
        super.onDestroy()
    }

    private fun refreshStatus() {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        hasUsageAccess = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        ) == AppOpsManager.MODE_ALLOWED

        discordInstalled = try {
            if (Build.VERSION.SDK_INT >= 33) {
                packageManager.getPackageInfo("com.discord", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo("com.discord", 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun openDiscord() {
        val launch = packageManager.getLaunchIntentForPackage("com.discord")
        if (launch != null) {
            startActivity(launch)
        } else {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.discord")))
        }
    }

    @Suppress("DEPRECATION")
    private fun detectForegroundApp() {
        if (!hasUsageAccess) {
            detectedGame = "Activa primero el acceso de uso"
            return
        }

        val manager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val events = manager.queryEvents(now - 15 * 60 * 1000L, now)
        val event = UsageEvents.Event()
        var foreground: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            ) {
                foreground = event.packageName
            }
            if (
                (event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                    event.eventType == UsageEvents.Event.ACTIVITY_PAUSED) &&
                foreground == event.packageName
            ) {
                foreground = null
            }
        }

        val activePackage = foreground
        detectedGame = when {
            activePackage == null -> "No se encontró una aplicación activa reciente"
            activePackage == packageName -> "Game Presencia está en primer plano"
            else -> applicationLabel(activePackage)
        }
        lastChecked = "Última comprobación: " +
            java.text.DateFormat.getTimeInstance().format(java.util.Date())

        if (activePackage != null && activePackage != packageName && activePackage != "com.discord") {
            if (activePackage != lastGamePackage) {
                lastGamePackage = activePackage
                gameStartedAtSeconds = now / 1000L
            }
            if (BuildConfig.DISCORD_SDK_ENABLED) {
                DiscordPresence.update(
                    "Jugando a ${applicationLabel(activePackage)}",
                    "En una partida",
                    gameStartedAtSeconds
                )
                discordSdkStatus = "Actividad enviada a Discord; confirma su recepción en tu perfil."
            }
        }
    }

    private fun applicationLabel(packageName: String): String {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= 33) {
                packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
