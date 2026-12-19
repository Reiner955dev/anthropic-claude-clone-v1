package dev.reiner955.gamepresence

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lastKnownUsagePermission = GameDetector.hasUsageAccess(this)
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            var usageGranted by remember { mutableStateOf(GameDetector.hasUsageAccess(this)) }
            GamePresenceScreen(
                usageGranted = usageGranted,
                onGrantUsage = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                onRefresh = { usageGranted = GameDetector.hasUsageAccess(this) },
                onStart = {
                    if (GameDetector.hasUsageAccess(this)) {
                        val intent = Intent(this, GameMonitorService::class.java)
                        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                    }
                },
                onStop = { stopService(Intent(this, GameMonitorService::class.java)) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // The permission card refreshes when the user returns from Android Settings.
        window.decorView.post {
            if (!isFinishing) recreateIfPermissionChanged()
        }
    }

    private fun recreateIfPermissionChanged() {
        val granted = GameDetector.hasUsageAccess(this)
        if (granted != lastKnownUsagePermission) {
            lastKnownUsagePermission = granted
            recreate()
        }
    }

    private var lastKnownUsagePermission = false
}

@Composable
private fun GamePresenceScreen(
    usageGranted: Boolean,
    onGrantUsage: () -> Unit,
    onRefresh: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    var enabled by remember { mutableStateOf(false) }
    var currentApp by remember { mutableStateOf("Todavía no hay actividad detectada") }
    var currentPackage by remember { mutableStateOf("") }
    var currentIsGame by remember { mutableStateOf(false) }
    var gamesOnly by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val installedGameCount = remember { GameDetector.installedGameCount(context) }

    LaunchedEffect(Unit) {
        while (true) {
            enabled = GameMonitorService.isRunning(context)
            val prefs = context.getSharedPreferences(GameMonitorService.PREFS, android.content.Context.MODE_PRIVATE)
            currentApp = prefs.getString(GameMonitorService.KEY_CURRENT_APP, null)
                ?: "No se detecta una aplicación en primer plano"
            currentPackage = prefs.getString(GameMonitorService.KEY_PACKAGE, null) ?: ""
            currentIsGame = prefs.getBoolean(GameMonitorService.KEY_IS_GAME, false)
            gamesOnly = prefs.getBoolean(GameMonitorService.KEY_GAMES_ONLY, false)
            delay(1_000L)
        }
    }

    val bg = Color(0xFF090D18)
    val panel = Color(0xFF151D30)
    val accent = Color(0xFF8B7CFF)

    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = bg, surface = panel)) {
        Surface(Modifier.fillMaxSize(), color = bg) {
            Column(
                Modifier.fillMaxSize().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Gamepad, null, tint = accent, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "GamePresence",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            "Detecta la aplicación que estás usando",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Shield,
                                null,
                                tint = if (usageGranted) Color(0xFF57D6A0) else Color(0xFFFFC46B)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (usageGranted) "Acceso de uso concedido" else "Falta conceder el permiso",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            "Android solicita este permiso desde Ajustes. La detección se procesa localmente.",
                            color = Color.LightGray
                        )
                        if (!usageGranted) {
                            Button(onClick = onGrantUsage, modifier = Modifier.fillMaxWidth()) {
                                Text("Conceder acceso de uso")
                            }
                            OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                                Text("Ya concedí el permiso · actualizar")
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("APLICACIÓN DETECTADA", color = Color(0xFF9CA9C5), style = MaterialTheme.typography.labelMedium)
                        Text(
                            if (enabled) currentApp else "Detector apagado",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (enabled && currentPackage.isNotBlank()) {
                            Text(if (currentIsGame) "Juego reconocido" else "Aplicación reconocida",
                                color = if (currentIsGame) Color(0xFF8EDFC0) else Color(0xFFFFD18A),
                                style = MaterialTheme.typography.labelMedium)
                            Text(currentPackage, color = Color(0xFF9CA9C5),
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Text("La actividad se actualiza automáticamente cada dos segundos.",
                            color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { if (enabled) onStop() else onStart() },
                        enabled = usageGranted,
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Text(if (enabled) "Desactivar detector" else "Activar detector")
                    }
                    Icon(Icons.Default.Tune, null, tint = accent, modifier = Modifier.size(26.dp))
                }

                Card(colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Detectar solo juegos", color = Color.White,
                                fontWeight = FontWeight.SemiBold)
                            Text("Ignora las aplicaciones que Android no clasifique como juegos.",
                                color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = gamesOnly, onCheckedChange = { selected ->
                            context.getSharedPreferences(GameMonitorService.PREFS,
                                android.content.Context.MODE_PRIVATE).edit()
                                .putBoolean(GameMonitorService.KEY_GAMES_ONLY, selected).apply()
                            gamesOnly = selected
                        })
                    }
                }

                Text("$installedGameCount juegos identificados en el dispositivo",
                    color = Color(0xFF9CA9C5), style = MaterialTheme.typography.labelMedium)

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Discord Rich Presence", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            "Esta versión detecta actividad en Android. Para publicar Rich Presence real se necesitará un pequeño companion en PC conectado a Discord de escritorio.",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "No usa tokens personales ni métodos privados.",
                            color = Color(0xFF8EDFC0),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(Modifier.weight(1f))
                Text(
                    "GamePresence · versión 0.2 · detección local",
                    color = Color(0xFF7E8AA5),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
