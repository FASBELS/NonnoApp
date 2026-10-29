package com.example.nonnoapp.feature.adultomayor

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.nonnoapp.demo.AdultoMayorDemoActivity
import org.junit.Rule
import org.junit.Test

class AdultoMayorFlowTest {
    @get:Rule val compose = createAndroidComposeRule<AdultoMayorDemoActivity>()

    @Test fun alimentosAbreGrabacionYPermiteElegirEscritura() {
        compose.onNodeWithTag("categoria_ALIMENTOS").performClick()
        compose.onNodeWithTag("microfono").assertExists()
        scrollTo("escribir_solicitud").performClick()
        scrollTo("campo_descripcion").assertExists()
        compose.onNodeWithTag("campo_referencia").assertDoesNotExist()
    }

    @Test fun formularioVacioNoAvanzaYExplicaAudioOTexto() {
        compose.onNodeWithTag("categoria_ALIMENTOS").performClick()
        scrollTo("guardar_solicitud").performClick()
        compose.onNodeWithText("Escribe qué necesitas o agrega una nota de voz.").assertExists()
        compose.onNodeWithTag("volver_inicio").assertDoesNotExist()
    }

    @Test fun envioDirectoExigeUbicacionSinPedirReferenciaEscrita() {
        compose.onNodeWithTag("categoria_ALIMENTOS").performClick()
        scrollTo("escribir_solicitud").performClick()
        scrollTo("campo_descripcion").performTextInput("Necesito ayuda para comprar frutas.")
        scrollTo("guardar_solicitud").performClick()
        scrollTo("consentimiento").assertExists()
        compose.onNodeWithText("Obtén la ubicación del dispositivo antes de enviar.").assertExists()
        compose.onNodeWithTag("campo_referencia").assertDoesNotExist()
        compose.onNodeWithTag("revision_lista").assertDoesNotExist()
        compose.onNodeWithTag("volver_inicio").assertDoesNotExist()
    }

    @Test fun agendaSeparaRecordatoriosDeSolicitudesYNoExponeControlesDePrueba() {
        compose.onNodeWithText("Estamos en modo de prueba").assertDoesNotExist()
        compose.onNodeWithText("Leer pantalla").assertDoesNotExist()
        compose.onNodeWithText("Leer avisos").assertDoesNotExist()
        compose.onNodeWithTag("abrir_agenda").performClick()
        compose.onNodeWithTag("mi_agenda").assertExists()
        compose.onNodeWithTag("mis_solicitudes").performClick()
        compose.onNodeWithText("Solicitudes").assertExists()
    }

    @Test fun recordatorioPuedeCrearseEditarseYEliminarse() {
        val titulo = "Cita única ${System.currentTimeMillis()}"
        compose.onNodeWithTag("abrir_agenda").performClick()
        compose.onNodeWithTag("mi_agenda").performClick()
        compose.onNodeWithTag("agregar_recordatorio").performClick()
        scrollTo("guardar_recordatorio", "editor_recordatorio").performClick()
        compose.onNodeWithText("Escribe qué necesitas recordar.").assertExists()
        scrollTo("titulo_recordatorio", "editor_recordatorio").performTextInput(titulo)
        scrollTo("guardar_recordatorio", "editor_recordatorio").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("lista_recordatorios").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("lista_recordatorios").performScrollToNode(hasText(titulo))
        val card = hasTestTagPrefix("recordatorio_") and hasAnyDescendant(hasText(titulo))
        compose.onNode(card).onChildren().filter(hasText("Editar")).onFirst().performClick()
        scrollTo("titulo_recordatorio", "editor_recordatorio").performTextClearance()
        scrollTo("titulo_recordatorio", "editor_recordatorio").performTextInput("$titulo editada")
        scrollTo("guardar_recordatorio", "editor_recordatorio").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("lista_recordatorios").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("lista_recordatorios").performScrollToNode(hasText("$titulo editada"))
        compose.onNode(hasText("Eliminar") and hasAnyAncestor(hasAnyDescendant(hasText("$titulo editada")) and hasTestTagPrefix("recordatorio_"))).performClick()
        compose.onNodeWithTag("confirmar_eliminar_recordatorio").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("$titulo editada").fetchSemanticsNodes().isEmpty() }
    }

    private fun hasTestTagPrefix(prefix: String) = SemanticsMatcher("Tag begins with $prefix") {
        it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { "" }.startsWith(prefix)
    }
    private fun scrollTo(tag: String, lista: String = "form_lista"): SemanticsNodeInteraction {
        if (tag != "guardar_solicitud") compose.onNodeWithTag(lista).performScrollToNode(hasTestTag(tag))
        return compose.onNodeWithTag(tag)
    }
}

