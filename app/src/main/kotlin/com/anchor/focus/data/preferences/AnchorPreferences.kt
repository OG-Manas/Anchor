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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.anchorDataStore: DataStore<Preferences> by preferencesDataStore(name = "anchor_secure_prefs")

data class AnchorSettings(
    val masterProtectionEnabled: Boolean = true,
    val noScrollEnabled: Boolean = true,
    val bePresentEnabled: Boolean = true,
    val strictModeEnabled: Boolean = false,
    val hasPinConfigured: Boolean = false,
    val darkTheme: Boolean = true,
    val shortFormDailyLimitMinutes: Int = 5, // Option C: 0 = Instant block, >0 = Daily budget then block
    val shortFormUsedSecondsToday: Int = 0,
    val nodeInspectorEnabled: Boolean = false,
    val emergencyPauseUntilMillis: Long = 0L
) {
    val shortFormRemainingSeconds: Int
        get() = ((shortFormDailyLimitMinutes * 60) - shortFormUsedSecondsToday).coerceAtLeast(0)

    val isShortFormBudgetExhausted: Boolean
        get() = shortFormDailyLimitMinutes <= 0 || shortFormUsedSecondsToday >= (shortFormDailyLimitMinutes * 60)
}

class AnchorPreferences(private val context: Context) {

    private object Keys {
        val MASTER_PROTECTION = booleanPreferencesKey("master_protection_enabled")
        val NOSCROLL_ENABLED = booleanPreferencesKey("noscroll_enabled")
        val BEPRESENT_ENABLED = booleanPreferencesKey("bepresent_enabled")
        val STRICT_MODE = booleanPreferencesKey("strict_mode_enabled")
        val PIN_HASH = stringPreferencesKey("strict_pin_hash")
        val PIN_SALT = stringPreferencesKey("strict_pin_salt")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SHORT_FORM_LIMIT_MINUTES = intPreferencesKey("short_form_daily_limit_minutes")
        val SHORT_FORM_USED_SECONDS = intPreferencesKey("short_form_used_seconds_today")
        val SHORT_FORM_DATE_KEY = stringPreferencesKey("short_form_usage_date_key")
        val NODE_INSPECTOR_ENABLED = booleanPreferencesKey("node_inspector_enabled")
        val EMERGENCY_PAUSE_UNTIL = longPreferencesKey("emergency_pause_until")
    }

    val settingsFlow: Flow<AnchorSettings> = context.anchorDataStore.data.map { prefs ->
        val today = LocalDate.now().toString()
        val storedDate = prefs[Keys.SHORT_FORM_DATE_KEY].orEmpty()
        val usedSeconds = if (storedDate == today) prefs[Keys.SHORT_FORM_USED_SECONDS] ?: 0 else 0

        AnchorSettings(
            masterProtectionEnabled = prefs[Keys.MASTER_PROTECTION] ?: true,
            noScrollEnabled = prefs[Keys.NOSCROLL_ENABLED] ?: true,
            bePresentEnabled = prefs[Keys.BEPRESENT_ENABLED] ?: true,
            strictModeEnabled = prefs[Keys.STRICT_MODE] ?: false,
            hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrBlank(),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            shortFormDailyLimitMinutes = prefs[Keys.SHORT_FORM_LIMIT_MINUTES] ?: 5,
            shortFormUsedSecondsToday = usedSeconds,
            nodeInspectorEnabled = prefs[Keys.NODE_INSPECTOR_ENABLED] ?: false,
            emergencyPauseUntilMillis = prefs[Keys.EMERGENCY_PAUSE_UNTIL] ?: 0L
        )
    }

    suspend fun setMasterProtection(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.MASTER_PROTECTION] = enabled }
    }

    suspend fun setNoScrollEnabled(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.NOSCROLL_ENABLED] = enabled }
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

    suspend fun resetTodayShortFormUsage() {
        val today = LocalDate.now().toString()
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.SHORT_FORM_DATE_KEY] = today
            prefs[Keys.SHORT_FORM_USED_SECONDS] = 0
        }
    }

    suspend fun setNodeInspectorEnabled(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.NODE_INSPECTOR_ENABLED] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.anchorDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun configurePin(pin: String) {
        val hashed = PinSecurityManager.hashPin(pin)
        context.anchorDataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hashed.hashBase64
            prefs[Keys.PIN_SALT] = hashed.saltBase64
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.anchorDataStore.data.first()
        val hash = prefs[Keys.PIN_HASH].orEmpty()
        val salt = prefs[Keys.PIN_SALT].orEmpty()
        return PinSecurityManager.verifyPin(pin, hash, salt)
    }

    suspend fun triggerEmergencyPause(durationMillis: Long) {
        val until = System.currentTimeMillis() + durationMillis
        context.anchorDataStore.edit { it[Keys.EMERGENCY_PAUSE_UNTIL] = until }
    }
}
