package com.anchor.focus.data.local

import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.GamificationEngine
import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates a self-contained local JSON export of user usage, intervention, and focus history.
 */
object PersonalDataExporter {

    fun buildExportJson(
        settings: AnchorSettings,
        rules: List<AppRuleEntity>,
        usageLogs: List<UsageLogEntity>,
        interventions: List<InterventionLogEntity>,
        focusSessions: List<CompletedFocusSessionEntity>,
        scheduleBlockLogs: List<ScheduleBlockLogEntity> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put(
            "preferences",
            JSONObject().apply {
                put("dailyReclaimGoalMinutes", settings.dailyReclaimGoalMinutes)
                put("dailyScreenTimeGoalMinutes", settings.dailyScreenTimeGoalMinutes)
                put("comparisonUnit", settings.comparisonUnit.name)
                put("shortFormDailyLimitMinutes", settings.shortFormDailyLimitMinutes)
                put("themeMode", settings.themeMode.name)
            }
        )

        root.put(
            "appRules",
            JSONArray().apply {
                rules.forEach { r ->
                    put(
                        JSONObject().apply {
                            put("packageName", r.packageName)
                            put("appName", r.appName)
                            put("isBlocked", r.isBlocked)
                            put("dailyLimitMinutes", r.dailyLimitMinutes)
                            put("breathingDelaySeconds", r.breathingDelaySeconds)
                        }
                    )
                }
            }
        )

        root.put(
            "usageLogs",
            JSONArray().apply {
                usageLogs.forEach { u ->
                    put(
                        JSONObject().apply {
                            put("dateKey", u.dateKey)
                            put("packageName", u.packageName)
                            put("foregroundMillis", u.foregroundMillis)
                            put("openCount", u.openCount)
                            put("nightForegroundMillis", u.nightForegroundMillis)
                        }
                    )
                }
            }
        )

        root.put(
            "interventionLogs",
            JSONArray().apply {
                interventions.forEach { i ->
                    put(
                        JSONObject().apply {
                            put("dateKey", i.dateKey)
                            put("timestampMillis", i.timestampMillis)
                            put("packageName", i.packageName)
                            put("appName", i.appName)
                            put("type", i.interventionType)
                            put("userLeft", i.userLeft)
                            put("estimatedSavedSeconds", i.estimatedSavedSeconds ?: JSONObject.NULL)
                        }
                    )
                }
            }
        )

        root.put(
            "focusHistory",
            JSONArray().apply {
                focusSessions.forEach { f ->
                    put(
                        JSONObject().apply {
                            put("dateKey", f.dateKey)
                            put("mode", f.modeName)
                            put("timerStyle", f.timerStyle)
                            put("subject", f.subject)
                            put("taskName", f.taskName)
                            put("plannedMinutes", f.plannedMinutes)
                            put("actualSeconds", f.actualSeconds)
                            put("interruptionCount", f.interruptionCount)
                            put("completed", f.completed)
                            put("reflection", f.reflection)
                        }
                    )
                }
            }
        )

        root.put(
            "scheduleBlockHistory",
            JSONArray().apply {
                scheduleBlockLogs.forEach { b ->
                    put(
                        JSONObject().apply {
                            put("dateKey", b.dateKey)
                            put("scheduleName", b.scheduleName)
                            put("blockType", b.blockType)
                            put("status", b.status)
                        }
                    )
                }
            }
        )

        val gamification = GamificationEngine.computeSnapshot(
            focusSessions = focusSessions,
            interventions = interventions,
            scheduleBlockLogs = scheduleBlockLogs
        )
        root.put(
            "gamificationSummary",
            JSONObject().apply {
                put("level", gamification.level.level)
                put("levelTitle", gamification.level.title)
                put("totalXp", gamification.totalXp)
                put("totalCoins", gamification.totalCoins)
                put("dailyStreakDays", gamification.dailyStreakDays)
                put("weeklyConsistencyWeeks", gamification.weeklyConsistencyWeeks)
                put("unlockedBadges", gamification.unlockedBadgeCount)
            }
        )

        root.put(
            "protectionAuditHistory",
            JSONArray().apply {
                settings.protectionAuditLog.forEach { entry ->
                    put(
                        JSONObject().apply {
                            put("timestampMillis", entry.timestampMillis)
                            put("event", entry.event)
                            put("detail", entry.detail)
                        }
                    )
                }
            }
        )
        return root.toString(2)
    }
}
