package com.anchor.focus.data.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.anchor.focus.core.permissions.PermissionHealthChecker
import com.anchor.focus.data.local.AnchorDao
import com.anchor.focus.data.local.UsageLogEntity
import java.time.LocalDate
import java.util.Calendar

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val foregroundMinutes: Int,
    val foregroundMillis: Long,
    val openCount: Int = 0
)

class UsageStatsHelper(private val context: Context) {

    fun getTodayUsageStatsByPackage(): Map<String, UsageSessionAggregator.PackageUsageStats> {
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

        return UsageSessionAggregator.computeUsageStatsByPackage(
            events = rawEvents,
            startOfDayMillis = startOfDay,
            nowMillis = now,
            excludedPackage = context.packageName
        )
    }

    fun getTodayUsageMillisByPackage(): Map<String, Long> {
        return getTodayUsageStatsByPackage().mapValues { it.value.foregroundMillis }
    }

    /**
     * Persists today's actual usage (foreground millis, open counts, night-time usage) into [UsageLogEntity].
     */
    suspend fun syncTodayUsageLogs(
        dao: AnchorDao,
        statsByPkg: Map<String, UsageSessionAggregator.PackageUsageStats> = getTodayUsageStatsByPackage()
    ) {
        if (statsByPkg.isEmpty()) return
        val dateKey = LocalDate.now().toString()
        val pm = context.packageManager

        for ((pkg, stats) in statsByPkg) {
            if (stats.foregroundMillis < 30_000L) continue
            resolveAppName(pm, pkg) ?: continue
            val existing = dao.getUsageLog(dateKey, pkg)
            dao.upsertUsageLog(
                UsageLogEntity(
                    id = existing?.id ?: 0L,
                    dateKey = dateKey,
                    packageName = pkg,
                    foregroundMillis = stats.foregroundMillis,
                    openCount = stats.openCount,
                    blockedCount = existing?.blockedCount ?: 0,
                    nightForegroundMillis = stats.nightForegroundMillis
                )
            )
        }
    }

    fun getTodayTopApps(
        limit: Int = 10,
        statsByPkg: Map<String, UsageSessionAggregator.PackageUsageStats> = getTodayUsageStatsByPackage()
    ): List<AppUsageSummary> {
        if (statsByPkg.isEmpty()) return emptyList()
        val pm = context.packageManager
        return statsByPkg.entries
            .sortedByDescending { it.value.foregroundMillis }
            .mapNotNull { (pkg, stats) ->
                if (stats.foregroundMillis < 30_000L) return@mapNotNull null
                val label = resolveAppName(pm, pkg) ?: return@mapNotNull null
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    foregroundMinutes = (stats.foregroundMillis / 60_000L).toInt(),
                    foregroundMillis = stats.foregroundMillis,
                    openCount = stats.openCount
                )
            }
            .take(limit)
    }

    fun getDistractingApps(
        savedRulePackages: Set<String>,
        statsByPkg: Map<String, UsageSessionAggregator.PackageUsageStats>,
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

            val stats = statsByPkg[pkg]
            val usedMillis = stats?.foregroundMillis ?: 0L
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

            val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: continue
            result.add(
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    foregroundMinutes = (usedMillis / 60_000L).toInt(),
                    foregroundMillis = usedMillis,
                    openCount = stats?.openCount ?: 0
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
