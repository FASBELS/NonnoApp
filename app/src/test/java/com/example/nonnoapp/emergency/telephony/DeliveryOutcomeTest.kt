package com.example.nonnoapp.emergency.telephony

import org.junit.Assert.*
import org.junit.Test

class DeliveryOutcomeTest {
    @Test fun gsmDeliveryDoesNotConfuseForwardingOrPendingWithReceipt() {
        assertEquals(true, deliveryOutcome("3gpp", 0))
        assertNull(deliveryOutcome("3gpp", 1))
        assertNull(deliveryOutcome("3gpp", 32))
        assertEquals(false, deliveryOutcome("3gpp", 64))
        assertNull(deliveryOutcome(null, 0))
    }

    @Test fun cdmaDecodesErrorClassAndReceivedStatusIndependently() {
        assertEquals(true, deliveryOutcome("3gpp2", 2 shl 16))
        assertNull(deliveryOutcome("3gpp2", 0))
        assertNull(deliveryOutcome("3gpp2", (2 shl 24) or (4 shl 16)))
        assertEquals(false, deliveryOutcome("3gpp2", (3 shl 24) or (4 shl 16)))
    }
}
