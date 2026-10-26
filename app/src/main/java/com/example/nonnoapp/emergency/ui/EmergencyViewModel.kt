package com.example.nonnoapp.emergency.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nonnoapp.emergency.EmergencyContainer
import com.example.nonnoapp.emergency.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.util.UUID

// ── UI state data classes ──────────────────────────────────────────────────────

data class EmergencyUiState(
    val contacts: List<ContactoEmergencia> = emptyList(),
    val groups: List<GrupoContacto> = emptyList(),
    val primaryContact: ContactoEmergencia? = null,
    val configuration: ConfiguracionAlerta? = null,
    val history: List<AlertaLocal> = emptyList(),
    val alertState: EstadoAlerta = EstadoAlerta(),
    val lineState: EstadoLineas = EstadoLineas(),
    val isDemonstration: Boolean = true,
    val feedback: String? = null,
    val isActivating: Boolean = false,
    val isLoaded: Boolean = false,
    val officialNumbers: List<NumeroOficial> = emptyList(),
)

/** Which screen / section is shown inside the emergency flow. */
enum class EmergencySection {
    HOME, CONTACTS, ADD_CONTACT, CONFIG, HISTORY, ALERT_DETAIL,
}

/**
 * Central ViewModel for the Emergency module. Collects all repository and engine
 * flows, and exposes deterministic actions that the composables invoke.
 *
 * It consumes exclusively the interfaces from `domain/` and the
 * `EmergencyContainer`; no direct fake imports outside initialisation.
 */
class EmergencyViewModel(
    private val container: EmergencyContainer,
    private val externalScope: kotlinx.coroutines.CoroutineScope? = null,
) : ViewModel() {

    private val scope: kotlinx.coroutines.CoroutineScope
        get() = externalScope ?: viewModelScope

    private val repo = container.repository
    private val engine = container.alertEngine
    private val lineProvider = container.simLineProvider
    val callHelper = container.callHelper

    // ── Observable state ────────────────────────────────────────────────────

    private val _feedback = MutableStateFlow<String?>(null)
    private val _isActivating = MutableStateFlow(false)
    private val _resolution = MutableStateFlow<EmergencySection?>(null)
    val resolution = _resolution.asStateFlow()
    private val _smsPermissionRequired = MutableStateFlow(false)
    val smsPermissionRequired = _smsPermissionRequired.asStateFlow()

    val uiState: StateFlow<EmergencyUiState> = combine(
        repo.contacts,
        repo.groups,
        repo.primaryContact,
        repo.configuration,
        repo.history,
    ) { contacts, groups, primary, config, history ->
        EmergencyUiState(
            contacts = contacts,
            groups = groups,
            primaryContact = primary,
            configuration = config,
            history = history,
            isLoaded = true,
            officialNumbers = callHelper.officialNumbers,
        )
    }.combine(engine.state) { base, alertState ->
        base.copy(alertState = alertState, isDemonstration = alertState.demostracion)
    }.combine(lineProvider.state) { base, lineState ->
        base.copy(lineState = lineState)
    }.combine(_feedback) { base, fb ->
        base.copy(feedback = fb)
    }.combine(_isActivating) { base, activating ->
        base.copy(isActivating = activating)
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), EmergencyUiState(isDemonstration = container.demonstration))

    init { refreshLines() }

    fun refreshLines() { operation { lineProvider.refresh() } }
    fun consumeResolution() { _resolution.value = null }
    fun consumePermissionRequest() { _smsPermissionRequired.value = false }

    private fun operation(block: suspend () -> Unit) = scope.launch {
        try { block() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { _feedback.value = "No se pudo completar la operación local. Inténtalo de nuevo." }
    }

    // ── Actions ─────────────────────────────────────────────────────────────

    fun clearFeedback() { _feedback.value = null }

    // ── Contacts ────────────────────────────────────────────────────────────

    fun saveContact(nombre: String, telefono: String, seleccionado: Boolean, existingId: String? = null) {
        operation {
            val id = existingId ?: UUID.randomUUID().toString()
            val result = repo.saveContact(ContactoEmergencia(id, nombre.trim(), telefono.trim(), seleccionado))
            if (result is ResultadoEdicion.Rechazado) _feedback.value = result.motivo
            else _feedback.value = "Contacto guardado"
        }
    }

    fun deleteContact(contactId: String) {
        operation {
            val result = repo.deleteContact(contactId)
            if (result is ResultadoEdicion.Rechazado) _feedback.value = result.motivo
            else _feedback.value = "Contacto eliminado"
        }
    }

    fun setPrimaryContact(contactId: String?) {
        operation {
            val result = repo.setPrimaryContact(contactId)
            if (result is ResultadoEdicion.Rechazado) _feedback.value = result.motivo
        }
    }

    // ── Groups ──────────────────────────────────────────────────────────────

    fun saveGroup(nombre: String, contactIds: Set<String>, seleccionado: Boolean, existingId: String? = null) {
        operation {
            val id = existingId ?: UUID.randomUUID().toString()
            val result = repo.saveGroup(GrupoContacto(id, nombre.trim(), contactIds, seleccionado))
            if (result is ResultadoEdicion.Rechazado) _feedback.value = result.motivo
            else _feedback.value = "Grupo guardado"
        }
    }

    fun deleteGroup(groupId: String) {
        operation {
            val result = repo.deleteGroup(groupId)
            if (result is ResultadoEdicion.Rechazado) _feedback.value = result.motivo
            else _feedback.value = "Grupo eliminado"
        }
    }

    // ── Configuration ───────────────────────────────────────────────────────

    fun saveConfiguration(mensaje: String, domicilio: String, subscriptionId: Int? = null) {
        operation {
            val result = repo.saveConfiguration(ConfiguracionAlerta(mensaje.trim(), domicilio.trim(), subscriptionId))
            if (result is ResultadoEdicion.Rechazado) _feedback.value = result.motivo
            else _feedback.value = "Configuración guardada"
        }
    }

    // ── Alert activation ────────────────────────────────────────────────────

    fun activateAlert(origen: OrigenAlerta = OrigenAlerta.PANTALLA) {
        if (_isActivating.value) return
        _isActivating.value = true
        operation {
            try {
                when (val result = engine.activate(origen)) {
                    is ResultadoActivacion.Iniciada -> _feedback.value = "Alerta iniciada. Revisa el estado de cada destinatario."
                    is ResultadoActivacion.Rechazada -> {
                        _feedback.value = describeFault(result.fallo)
                        if (result.fallo is FalloValidacion.FaltaConfiguracion) {
                            _resolution.value = if (MotivoConfiguracion.SIN_DESTINATARIOS in result.fallo.motivos)
                                EmergencySection.CONTACTS else EmergencySection.CONFIG
                        } else if (result.fallo is FalloValidacion.FaltaPermiso) {
                            _resolution.value = EmergencySection.HOME
                            _smsPermissionRequired.value = true
                        } else if (result.fallo is FalloValidacion.SinLinea) {
                            _resolution.value = EmergencySection.CONFIG
                        }
                    }
                }
            } finally { _isActivating.value = false }
        }
    }

    fun retryFailed(alertaId: String) {
        if (_isActivating.value) return
        _isActivating.value = true
        operation {
            try {
                when (val result = engine.retryFailed(alertaId)) {
                    is ResultadoActivacion.Iniciada -> _feedback.value = "Reintentando envío…"
                    is ResultadoActivacion.Rechazada -> _feedback.value = describeFault(result.fallo)
                }
            } finally { _isActivating.value = false }
        }
    }

    fun dialPrimaryContact() {
        val phone = uiState.value.primaryContact?.telefono
        if (phone.isNullOrBlank()) {
            _feedback.value = "No hay contacto principal configurado."
            return
        }
        when (val r = callHelper.dial(phone)) {
            is ResultadoLlamada.Simulada -> _feedback.value = "Llamada simulada a ${r.telefono}"
            is ResultadoLlamada.MarcadorAbierto -> { /* The dialer was opened */ }
            is ResultadoLlamada.NoDisponible -> _feedback.value = r.motivo
        }
    }

    fun dialOfficial(numeroId: String) {
        when (val r = callHelper.dialOfficial(numeroId)) {
            is ResultadoLlamada.Simulada -> _feedback.value = "Llamada simulada a ${r.telefono}"
            is ResultadoLlamada.MarcadorAbierto -> { /* The dialer was opened */ }
            is ResultadoLlamada.NoDisponible -> _feedback.value = r.motivo
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private fun describeFault(fallo: FalloValidacion): String = when (fallo) {
        is FalloValidacion.FaltaConfiguracion -> {
            val reasons = fallo.motivos.joinToString(", ") {
                when (it) {
                    MotivoConfiguracion.MENSAJE_VACIO -> "mensaje"
                    MotivoConfiguracion.DOMICILIO_VACIO -> "domicilio"
                    MotivoConfiguracion.SIN_DESTINATARIOS -> "destinatarios"
                }
            }
            "Falta configuración: $reasons"
        }
        is FalloValidacion.FaltaPermiso -> "Se requiere permiso: ${fallo.permiso}"
        is FalloValidacion.SinLinea -> "Línea SMS no disponible"
        is FalloValidacion.AlertaYaActiva -> "Ya hay una alerta activa"
        is FalloValidacion.AlertaNoEncontrada -> "La alerta ya no existe"
        is FalloValidacion.SinDestinatariosFallidos -> "No hay envíos fallidos para reintentar"
    }
}
