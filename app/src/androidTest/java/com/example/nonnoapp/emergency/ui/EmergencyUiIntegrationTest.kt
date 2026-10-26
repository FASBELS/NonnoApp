package com.example.nonnoapp.emergency.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.emergency.EmergencyContainer
import com.example.nonnoapp.emergency.data.PersistentAlertEngine
import com.example.nonnoapp.emergency.data.EmergencyDatabase
import com.example.nonnoapp.emergency.data.RoomEmergencyRepository
import com.example.nonnoapp.emergency.data.RoomAlertStore
import androidx.room.Room
import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmergencyUiIntegrationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun composeRoomAndGatewayWorkWithoutSessionAndKeepDataAfterLeavingScreen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val gateway = FakeSmsGateway()
        val lines = FakeSimLineProvider(EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true))
        val database = Room.inMemoryDatabaseBuilder(context, EmergencyDatabase::class.java).build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val container = EmergencyContainer(RoomEmergencyRepository(database),
            PersistentAlertEngine(RoomAlertStore(database), gateway, lines, scope, demonstration = true),
            lines, FakeCallHelper(PERU_EMERGENCY_NUMBERS), true)
        val id = "ui-test-${java.util.UUID.randomUUID()}"
        val visible = mutableStateOf(true)
        container.repository.saveContact(ContactoEmergencia(id, "Contacto de integración", "999111222", true))
        container.repository.saveGroup(GrupoContacto(id, "Grupo de integración", setOf(id), true))
        container.repository.saveConfiguration(ConfiguracionAlerta("Prueba de integración", "Referencia ficticia"))
        try {
            compose.setContent { if (visible.value) EmergencyScreen(container) }
            compose.waitUntil(15_000) { compose.onAllNodesWithContentDescription("Botón de pánico: enviar alerta de emergencia").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Botón de pánico: enviar alerta de emergencia").performScrollTo().performClick()
            compose.waitUntil(15_000) { gateway.dispatched.isNotEmpty() }
            assertEquals(1, gateway.dispatched.size)
            val request = gateway.dispatched.single()
            val engine = container.alertEngine as PersistentAlertEngine
            request.parts.indices.forEach { engine.report(SmsReport(request.token, it, SmsReportKind.SENT, true)) }
            compose.runOnIdle { visible.value = false }
            compose.waitForIdle()
            compose.runOnIdle { visible.value = true }
            compose.waitForIdle()
            assertEquals("Prueba de integración", container.repository.configuration.first()!!.mensaje)
            assertEquals(EstadoDestinatario.ENVIADO, container.repository.history.first().first().destinatarios.single().estado)
            container.callHelper.officialNumbers.forEach { number ->
                compose.onNodeWithText("${number.nombre}: ${number.telefono}").performScrollTo().assertIsDisplayed()
            }
        } finally {
            container.repository.deleteGroup(id)
            container.repository.deleteContact(id)
            scope.coroutineContext.job.cancelAndJoin()
            database.close()
        }
    }
}
