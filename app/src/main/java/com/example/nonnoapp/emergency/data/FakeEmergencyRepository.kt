package com.example.nonnoapp.emergency.data

import com.example.nonnoapp.emergency.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Memory only. Empty by default; data never survives process death. */
class FakeEmergencyRepository : EmergencyRepository {
    private val mutex = Mutex()
    private val mutableContacts = MutableStateFlow<List<ContactoEmergencia>>(emptyList())
    private val mutableGroups = MutableStateFlow<List<GrupoContacto>>(emptyList())
    private val mutablePrimary = MutableStateFlow<ContactoEmergencia?>(null)
    private val mutableConfiguration = MutableStateFlow<ConfiguracionAlerta?>(null)
    private val mutableHistory = MutableStateFlow<List<AlertaLocal>>(emptyList())

    override val contacts = mutableContacts.asStateFlow()
    override val groups = mutableGroups.asStateFlow()
    override val primaryContact = mutablePrimary.asStateFlow()
    override val configuration = mutableConfiguration.asStateFlow()
    override val history = mutableHistory.asStateFlow()

    override suspend fun saveContact(contact: ContactoEmergencia) = mutex.withLock {
        if (contact.id.isBlank() || contact.nombre.isBlank() || contact.telefono.isBlank()) {
            return@withLock ResultadoEdicion.Rechazado("Completa identificador, nombre y teléfono.")
        }
        mutableContacts.value = mutableContacts.value.filterNot { it.id == contact.id } + contact
        if (mutablePrimary.value?.id == contact.id) mutablePrimary.value = contact
        ResultadoEdicion.Guardado
    }

    override suspend fun deleteContact(contactId: String) = mutex.withLock {
        mutableContacts.value = mutableContacts.value.filterNot { it.id == contactId }
        mutableGroups.value = mutableGroups.value.map { it.copy(contactoIds = it.contactoIds - contactId) }
        if (mutablePrimary.value?.id == contactId) mutablePrimary.value = null
        ResultadoEdicion.Guardado
    }

    override suspend fun saveGroup(group: GrupoContacto) = mutex.withLock {
        if (group.id.isBlank() || group.nombre.isBlank()) {
            return@withLock ResultadoEdicion.Rechazado("Completa identificador y nombre del grupo.")
        }
        val knownIds = mutableContacts.value.map { it.id }.toSet()
        if (!knownIds.containsAll(group.contactoIds)) {
            return@withLock ResultadoEdicion.Rechazado("El grupo contiene contactos inexistentes.")
        }
        val snapshot = group.copy(contactoIds = group.contactoIds.toSet())
        mutableGroups.value = mutableGroups.value.filterNot { it.id == group.id } + snapshot
        ResultadoEdicion.Guardado
    }

    override suspend fun deleteGroup(groupId: String) = mutex.withLock {
        mutableGroups.value = mutableGroups.value.filterNot { it.id == groupId }
        ResultadoEdicion.Guardado
    }

    override suspend fun setPrimaryContact(contactId: String?) = mutex.withLock {
        val contact = mutableContacts.value.find { it.id == contactId }
        if (contactId != null && contact == null) {
            return@withLock ResultadoEdicion.Rechazado("El contacto principal no existe.")
        }
        mutablePrimary.value = contact
        ResultadoEdicion.Guardado
    }

    override suspend fun saveConfiguration(configuration: ConfiguracionAlerta) = mutex.withLock {
        // Incomplete drafts are allowed. Activation performs the required-field validation.
        mutableConfiguration.value = configuration
        ResultadoEdicion.Guardado
    }

    internal suspend fun record(alert: AlertaLocal) = mutex.withLock {
        mutableHistory.value = (mutableHistory.value.filterNot { it.id == alert.id } + alert)
            .sortedByDescending { it.creadaEnEpochMillis }
    }
}
