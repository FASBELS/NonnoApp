package com.example.nonnoapp.features.elder.data.remote

import com.example.nonnoapp.core.network.ApiEnvironment
import com.example.nonnoapp.features.elder.data.sync.FalloRemoto
import com.example.nonnoapp.features.elder.data.sync.SesionAdulto
import com.example.nonnoapp.features.elder.data.sync.SolicitudRemota
import com.example.nonnoapp.features.elder.data.sync.SolicitudesRemotas
import com.example.nonnoapp.features.elder.data.sync.TipoFalloRemoto
import com.example.nonnoapp.features.elder.domain.CategoriaAyuda
import com.example.nonnoapp.features.elder.domain.EstadoSolicitud
import com.example.nonnoapp.features.elder.domain.Solicitud
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

@androidx.annotation.Keep
data class SolicitudDto(
    val id: String?,
    val operationId: String?,
    val propietarioId: String?,
    val categoria: String?,
    val descripcion: String?,
    val referencia: String?,
    val consentimiento: Boolean?,
    val estado: String?,
    val creadaEn: Long?,
    val actualizadaEn: Long?,
    val audioId: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
) {
    fun domain(): SolicitudRemota =
        try {
            require(
                !id.isNullOrBlank() &&
                    !operationId.isNullOrBlank() &&
                    !propietarioId.isNullOrBlank(),
            )
            require(creadaEn != null && actualizadaEn != null && actualizadaEn >= creadaEn)
            SolicitudRemota(
                id!!,
                operationId!!,
                propietarioId!!,
                CategoriaAyuda.valueOf(requireNotNull(categoria)),
                descripcion.orEmpty(),
                requireNotNull(referencia),
                consentimiento == true,
                EstadoSolicitud.valueOf(requireNotNull(estado)),
                creadaEn,
                actualizadaEn,
                audioId,
                latitud,
                longitud,
            )
        } catch (_: IllegalArgumentException) {
            throw FalloRemoto(TipoFalloRemoto.VALIDACION)
        }
}

@androidx.annotation.Keep
data class CrearSolicitudDto(
    val operationId: String,
    val categoria: String,
    val descripcion: String,
    val referencia: String,
    val consentimiento: Boolean,
    val audioId: String?,
    val latitud: Double?,
    val longitud: Double?,
)

@androidx.annotation.Keep data class EstadoDto(val estado: String)

@androidx.annotation.Keep data class ArchivoDto(val id: String?)

interface SolicitudesApi {
    @GET("v1/solicitudes/por-operacion/{operationId}")
    suspend fun porOperacion(
        @Header("Authorization") auth: String,
        @Path("operationId") id: String,
    ): SolicitudDto

    @POST("v1/solicitudes")
    suspend fun crear(
        @Header("Authorization") auth: String,
        @Body body: CrearSolicitudDto,
    ): SolicitudDto

    @GET("v1/solicitudes/mias")
    suspend fun listar(@Header("Authorization") auth: String): List<SolicitudDto>

    @PATCH("v1/solicitudes/{id}/estado")
    suspend fun estado(
        @Header("Authorization") auth: String,
        @Path("id") id: String,
        @Body body: EstadoDto,
    ): SolicitudDto

    @Multipart
    @POST("v1/files/AUDIO")
    suspend fun subir(
        @Header("Authorization") auth: String,
        @Header("Idempotency-Key") key: String,
        @Part file: MultipartBody.Part,
    ): ArchivoDto

    @Streaming
    @GET("v1/files/{id}")
    suspend fun descargar(
        @Header("Authorization") auth: String,
        @Path("id") id: String,
    ): ResponseBody
}

class RetrofitSolicitudesRemotas(private val api: SolicitudesApi) : SolicitudesRemotas {
    companion object {
        fun crear(baseUrl: String, cliente: OkHttpClient): RetrofitSolicitudesRemotas {
            com.example.nonnoapp.core.network.ApiEnvironment.validate(baseUrl)
            require(baseUrl.endsWith('/')) { "La URL debe terminar en /" }
            return RetrofitSolicitudesRemotas(
                Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .client(cliente)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(SolicitudesApi::class.java),
            )
        }
    }

    private fun SesionAdulto.auth() = bearer(token)

    private fun bearer(token: String): String {
        if (token.isBlank() || token.any { it == '\r' || it == '\n' })
            throw FalloRemoto(TipoFalloRemoto.SESION)
        return "Bearer $token"
    }

    private suspend fun <T> peticion(action: suspend () -> T): T =
        try {
            action()
        } catch (e: HttpException) {
            throw FalloRemoto(
                when (e.code()) {
                    401,
                    403 -> TipoFalloRemoto.SESION
                    409 -> TipoFalloRemoto.CONFLICTO
                    408,
                    429 -> TipoFalloRemoto.TEMPORAL
                    in 500..599 -> TipoFalloRemoto.TEMPORAL
                    else -> TipoFalloRemoto.VALIDACION
                },
            )
        } catch (_: com.google.gson.JsonParseException) {
            throw FalloRemoto(TipoFalloRemoto.VALIDACION)
        }

    override suspend fun porOperacion(sesion: SesionAdulto, operationId: String): SolicitudRemota? =
        try {
            peticion {
                try {
                    api.porOperacion(sesion.auth(), operationId).domain()
                } catch (e: HttpException) {
                    if (e.code() == 404) null else throw e
                }
            }
        } catch (e: IOException) {
            throw e
        }

    override suspend fun crear(sesion: SesionAdulto, solicitud: Solicitud, audioId: String?) =
        peticion {
            api.crear(
                    sesion.auth(),
                    CrearSolicitudDto(
                        solicitud.operationId,
                        solicitud.categoria.name,
                        solicitud.descripcion,
                        solicitud.referencia,
                        solicitud.consentimiento,
                        audioId,
                        solicitud.latitud,
                        solicitud.longitud,
                    ),
                )
                .domain()
        }

    override suspend fun cambiarEstado(
        sesion: SesionAdulto,
        serverId: String,
        estado: EstadoSolicitud,
    ) = peticion {
        require(estado == EstadoSolicitud.CANCELADA || estado == EstadoSolicitud.FINALIZADA)
        api.estado(sesion.auth(), serverId, EstadoDto(estado.name)).domain()
    }

    override suspend fun listar(sesion: SesionAdulto) = peticion {
        api.listar(sesion.auth()).map { it.domain() }
    }

    override suspend fun subirAudio(
        sesion: SesionAdulto,
        operationId: String,
        archivo: File,
    ): String = peticion {
        val part =
            MultipartBody.Part.createFormData(
                "file",
                "nota.m4a",
                archivo.asRequestBody("audio/mp4".toMediaType()),
            )
        api.subir(sesion.auth(), operationId, part).id?.takeIf { it.isNotBlank() }
            ?: throw FalloRemoto(TipoFalloRemoto.VALIDACION)
    }

    override suspend fun descargarAudio(sesion: SesionAdulto, audioId: String, destino: File) =
        descargarAudioPrivado(sesion.token, audioId, destino)

    internal suspend fun descargarAudioPrivado(token: String, audioId: String, destino: File) =
        withContext(Dispatchers.IO) {
            peticion { api.descargar(bearer(token), audioId) }
                .use { body ->
                    val temporal = File(destino.parentFile, destino.name + ".part")
                    try {
                        body.byteStream().use { input ->
                            temporal.outputStream().use { output ->
                                val buffer = ByteArray(8192)
                                var total = 0L
                                while (true) {
                                    ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    total += n
                                    if (total > 5 * 1024 * 1024)
                                        throw FalloRemoto(TipoFalloRemoto.VALIDACION)
                                    output.write(buffer, 0, n)
                                }
                                if (total == 0L) throw FalloRemoto(TipoFalloRemoto.VALIDACION)
                            }
                        }
                        check(temporal.renameTo(destino))
                    } finally {
                        temporal.delete()
                    }
                }
        }
}
