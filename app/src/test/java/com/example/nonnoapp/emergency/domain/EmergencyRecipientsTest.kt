package com.example.nonnoapp.emergency.domain

import org.junit.Assert.*
import org.junit.Test

class EmergencyRecipientsTest {
    @Test fun requiresEnabledContactAndSelectedGroup() {
        val enabled = ContactoEmergencia("enabled", "Habilitado", "999111222", true)
        val disabled = ContactoEmergencia("disabled", "Deshabilitado", "988333444", false)
        assertTrue(selectedEmergencyRecipients(listOf(enabled), emptyList()).isEmpty())
        val group = GrupoContacto("group", "Familia", setOf("enabled", "disabled"), true)
        assertEquals(listOf("enabled"), selectedEmergencyRecipients(listOf(enabled, disabled), listOf(group)).map { it.id })
        assertTrue(selectedEmergencyRecipients(listOf(enabled), listOf(group.copy(seleccionado = false))).isEmpty())
    }

    @Test fun normalizesBeforeDeduplicatingSelectedGroups() {
        val contacts = listOf(ContactoEmergencia("a", "A", "999111222", true), ContactoEmergencia("b", "B", "+51 999 111 222", true))
        val groups = listOf(GrupoContacto("g1", "Uno", setOf("a", "b"), true), GrupoContacto("g2", "Dos", setOf("a"), true))
        assertEquals(listOf("+51999111222"), selectedEmergencyRecipients(contacts, groups).map { it.telefono })
    }
}
