package com.example.nonnoapp.features.emergency.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nonnoapp.features.emergency.EmergencyContainer
import com.example.nonnoapp.features.emergency.data.OnlineAlertResult
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.data.EmergencySettings
import com.example.nonnoapp.features.emergency.data.TrustedContacts
import com.example.nonnoapp.features.emergency.data.SentEmergencyAlert
import com.example.nonnoapp.features.emergency.domain.ConfiguracionAlerta
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import com.example.nonnoapp.features.emergency.domain.EstadoAlerta
import com.example.nonnoapp.features.emergency.domain.EstadoLineas
import com.example.nonnoapp.features.emergency.domain.FalloValidacion
import com.example.nonnoapp.features.emergency.domain.GrupoContacto
import com.example.nonnoapp.features.emergency.domain.MotivoConfiguracion
import com.example.nonnoapp.features.emergency.domain.NumeroOficial
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoActivacion
import com.example.nonnoapp.features.emergency.domain.ResultadoEdicion
import com.example.nonnoapp.features.emergency.domain.ResultadoLlamada
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

data class EmergencyUiState(
    val contacts: List<ContactoEmergencia> = emptyList(),
    val groups: List<GrupoContacto> = emptyList(),
    val primaryContact: ContactoEmergencia? = null,
    val configuration: ConfiguracionAlerta? = null,
    val alertState: EstadoAlerta = EstadoAlerta(),
    val lineState: EstadoLineas = EstadoLineas(),
    val feedback: String? = null,
    val isActivating: Boolean = false,
    val isLoaded: Boolean = false,
    val officialNumbers: List<NumeroOficial> = emptyList(),
    val trusted: TrustedContacts = TrustedContacts(),
    val latestSent: SentEmergencyAlert? = null,
)

enum class EmergencySection {
    CONFIG_MENU,
    MESSAGE,
    ADDRESS,
    PHONE,
    HOME,
    PREPARATION,
    CONTACTS,
    ADD_CONTACT,
    CONFIG,
    ALERT_DETAIL,
    HELP,
    SERVICES,
    LEGACY_CONTACTS,
}

class EmergencyViewModel(
    private val container: EmergencyContainer,
) : ViewModel() {

    private val repo = container.repository
    private val engine = container.alertEngine
    private val lineProvider = container.simLineProvider
    val callHelper = container.callHelper
    private val _contactEdit = MutableStateFlow<EmergencyEditState>(EmergencyEditState.Idle)
    val contactEdit = _contactEdit.asStateFlow()
    private val _groupEdit = MutableStateFlow<EmergencyEditState>(EmergencyEditState.Idle)
    val groupEdit = _groupEdit.asStateFlow()
    private val _configurationEdit = MutableStateFlow<EmergencyEditState>(EmergencyEditState.Idle)
    val configurationEdit = _configurationEdit.asStateFlow()
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()
    private val _configurationCheck = MutableStateFlow<String?>(null)
    val configurationCheck = _configurationCheck.asStateFlow()
    private val _checking = MutableStateFlow(false)
    val checking = _checking.asStateFlow()

    fun resetContactEdit() {
        if (_contactEdit.value != EmergencyEditState.Saving)
            _contactEdit.value = EmergencyEditState.Idle
    }

    fun resetGroupEdit() {
        if (_groupEdit.value != EmergencyEditState.Saving)
            _groupEdit.value = EmergencyEditState.Idle
    }

    fun resetConfigurationEdit() {
        if (_configurationEdit.value != EmergencyEditState.Saving)
            _configurationEdit.value = EmergencyEditState.Idle
    }

    fun dismissError() {
        _errorMessage.value = null
        _feedback.value = null
    }

    private fun reportError(message: String) {
        _errorMessage.value = message
        _feedback.value = message
    }

    private fun edit(
        state: MutableStateFlow<EmergencyEditState>,
        success: String,
        block: suspend () -> ResultadoEdicion,
    ) {
        if (state.value == EmergencyEditState.Saving) return
        state.value = EmergencyEditState.Saving
        _configurationCheck.value = null
        _errorMessage.value = null
        viewModelScope.launch {
            val result =
                try {
                    block()
                } catch (cancelled: CancellationException) {
                    state.value = EmergencyEditState.Idle
                    throw cancelled
                } catch (_: Exception) {
                    ResultadoEdicion.Rechazado(
                        "No se pudo guardar. Tus cambios siguen en el formulario. Inténtalo de nuevo.",
                    )
                }
            when (result) {
                ResultadoEdicion.Guardado -> {
                    state.value = EmergencyEditState.Saved
                    _feedback.value = success
                }
                is ResultadoEdicion.Rechazado -> {
                    state.value = EmergencyEditState.Error(result.motivo)
                    reportError(result.motivo)
                }
            }
        }
    }

    fun checkConfiguration() {
        if (_checking.value) return
        _checking.value = true
        viewModelScope.launch {
            try {
                lineProvider.refresh()
                val localConfig = repo.configuration.first()
                val trusted = container.remote.contacts.value
                val snapshot =
                    EmergencyUiState(
                        contacts = repo.contacts.first(),
                        groups = repo.groups.first(),
                        configuration = trusted.settings?.local(localConfig?.subscriptionId) ?: localConfig,
                        lineState = lineProvider.state.value,
                        trusted = trusted,
                    )
                val missing = snapshot.preparationSteps().filterNot { it.complete }
                _configurationCheck.value =
                    if (missing.isEmpty())
                        "Configuración completa. El envío depende de la señal y saldo o plan. No se enviaron SMS."
                    else
                        "Falta revisar: ${missing.joinToString { it.title.lowercase() }}. No se enviaron SMS."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _configurationCheck.value =
                    "No pudimos comprobar la configuración. Inténtalo de nuevo. No se enviaron SMS."
            } finally {
                _checking.value = false
            }
        }
    }

    private val _feedback = MutableStateFlow<String?>(null)
    private val _isActivating = MutableStateFlow(false)
    private val _resolution = MutableStateFlow<EmergencySection?>(null)
    val resolution = _resolution.asStateFlow()
    private val _smsPermissionRequired = MutableStateFlow(false)
    val smsPermissionRequired = _smsPermissionRequired.asStateFlow()
    private data class PendingSms(
        val origin: OrigenAlerta,
        val receivedIds: Set<String>,
        val location: Pair<Double, Double>?,
    )
    @Volatile private var pendingSms: PendingSms? = null

    val uiState: StateFlow<EmergencyUiState> =
        combine(
                repo.contacts,
                repo.groups,
                repo.primaryContact,
                repo.configuration,
            ) { contacts, groups, primary, config ->
                EmergencyUiState(
                    contacts = contacts,
                    groups = groups,
                    primaryContact = primary,
                    configuration = config,
                    isLoaded = true,
                    officialNumbers = callHelper.officialNumbers,
                )
            }
            .combine(engine.state) { base, alertState ->
                base.copy(alertState = alertState)
            }
            .combine(lineProvider.state) { base, lineState ->
                base.copy(lineState = lineState)
            }
            .combine(_feedback) { base, fb ->
                base.copy(feedback = fb)
            }
            .combine(_isActivating) { base, activating ->
                base.copy(isActivating = activating)
            }
            .combine(container.remote.contacts) { base, trusted ->
                base.copy(
                    trusted = trusted,
                    primaryContact = if (trusted.identityRegistered) trusted.primary else base.primaryContact,
                    configuration = trusted.settings?.local(base.configuration?.subscriptionId)
                        ?: base.configuration,
                )
            }
            .combine(container.remote.latestSent) { base, latest ->
                base.copy(latestSent = latest)
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                EmergencyUiState(),
            )

    init {
        refreshLines()
        viewModelScope.launch {
            while (isActive) {
                refreshLatestSent()
                delay(15_000)
            }
        }
        viewModelScope.launch {
            try {
                container.remote.loadCache()
                container.remote.refresh()
            } catch (_: java.io.IOException) {
                // The cached contacts remain available offline.
            }
        }
    }

    private suspend fun refreshLatestSent() {
        try {
            withTimeoutOrNull(3_000) { container.remote.refreshLatestSent() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: java.io.IOException) {
            // Keep the last known alert available when the server cannot be reached.
        }
    }

    fun refreshLines() {
        _configurationCheck.value = null
        operation { lineProvider.refresh() }
    }

    fun consumeResolution() {
        _resolution.value = null
    }

    fun consumePermissionRequest() {
        _smsPermissionRequired.value = false
    }

    private fun operation(scope: CoroutineScope = viewModelScope, block: suspend () -> Unit) = scope.launch {
        _errorMessage.value = null
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            reportError("No se pudo completar la operación local. Inténtalo de nuevo.")
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun saveContact(
        nombre: String,
        telefono: String,
        seleccionado: Boolean,
        existingId: String? = null,
    ) {
        edit(_contactEdit, "Contacto guardado") {
            val error =
                if (nombre.isBlank()) "Escribe el nombre del contacto."
                else contactPhoneError(telefono)
            if (error != null) ResultadoEdicion.Rechazado(error)
            else
                repo.saveContact(
                    ContactoEmergencia(
                        existingId ?: UUID.randomUUID().toString(),
                        nombre.trim(),
                        telefono.trim(),
                        seleccionado,
                    ),
                )
        }
    }

    fun deleteContact(contactId: String) {
        operation {
            val result = repo.deleteContact(contactId)
            if (result is ResultadoEdicion.Rechazado) reportError(result.motivo)
            else _feedback.value = "Contacto eliminado"
        }
    }

    fun setPrimaryContact(contactId: String?) {
        operation {
            val result = repo.setPrimaryContact(contactId)
            if (result is ResultadoEdicion.Rechazado) reportError(result.motivo)
        }
    }

    fun saveGroup(
        nombre: String,
        contactIds: Set<String>,
        seleccionado: Boolean,
        existingId: String? = null,
    ) {
        edit(_groupEdit, "Grupo guardado") {
            if (
                seleccionado &&
                    repo.contacts.first().none { it.id in contactIds && it.seleccionado }
            )
                ResultadoEdicion.Rechazado(
                    "Selecciona al menos un contacto con SMS habilitado. También puedes guardar el grupo sin seleccionarlo para SMS.",
                )
            else
                repo.saveGroup(
                    GrupoContacto(
                        existingId ?: UUID.randomUUID().toString(),
                        nombre.trim(),
                        contactIds,
                        seleccionado,
                    ),
                )
        }
    }

    fun deleteGroup(groupId: String) {
        operation {
            val result = repo.deleteGroup(groupId)
            if (result is ResultadoEdicion.Rechazado) reportError(result.motivo)
            else _feedback.value = "Grupo eliminado"
        }
    }

    fun saveConfiguration(mensaje: String, domicilio: String, subscriptionId: Int? = null) {
        edit(_configurationEdit, "Configuración guardada") {
            val next = EmergencySettings(mensaje.trim(), domicilio.trim())
            if (next.message.length > 320 || next.address.length > 220) {
                return@edit ResultadoEdicion.Rechazado("Usa hasta 320 caracteres para el mensaje y 220 para el domicilio.")
            }
            val current = uiState.value.configuration
            if (uiState.value.trusted.identityRegistered &&
                (next.message != current?.mensaje.orEmpty() || next.address != current?.referenciaDomicilio.orEmpty())
            ) {
                try {
                    container.remote.saveSettings(next)
                } catch (_: java.io.IOException) {
                    return@edit ResultadoEdicion.Rechazado("Conéctate a internet para guardar el mensaje y el domicilio.")
                }
            }
            repo.saveConfiguration(next.local(subscriptionId))
        }
    }

    fun activateAlert(
        origen: OrigenAlerta = OrigenAlerta.PANTALLA,
        location: Pair<Double, Double>? = null,
    ) = activate(origen, null, location)

    fun resumeSmsFallback() {
        val pending = pendingSms ?: return
        activate(pending.origin, pending.receivedIds, pending.location)
    }

    private fun activate(
        origen: OrigenAlerta,
        confirmedRecipients: Set<String>?,
        location: Pair<Double, Double>? = null,
    ) {
        if (_isActivating.value) return
        pendingSms = null
        _isActivating.value = true
        operation(EmergencyContainer.applicationScope) {
            if (!container.alertMutex.tryLock()) {
                reportError("Ya hay una alerta activa.")
                _isActivating.value = false
                return@operation
            }
            try {
                if (engine.state.value.alerta?.enProceso == true) {
                    reportError("Ya hay una alerta activa.")
                    return@operation
                }
                // Una alerta dura 1 hora: si ya salió por SMS a alguien, no se repite ni se duplica
                // al volver internet. Los envíos fallidos se reintentan con "Reintentar".
                val previous = engine.state.value.alerta
                if (confirmedRecipients == null && previous != null &&
                    System.currentTimeMillis() - previous.creadaEnEpochMillis in
                        0 until com.example.nonnoapp.features.emergency.data.EMERGENCY_ALERT_LIFETIME_MILLIS &&
                    previous.destinatarios.any {
                        it.estado == EstadoDestinatario.ENVIADO || it.estado == EstadoDestinatario.ENTREGA_REPORTADA
                    }
                ) {
                    reportError("Ya hay una alerta activa.")
                    return@operation
                }
                container.remote.loadCache()
                val receivedIds = confirmedRecipients ?: run {
                    when (val delivery = container.remote.activate(location)) {
                        OnlineAlertResult.Received -> {
                            _feedback.value = "El aviso llegó a los celulares de tus contactos."
                            return@operation
                        }
                        OnlineAlertResult.AlreadyActive -> {
                            reportError("Ya hay una alerta activa.")
                            return@operation
                        }
                        OnlineAlertResult.SessionInvalid -> {
                            reportError("Vuelve a iniciar sesión para enviar el aviso.")
                            return@operation
                        }
                        is OnlineAlertResult.UseSms -> delivery.receivedIds
                    }
                }
                if (container.remote.hasFastInternet()) container.remote.refreshForFallback()
                container.remote.checkSession()
                val currentContacts = container.remote.contacts.value.contacts
                if (receivedIds.isNotEmpty() && currentContacts.none { it.id !in receivedIds }) {
                    _feedback.value = "El aviso llegó a tus contactos disponibles."
                    return@operation
                }
                when (val result = engine.activate(origen, receivedIds)) {
                    is ResultadoActivacion.Iniciada ->
                        _feedback.value = "Alerta iniciada. Revisa el estado de cada destinatario."
                    is ResultadoActivacion.Rechazada -> {
                        reportError(describeFault(result.fallo))
                        if (result.fallo is FalloValidacion.FaltaConfiguracion) {
                            _resolution.value =
                                if (MotivoConfiguracion.SIN_DESTINATARIOS in result.fallo.motivos)
                                    EmergencySection.CONTACTS
                                else EmergencySection.CONFIG
                        } else if (result.fallo is FalloValidacion.FaltaPermiso) {
                            pendingSms = PendingSms(origen, receivedIds, location)
                            _resolution.value = EmergencySection.HOME
                            _smsPermissionRequired.value = true
                        } else if (result.fallo is FalloValidacion.SinLinea) {
                            _resolution.value = EmergencySection.CONFIG
                        }
                    }
                }
            } finally {
                container.alertMutex.unlock()
                _isActivating.value = false
                refreshLatestSent()
            }
        }
    }

    fun retryFailed(alertaId: String) {
        if (_isActivating.value) return
        _isActivating.value = true
        operation {
            try {
                when (val result = engine.retryFailed(alertaId)) {
                    is ResultadoActivacion.Iniciada -> _feedback.value = "Reintentando envío…"
                    is ResultadoActivacion.Rechazada -> {
                        reportError(describeFault(result.fallo))
                        _resolution.value =
                            when (result.fallo) {
                                is FalloValidacion.FaltaPermiso,
                                is FalloValidacion.SinLinea -> EmergencySection.CONFIG
                                else -> null
                            }
                    }
                }
            } finally {
                _isActivating.value = false
            }
        }
    }

    private var lastDialAt = 0L

    fun dialPrimaryContact(direct: Boolean = false) {
        // Evita dos llamadas seguidas por un doble toque en el widget.
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastDialAt < 3_000) return
        lastDialAt = now
        operation {
            container.remote.loadCache()
            fun primaryPhone(): String? {
                val roster = container.remote.contacts.value
                return if (roster.identityRegistered) roster.primary?.telefono else null
            }
            var phone = primaryPhone()
            if (phone.isNullOrBlank() && container.remote.hasInternet()) {
                // Sin copia guardada (p. ej. app recién abierta desde el widget): se pide al servidor.
                container.remote.refreshForFallback()
                phone = primaryPhone()
            }
            if (phone.isNullOrBlank()) phone = repo.primaryContact.first()?.telefono
            if (phone.isNullOrBlank()) {
                _feedback.value = "No hay contacto principal configurado."
                return@operation
            }
            val result = if (direct) callHelper.callPrimary(phone) else callHelper.dial(phone)
            if (result is ResultadoLlamada.NoDisponible) reportError(result.motivo)
        }
    }

    fun dialOfficial(numeroId: String) {
        when (val r = callHelper.dialOfficial(numeroId)) {
            is ResultadoLlamada.MarcadorAbierto -> {}
            is ResultadoLlamada.NoDisponible -> reportError(r.motivo)
        }
    }

    private fun describeFault(fallo: FalloValidacion): String =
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
}
