package com.anchor.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.anchor.focus.AnchorApplication
import com.anchor.focus.core.security.SafetyGuard
import com.anchor.focus.data.local.AppRuleEntity
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.InterventionTypes
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.ReclaimCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap

/**
 * Core lag-free AccessibilityService for Anchor:
 * - Watchlist-only node inspection (zero Binder IPC overhead on normal apps)
 * - NoScroll 3-stage progressive boundary without infinite back-button loops
 * - BePresent progressive doorway prompts based on today's opens & usage
 * - Active Focus session enforcement + Surgical Settings Guard + SafetyGuard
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
    private var scheduledBlocks: List<FocusSessionEntity> = emptyList()

    @Volatile
    private var lastPackage: String? = null

    @Volatile
    private var lastWindowChangeMillis: Long = 0L

    @Volatile
    private var lastContentInspectMillis: Long = 0L

    @Volatile
    private var lastBackActionMillis: Long = 0L

    @Volatile
    private var lastNoScrollOverlayMillis: Long = 0L

    @Volatile
    private var lastWebsiteInspectMillis: Long = 0L

    @Volatile
    private var lastWebsiteBlockMillis: Long = 0L

    @Volatile
    private var currentlyInShortForm: Boolean = false

    @Volatile
    private var currentlyInWholeAppShortForm: Boolean = false

    @Volatile
    private var currentShortFormLabel: String = "Short-Form"

    @Volatile
    private var pendingShortFormSeconds: Int = 0

    private val timeBoxedUnlockUntilMillis = ConcurrentHashMap<String, Long>()
    private val cachedAppUsageMillis = ConcurrentHashMap<String, Long>()
    private val cachedAppOpenCounts = ConcurrentHashMap<String, Int>()
    private val lastNoScrollLogMillis = ConcurrentHashMap<String, Long>()

    @Volatile
    private var lastUsageRefreshMillis: Long = 0L

    @Volatile
    private var lastUsageDateKey: String = LocalDate.now().toString()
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
        serviceScope.launch {
            app.database.anchorDao().observeFocusSessions().collectLatest { sessions ->
                scheduledBlocks = sessions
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
        val now = System.currentTimeMillis()
        if (!settings.masterProtectionEnabled || settings.isProtectionPausedNow(now)) {
            currentlyInShortForm = false
            return
        }

        val isWindowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val isContentChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED

        val isShortFormWatchlist = ruleEngine.isShortFormWatchlistPackage(pkg)
        val isSettings = ruleEngine.isSettingsPackage(pkg)
        val isBrowserWithWebsiteBlocks = settings.blockedWebsites.isNotEmpty() && pkg in BROWSER_PACKAGES

        if (isContentChange &&
            !isShortFormWatchlist &&
            !(settings.strictModeEnabled && isSettings) &&
            !isBrowserWithWebsiteBlocks
        ) {
            return
        }

        if (isWindowChange) {
            if (pkg != lastPackage || (now - lastWindowChangeMillis) >= 250L) {
                lastPackage = pkg
                lastWindowChangeMillis = now
                MonitorStateHolder.onForegroundPackageChanged(pkg)
                if (!isShortFormWatchlist) {
                    currentlyInShortForm = false
                }
                if (!handleFocusRestriction(pkg, settings, now) &&
                    !handleScheduledBlockRestriction(pkg, settings)
                ) {
                    handleBePresentRule(pkg, settings)
                }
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

        // Website Blocking inside browsers
        if (isBrowserWithWebsiteBlocks) {
            if (!isContentChange || (now - lastWebsiteInspectMillis) >= 450L) {
                lastWebsiteInspectMillis = now
                val matchedDomain = findBlockedWebsiteInBrowser(rootInActiveWindow, settings.blockedWebsites)
                if (matchedDomain != null && (now - lastWebsiteBlockMillis) >= 1500L) {
                    lastWebsiteBlockMillis = now
                    mainHandler.post {
                        if (overlayManager.isShowing()) return@post
                        overlayManager.showTimeBoxedPrompt(
                            badgeText = "ANCHOR \u2022 WEBSITE BLOCK",
                            headline = "$matchedDomain is blocked",
                            subtitle = "This site is on your Anchor block list.",
                            allowTimeBoxedUnlocks = false,
                            isDarkTheme = isDarkOverlay(settings),
                            onUnlockMinutes = {},
                            onGoBack = {
                                performGlobalAction(GLOBAL_ACTION_BACK)
                            }
                        )
                    }
                    return
                }
            }
        }

        // NoScroll Progressive 3-Stage Engine (Watchlist-only)
        val isScrollPlatformEnabled = !settings.disabledScrollPackages.contains(pkg)
        if (settings.noScrollEnabled && isShortFormWatchlist && isScrollPlatformEnabled) {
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
            currentlyInWholeAppShortForm = ruleEngine.isWholeAppRule(pkg)
            if (inspection.isShortFormDetected) {
                val label = inspection.matchedRuleLabel ?: "Short-Form"
                currentShortFormLabel = label
                MonitorStateHolder.onDetectorMatched(label, isWholeApp = currentlyInWholeAppShortForm)
                evaluateAndHandleNoScroll(pkg, label, settings, now)
            } else if (root != null) {
                MonitorStateHolder.onWatchlistInspectionMissed()
            }
        }
    }

    private fun findBlockedWebsiteInBrowser(
        rootNode: AccessibilityNodeInfo?,
        blockedWebsites: Set<String>
    ): String? {
        if (rootNode == null || blockedWebsites.isEmpty()) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(rootNode)
        var inspected = 0
        while (queue.isNotEmpty() && inspected < 45) {
            val node = queue.removeFirst()
            inspected++
            val viewId = node.viewIdResourceName?.lowercase() ?: ""
            val isUrlNode = viewId.contains("url_bar") ||
                viewId.contains("location_bar") ||
                viewId.contains("search_box_text") ||
                viewId.contains("url_field") ||
                viewId.contains("mozac_browser_toolbar_url_view")
            if (isUrlNode && !node.isFocused) {
                val urlText = node.text?.toString()?.lowercase()?.trim().orEmpty()
                if (urlText.isNotBlank()) {
                    val host = urlText
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .removePrefix("www.")
                        .substringBefore("/")
                        .substringBefore("?")
                        .substringBefore("#")
                    val matched = blockedWebsites.firstOrNull { domain ->
                        host == domain || host.endsWith(".$domain")
                    }
                    if (matched != null) return matched
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    private fun handleFocusRestriction(pkg: String, settings: AnchorSettings, nowMillis: Long): Boolean {
        val focus = settings.activeFocusState ?: return false
        if (!focus.mode.restrictsApps || focus.isPaused) return false
        if (!focus.restrictedPackages.contains(pkg)) return false
        val isStopwatch = focus.timerStyle == FocusTimerStyle.STOPWATCH
        val remainingSecs = FocusEngineHelper.remainingSeconds(focus, nowMillis, SystemClock.elapsedRealtime())
        if (!isStopwatch && remainingSecs <= 0) return false

        val timeNote = if (isStopwatch) {
            "Stopwatch active"
        } else {
            val minsLeft = ((remainingSecs + 59) / 60).coerceAtLeast(1)
            "$minsLeft min remaining"
        }
        val appName = appRulesByPackage[pkg]?.appName ?: pkg.substringAfterLast('.')
        mainHandler.post {
            if (overlayManager.isShowing()) return@post
            overlayManager.showTimeBoxedPrompt(
                badgeText = "ANCHOR \u2022 ${focus.mode.title.uppercase()}",
                headline = "In Focus Mode",
                subtitle = "$appName is paused during your ${focus.mode.title} session ($timeNote).",
                allowTimeBoxedUnlocks = false,
                isDarkTheme = isDarkOverlay(settings),
                onUnlockMinutes = {},
                onGoBack = {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            )
        }
        return true
    }

    private fun handleScheduledBlockRestriction(pkg: String, settings: AnchorSettings): Boolean {
        val activeBlock = ScheduleEngine.findActiveBlock(scheduledBlocks, ZonedDateTime.now()) ?: return false
        val blockType = ScheduleBlockType.fromRaw(activeBlock.blockType)
        if (!blockType.restrictsApps) return false

        val customPkgs = ScheduleEngine.restrictedPackages(activeBlock)
        val isTargeted = if (customPkgs.isNotEmpty()) {
            customPkgs.contains(pkg)
        } else {
            val rule = appRulesByPackage[pkg]
            val hasActiveRule = rule != null &&
                (rule.isBlocked || rule.dailyLimitMinutes > 0 || rule.breathingDelaySeconds > 0)
            hasActiveRule || ruleEngine.isShortFormWatchlistPackage(pkg)
        }
        if (!isTargeted) return false

        val endStr = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.endMinuteOfDay(activeBlock))
        val appName = appRulesByPackage[pkg]?.appName ?: pkg.substringAfterLast('.')
        mainHandler.post {
            if (overlayManager.isShowing()) return@post
            overlayManager.showTimeBoxedPrompt(
                badgeText = "ANCHOR \u2022 ${blockType.title.uppercase()}",
                headline = "Scheduled: ${activeBlock.name}",
                subtitle = "$appName is paused until $endStr during your ${blockType.title}.",
                allowTimeBoxedUnlocks = false,
                isDarkTheme = isDarkOverlay(settings),
                onUnlockMinutes = {},
                onGoBack = {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            )
        }
        return true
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

        val prompt = BePresentPolicy.evaluate(
            appName = rule.appName,
            openCountToday = cachedAppOpenCounts[pkg] ?: 0,
            usedMinutesToday = (usedTodayMillis / 60_000L).toInt(),
            isAlwaysBlocked = enforceBlock,
            dailyLimitMinutes = rule.dailyLimitMinutes
        )

        mainHandler.post {
            if (overlayManager.isShowing()) return@post
            overlayManager.showTimeBoxedPrompt(
                badgeText = "ANCHOR \u2022 BEPRESENT",
                headline = prompt.headline,
                subtitle = prompt.subtitle,
                allowTimeBoxedUnlocks = prompt.allowContinue,
                isDarkTheme = isDarkOverlay(settings),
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
                                interventionType = InterventionTypes.BE_PRESENT,
                                userLeft = false,
                                estimatedSavedSeconds = null
                            )
                        )
                    }
                },
                onGoBack = {
                    val saved = if (dailyLimitReached) null else ReclaimCalculator.conservativeSavedSecondsNullable(
                        InterventionTypes.BE_PRESENT,
                        userLeft = true
                    )
                    val app = application as AnchorApplication
                    serviceScope.launch {
                        app.database.anchorDao().insertIntervention(
                            InterventionLogEntity(
                                dateKey = LocalDate.now().toString(),
                                timestampMillis = System.currentTimeMillis(),
                                packageName = pkg,
                                appName = rule.appName,
                                interventionType = InterventionTypes.BE_PRESENT,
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

    private fun evaluateAndHandleNoScroll(
        pkg: String,
        label: String,
        settings: AnchorSettings,
        nowMillis: Long
    ) {
        val today = LocalDate.now().toString()
        val totalUsed = settings.shortFormUsedSecondsToday + pendingShortFormSeconds
        val stage = NoScrollStagePolicy.evaluateStage(
            dailyLimitMinutes = settings.shortFormDailyLimitMinutes,
            usedSecondsToday = totalUsed,
            todayDateKey = today,
            stage1ShownDateKey = settings.noScrollStage1DateKey,
            tempUnlockUntilMillis = settings.noScrollTempUnlockUntilMillis,
            nowMillis = nowMillis,
            tempUnlockDateKey = settings.noScrollTempUnlockDateKey
        )
        if (stage == NoScrollStagePolicy.Stage.NONE) return
        if (nowMillis - lastNoScrollOverlayMillis < 1_500L) return
        lastNoScrollOverlayMillis = nowMillis

        val app = application as AnchorApplication
        if (stage == NoScrollStagePolicy.Stage.AWARENESS) {
            serviceScope.launch { app.preferences.markNoScrollStage1ShownToday() }
        }

        mainHandler.post {
            if (overlayManager.isShowing()) return@post
            overlayManager.showNoScrollOverlay(
                stage = stage,
                feedLabel = label,
                usedSeconds = totalUsed,
                limitMinutes = settings.shortFormDailyLimitMinutes,
                isDarkTheme = isDarkOverlay(settings),
                onContinue = {
                    logNoScrollIntervention(pkg, label, userLeft = false)
                },
                onTempUnlock2m = {
                    val until = System.currentTimeMillis() + 120_000L
                    serviceScope.launch { app.preferences.setNoScrollTempUnlock(until) }
                    logNoScrollIntervention(pkg, label, userLeft = false)
                },
                onLeaveFeed = {
                    logNoScrollIntervention(pkg, label, userLeft = true)
                    if (currentlyInWholeAppShortForm) {
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    } else {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                    }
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

                val nowMs = System.currentTimeMillis()
                val todayKey = LocalDate.now().toString()
                if (todayKey != lastUsageDateKey) {
                    lastUsageDateKey = todayKey
                    lastUsageRefreshMillis = 0L
                    cachedAppUsageMillis.clear()
                    cachedAppOpenCounts.clear()
                    lastNoScrollLogMillis.clear()
                    timeBoxedUnlockUntilMillis.entries.removeIf { it.value <= nowMs }
                }
                val settings = currentSettings
                if (!settings.masterProtectionEnabled || settings.isProtectionPausedNow(nowMs)) {
                    flushPendingShortFormSeconds(app)
                    continue
                }

                if (nowMs - lastUsageRefreshMillis >= 15_000L) {
                    lastUsageRefreshMillis = nowMs
                    val snapshot = app.usageStatsHelper.getTodayUsageStatsByPackage(nowMs)
                    cachedAppUsageMillis.clear()
                    cachedAppOpenCounts.clear()
                    snapshot.forEach { (p, stats) ->
                        cachedAppUsageMillis[p] = stats.foregroundMillis
                        cachedAppOpenCounts[p] = stats.openCount
                    }
                }

                val activePkg = lastPackage
                if (activePkg != null) {
                    val activeRule = appRulesByPackage[activePkg]
                    if (activeRule != null && activeRule.dailyLimitMinutes > 0 && !activeRule.isBlocked) {
                        cachedAppUsageMillis[activePkg] = (cachedAppUsageMillis[activePkg] ?: 0L) + 1_000L
                        val limitMs = activeRule.dailyLimitMinutes * 60_000L
                        if ((cachedAppUsageMillis[activePkg] ?: 0L) >= limitMs) {
                            handleBePresentRule(activePkg, settings)
                        }
                    }

                    val unlockUntil = timeBoxedUnlockUntilMillis[activePkg]
                    if (unlockUntil != null && nowMs >= unlockUntil) {
                        timeBoxedUnlockUntilMillis.remove(activePkg)
                        serviceScope.launch {
                            app.preferences.clearTimeBoxUnlock(activePkg)
                        }
                        handleBePresentRule(activePkg, settings)
                    }
                }

                if (currentlyInShortForm && settings.noScrollEnabled && activePkg != null) {
                    pendingShortFormSeconds += 1
                    val limitSecs = settings.shortFormDailyLimitMinutes * 60
                    val totalUsed = settings.shortFormUsedSecondsToday + pendingShortFormSeconds
                    val exhausted = settings.shortFormDailyLimitMinutes <= 0 || totalUsed >= limitSecs
                    if (exhausted || pendingShortFormSeconds >= 10) {
                        flushPendingShortFormSeconds(app)
                    }
                    if (exhausted) {
                        evaluateAndHandleNoScroll(activePkg, currentShortFormLabel, settings, nowMs)
                    }
                } else if (pendingShortFormSeconds > 0) {
                    flushPendingShortFormSeconds(app)
                }
            }
        }
    }

    private fun isDarkOverlay(settings: AnchorSettings): Boolean {
        return when (settings.themeMode) {
            com.anchor.focus.ui.theme.ThemeMode.LIGHT -> false
            com.anchor.focus.ui.theme.ThemeMode.DARK -> true
            com.anchor.focus.ui.theme.ThemeMode.SYSTEM -> {
                val nightMask = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                nightMask == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private suspend fun flushPendingShortFormSeconds(app: AnchorApplication) {
        val delta = pendingShortFormSeconds
        if (delta <= 0) return
        pendingShortFormSeconds = 0
        app.preferences.addShortFormUsedSeconds(delta)
    }

    private fun logNoScrollIntervention(packageName: String, label: String, userLeft: Boolean) {
        val now = System.currentTimeMillis()
        val lastLogged = lastNoScrollLogMillis[packageName] ?: 0L
        if (now - lastLogged < 45_000L) return
        lastNoScrollLogMillis[packageName] = now

        val app = application as AnchorApplication
        serviceScope.launch {
            app.database.anchorDao().insertIntervention(
                InterventionLogEntity(
                    dateKey = LocalDate.now().toString(),
                    timestampMillis = now,
                    packageName = packageName,
                    appName = label,
                    interventionType = InterventionTypes.NO_SCROLL,
                    userLeft = userLeft,
                    estimatedSavedSeconds = ReclaimCalculator.conservativeSavedSecondsNullable(
                        InterventionTypes.NO_SCROLL,
                        userLeft
                    )
                )
            )
        }
    }

    private fun performCooldownBack(reason: String) {
        val now = System.currentTimeMillis()
        if (now - lastBackActionMillis < 1_000L) return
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
        val remainingPending = pendingShortFormSeconds
        if (remainingPending > 0) {
            pendingShortFormSeconds = 0
            val app = application as AnchorApplication
            CoroutineScope(Dispatchers.IO).launch {
                app.preferences.addShortFormUsedSeconds(remainingPending)
            }
        }
        mainHandler.post { overlayManager.dismiss() }
        MonitorStateHolder.setAccessibilityConnected(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val BROWSER_PACKAGES = setOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.brave.browser",
            "com.microsoft.emmx",
            "org.mozilla.firefox",
            "com.sec.android.app.sbrowser",
            "com.opera.browser",
            "com.opera.mini.native",
            "com.duckduckgo.mobile.android"
        )
    }
}
