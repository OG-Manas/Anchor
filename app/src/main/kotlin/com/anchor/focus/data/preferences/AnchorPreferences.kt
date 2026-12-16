package com.anchor.focus.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anchor.focus.core.security.PinSecurityManager
import com.anchor.focus.core.security.PinThrottlePolicy
import com.anchor.focus.core.security.ProtectionAuditEntry
import com.anchor.focus.core.security.ProtectionAuditLog
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.service.FocusMode
import com.anchor.focus.service.FocusTimerStyle
import com.anchor.focus.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val Context.anchorDataStore: DataStore<Preferences> by preferencesDataStore(name = "anchor_secure_prefs")

data class ActiveFocusState(
    val mode: FocusMode,
    val timerStyle: FocusTimerStyle = FocusTimerStyle.COUNTDOWN,
    val subject: String = "",
    val taskName: String = "",
    val plannedMinutes: Int,
    val startedAtMillis: Long,
    val endAtMillis: Long,
    val startedElapsedMillis: Long = 0L,
    val endElapsedMillis: Long = 0L,
    val isPaused: Boolean = false,
    val pausedRemainingSeconds: Int = 0,
    val accumulatedPausedSeconds: Int = 0,
    val interruptionCount: Int = 0,
    val restrictedPackages: Set<String> = emptySet(),
    val scheduleId: Long? = null,
    val scheduleName: String = ""
)

data class AnchorSettings(
    val masterProtectionEnabled: Boolean = true,
    val noScrollEnabled: Boolean = true,
    val blockWholeTikTokEnabled: Boolean = true,
    val bePresentEnabled: Boolean = true,
    val strictModeEnabled: Boolean = false,
    val hasPinConfigured: Boolean = false,
    val failedPinAttempts: Int = 0,
    val pinLockedUntilMillis: Long = 0L,
    val darkTheme: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hasCompletedRealityCheck: Boolean = false,
    val hasCompletedFullOnboarding: Boolean = false,
    val dailyReclaimGoalMinutes: Int = 30,
    val dailyScreenTimeGoalMinutes: Int = 120,
    val comparisonUnit: ReclaimCalculator.ComparisonUnit = ReclaimCalculator.ComparisonUnit.READING,
    val shortFormDailyLimitMinutes: Int = 5,
    val shortFormUsedSecondsToday: Int = 0,
    val noScrollTempUnlockUntilMillis: Long = 0L,
    val noScrollTempUnlockDateKey: String = "",
    val noScrollStage1DateKey: String = "",
    val nodeInspectorEnabled: Boolean = false,
    val emergencyPauseUntilMillis: Long = 0L,
    val timeBoxUnlocks: Map<String, Long> = emptyMap(),
    val activeFocusState: ActiveFocusState? = null,
    val protectionAuditLog: List<ProtectionAuditEntry> = emptyList(),
    val disabledScrollPackages: Set<String> = emptySet(),
    val blockedWebsites: Set<String> = emptySet()
) {
    fun isScrollPlatformEnabled(packages: Set<String>): Boolean {
        return packages.none { it in disabledScrollPackages }
    }
    val shortFormRemainingSeconds: Int
        get() = ((shortFormDailyLimitMinutes * 60) - shortFormUsedSecondsToday).coerceAtLeast(0)

    val isShortFormBudgetExhausted: Boolean
        get() = shortFormDailyLimitMinutes <= 0 || shortFormUsedSecondsToday >= (shortFormDailyLimitMinutes * 60)

    fun isProtectionPausedNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return emergencyPauseUntilMillis > nowMillis
    }
}

class AnchorPreferences(private val context: Context) {

    private object Keys {
        val MASTER_PROTECTION = booleanPreferencesKey("master_protection_enabled")
        val NOSCROLL_ENABLED = booleanPreferencesKey("noscroll_enabled")
        val BLOCK_WHOLE_TIKTOK = booleanPreferencesKey("block_whole_tiktok_enabled")
        val BEPRESENT_ENABLED = booleanPreferencesKey("bepresent_enabled")
        val STRICT_MODE = booleanPreferencesKey("strict_mode_enabled")
        val PIN_HASH = stringPreferencesKey("strict_pin_hash")
        val PIN_SALT = stringPreferencesKey("strict_pin_salt")
        val FAILED_PIN_ATTEMPTS = intPreferencesKey("failed_pin_attempts")
        val PIN_LOCKED_UNTIL = longPreferencesKey("pin_locked_until_millis")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HAS_COMPLETED_REALITY_CHECK = booleanPreferencesKey("has_completed_reality_check")
        val HAS_COMPLETED_FULL_ONBOARDING = booleanPreferencesKey("has_completed_full_onboarding")
        val DAILY_RECLAIM_GOAL_MINUTES = intPreferencesKey("daily_reclaim_goal_minutes")
        val DAILY_SCREEN_TIME_GOAL_MINUTES = intPreferencesKey("daily_screen_time_goal_minutes")
        val COMPARISON_UNIT = stringPreferencesKey("reclaim_comparison_unit")
        val SHORT_FORM_LIMIT_MINUTES = intPreferencesKey("short_form_daily_limit_minutes")
        val SHORT_FORM_USED_SECONDS = intPreferencesKey("short_form_used_seconds_today")
        val SHORT_FORM_DATE_KEY = stringPreferencesKey("short_form_usage_date_key")
        val NOSCROLL_TEMP_UNLOCK_UNTIL = longPreferencesKey("noscroll_temp_unlock_until")
        val NOSCROLL_TEMP_UNLOCK_DATE = stringPreferencesKey("noscroll_temp_unlock_date_key")
        val NOSCROLL_STAGE1_DATE = stringPreferencesKey("noscroll_stage1_date_key")
        val NODE_INSPECTOR_ENABLED = booleanPreferencesKey("node_inspector_enabled")
        val EMERGENCY_PAUSE_UNTIL = longPreferencesKey("emergency_pause_until")
        val TIME_BOX_UNLOCKS_JSON = stringPreferencesKey("time_box_unlocks_json")
        val ACTIVE_FOCUS_JSON = stringPreferencesKey("active_focus_json")
        val PROTECTION_AUDIT_JSON = stringPreferencesKey("protection_audit_json")
        val DISABLED_SCROLL_PACKAGES_JSON = stringPreferencesKey("disabled_scroll_packages_json")
        val BLOCKED_WEBSITES_JSON = stringPreferencesKey("blocked_websites_json")
    }

    val settingsFlow: Flow<AnchorSettings> = context.anchorDataStore.data.map { prefs ->
        val today = LocalDate.now().toString()
        val storedDate = prefs[Keys.SHORT_FORM_DATE_KEY].orEmpty()
        val usedSeconds = if (storedDate == today) prefs[Keys.SHORT_FORM_USED_SECONDS] ?: 0 else 0
        val resolvedThemeMode = prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: prefs[Keys.DARK_THEME]?.let { legacyIsDark ->
            if (legacyIsDark) ThemeMode.DARK else ThemeMode.LIGHT
        } ?: ThemeMode.SYSTEM
        val resolvedUnit = prefs[Keys.COMPARISON_UNIT]?.let { raw ->
            ReclaimCalculator.ComparisonUnit.entries.firstOrNull { it.name == raw }
        } ?: ReclaimCalculator.ComparisonUnit.READING

        val storedUnlockDate = prefs[Keys.NOSCROLL_TEMP_UNLOCK_DATE].orEmpty()
        val tempUnlockUntil = if (storedUnlockDate == today) {
            prefs[Keys.NOSCROLL_TEMP_UNLOCK_UNTIL] ?: 0L
        } else {
            0L
        }

        AnchorSettings(
            masterProtectionEnabled = prefs[Keys.MASTER_PROTECTION] ?: true,
            noScrollEnabled = prefs[Keys.NOSCROLL_ENABLED] ?: true,
            blockWholeTikTokEnabled = prefs[Keys.BLOCK_WHOLE_TIKTOK] ?: true,
            bePresentEnabled = prefs[Keys.BEPRESENT_ENABLED] ?: true,
            strictModeEnabled = prefs[Keys.STRICT_MODE] ?: false,
            hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrBlank(),
            failedPinAttempts = prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0,
            pinLockedUntilMillis = prefs[Keys.PIN_LOCKED_UNTIL] ?: 0L,
            darkTheme = resolvedThemeMode == ThemeMode.DARK,
            themeMode = resolvedThemeMode,
            hasCompletedRealityCheck = prefs[Keys.HAS_COMPLETED_REALITY_CHECK] ?: false,
            hasCompletedFullOnboarding = prefs[Keys.HAS_COMPLETED_FULL_ONBOARDING]
                ?: (prefs[Keys.HAS_COMPLETED_REALITY_CHECK] ?: false),
            dailyReclaimGoalMinutes = prefs[Keys.DAILY_RECLAIM_GOAL_MINUTES] ?: 30,
            dailyScreenTimeGoalMinutes = prefs[Keys.DAILY_SCREEN_TIME_GOAL_MINUTES] ?: 120,
            comparisonUnit = resolvedUnit,
            shortFormDailyLimitMinutes = prefs[Keys.SHORT_FORM_LIMIT_MINUTES] ?: 5,
            shortFormUsedSecondsToday = usedSeconds,
            noScrollTempUnlockUntilMillis = tempUnlockUntil,
            noScrollTempUnlockDateKey = storedUnlockDate,
            noScrollStage1DateKey = prefs[Keys.NOSCROLL_STAGE1_DATE].orEmpty(),
            nodeInspectorEnabled = prefs[Keys.NODE_INSPECTOR_ENABLED] ?: false,
            emergencyPauseUntilMillis = prefs[Keys.EMERGENCY_PAUSE_UNTIL] ?: 0L,
            timeBoxUnlocks = parseUnlocksMap(prefs[Keys.TIME_BOX_UNLOCKS_JSON]),
            activeFocusState = parseFocusState(prefs[Keys.ACTIVE_FOCUS_JSON]),
            protectionAuditLog = ProtectionAuditLog.parseJson(prefs[Keys.PROTECTION_AUDIT_JSON]),
            disabledScrollPackages = parseStringSet(prefs[Keys.DISABLED_SCROLL_PACKAGES_JSON]),
            blockedWebsites = parseStringSet(prefs[Keys.BLOCKED_WEBSITES_JSON])
        )
    }

    suspend fun setMasterProtection(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.MASTER_PROTECTION] = enabled }
    }

    suspend fun setNoScrollEnabled(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.NOSCROLL_ENABLED] = enabled }
    }

    suspend fun setBlockWholeTikTokEnabled(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.BLOCK_WHOLE_TIKTOK] = enabled }
    }

    suspend fun setScrollPlatformEnabled(packages: Set<String>, enabled: Boolean) {
        context.anchorDataStore.edit { prefs ->
            val current = parseStringSet(prefs[Keys.DISABLED_SCROLL_PACKAGES_JSON]).toMutableSet()
            if (enabled) {
                current.removeAll(packages)
            } else {
                current.addAll(packages)
            }
            prefs[Keys.DISABLED_SCROLL_PACKAGES_JSON] = encodeStringSet(current)
        }
    }

    suspend fun addBlockedWebsite(rawDomain: String) {
        val normalized = normalizeWebsiteDomain(rawDomain) ?: return
        context.anchorDataStore.edit { prefs ->
            val current = parseStringSet(prefs[Keys.BLOCKED_WEBSITES_JSON]).toMutableSet()
            current.add(normalized)
            prefs[Keys.BLOCKED_WEBSITES_JSON] = encodeStringSet(current)
        }
    }

    suspend fun removeBlockedWebsite(domain: String) {
        val normalized = normalizeWebsiteDomain(domain) ?: domain.trim().lowercase()
        context.anchorDataStore.edit { prefs ->
            val current = parseStringSet(prefs[Keys.BLOCKED_WEBSITES_JSON]).toMutableSet()
            current.remove(normalized)
            prefs[Keys.BLOCKED_WEBSITES_JSON] = encodeStringSet(current)
        }
    }

    private fun normalizeWebsiteDomain(raw: String): String? {
        val cleaned = raw.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .trim()
        return cleaned.takeIf { it.contains('.') && it.length >= 4 && !it.contains(' ') }
    }

    suspend fun setBePresentEnabled(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.BEPRESENT_ENABLED] = enabled }
    }

    suspend fun setStrictMode(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.STRICT_MODE] = enabled }
    }

    suspend fun setShortFormDailyLimitMinutes(minutes: Int) {
        context.anchorDataStore.edit { it[Keys.SHORT_FORM_LIMIT_MINUTES] = minutes.coerceAtLeast(0) }
    }

    suspend fun addShortFormUsedSeconds(deltaSeconds: Int) {
        if (deltaSeconds <= 0) return
        val today = LocalDate.now().toString()
        context.anchorDataStore.edit { prefs ->
            val currentUsed = if (prefs[Keys.SHORT_FORM_DATE_KEY] == today) {
                prefs[Keys.SHORT_FORM_USED_SECONDS] ?: 0
            } else {
                0
            }
            prefs[Keys.SHORT_FORM_DATE_KEY] = today
            prefs[Keys.SHORT_FORM_USED_SECONDS] = currentUsed + deltaSeconds
        }
    }

    suspend fun markNoScrollStage1ShownToday() {
        val today = LocalDate.now().toString()
        context.anchorDataStore.edit { it[Keys.NOSCROLL_STAGE1_DATE] = today }
    }

    suspend fun setNoScrollTempUnlock(untilMillis: Long) {
        val today = LocalDate.now().toString()
        context.anchorDataStore.edit {
            it[Keys.NOSCROLL_TEMP_UNLOCK_UNTIL] = untilMillis
            it[Keys.NOSCROLL_TEMP_UNLOCK_DATE] = today
        }
    }

    suspend fun setNodeInspectorEnabled(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.NODE_INSPECTOR_ENABLED] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.anchorDataStore.edit {
            it[Keys.THEME_MODE] = mode.name
            it[Keys.DARK_THEME] = mode == ThemeMode.DARK
        }
    }

    suspend fun setHasCompletedRealityCheck(completed: Boolean) {
        context.anchorDataStore.edit {
            it[Keys.HAS_COMPLETED_REALITY_CHECK] = completed
            it[Keys.HAS_COMPLETED_FULL_ONBOARDING] = completed
        }
    }

    suspend fun setDailyReclaimGoalMinutes(minutes: Int) {
        context.anchorDataStore.edit { it[Keys.DAILY_RECLAIM_GOAL_MINUTES] = minutes.coerceIn(5, 240) }
    }

    suspend fun setDailyScreenTimeGoalMinutes(minutes: Int) {
        context.anchorDataStore.edit { it[Keys.DAILY_SCREEN_TIME_GOAL_MINUTES] = minutes.coerceIn(15, 720) }
    }

    suspend fun setComparisonUnit(unit: ReclaimCalculator.ComparisonUnit) {
        context.anchorDataStore.edit { it[Keys.COMPARISON_UNIT] = unit.name }
    }

    suspend fun setTimeBoxUnlock(packageName: String, unlockUntilMillis: Long) {
        val now = System.currentTimeMillis()
        context.anchorDataStore.edit { prefs ->
            val map = parseUnlocksMap(prefs[Keys.TIME_BOX_UNLOCKS_JSON]).toMutableMap()
            map.entries.removeIf { it.value <= now }
            map[packageName] = unlockUntilMillis
            prefs[Keys.TIME_BOX_UNLOCKS_JSON] = encodeUnlocksMap(map)
        }
    }

    suspend fun clearTimeBoxUnlock(packageName: String) {
        val now = System.currentTimeMillis()
        context.anchorDataStore.edit { prefs ->
            val map = parseUnlocksMap(prefs[Keys.TIME_BOX_UNLOCKS_JSON]).toMutableMap()
            map.remove(packageName)
            map.entries.removeIf { it.value <= now }
            prefs[Keys.TIME_BOX_UNLOCKS_JSON] = encodeUnlocksMap(map)
        }
    }

    suspend fun saveActiveFocusState(state: ActiveFocusState?) {
        context.anchorDataStore.edit { prefs ->
            if (state == null) {
                prefs.remove(Keys.ACTIVE_FOCUS_JSON)
            } else {
                prefs[Keys.ACTIVE_FOCUS_JSON] = encodeFocusState(state)
            }
        }
    }

    suspend fun configurePin(pin: String) {
        val hashed = PinSecurityManager.hashPin(pin)
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hashed.hashBase64
            prefs[Keys.PIN_SALT] = hashed.saltBase64
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKED_UNTIL] = 0L
        }
    }

    suspend fun verifyPinWithThrottle(
        pin: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Boolean, PinThrottlePolicy.ThrottleState> {
        val prefs = context.anchorDataStore.data.first()
        val currentAttempts = prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0
        val lockedUntil = prefs[Keys.PIN_LOCKED_UNTIL] ?: 0L
        val currentState = PinThrottlePolicy.evaluate(currentAttempts, lockedUntil, nowMillis)
        if (currentState.isLocked) {
            return false to currentState
        }

        val hash = prefs[Keys.PIN_HASH].orEmpty()
        val salt = prefs[Keys.PIN_SALT].orEmpty()
        val valid = PinSecurityManager.verifyPin(pin, hash, salt)

        lateinit var nextState: PinThrottlePolicy.ThrottleState
        context.anchorDataStore.edit { mutable ->
            if (valid) {
                mutable[Keys.FAILED_PIN_ATTEMPTS] = 0
                mutable[Keys.PIN_LOCKED_UNTIL] = 0L
                nextState = PinThrottlePolicy.ThrottleState(false, 0L, 0, 0L)
            } else {
                nextState = PinThrottlePolicy.recordFailure(currentAttempts, nowMillis)
                mutable[Keys.FAILED_PIN_ATTEMPTS] = nextState.failedAttempts
                mutable[Keys.PIN_LOCKED_UNTIL] = nextState.lockedUntilMillis
            }
        }
        return valid to nextState
    }

    suspend fun triggerEmergencyPause(durationMillis: Long) {
        val until = System.currentTimeMillis() + durationMillis
        context.anchorDataStore.edit { it[Keys.EMERGENCY_PAUSE_UNTIL] = until }
    }

    suspend fun clearEmergencyPause() {
        context.anchorDataStore.edit { it[Keys.EMERGENCY_PAUSE_UNTIL] = 0L }
    }

    suspend fun appendProtectionAudit(
        event: String,
        detail: String,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        context.anchorDataStore.edit { prefs ->
            val current = ProtectionAuditLog.parseJson(prefs[Keys.PROTECTION_AUDIT_JSON])
            val updated = ProtectionAuditLog.append(current, event, detail, timestampMillis)
            prefs[Keys.PROTECTION_AUDIT_JSON] = ProtectionAuditLog.encodeJson(updated)
        }
    }

    suspend fun resetAllPreferences() {
        context.anchorDataStore.edit { it.clear() }
    }

    private fun parseStringSet(rawJson: String?): Set<String> {
        if (rawJson.isNullOrBlank()) return emptySet()
        return try {
            val arr = JSONArray(rawJson)
            buildSet {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun encodeStringSet(values: Set<String>): String {
        val arr = JSONArray()
        values.sorted().forEach { arr.put(it) }
        return arr.toString()
    }

    private fun parseUnlocksMap(rawJson: String?): Map<String, Long> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(rawJson)
            val result = LinkedHashMap<String, Long>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val expiry = obj.optLong(pkg, 0L)
                if (expiry > 0L) result[pkg] = expiry
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeUnlocksMap(map: Map<String, Long>): String {
        val obj = JSONObject()
        for ((pkg, expiry) in map) {
            obj.put(pkg, expiry)
        }
        return obj.toString()
    }

    private fun parseFocusState(rawJson: String?): ActiveFocusState? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(rawJson)
            val mode = FocusMode.entries.firstOrNull { it.name == obj.optString("mode") } ?: FocusMode.DEEP_FOCUS
            val timerStyle = FocusTimerStyle.entries.firstOrNull { it.name == obj.optString("timerStyle") }
                ?: FocusTimerStyle.COUNTDOWN
            val pkgsArr = obj.optJSONArray("restrictedPackages")
            val pkgs = LinkedHashSet<String>()
            if (pkgsArr != null) {
                for (i in 0 until pkgsArr.length()) {
                    pkgsArr.optString(i).takeIf { it.isNotBlank() }?.let { pkgs.add(it) }
                }
            }
            ActiveFocusState(
                mode = mode,
                timerStyle = timerStyle,
                subject = obj.optString("subject", ""),
                taskName = obj.optString("taskName", ""),
                plannedMinutes = obj.optInt("plannedMinutes", 25),
                startedAtMillis = obj.optLong("startedAtMillis", 0L),
                endAtMillis = obj.optLong("endAtMillis", 0L),
                startedElapsedMillis = obj.optLong("startedElapsedMillis", 0L),
                endElapsedMillis = obj.optLong("endElapsedMillis", 0L),
                isPaused = obj.optBoolean("isPaused", false),
                pausedRemainingSeconds = obj.optInt("pausedRemainingSeconds", 0),
                accumulatedPausedSeconds = obj.optInt("accumulatedPausedSeconds", 0),
                interruptionCount = obj.optInt("interruptionCount", 0),
                restrictedPackages = pkgs,
                scheduleId = obj.optLong("scheduleId", -1L).takeIf { it > 0L },
                scheduleName = obj.optString("scheduleName", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeFocusState(state: ActiveFocusState): String {
        val arr = JSONArray()
        state.restrictedPackages.forEach { arr.put(it) }
        return JSONObject().apply {
            put("mode", state.mode.name)
            put("timerStyle", state.timerStyle.name)
            put("subject", state.subject)
            put("taskName", state.taskName)
            put("plannedMinutes", state.plannedMinutes)
            put("startedAtMillis", state.startedAtMillis)
            put("endAtMillis", state.endAtMillis)
            put("startedElapsedMillis", state.startedElapsedMillis)
            put("endElapsedMillis", state.endElapsedMillis)
            put("isPaused", state.isPaused)
            put("pausedRemainingSeconds", state.pausedRemainingSeconds)
            put("accumulatedPausedSeconds", state.accumulatedPausedSeconds)
            put("interruptionCount", state.interruptionCount)
            put("restrictedPackages", arr)
            if (state.scheduleId != null && state.scheduleId > 0L) {
                put("scheduleId", state.scheduleId)
            }
            put("scheduleName", state.scheduleName)
        }.toString()
    }
}
