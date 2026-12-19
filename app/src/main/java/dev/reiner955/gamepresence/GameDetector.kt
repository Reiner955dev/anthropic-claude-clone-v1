package dev.reiner955.gamepresence

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Process

data class ForegroundApp(val packageName: String, val label: String, val isGame: Boolean)

object GameDetector {
    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(),
            context.packageName) == AppOpsManager.MODE_ALLOWED
    }

    fun foregroundApp(context: Context): ForegroundApp? {
        if (!hasUsageAccess(context)) return null
        return try {
            val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val events = manager.queryEvents(end - 120_000L, end)
            val event = UsageEvents.Event()
            var current: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val resumed = if (Build.VERSION.SDK_INT >= 29)
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                val paused = if (Build.VERSION.SDK_INT >= 29)
                    event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                        event.eventType == UsageEvents.Event.ACTIVITY_STOPPED
                else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
                }
                if (resumed) current = pkg
                if (paused && current == pkg) current = null
            }
            current?.takeIf { it != context.packageName &&
                !it.startsWith("com.android.systemui") &&
                !it.startsWith("com.android.launcher") }?.let { pkg ->
                val info = context.packageManager.getApplicationInfo(pkg, 0)
                ForegroundApp(pkg, context.packageManager.getApplicationLabel(info).toString(),
                    info.category == ApplicationInfo.CATEGORY_GAME)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun installedGameCount(context: Context): Int = try {
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        context.packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { it.activityInfo?.applicationInfo }
            .filter { it.packageName != context.packageName &&
                it.category == ApplicationInfo.CATEGORY_GAME }
            .map { it.packageName }.distinct().size
    } catch (_: Exception) { 0 }
}
