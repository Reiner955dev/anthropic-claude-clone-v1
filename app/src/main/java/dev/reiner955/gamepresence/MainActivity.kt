package dev.reiner955.gamepresence

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { GamePresenceScreen(
            usageGranted = GameDetector.hasUsageAccess(this),
            onGrantUsage = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
            onStart = { if (GameDetector.hasUsageAccess(this)) startForegroundService(Intent(this, GameMonitorService::class.java)) },
            onStop = { stopService(Intent(this, GameMonitorService::class.java)) },
            onRefresh = { recreate() }
        ) }
    }
}

@Composable
private fun GamePresenceScreen(usageGranted: Boolean, onGrantUsage: () -> Unit, onStart: () -> Unit, onStop: () -> Unit, onRefresh: () -> Unit) {
    var enabled by remember { mutableStateOf(false) }
    var currentApp by remember { mutableStateOf("Todavía no se detecta ningún juego") }
    val context = LocalContext.current
    LaunchedEffect(usageGranted) {
        while (true) {
            currentApp = if (usageGranted) {
                GameDetector.foregroundPackage(context)?.let { GameDetector.appLabel(context, it) }
                    ?: "No se detecta una aplicación reciente"
            } else "Concede el permiso para comenzar"
            delay(2_500)
        }
    }
    val bg = Color(0xFF090D18)
    val panel = Color(0xFF151D30)
    val accent = Color(0xFF8B7CFF)
    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = bg, surface = panel)) {
        Surface(Modifier.fillMaxSize(), color = bg) {
            Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Gamepad, null, tint = accent, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("GamePresence", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Tu actividad de juego, detectada automáticamente", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, null, tint = if (usageGranted) Color(0xFF57D6A0) else Color(0xFFFFC46B))
                            Spacer(Modifier.width(8.dp))
                            Text(if (usageGranted) "Permiso de detección concedido" else "Falta permiso de acceso de uso", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Text("Android requiere que autorices manualmente este acceso en Ajustes. GamePresence no puede concedérselo por ti.", color = Color.LightGray)
                        if (!usageGranted) Button(onClick = onGrantUsage, modifier = Modifier.fillMaxWidth()) { Text("Conceder acceso de uso") }
                        else OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Actualizar estado del permiso") }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ACTIVIDAD ACTUAL", color = Color(0xFF9CA9C5), style = MaterialTheme.typography.labelMedium)
                        Text(currentApp, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("La detección funciona localmente y requiere la notificación permanente mientras está activa.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { if (!enabled) onStart() else onStop(); enabled = !enabled }, enabled = usageGranted, modifier = Modifier.weight(1f).height(52.dp)) {
                        Text(if (enabled) "Desactivar detector" else "Activar detector")
                    }
                    Icon(Icons.Default.Tune, null, tint = accent, modifier = Modifier.size(26.dp))
                }
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Discord Rich Presence", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("La app Android puede detectar el juego, pero Discord no ofrece una API pública para que una app móvil cualquiera cambie directamente tu estado personal. La publicación real requerirá un companion compatible en PC.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        Text("Sin tokens de usuario, self-bots ni APIs privadas.", color = Color(0xFF8EDFC0), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("GamePresence · versión inicial · tus datos de uso permanecen en el dispositivo", color = Color(0xFF7E8AA5), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
