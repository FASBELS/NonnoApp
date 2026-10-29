package com.example.nonnoapp.feature.adultomayor

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.nonnoapp.feature.adultomayor.domain.*
import com.example.nonnoapp.feature.adultomayor.presentation.*
import org.junit.Rule
import org.junit.Test

class SolicitudGrabadaUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun audioListoSoloOfreceReproduccionRegrabacionUbicacionYEnvio() {
        compose.setContent {
            AdultoMayorTheme {
                SolicitudFormScreen(
                    ui = EstadoUi(formulario = Formulario(categoria = CategoriaAyuda.ALIMENTOS, notaVoz = NotaVoz("nota.m4a", 5000))),
                    descripcion = {}, enviar = {}, onGrabar = {}, onDetener = {}, onEscuchar = {},
                    consentimiento = {}, onUbicacion = {}, localizando = false, onCancelar = {}, volver = {},
                )
            }
        }
        compose.onNodeWithTag("reproducir_audio").assertExists()
        compose.onNodeWithTag("escribir_solicitud").assertDoesNotExist()
        compose.onNodeWithText("Eliminar audio").assertDoesNotExist()
        compose.onNodeWithTag("form_lista").performScrollToNode(hasTestTag("consentimiento"))
        compose.onNodeWithTag("consentimiento").assertExists()

        compose.onNodeWithTag("guardar_solicitud").assertExists()
    }
}

