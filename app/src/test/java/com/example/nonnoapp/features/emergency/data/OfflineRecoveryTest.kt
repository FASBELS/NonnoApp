package com.example.nonnoapp.features.emergency.data

import com.example.nonnoapp.features.emergency.domain.*
import org.junit.Assert.*
import org.junit.Test

class OfflineRecoveryTest {
    private val contact = TrustedContact("contact", "Persona", "900000001")
    private val roster = TrustedContacts(true, listOf(contact))
    private val result = ResultadoDestinatario("contact", "Persona", "+51900000001", EstadoDestinatario.ENVIADO)
    private val alert = AlertaLocal("sms", 1_000, OrigenAlerta.PANTALLA,
        "Ayuda", "Puerta", null, listOf(result))

    @Test fun recoveryStopsAtOneMinute() {
        assertFalse(canRecoverOnline(alert, roster, 999))
        assertTrue(canRecoverOnline(alert, roster, 60_999))
        assertFalse(canRecoverOnline(alert, roster, 61_000))
    }

    @Test fun noAlarmWhenDeliveredOrRosterChanged() {
        val delivered = result.copy(estado = EstadoDestinatario.ENTREGA_REPORTADA)
        assertFalse(canRecoverOnline(alert.copy(destinatarios = listOf(delivered)), roster, 1_001))
        assertFalse(canRecoverOnline(alert, TrustedContacts(), 1_001))
        assertFalse(canRecoverOnline(alert, roster.copy(contacts = listOf(contact.copy(phone = "900000002"))), 1_001))
        assertFalse(canRecoverOnline(alert, roster.copy(contacts = listOf(contact, contact.copy(id = "new"))), 1_001))
        assertTrue(canRecoverOnline(alert.copy(destinatarios = listOf(result.copy(estado = EstadoDestinatario.ERROR))), roster, 1_001))
    }

    @Test fun manualDraftUsesTheConfiguredMessage() {
        assertEquals(alert.smsBody(), ConfiguracionAlerta("Ayuda", "Puerta").draftBody())
        assertEquals("NONNO ALERTA DE EMERGENCIA\nNecesito ayuda. Por favor, llámame.", (null as ConfiguracionAlerta?).draftBody())
    }
}
