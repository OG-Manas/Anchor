package com.anchor.focus.data.reclaim

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.ScheduleBlockLogEntity
import com.anchor.focus.data.local.ScheduleBlockStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Pure, deterministic gamification engine computing XP, Coins, Levels, non-punitive Streaks,
 * Daily Challenges, and Achievement Badges directly from persisted focus, intervention, and
 * schedule records. Daily XP is capped at [DAILY_XP_CAP] to keep rewards healthy and calm.
 */
object GamificationEngine {

    const val DAILY_XP_CAP = 300
    const val MAX_DAILY_INTERVENTION_REWARDS = 10

    data class LevelProgress(
        val level: Int,
        val title: String,
        val totalXp: Int,
        val xpIntoLevel: Int,
        val xpForNextLevel: Int
    ) {
        val progressFraction: Float
            get() = if (xpForNextLevel <= 0) 1f else (xpIntoLevel.toFloat() / xpForNextLevel.toFloat()).coerceIn(0f, 1f)
    }

    data class DailyChallenge(
        val id: String,
        val title: String,
        val progress: Int,
        val target: Int,
        val rewardXp: Int,
        val rewardCoins: Int
    ) {
        val completed: Boolean get() = progress >= target
        val progressFraction: Float
            get() = if (target <= 0) 1f else (progress.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }

    data class AchievementBadge(
        val id: String,
        val title: String,
        val description: String,
        val unlocked: Boolean
    )

    data class GamificationSnapshot(
        val totalXp: Int,
        val todayXp: Int,
        val dailyXpCapReached: Boolean,
        val totalCoins: Int,
        val level: LevelProgress,
        val dailyStreakDays: Int,
        val weeklyConsistencyWeeks: Int,
        val challenges: List<DailyChallenge>,
        val badges: List<AchievementBadge>
    ) {
        val unlockedBadgeCount: Int get() = badges.count { it.unlocked }
    }

    private val LEVEL_THRESHOLDS = listOf(
        0 to "Seedling",
        150 to "Steady",
        350 to "Focused",
        650 to "Disciplined",
        1050 to "Deep Worker",
        1600 to "Craftsman",
        2300 to "Master"
    )

    fun levelForXp(totalXp: Int): LevelProgress {
        val safeXp = totalXp.coerceAtLeast(0)
        var currentIndex = 0
        for (i in LEVEL_THRESHOLDS.indices) {
            if (safeXp >= LEVEL_THRESHOLDS[i].first) {
                currentIndex = i
            } else {
                break
            }
        }
        val (floorXp, title) = LEVEL_THRESHOLDS[currentIndex]
        val nextThreshold = LEVEL_THRESHOLDS.getOrNull(currentIndex + 1)?.first
        return if (nextThreshold != null) {
            LevelProgress(
                level = currentIndex + 1,
                title = title,
                totalXp = safeXp,
                xpIntoLevel = safeXp - floorXp,
                xpForNextLevel = (nextThreshold - floorXp).coerceAtLeast(1)
            )
        } else {
            val step = 800
            val extraLevels = (safeXp - floorXp) / step
            val into = (safeXp - floorXp) % step
            LevelProgress(
                level = currentIndex + 1 + extraLevels,
                title = title,
                totalXp = safeXp,
                xpIntoLevel = into,
                xpForNextLevel = step
            )
        }
    }

    fun computeSnapshot(
        focusSessions: List<CompletedFocusSessionEntity>,
        interventions: List<InterventionLogEntity>,
        scheduleBlockLogs: List<ScheduleBlockLogEntity>,
        today: LocalDate = LocalDate.now()
    ): GamificationSnapshot {
        val todayKey = today.toString()

        val focusByDate = focusSessions.groupBy { it.dateKey }
        val leftInterventionsByDate = interventions
            .filter { it.userLeft }
            .groupBy { it.dateKey }
        val completedBlocksByDate = scheduleBlockLogs
            .filter { it.status == ScheduleBlockStatus.COMPLETED }
            .distinctBy { it.scheduleId to it.dateKey }
            .groupBy { it.dateKey }

        val allDates = (focusByDate.keys + leftInterventionsByDate.keys + completedBlocksByDate.keys)
            .toSortedSet()

        var totalXp = 0
        var totalCoins = 0
        var todayXp = 0

        for (dateKey in allDates) {
            val dayFocus = focusByDate[dateKey].orEmpty()
                .filter { it.completed && it.actualSeconds >= 300 }
            val linkedScheduleIds = dayFocus.mapNotNull { it.scheduleId }.toSet()
            val dayBlocks = completedBlocksByDate[dateKey].orEmpty()
            val dayExits = leftInterventionsByDate[dateKey].orEmpty()
                .take(MAX_DAILY_INTERVENTION_REWARDS)

            val focusXp = dayFocus.sumOf { ((it.actualSeconds / 60).coerceAtMost(120)) }
            val blockXp = dayBlocks.sumOf { block ->
                val isLinkedToFocus = block.completedFocusSessionId != null || block.scheduleId in linkedScheduleIds
                if (isLinkedToFocus) 10 else 20
            }
            val exitXp = dayExits.size * 5

            val focusCoins = dayFocus.sumOf { if (it.actualSeconds >= 900) 10 else 5 }
            val blockCoins = dayBlocks.sumOf { block ->
                val isLinkedToFocus = block.completedFocusSessionId != null || block.scheduleId in linkedScheduleIds
                if (isLinkedToFocus) 0 else 5
            }
            val exitCoins = dayExits.size * 2

            val dayChallenges = buildChallengesForDay(
                dayFocus = dayFocus,
                dayExits = leftInterventionsByDate[dateKey].orEmpty()
            )
            val challengeBonusXp = dayChallenges.filter { it.completed }.sumOf { it.rewardXp }
            val challengeBonusCoins = dayChallenges.filter { it.completed }.sumOf { it.rewardCoins }

            val cappedDayXp = (focusXp + blockXp + exitXp + challengeBonusXp).coerceAtMost(DAILY_XP_CAP)
            totalXp += cappedDayXp
            totalCoins += focusCoins + blockCoins + exitCoins + challengeBonusCoins
            if (dateKey == todayKey) {
                todayXp = cappedDayXp
            }
        }

        val activeFocusDays = computeActiveFocusDays(focusSessions, scheduleBlockLogs)
        val dailyStreak = computeDailyStreak(activeFocusDays, today)
        val weeklyConsistency = computeWeeklyConsistencyStreak(activeFocusDays, today)

        val todayFocusValid = focusByDate[todayKey].orEmpty()
            .filter { it.completed && it.actualSeconds >= 300 }
        val todayChallenges = buildChallengesForDay(
            dayFocus = todayFocusValid,
            dayExits = leftInterventionsByDate[todayKey].orEmpty()
        )

        val badges = buildBadges(
            focusSessions = focusSessions,
            interventions = interventions,
            scheduleBlockLogs = scheduleBlockLogs,
            dailyStreak = dailyStreak
        )

        return GamificationSnapshot(
            totalXp = totalXp,
            todayXp = todayXp,
            dailyXpCapReached = todayXp >= DAILY_XP_CAP,
            totalCoins = totalCoins,
            level = levelForXp(totalXp),
            dailyStreakDays = dailyStreak,
            weeklyConsistencyWeeks = weeklyConsistency,
            challenges = todayChallenges,
            badges = badges
        )
    }

    private fun buildChallengesForDay(
        dayFocus: List<CompletedFocusSessionEntity>,
        dayExits: List<InterventionLogEntity>
    ): List<DailyChallenge> {
        val completedSessionsCount = dayFocus.size
        val focusedMinutes = dayFocus.sumOf { it.actualSeconds } / 60
        val mindfulExitsCount = dayExits.count { it.userLeft }

        return listOf(
            DailyChallenge(
                id = "two_sessions",
                title = "Complete 2 focus sessions (5m+)",
                progress = completedSessionsCount.coerceAtMost(2),
                target = 2,
                rewardXp = 40,
                rewardCoins = 10
            ),
            DailyChallenge(
                id = "focus_45m",
                title = "Log 45 minutes of intentional focus",
                progress = focusedMinutes.coerceAtMost(45),
                target = 45,
                rewardXp = 50,
                rewardCoins = 15
            ),
            DailyChallenge(
                id = "mindful_3",
                title = "Leave 3 distracting prompts mindfully",
                progress = mindfulExitsCount.coerceAtMost(3),
                target = 3,
                rewardXp = 30,
                rewardCoins = 10
            )
        )
    }

    private fun computeActiveFocusDays(
        focusSessions: List<CompletedFocusSessionEntity>,
        scheduleBlockLogs: List<ScheduleBlockLogEntity>
    ): Set<LocalDate> {
        val focusDates = focusSessions
            .filter { it.completed && it.actualSeconds >= 300 }
            .mapNotNull { runCatching { LocalDate.parse(it.dateKey) }.getOrNull() }
        val blockDates = scheduleBlockLogs
            .filter { it.status == ScheduleBlockStatus.COMPLETED }
            .mapNotNull { runCatching { LocalDate.parse(it.dateKey) }.getOrNull() }
        return (focusDates + blockDates).toSet()
    }

    private fun computeDailyStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        if (activeDays.isEmpty()) return 0
        // Non-punitive: if today isn't completed yet, streak continues from yesterday
        var cursor = if (today in activeDays) today else today.minusDays(1)
        if (cursor !in activeDays) return 0
        var streak = 0
        while (cursor in activeDays) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun computeWeeklyConsistencyStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        if (activeDays.isEmpty()) return 0
        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val byWeek = activeDays.groupBy { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        val currentWeekCount = byWeek[currentWeekStart]?.size ?: 0
        // If current week hasn't reached 3 days yet, start counting completed consecutive weeks from last week
        var cursorWeek = if (currentWeekCount >= 3) currentWeekStart else currentWeekStart.minusWeeks(1)
        var weeks = 0
        while ((byWeek[cursorWeek]?.size ?: 0) >= 3) {
            weeks++
            cursorWeek = cursorWeek.minusWeeks(1)
        }
        return weeks
    }

    private fun buildBadges(
        focusSessions: List<CompletedFocusSessionEntity>,
        interventions: List<InterventionLogEntity>,
        scheduleBlockLogs: List<ScheduleBlockLogEntity>,
        dailyStreak: Int
    ): List<AchievementBadge> {
        val validFocus = focusSessions.filter { it.completed && it.actualSeconds >= 300 }
        val has60Min = validFocus.any { it.actualSeconds >= 3600 }
        val distinctSubjects = validFocus
            .map { it.subject.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
            .size
        val mindfulExits = interventions.count { it.userLeft }
        val completedBlocks = scheduleBlockLogs.count { it.status == ScheduleBlockStatus.COMPLETED }

        return listOf(
            AchievementBadge(
                id = "first_session",
                title = "First Anchor",
                description = "Complete your first 5m+ focus session",
                unlocked = validFocus.isNotEmpty()
            ),
            AchievementBadge(
                id = "deep_hour",
                title = "Deep Hour",
                description = "Complete a 60-minute focus session",
                unlocked = has60Min
            ),
            AchievementBadge(
                id = "streak_3",
                title = "3-Day Rhythm",
                description = "Maintain a 3-day focus streak",
                unlocked = dailyStreak >= 3
            ),
            AchievementBadge(
                id = "streak_7",
                title = "7-Day Momentum",
                description = "Maintain a 7-day focus streak",
                unlocked = dailyStreak >= 7
            ),
            AchievementBadge(
                id = "mindful_10",
                title = "Conscious Exit",
                description = "Choose to leave 10 distracting prompts",
                unlocked = mindfulExits >= 10
            ),
            AchievementBadge(
                id = "scheduler_5",
                title = "Time Architect",
                description = "Complete 5 scheduled time blocks",
                unlocked = completedBlocks >= 5
            ),
            AchievementBadge(
                id = "subject_explorer",
                title = "Multi-Discipline",
                description = "Log completed focus across 3+ subjects",
                unlocked = distinctSubjects >= 3
            )
        )
    }
}
