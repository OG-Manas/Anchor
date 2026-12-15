package com.anchor.focus.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val isBlocked: Boolean = false,
    val dailyLimitMinutes: Int = 0, // 0 = no daily limit
    val breathingDelaySeconds: Int = 0, // 0 = no breathing friction
    val blockShortFormOnly: Boolean = false, // NoScroll mode
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysMask: Int = 0b1111111, // Mon..Sun bitmask
    val isEnabled: Boolean = true,
    val isStrict: Boolean = false,
    val blockType: String = "STUDY", // "STUDY", "DEEP_FOCUS", "BREAK", "BEDTIME"
    val restrictedPackagesCsv: String = "",
    val skippedDateKey: String = ""
)

object ScheduleBlockStatus {
    const val COMPLETED = "COMPLETED"
    const val MISSED = "MISSED"
    const val SKIPPED = "SKIPPED"
    const val IN_PROGRESS = "IN_PROGRESS"
}

@Entity(
    tableName = "schedule_block_logs",
    indices = [
        Index(value = ["scheduleId", "dateKey"], unique = true),
        Index(value = ["dateKey"])
    ]
)
data class ScheduleBlockLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val scheduleId: Long,
    val dateKey: String,
    val scheduleName: String,
    val blockType: String,
    val plannedStartMinuteOfDay: Int,
    val plannedEndMinuteOfDay: Int,
    val status: String, // ScheduleBlockStatus
    val recordedAtMillis: Long,
    val completedFocusSessionId: Long? = null
)

object InterventionTypes {
    const val BE_PRESENT = "BE_PRESENT"
    const val NO_SCROLL = "NO_SCROLL"
}

@Entity(
    tableName = "usage_logs",
    indices = [
        Index(value = ["dateKey", "packageName"], unique = true)
    ]
)
data class UsageLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dateKey: String, // YYYY-MM-DD
    val packageName: String,
    val foregroundMillis: Long = 0L,
    val openCount: Int = 0,
    val blockedCount: Int = 0,
    val nightForegroundMillis: Long = 0L
)

@Entity(
    tableName = "intervention_logs",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["timestampMillis"]),
        Index(value = ["packageName"])
    ]
)
data class InterventionLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dateKey: String, // YYYY-MM-DD
    val timestampMillis: Long,
    val packageName: String,
    val appName: String,
    val interventionType: String, // InterventionTypes.BE_PRESENT or InterventionTypes.NO_SCROLL
    val userLeft: Boolean,
    val estimatedSavedSeconds: Int? = null // null when user continued or estimate unavailable
)

@Entity(
    tableName = "completed_focus_sessions",
    indices = [Index(value = ["dateKey"])]
)
data class CompletedFocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dateKey: String, // YYYY-MM-DD
    val startMillis: Long,
    val endMillis: Long,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val modeName: String, // "DEEP_FOCUS", "STUDY", "REST", "CUSTOM"
    val completed: Boolean,
    val reflection: String = "",
    val estimatedReclaimedSeconds: Int = 0,
    val timerStyle: String = "COUNTDOWN", // "COUNTDOWN", "POMODORO", "STOPWATCH"
    val subject: String = "",
    val taskName: String = "",
    val interruptionCount: Int = 0,
    val scheduleId: Long? = null,
    val scheduleName: String = ""
)
