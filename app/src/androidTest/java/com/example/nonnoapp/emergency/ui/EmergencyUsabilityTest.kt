package com.example.nonnoapp.emergency.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.pressBack
import com.example.nonnoapp.emergency.EmergencyContainer
import com.example.nonnoapp.emergency.domain.*
import com.example.nonnoapp.emergency.telephony.FakeSimLineProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmergencyUsabilityTest {
    @get:Rule val compose = createComposeRule()

    private fun start(container: EmergencyContainer) {
        compose.setContent { EmergencyScreen(container) }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithContentDescription("Pedir ayuda por mensaje SMS, SOS").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun invalidPhoneKeepsTheDraftAndCanBeCorrected() {
        val container = EmergencyContainer.fake()
        start(container)
        compose.onNodeWithText("Preparar mi ayuda").performScrollTo().performClick()
        compose.onNodeWithText("Elegir personas").performScrollTo().performClick()
        compose.onNodeWithText("Agregar contacto").performClick()
        compose.onNodeWithText("Nombre completo").performTextInput("María")
        compose.onNodeWithText("Teléfono").performTextInput("123")
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText(contactPhoneError("123")!!).assertExists()
        compose.onNodeWithText("Teléfono").assertTextContains("123")
        assertTrue(runBlocking { container.repository.contacts.first().isEmpty() })
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Seguir editando").performClick()
        compose.onNodeWithText("Teléfono").assertTextContains("123")
        compose.onNodeWithText("Teléfono").performTextReplacement("987654321")
        compose.onNodeWithText("Guardar").performClick()
        compose.waitUntil(10_000) { runBlocking { container.repository.contacts.first().size == 1 } }
        compose.onNodeWithText("Nuevo contacto").assertDoesNotExist()
        assertEquals("María", runBlocking { container.repository.contacts.first().single().nombre })
        // The first saved person is proposed in a group, but receives nothing until confirmation.
        compose.onNodeWithText("Confirma quién recibirá tu aviso").assertExists()
        assertTrue(runBlocking { container.repository.groups.first().isEmpty() })
        compose.onNodeWithText("Nombre del grupo").assertDoesNotExist()
        compose.onNodeWithContentDescription("Incluir a María en el grupo").assertIsOn()
        compose.onNodeWithText("Confirmar personas").performClick()
        compose.waitUntil(10_000) { runBlocking { container.repository.groups.first().size == 1 } }

        assertEquals(setOf(container.repository.contacts.let { runBlocking { it.first().single().id } }),
            runBlocking { container.repository.groups.first().single().contactoIds })
        assertTrue(runBlocking { container.repository.history.first().isEmpty() })
        // Manual group editing still rejects a selected empty group.
        compose.onNodeWithText("Crear grupo").performClick()
        compose.onNodeWithText("Nombre del grupo").performTextInput("Vecinos")
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText("Selecciona al menos un contacto con SMS habilitado, o guarda el grupo sin seleccionarlo para SMS.").assertExists()
        assertEquals(1, runBlocking { container.repository.groups.first().size })
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Descartar cambios").performClick()
        compose.onNodeWithText("Contactos (1)").performClick()
        compose.onNodeWithText("Agregar contacto").performClick()
        compose.onNodeWithText("Nombre completo").performTextInput("Luis")
        compose.onNodeWithText("Teléfono").performTextInput("999888777")
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText("Confirma quién recibirá tu aviso").assertExists()
        compose.onNodeWithContentDescription("Incluir a María en el grupo").assertIsOn()
        compose.onNodeWithContentDescription("Incluir a Luis en el grupo").assertIsOn()
        compose.onNodeWithText("Confirmar personas").performClick()
        compose.waitUntil(10_000) { runBlocking { container.repository.groups.first().single().contactoIds.size == 2 } }
        assertEquals(1, runBlocking { container.repository.groups.first().size })
        assertEquals("Personas de confianza", runBlocking { container.repository.groups.first().single().nombre })
        assertTrue(runBlocking { container.repository.history.first().isEmpty() })
    }

    @Test fun sampleMessageIsAnExplicitDraftAndPhoneOptionsStartCollapsed() {
        val container = EmergencyContainer.fake()
        start(container)
        compose.onNodeWithText("Preparar mi ayuda").performScrollTo().performClick()
        compose.onNodeWithText("Preparar mensaje y domicilio").performScrollTo().performClick()
        compose.onNodeWithText("Escribe tu mensaje de ayuda").assertTextContains("")
        compose.onNodeWithText("Usar mensaje de ejemplo").performScrollTo().performClick()
        compose.onNodeWithText("Escribe tu mensaje de ayuda").assertTextContains("Necesito ayuda.", substring = true)
        assertNull(runBlocking { container.repository.configuration.first() })
        compose.onNodeWithText("Permitir elegir SIM (opcional)").assertDoesNotExist()
        compose.onNodeWithText("Volver").performClick()
        compose.onNodeWithText("Descartar cambios").performClick()
        assertNull(runBlocking { container.repository.configuration.first() })
        assertTrue(runBlocking { container.repository.history.first().isEmpty() })
    }

    @Test fun dailyScreenKeepsPreparationDetailsAndOfficialNumbersOutOfTheInitialView() {
        val container = EmergencyContainer.fake()
        start(container)
        compose.onNodeWithText("Pedir ayuda").assertIsDisplayed()
        compose.onNodeWithText("Preparar mi ayuda").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Comprobar configuración").assertDoesNotExist()
        compose.onNodeWithText("Línea SMS disponible").assertDoesNotExist()
        val official = container.callHelper.officialNumbers.first()
        compose.onNodeWithContentDescription("${official.nombre}: ${official.telefono}").assertDoesNotExist()
        compose.onNodeWithText("Servicios de emergencia").performScrollTo().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("${official.nombre}: ${official.telefono}"))
        compose.onNodeWithContentDescription("${official.nombre}: ${official.telefono}").assertIsDisplayed()
        assertTrue(runBlocking { container.repository.history.first().isEmpty() })
    }

    @Test fun backProtectsUnsavedConfigurationAndDiscardDoesNotSaveIt() {
        val container = EmergencyContainer.fake()
        start(container)
        compose.onNodeWithText("Preparar mi ayuda").performScrollTo().performClick()
        compose.onNodeWithText("Preparar mensaje y domicilio").performScrollTo().performClick()
        compose.onNodeWithText("Escribe tu mensaje de ayuda").performTextInput("Necesito ayuda")
        pressBack()
        if (compose.onAllNodesWithText("Seguir editando").fetchSemanticsNodes().isEmpty()) pressBack()
        compose.onNodeWithText("Seguir editando").performClick()
        compose.onNodeWithText("Escribe tu mensaje de ayuda").assertTextContains("Necesito ayuda")
        compose.onNodeWithText("Volver").performClick()
        compose.onNodeWithText("Descartar cambios").performClick()
        compose.onNodeWithText("Preparar mi ayuda").assertExists()
        compose.onNodeWithText("Volver").performScrollTo().performClick()
        compose.onNodeWithText("Pedir ayuda").assertExists()
        assertNull(runBlocking { container.repository.configuration.first() })
    }

    @Test fun rejectedWriteKeepsContactFieldsOpen() {
        val base = EmergencyContainer.fake()
        val repository = object : EmergencyRepository by base.repository {
            override suspend fun saveContact(contact: ContactoEmergencia): ResultadoEdicion =
                ResultadoEdicion.Rechazado("No se pudo guardar el contacto. Inténtalo de nuevo.")
        }
        val container = EmergencyContainer(repository, base.alertEngine, base.simLineProvider, base.callHelper, true)
        start(container)
        compose.onNodeWithText("Preparar mi ayuda").performScrollTo().performClick()
        compose.onNodeWithText("Elegir personas").performScrollTo().performClick()
        compose.onNodeWithText("Agregar contacto").performClick()
        compose.onNodeWithText("Nombre completo").performTextInput("María")
        compose.onNodeWithText("Teléfono").performTextInput("987654321")
        compose.onNodeWithText("Guardar").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("No se pudo guardar el contacto. Inténtalo de nuevo.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Nuevo contacto").assertExists()
        compose.onNodeWithText("Nombre completo").assertTextContains("María")
        compose.onNodeWithText("Teléfono").assertTextContains("987654321")
        assertTrue(runBlocking { repository.contacts.first().isEmpty() })
    }

    @Test fun configurationCheckAndHelpNeverActivateTheAlert() {
        val container = EmergencyContainer.fake()
        runBlocking {
            container.repository.saveContact(ContactoEmergencia("m", "María", "987654321", true))
            container.repository.saveGroup(GrupoContacto("g", "Familia", setOf("m"), true))
            container.repository.saveConfiguration(ConfiguracionAlerta("Ayuda", "Casa"))
        }
        (container.simLineProvider as FakeSimLineProvider).simulate(EstadoLineas(permisoSmsConcedido = true, lineaPredeterminadaDisponible = true))
        start(container)
        compose.onNodeWithText("Revisar mis datos").performScrollTo().performClick()
        compose.onNodeWithText("Comprobar sin enviar mensajes").performScrollTo().performClick()
        compose.onNodeWithText("Configuración completa. El envío depende de la señal y saldo o plan. No se enviaron SMS.").assertExists()
        assertTrue(runBlocking { container.repository.history.first().isEmpty() })
        assertNull(container.alertEngine.state.value.alerta)
        compose.onNodeWithText("Necesito ayuda para prepararlo").performScrollTo().performClick()
        compose.onNodeWithText("4. Pulsa Pedir ayuda cuando lo necesites").performScrollTo().assertIsDisplayed()
        assertTrue(runBlocking { container.repository.history.first().isEmpty() })
    }
}
