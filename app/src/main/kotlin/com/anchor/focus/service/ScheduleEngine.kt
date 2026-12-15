package com.anchor.focus.service

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.ScheduleBlockLogEntity
import com.anchor.focus.data.local.ScheduleBlockStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime

enum class ScheduleBlockType(val title: String, val subtitle: String, val restrictsApps: Boolean) {
    STUDY("Study Block", "Scheduled study window with app focus guard", true),
    DEEP_FOCUS("Deep Focus", "Strict scheduled block on distracting apps", true),
    BREAK("Break Block", "Scheduled rest window without blocking", false),
    BEDTIME("Bedtime", "Evening wind-down and distraction lock", true);

    companion object {
        fun fromRaw(raw: String): ScheduleBlockType {
            return entries.firstOrNull { it.name == raw } ?: STUDY
        }
    }
}

/**
 * Pure, deterministic time-blocking and schedule evaluation engine.
 * Supports same-day blocks (09:00–11:00) and overnight blocks (22:30–06:30),
 * 1-day skip exceptions, and missed-block reconciliation.
 */
object ScheduleEngine {

    const val ALL_DAYS_MASK = 0b1111111
    const val WEEKDAYS_MASK = 0b0011111 // Mon..Fri (bits 0..4)
    const val WEEKENDS_MASK = 0b1100000 // Sat..Sun (bits 5..6)

    fun dayBit(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun isScheduledOnDay(daysMask: Int, dayOfWeek: DayOfWeek): Boolean {
        return (daysMask and dayBit(dayOfWeek)) != 0
    }

    fun startMinuteOfDay(session: FocusSessionEntity): Int {
        return (session.startHour.coerceIn(0, 23) * 60) + session.startMinute.coerceIn(0, 59)
    }

    fun endMinuteOfDay(session: FocusSessionEntity): Int {
        return (session.endHour.coerceIn(0, 23) * 60) + session.endMinute.coerceIn(0, 59)
    }

    fun isOvernight(session: FocusSessionEntity): Boolean {
        return endMinuteOfDay(session) <= startMinuteOfDay(session)
    }

    fun restrictedPackages(session: FocusSessionEntity): Set<String> {
        return session.restrictedPackagesCsv
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    /**
     * Returns the occurrence [LocalDate] on which the active block started if [session]
     * is currently active at [now], or null if it is not active right now.
     */
    fun activeOccurrenceDate(session: FocusSessionEntity, now: ZonedDateTime): LocalDate? {
        if (!session.isEnabled) return null
        val startMin = startMinuteOfDay(session)
        val endMin = endMinuteOfDay(session)
        if (startMin == endMin) return null

        val nowMin = now.hour * 60 + now.minute
        val today = now.toLocalDate()

        if (startMin < endMin) {
            if (nowMin in startMin until endMin &&
                isScheduledOnDay(session.daysMask, today.dayOfWeek) &&
                session.skippedDateKey != today.toString()
            ) {
                return today
            }
            return null
        }

        // Overnight block (e.g., 22:30 -> 06:30):
        // Part 1: [startMin, 24:00) on today's schedule
        if (nowMin >= startMin &&
            isScheduledOnDay(session.daysMask, today.dayOfWeek) &&
            session.skippedDateKey != today.toString()
        ) {
            return today
        }
        // Part 2: [00:00, endMin) from yesterday's schedule
        val yesterday = today.minusDays(1)
        if (nowMin < endMin &&
            isScheduledOnDay(session.daysMask, yesterday.dayOfWeek) &&
            session.skippedDateKey != yesterday.toString()
        ) {
            return yesterday
        }
        return null
    }

    fun isActiveAt(session: FocusSessionEntity, now: ZonedDateTime): Boolean {
        return activeOccurrenceDate(session, now) != null
    }

    fun findActiveBlock(sessions: List<FocusSessionEntity>, now: ZonedDateTime): FocusSessionEntity? {
        return sessions.firstOrNull { isActiveAt(it, now) }
    }

    /**
     * Evaluates recent scheduled occurrences (up to [lookbackDays]) whose window has finished
     * before [now], producing [ScheduleBlockLogEntity] records for any unlogged completed,
     * skipped, or missed occurrences. Existing finalized logs are preserved.
     */
    fun computeLogsToRecord(
        sessions: List<FocusSessionEntity>,
        existingLogs: List<ScheduleBlockLogEntity>,
        completedFocusSessions: List<CompletedFocusSessionEntity>,
        now: ZonedDateTime,
        lookbackDays: Int = 6
    ): List<ScheduleBlockLogEntity> {
        if (sessions.isEmpty()) return emptyList()

        val existingByKey = existingLogs.associateBy { it.scheduleId to it.dateKey }
        val focusByDate = completedFocusSessions.groupBy { it.dateKey }
        val today = now.toLocalDate()
        val nowMillis = now.toInstant().toEpochMilli()
        val toInsert = mutableListOf<ScheduleBlockLogEntity>()

        for (session in sessions) {
            if (!session.isEnabled || session.id <= 0L) continue
            val startMin = startMinuteOfDay(session)
            val endMin = endMinuteOfDay(session)
            if (startMin == endMin) continue
            val overnight = isOvernight(session)

            for (offset in lookbackDays downTo 0) {
                val occDate = today.minusDays(offset.toLong())
                if (!isScheduledOnDay(session.daysMask, occDate.dayOfWeek)) continue

                val dateKey = occDate.toString()
                val existing = existingByKey[session.id to dateKey]
                if (existing != null && existing.status != ScheduleBlockStatus.IN_PROGRESS) {
                    continue
                }

                val endDate = if (overnight) occDate.plusDays(1) else occDate
                val windowStart = occDate.atTime(session.startHour.coerceIn(0, 23), session.startMinute.coerceIn(0, 59))
                    .atZone(now.zone)
                val windowEnd = endDate.atTime(session.endHour.coerceIn(0, 23), session.endMinute.coerceIn(0, 59))
                    .atZone(now.zone)

                // Do not mark future or currently running windows as missed
                if (windowEnd.isAfter(now)) continue

                val status = when {
                    session.skippedDateKey == dateKey -> ScheduleBlockStatus.SKIPPED
                    hasMatchingFocus(
                        focusSessions = focusByDate[dateKey].orEmpty() +
                            if (overnight) focusByDate[endDate.toString()].orEmpty() else emptyList(),
                        windowStartMillis = windowStart.toInstant().toEpochMilli(),
                        windowEndMillis = windowEnd.toInstant().toEpochMilli()
                    ) -> ScheduleBlockStatus.COMPLETED
                    else -> ScheduleBlockStatus.MISSED
                }

                toInsert.add(
                    ScheduleBlockLogEntity(
                        id = existing?.id ?: 0L,
                        scheduleId = session.id,
                        dateKey = dateKey,
                        scheduleName = session.name,
                        blockType = session.blockType,
                        plannedStartMinuteOfDay = startMin,
                        plannedEndMinuteOfDay = endMin,
                        status = status,
                        recordedAtMillis = nowMillis
                    )
                )
            }
        }
        return toInsert
    }

    private fun hasMatchingFocus(
        focusSessions: List<CompletedFocusSessionEntity>,
        windowStartMillis: Long,
        windowEndMillis: Long
    ): Boolean {
        return focusSessions.any { focus ->
            focus.completed &&
                focus.actualSeconds >= 300 &&
                focus.endMillis >= windowStartMillis &&
                focus.startMillis <= windowEndMillis
        }
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }

    fun formatDaysMask(daysMask: Int): String {
        if ((daysMask and ALL_DAYS_MASK) == ALL_DAYS_MASK) return "Every day"
        if ((daysMask and ALL_DAYS_MASK) == WEEKDAYS_MASK) return "Weekdays"
        if ((daysMask and ALL_DAYS_MASK) == WEEKENDS_MASK) return "Weekends"
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val selected = labels.filterIndexed { idx, _ -> (daysMask and (1 shl idx)) != 0 }
        return if (selected.isEmpty()) "No days" else selected.joinToString(", ")
    }
}
