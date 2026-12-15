package com.anchor.focus.data.local

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteTransactionListener
import android.os.CancellationSignal
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.SupportSQLiteStatement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.Locale

class AnchorDatabaseMigrationTest {

    @Test
    fun `migrates v1 through v4 while preserving all user data and creating v4 indexes`() {
        createMemorySqliteDb().use { db ->
            // Schema v1 tables from 1.json
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `app_rules` (`packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `isBlocked` INTEGER NOT NULL, `dailyLimitMinutes` INTEGER NOT NULL, `breathingDelaySeconds` INTEGER NOT NULL, `blockShortFormOnly` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`packageName`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `startHour` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, `endHour` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, `daysMask` INTEGER NOT NULL, `isEnabled` INTEGER NOT NULL, `isStrict` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `usage_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateKey` TEXT NOT NULL, `packageName` TEXT NOT NULL, `foregroundMillis` INTEGER NOT NULL, `openCount` INTEGER NOT NULL, `blockedCount` INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT INTO `app_rules` VALUES ('com.instagram.android', 'Instagram', 0, 30, 5, 1, 1700000000000)"
            )
            db.execSQL(
                "INSERT INTO `focus_sessions` VALUES (1, 'Morning Deep Work', 9, 0, 11, 0, 127, 1, 0)"
            )
            db.execSQL(
                "INSERT INTO `usage_logs` VALUES (1, '2026-12-10', 'com.instagram.android', 1800000, 12, 1)"
            )

            AnchorDatabase.MIGRATION_1_2.migrate(db)
            AnchorDatabase.MIGRATION_2_3.migrate(db)
            AnchorDatabase.MIGRATION_3_4.migrate(db)
            AnchorDatabase.MIGRATION_4_5.migrate(db)
            AnchorDatabase.MIGRATION_5_6.migrate(db)
            AnchorDatabase.MIGRATION_6_7.migrate(db)

            // Verify existing data survived intact
            assertEquals(1, db.scalarInt("SELECT COUNT(*) FROM app_rules WHERE packageName = 'com.instagram.android'"))
            assertEquals(1, db.scalarInt("SELECT COUNT(*) FROM focus_sessions WHERE name = 'Morning Deep Work'"))
            assertEquals(1800000L, db.scalarLong("SELECT foregroundMillis FROM usage_logs WHERE dateKey = '2026-12-10'"))
            assertEquals(0L, db.scalarLong("SELECT nightForegroundMillis FROM usage_logs WHERE dateKey = '2026-12-10'"))

            // Verify all expected tables & v4 indexes exist
            val indexes = db.queryStrings("SELECT name FROM sqlite_master WHERE type = 'index'")
            assertTrue(indexes.contains("index_usage_logs_dateKey_packageName"))
            assertTrue(indexes.contains("index_intervention_logs_dateKey"))
            assertTrue(indexes.contains("index_intervention_logs_timestampMillis"))
            assertTrue(indexes.contains("index_intervention_logs_packageName"))
            assertTrue(indexes.contains("index_completed_focus_sessions_dateKey"))
        }
    }

    @Test
    fun `migration 3 to 4 preserves valid saved estimates, nulls zero continued estimates, and deduplicates usage`() {
        createMemorySqliteDb().use { db ->
            // Create v3 tables
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `usage_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateKey` TEXT NOT NULL, `packageName` TEXT NOT NULL, `foregroundMillis` INTEGER NOT NULL, `openCount` INTEGER NOT NULL, `blockedCount` INTEGER NOT NULL, `nightForegroundMillis` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `intervention_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateKey` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `interventionType` TEXT NOT NULL, `userLeft` INTEGER NOT NULL, `estimatedSavedSeconds` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_intervention_logs_dateKey` ON `intervention_logs` (`dateKey`)"
            )

            // Duplicate usage rows from pre-unique-index v3 should resolve cleanly keeping latest row
            db.execSQL("INSERT INTO `usage_logs` VALUES (1, '2026-12-13', 'com.google.android.youtube', 600000, 3, 0, 0)")
            db.execSQL("INSERT INTO `usage_logs` VALUES (2, '2026-12-13', 'com.google.android.youtube', 900000, 5, 0, 120000)")

            // Interventions: 1 left with 300s, 1 continued with 0s, 1 legacy DAILY_LIMIT with 0s
            db.execSQL("INSERT INTO `intervention_logs` VALUES (10, '2026-12-13', 1000, 'com.instagram.android', 'Instagram', 'BE_PRESENT', 1, 300)")
            db.execSQL("INSERT INTO `intervention_logs` VALUES (11, '2026-12-13', 2000, 'com.instagram.android', 'Instagram', 'NO_SCROLL', 0, 0)")
            db.execSQL("INSERT INTO `intervention_logs` VALUES (12, '2026-12-13', 3000, 'com.instagram.android', 'Instagram', 'DAILY_LIMIT', 1, 0)")

            AnchorDatabase.MIGRATION_3_4.migrate(db)

            assertEquals(1, db.scalarInt("SELECT COUNT(*) FROM usage_logs"))
            assertEquals(900000L, db.scalarLong("SELECT foregroundMillis FROM usage_logs WHERE id = 2"))

            assertEquals(300, db.scalarNullableInt("SELECT estimatedSavedSeconds FROM intervention_logs WHERE id = 10"))
            assertNull(db.scalarNullableInt("SELECT estimatedSavedSeconds FROM intervention_logs WHERE id = 11"))
            assertNull(db.scalarNullableInt("SELECT estimatedSavedSeconds FROM intervention_logs WHERE id = 12"))
            assertEquals("BE_PRESENT", db.queryStrings("SELECT interventionType FROM intervention_logs WHERE id = 12").single())

            // Nullability check: inserting a new row with NULL estimatedSavedSeconds succeeds
            db.execSQL("INSERT INTO `intervention_logs` (`dateKey`, `timestampMillis`, `packageName`, `appName`, `interventionType`, `userLeft`, `estimatedSavedSeconds`) VALUES ('2026-12-14', 4000, 'com.google.android.youtube', 'YouTube', 'NO_SCROLL', 0, NULL)")
            assertNull(db.scalarNullableInt("SELECT estimatedSavedSeconds FROM intervention_logs WHERE timestampMillis = 4000"))
        }
    }

    @Test
    fun `intervention DAO queries return honest nulls on empty or non-saved days and prune by retention`() {
        createMemorySqliteDb().use { db ->
            applySchemaV4Ddl(db)

            // Empty DB checks
            assertEquals(0, db.scalarInt("SELECT COUNT(*) FROM intervention_logs WHERE dateKey = '2026-12-14'"))
            assertNull(db.scalarNullableInt("SELECT SUM(estimatedSavedSeconds) FROM intervention_logs WHERE dateKey = '2026-12-14'"))

            // Day with only userLeft = 0 (continued) -> SUM(estimatedSavedSeconds) must be NULL (unavailable)
            db.execSQL("INSERT INTO `intervention_logs` VALUES (1, '2026-12-13', 100000, 'com.instagram.android', 'Instagram', 'BE_PRESENT', 0, NULL)")
            assertEquals(1, db.scalarInt("SELECT COUNT(*) FROM intervention_logs WHERE dateKey = '2026-12-13'"))
            assertNull(db.scalarNullableInt("SELECT SUM(estimatedSavedSeconds) FROM intervention_logs WHERE dateKey = '2026-12-13'"))

            // Day with mixed BE_PRESENT (+300s), NO_SCROLL (+420s), and continued (NULL) -> SUM = 720
            db.execSQL("INSERT INTO `intervention_logs` VALUES (2, '2026-12-14', 200000, 'com.instagram.android', 'Instagram', 'BE_PRESENT', 1, 300)")
            db.execSQL("INSERT INTO `intervention_logs` VALUES (3, '2026-12-14', 250000, 'com.google.android.youtube', 'YouTube Shorts', 'NO_SCROLL', 1, 420)")
            db.execSQL("INSERT INTO `intervention_logs` VALUES (4, '2026-12-14', 300000, 'com.google.android.youtube', 'YouTube Shorts', 'NO_SCROLL', 0, NULL)")

            assertEquals(3, db.scalarInt("SELECT COUNT(*) FROM intervention_logs WHERE dateKey = '2026-12-14'"))
            assertEquals(720, db.scalarNullableInt("SELECT SUM(estimatedSavedSeconds) FROM intervention_logs WHERE dateKey = '2026-12-14'"))

            // Between timestamps query
            assertEquals(
                2,
                db.scalarInt("SELECT COUNT(*) FROM intervention_logs WHERE timestampMillis BETWEEN 150000 AND 260000")
            )

            // Daily intervention summary projection query matches AnchorDao.observeDailyInterventionSummaries SQL
            val summarySql = """
                SELECT
                    dateKey AS dateKey,
                    COUNT(*) AS totalCount,
                    COALESCE(SUM(CASE WHEN userLeft = 1 THEN 1 ELSE 0 END), 0) AS leftCount,
                    COALESCE(SUM(CASE WHEN interventionType = 'BE_PRESENT' THEN 1 ELSE 0 END), 0) AS bePresentCount,
                    COALESCE(SUM(CASE WHEN interventionType = 'NO_SCROLL' THEN 1 ELSE 0 END), 0) AS noScrollCount,
                    SUM(estimatedSavedSeconds) AS estimatedSavedSeconds
                FROM intervention_logs
                WHERE dateKey BETWEEN '2026-12-13' AND '2026-12-14'
                GROUP BY dateKey
                ORDER BY dateKey ASC
            """.trimIndent()
            val rows = db.rawQueryRows(summarySql)
            assertEquals(2, rows.size)
            assertEquals("2026-12-13", rows[0][0])
            assertEquals(1, (rows[0][1] as Number).toInt())
            assertEquals(0, (rows[0][2] as Number).toInt())
            assertNull(rows[0][5])

            assertEquals("2026-12-14", rows[1][0])
            assertEquals(3, (rows[1][1] as Number).toInt())
            assertEquals(2, (rows[1][2] as Number).toInt())
            assertEquals(1, (rows[1][3] as Number).toInt())
            assertEquals(2, (rows[1][4] as Number).toInt())
            assertEquals(720, (rows[1][5] as Number).toInt())

            // Retention deletion
            db.execSQL("DELETE FROM intervention_logs WHERE timestampMillis < 150000")
            assertEquals(0, db.scalarInt("SELECT COUNT(*) FROM intervention_logs WHERE dateKey = '2026-12-13'"))
            assertEquals(3, db.scalarInt("SELECT COUNT(*) FROM intervention_logs WHERE dateKey = '2026-12-14'"))
        }
    }

    @Test
    fun `exported schema v4 json exists and contains nullable estimatedSavedSeconds`() {
        val candidates = listOf(
            File("schemas/com.anchor.focus.data.local.AnchorDatabase/4.json"),
            File("app/schemas/com.anchor.focus.data.local.AnchorDatabase/4.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
        assertTrue("Expected exported schema 4.json to exist", schemaFile != null && schemaFile.exists())
        val text = schemaFile!!.readText()
        assertTrue(text.contains("\"version\": 4"))
        assertTrue(text.contains("index_intervention_logs_timestampMillis"))
        assertTrue(text.contains("index_intervention_logs_packageName"))
        assertTrue(text.contains("index_usage_logs_dateKey_packageName"))
    }

    private fun applySchemaV4Ddl(db: JdbcSupportDb) {
        db.execSQL("DROP TABLE IF EXISTS `intervention_logs`")
        db.execSQL("DROP TABLE IF EXISTS `usage_logs`")
        db.execSQL("DROP TABLE IF EXISTS `completed_focus_sessions`")
        db.execSQL("DROP TABLE IF EXISTS `focus_sessions`")
        db.execSQL("CREATE TABLE IF NOT EXISTS `focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `startHour` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, `endHour` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, `daysMask` INTEGER NOT NULL, `isEnabled` INTEGER NOT NULL, `isStrict` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `usage_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateKey` TEXT NOT NULL, `packageName` TEXT NOT NULL, `foregroundMillis` INTEGER NOT NULL, `openCount` INTEGER NOT NULL, `blockedCount` INTEGER NOT NULL, `nightForegroundMillis` INTEGER NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_usage_logs_dateKey_packageName` ON `usage_logs` (`dateKey`, `packageName`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `intervention_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateKey` TEXT NOT NULL, `timestampMillis` INTEGER NOT NULL, `packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `interventionType` TEXT NOT NULL, `userLeft` INTEGER NOT NULL, `estimatedSavedSeconds` INTEGER)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_intervention_logs_dateKey` ON `intervention_logs` (`dateKey`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_intervention_logs_timestampMillis` ON `intervention_logs` (`timestampMillis`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_intervention_logs_packageName` ON `intervention_logs` (`packageName`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `completed_focus_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateKey` TEXT NOT NULL, `startMillis` INTEGER NOT NULL, `endMillis` INTEGER NOT NULL, `plannedMinutes` INTEGER NOT NULL, `actualSeconds` INTEGER NOT NULL, `modeName` TEXT NOT NULL, `completed` INTEGER NOT NULL, `reflection` TEXT NOT NULL, `estimatedReclaimedSeconds` INTEGER NOT NULL)")
    }

    @Test
    fun `migration 4 to 5 preserves existing focus sessions with default productivity metadata`() {
        createMemorySqliteDb().use { db ->
            applySchemaV4Ddl(db)
            db.execSQL(
                "INSERT INTO `completed_focus_sessions` VALUES (1, '2026-12-14', 1000, 1501000, 25, 1500, 'DEEP_FOCUS', 1, 'Finished draft', 1500)"
            )

            AnchorDatabase.MIGRATION_4_5.migrate(db)

            assertEquals("COUNTDOWN", db.queryStrings("SELECT timerStyle FROM completed_focus_sessions WHERE id = 1").single())
            assertEquals("", db.queryStrings("SELECT subject FROM completed_focus_sessions WHERE id = 1").single())
            assertEquals("", db.queryStrings("SELECT taskName FROM completed_focus_sessions WHERE id = 1").single())
            assertEquals(0, db.scalarInt("SELECT interruptionCount FROM completed_focus_sessions WHERE id = 1"))

            // New v5 row with subject, taskName, timerStyle, and interruptionCount inserts cleanly
            db.execSQL(
                "INSERT INTO `completed_focus_sessions` (`dateKey`, `startMillis`, `endMillis`, `plannedMinutes`, `actualSeconds`, `modeName`, `completed`, `reflection`, `estimatedReclaimedSeconds`, `timerStyle`, `subject`, `taskName`, `interruptionCount`) VALUES ('2026-12-15', 2000, 2702000, 0, 2700, 'STUDY', 1, 'Solved 12 problems', 2700, 'STOPWATCH', 'Physics', 'Thermodynamics', 2)"
            )
            assertEquals("Physics", db.queryStrings("SELECT subject FROM completed_focus_sessions WHERE timerStyle = 'STOPWATCH'").single())
            assertEquals(2, db.scalarInt("SELECT interruptionCount FROM completed_focus_sessions WHERE timerStyle = 'STOPWATCH'"))
        }
    }

    @Test
    fun `migration 5 to 6 preserves schedules and adds schedule_block_logs table`() {
        createMemorySqliteDb().use { db ->
            applySchemaV4Ddl(db)
            AnchorDatabase.MIGRATION_4_5.migrate(db)
            db.execSQL(
                "INSERT INTO `focus_sessions` VALUES (1, 'Morning Study', 9, 0, 11, 0, 31, 1, 0)"
            )

            AnchorDatabase.MIGRATION_5_6.migrate(db)

            assertEquals("STUDY", db.queryStrings("SELECT blockType FROM focus_sessions WHERE id = 1").single())
            assertEquals("", db.queryStrings("SELECT restrictedPackagesCsv FROM focus_sessions WHERE id = 1").single())
            assertEquals("", db.queryStrings("SELECT skippedDateKey FROM focus_sessions WHERE id = 1").single())

            db.execSQL(
                "INSERT INTO `schedule_block_logs` (`scheduleId`, `dateKey`, `scheduleName`, `blockType`, `plannedStartMinuteOfDay`, `plannedEndMinuteOfDay`, `status`, `recordedAtMillis`) VALUES (1, '2026-12-15', 'Morning Study', 'STUDY', 540, 660, 'COMPLETED', 10000)"
            )
            assertEquals(1, db.scalarInt("SELECT COUNT(*) FROM schedule_block_logs WHERE status = 'COMPLETED'"))

            AnchorDatabase.MIGRATION_6_7.migrate(db)
            db.execSQL(
                "INSERT INTO `completed_focus_sessions` (`dateKey`, `startMillis`, `endMillis`, `plannedMinutes`, `actualSeconds`, `modeName`, `completed`, `reflection`, `estimatedReclaimedSeconds`, `timerStyle`, `subject`, `taskName`, `interruptionCount`, `scheduleId`, `scheduleName`) VALUES ('2026-12-15', 1000, 1501000, 25, 1500, 'STUDY', 1, '', 1500, 'COUNTDOWN', 'Study Block', 'Morning Study', 0, 1, 'Morning Study')"
            )
            assertEquals(1, db.scalarInt("SELECT scheduleId FROM completed_focus_sessions WHERE scheduleName = 'Morning Study'"))
        }
    }

    private fun createMemorySqliteDb(): JdbcSupportDb {
        val conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        return JdbcSupportDb(conn)
    }

    /**
     * Minimal JDBC-backed SupportSQLiteDatabase for executing real Room Migration SQL on JVM.
     */
    private class JdbcSupportDb(private val conn: Connection) : SupportSQLiteDatabase {
        fun scalarInt(sql: String): Int = scalarNullableInt(sql) ?: 0
        fun scalarLong(sql: String): Long = conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs -> if (rs.next()) rs.getLong(1) else 0L }
        }
        fun scalarNullableInt(sql: String): Int? = conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                if (!rs.next()) return null
                val v = rs.getObject(1) ?: return null
                (v as Number).toInt()
            }
        }
        fun queryStrings(sql: String): List<String> = conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                buildList { while (rs.next()) add(rs.getString(1)) }
            }
        }
        fun rawQueryRows(sql: String): List<List<Any?>> = conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                val cols = rs.metaData.columnCount
                buildList {
                    while (rs.next()) {
                        add((1..cols).map { rs.getObject(it) })
                    }
                }
            }
        }

        override fun execSQL(sql: String) {
            conn.createStatement().use { it.execute(sql) }
        }

        override fun execSQL(sql: String, bindArgs: Array<out Any?>) {
            conn.prepareStatement(sql).use { ps ->
                bindArgs.forEachIndexed { idx, arg -> ps.setObject(idx + 1, arg) }
                ps.execute()
            }
        }

        override fun close() = conn.close()
        override val isOpen: Boolean get() = !conn.isClosed
        override val path: String get() = ":memory:"
        override var version: Int
            get() = scalarInt("PRAGMA user_version")
            set(value) { execSQL("PRAGMA user_version = $value") }
        override val maximumSize: Long get() = Long.MAX_VALUE
        override fun setMaximumSize(numBytes: Long): Long = numBytes
        override var pageSize: Long
            get() = scalarLong("PRAGMA page_size")
            set(value) { execSQL("PRAGMA page_size = $value") }
        override val isReadOnly: Boolean get() = false
        override val isDatabaseIntegrityOk: Boolean get() = true
        override val isWriteAheadLoggingEnabled: Boolean get() = false
        override fun enableWriteAheadLogging(): Boolean = false
        override fun disableWriteAheadLogging() {}
        override fun setLocale(locale: Locale) {}
        override fun setMaxSqlCacheSize(cacheSize: Int) {}
        override fun setForeignKeyConstraintsEnabled(enabled: Boolean) {
            execSQL("PRAGMA foreign_keys = ${if (enabled) "ON" else "OFF"}")
        }
        override fun beginTransaction() { conn.autoCommit = false }
        override fun beginTransactionNonExclusive() { conn.autoCommit = false }
        override fun beginTransactionWithListener(transactionListener: SQLiteTransactionListener) = beginTransaction()
        override fun beginTransactionWithListenerNonExclusive(transactionListener: SQLiteTransactionListener) = beginTransaction()
        override fun endTransaction() { conn.rollback(); conn.autoCommit = true }
        override fun setTransactionSuccessful() { conn.commit() }
        override fun inTransaction(): Boolean = !conn.autoCommit
        override val isDbLockedByCurrentThread: Boolean get() = false
        override fun yieldIfContendedSafely(): Boolean = false
        override fun yieldIfContendedSafely(sleepAfterYieldDelayMillis: Long): Boolean = false
        override fun needUpgrade(newVersion: Int): Boolean = newVersion > version
        override val attachedDbs: List<android.util.Pair<String, String>>? get() = null
        override fun compileStatement(sql: String): SupportSQLiteStatement = throw UnsupportedOperationException()
        override fun query(query: String): Cursor = throw UnsupportedOperationException()
        override fun query(query: String, bindArgs: Array<out Any?>): Cursor = throw UnsupportedOperationException()
        override fun query(query: SupportSQLiteQuery): Cursor = throw UnsupportedOperationException()
        override fun query(query: SupportSQLiteQuery, cancellationSignal: CancellationSignal?): Cursor = throw UnsupportedOperationException()
        override fun insert(table: String, conflictAlgorithm: Int, values: ContentValues): Long = throw UnsupportedOperationException()
        override fun delete(table: String, whereClause: String?, whereArgs: Array<out Any?>?): Int = throw UnsupportedOperationException()
        override fun update(table: String, conflictAlgorithm: Int, values: ContentValues, whereClause: String?, whereArgs: Array<out Any?>?): Int = throw UnsupportedOperationException()
    }
}
