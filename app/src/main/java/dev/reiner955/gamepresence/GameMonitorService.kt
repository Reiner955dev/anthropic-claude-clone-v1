package dev.reiner955.gamepresence

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameMonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification("Preparando detección…"))
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_CURRENT_APP)
            .remove(KEY_PACKAGE)
            .putBoolean(KEY_IS_GAME, false)
            .putLong(KEY_LAST_UPDATE, System.currentTimeMillis())
            .apply()
        setRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            setRunning(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (monitorJob?.isActive != true) {
            monitorJob = scope.launch {
                while (isActive) {
                    val detected = GameDetector.foregroundApp(this@GameMonitorService)
                    val gamesOnly = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getBoolean(KEY_GAMES_ONLY, false)
                    // Keep reporting the foreground app even when Android does
                    // not classify it as a game. The UI explains this and lets
                    // the user opt into detecting ordinary apps.
                    val app = detected
                    val status = when {
                        app == null -> "Esperando un juego o aplicación"
                        app.isGame -> "Jugando: ${app.label}"
                        gamesOnly -> "Detectada: ${app.label} · no clasificada como juego"
                        else -> "En uso: ${app.label}"
                    }
                    getSystemService(NotificationManager::class.java)
                        .notify(NOTIFICATION_ID, notification(status))
                    getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putString(KEY_CURRENT_APP, app?.label)
                        .putString(KEY_PACKAGE, app?.packageName)
                        .putBoolean(KEY_IS_GAME, app?.isGame == true)
                        .putLong(KEY_LAST_UPDATE, System.currentTimeMillis())
                        .apply()
                    delay(2_000L)
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        setRunning(false)
        monitorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun setRunning(value: Boolean) {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_RUNNING, value).apply()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Detección de juegos",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "Estado del detector GamePresence"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(text: String): Notification {
        val stopPendingIntent = PendingIntent.getService(this, 1,
            Intent(this, GameMonitorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val openPendingIntent = PendingIntent.getActivity(this, 2,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
            else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }
        return builder.setContentTitle("GamePresence").setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(openPendingIntent).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_media_pause),
                "Detener", stopPendingIntent).build()).build()
    }

    companion object {
        const val CHANNEL_ID = "gamepresence_monitor"
        const val NOTIFICATION_ID = 955
        const val PREFS = "gamepresence_state"
        const val KEY_RUNNING = "monitor_running"
        const val KEY_CURRENT_APP = "current_app"
        const val KEY_PACKAGE = "current_package"
        const val KEY_IS_GAME = "current_is_game"
        const val KEY_LAST_UPDATE = "last_update"
        const val KEY_GAMES_ONLY = "games_only"
        const val KEY_SELECTED_GAME_NAME = "selected_game_name"
        const val KEY_SELECTED_GAME_PACKAGE = "selected_game_package"
        const val KEY_CUSTOM_GAME_NAME = "custom_game_name"
        const val KEY_CONFIRMED_GAME_PACKAGES = "confirmed_game_packages"
        const val KEY_REJECTED_GAME_PACKAGES = "rejected_game_packages"
        const val ACTION_STOP = "dev.reiner955.gamepresence.STOP"
        fun isRunning(context: Context) = context.getSharedPreferences(PREFS,
            Context.MODE_PRIVATE).getBoolean(KEY_RUNNING, false)
    }
}
