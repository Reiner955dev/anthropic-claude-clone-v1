package dev.reiner955.gamepresence

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.app.usage.UsageStats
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

    /**
     * Rebuild the current foreground package from a short, fresh event window.
     * Do not reuse a package from yesterday's event history: that was the source
     * of stale detections when the user was looking at another app.
     */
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
            var sawEvents = false
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                sawEvents = true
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

                if (resumed) foregroundPackage = pkg
                if (paused && foregroundPackage == pkg) foregroundPackage = null
            }

            // Some OEM builds return an empty event stream. In that case only,
            // use very recent usage stats as a guarded fallback.
            val pkg = foregroundPackage ?: if (!sawEvents) {
                manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 120_000L, end)
                    .orEmpty()
                    .asSequence()
                    .filter { it.lastTimeUsed >= end - 120_000L }
                    .maxByOrNull(UsageStats::getLastTimeUsed)
                    ?.packageName
            } else null
            ?: return null
            if (pkg == context.packageName ||
                pkg.startsWith("com.android.systemui") ||
                pkg.startsWith("com.android.launcher") ||
                pkg == "com.sec.android.app.launcher"
            ) return null
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            ForegroundApp(
                pkg,
                context.packageManager.getApplicationLabel(info).toString(),
                info.category == ApplicationInfo.CATEGORY_GAME
            )
        } catch (_: Exception) {
            null
        }
    }
}
