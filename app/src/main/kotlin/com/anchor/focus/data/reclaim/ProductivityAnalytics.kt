package com.anchor.focus.data.reclaim

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.service.FocusTimerStyle
import java.time.LocalDate

/**
 * Pure, deterministic productivity and study analytics computed from [CompletedFocusSessionEntity]
 * records. Kept strictly separate from Android screen-time measurements so phone usage and
 * self-initiated study/focus time are never conflated or subtracted from each other.
 */
object ProductivityAnalytics {

    data class TodayProductivitySummary(
        val plannedMinutes: Int,
        val completedMinutes: Int,
        val completionRatePercent: Int?,
        val sessionCount: Int,
        val completedSessionCount: Int,
        val interruptionCount: Int
    )

    data class SubjectStudyBreakdown(
        val subject: String,
        val totalSeconds: Int,
        val sessionCount: Int,
        val completedCount: Int,
        val sharePercent: Int
    )

    data class WeeklyProductivitySummary(
        val totalFocusSeconds: Int,
        val totalPlannedMinutes: Int,
        val completedSessions: Int,
        val totalSessions: Int,
        val interruptionCount: Int,
        val subjectBreakdowns: List<SubjectStudyBreakdown>,
        val dailyFocusMinutes: List<Pair<String, Int>>
    )

    fun summarizeToday(todaySessions: List<CompletedFocusSessionEntity>): TodayProductivitySummary {
        if (todaySessions.isEmpty()) {
            return TodayProductivitySummary(
                plannedMinutes = 0,
                completedMinutes = 0,
                completionRatePercent = null,
                sessionCount = 0,
                completedSessionCount = 0,
                interruptionCount = 0
            )
        }
        val plannedMins = todaySessions
            .filter { it.timerStyle != FocusTimerStyle.STOPWATCH.name }
            .sumOf { it.plannedMinutes.coerceAtLeast(0) }
        val totalActualSeconds = todaySessions.sumOf { it.actualSeconds.coerceAtLeast(0) }
        val completedMins = totalActualSeconds / 60
        val plannedCountdownSecs = plannedMins * 60
        val completionRate = if (plannedCountdownSecs > 0) {
            val countdownActualSecs = todaySessions
                .filter { it.timerStyle != FocusTimerStyle.STOPWATCH.name }
                .sumOf { it.actualSeconds.coerceAtLeast(0) }
            ((countdownActualSecs * 100L) / plannedCountdownSecs).toInt().coerceIn(0, 100)
        } else {
            null
        }
        return TodayProductivitySummary(
            plannedMinutes = plannedMins,
            completedMinutes = completedMins,
            completionRatePercent = completionRate,
            sessionCount = todaySessions.size,
            completedSessionCount = todaySessions.count { it.completed },
            interruptionCount = todaySessions.sumOf { it.interruptionCount.coerceAtLeast(0) }
        )
    }

    fun summarizeSubjects(sessions: List<CompletedFocusSessionEntity>): List<SubjectStudyBreakdown> {
        if (sessions.isEmpty()) return emptyList()
        val totalSecondsAll = sessions.sumOf { it.actualSeconds.coerceAtLeast(0) }.coerceAtLeast(1)
        val grouped = sessions.groupBy { session ->
            session.subject.trim().ifBlank { "General" }
        }
        return grouped.map { (subject, list) ->
            val secs = list.sumOf { it.actualSeconds.coerceAtLeast(0) }
            val share = ((secs * 100L) / totalSecondsAll).toInt().coerceIn(0, 100)
            SubjectStudyBreakdown(
                subject = subject,
                totalSeconds = secs,
                sessionCount = list.size,
                completedCount = list.count { it.completed },
                sharePercent = share
            )
        }.sortedByDescending { it.totalSeconds }
    }

    fun summarizeWeekly(
        sessions: List<CompletedFocusSessionEntity>,
        today: LocalDate = LocalDate.now()
    ): WeeklyProductivitySummary {
        val dateKeys = (6 downTo 0).map { offset -> today.minusDays(offset.toLong()).toString() }
        val allowedSet = dateKeys.toSet()
        val weekSessions = sessions.filter { it.dateKey in allowedSet }
        val byDate = weekSessions.groupBy { it.dateKey }
        val daily = dateKeys.map { key ->
            val mins = byDate[key].orEmpty().sumOf { it.actualSeconds.coerceAtLeast(0) } / 60
            key to mins
        }
        val plannedMins = weekSessions
            .filter { it.timerStyle != FocusTimerStyle.STOPWATCH.name }
            .sumOf { it.plannedMinutes.coerceAtLeast(0) }
        return WeeklyProductivitySummary(
            totalFocusSeconds = weekSessions.sumOf { it.actualSeconds.coerceAtLeast(0) },
            totalPlannedMinutes = plannedMins,
            completedSessions = weekSessions.count { it.completed },
            totalSessions = weekSessions.size,
            interruptionCount = weekSessions.sumOf { it.interruptionCount.coerceAtLeast(0) },
            subjectBreakdowns = summarizeSubjects(weekSessions),
            dailyFocusMinutes = daily
        )
    }
}
