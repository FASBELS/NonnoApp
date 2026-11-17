package com.example.nonnoapp.features.elder.domain

enum class CategoriaAyuda {
    ALIMENTOS,
    MEDICINAS,
    SERVICIOS,
    COMPANIA,
    OTRO,
}

enum class EstadoSolicitud {
    PENDIENTE,
    ACEPTADA,
    FINALIZADA,
    CANCELADA,
}

enum class EstadoSincronizacion {
    PENDIENTE_LOCAL,
    CONFIRMADA,
    SIMULADA,
    EN_PROCESO,
    ERROR_REINTENTABLE,
    REQUIERE_SESION,
    ERROR_VALIDACION,
}

enum class OrigenSolicitud {
    LOCAL,
    DEMO,
}

data class NotaVoz(val archivo: String, val duracionMs: Long)

data class NuevaSolicitud(
    val propietarioId: String,
    val categoria: CategoriaAyuda?,
    val descripcion: String,
    val referencia: String,
    val consentimiento: Boolean,
    val notaVoz: NotaVoz? = null,
    val origen: OrigenSolicitud = OrigenSolicitud.LOCAL,
    val latitud: Double? = null,
    val longitud: Double? = null,
)

data class Solicitud(
    val id: String,
    val operationId: String,
    val propietarioId: String,
    val categoria: CategoriaAyuda,
    val descripcion: String,
    val referencia: String,
    val consentimiento: Boolean,
    val notaVoz: NotaVoz?,
    val estadoServidor: EstadoSolicitud?,
    val sincronizacion: EstadoSincronizacion,
    val origen: OrigenSolicitud,
    val creadaEn: Long,
    val serverId: String? = null,
    val audioRemotoId: String? = null,
    val actualizadaEn: Long = creadaEn,
    val errorSincronizacion: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
) {
    val puedeCancelar: Boolean
        get() =
            sincronizacion !in
                setOf(
                    EstadoSincronizacion.EN_PROCESO,
                    EstadoSincronizacion.ERROR_REINTENTABLE,
                    EstadoSincronizacion.REQUIERE_SESION,
                ) &&
                (estadoServidor == null ||
                    estadoServidor == EstadoSolicitud.PENDIENTE ||
                    estadoServidor == EstadoSolicitud.ACEPTADA)

    val puedeFinalizar: Boolean
        get() = estadoServidor == EstadoSolicitud.ACEPTADA

    val esHistorial: Boolean
        get() =
            estadoServidor == EstadoSolicitud.FINALIZADA ||
                estadoServidor == EstadoSolicitud.CANCELADA
}
