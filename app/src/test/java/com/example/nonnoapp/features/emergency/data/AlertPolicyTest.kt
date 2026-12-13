package com.example.nonnoapp.features.emergency.data

import org.junit.Assert.*
import org.junit.Test

class AlertPolicyTest {
    @Test fun senderNetworkDeterminesInitialChannel() {
        assertTrue(usePush(wifi = true, cellular = false, validated = true))
        assertTrue(usePush(wifi = false, cellular = true, validated = true))
        assertFalse(usePush(wifi = false, cellular = false, validated = false))
        assertFalse(usePush(wifi = true, cellular = false, validated = false))
        assertFalse(usePush(wifi = false, cellular = true, validated = false))
    }

    @Test fun twoAlertsExpireIndependently() {
        val first = ReceivedAlert("1", "Ana", 100L)
        val second = first.copy(id = "2", time = 60_100L)
        assertEquals(0, remainingAlertSeconds(first.time, second.time))
        assertTrue(first.isActive(second.time))
        assertTrue(first.isActive(3_600_099L))
        assertFalse(first.isActive(3_600_100L))
        assertTrue(second.isActive(3_600_100L))
        assertFalse(second.isActive(3_660_100L))
    }

    @Test fun minuteBoundary() {
        assertEquals(0, remainingAlertSeconds(0, 10))
        assertEquals(60, remainingAlertSeconds(100, 100))
        assertEquals(1, remainingAlertSeconds(100, 60099))
        assertEquals(0, remainingAlertSeconds(100, 60100))
        assertEquals(0, remainingAlertSeconds(100, 90))
    }
}
