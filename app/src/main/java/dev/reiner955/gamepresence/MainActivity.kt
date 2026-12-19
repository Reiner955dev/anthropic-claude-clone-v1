package dev.reiner955.gamepresence

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        lastKnownUsagePermission = GameDetector.hasUsageAccess(this)
        attachDiscordSdkActivity()

        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            var usageGranted by remember { mutableStateOf(GameDetector.hasUsageAccess(this)) }
            GamePresenceScreen(
                usageGranted = usageGranted,
                onGrantUsage = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                onStart = {
                    if (GameDetector.hasUsageAccess(this)) {
                        val intent = Intent(this, GameMonitorService::class.java)
                        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                    }
                },
                onStop = { stopService(Intent(this, GameMonitorService::class.java)) },
                onOpenDiscord = {
                    val launchIntent = packageManager.getLaunchIntentForPackage(DiscordSetup.DISCORD_PACKAGE)
                    if (launchIntent != null) {
                        startActivity(launchIntent)
                        true
                    } else {
                        startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=" + DiscordSetup.DISCORD_PACKAGE)
                            )
                        )
                        false
                    }
                },
                onOpenDeveloperPortal = {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://discord.com/developers/applications")
                        )
                    )
                },
                onConnectDiscord = { appId, gameName ->
                    when {
                        !DiscordSetup.isValidApplicationId(appId) -> "Guarda primero un ID público válido de 17 a 20 dígitos."
                        !DiscordSetup.isInstalled(this) -> "Instala Discord y abre tu cuenta antes de conectar."
                        gameName.isBlank() -> "Activa el detector y acepta un juego antes de publicar la actividad."
                        !DiscordNativeBridge.isAvailable -> "La conexión nativa está preparada, pero falta el AAR oficial discord_partner_sdk.aar en app/libs/."
                        !DiscordNativeBridge.initialize(appId) -> "No se pudo iniciar Discord Social SDK. Comprueba el ID de aplicación."
                        DiscordNativeBridge.updatePresence(gameName) -> "Solicitud enviada a Discord para mostrar $gameName. Comprueba tu perfil para confirmar que aparece."
                        else -> "Discord no aceptó la solicitud. Comprueba que tu cuenta tenga sesión iniciada."
                    }
                }
            )
        }
    }

    private fun attachDiscordSdkActivity() {
        runCatching {
            Class.forName("com.discord.socialsdk.DiscordSocialSdkInit")
                .getMethod("setEngineActivity", android.app.Activity::class.java)
                .invoke(null, this)
        }
    }

    override fun onResume() {
        super.onResume()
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
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenDiscord: () -> Boolean,
    onOpenDeveloperPortal: () -> Unit,
    onConnectDiscord: (String, String) -> String
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(GameMonitorService.PREFS, android.content.Context.MODE_PRIVATE)
    }

    var enabled by remember { mutableStateOf(GameMonitorService.isRunning(context)) }
    var currentApp by remember { mutableStateOf("Abre un juego para detectarlo") }
    var currentPackage by remember { mutableStateOf("") }
    var currentIsGame by remember { mutableStateOf(false) }
    var gamesOnly by remember {
        mutableStateOf(prefs.getBoolean(GameMonitorService.KEY_GAMES_ONLY, false))
    }
    var selectedGameName by remember {
        mutableStateOf(prefs.getString(GameMonitorService.KEY_SELECTED_GAME_NAME, "").orEmpty())
    }
    var selectedGamePackage by remember {
        mutableStateOf(prefs.getString(GameMonitorService.KEY_SELECTED_GAME_PACKAGE, "").orEmpty())
    }
    var customGameName by remember {
        mutableStateOf(prefs.getString(GameMonitorService.KEY_CUSTOM_GAME_NAME, "").orEmpty())
    }

    var pendingGameName by remember { mutableStateOf("") }
    var pendingGamePackage by remember { mutableStateOf("") }
    var promptedPackage by remember { mutableStateOf("") }
    var showGamePrompt by remember { mutableStateOf(false) }

    var applicationId by remember {
        val savedId = prefs.getString(DiscordSetup.KEY_APPLICATION_ID, null)
        // Remove the historical sample ID so it can never be mistaken for the
        // user's own Discord application after upgrading from an older build.
        val migratedId = savedId?.takeUnless {
            it == DiscordSetup.LEGACY_SAMPLE_APPLICATION_ID
        }.orEmpty()
        if (savedId != migratedId) {
            prefs.edit()
                .putString(DiscordSetup.KEY_APPLICATION_ID, migratedId)
                .apply()
        }
        mutableStateOf(migratedId)
    }
    var applicationIdError by remember { mutableStateOf(false) }
    var discordInstalled by remember { mutableStateOf(DiscordSetup.isInstalled(context)) }
    var discordActionMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            enabled = GameMonitorService.isRunning(context)
            currentApp = prefs.getString(GameMonitorService.KEY_CURRENT_APP, null)
                ?: "Abre un juego para detectarlo"
            currentPackage = prefs.getString(GameMonitorService.KEY_PACKAGE, null).orEmpty()
            currentIsGame = prefs.getBoolean(GameMonitorService.KEY_IS_GAME, false)
            gamesOnly = prefs.getBoolean(GameMonitorService.KEY_GAMES_ONLY, false)
            selectedGameName = prefs.getString(GameMonitorService.KEY_SELECTED_GAME_NAME, "").orEmpty()
            selectedGamePackage = prefs.getString(GameMonitorService.KEY_SELECTED_GAME_PACKAGE, "").orEmpty()
            customGameName = prefs.getString(GameMonitorService.KEY_CUSTOM_GAME_NAME, "").orEmpty()
            discordInstalled = DiscordSetup.isInstalled(context)
            delay(1_000L)
        }
    }

    LaunchedEffect(currentPackage, currentIsGame, enabled, selectedGamePackage) {
        when {
            !enabled || currentPackage.isBlank() -> {
                showGamePrompt = false
                promptedPackage = ""
            }
            currentIsGame || currentPackage == selectedGamePackage -> {
                showGamePrompt = false
            }
            else -> {
                val rejected = prefs.getStringSet(
                    GameMonitorService.KEY_REJECTED_GAME_PACKAGES, emptySet()
                ).orEmpty()
                val confirmed = prefs.getStringSet(
                    GameMonitorService.KEY_CONFIRMED_GAME_PACKAGES, emptySet()
                ).orEmpty()
                if (currentPackage !in rejected &&
                    currentPackage !in confirmed &&
                    currentPackage != promptedPackage
                ) {
                    pendingGameName = currentApp
                    pendingGamePackage = currentPackage
                    promptedPackage = currentPackage
                    showGamePrompt = true
                } else {
                    showGamePrompt = false
                }
            }
        }
    }

    val rejectPendingGame = {
        showGamePrompt = false
    }

    val background = Color(0xFF090D18)
    val panel = Color(0xFF151D30)
    val panelRaised = Color(0xFF1B2640)
    val accent = Color(0xFF8B7CFF)
    val muted = Color(0xFF9CA9C5)
    val success = Color(0xFF65D7AA)

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            background = background,
            surface = panel,
            onSurface = Color.White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = background) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        androidx.compose.foundation.Image(
                            painter = painterResource(R.drawable.ic_gamepresence_mark),
                            contentDescription = "Logo GamePresence",
                            modifier = Modifier.padding(10.dp).size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "GamePresence",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Tu actividad, bajo tu control",
                            color = muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (enabled) success.copy(alpha = 0.15f) else panelRaised
                    ) {
                        Text(
                            if (enabled) "ACTIVO" else "PAUSADO",
                            color = if (enabled) success else muted,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (usageGranted) success else Color(0xFFFFC46B),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (usageGranted) "Permiso de uso concedido" else "Permiso pendiente",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (usageGranted) "La detección se procesa en este teléfono."
                                else "Android necesita que lo habilites desde Ajustes.",
                                color = muted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!usageGranted) {
                            TextButton(onClick = onGrantUsage) { Text("Abrir") }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Text(
                            "JUEGO EN PRIMER PLANO",
                            color = muted,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (enabled) currentApp else "El detector está apagado",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (enabled && currentIsGame) success.copy(alpha = 0.14f)
                                else panelRaised
                            ) {
                                Text(
                                    when {
                                        !enabled -> "En espera"
                                        currentPackage.isBlank() -> "Abre un juego"
                                        currentIsGame -> "Juego reconocido"
                                        else -> "Aplicación detectada"
                                    },
                                    color = if (enabled && currentIsGame) success else muted,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            if (currentPackage.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    currentPackage,
                                    color = muted,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                        Text(
                            "La detección se actualiza cada dos segundos. GamePresence no se muestra a sí mismo como juego.",
                            color = muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Button(
                    onClick = {
                        if (enabled) onStop() else onStart()
                    },
                    enabled = usageGranted,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        if (enabled) "Desactivar detector" else "Activar detector",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Detectar solo juegos",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Muestra aviso si Android no clasifica la app como juego; desactívalo para elegir cualquier app detectada.",
                                color = muted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = gamesOnly,
                            onCheckedChange = { selected ->
                                prefs.edit().putBoolean(GameMonitorService.KEY_GAMES_ONLY, selected).apply()
                                gamesOnly = selected
                            }
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Juego seleccionado",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "Elección automática o manual",
                                color = muted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (selectedGameName.isNotBlank()) {
                            Text(
                                selectedGameName,
                                color = accent,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(if (selectedGamePackage == "manual") "Juego personalizado" else selectedGamePackage, color = muted, style = MaterialTheme.typography.labelSmall)
                            TextButton(
                                onClick = {
                                    prefs.edit()
                                        .remove(GameMonitorService.KEY_SELECTED_GAME_NAME)
                                        .remove(GameMonitorService.KEY_SELECTED_GAME_PACKAGE)
                                        .remove(GameMonitorService.KEY_CUSTOM_GAME_NAME)
                                        .apply()
                                    selectedGameName = ""
                                    selectedGamePackage = ""
                                }
                            ) { Text("Dejar de mostrar este juego") }
                        } else {
                            Text(
                                "Todavía no has elegido un juego. Puedes aceptar uno detectado o escribir un nombre personalizado.",
                                color = muted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                        HorizontalDivider(color = muted.copy(alpha = 0.22f))
                        Text("Juego personalizado", color = Color.White, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = customGameName,
                            onValueChange = { customGameName = it.take(48) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Nombre que se mostrará") },
                            placeholder = { Text("Ej. Mi aventura") },
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                val name = customGameName.trim()
                                if (name.isNotEmpty()) {
                                    prefs.edit()
                                        .putString(GameMonitorService.KEY_CUSTOM_GAME_NAME, name)
                                        .putString(GameMonitorService.KEY_SELECTED_GAME_NAME, name)
                                        .putString(GameMonitorService.KEY_SELECTED_GAME_PACKAGE, "manual")
                                        .apply()
                                    selectedGameName = name
                                    selectedGamePackage = "manual"
                                }
                            },
                            enabled = customGameName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Usar solo este juego") }

                Card(
                    colors = CardDefaults.cardColors(containerColor = panel),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(17.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Gamepad,
                                contentDescription = null,
                                tint = Color(0xFF9BA8FF),
                                modifier = Modifier.size(27.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Conexión con Discord",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (discordInstalled) "Discord instalado · cuenta sin verificar" else "Discord no está instalado",
                                    color = Color(0xFFFFC46B),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Text(
                            "Tu cuenta se inicia en la app oficial de Discord, no pegando un token aquí. GamePresence envía la actividad por el canal oficial cuando Discord está instalado y tu sesión está abierta. No puede iniciar sesión por ti ni forzar el estado «En línea».",
                            color = muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = applicationId,
                            onValueChange = {
                                applicationId = it.filter { digit -> digit in '0'..'9' }.take(20)
                                applicationIdError = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("ID público de la aplicación GamePresence") },
                            placeholder = { Text("Ej. 123456789012345678") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = applicationIdError,
                            supportingText = {
                                Text(
                                    if (applicationIdError) "Introduce un ID numérico de 17 a 20 dígitos."
                                    else "No introduzcas contraseñas, tokens ni códigos de acceso."
                                )
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val valid = ApplicationIdValidator.isValid(applicationId)
                                    applicationIdError = !valid
                                    if (valid) {
                                        prefs.edit().putString(DiscordSetup.KEY_APPLICATION_ID, applicationId).apply()
                                        discordActionMessage = "ID guardado y formato válido. La cuenta todavía no está verificada: falta integrar el SDK oficial de Discord."
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Guardar ID") }
                            Button(
                                onClick = {
                                    discordActionMessage = if (onOpenDiscord()) {
                                        "Discord se abrió. Comprueba que tu cuenta esté iniciada."
                                    } else {
                                        "Discord no estaba instalado; se abrió su página oficial."
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Abrir Discord") }
                        }
                        OutlinedButton(
                            onClick = onOpenDeveloperPortal,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Obtener SDK oficial de Discord") }
                        Text(
                            "Se abrirá el Developer Portal. Entra en tu aplicación, abre la sección Discord Social SDK y descarga el paquete Android. GamePresence no puede descargarlo automáticamente desde tu cuenta.",
                            color = muted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = {
                                val valid = ApplicationIdValidator.isValid(applicationId)
                                applicationIdError = !valid
                                if (valid) {
                                    prefs.edit().putString(DiscordSetup.KEY_APPLICATION_ID, applicationId).apply()
                                    discordActionMessage = onConnectDiscord(applicationId, selectedGameName)
                                } else {
                                    discordActionMessage = "Introduce y guarda el ID público de tu aplicación."
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = applicationId.isNotBlank() &&
                                DiscordNativeBridge.isAvailable &&
                                selectedGameName.isNotBlank() &&
                                discordInstalled
                        ) { Text("Publicar actividad en Discord") }
                        if (discordActionMessage.isNotBlank()) {
                            Text(discordActionMessage, color = muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            if (DiscordNativeBridge.isAvailable) "SDK oficial detectado. El juego se puede preparar sin conexión y se publicará cuando Discord esté abierto con tu sesión iniciada." else "SDK oficial pendiente: falta añadir el paquete Android de Discord Social SDK. La configuración personalizada se guarda localmente; la publicación permanecerá desactivada hasta integrar y verificar el SDK.",
                            color = Color(0xFFFFD18A),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Text(
                    "GamePresence 0.5.0 · actividad controlada por ti",
                    color = Color(0xFF7E8AA5),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                )
            }
        }
    }

    if (showGamePrompt && pendingGameName.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { rejectPendingGame() },
            title = { Text("¿Esta aplicación es un juego?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        pendingGameName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Android no ha podido clasificar esta aplicación. " +
                            "Confirma si es un juego para que GamePresence aprenda tu elección."
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val confirmed = prefs.getStringSet(
                            GameMonitorService.KEY_CONFIRMED_GAME_PACKAGES, emptySet()
                        ).orEmpty().toMutableSet().apply { add(pendingGamePackage) }
                        val rejected = prefs.getStringSet(
                            GameMonitorService.KEY_REJECTED_GAME_PACKAGES, emptySet()
                        ).orEmpty().toMutableSet().apply { remove(pendingGamePackage) }
                        prefs.edit()
                            .putStringSet(GameMonitorService.KEY_CONFIRMED_GAME_PACKAGES, confirmed)
                            .putStringSet(GameMonitorService.KEY_REJECTED_GAME_PACKAGES, rejected)
                            .putString(GameMonitorService.KEY_SELECTED_GAME_NAME, pendingGameName)
                            .putString(GameMonitorService.KEY_SELECTED_GAME_PACKAGE, pendingGamePackage)
                            .apply()
                        selectedGameName = pendingGameName
                        selectedGamePackage = pendingGamePackage
                        showGamePrompt = false
                    }
                ) { Text("Sí, es un juego") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val rejected = prefs.getStringSet(
                            GameMonitorService.KEY_REJECTED_GAME_PACKAGES, emptySet()
                        ).orEmpty().toMutableSet().apply { add(pendingGamePackage) }
                        val confirmed = prefs.getStringSet(
                            GameMonitorService.KEY_CONFIRMED_GAME_PACKAGES, emptySet()
                        ).orEmpty().toMutableSet().apply { remove(pendingGamePackage) }
                        prefs.edit()
                            .putStringSet(GameMonitorService.KEY_REJECTED_GAME_PACKAGES, rejected)
                            .putStringSet(GameMonitorService.KEY_CONFIRMED_GAME_PACKAGES, confirmed)
                            .apply()
                        showGamePrompt = false
                    }
                ) { Text("No, es una aplicación normal") }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = panel
        )
    }
