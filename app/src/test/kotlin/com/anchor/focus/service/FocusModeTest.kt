package com.anchor.focus.service

import com.anchor.focus.data.preferences.ActiveFocusState
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusModeTest {

    @Test
    fun `computes remaining and elapsed seconds and conservative reclaimed credit`() {
        val start = 1_000_000L
        val state = ActiveFocusState(
            mode = FocusMode.DEEP_FOCUS,
            plannedMinutes = 25,
            startedAtMillis = start,
            endAtMillis = start + 25 * 60_000L
        )
        val mid = start + 10 * 60_000L
        assertEquals(15 * 60, FocusEngineHelper.remainingSeconds(state, mid))
        assertEquals(10 * 60, FocusEngineHelper.elapsedSeconds(state, mid))

        assertEquals(0, FocusEngineHelper.conservativeFocusReclaimSeconds(1500, completed = false))
        assertEquals(0, FocusEngineHelper.conservativeFocusReclaimSeconds(180, completed = true))
        assertEquals(1500, FocusEngineHelper.conservativeFocusReclaimSeconds(1500, completed = true))
    }
}
