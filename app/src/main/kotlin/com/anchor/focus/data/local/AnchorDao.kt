package com.anchor.focus.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DailyInterventionSummary(
    val dateKey: String,
    val totalCount: Int,
    val leftCount: Int,
    val bePresentCount: Int,
    val noScrollCount: Int,
    val estimatedSavedSeconds: Int?
)

@Dao
interface AnchorDao {

    // --- App Rules ---
    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAllRules(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRule(packageName: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppRuleEntity)

    @Query("DELETE FROM app_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)

    @Query("DELETE FROM app_rules")
    suspend fun clearAllRules()

    // --- Focus Schedules ---
    @Query("SELECT * FROM focus_sessions ORDER BY startHour ASC, startMinute ASC")
    fun observeFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocusSession(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteFocusSession(id: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAllFocusSchedules()

    // --- Schedule Block Completion & Missed-Block Logs ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScheduleBlockLog(log: ScheduleBlockLogEntity): Long

    @Query("SELECT * FROM schedule_block_logs WHERE scheduleId = :scheduleId AND dateKey = :dateKey LIMIT 1")
    suspend fun getScheduleBlockLog(scheduleId: Long, dateKey: String): ScheduleBlockLogEntity?

    @Query("SELECT * FROM schedule_block_logs WHERE dateKey BETWEEN :startDateKey AND :endDateKey ORDER BY dateKey DESC, plannedStartMinuteOfDay DESC")
    fun observeScheduleBlockLogsBetween(startDateKey: String, endDateKey: String): Flow<List<ScheduleBlockLogEntity>>

    @Query("SELECT * FROM schedule_block_logs ORDER BY dateKey DESC, plannedStartMinuteOfDay DESC")
    fun observeAllScheduleBlockLogs(): Flow<List<ScheduleBlockLogEntity>>

    @Query("DELETE FROM schedule_block_logs")
    suspend fun clearAllScheduleBlockLogs()

    // --- Completed Focus Sessions ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletedFocusSession(session: CompletedFocusSessionEntity): Long

    @Query("SELECT * FROM completed_focus_sessions ORDER BY endMillis DESC")
    fun observeAllCompletedFocusSessions(): Flow<List<CompletedFocusSessionEntity>>

    @Query("SELECT * FROM completed_focus_sessions WHERE dateKey = :dateKey ORDER BY endMillis DESC")
    fun observeCompletedFocusForDate(dateKey: String): Flow<List<CompletedFocusSessionEntity>>

    @Query("DELETE FROM completed_focus_sessions")
    suspend fun clearAllFocusHistory()

    // --- Usage Logs (Actual usage & open counts only) ---
    @Query("SELECT * FROM usage_logs WHERE dateKey = :dateKey ORDER BY foregroundMillis DESC")
    fun observeUsageForDate(dateKey: String): Flow<List<UsageLogEntity>>

    @Query("SELECT * FROM usage_logs WHERE dateKey BETWEEN :startDateKey AND :endDateKey ORDER BY dateKey ASC, foregroundMillis DESC")
    fun observeUsageBetween(startDateKey: String, endDateKey: String): Flow<List<UsageLogEntity>>

    @Query("SELECT * FROM usage_logs ORDER BY dateKey DESC")
    fun observeAllUsageLogs(): Flow<List<UsageLogEntity>>

    @Query("SELECT * FROM usage_logs WHERE dateKey = :dateKey AND packageName = :packageName LIMIT 1")
    suspend fun getUsageLog(dateKey: String, packageName: String): UsageLogEntity?

    @Query("SELECT * FROM usage_logs WHERE dateKey = :dateKey ORDER BY foregroundMillis DESC")
    suspend fun getUsageLogsForDate(dateKey: String): List<UsageLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsageLog(log: UsageLogEntity)

    @Query("DELETE FROM usage_logs WHERE dateKey < :cutoffDateKey")
    suspend fun deleteUsageLogsOlderThan(cutoffDateKey: String): Int

    @Query("DELETE FROM usage_logs")
    suspend fun clearAllUsageLogs()

    // --- Intervention Logs (BePresent & NoScroll events only) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntervention(log: InterventionLogEntity): Long

    @Query("SELECT * FROM intervention_logs WHERE dateKey = :dateKey ORDER BY timestampMillis DESC")
    fun observeInterventionsForDate(dateKey: String): Flow<List<InterventionLogEntity>>

    @Query("SELECT * FROM intervention_logs WHERE dateKey = :dateKey ORDER BY timestampMillis DESC")
    suspend fun getInterventionsForDate(dateKey: String): List<InterventionLogEntity>

    @Query("SELECT * FROM intervention_logs WHERE dateKey BETWEEN :startDateKey AND :endDateKey ORDER BY timestampMillis DESC")
    fun observeInterventionsBetween(startDateKey: String, endDateKey: String): Flow<List<InterventionLogEntity>>

    @Query("SELECT * FROM intervention_logs WHERE timestampMillis BETWEEN :startMillis AND :endMillis ORDER BY timestampMillis DESC")
    fun observeInterventionsBetweenTimestamps(startMillis: Long, endMillis: Long): Flow<List<InterventionLogEntity>>

    @Query("SELECT * FROM intervention_logs WHERE timestampMillis BETWEEN :startMillis AND :endMillis ORDER BY timestampMillis DESC")
    suspend fun getInterventionsBetweenTimestamps(startMillis: Long, endMillis: Long): List<InterventionLogEntity>

    @Query("SELECT SUM(estimatedSavedSeconds) FROM intervention_logs WHERE dateKey = :dateKey")
    fun observeDailyEstimatedReclaimedSeconds(dateKey: String): Flow<Int?>

    @Query("SELECT SUM(estimatedSavedSeconds) FROM intervention_logs WHERE dateKey = :dateKey")
    suspend fun getDailyEstimatedReclaimedSeconds(dateKey: String): Int?

    @Query("SELECT COUNT(*) FROM intervention_logs WHERE dateKey = :dateKey")
    fun observeDailyInterventionCount(dateKey: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM intervention_logs WHERE dateKey = :dateKey")
    suspend fun getDailyInterventionCount(dateKey: String): Int

    @Query(
        """
        SELECT
            dateKey AS dateKey,
            COUNT(*) AS totalCount,
            COALESCE(SUM(CASE WHEN userLeft = 1 THEN 1 ELSE 0 END), 0) AS leftCount,
            COALESCE(SUM(CASE WHEN interventionType = 'BE_PRESENT' THEN 1 ELSE 0 END), 0) AS bePresentCount,
            COALESCE(SUM(CASE WHEN interventionType = 'NO_SCROLL' THEN 1 ELSE 0 END), 0) AS noScrollCount,
            SUM(estimatedSavedSeconds) AS estimatedSavedSeconds
        FROM intervention_logs
        WHERE dateKey BETWEEN :startDateKey AND :endDateKey
        GROUP BY dateKey
        ORDER BY dateKey ASC
        """
    )
    fun observeDailyInterventionSummaries(
        startDateKey: String,
        endDateKey: String
    ): Flow<List<DailyInterventionSummary>>

    @Query(
        """
        SELECT
            dateKey AS dateKey,
            COUNT(*) AS totalCount,
            COALESCE(SUM(CASE WHEN userLeft = 1 THEN 1 ELSE 0 END), 0) AS leftCount,
            COALESCE(SUM(CASE WHEN interventionType = 'BE_PRESENT' THEN 1 ELSE 0 END), 0) AS bePresentCount,
            COALESCE(SUM(CASE WHEN interventionType = 'NO_SCROLL' THEN 1 ELSE 0 END), 0) AS noScrollCount,
            SUM(estimatedSavedSeconds) AS estimatedSavedSeconds
        FROM intervention_logs
        WHERE dateKey BETWEEN :startDateKey AND :endDateKey
        GROUP BY dateKey
        ORDER BY dateKey ASC
        """
    )
    suspend fun getDailyInterventionSummaries(
        startDateKey: String,
        endDateKey: String
    ): List<DailyInterventionSummary>

    @Query("SELECT * FROM intervention_logs ORDER BY timestampMillis DESC")
    fun observeAllInterventions(): Flow<List<InterventionLogEntity>>

    @Query("DELETE FROM intervention_logs WHERE timestampMillis < :cutoffTimestampMillis")
    suspend fun deleteInterventionsOlderThan(cutoffTimestampMillis: Long): Int

    @Query("DELETE FROM completed_focus_sessions WHERE endMillis < :cutoffTimestampMillis")
    suspend fun deleteCompletedFocusOlderThan(cutoffTimestampMillis: Long): Int

    @Query("DELETE FROM intervention_logs")
    suspend fun clearAllInterventions()
}
