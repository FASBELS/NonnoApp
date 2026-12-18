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
        // El SMS sale SIEMPRE junto con la alerta de la app, a todos los contactos, sin esperar
        // al servidor. Si no puede salir (permiso, SIM), la alerta de la app se envía igual.
        val smsFirst: ResultadoActivacion? =
            if (confirmedRecipients == null && !offline) alertEngine.activate(origin, emptySet()).also {
                if (it is ResultadoActivacion.Iniciada) remote.recordActivation()
            } else null
        val smsStarted = smsFirst is ResultadoActivacion.Iniciada
        val smsFault = (smsFirst as? ResultadoActivacion.Rechazada)?.fallo
        val received = confirmedRecipients ?: if (offline) emptySet() else when (val delivery = remote.activate(location)) {
            OnlineAlertResult.Received -> {
                remote.recordActivation()
                return when {
                    smsStarted -> AlertOutcome("Alerta recibida en la app de tus contactos. Enviando también SMS…", accepted = true)
                    smsFault != null -> AlertOutcome(
                        "Alerta recibida en la app de tus contactos. El SMS no salió: ${describeFault(smsFault)}",
                        accepted = true, fault = smsFault,
                    )
                    else -> AlertOutcome("Alerta recibida en la app de tus contactos.", accepted = true)
                }
            }
            OnlineAlertResult.AlreadyActive ->
                return if (smsStarted) AlertOutcome("Enviando SMS a tus contactos…", accepted = true)
                else AlertOutcome("Espera un minuto entre alertas.")
            OnlineAlertResult.SessionInvalid ->
                return if (smsStarted) AlertOutcome(
                    "Enviando SMS. Para la alerta en la app, vuelve a iniciar sesión.", accepted = true,
                ) else AlertOutcome("Vuelve a iniciar sesión para enviar el aviso.")
            is OnlineAlertResult.UseSms -> {
                if (delivery.receivedIds.isNotEmpty()) remote.recordActivation()
                delivery.receivedIds
            }
        }
        // El SMS ya salió a todos: no repetirlo para no duplicar mensajes.
        if (smsStarted) {
            return AlertOutcome(
                if (received.isEmpty()) "La app no confirmó la alerta. Enviando SMS a tus contactos…"
                else "La alerta llegó a algunos por la app. Enviando SMS a todos…",
                accepted = true,
            )
        }
        if (remote.hasAlertInternet()) remote.refreshForFallback()
        remote.checkSession()
        if (received.isNotEmpty() && remote.contacts.value.contacts.none { it.id !in received })
            return AlertOutcome("Alerta recibida en la app de tus contactos.", accepted = true)
        return when (val result = alertEngine.activate(origin, received)) {
            is ResultadoActivacion.Iniciada -> {
                remote.recordActivation()
                if (offline && remote.contacts.value.identityRegistered) {
                    remote.scheduleOfflineBackup(result.alertaId)
                }
                AlertOutcome(
                    if (offline) "Sin internet. Enviando SMS a tus contactos…" else "Enviando SMS a tus contactos…",
                    accepted = true,
                )
            }
            is ResultadoActivacion.Rechazada ->
                if (received.isNotEmpty()) AlertOutcome(
                    "La alerta llegó a algunos por la app, pero el SMS no salió: ${describeFault(result.fallo)}",
                    accepted = true, fault = result.fallo, receivedIds = received,
                )
                else AlertOutcome(
                    "No se pudo enviar el aviso. ${describeFault(result.fallo)}",
                    fault = result.fallo, receivedIds = received, startedOffline = offline,
                )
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
                "falta configurar: $reasons."
            }
            is FalloValidacion.FaltaPermiso ->
                "falta el permiso de SMS. Toca Preparar mi ayuda."
            is FalloValidacion.SinLinea ->
                "no se encontró una SIM disponible. Llama a tu contacto."
            is FalloValidacion.AlertaYaActiva -> "ya hay un SMS de alerta en curso."
            is FalloValidacion.AlertaNoEncontrada -> "La alerta ya no existe"
            is FalloValidacion.SinDestinatariosFallidos -> "No hay envíos fallidos para reintentar"
        }
