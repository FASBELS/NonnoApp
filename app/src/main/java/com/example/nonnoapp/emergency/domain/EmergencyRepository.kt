package com.example.nonnoapp.emergency.domain

import kotlinx.coroutines.flow.Flow

interface EmergencyRepository {
    val contacts: Flow<List<ContactoEmergencia>>
    val groups: Flow<List<GrupoContacto>>
    val primaryContact: Flow<ContactoEmergencia?>
    val configuration: Flow<ConfiguracionAlerta?>
    val history: Flow<List<AlertaLocal>>

    /** Caller supplies a stable, nonblank ID. Saving an existing ID updates it. */
    suspend fun saveContact(contact: ContactoEmergencia): ResultadoEdicion
    suspend fun deleteContact(contactId: String): ResultadoEdicion
    suspend fun saveGroup(group: GrupoContacto): ResultadoEdicion
    suspend fun deleteGroup(groupId: String): ResultadoEdicion
    suspend fun setPrimaryContact(contactId: String?): ResultadoEdicion
    suspend fun saveConfiguration(configuration: ConfiguracionAlerta): ResultadoEdicion
}
