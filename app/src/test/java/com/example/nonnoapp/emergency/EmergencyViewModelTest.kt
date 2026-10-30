package com.example.nonnoapp.emergency

import com.example.nonnoapp.emergency.data.FakeAlertEngine
import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.FakeSimLineProvider
import com.example.nonnoapp.emergency.ui.EmergencyViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for EmergencyViewModel (Task U-18).
 * Tests all key behaviors of the ViewModel according to CONTRATO_INTERNO.md:
 * - Contact CRUD and primary selection
 * - Group CRUD and membership assignment
 * - Alert configuration (message, address, SIM)
 * - Activation initiation and validation failure handling
 * - Permission failure handling
 * - Retry logic for failed alerts
 * - Direct emergency call helpers
 */
class EmergencyViewModelTest {

    private lateinit var container: EmergencyContainer
    private lateinit var viewModel: EmergencyViewModel

    @Before
    fun setUp() {
        container = EmergencyContainer.fake()
        // Provide CoroutineScope(Dispatchers.Unconfined) so coroutines execute immediately in tests
        viewModel = EmergencyViewModel(container, externalScope = CoroutineScope(Dispatchers.Unconfined))
    }

    @Test
    fun initialStateHasDemonstrationTrueAndEmptyContacts() = runBlocking {
        val state = viewModel.uiState.first()
        assertTrue("Demonstration banner must be enabled in fake mode", state.isDemonstration)
        assertTrue("Initial contacts should be empty", state.contacts.isEmpty())
        assertTrue("Initial groups should be empty", state.groups.isEmpty())
        assertNull("Initial primary contact should be null", state.primaryContact)
    }

    @Test
    fun saveContactAddsContactAndEmitsFeedback() = runBlocking {
        viewModel.saveContact(
            nombre = "María Pérez",
            telefono = "+51987654321",
            seleccionado = true,
        )

        val state = viewModel.uiState.first()
        val saved = state.contacts.find { it.nombre == "María Pérez" }
        assertNotNull("Contact should be present in state", saved)
        assertEquals("+51987654321", saved?.telefono)
        assertTrue(saved?.seleccionado == true)
        assertEquals("Contacto guardado", state.feedback)
    }

    @Test
    fun deleteContactRemovesContactAndEmitsFeedback() = runBlocking {
        viewModel.saveContact(nombre = "Juan", telefono = "12345", seleccionado = true, existingId = "c1")
        assertEquals(1, viewModel.uiState.first().contacts.size)

        viewModel.deleteContact("c1")
        val state = viewModel.uiState.first()
        assertTrue("Contact list should be empty after deletion", state.contacts.isEmpty())
        assertEquals("Contacto eliminado", state.feedback)
    }

    @Test
    fun setPrimaryContactUpdatesPrimaryContact() = runBlocking {
        viewModel.saveContact(nombre = "Papá", telefono = "999111222", seleccionado = true, existingId = "c-papa")
        viewModel.setPrimaryContact("c-papa")

        val state = viewModel.uiState.first()
        assertEquals("c-papa", state.primaryContact?.id)
        assertEquals("Papá", state.primaryContact?.nombre)

        // Clear primary contact
        viewModel.setPrimaryContact(null)
        assertNull(viewModel.uiState.first().primaryContact)
    }

    @Test
    fun saveGroupCreatesGroupWithMembersAndEmitsFeedback() = runBlocking {
        viewModel.saveContact(nombre = "Hijo 1", telefono = "111", seleccionado = false, existingId = "h1")
        viewModel.saveContact(nombre = "Hijo 2", telefono = "222", seleccionado = false, existingId = "h2")

        viewModel.saveGroup(
            nombre = "Hijos",
            contactIds = setOf("h1", "h2"),
            seleccionado = true,
            existingId = "g-hijos",
        )

        val state = viewModel.uiState.first()
        val group = state.groups.find { it.id == "g-hijos" }
        assertNotNull(group)
        assertEquals("Hijos", group?.nombre)
        assertEquals(2, group?.contactoIds?.size)
        assertTrue(group?.contactoIds?.contains("h1") == true)
        assertTrue(group?.seleccionado == true)
        assertEquals("Grupo guardado", state.feedback)
    }

    @Test
    fun deleteGroupRemovesGroupWithoutDeletingContacts() = runBlocking {
        viewModel.saveContact(nombre = "Vecino", telefono = "333", seleccionado = true, existingId = "v1")
        viewModel.saveGroup(nombre = "Vecinos", contactIds = setOf("v1"), seleccionado = true, existingId = "g1")

        viewModel.deleteGroup("g1")

        val state = viewModel.uiState.first()
        assertTrue("Groups should be empty after delete", state.groups.isEmpty())
        assertEquals(1, state.contacts.size)
        assertEquals("Grupo eliminado", state.feedback)
    }

    @Test
    fun saveConfigurationUpdatesState() = runBlocking {
        viewModel.saveConfiguration(
            mensaje = "¡Auxilio, he sufrido una caída!",
            domicilio = "Av. Los Sauces 123, Dpto 401",
            subscriptionId = null,
        )

        val state = viewModel.uiState.first()
        val config = state.configuration
        assertNotNull(config)
        assertEquals("¡Auxilio, he sufrido una caída!", config?.mensaje)
        assertEquals("Av. Los Sauces 123, Dpto 401", config?.referenciaDomicilio)
        assertNull(config?.subscriptionId)
        assertEquals("Configuración guardada", state.feedback)
    }

    @Test
    fun activateAlertWithoutConfigurationEmitsFaultFeedback() = runBlocking {
        // No config and no contacts saved yet
        viewModel.activateAlert()

        val state = viewModel.uiState.first()
        assertNotNull(state.feedback)
        assertTrue(
            "Feedback should mention missing configuration",
            state.feedback?.contains("Falta configuración") == true,
        )
    }

    @Test
    fun activateAlertWithoutPermissionEmitsFaltaPermiso() = runBlocking {
        // Setup config and contact, but SIM provider default has permisoSmsConcedido = false
        viewModel.saveContact(nombre = "Auxilio", telefono = "999888777", seleccionado = true, existingId = "sms-contact")
        viewModel.saveGroup("Auxilio", setOf("sms-contact"), true)
        viewModel.saveConfiguration(mensaje = "Ayuda", domicilio = "Calle 1")

        viewModel.activateAlert()

        val state = viewModel.uiState.first()
        assertTrue(
            "Feedback should state permission required",
            state.feedback?.contains("Se requiere permiso: android.permission.SEND_SMS") == true,
        )
    }

    @Test
    fun activateAlertSuccessWhenConfigContactsAndPermissionGranted() = runBlocking {
        // Simulate SMS permission and default line available
        (container.simLineProvider as FakeSimLineProvider).simulate(
            EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true),
        )

        viewModel.saveContact(nombre = "Contacto Auxilio", telefono = "999888777", seleccionado = true, existingId = "sms-contact")
        viewModel.saveGroup("Auxilio", setOf("sms-contact"), true)
        viewModel.saveConfiguration(
            mensaje = "Necesito ayuda urgente",
            domicilio = "Calle Los Robles 456",
        )

        viewModel.activateAlert()

        val state = viewModel.uiState.first()
        assertEquals("Alerta iniciada. Revisa el estado de cada destinatario.", state.feedback)
        assertNotNull("Alert should be active", state.alertState.alerta)
        assertEquals("Necesito ayuda urgente", state.alertState.alerta?.mensaje)
    }

    @Test
    fun dialPrimaryContactCallsCallHelper() = runBlocking {
        // Without primary contact
        viewModel.dialPrimaryContact()
        assertEquals("No hay contacto principal configurado.", viewModel.uiState.first().feedback)

        // With primary contact
        viewModel.saveContact(nombre = "Hijo Mayor", telefono = "987654321", seleccionado = true, existingId = "p1")
        viewModel.setPrimaryContact("p1")

        viewModel.dialPrimaryContact()
        // In FakeCallHelper, calling a phone returns ResultadoLlamada.Simulada
        assertEquals("Llamada simulada a 987654321", viewModel.uiState.first().feedback)
    }

    @Test
    fun retryFailedWhenNoFailuresReportsSinDestinatariosFallidos() = runBlocking {
        // Grant permissions
        (container.simLineProvider as FakeSimLineProvider).simulate(
            EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true),
        )

        // Trigger alert with 1 contact
        viewModel.saveContact(nombre = "Contacto", telefono = "999888777", seleccionado = true, existingId = "c1")
        viewModel.saveGroup("Auxilio", setOf("c1"), true)
        viewModel.saveConfiguration(mensaje = "Alerta", domicilio = "Casa")
        viewModel.activateAlert()

        val alert = viewModel.uiState.first().alertState.alerta!!
        val recipient = alert.destinatarios.first()

        // Simulate successful delivery so the alert is no longer in progress
        (container.alertEngine as FakeAlertEngine).simulateRecipientResult(
            destinatarioId = recipient.id,
            estado = EstadoDestinatario.ENVIADO,
        )

        // Now retry on an alert that has no failed recipients
        viewModel.retryFailed(alert.id)

        val state = viewModel.uiState.first()
        assertEquals("No hay envíos fallidos para reintentar", state.feedback)
    }

    @Test
    fun retryFailedWhenThereIsErrorRetriesSuccessfully() = runBlocking {
        // Grant permissions
        (container.simLineProvider as FakeSimLineProvider).simulate(
            EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true),
        )

        viewModel.saveContact(nombre = "Contacto", telefono = "999888777", seleccionado = true, existingId = "c1")
        viewModel.saveGroup("Auxilio", setOf("c1"), true)
        viewModel.saveConfiguration(mensaje = "Alerta", domicilio = "Casa")
        viewModel.activateAlert()

        val alert = viewModel.uiState.first().alertState.alerta!!
        val recipient = alert.destinatarios.first()

        // Simulate error on recipient
        (container.alertEngine as FakeAlertEngine).simulateRecipientResult(
            destinatarioId = recipient.id,
            estado = EstadoDestinatario.ERROR,
            error = "Fallo de red",
        )

        // Retry failed
        viewModel.retryFailed(alert.id)

        val state = viewModel.uiState.first()
        assertEquals("Reintentando envío…", state.feedback)
    }
}
