package com.example.nonnoapp.features.emergency.data

import androidx.room.withTransaction
import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.ConfiguracionAlerta
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.EmergencyRepository
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.GrupoContacto
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoDestinatario
import com.example.nonnoapp.features.emergency.domain.ResultadoEdicion
import com.example.nonnoapp.features.emergency.domain.normalizeEmergencyPhone
import kotlinx.coroutines.flow.map

class RoomEmergencyRepository(private val db: EmergencyDatabase) : EmergencyRepository {
    private val dao = db.dao()
    override val contacts = dao.contacts().map { rows -> rows.map { it.toDomain() } }
    override val groups = dao.groups().map { rows -> rows.map { it.toDomain() } }
    override val primaryContact = dao.primaryContact().map { it?.toDomain() }
    override val configuration = dao.configuration().map { it?.toDomain() }
    override val history = dao.history().map { rows -> rows.map { it.toDomain() } }

    override suspend fun saveContact(contact: ContactoEmergencia): ResultadoEdicion {
        val phone = normalizeEmergencyPhone(contact.telefono)
        if (contact.id.isBlank() || contact.nombre.isBlank() || phone == null) {
            return ResultadoEdicion.Rechazado(
                "Introduce nombre y un celular peruano o número internacional con +.",
            )
        }
        dao.saveContact(
            ContactEntity(contact.id, contact.nombre.trim(), phone, contact.seleccionado),
        )
        return ResultadoEdicion.Guardado
    }

    override suspend fun deleteContact(contactId: String): ResultadoEdicion = db.withTransaction {
        dao.deleteContact(contactId)
        dao.configurationSnapshot()
            ?.takeIf { it.primaryContactId == contactId }
            ?.let {
                dao.saveConfiguration(it.copy(primaryContactId = null))
            }
        ResultadoEdicion.Guardado
    }

    override suspend fun saveGroup(group: GrupoContacto): ResultadoEdicion = db.withTransaction {
        if (group.id.isBlank() || group.nombre.isBlank())
            return@withTransaction ResultadoEdicion.Rechazado("Completa el nombre del grupo.")
        val known = dao.contactSnapshot().map { it.id }.toSet()
        if (!known.containsAll(group.contactoIds))
            return@withTransaction ResultadoEdicion.Rechazado(
                "El grupo contiene contactos inexistentes.",
            )
        dao.saveGroup(GroupEntity(group.id, group.nombre.trim(), group.seleccionado))
        dao.clearMembers(group.id)
        dao.saveMembers(group.contactoIds.map { MemberEntity(group.id, it) })
        ResultadoEdicion.Guardado
    }

    override suspend fun deleteGroup(groupId: String): ResultadoEdicion {
        dao.deleteGroup(groupId)
        return ResultadoEdicion.Guardado
    }

    override suspend fun setPrimaryContact(contactId: String?): ResultadoEdicion =
        db.withTransaction {
            if (contactId != null && dao.contactSnapshot().none { it.id == contactId }) {
                return@withTransaction ResultadoEdicion.Rechazado(
                    "El contacto principal no existe.",
                )
            }
            dao.saveConfiguration(
                (dao.configurationSnapshot() ?: ConfigurationEntity()).copy(
                    primaryContactId = contactId,
                ),
            )
            ResultadoEdicion.Guardado
        }

    override suspend fun saveConfiguration(configuration: ConfiguracionAlerta): ResultadoEdicion =
        db.withTransaction {
            val current = dao.configurationSnapshot() ?: ConfigurationEntity()
            dao.saveConfiguration(
                current.copy(
                    message = configuration.mensaje.trim(),
                    address = configuration.referenciaDomicilio.trim(),
                    subscriptionId = configuration.subscriptionId,
                ),
            )
            ResultadoEdicion.Guardado
        }
}

internal fun ContactEntity.toDomain() = ContactoEmergencia(id, name, phone, selected)

internal fun GroupWithMembers.toDomain() =
    GrupoContacto(group.id, group.name, members.map { it.contactId }.toSet(), group.selected)

internal fun ConfigurationEntity.toDomain() = ConfiguracionAlerta(message, address, subscriptionId)

internal fun AlertWithResults.toDomain() =
    AlertaLocal(
        alert.id,
        alert.createdAt,
        OrigenAlerta.valueOf(alert.origin),
        alert.message,
        alert.address,
        alert.subscriptionId,
        results
            .sortedBy { it.id }
            .map {
                ResultadoDestinatario(
                    it.id,
                    it.name,
                    it.phone,
                    EstadoDestinatario.valueOf(it.state),
                    it.attempt,
                    it.error,
                )
            },
    )
