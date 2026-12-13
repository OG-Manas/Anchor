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

    // --- Focus Sessions ---
    @Query("SELECT * FROM focus_sessions ORDER BY startHour ASC, startMinute ASC")
    fun observeFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocusSession(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteFocusSession(id: Long)

    // --- Usage Logs ---
    @Query("SELECT * FROM usage_logs WHERE dateKey = :dateKey ORDER BY foregroundMillis DESC")
    fun observeUsageForDate(dateKey: String): Flow<List<UsageLogEntity>>

    @Query("SELECT SUM(blockedCount) FROM usage_logs WHERE dateKey = :dateKey")
    fun observeBlockedCountForDate(dateKey: String): Flow<Int?>

    @Query("SELECT * FROM usage_logs WHERE dateKey = :dateKey AND packageName = :packageName LIMIT 1")
    suspend fun getUsageLog(dateKey: String, packageName: String): UsageLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsageLog(log: UsageLogEntity)
}
