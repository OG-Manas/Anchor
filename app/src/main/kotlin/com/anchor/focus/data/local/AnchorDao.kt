package com.anchor.focus.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsageLog(log: UsageLogEntity)

    @Query("DELETE FROM usage_logs")
    suspend fun clearAllUsageLogs()

    // --- Intervention Logs (BePresent & NoScroll events only) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntervention(log: InterventionLogEntity): Long

    @Query("SELECT * FROM intervention_logs WHERE dateKey = :dateKey ORDER BY timestampMillis DESC")
    fun observeInterventionsForDate(dateKey: String): Flow<List<InterventionLogEntity>>

    @Query("SELECT * FROM intervention_logs WHERE dateKey BETWEEN :startDateKey AND :endDateKey ORDER BY timestampMillis DESC")
    fun observeInterventionsBetween(startDateKey: String, endDateKey: String): Flow<List<InterventionLogEntity>>

    @Query("SELECT * FROM intervention_logs ORDER BY timestampMillis DESC")
    fun observeAllInterventions(): Flow<List<InterventionLogEntity>>

    @Query("DELETE FROM intervention_logs")
    suspend fun clearAllInterventions()
}
