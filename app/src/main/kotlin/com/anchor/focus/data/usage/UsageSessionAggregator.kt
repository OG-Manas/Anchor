package com.anchor.focus.data.usage

/**
 * Pure-Kotlin foreground session aggregator for UsageEvents.
 * Handles:
 * 1. Multi-activity transitions within the same package (tracked per activity key and merged).
 * 2. Apps already foregrounded before midnight (credits from [startOfDay] on first pause/stop).
 * 3. Active foreground sessions open at [nowMillis].
 */
object UsageSessionAggregator {

    const val EVENT_RESUMED = 1
    const val EVENT_PAUSED = 2
    const val EVENT_STOPPED = 23

    data class RawUsageEvent(
        val packageName: String,
        val className: String?,
        val eventType: Int,
        val timestampMillis: Long
    )

    private data class SessionKey(val packageName: String, val className: String)
    private data class Interval(val start: Long, val end: Long)

    fun computeForegroundMillisByPackage(
        events: Iterable<RawUsageEvent>,
        startOfDayMillis: Long,
        nowMillis: Long,
        excludedPackage: String? = null
    ): Map<String, Long> {
        val activeStarts = HashMap<SessionKey, Long>()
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
                    }
                }
                EVENT_PAUSED, EVENT_STOPPED -> {
                    val start = activeStarts.remove(key)
                    if (start != null) {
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

        // Merge overlapping activity intervals per package to prevent double-counting
        val totals = HashMap<String, Long>(intervalsByPkg.size)
        for ((pkg, rawIntervals) in intervalsByPkg) {
            if (rawIntervals.isEmpty()) continue
            val sorted = rawIntervals.sortedBy { it.start }
            var total = 0L
            var curStart = sorted[0].start
            var curEnd = sorted[0].end

            for (i in 1 until sorted.size) {
                val next = sorted[i]
                if (next.start <= curEnd) {
                    if (next.end > curEnd) curEnd = next.end
                } else {
                    total += (curEnd - curStart)
                    curStart = next.start
                    curEnd = next.end
                }
            }
            total += (curEnd - curStart)
            if (total > 0L) {
                totals[pkg] = total
            }
        }
        return totals
    }
}
