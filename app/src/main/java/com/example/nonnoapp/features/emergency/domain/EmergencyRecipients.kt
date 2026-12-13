package com.example.nonnoapp.features.emergency.domain

fun selectedEmergencyRecipients(
    contacts: List<ContactoEmergencia>,
    groups: List<GrupoContacto>,
): List<ContactoEmergencia> {
    val members = groups.filter { it.seleccionado }.flatMap { it.contactoIds }.toSet()
    return contacts
        .filter { it.seleccionado && it.id in members }
        .normalizedSmsRecipients()
}

internal fun List<ContactoEmergencia>.normalizedSmsRecipients(): List<ContactoEmergencia> =
    mapNotNull { contact ->
            normalizeEmergencyPhone(contact.telefono)?.let { contact.copy(telefono = it) }
        }
        .distinctBy { it.telefono }
