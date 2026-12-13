package com.example.nonnoapp.features.emergency

import com.example.nonnoapp.features.emergency.data.OnlineAlertResult
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.domain.MotivoConfiguracion
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoActivacion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal data class AlertOutcome(
    val message: String,
    val accepted: Boolean = false,
    val fault: FalloValidacion? = null,
    val receivedIds: Set<String> = emptySet(),
    val startedOffline: Boolean = false,
)

// El widget y la pantalla comparten el bloqueo, el intervalo y los acuses por contacto.
internal suspend fun EmergencyContainer.sendAlert(
    origin: OrigenAlerta,
    confirmedRecipients: Set<String>? = null,
    location: Pair<Double, Double>? = null,
    resumeOffline: Boolean = false,
): AlertOutcome {
    if (!alertMutex.tryLock()) return AlertOutcome("Ya hay un aviso en curso.")
    try {
        val remaining = remote.remainingSeconds()
        if ((confirmedRecipients == null || resumeOffline) && remaining > 0)
            return AlertOutcome("Puedes enviar otra alerta en $remaining s.")
        remote.loadCache()
        val offline = resumeOffline || (confirmedRecipients == null && !remote.hasAlertInternet())
        // Con internet, el primer SMS sale a la vez que la alerta online. Android 17 lo cede
        // a Mensajes, que usa RCS cuando ambos lo tienen. Solo si ya hay permiso: si falta,
        // se pide más adelante como antes. El resultado de este primer envío no se muestra.
        val parallelSms = !offline && confirmedRecipients == null && smsPermissionGranted()
        if (parallelSms) {
            when (alertEngine.activate(origin, emptySet())) {
                is ResultadoActivacion.Iniciada -> remote.recordActivation()
                is ResultadoActivacion.Rechazada -> Unit
            }
        }
        val received = confirmedRecipients ?: if (offline) emptySet() else when (val delivery = remote.activate(location)) {
            OnlineAlertResult.Received -> {
                remote.recordActivation()
                return AlertOutcome("Aviso enviado.", accepted = true)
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
            return AlertOutcome("Aviso enviado.", accepted = true)
        // Segundo SMS automático a quien no confirmó. Espera a que termine el primero.
        if (parallelSms) {
            withTimeoutOrNull(20_000) { alertEngine.state.first { it.alerta?.enProceso != true } }
        }
        return when (val result = alertEngine.activate(origin, received)) {
            is ResultadoActivacion.Iniciada -> {
                remote.recordActivation()
                if (offline && remote.contacts.value.identityRegistered) {
                    remote.scheduleOfflineBackup(result.alertaId)
                }
                AlertOutcome("Enviando aviso…", accepted = true)
            }
            // El primer SMS sigue en curso: no es un fallo para el adulto mayor.
            is ResultadoActivacion.Rechazada ->
                if (parallelSms && result.fallo is FalloValidacion.AlertaYaActiva)
                    AlertOutcome("Enviando aviso…", accepted = true)
                else AlertOutcome(describeFault(result.fallo), fault = result.fallo,
                    receivedIds = received, startedOffline = offline)
        }
    } finally {
        alertMutex.unlock()
    }
}

private suspend fun EmergencyContainer.smsPermissionGranted(): Boolean {
    simLineProvider.refresh()
    return simLineProvider.state.value.permisoSmsConcedido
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
                "Falta el permiso de SMS. Toca Preparar mi ayuda."
            is FalloValidacion.SinLinea ->
                "No se encontró la SIM. Llama a tu contacto."
            is FalloValidacion.AlertaYaActiva -> "Ya hay una alerta activa"
            is FalloValidacion.AlertaNoEncontrada -> "La alerta ya no existe"
            is FalloValidacion.SinDestinatariosFallidos -> "No hay envíos fallidos para reintentar"
        }
