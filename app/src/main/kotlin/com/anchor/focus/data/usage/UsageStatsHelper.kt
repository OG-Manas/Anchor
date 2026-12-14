package com.anchor.focus.data.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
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
     * Returns today's foreground millis per package from local midnight to now.
     */
    fun getTodayUsageMillisByPackage(): Map<String, Long> {
        if (!PermissionHealthChecker.hasUsageStatsPermission(context)) return emptyMap()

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

        val events = usageStatsManager.queryEvents(startOfDay, now) ?: return emptyMap()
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

        return UsageSessionAggregator.computeForegroundMillisByPackage(
            events = rawEvents,
            startOfDayMillis = startOfDay,
            nowMillis = now,
            excludedPackage = context.packageName
        )
    }

    /**
     * Uses UsageEvents from local midnight to now via [UsageSessionAggregator] for today's top apps.
     */
    fun getTodayTopApps(
        limit: Int = 10,
        usageByPkg: Map<String, Long> = getTodayUsageMillisByPackage()
    ): List<AppUsageSummary> {
        if (usageByPkg.isEmpty()) return emptyList()
        val pm = context.packageManager
        return usageByPkg.entries
            .sortedByDescending { it.value }
            .mapNotNull { (pkg, millis) ->
                if (millis < 30_000L) return@mapNotNull null
                val label = resolveAppName(pm, pkg) ?: return@mapNotNull null
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    foregroundMinutes = (millis / 60_000L).toInt(),
                    foregroundMillis = millis
                )
            }
            .take(limit)
    }

    /**
     * Returns curated launchable distracting apps (social, video, games, saved rules, and apps used today)
     * even if they haven't been opened yet today.
     */
    fun getDistractingApps(
        savedRulePackages: Set<String>,
        usageByPkg: Map<String, Long>,
        includeAllLaunchable: Boolean = false
    ): List<AppUsageSummary> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launcherIntent, 0)

        val seen = HashSet<String>(resolved.size)
        val result = ArrayList<AppUsageSummary>()

        for (info in resolved) {
            val appInfo = info.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue

            val usedMillis = usageByPkg[pkg] ?: 0L
            val hasRule = savedRulePackages.contains(pkg)
            if (!includeAllLaunchable && !DistractingAppsFilter.isLikelyDistracting(
                    packageName = pkg,
                    appCategory = appInfo.category,
                    hasSavedRule = hasRule,
                    todayUsedMillis = usedMillis
                )
            ) {
                continue
            }

            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: continue
            result.add(
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    foregroundMinutes = (usedMillis / 60_000L).toInt(),
                    foregroundMillis = usedMillis
                )
            )
        }

        return result.sortedWith(
            compareByDescending<AppUsageSummary> { savedRulePackages.contains(it.packageName) }
                .thenByDescending { it.foregroundMillis }
                .thenBy { it.appName.lowercase() }
        )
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
