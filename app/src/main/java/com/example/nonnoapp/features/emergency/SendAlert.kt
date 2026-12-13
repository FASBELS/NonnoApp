package com.example.nonnoapp.features.emergency

import com.example.nonnoapp.features.emergency.data.OnlineAlertResult
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.domain.MotivoConfiguracion
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoActivacion

internal data class AlertOutcome(
    val message: String,
    val accepted: Boolean = false,
    val fault: FalloValidacion? = null,
    val receivedIds: Set<String> = emptySet(),
)

// El widget y la pantalla comparten el bloqueo, el intervalo y los acuses por contacto.
internal suspend fun EmergencyContainer.sendAlert(
    origin: OrigenAlerta,
    confirmedRecipients: Set<String>? = null,
    location: Pair<Double, Double>? = null,
): AlertOutcome {
    if (!alertMutex.tryLock()) return AlertOutcome("Ya hay un aviso en curso.")
    try {
        val remaining = remote.remainingSeconds()
        if (confirmedRecipients == null && remaining > 0)
            return AlertOutcome("Puedes enviar otra alerta en $remaining s.")
        remote.loadCache()
        val received = confirmedRecipients ?: when (val delivery = remote.activate(location)) {
            OnlineAlertResult.Received -> {
                remote.recordActivation()
                return AlertOutcome("El aviso llegó a los celulares de tus contactos.", accepted = true)
            }
            OnlineAlertResult.AlreadyActive -> return AlertOutcome("Espera un minuto entre alertas.")
            OnlineAlertResult.SessionInvalid -> return AlertOutcome("Vuelve a iniciar sesión para enviar el aviso.")
            is OnlineAlertResult.UseSms -> {
                if (delivery.receivedIds.isNotEmpty()) remote.recordActivation()
                delivery.receivedIds
            }
        }
        if (remote.hasAlertInternet()) remote.refreshForFallback()
        remote.checkSession()
        if (received.isNotEmpty() && remote.contacts.value.contacts.none { it.id !in received })
            return AlertOutcome("El aviso llegó a tus contactos disponibles.", accepted = true)
        return when (val result = alertEngine.activate(origin, received)) {
            is ResultadoActivacion.Iniciada -> {
                remote.recordActivation()
                AlertOutcome("Envío SMS iniciado. Revisa el resultado en Emergencia.", accepted = true)
            }
            is ResultadoActivacion.Rechazada ->
                AlertOutcome(describeFault(result.fallo), fault = result.fallo, receivedIds = received)
        }
    } finally {
        alertMutex.unlock()
    }
}

internal fun describeFault(fallo: FalloValidacion): String =
        when (fallo) {
            is FalloValidacion.FaltaConfiguracion -> {
                val reasons =
                    fallo.motivos.joinToString(", ") {
                        when (it) {
                            MotivoConfiguracion.MENSAJE_VACIO -> "mensaje"
                            MotivoConfiguracion.DOMICILIO_VACIO -> "domicilio"
                            MotivoConfiguracion.SIN_DESTINATARIOS -> "destinatarios"
                        }
                    }
                "Falta configuración: $reasons"
            }
            is FalloValidacion.FaltaPermiso ->
                "Activa el permiso de SMS para enviar el aviso. Puedes hacerlo desde Emergencia."
            is FalloValidacion.SinLinea ->
                "Revisa que la SIM de este envío esté colocada y habilitada. Los reintentos conservan la línea original."
            is FalloValidacion.AlertaYaActiva -> "Ya hay una alerta activa"
            is FalloValidacion.AlertaNoEncontrada -> "La alerta ya no existe"
            is FalloValidacion.SinDestinatariosFallidos -> "No hay envíos fallidos para reintentar"
        }
