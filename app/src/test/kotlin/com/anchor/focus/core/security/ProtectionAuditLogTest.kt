package com.anchor.focus.core.security

import com.anchor.focus.service.DetectorConfidence
import com.anchor.focus.service.LiveMonitorState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionAuditLogTest {

    @Test
    fun `append prepends newest entry, caps at MAX_ENTRIES, and round-trips JSON`() {
        var log = emptyList<ProtectionAuditEntry>()
        for (i in 1..90) {
            log = ProtectionAuditLog.append(
                existing = log,
                event = "EVENT_$i",
                detail = "Detail $i",
                timestampMillis = i * 1_000L
            )
        }
        assertEquals(ProtectionAuditLog.MAX_ENTRIES, log.size)
        assertEquals("EVENT_90", log.first().event)
        assertEquals(90_000L, log.first().timestampMillis)

        val encoded = ProtectionAuditLog.encodeJson(log)
        val decoded = ProtectionAuditLog.parseJson(encoded)
        assertEquals(log.size, decoded.size)
        assertEquals("EVENT_90", decoded.first().event)
        assertTrue(ProtectionAuditLog.parseJson("invalid-json").isEmpty())
    }

    @Test
    fun `detector confidence transitions honestly from unavailable to idle, confirmed, and uncertain`() {
        val inactive = LiveMonitorState(accessibilityConnected = false)
        assertEquals(DetectorConfidence.UNAVAILABLE, inactive.detectorConfidence)

        val idle = LiveMonitorState(accessibilityConnected = true)
        assertEquals(DetectorConfidence.IDLE, idle.detectorConfidence)

        val uncertain = idle.copy(watchlistInspectionsWithoutMatch = 10)
        assertEquals(DetectorConfidence.UNCERTAIN, uncertain.detectorConfidence)

        val confirmed = uncertain.copy(
            lastDetectorMatchTimestampMillis = 123_456L,
            lastDetectorWasWholeApp = false,
            watchlistInspectionsWithoutMatch = 0
        )
        assertEquals(DetectorConfidence.CONFIRMED, confirmed.detectorConfidence)

        val wholeApp = confirmed.copy(lastDetectorWasWholeApp = true)
        assertEquals(DetectorConfidence.WHOLE_APP_ONLY, wholeApp.detectorConfidence)
    }
}
