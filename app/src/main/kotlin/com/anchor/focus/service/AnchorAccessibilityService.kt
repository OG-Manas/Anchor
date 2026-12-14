package com.anchor.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import com.anchor.focus.AnchorApplication
import com.anchor.focus.core.security.SafetyGuard
import com.anchor.focus.data.local.AppRuleEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.ReclaimCalculator
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Core lag-free AccessibilityService for Anchor:
 * - Watchlist-only node inspection (zero Binder IPC overhead on normal apps)
 * - Separate debouncers for window-state changes vs content changes
 * - Option C Short-Form Engine: batches writes to DataStore, pauses when screen is off,
 *   and triggers GLOBAL_ACTION_BACK (500ms cooldown) when budget is exhausted
 * - BePresent Engine: Time-boxed unlocks [2m / 5m / 10m] that re-trigger immediately on expiry
 * - Surgical Settings Guard: protects Anchor/Accessibility/Force stop in Strict Mode
 * - SafetyGuard: 30s boot grace + crash-loop circuit breaker
 */
class AnchorAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var ruleEngine: ShortFormRuleEngine
    private lateinit var overlayManager: AccessibilityOverlayManager
    private lateinit var powerManager: PowerManager

    @Volatile
    private var currentSettings = AnchorSettings()

    @Volatile
    private var appRulesByPackage: Map<String, AppRuleEntity> = emptyMap()

    @Volatile
    private var lastPackage: String? = null

    @Volatile
    private var lastWindowChangeMillis: Long = 0L

    @Volatile
    private var lastContentInspectMillis: Long = 0L

    @Volatile
    private var lastBackActionMillis: Long = 0L

    @Volatile
    private var currentlyInShortForm: Boolean = false

    @Volatile
    private var pendingShortFormSeconds: Int = 0

    private val timeBoxedUnlockUntilMillis = ConcurrentHashMap<String, Long>()
    private val cachedAppUsageMillis = ConcurrentHashMap<String, Long>()
    private val lastNoScrollLogMillis = ConcurrentHashMap<String, Long>()
    @Volatile
    private var lastUsageRefreshMillis: Long = 0L
    private var tickerJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        ruleEngine = ShortFormRuleEngine(this)
        overlayManager = AccessibilityOverlayManager(this)
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        MonitorStateHolder.setAccessibilityConnected(true)

        val app = application as AnchorApplication
        serviceScope.launch {
            app.preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                val now = System.currentTimeMillis()
                settings.timeBoxUnlocks.forEach { (pkg, until) ->
                    if (until > now) {
                        val existing = timeBoxedUnlockUntilMillis[pkg] ?: 0L
                        if (until > existing) {
                            timeBoxedUnlockUntilMillis[pkg] = until
                        }
                    }
                }
            }
        }
        serviceScope.launch {
            app.database.anchorDao().observeAllRules().collectLatest { rules ->
                appRulesByPackage = rules.associateBy { it.packageName }
            }
        }

        startTicker(app)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) {
            currentlyInShortForm = false
            return
        }

        if (SafetyGuard.isInBootGracePeriod() || SafetyGuard.isCircuitBreakerTripped(this)) {
            currentlyInShortForm = false
            return
        }

        val settings = currentSettings
        if (!settings.masterProtectionEnabled) {
            currentlyInShortForm = false
            return
        }

        val isWindowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val isContentChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED

        val isShortFormWatchlist = ruleEngine.isShortFormWatchlistPackage(pkg)
        val isSettings = ruleEngine.isSettingsPackage(pkg)

        // Zero-jank rule: Ignore content changes for non-watchlist apps
        if (isContentChange && !isShortFormWatchlist && !(settings.strictModeEnabled && isSettings)) {
            return
        }

        val now = System.currentTimeMillis()
        if (isWindowChange) {
            if (pkg != lastPackage || (now - lastWindowChangeMillis) >= 250L) {
                lastPackage = pkg
                lastWindowChangeMillis = now
                MonitorStateHolder.onForegroundPackageChanged(pkg)
                if (!isShortFormWatchlist) {
                    currentlyInShortForm = false
                }
                handleBePresentRule(pkg, settings)
            }
        }

        // Surgical Settings Guard (Strict Mode)
        if (settings.strictModeEnabled && isSettings) {
            val root = rootInActiveWindow
            if (ruleEngine.isProtectedSettingsScreen(root)) {
                performCooldownBack("Protected Settings")
                return
            }
        }

        // NoScroll Option C Engine (Watchlist-only, separate content debounce)
        if (settings.noScrollEnabled && isShortFormWatchlist) {
            if (isContentChange && (now - lastContentInspectMillis) < 500L && !settings.nodeInspectorEnabled) {
                return
            }
            lastContentInspectMillis = now

            val root = rootInActiveWindow
            val inspection = ruleEngine.inspectForShortForm(
                packageName = pkg,
                rootNode = root,
                collectInspectorIds = settings.nodeInspectorEnabled,
                allowWholeAppBlock = settings.blockWholeTikTokEnabled
            )

            if (settings.nodeInspectorEnabled && inspection.inspectedViewIds.isNotEmpty()) {
                MonitorStateHolder.updateInspectedViewIds(inspection.inspectedViewIds)
            }

            currentlyInShortForm = inspection.isShortFormDetected
            if (inspection.isShortFormDetected && isShortFormBudgetExhausted(settings)) {
                val label = inspection.matchedRuleLabel ?: "Short-Form"
                performCooldownBack(label)
                logNoScrollIntervention(pkg, label)
            }
        }
    }

    private fun handleBePresentRule(pkg: String, settings: AnchorSettings) {
        val rule = appRulesByPackage[pkg] ?: return
        val enforceBlock = rule.isBlocked
        val dailyLimitMillis = if (rule.dailyLimitMinutes > 0) rule.dailyLimitMinutes * 60_000L else 0L
        val usedTodayMillis = cachedAppUsageMillis[pkg] ?: 0L
        val dailyLimitReached = dailyLimitMillis > 0L && usedTodayMillis >= dailyLimitMillis
        val enforcePrompt = settings.bePresentEnabled && rule.breathingDelaySeconds > 0
        if (!enforceBlock && !dailyLimitReached && !enforcePrompt) return

        val hardBlocked = enforceBlock || dailyLimitReached
        if (!hardBlocked) {
            val unlockedUntil = timeBoxedUnlockUntilMillis[pkg] ?: settings.timeBoxUnlocks[pkg] ?: 0L
            if (System.currentTimeMillis() < unlockedUntil) return
        }

        mainHandler.post {
            if (overlayManager.isShowing()) return@post
            val subtitle = when {
                enforceBlock -> "This app is blocked by your Focus Rules."
                dailyLimitReached -> "Daily ${rule.dailyLimitMinutes}m limit reached for ${rule.appName}."
                else -> "How long do you need ${rule.appName}?"
            }
            overlayManager.showTimeBoxedPrompt(
                appName = rule.appName,
                subtitle = subtitle,
                allowTimeBoxedUnlocks = !hardBlocked,
                onUnlockMinutes = { mins ->
                    val until = System.currentTimeMillis() + (mins * 60_000L)
                    timeBoxedUnlockUntilMillis[pkg] = until
                    val app = application as AnchorApplication
                    serviceScope.launch {
                        app.preferences.setTimeBoxUnlock(pkg, until)
                        app.database.anchorDao().insertIntervention(
                            InterventionLogEntity(
                                dateKey = LocalDate.now().toString(),
                                timestampMillis = System.currentTimeMillis(),
                                packageName = pkg,
                                appName = rule.appName,
                                interventionType = "BE_PRESENT",
                                userLeft = false,
                                estimatedSavedSeconds = 0
                            )
                        )
                    }
                },
                onGoBack = {
                    val type = if (dailyLimitReached) "DAILY_LIMIT" else "BE_PRESENT"
                    val saved = ReclaimCalculator.conservativeSavedSeconds(type, userLeft = true)
                    val app = application as AnchorApplication
                    serviceScope.launch {
                        app.database.anchorDao().insertIntervention(
                            InterventionLogEntity(
                                dateKey = LocalDate.now().toString(),
                                timestampMillis = System.currentTimeMillis(),
                                packageName = pkg,
                                appName = rule.appName,
                                interventionType = type,
                                userLeft = true,
                                estimatedSavedSeconds = saved
                            )
                        )
                    }
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            )
        }
    }

    private fun startTicker(app: AnchorApplication) {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                val isScreenOn = powerManager.isInteractive

                if (!isScreenOn) {
                    currentlyInShortForm = false
                    flushPendingShortFormSeconds(app)
                    continue
                }

                val settings = currentSettings
                if (!settings.masterProtectionEnabled) {
                    flushPendingShortFormSeconds(app)
                    continue
                }

                // 1. Check expired Time-Boxed Unlock & per-app Daily Limit for active foreground app
                val activePkg = lastPackage
                if (activePkg != null) {
                    val activeRule = appRulesByPackage[activePkg]
                    if (activeRule != null && activeRule.dailyLimitMinutes > 0 && !activeRule.isBlocked) {
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastUsageRefreshMillis >= 15_000L) {
                            lastUsageRefreshMillis = nowMs
                            val snapshot = app.usageStatsHelper.getTodayUsageMillisByPackage()
                            cachedAppUsageMillis.clear()
                            cachedAppUsageMillis.putAll(snapshot)
                        } else {
                            cachedAppUsageMillis[activePkg] = (cachedAppUsageMillis[activePkg] ?: 0L) + 1_000L
                        }
                        val limitMs = activeRule.dailyLimitMinutes * 60_000L
                        if ((cachedAppUsageMillis[activePkg] ?: 0L) >= limitMs) {
                            handleBePresentRule(activePkg, settings)
                        }
                    }

                    val unlockUntil = timeBoxedUnlockUntilMillis[activePkg]
                    if (unlockUntil != null && System.currentTimeMillis() >= unlockUntil) {
                        timeBoxedUnlockUntilMillis.remove(activePkg)
                        serviceScope.launch {
                            app.preferences.clearTimeBoxUnlock(activePkg)
                        }
                        handleBePresentRule(activePkg, settings)
                    }
                }

                // 2. Track Short-Form budget only while screen is on and actively viewing Reels/Shorts
                if (currentlyInShortForm && settings.noScrollEnabled) {
                    pendingShortFormSeconds += 1
                    val exhausted = isShortFormBudgetExhausted(settings)
                    if (exhausted || pendingShortFormSeconds >= 10) {
                        flushPendingShortFormSeconds(app)
                    }
                    if (exhausted) {
                        performCooldownBack("Daily Short-Form Limit")
                    }
                } else if (pendingShortFormSeconds > 0) {
                    flushPendingShortFormSeconds(app)
                }
            }
        }
    }

    private fun isShortFormBudgetExhausted(settings: AnchorSettings): Boolean {
        if (settings.shortFormDailyLimitMinutes <= 0) return true
        val totalUsed = settings.shortFormUsedSecondsToday + pendingShortFormSeconds
        return totalUsed >= (settings.shortFormDailyLimitMinutes * 60)
    }

    private suspend fun flushPendingShortFormSeconds(app: AnchorApplication) {
        val delta = pendingShortFormSeconds
        if (delta <= 0) return
        pendingShortFormSeconds = 0
        app.preferences.addShortFormUsedSeconds(delta)
    }

    private fun logNoScrollIntervention(packageName: String, label: String) {
        val now = System.currentTimeMillis()
        val lastLogged = lastNoScrollLogMillis[packageName] ?: 0L
        if (now - lastLogged < 60_000L) return
        lastNoScrollLogMillis[packageName] = now

        val app = application as AnchorApplication
        serviceScope.launch {
            app.database.anchorDao().insertIntervention(
                InterventionLogEntity(
                    dateKey = LocalDate.now().toString(),
                    timestampMillis = now,
                    packageName = packageName,
                    appName = label,
                    interventionType = "NO_SCROLL",
                    userLeft = true,
                    estimatedSavedSeconds = ReclaimCalculator.conservativeSavedSeconds("NO_SCROLL", userLeft = true)
                )
            )
        }
    }

    private fun performCooldownBack(reason: String) {
        val now = System.currentTimeMillis()
        if (now - lastBackActionMillis < 500L) return
        lastBackActionMillis = now
        MonitorStateHolder.onShortFormBlocked(reason)
        mainHandler.post {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    override fun onInterrupt() {
        mainHandler.post { overlayManager.dismiss() }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        mainHandler.post { overlayManager.dismiss() }
        MonitorStateHolder.setAccessibilityConnected(false)
        serviceScope.cancel()
        super.onDestroy()
    }
}
