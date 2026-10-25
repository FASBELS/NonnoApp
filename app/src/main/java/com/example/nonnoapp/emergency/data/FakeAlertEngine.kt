package com.example.nonnoapp.emergency.data

import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.FakeSimLineProvider
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Deterministic UI simulation. Results change only through simulateRecipientResult(). */
class FakeAlertEngine(
    private val repository: FakeEmergencyRepository,
    private val lines: FakeSimLineProvider,
    private val now: () -> Long = System::currentTimeMillis,
) : AlertEngine {
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(EstadoAlerta(demostracion = true))
    override val state = mutable.asStateFlow()

    override suspend fun activate(origen: OrigenAlerta): ResultadoActivacion = mutex.withLock {
        activeFailure()?.let { return@withLock ResultadoActivacion.Rechazada(it) }
        val config = repository.configuration.value
        val groupIds = repository.groups.value.filter { it.seleccionado }.flatMap { it.contactoIds }.toSet()
        // Placeholder fixture comparison only; production phone normalization is still pending.
        val recipients = repository.contacts.value.filter { it.seleccionado || it.id in groupIds }
            .distinctBy { it.telefono.trim() }
        val missing = buildSet {
            if (config?.mensaje.isNullOrBlank()) add(MotivoConfiguracion.MENSAJE_VACIO)
            if (config?.referenciaDomicilio.isNullOrBlank()) add(MotivoConfiguracion.DOMICILIO_VACIO)
            if (recipients.isEmpty()) add(MotivoConfiguracion.SIN_DESTINATARIOS)
        }
        if (missing.isNotEmpty()) {
            return@withLock ResultadoActivacion.Rechazada(FalloValidacion.FaltaConfiguracion(missing))
        }
        val configured = requireNotNull(config)
        lineFailure(configured.subscriptionId)?.let { return@withLock ResultadoActivacion.Rechazada(it) }
        val alert = AlertaLocal(
            id = UUID.randomUUID().toString(), creadaEnEpochMillis = now(), origen = origen,
            mensaje = configured.mensaje, referenciaDomicilio = configured.referenciaDomicilio,
            subscriptionId = configured.subscriptionId,
            destinatarios = recipients.map { ResultadoDestinatario(it.id, it.nombre, it.telefono) },
        )
        publish(alert)
        ResultadoActivacion.Iniciada(alert.id)
    }

    override suspend fun retryFailed(alertaId: String): ResultadoActivacion = mutex.withLock {
        activeFailure()?.let { return@withLock ResultadoActivacion.Rechazada(it) }
        val previous = repository.history.value.find { it.id == alertaId }
            ?: return@withLock ResultadoActivacion.Rechazada(FalloValidacion.AlertaNoEncontrada(alertaId))
        if (previous.destinatarios.none { it.estado == EstadoDestinatario.ERROR }) {
            return@withLock ResultadoActivacion.Rechazada(FalloValidacion.SinDestinatariosFallidos)
        }
        lineFailure(previous.subscriptionId)?.let { return@withLock ResultadoActivacion.Rechazada(it) }
        publish(previous.copy(destinatarios = previous.destinatarios.map {
            if (it.estado == EstadoDestinatario.ERROR) {
                it.copy(estado = EstadoDestinatario.EN_PROCESO, intento = it.intento + 1, error = null)
            } else it
        }))
        ResultadoActivacion.Iniciada(alertaId)
    }

    /** Fake-only scenario control. No SmsManager, receiver, timer, network or delivery claim. */
    suspend fun simulateRecipientResult(
        destinatarioId: String,
        estado: EstadoDestinatario,
        error: String? = null,
    ) = mutex.withLock {
        val alert = requireNotNull(mutable.value.alerta) { "Activa primero una alerta ficticia." }
        require(estado != EstadoDestinatario.EN_PROCESO) { "Usa retryFailed para iniciar otro intento." }
        val recipient = requireNotNull(alert.destinatarios.find { it.id == destinatarioId })
        require(recipient.estado == EstadoDestinatario.EN_PROCESO ||
            (recipient.estado == EstadoDestinatario.ENVIADO && estado == EstadoDestinatario.ENTREGA_REPORTADA))
        publish(alert.copy(destinatarios = alert.destinatarios.map {
            if (it.id == destinatarioId) it.copy(estado = estado,
                error = if (estado == EstadoDestinatario.ERROR) error ?: "Error simulado." else null) else it
        }))
    }

    private fun activeFailure(): FalloValidacion.AlertaYaActiva? = mutable.value.alerta
        ?.takeIf { it.enProceso }?.let { FalloValidacion.AlertaYaActiva(it.id) }

    private fun lineFailure(subscriptionId: Int?): FalloValidacion? {
        val available = lines.state.value
        if (!available.permisoSmsConcedido) return FalloValidacion.FaltaPermiso("android.permission.SEND_SMS")
        val found = if (subscriptionId == null) available.lineaPredeterminadaDisponible
            else available.lineas.any { it.subscriptionId == subscriptionId }
        return if (found) null else FalloValidacion.SinLinea(subscriptionId)
    }

    private suspend fun publish(alert: AlertaLocal) {
        repository.record(alert)
        mutable.value = EstadoAlerta(alerta = alert, demostracion = true)
    }
}
