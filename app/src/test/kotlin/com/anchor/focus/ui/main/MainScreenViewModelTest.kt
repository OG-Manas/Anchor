package com.anchor.focus.ui.main

import com.anchor.focus.core.permissions.PermissionHealthState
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
}
