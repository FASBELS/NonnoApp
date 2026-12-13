package com.example.nonnoapp.features.emergency.domain

data class ContactoEmergencia(
    val id: String,
    val nombre: String,
    val telefono: String,
    val seleccionado: Boolean = false,
)

data class GrupoContacto(
    val id: String,
    val nombre: String,
    val contactoIds: Set<String> = emptySet(),
    val seleccionado: Boolean = false,
)

data class ConfiguracionAlerta(
    val mensaje: String,
    val referenciaDomicilio: String,
    val subscriptionId: Int? = null,
)

enum class OrigenAlerta {
    PANTALLA,
    WIDGET,
    PRUEBA,
}

enum class EstadoDestinatario {
    EN_PROCESO,
    // Nombre persistido en Room. SENT puede indicar solo aceptación por Mensajes en Android 17.
    ENVIADO,
    ERROR,
    ENTREGA_REPORTADA,
}

data class ResultadoDestinatario(
    val id: String,
    val nombre: String,
    val telefono: String,
    val estado: EstadoDestinatario = EstadoDestinatario.EN_PROCESO,
    val intento: Int = 1,
    val error: String? = null,
)

data class AlertaLocal(
    val id: String,
    val creadaEnEpochMillis: Long,
    val origen: OrigenAlerta,
    val mensaje: String,
    val referenciaDomicilio: String,
    val subscriptionId: Int?,
    val destinatarios: List<ResultadoDestinatario>,
) {
    val enProceso: Boolean
        get() = destinatarios.any { it.estado == EstadoDestinatario.EN_PROCESO }

    fun smsBody(): String = emergencySmsBody(mensaje, referenciaDomicilio)
}

internal fun ConfiguracionAlerta?.draftBody() = emergencySmsBody(
    this?.mensaje?.takeIf { it.isNotBlank() } ?: "Necesito ayuda. Por favor, llámame.",
    this?.referenciaDomicilio.orEmpty(),
)

internal fun emergencySmsBody(message: String, reference: String): String =
    com.example.nonnoapp.features.emergency.telephony.SMS_ALERT_HEADER +
        "\n" + message + if (reference.isBlank()) "" else "\nReferencia: $reference"

data class EstadoAlerta(val alerta: AlertaLocal? = null)

enum class MotivoConfiguracion {
    MENSAJE_VACIO,
    DOMICILIO_VACIO,
    SIN_DESTINATARIOS,
}

sealed interface FalloValidacion {
    data class FaltaConfiguracion(val motivos: Set<MotivoConfiguracion>) : FalloValidacion

    data class FaltaPermiso(val permiso: String) : FalloValidacion

    data class SinLinea(val subscriptionId: Int?) : FalloValidacion

    data class AlertaYaActiva(val alertaId: String) : FalloValidacion

    data class AlertaNoEncontrada(val alertaId: String) : FalloValidacion

    data object SinDestinatariosFallidos : FalloValidacion
}

sealed interface ResultadoActivacion {
    data class Iniciada(val alertaId: String) : ResultadoActivacion

    data class Rechazada(val fallo: FalloValidacion) : ResultadoActivacion
}

sealed interface ResultadoEdicion {
    data object Guardado : ResultadoEdicion

    data class Rechazado(val motivo: String) : ResultadoEdicion
}

data class SimLine(val subscriptionId: Int, val nombre: String, val predeterminada: Boolean)

data class EstadoLineas(
    val lineas: List<SimLine> = emptyList(),
    val permisoSmsConcedido: Boolean = false,
    val permisoLeerLineasConcedido: Boolean = false,
    val lineaPredeterminadaDisponible: Boolean = false,
    val motivo: String? = null,
)

data class NumeroOficial(val id: String, val nombre: String, val telefono: String)

sealed interface ResultadoLlamada {
    data object MarcadorAbierto : ResultadoLlamada

    data class NoDisponible(val motivo: String) : ResultadoLlamada
}
