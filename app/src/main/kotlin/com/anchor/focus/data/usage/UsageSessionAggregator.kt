package com.anchor.focus.data.usage

/**
 * Pure-Kotlin foreground session aggregator for UsageEvents.
 * Handles:
 * 1. Multi-activity transitions within the same package (tracked per activity key and merged).
 * 2. Apps already foregrounded before midnight (credits from [startOfDayMillis] on first pause/stop).
 * 3. Active foreground sessions open at [nowMillis].
 * 4. App open counts (foreground transitions) and night-time usage (22:00..06:00).
 */
object UsageSessionAggregator {

    const val EVENT_RESUMED = 1
    const val EVENT_PAUSED = 2
    const val EVENT_STOPPED = 23

    private const val HOUR_MS = 3_600_000L

    data class RawUsageEvent(
        val packageName: String,
        val className: String?,
        val eventType: Int,
        val timestampMillis: Long
    )

    data class PackageUsageStats(
        val foregroundMillis: Long,
        val openCount: Int,
        val nightForegroundMillis: Long
    )

    private data class SessionKey(val packageName: String, val className: String)
    private data class Interval(val start: Long, val end: Long)

    fun computeForegroundMillisByPackage(
        events: Iterable<RawUsageEvent>,
        startOfDayMillis: Long,
        nowMillis: Long,
        excludedPackage: String? = null
    ): Map<String, Long> {
        return computeUsageStatsByPackage(
            events = events,
            startOfDayMillis = startOfDayMillis,
            nowMillis = nowMillis,
            excludedPackage = excludedPackage
        ).mapValues { it.value.foregroundMillis }
    }

    fun computeUsageStatsByPackage(
        events: Iterable<RawUsageEvent>,
        startOfDayMillis: Long,
        nowMillis: Long,
        excludedPackage: String? = null
    ): Map<String, PackageUsageStats> {
        val activeStarts = HashMap<SessionKey, Long>()
        val activeCountByPkg = HashMap<String, Int>()
        val openCountByPkg = HashMap<String, Int>()
        val seenKeys = HashSet<SessionKey>()
        val intervalsByPkg = HashMap<String, MutableList<Interval>>()

        for (event in events) {
            val pkg = event.packageName
            if (pkg.isBlank() || pkg == excludedPackage) continue
            val ts = event.timestampMillis.coerceIn(startOfDayMillis, nowMillis)
            val key = SessionKey(pkg, event.className.orEmpty())

            when (event.eventType) {
                EVENT_RESUMED -> {
                    seenKeys.add(key)
                    if (!activeStarts.containsKey(key)) {
                        activeStarts[key] = ts
                        val currentCount = activeCountByPkg[pkg] ?: 0
                        if (currentCount == 0) {
                            openCountByPkg[pkg] = (openCountByPkg[pkg] ?: 0) + 1
                        }
                        activeCountByPkg[pkg] = currentCount + 1
                    }
                }
                EVENT_PAUSED, EVENT_STOPPED -> {
                    val start = activeStarts.remove(key)
                    if (start != null) {
                        val currentCount = activeCountByPkg[pkg] ?: 0
                        if (currentCount > 0) {
                            activeCountByPkg[pkg] = currentCount - 1
                        }
                        if (ts > start) {
                            intervalsByPkg.getOrPut(pkg) { ArrayList() }.add(Interval(start, ts))
                        }
                    } else if (!seenKeys.contains(key) && ts > startOfDayMillis) {
                        // App activity was already active before midnight
                        intervalsByPkg.getOrPut(pkg) { ArrayList() }.add(Interval(startOfDayMillis, ts))
                    }
                    seenKeys.add(key)
                }
            }
        }

        // Credit any currently open foreground sessions up to nowMillis
        for ((key, start) in activeStarts) {
            if (nowMillis > start) {
                intervalsByPkg.getOrPut(key.packageName) { ArrayList() }.add(Interval(start, nowMillis))
            }
        }

        val morningEnd = startOfDayMillis + 6L * HOUR_MS
        val lateNightStart = startOfDayMillis + 22L * HOUR_MS
        val endOfDay = startOfDayMillis + 24L * HOUR_MS

        val totals = HashMap<String, PackageUsageStats>(intervalsByPkg.size)
        for ((pkg, rawIntervals) in intervalsByPkg) {
            if (rawIntervals.isEmpty()) continue
            val sorted = rawIntervals.sortedBy { it.start }
            var total = 0L
            var nightTotal = 0L
            var curStart = sorted[0].start
            var curEnd = sorted[0].end

            for (i in 1 until sorted.size) {
                val next = sorted[i]
                if (next.start <= curEnd) {
                    if (next.end > curEnd) curEnd = next.end
                } else {
                    total += (curEnd - curStart)
                    nightTotal += overlap(curStart, curEnd, startOfDayMillis, morningEnd) +
                        overlap(curStart, curEnd, lateNightStart, endOfDay)
                    curStart = next.start
                    curEnd = next.end
                }
            }
            total += (curEnd - curStart)
            nightTotal += overlap(curStart, curEnd, startOfDayMillis, morningEnd) +
                overlap(curStart, curEnd, lateNightStart, endOfDay)

            if (total > 0L) {
                totals[pkg] = PackageUsageStats(
                    foregroundMillis = total,
                    openCount = openCountByPkg[pkg] ?: 0,
                    nightForegroundMillis = nightTotal
                )
            }
        }
        return totals
    }

    private fun overlap(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Long {
        val start = maxOf(aStart, bStart)
        val end = minOf(aEnd, bEnd)
        return (end - start).coerceAtLeast(0L)
    }
}
