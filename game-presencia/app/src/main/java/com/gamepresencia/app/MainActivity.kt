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
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val AppBackground = Color(0xFF080B16)
private val PanelBackground = Color(0xFF151C2E)
private val AccentPurple = Color(0xFFAD91FF)
private val AccentCyan = Color(0xFF59D9E9)
private val MutedText = Color(0xFFAAB4CA)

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
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(AppBackground.toArgb()),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(AppBackground.toArgb())
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        refreshStatus()
        initializeDiscordSdk()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = AccentPurple,
                secondary = AccentCyan,
                background = AppBackground,
                surface = PanelBackground
            )) {
                Surface(Modifier.fillMaxSize(), color = AppBackground) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 620.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        "GAME PRESENCIA",
                                        color = AccentPurple,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 2.sp
                                    )
                                    Text(
                                        "Tu actividad,\nrepresentada.",
                                        color = Color.White,
                                        fontSize = 30.sp,
                                        lineHeight = 35.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = AccentPurple.copy(alpha = 0.13f),
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("GP", color = AccentPurple, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    }
                                }
                            }

                            Text(
                                "Detecta el juego que tienes abierto y comparte tu actividad en Discord.",
                                color = MutedText,
                                fontSize = 14.sp,
                                lineHeight = 21.sp
                            )

                            StatusCard(
                                title = "DISCORD RICH PRESENCE",
                                accent = AccentCyan
                            ) {
                                Text(
                                    if (discordInstalled) "Discord está instalado" else "Falta instalar Discord",
                                    color = Color.White,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    if (discordInstalled)
                                        "Abre Discord e inicia sesión en su aplicación oficial. No compartas tu contraseña con Game Presencia."
                                    else
                                        "Instala Discord y abre tu cuenta desde su aplicación oficial.",
                                    color = MutedText,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                                Button(
                                    onClick = { openDiscord() },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(if (discordInstalled) "Abrir Discord" else "Buscar Discord en Play Store")
                                }
                                Text(
                                    discordSdkStatus,
                                    color = Color(0xFFFFCF80),
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                )
                            }

                            StatusCard(
                                title = "DETECCIÓN DE JUEGOS",
                                accent = AccentPurple
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (hasUsageAccess) Color(0xFF4DD6A3).copy(alpha = 0.15f) else Color(0xFFFFC66D).copy(alpha = 0.15f),
                                        modifier = Modifier.size(9.dp)
                                    ) {}
                                    Text(
                                        if (hasUsageAccess) "Permiso concedido" else "Falta activar el permiso",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(detectedGame, color = Color(0xFFE0E5F2), fontSize = 14.sp)
                                Text(lastChecked, color = MutedText, fontSize = 12.sp)
                                Button(
                                    onClick = {
                                        if (!hasUsageAccess) {
                                            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                        } else {
                                            detectForegroundApp()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(if (hasUsageAccess) "Detectar ahora" else "Activar acceso de uso")
                                }
                            }

                            OutlinedButton(
                                onClick = { refreshStatus(); if (hasUsageAccess) detectForegroundApp() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Actualizar estado")
                            }

                            Surface(
                                color = Color(0xFF101626),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Privacidad: no solicita contraseñas ni lee mensajes. La detección utiliza el permiso de acceso de uso que tú autorizas.",
                                    modifier = Modifier.padding(15.dp),
                                    color = MutedText,
                                    fontSize = 11.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun StatusCard(
        title: String,
        accent: Color,
        content: @Composable ColumnScope.() -> Unit
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PanelBackground)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = {
                    Text(
                        title,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    content()
                }
            )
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
