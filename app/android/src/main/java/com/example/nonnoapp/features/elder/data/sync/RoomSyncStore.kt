package com.example.nonnoapp.features.elder.data.sync

import com.example.nonnoapp.features.elder.data.SolicitudDao
import com.example.nonnoapp.features.elder.domain.EstadoSincronizacion
import com.example.nonnoapp.features.elder.domain.Solicitud

class RoomSyncStore(private val dao: SolicitudDao) : SyncStore {
    override suspend fun pendientes(owner: String, limite: Int) =
        dao.pendientes(owner, limite).map { it.toDomain() }

    override suspend fun reclamar(solicitud: Solicitud) =
        dao.reclamar(solicitud.id, solicitud.propietarioId) == 1

    override suspend fun audioSubido(solicitud: Solicitud, audioId: String) =
        dao.guardarAudioRemoto(solicitud.id, solicitud.propietarioId, audioId)

    override suspend fun confirmar(solicitud: Solicitud, remota: SolicitudRemota) {
        check(
            dao.confirmarRemota(
                solicitud.id,
                solicitud.propietarioId,
                remota.id,
                remota.estado.name,
                "CONFIRMADA",
                remota.actualizadaEn,
            ) == 1,
        )
    }

    override suspend fun fallar(solicitud: Solicitud, estado: EstadoSincronizacion) =
        dao.errorSync(solicitud.id, solicitud.propietarioId, estado.name, estado.name)
}
