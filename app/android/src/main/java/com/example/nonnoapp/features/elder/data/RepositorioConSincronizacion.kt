package com.example.nonnoapp.features.elder.data

import android.media.MediaMetadataRetriever
import com.example.nonnoapp.features.elder.data.sync.FalloRemoto
import com.example.nonnoapp.features.elder.data.sync.ProveedorSesion
import com.example.nonnoapp.features.elder.data.sync.SolicitudRemota
import com.example.nonnoapp.features.elder.data.sync.SolicitudesRemotas
import com.example.nonnoapp.features.elder.data.sync.TipoFalloRemoto
import com.example.nonnoapp.features.elder.domain.EstadoSincronizacion
import com.example.nonnoapp.features.elder.domain.EstadoSolicitud
import com.example.nonnoapp.features.elder.domain.NotaVoz
import com.example.nonnoapp.features.elder.domain.NuevaSolicitud
import com.example.nonnoapp.features.elder.domain.OrigenSolicitud
import com.example.nonnoapp.features.elder.domain.Solicitud
import com.example.nonnoapp.features.elder.domain.SolicitudesRepository
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RepositorioConSincronizacion(
    private val local: LocalSolicitudesRepository,
    private val dao: SolicitudDao,
    private val owner: String,
    private val sesiones: ProveedorSesion,
    private val remoto: SolicitudesRemotas,
    private val programar: () -> Unit,
    private val audioDir: File? = null,
) : SolicitudesRepository {
    override fun observar(propietarioId: String) = local.observar(propietarioId)

    override suspend fun crear(input: NuevaSolicitud, operationId: String): Solicitud {
        val result = local.crear(input, operationId)
        if (result.origen == OrigenSolicitud.LOCAL) programar()
        return result
    }

    private fun sesion() =
        sesiones.actual()?.takeIf { it.usuarioId == owner && it.token.isNotBlank() }
            ?: throw FalloRemoto(TipoFalloRemoto.SESION)

    private suspend fun cambiar(id: String, estado: EstadoSolicitud) {
        val actual = checkNotNull(dao.porId(id)).toDomain()
        check(actual.propietarioId == owner)
        if (actual.serverId == null) {
            check(
                estado == EstadoSolicitud.CANCELADA &&
                    actual.sincronizacion != EstadoSincronizacion.EN_PROCESO,
            )
            local.cancelar(id)
            return
        }
        check(
            if (estado == EstadoSolicitud.FINALIZADA) actual.puedeFinalizar
            else actual.puedeCancelar,
        )
        val respuesta =
            try {
                remoto.cambiarEstado(sesion(), actual.serverId, estado)
            } catch (e: FalloRemoto) {
                if (e.tipo == TipoFalloRemoto.CONFLICTO) refrescar()
                throw e
            }
        validarRemota(respuesta)
        check(respuesta.id == actual.serverId && respuesta.operationId == actual.operationId)
        dao.confirmarRemota(
            id,
            owner,
            respuesta.id,
            respuesta.estado.name,
            "CONFIRMADA",
            respuesta.actualizadaEn,
        )
    }

    override suspend fun cancelar(id: String) = cambiar(id, EstadoSolicitud.CANCELADA)

    override suspend fun finalizar(id: String) = cambiar(id, EstadoSolicitud.FINALIZADA)

    override suspend fun recuperarAudio(id: String): NotaVoz? =
        withContext(Dispatchers.IO) {
            val solicitud = checkNotNull(dao.porId(id)).toDomain()
            check(solicitud.propietarioId == owner)
            val audioId = solicitud.audioRemotoId ?: return@withContext solicitud.notaVoz
            val dir = checkNotNull(audioDir)
            check(dir.exists() || dir.mkdirs())
            val target = File(dir, "remota_${UUID.nameUUIDFromBytes(audioId.toByteArray())}.m4a")
            if (!target.isFile) remoto.descargarAudio(sesion(), audioId, target)
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(target.absolutePath)
                val duracion =
                    retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0
                check(duracion in 1000..60_000)
                dao.audioLocal(id, owner, target.name, duracion)
                NotaVoz(target.name, duracion)
            } catch (e: Exception) {
                target.delete()
                throw e
            } finally {
                retriever.release()
            }
        }

    private fun validarRemota(r: SolicitudRemota) {
        if (r.propietarioId != owner) throw FalloRemoto(TipoFalloRemoto.VALIDACION)
    }

    override suspend fun refrescar() {
        val snapshot = sesion()
        remoto.listar(snapshot).forEach { r ->
            validarRemota(r)
            val existente = dao.porOperacion(r.operationId)
            if (existente != null) {
                check(existente.propietarioId == owner)
                dao.confirmarRemota(
                    existente.id,
                    owner,
                    r.id,
                    r.estado.name,
                    "CONFIRMADA",
                    r.actualizadaEn,
                )
            } else {
                dao.insertar(
                    Solicitud(
                            "remoto-${r.id}",
                            r.operationId,
                            owner,
                            r.categoria,
                            r.descripcion,
                            r.referencia,
                            r.consentimiento,
                            null,
                            r.estado,
                            EstadoSincronizacion.CONFIRMADA,
                            OrigenSolicitud.LOCAL,
                            r.creadaEn,
                            r.id,
                            r.audioId,
                            r.actualizadaEn,
                            latitud = r.latitud,
                            longitud = r.longitud,
                        )
                        .toEntity(),
                )
            }
        }
    }
}
