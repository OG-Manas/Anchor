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
import java.time.ZoneId

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val foregroundMinutes: Int,
    val foregroundMillis: Long,
    val openCount: Int = 0,
    val openCountAvailable: Boolean = true
)

class UsageStatsHelper(private val context: Context) {

    companion object {
        private const val PRE_WINDOW_LOOKBACK_MILLIS = 6L * 3_600_000L
        const val DEFAULT_RETENTION_DAYS = 90L
        private const val MIN_TRACKED_APP_MILLIS = 15_000L
    }

    fun getTodayUsageStatsByPackage(
        nowMillis: Long = System.currentTimeMillis()
    ): Map<String, UsageSessionAggregator.PackageUsageStats> {
        val zone = ZoneId.systemDefault()
        val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        return queryUsageStatsForWindow(startOfDay, nowMillis)
    }

    fun queryUsageStatsForWindow(
        windowStartMillis: Long,
        windowEndMillis: Long
    ): Map<String, UsageSessionAggregator.PackageUsageStats> {
        if (!PermissionHealthChecker.hasUsageStatsPermission(context)) return emptyMap()
        if (windowEndMillis <= windowStartMillis) return emptyMap()

        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()

        val queryStart = (windowStartMillis - PRE_WINDOW_LOOKBACK_MILLIS).coerceAtLeast(0L)
        val events = try {
            usageStatsManager.queryEvents(queryStart, windowEndMillis)
        } catch (_: SecurityException) {
            null
        } ?: return emptyMap()

        val event = UsageEvents.Event()
        val rawEvents = ArrayList<UsageSessionAggregator.RawUsageEvent>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val type = event.eventType
            val isLifecycle = type == UsageSessionAggregator.EVENT_RESUMED ||
                type == UsageSessionAggregator.EVENT_PAUSED ||
                type == UsageSessionAggregator.EVENT_STOPPED
            val isBoundary = type == UsageSessionAggregator.EVENT_SCREEN_INTERACTIVE ||
                type == UsageSessionAggregator.EVENT_SCREEN_NON_INTERACTIVE ||
                type == UsageSessionAggregator.EVENT_KEYGUARD_SHOWN ||
                type == UsageSessionAggregator.EVENT_DEVICE_SHUTDOWN

            if (!isLifecycle && !isBoundary) continue

            val pkg = event.packageName.orEmpty()
            if (isLifecycle && pkg.isBlank()) continue

            rawEvents.add(
                UsageSessionAggregator.RawUsageEvent(
                    packageName = pkg,
                    className = event.className,
                    eventType = type,
                    timestampMillis = event.timeStamp
                )
            )
        }

        return UsageSessionAggregator.computeUsageStatsByPackage(
            events = rawEvents,
            startOfDayMillis = windowStartMillis,
            nowMillis = windowEndMillis,
            excludedPackage = context.packageName,
            zoneId = ZoneId.systemDefault()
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
        syncUsageLogsForDate(dao, LocalDate.now(), statsByPkg)
    }

    /**
     * Backfills recent days within Android's UsageEvents retention window so weekly baseline
     * reflects real historical device activity even if Anchor was not opened every day.
     */
    suspend fun syncRecentUsageLogs(
        dao: AnchorDao,
        daysBack: Int = 6,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (!PermissionHealthChecker.hasUsageStatsPermission(context)) return
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        for (offset in 1..daysBack.coerceIn(1, 7)) {
            val targetDate = today.minusDays(offset.toLong())
            val dateKey = targetDate.toString()
            val existing = dao.getUsageLogsForDate(dateKey)
            if (existing.isNotEmpty()) continue

            val dayStart = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = targetDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                .coerceAtMost(nowMillis)
            val stats = queryUsageStatsForWindow(dayStart, dayEnd)
            if (stats.isNotEmpty()) {
                syncUsageLogsForDate(dao, targetDate, stats)
            }
        }
    }

    suspend fun enforceRetentionPolicy(
        dao: AnchorDao,
        retentionDays: Long = DEFAULT_RETENTION_DAYS,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val safeDays = retentionDays.coerceAtLeast(7L)
        val cutoffDateKey = LocalDate.now().minusDays(safeDays).toString()
        val cutoffMillis = nowMillis - safeDays * 86_400_000L
        dao.deleteUsageLogsOlderThan(cutoffDateKey)
        dao.deleteInterventionsOlderThan(cutoffMillis)
        dao.deleteCompletedFocusOlderThan(cutoffMillis)
    }

    private suspend fun syncUsageLogsForDate(
        dao: AnchorDao,
        date: LocalDate,
        statsByPkg: Map<String, UsageSessionAggregator.PackageUsageStats>
    ) {
        if (statsByPkg.isEmpty()) return
        val dateKey = date.toString()
        val pm = context.packageManager

        for ((pkg, stats) in statsByPkg) {
            if (stats.foregroundMillis < MIN_TRACKED_APP_MILLIS) continue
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
                if (stats.foregroundMillis < MIN_TRACKED_APP_MILLIS) return@mapNotNull null
                val label = resolveAppName(pm, pkg) ?: return@mapNotNull null
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    foregroundMinutes = (stats.foregroundMillis / 60_000L).toInt(),
                    foregroundMillis = stats.foregroundMillis,
                    openCount = stats.openCount,
                    openCountAvailable = true
                )
            }
            .take(limit)
    }

    fun resolveDisplayNames(packageNames: Collection<String>): Map<String, String> {
        if (packageNames.isEmpty()) return emptyMap()
        val pm = context.packageManager
        val result = HashMap<String, String>(packageNames.size)
        for (pkg in packageNames) {
            resolveAppName(pm, pkg)?.let { result[pkg] = it }
        }
        return result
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
                    openCount = stats?.openCount ?: 0,
                    openCountAvailable = stats != null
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
