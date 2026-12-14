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
     * Uses UsageEvents (ACTIVITY_RESUMED / ACTIVITY_PAUSED / ACTIVITY_STOPPED) from local midnight
     * to now via [UsageSessionAggregator] for accurate today screen time.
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
        val rawEvents = ArrayList<UsageSessionAggregator.RawUsageEvent>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val type = event.eventType
            if (type == UsageEvents.Event.ACTIVITY_RESUMED ||
                type == UsageEvents.Event.ACTIVITY_PAUSED ||
                type == UsageEvents.Event.ACTIVITY_STOPPED
            ) {
                rawEvents.add(
                    UsageSessionAggregator.RawUsageEvent(
                        packageName = pkg,
                        className = event.className,
                        eventType = type,
                        timestampMillis = event.timeStamp
                    )
                )
            }
        }

        val totalMillisByPkg = UsageSessionAggregator.computeForegroundMillisByPackage(
            events = rawEvents,
            startOfDayMillis = startOfDay,
            nowMillis = now,
            excludedPackage = context.packageName
        )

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
