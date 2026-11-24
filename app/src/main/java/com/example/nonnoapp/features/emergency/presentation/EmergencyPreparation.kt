package com.example.nonnoapp.features.emergency.presentation

import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.GrupoContacto
import com.example.nonnoapp.features.emergency.domain.normalizeEmergencyPhone
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients

sealed interface EmergencyEditState {
    data object Idle : EmergencyEditState

    data object Saving : EmergencyEditState

    data object Saved : EmergencyEditState

    data class Error(val message: String) : EmergencyEditState
}

internal fun contactPhoneError(phone: String): String? =
    when {
        phone.isBlank() -> "Escribe el teléfono del contacto."
        normalizeEmergencyPhone(phone) == null ->
            "Usa un celular peruano de 9 dígitos que empiece en 9, o un número internacional con +."
        else -> null
    }

internal data class PreparationStep(
    val title: String,
    val complete: Boolean,
    val section: EmergencySection,
)

internal fun EmergencyUiState.preparationSteps(): List<PreparationStep> =
    listOf(
        PreparationStep(
            "Personas de confianza",
            if (trusted.identityRegistered) trusted.contacts.isNotEmpty()
            else selectedEmergencyRecipients(contacts, groups).isNotEmpty(),
            EmergencySection.CONTACTS,
        ),
        PreparationStep(
            "Mensaje de emergencia",
            !configuration?.mensaje.isNullOrBlank(),
            EmergencySection.CONFIG,
        ),
        PreparationStep(
            "Referencia de domicilio",
            !configuration?.referenciaDomicilio.isNullOrBlank(),
            EmergencySection.CONFIG,
        ),
        PreparationStep(
            "Permiso para enviar SMS",
            lineState.permisoSmsConcedido,
            EmergencySection.HOME,
        ),
        PreparationStep(
            "Línea SMS disponible",
            configuration?.subscriptionId?.let { id ->
                lineState.lineas.any { it.subscriptionId == id }
            } ?: lineState.lineaPredeterminadaDisponible,
            EmergencySection.CONFIG,
        ),
    )

internal fun recipientExplanation(
    contact: ContactoEmergencia,
    groups: List<GrupoContacto>,
): String =
    when {
        !contact.seleccionado -> "No recibirá SMS: está deshabilitado."
        normalizeEmergencyPhone(contact.telefono) == null -> "No recibirá SMS: revisa su teléfono."
        groups.none { it.seleccionado && contact.id in it.contactoIds } ->
            "No recibirá SMS: añádelo a un grupo seleccionado."
        else -> "Incluido. Los números repetidos reciben un solo SMS por activación."
    }
