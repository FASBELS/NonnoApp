package com.example.nonnoapp.feature.adultomayor.data

import com.example.nonnoapp.feature.adultomayor.domain.*
import java.util.UUID
import kotlinx.coroutines.flow.map

class LocalSolicitudesRepository(private val dao: SolicitudDao, private val ownerId: String) : SolicitudesRepository {
    override fun observar(propietarioId: String): kotlinx.coroutines.flow.Flow<List<Solicitud>> {
        require(propietarioId == ownerId)
        return dao.observar(propietarioId).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun crear(input: NuevaSolicitud, operationId: String): Solicitud {
        require(input.propietarioId == ownerId && ownerId.isNotBlank() && operationId.isNotBlank())
        require(SolicitudValidator.validar(input).esValido)
        val solicitud = Solicitud(
            UUID.randomUUID().toString(), operationId, input.propietarioId, requireNotNull(input.categoria),
            input.descripcion.trim(), input.referencia.trim(), input.consentimiento, input.notaVoz,
            null, EstadoSincronizacion.PENDIENTE_LOCAL, input.origen, System.currentTimeMillis(),
            latitud = input.latitud, longitud = input.longitud,
        )
        dao.insertar(solicitud.toEntity())
        val stored = checkNotNull(dao.porOperacion(operationId)).toDomain()
        check(stored.propietarioId == solicitud.propietarioId && stored.categoria == solicitud.categoria &&
            stored.descripcion == solicitud.descripcion && stored.referencia == solicitud.referencia &&
            stored.notaVoz == solicitud.notaVoz && stored.consentimiento == solicitud.consentimiento &&
            stored.origen == solicitud.origen && stored.latitud == solicitud.latitud && stored.longitud == solicitud.longitud) { "La operación ya existe con otros datos" }
        return stored
    }

    override suspend fun cancelar(id: String) {
        val solicitud = checkNotNull(dao.porId(id)).toDomain()
        check(solicitud.propietarioId == ownerId)
        check(solicitud.puedeCancelar)
        check(solicitud.estadoServidor == null || (solicitud.origen == OrigenSolicitud.DEMO &&
            solicitud.sincronizacion == EstadoSincronizacion.SIMULADA)) { "Requiere confirmación del servidor" }
        check(dao.cancelar(id) == 1)
    }

    override suspend fun finalizar(id: String) {
        check(dao.porId(id)?.propietarioId == ownerId)
        check(dao.finalizarDemo(id) == 1)
    }
}
