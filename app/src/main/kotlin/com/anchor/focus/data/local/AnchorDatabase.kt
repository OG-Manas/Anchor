package com.anchor.focus.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AppRuleEntity::class,
        FocusSessionEntity::class,
        UsageLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AnchorDatabase : RoomDatabase() {
    abstract fun anchorDao(): AnchorDao

    companion object {
        @Volatile
        private var INSTANCE: AnchorDatabase? = null

        fun getInstance(context: Context): AnchorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AnchorDatabase::class.java,
                    "anchor_focus.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
