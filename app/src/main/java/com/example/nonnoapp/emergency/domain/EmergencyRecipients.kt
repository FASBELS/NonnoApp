package com.example.nonnoapp.emergency.domain

/** RF03/RF04: enabled contacts inside selected groups, unique by normalized phone. */
fun selectedEmergencyRecipients(contacts: List<ContactoEmergencia>, groups: List<GrupoContacto>): List<ContactoEmergencia> {
    val members = groups.filter { it.seleccionado }.flatMap { it.contactoIds }.toSet()
    return contacts.filter { it.seleccionado && it.id in members }.mapNotNull { contact ->
        normalizeEmergencyPhone(contact.telefono)?.let { contact.copy(telefono = it) }
    }.distinctBy { it.telefono }
}
