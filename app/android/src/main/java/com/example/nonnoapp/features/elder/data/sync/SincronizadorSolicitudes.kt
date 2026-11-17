package com.example.nonnoapp.features.elder.data.sync

import com.example.nonnoapp.features.elder.domain.EstadoSincronizacion
import com.example.nonnoapp.features.elder.domain.OrigenSolicitud
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SincronizadorSolicitudes(
    private val store: SyncStore,
    private val remoto: SolicitudesRemotas,
    private val sesiones: ProveedorSesion,
    private val audioDir: File,
) {
    private val mutex = Mutex()

    suspend fun ejecutar(owner: String): ResultadoSync = mutex.withLock {
        var enviadas = 0
        var retry = false
        val lote = store.pendientes(owner, 20)
        for (solicitud in lote) {
            if (
                solicitud.origen != OrigenSolicitud.LOCAL ||
                    solicitud.esHistorial ||
                    solicitud.serverId != null
            )
                continue
            val sesion =
                sesiones.actual()?.takeIf { it.usuarioId == owner && it.token.isNotBlank() }
                    ?: return@withLock ResultadoSync(enviadas, retry, true)
            if (!store.reclamar(solicitud)) continue
            try {

                val existente = remoto.porOperacion(sesion, solicitud.operationId)
                val respuesta =
                    existente
                        ?: run {
                            var audioId = solicitud.audioRemotoId
                            if (audioId == null && solicitud.notaVoz != null) {
                                val nombre = solicitud.notaVoz.archivo
                                if (!nombre.matches(Regex("[A-Za-z0-9_-]+\\.m4a")))
                                    throw FalloRemoto(TipoFalloRemoto.VALIDACION)
                                val file = File(audioDir, nombre)
                                if (!file.isFile || file.length() !in 1..5L * 1024 * 1024)
                                    throw FalloRemoto(TipoFalloRemoto.VALIDACION)
                                audioId =
                                    remoto.subirAudio(
                                        sesion,
                                        solicitud.operationId + "-audio",
                                        file,
                                    )
                                store.audioSubido(solicitud, audioId)
                            }
                            if (sesiones.actual()?.usuarioId != owner)
                                throw FalloRemoto(TipoFalloRemoto.SESION)
                            remoto.crear(sesion, solicitud, audioId)
                        }
                if (
                    respuesta.propietarioId != owner ||
                        respuesta.operationId != solicitud.operationId ||
                        respuesta.id.isBlank() ||
                        respuesta.categoria != solicitud.categoria ||
                        respuesta.descripcion != solicitud.descripcion ||
                        respuesta.referencia != solicitud.referencia ||
                        respuesta.consentimiento != solicitud.consentimiento
                )
                    throw FalloRemoto(TipoFalloRemoto.VALIDACION)
                store.confirmar(solicitud, respuesta)
                enviadas++
            } catch (e: CancellationException) {
                throw e
            } catch (e: FalloRemoto) {
                val estado =
                    when (e.tipo) {
                        TipoFalloRemoto.SESION -> EstadoSincronizacion.REQUIERE_SESION
                        TipoFalloRemoto.VALIDACION,
                        TipoFalloRemoto.CONFLICTO -> EstadoSincronizacion.ERROR_VALIDACION
                        TipoFalloRemoto.TEMPORAL -> EstadoSincronizacion.ERROR_REINTENTABLE
                    }
                store.fallar(solicitud, estado)
                if (e.tipo == TipoFalloRemoto.SESION)
                    return@withLock ResultadoSync(enviadas, retry, true)
                if (e.tipo == TipoFalloRemoto.TEMPORAL) retry = true
            } catch (_: IOException) {
                store.fallar(solicitud, EstadoSincronizacion.ERROR_REINTENTABLE)
                retry = true
            }
        }
        ResultadoSync(enviadas, retry || lote.size == 20)
    }
}
