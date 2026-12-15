package com.anchor.focus.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anchor.focus.AnchorApplication
import com.anchor.focus.core.security.SafetyGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restores Anchor's foreground monitor service after device reboot or app update
 * when Master Protection is enabled and the crash-loop circuit breaker is clear.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = appContext as? AnchorApplication ?: return@launch
                val settings = app.preferences.settingsFlow.first()
                if (settings.masterProtectionEnabled && !SafetyGuard.isCircuitBreakerTripped(appContext)) {
                    AnchorMonitorService.start(appContext)
                    val now = System.currentTimeMillis()
                    MonitorStateHolder.onServiceRecovered(now)
                    val reason = if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                        "App update"
                    } else {
                        "Device boot"
                    }
                    app.preferences.appendProtectionAudit(
                        event = "SERVICE_RECOVERED",
                        detail = "Monitor service restored after $reason",
                        timestampMillis = now
                    )
                }
            } catch (_: Exception) {
                // Never crash system broadcast receiver
            } finally {
                pendingResult.finish()
            }
        }
    }
}
