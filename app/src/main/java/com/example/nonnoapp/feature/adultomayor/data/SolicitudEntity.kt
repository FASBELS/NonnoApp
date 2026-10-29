package com.example.nonnoapp.feature.adultomayor.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import com.example.nonnoapp.feature.adultomayor.domain.*

@Entity(tableName = "solicitudes", indices = [Index(value = ["operationId"], unique = true)])
data class SolicitudEntity(
    @PrimaryKey val id: String,
    val operationId: String,
    val propietarioId: String,
    val categoria: String,
    val descripcion: String,
    val referencia: String,
    val consentimiento: Boolean,
    val audioArchivo: String?,
    val audioDuracionMs: Long?,
    val estadoServidor: String?,
    val sincronizacion: String,
    val origen: String,
    val creadaEn: Long,
    val serverId: String? = null,
    val audioRemotoId: String? = null,
    @ColumnInfo(defaultValue = "0") val actualizadaEn: Long = 0,
    val errorSincronizacion: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
) {
    fun toDomain() = Solicitud(
        id, operationId, propietarioId, CategoriaAyuda.valueOf(categoria), descripcion, referencia,
        consentimiento, audioArchivo?.let { NotaVoz(it, audioDuracionMs ?: 0) },
        estadoServidor?.let(EstadoSolicitud::valueOf), EstadoSincronizacion.valueOf(sincronizacion),
        OrigenSolicitud.valueOf(origen), creadaEn, serverId, audioRemotoId, actualizadaEn,
        errorSincronizacion, latitud, longitud,
    )
}

fun Solicitud.toEntity() = SolicitudEntity(
    id, operationId, propietarioId, categoria.name, descripcion, referencia, consentimiento,
    notaVoz?.archivo, notaVoz?.duracionMs, estadoServidor?.name, sincronizacion.name, origen.name, creadaEn,
    serverId, audioRemotoId, actualizadaEn, errorSincronizacion, latitud, longitud,
)
