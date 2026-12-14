package com.anchor.focus.ui.main

import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.service.LiveMonitorState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainScreenViewModelTest {

    @Test
    fun `permission health state counts core permissions accurately`() {
        val partial = PermissionHealthState(
            usageAccessGranted = true,
            accessibilityEnabled = false,
            batteryOptimizationIgnored = false
        )
        assertEquals(1, partial.coreReadyCount)
        assertFalse(partial.allCoreGranted)

        val full = partial.copy(
            accessibilityEnabled = true,
            batteryOptimizationIgnored = true
        )
        assertEquals(3, full.coreReadyCount)
        assertTrue(full.allCoreGranted)
    }

    @Test
    fun `protection status reports Inactive, Needs Attention, and Active honestly`() {
        val inactive = DashboardUiState(
            settings = AnchorSettings(masterProtectionEnabled = true),
            permissions = PermissionHealthState(usageAccessGranted = true, accessibilityEnabled = false, batteryOptimizationIgnored = true)
        )
        assertEquals(ProtectionStatus.INACTIVE, inactive.protectionStatus)

        val needsAttention = DashboardUiState(
            settings = AnchorSettings(masterProtectionEnabled = true),
            permissions = PermissionHealthState(usageAccessGranted = false, accessibilityEnabled = true, batteryOptimizationIgnored = true),
            monitorState = LiveMonitorState(foregroundServiceRunning = true)
        )
        assertEquals(ProtectionStatus.NEEDS_ATTENTION, needsAttention.protectionStatus)

        val active = DashboardUiState(
            settings = AnchorSettings(masterProtectionEnabled = true),
            permissions = PermissionHealthState(usageAccessGranted = true, accessibilityEnabled = true, batteryOptimizationIgnored = true),
            monitorState = LiveMonitorState(foregroundServiceRunning = true)
        )
        assertEquals(ProtectionStatus.ACTIVE, active.protectionStatus)
    }
}
