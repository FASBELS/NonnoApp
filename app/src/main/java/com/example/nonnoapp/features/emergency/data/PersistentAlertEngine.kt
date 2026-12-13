package com.example.nonnoapp.features.emergency.data

import com.example.nonnoapp.features.emergency.domain.AlertEngine
import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.ConfiguracionAlerta
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.EstadoAlerta
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.domain.MotivoConfiguracion
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoActivacion
import com.example.nonnoapp.features.emergency.domain.ResultadoDestinatario
import com.example.nonnoapp.features.emergency.domain.SimLineProvider
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients
import com.example.nonnoapp.features.emergency.domain.normalizedSmsRecipients
import com.example.nonnoapp.features.emergency.telephony.SmsDispatch
import com.example.nonnoapp.features.emergency.telephony.SmsGateway
import com.example.nonnoapp.features.emergency.telephony.SmsReport
import com.example.nonnoapp.features.emergency.telephony.SmsReportKind
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class PersistentAlertEngine(
    private val store: AlertStore,
    private val gateway: SmsGateway,
    private val lines: SimLineProvider,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val callbackTimeoutMillis: Long = ALERT_INTERVAL_MS,
    private val syncedRecipients: () -> List<ContactoEmergencia>? = { null },
    private val syncedSettings: () -> EmergencySettings? = { null },
    private val retryDelayMillis: Long = RETRY_DELAY_MS,
) : AlertEngine {
    private val selectedId = MutableStateFlow<String?>(null)
    // Reintento automático único por destinatario: token -> envío original.
    private val pendingDispatches = java.util.concurrent.ConcurrentHashMap<String, SmsDispatch>()
    private val retryScheduled = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    override val state: StateFlow<EstadoAlerta> =
        combine(store.history, store.activeAlertId, selectedId) { history, active, selected ->
                EstadoAlerta(
                    history.find { it.id == (active ?: selected) } ?: history.firstOrNull(),
                )
            }
            .stateIn(scope, SharingStarted.Eagerly, EstadoAlerta())

    init {
        scope.launch {
            while (isActive) {
                store.expire(now())
                delay(15_000)
            }
        }
    }

    override suspend fun activate(origen: OrigenAlerta, confirmedRecipients: Set<String>): ResultadoActivacion {
        store.expire(now())
        store.activeAlertId.first()?.let {
            return ResultadoActivacion.Rechazada(FalloValidacion.AlertaYaActiva(it))
        }
        val setup = store.setup()
        val synced = syncedRecipients()
        val configuredSettings = syncedSettings()?.local(setup.configuration?.subscriptionId) ?: setup.configuration
        val config = if (synced == null) configuredSettings else ConfiguracionAlerta(
            configuredSettings?.mensaje?.takeIf { it.isNotBlank() } ?: "Necesito ayuda. Por favor, llámame.",
            configuredSettings?.referenciaDomicilio.orEmpty(),
            configuredSettings?.subscriptionId,
        )
        val recipients = synced?.filterNot { it.id in confirmedRecipients }?.normalizedSmsRecipients()
            ?: selectedEmergencyRecipients(setup.contacts, setup.groups).filterNot { it.id in confirmedRecipients }
        val missing = buildSet {
            if (config?.mensaje.isNullOrBlank()) add(MotivoConfiguracion.MENSAJE_VACIO)
            if (synced == null && config?.referenciaDomicilio.isNullOrBlank())
                add(MotivoConfiguracion.DOMICILIO_VACIO)
            if (recipients.isEmpty()) add(MotivoConfiguracion.SIN_DESTINATARIOS)
        }
        if (missing.isNotEmpty())
            return ResultadoActivacion.Rechazada(FalloValidacion.FaltaConfiguracion(missing))
        val configured = requireNotNull(config)
        val alert =
            AlertaLocal(
                UUID.randomUUID().toString(),
                now(),
                origen,
                configured.mensaje,
                configured.referenciaDomicilio,
                configured.subscriptionId,
                recipients.map { ResultadoDestinatario(it.id, it.nombre, it.telefono) },
            )
        return prepareAndDispatch(alert, retry = false)
    }

    override suspend fun retryFailed(alertaId: String): ResultadoActivacion {
        store.expire(now())
        store.activeAlertId.first()?.let {
            return ResultadoActivacion.Rechazada(FalloValidacion.AlertaYaActiva(it))
        }
        val old =
            store.find(alertaId)
                ?: return ResultadoActivacion.Rechazada(
                    FalloValidacion.AlertaNoEncontrada(alertaId),
                )
        if (old.destinatarios.none { it.estado == EstadoDestinatario.ERROR }) {
            return ResultadoActivacion.Rechazada(FalloValidacion.SinDestinatariosFallidos)
        }
        return prepareAndDispatch(
            old.copy(
                destinatarios =
                    old.destinatarios.map {
                        if (it.estado == EstadoDestinatario.ERROR)
                            it.copy(
                                estado = EstadoDestinatario.EN_PROCESO,
                                intento = it.intento + 1,
                                error = null,
                            )
                        else it
                    },
            ),
            retry = true,
        )
    }

    private suspend fun prepareAndDispatch(
        alert: AlertaLocal,
        retry: Boolean,
    ): ResultadoActivacion {
        lines.refresh()
        val available = lines.state.value
        if (!available.permisoSmsConcedido)
            return ResultadoActivacion.Rechazada(
                FalloValidacion.FaltaPermiso("android.permission.SEND_SMS"),
            )
        val present =
            if (alert.subscriptionId == null) available.lineaPredeterminadaDisponible
            else
                available.lineas.any { it.subscriptionId == alert.subscriptionId } ||
                    (!available.permisoLeerLineasConcedido &&
                        gateway.resolveSubscriptionId(null) == alert.subscriptionId &&
                        available.lineaPredeterminadaDisponible)
        if (!present)
            return ResultadoActivacion.Rechazada(FalloValidacion.SinLinea(alert.subscriptionId))
        val subscription: Int
        val parts: List<String>
        try {
            subscription =
                gateway.resolveSubscriptionId(alert.subscriptionId)
                    ?: return ResultadoActivacion.Rechazada(
                        FalloValidacion.SinLinea(alert.subscriptionId),
                    )
            parts =
                gateway.divideMessage(
                    alert.smsBody(),
                    subscription,
                )
            if (parts.isEmpty())
                return ResultadoActivacion.Rechazada(FalloValidacion.SinLinea(subscription))
        } catch (_: SecurityException) {
            return ResultadoActivacion.Rechazada(
                FalloValidacion.FaltaPermiso("android.permission.SEND_SMS"),
            )
        } catch (_: IllegalArgumentException) {
            return ResultadoActivacion.Rechazada(FalloValidacion.SinLinea(alert.subscriptionId))
        } catch (_: UnsupportedOperationException) {
            return ResultadoActivacion.Rechazada(FalloValidacion.SinLinea(alert.subscriptionId))
        }
        val dispatches =
            alert.destinatarios
                .filter { it.estado == EstadoDestinatario.EN_PROCESO }
                .map {
                    SmsDispatch(UUID.randomUUID().toString(), it.telefono, subscription, parts)
                }

        return withContext(NonCancellable) {
            val failure =
                store.reserve(
                    PreparedAlert(
                        alert.copy(subscriptionId = subscription),
                        dispatches,
                        now() + callbackTimeoutMillis,
                    ),
                    retry,
                )
            if (failure != null) ResultadoActivacion.Rechazada(failure)
            else {
                selectedId.value = alert.id
                val blocked = gateway.blockingReason()
                val sending = scope.launch {
                    dispatches.forEach { dispatch ->
                        launch sendSms@{
                            if (blocked != null) {
                                store.fail(dispatch.token, blocked)
                                return@sendSms
                            }
                            // Si Android cede el envío a Mensajes, repetirlo podría duplicarlo.
                            if (!gateway.delegatesSending()) pendingDispatches[dispatch.token] = dispatch
                            try {
                                gateway.send(dispatch)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                android.util.Log.w("NonnoSms", "Fallo al solicitar SMS: ${error.javaClass.simpleName}: ${error.message}")
                                val reason = when (error) {
                                    is SecurityException -> "El teléfono bloqueó el permiso SMS de NONNO."
                                    is IllegalArgumentException -> "Revisa el número del contacto y la SIM seleccionada."
                                    is UnsupportedOperationException -> "La línea no admite el envío de SMS."
                                    else -> "No se pudo solicitar el SMS. Revisa la línea y la cobertura."
                                }
                                store.fail(dispatch.token, reason)
                                return@sendSms
                            }
                            store.recordSubmission(dispatch.token)
                        }
                    }
                }
                // Mantener vivo el trabajo del widget hasta entregar las solicitudes a Android.
                if (alert.origen == OrigenAlerta.WIDGET) sending.join()
                ResultadoActivacion.Iniciada(alert.id)
            }
        }
    }

    internal suspend fun findAlert(id: String) = store.find(id)

    suspend fun report(value: SmsReport) {
        val dispatch = pendingDispatches[value.token]
        if (dispatch != null && value.kind == SmsReportKind.SENT && !value.success && value.retryable) {
            if (retryScheduled.add(value.token)) {
                logSms("Fallo de radio; un reintento automático en ${retryDelayMillis / 1000} s")
                scope.launch {
                    delay(retryDelayMillis)
                    pendingDispatches.remove(value.token)
                    try {
                        gateway.send(dispatch)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        store.fail(value.token, value.failure ?: "No se pudo reintentar el SMS. Llama a tu contacto.")
                    }
                }
            }
            // Las demás partes del primer intento esperan el resultado del reintento.
            return
        }
        if (value.kind == SmsReportKind.SENT && !value.success) pendingDispatches.remove(value.token)
        store.report(value)
    }
}


/** Espera antes del único reintento; cabe en el minuto de espera de la alerta. */
internal const val RETRY_DELAY_MS = 15_000L

private fun logSms(message: String) {
    runCatching { android.util.Log.i("NonnoSms", message) }
}
