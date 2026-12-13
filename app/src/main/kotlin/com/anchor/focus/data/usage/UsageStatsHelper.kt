package com.anchor.focus.data.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import com.anchor.focus.core.permissions.PermissionHealthChecker
import java.util.Calendar

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val foregroundMinutes: Int,
    val foregroundMillis: Long
)

class UsageStatsHelper(private val context: Context) {

    /**
     * Uses UsageEvents (ACTIVITY_RESUMED / ACTIVITY_PAUSED) from local midnight to now
     * for accurate Digital Wellbeing-matching today screen time without UTC bucket bleed.
     */
    fun getTodayTopApps(limit: Int = 10): List<AppUsageSummary> {
        if (!PermissionHealthChecker.hasUsageStatsPermission(context)) return emptyList()

        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = calendar.timeInMillis
        val now = System.currentTimeMillis()

        val events = usageStatsManager.queryEvents(startOfDay, now) ?: return emptyList()
        val event = UsageEvents.Event()

        val activeStartByPkg = mutableMapOf<String, Long>()
        val totalMillisByPkg = mutableMapOf<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == context.packageName) continue

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStartByPkg.containsKey(pkg)) {
                        activeStartByPkg[pkg] = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = activeStartByPkg.remove(pkg)
                    if (start != null && event.timeStamp > start) {
                        totalMillisByPkg[pkg] = (totalMillisByPkg[pkg] ?: 0L) + (event.timeStamp - start)
                    }
                }
            }
        }

        // Credit any currently foregrounded app up to now
        for ((pkg, start) in activeStartByPkg) {
            if (now > start) {
                totalMillisByPkg[pkg] = (totalMillisByPkg[pkg] ?: 0L) + (now - start)
            }
        }

        val pm = context.packageManager
        return totalMillisByPkg.entries
            .sortedByDescending { it.value }
            .mapNotNull { (pkg, millis) ->
                val minutes = (millis / 60_000L).toInt()
                if (millis < 30_000L) return@mapNotNull null
                val label = resolveAppName(pm, pkg) ?: return@mapNotNull null
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    foregroundMinutes = minutes,
                    foregroundMillis = millis
                )
            }
            .take(limit)
    }

    private fun resolveAppName(pm: PackageManager, packageName: String): String? {
        return try {
            pm.getLaunchIntentForPackage(packageName) ?: return null
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            null
        }
    }
}
