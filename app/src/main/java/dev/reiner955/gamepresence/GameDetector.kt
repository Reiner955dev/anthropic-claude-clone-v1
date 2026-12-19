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
        return ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED
    }

    /** Rebuild the current foreground package from recent Android usage events. */
    fun foregroundApp(context: Context): ForegroundApp? {
        if (!hasUsageAccess(context)) return null
        return try {
            val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            // A 30-second window loses the RESUMED event when a game stays open
            // longer than 30 seconds. Reconstruct the foreground app from a
            // full-day event window instead.
            val start = end - 24L * 60L * 60L * 1_000L
            val events = manager.queryEvents(start, end)
            var foregroundPackage: String? = null
            var sawLifecycleEvents = false
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                val resumed = if (Build.VERSION.SDK_INT >= 29) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                val paused = if (Build.VERSION.SDK_INT >= 29) {
                    event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                        event.eventType == UsageEvents.Event.ACTIVITY_STOPPED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
                }
                if (resumed || paused) sawLifecycleEvents = true

                if (resumed) foregroundPackage = pkg
                if (paused && foregroundPackage == pkg) foregroundPackage = null
            }

            // Some OEM builds return non-empty streams containing only system
            // events. Fall back when no app lifecycle events were available.
            val pkg = foregroundPackage ?: (
                if (!sawLifecycleEvents) {
                    manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 120_000L, end)
                        .orEmpty()
                        .asSequence()
                        .filter { it.lastTimeUsed >= end - 120_000L }
                        .maxByOrNull { it.lastTimeUsed }
                        ?.packageName
                } else null
            ) ?: return null
            if (pkg == context.packageName ||
                pkg.startsWith("com.android.systemui") ||
                pkg.startsWith("com.android.launcher") ||
                pkg == "com.sec.android.app.launcher"
            ) return null
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            val confirmedGamePackages = context
                .getSharedPreferences(GameMonitorService.PREFS, Context.MODE_PRIVATE)
                .getStringSet(GameMonitorService.KEY_CONFIRMED_GAME_PACKAGES, emptySet())
                .orEmpty()
            ForegroundApp(
                pkg,
                context.packageManager.getApplicationLabel(info).toString(),
                GameClassifier.isGame(
                    androidClassifiedAsGame = info.category == ApplicationInfo.CATEGORY_GAME,
                    packageName = pkg,
                    confirmedGamePackages = confirmedGamePackages
                )
            )
        } catch (_: Exception) {
            null
        }
    }
}
