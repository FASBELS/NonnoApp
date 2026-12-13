package com.example.nonnoapp.features.emergency.data

import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario.*
import org.junit.Assert.assertEquals
import org.junit.Test

class SmsOutcomeTest {
    private fun part(sent: Int = 0, delivered: Int = 0) =
        PartEntity("test", 0, "texto", sent, delivered)

    @Test fun errorSurvivesMissingCallback() {
        assertEquals(ERROR, smsOutcome(listOf(part(-1), part()), false))
    }

    @Test fun deliveryCanArriveWithoutSent() {
        assertEquals(ENTREGA_REPORTADA, smsOutcome(listOf(part(delivered = 1)), false))
        assertEquals(EN_PROCESO, smsOutcome(listOf(part(delivered = 1), part()), false))
    }

    @Test fun lateResultsRecoverAfterTimeout() {
        assertEquals(ERROR, smsOutcome(listOf(part(1), part()), true))
        assertEquals(ENVIADO, smsOutcome(listOf(part(1), part(1)), true))
        assertEquals(ENTREGA_REPORTADA, smsOutcome(listOf(part(1, 1), part(1, 1)), true))
    }
}
