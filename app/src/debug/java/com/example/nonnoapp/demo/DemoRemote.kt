package com.example.nonnoapp.demo

import android.content.Context
import com.example.nonnoapp.feature.adultomayor.data.sync.*
import com.example.nonnoapp.feature.adultomayor.domain.*
import com.google.gson.Gson
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A persistent in-device stand-in. No token, request or audio leaves the device. */
class DemoRemote(context: Context) : SolicitudesRemotas {
    private val prefs = context.getSharedPreferences("anthony_sync_fake_server", Context.MODE_PRIVATE)
    private val files = File(context.filesDir, "anthony_sync_demo/server").also { it.mkdirs() }
    private val gson = Gson()
    private fun key(s: SesionAdulto, operationId: String) = "request-${s.usuarioId}-$operationId"
    override suspend fun porOperacion(sesion: SesionAdulto, operationId: String): SolicitudRemota? =
        prefs.getString(key(sesion, operationId), null)?.let { gson.fromJson(it, SolicitudRemota::class.java) }
    override suspend fun crear(sesion: SesionAdulto, solicitud: Solicitud, audioId: String?): SolicitudRemota = withContext(Dispatchers.IO) {
        synchronized(prefs) {
            val k = key(sesion, solicitud.operationId)
            val previous = prefs.getString(k, null)
            if (previous != null) gson.fromJson(previous, SolicitudRemota::class.java)
            else SolicitudRemota(UUID.nameUUIDFromBytes(k.toByteArray()).toString(), solicitud.operationId, sesion.usuarioId,
                solicitud.categoria, solicitud.descripcion, solicitud.referencia, solicitud.consentimiento, EstadoSolicitud.PENDIENTE,
                System.currentTimeMillis(), System.currentTimeMillis(), audioId, solicitud.latitud, solicitud.longitud).also {
                check(prefs.edit().putString(k, gson.toJson(it)).commit())
            }
        }
    }
    override suspend fun subirAudio(sesion: SesionAdulto, operationId: String, archivo: File): String = withContext(Dispatchers.IO) {
        val id = UUID.nameUUIDFromBytes((sesion.usuarioId + operationId).toByteArray()).toString()
        val target = File(files, "$id.m4a")
        if (!target.exists()) archivo.copyTo(target)
        else if (!target.readBytes().contentEquals(archivo.readBytes())) throw FalloRemoto(TipoFalloRemoto.CONFLICTO)
        id
    }
    override suspend fun listar(sesion: SesionAdulto) = prefs.all.filterKeys { it.startsWith("request-${sesion.usuarioId}-") }
        .values.map { gson.fromJson(it as String, SolicitudRemota::class.java) }
    override suspend fun cambiarEstado(sesion: SesionAdulto, serverId: String, estado: EstadoSolicitud): SolicitudRemota = withContext(Dispatchers.IO) {
        synchronized(prefs) {
            val entry = prefs.all.filterKeys { it.startsWith("request-${sesion.usuarioId}-") }.entries.firstOrNull {
                gson.fromJson(it.value as String, SolicitudRemota::class.java).id == serverId
            } ?: throw FalloRemoto(TipoFalloRemoto.VALIDACION)
            val current = gson.fromJson(entry.value as String, SolicitudRemota::class.java)
            if (current.estado in listOf(EstadoSolicitud.CANCELADA, EstadoSolicitud.FINALIZADA) ||
                (estado == EstadoSolicitud.FINALIZADA && current.estado != EstadoSolicitud.ACEPTADA)) throw FalloRemoto(TipoFalloRemoto.CONFLICTO)
            current.copy(estado = estado, actualizadaEn = maxOf(System.currentTimeMillis(), current.actualizadaEn + 1)).also {
                check(prefs.edit().putString(entry.key, gson.toJson(it)).commit())
            }
        }
    }
    override suspend fun descargarAudio(sesion: SesionAdulto, audioId: String, destino: File) = withContext(Dispatchers.IO) {
        val valid = listar(sesion).any { it.audioId == audioId }
        if (!valid) throw FalloRemoto(TipoFalloRemoto.VALIDACION)
        UUID.fromString(audioId)
        File(files, "$audioId.m4a").copyTo(destino, overwrite = true); Unit
    }
}
