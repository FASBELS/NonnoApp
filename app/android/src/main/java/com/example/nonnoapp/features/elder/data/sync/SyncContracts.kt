package com.example.nonnoapp.features.elder.data.sync

import com.example.nonnoapp.features.elder.domain.CategoriaAyuda
import com.example.nonnoapp.features.elder.domain.EstadoSincronizacion
import com.example.nonnoapp.features.elder.domain.EstadoSolicitud
import com.example.nonnoapp.features.elder.domain.Solicitud
import java.io.File

data class SesionAdulto(val usuarioId: String, val token: String)

fun interface ProveedorSesion {
    fun actual(): SesionAdulto?
}

data class SolicitudRemota(
    val id: String,
    val operationId: String,
    val propietarioId: String,
    val categoria: CategoriaAyuda,
    val descripcion: String,
    val referencia: String,
    val consentimiento: Boolean,
    val estado: EstadoSolicitud,
    val creadaEn: Long,
    val actualizadaEn: Long,
    val audioId: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
)

interface SolicitudesRemotas {
    suspend fun porOperacion(sesion: SesionAdulto, operationId: String): SolicitudRemota?

    suspend fun crear(sesion: SesionAdulto, solicitud: Solicitud, audioId: String?): SolicitudRemota

    suspend fun subirAudio(sesion: SesionAdulto, operationId: String, archivo: File): String

    suspend fun cambiarEstado(
        sesion: SesionAdulto,
        serverId: String,
        estado: EstadoSolicitud,
    ): SolicitudRemota

    suspend fun listar(sesion: SesionAdulto): List<SolicitudRemota>

    suspend fun descargarAudio(sesion: SesionAdulto, audioId: String, destino: File)
}

enum class TipoFalloRemoto {
    SESION,
    VALIDACION,
    CONFLICTO,
    TEMPORAL,
}

class FalloRemoto(val tipo: TipoFalloRemoto) : Exception(tipo.name)

interface SyncStore {
    suspend fun pendientes(owner: String, limite: Int): List<Solicitud>

    suspend fun reclamar(solicitud: Solicitud): Boolean

    suspend fun audioSubido(solicitud: Solicitud, audioId: String)

    suspend fun confirmar(solicitud: Solicitud, remota: SolicitudRemota)

    suspend fun fallar(solicitud: Solicitud, estado: EstadoSincronizacion)
}

data class ResultadoSync(
    val enviadas: Int = 0,
    val reintentar: Boolean = false,
    val requiereSesion: Boolean = false,
)
