package com.anchor.focus.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AppRuleEntity::class,
        FocusSessionEntity::class,
        UsageLogEntity::class,
        InterventionLogEntity::class,
        CompletedFocusSessionEntity::class,
        ScheduleBlockLogEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class AnchorDatabase : RoomDatabase() {
    abstract fun anchorDao(): AnchorDao

    companion object {
        @Volatile
        private var INSTANCE: AnchorDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE usage_logs ADD COLUMN nightForegroundMillis INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `intervention_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `interventionType` TEXT NOT NULL,
                        `userLeft` INTEGER NOT NULL,
                        `estimatedSavedSeconds` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_intervention_logs_dateKey` ON `intervention_logs` (`dateKey`)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `completed_focus_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `startMillis` INTEGER NOT NULL,
                        `endMillis` INTEGER NOT NULL,
                        `plannedMinutes` INTEGER NOT NULL,
                        `actualSeconds` INTEGER NOT NULL,
                        `modeName` TEXT NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `reflection` TEXT NOT NULL,
                        `estimatedReclaimedSeconds` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_completed_focus_sessions_dateKey` ON `completed_focus_sessions` (`dateKey`)"
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Deduplicate any historical usage_logs rows for the same (dateKey, packageName) before adding unique index
                db.execSQL(
                    """
                    DELETE FROM `usage_logs`
                    WHERE `id` NOT IN (
                        SELECT MAX(`id`) FROM `usage_logs` GROUP BY `dateKey`, `packageName`
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_usage_logs_dateKey_packageName` ON `usage_logs` (`dateKey`, `packageName`)"
                )

                // Rebuild intervention_logs so estimatedSavedSeconds is nullable INTEGER and indexes cover timestamp & packageName
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `intervention_logs_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `interventionType` TEXT NOT NULL,
                        `userLeft` INTEGER NOT NULL,
                        `estimatedSavedSeconds` INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `intervention_logs_new` (
                        `id`, `dateKey`, `timestampMillis`, `packageName`, `appName`, `interventionType`, `userLeft`, `estimatedSavedSeconds`
                    )
                    SELECT
                        `id`,
                        `dateKey`,
                        `timestampMillis`,
                        `packageName`,
                        `appName`,
                        CASE
                            WHEN `interventionType` IN ('BE_PRESENT', 'NO_SCROLL') THEN `interventionType`
                            ELSE 'BE_PRESENT'
                        END,
                        `userLeft`,
                        CASE
                            WHEN `userLeft` = 1 AND `estimatedSavedSeconds` > 0 THEN `estimatedSavedSeconds`
                            ELSE NULL
                        END
                    FROM `intervention_logs`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `intervention_logs`")
                db.execSQL("ALTER TABLE `intervention_logs_new` RENAME TO `intervention_logs`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_intervention_logs_dateKey` ON `intervention_logs` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_intervention_logs_timestampMillis` ON `intervention_logs` (`timestampMillis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_intervention_logs_packageName` ON `intervention_logs` (`packageName`)"
                )
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `completed_focus_sessions` ADD COLUMN `timerStyle` TEXT NOT NULL DEFAULT 'COUNTDOWN'"
                )
                db.execSQL(
                    "ALTER TABLE `completed_focus_sessions` ADD COLUMN `subject` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `completed_focus_sessions` ADD COLUMN `taskName` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `completed_focus_sessions` ADD COLUMN `interruptionCount` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `focus_sessions` ADD COLUMN `blockType` TEXT NOT NULL DEFAULT 'STUDY'"
                )
                db.execSQL(
                    "ALTER TABLE `focus_sessions` ADD COLUMN `restrictedPackagesCsv` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `focus_sessions` ADD COLUMN `skippedDateKey` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `schedule_block_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `scheduleId` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `scheduleName` TEXT NOT NULL,
                        `blockType` TEXT NOT NULL,
                        `plannedStartMinuteOfDay` INTEGER NOT NULL,
                        `plannedEndMinuteOfDay` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_schedule_block_logs_scheduleId_dateKey` ON `schedule_block_logs` (`scheduleId`, `dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_schedule_block_logs_dateKey` ON `schedule_block_logs` (`dateKey`)"
                )
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `completed_focus_sessions` ADD COLUMN `scheduleId` INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE `completed_focus_sessions` ADD COLUMN `scheduleName` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `schedule_block_logs` ADD COLUMN `completedFocusSessionId` INTEGER"
                )
            }
        }

        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7
        )

        fun getInstance(context: Context): AnchorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AnchorDatabase::class.java,
                    "anchor_focus.db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
