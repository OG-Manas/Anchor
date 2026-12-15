package com.anchor.focus.data.usage

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Pure-Kotlin foreground session aggregator for Android UsageEvents.
 * Handles:
 * 1. Chronological sorting of out-of-order UsageEvents streams.
 * 2. Pre-midnight lookback events so sessions active across 00:00 credit accurately without double-counting.
 * 3. Multi-activity transitions within the same package (interval union).
 * 4. Incomplete / missing PAUSED/STOPPED events closed safely on SCREEN_NON_INTERACTIVE, KEYGUARD_SHOWN,
 *    DEVICE_SHUTDOWN, or prior to a fresh SCREEN_INTERACTIVE pulse.
 * 5. Active foreground sessions open at [windowEndMillis].
 * 6. App open counts (strictly from in-window RESUMED transitions) and night-time usage (22:00..06:00).
 */
object UsageSessionAggregator {

    const val EVENT_RESUMED = 1
    const val EVENT_PAUSED = 2
    const val EVENT_SCREEN_INTERACTIVE = 15
    const val EVENT_SCREEN_NON_INTERACTIVE = 16
    const val EVENT_KEYGUARD_SHOWN = 18
    const val EVENT_STOPPED = 23
    const val EVENT_DEVICE_SHUTDOWN = 26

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
        excludedPackage: String? = null,
        zoneId: ZoneId = ZoneOffset.UTC
    ): Map<String, PackageUsageStats> {
        if (nowMillis <= startOfDayMillis) return emptyMap()

        val orderedEvents = events.sortedBy { it.timestampMillis }
        val activeStarts = HashMap<SessionKey, Long>()
        val activeCountByPkg = HashMap<String, Int>()
        val openCountByPkg = HashMap<String, Int>()
        val seenKeysInWindow = HashSet<SessionKey>()
        val intervalsByPkg = HashMap<String, MutableList<Interval>>()

        fun closeAllActive(atMillis: Long) {
            if (activeStarts.isEmpty()) return
            for ((key, rawStart) in activeStarts) {
                val clippedStart = maxOf(rawStart, startOfDayMillis)
                val clippedEnd = minOf(atMillis, nowMillis)
                if (clippedEnd > clippedStart) {
                    intervalsByPkg.getOrPut(key.packageName) { ArrayList() }
                        .add(Interval(clippedStart, clippedEnd))
                }
            }
            activeStarts.clear()
            activeCountByPkg.clear()
        }

        for (event in orderedEvents) {
            val ts = event.timestampMillis
            if (ts > nowMillis) continue

            when (event.eventType) {
                EVENT_SCREEN_NON_INTERACTIVE, EVENT_KEYGUARD_SHOWN, EVENT_DEVICE_SHUTDOWN -> {
                    closeAllActive(ts)
                    continue
                }
                EVENT_SCREEN_INTERACTIVE -> {
                    // Any session still unclosed from an earlier screen cycle lost its stop/pause event;
                    // drop stale start markers at this wake point rather than inflating overnight hours.
                    activeStarts.clear()
                    activeCountByPkg.clear()
                    continue
                }
            }

            val pkg = event.packageName
            if (pkg.isBlank() || pkg == excludedPackage) continue
            val key = SessionKey(pkg, event.className.orEmpty())
            val inWindow = ts >= startOfDayMillis

            when (event.eventType) {
                EVENT_RESUMED -> {
                    if (inWindow) {
                        seenKeysInWindow.add(key)
                    }
                    if (!activeStarts.containsKey(key)) {
                        activeStarts[key] = ts
                        val currentCount = activeCountByPkg[pkg] ?: 0
                        if (inWindow && currentCount == 0) {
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
                        val clippedStart = maxOf(start, startOfDayMillis)
                        val clippedEnd = minOf(ts, nowMillis)
                        if (clippedEnd > clippedStart) {
                            intervalsByPkg.getOrPut(pkg) { ArrayList() }
                                .add(Interval(clippedStart, clippedEnd))
                        }
                    } else if (inWindow && !seenKeysInWindow.contains(key) && ts > startOfDayMillis) {
                        // Fallback when OS UsageEvents retention cut off pre-midnight RESUMED event
                        intervalsByPkg.getOrPut(pkg) { ArrayList() }
                            .add(Interval(startOfDayMillis, minOf(ts, nowMillis)))
                    }
                    if (inWindow) {
                        seenKeysInWindow.add(key)
                    }
                }
            }
        }

        // Credit any currently open foreground sessions up to window end
        closeAllActive(nowMillis)

        val startDate = Instant.ofEpochMilli(startOfDayMillis).atZone(zoneId).toLocalDate()
        val morningEnd = startDate.atTime(6, 0).atZone(zoneId).toInstant().toEpochMilli()
        val lateNightStart = startDate.atTime(22, 0).atZone(zoneId).toInstant().toEpochMilli()
        val endOfDay = startDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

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
