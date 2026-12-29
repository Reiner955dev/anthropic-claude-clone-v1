package com.gamepresencia.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private var hasUsageAccess by mutableStateOf(false)
    private var detectedGame by mutableStateOf("Todavía no se detecta ningún juego")
    private var lastChecked by mutableStateOf("Pulsa «Detectar ahora» para comprobar")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshPermission()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF9B7BFF),
                secondary = Color(0xFF55D6E8),
                background = Color(0xFF080B16),
                surface = Color(0xFF151A2B)
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF080B16)) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Text("GAME PRESENCIA", color = Color(0xFFB9A5FF), fontSize = 13.sp)
                        Text("Tu actividad,\nrepresentada.", color = Color.White, fontSize = 30.sp)
                        Text(
                            "Detecta el juego que tienes abierto y registra el tiempo de sesión.",
                            color = Color(0xFFABB3C8), fontSize = 14.sp
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF171D30))
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("ESTADO DE DETECCIÓN", color = Color(0xFF55D6E8), fontSize = 12.sp)
                                Text(
                                    if (hasUsageAccess) "Permiso concedido" else "Falta activar el permiso",
                                    color = Color.White, fontSize = 20.sp
                                )
                                Text(detectedGame, color = Color(0xFFD5D9E8), fontSize = 15.sp)
                                Text(lastChecked, color = Color(0xFF8993AC), fontSize = 12.sp)
                            }
                        }
                        Button(
                            onClick = {
                                if (!hasUsageAccess) startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                else detectForegroundApp()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (hasUsageAccess) "Detectar ahora" else "Activar acceso de uso") }
                        Button(
                            onClick = { refreshPermission(); if (hasUsageAccess) detectForegroundApp() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Actualizar estado") }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Privacidad: la detección usa el permiso de acceso de uso de Android. No lee chats, contraseñas ni contenido interno de los juegos.",
                            color = Color(0xFF8993AC), fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermission()
    }

    private fun refreshPermission() {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        hasUsageAccess = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    @Suppress("DEPRECATION")
    private fun detectForegroundApp() {
        if (!hasUsageAccess) {
            detectedGame = "Activa primero el acceso de uso"
            return
        }
        val manager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val events = manager.queryEvents(end - 15 * 60 * 1000L, end)
        val event = UsageEvents.Event()
        var foregroundPackage: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForeground = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            val isBackground = event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                event.eventType == UsageEvents.Event.ACTIVITY_PAUSED
            if (isForeground) foregroundPackage = event.packageName
            if (isBackground && foregroundPackage == event.packageName) foregroundPackage = null
        }

        detectedGame = when {
            foregroundPackage == null -> "No se encontró una aplicación activa reciente"
            foregroundPackage == packageName -> "Game Presencia está en primer plano"
            else -> foregroundPackage
        }
        lastChecked = "Última comprobación: " + java.text.DateFormat.getTimeInstance().format(java.util.Date())
    }
}
