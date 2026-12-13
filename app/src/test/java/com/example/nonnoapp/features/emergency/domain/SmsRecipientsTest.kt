package com.example.nonnoapp.features.emergency.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SmsRecipientsTest {
    @Test fun syncedNumbersUseTheSameRulesAsLocalNumbers() {
        val contacts = listOf("987 654 321", "+51987654321", "0051987654321", "inválido", "+573001234567")
            .mapIndexed { i, phone -> ContactoEmergencia("$i", "Contacto", phone, true) }
        val group = GrupoContacto("g", "Grupo", contacts.map { it.id }.toSet(), true)
        val sms = contacts.normalizedSmsRecipients()
        assertEquals(listOf("+51987654321", "+573001234567"), sms.map { it.telefono })
        assertEquals(selectedEmergencyRecipients(contacts, listOf(group)), sms)
    }
}
