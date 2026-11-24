package com.example.nonnoapp.emergency

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.NonnoApplication
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmergencyNavigationTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as NonnoApplication

    @Test
    fun elderNavigationOpensPreparationServicesAndSmsFallback() {
        val arguments = InstrumentationRegistry.getArguments()
        val email = arguments.getString("emergencyQaElder")
        val password = arguments.getString("emergencyQaPassword")
        assumeTrue(!email.isNullOrBlank() && !password.isNullOrBlank())
        check(app.sessions.remembered() == null) { "Use an isolated Android user for this test." }
        check(app.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            "The isolated test account must have SMS permission disabled."
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            awaitText("Iniciar sesión")
            compose.onNodeWithText("Emergencias").assertDoesNotExist()
        }
        val session = runBlocking { app.api.login(requireNotNull(email), requireNotNull(password)) }
        app.sessions.save(session)
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                tap("Emergencias")
                awaitText("Pedir ayuda")
                tap("Preparar mi ayuda")
                awaitText("Mensaje y domicilio")
                awaitText("2 de 3 pasos listos")
                tap("Personas de confianza")
                awaitText("Contacto principal")
                goBack(scenario)
                goBack(scenario)
                tap("Servicios de emergencia")
                awaitText("Bomberos")
                awaitText("SAMU — Atención médica")
                goBack(scenario)
                tap("Pedir ayuda")
                tap("Enviar aviso")
                awaitText("Permiso para enviar SMS")
                tap("Cancelar")
                scenario.recreate()
                awaitText("Emergencia")
            }
        } finally {
            app.closeLocalSession()
        }
    }

    @Test
    fun volunteerOpensContactFunctionsFromTheirProfile() {
        val arguments = InstrumentationRegistry.getArguments()
        val email = arguments.getString("emergencyQaVolunteer")
        val password = arguments.getString("emergencyQaPassword")
        assumeTrue(!email.isNullOrBlank() && !password.isNullOrBlank())
        check(app.sessions.remembered() == null) { "Use an isolated Android user for this test." }
        val session = runBlocking { app.api.login(requireNotNull(email), requireNotNull(password)) }
        app.sessions.save(session)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                if (awaitFirstText("Ahora no", "Mi perfil") == "Ahora no") tap("Ahora no")
                tap("Mi perfil")
                tap("Voluntario / Contacto")
                awaitText("Voluntario / Contacto")
                awaitText("QA elder")
                awaitText("Vincularme con un adulto mayor")
            }
        } finally {
            app.closeLocalSession()
        }
    }

    private fun awaitFirstText(vararg options: String): String {
        var matched: String? = null
        compose.waitUntil(timeoutMillis = 25_000) {
            matched = options.firstOrNull {
                compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty()
            }
            matched != null
        }
        return requireNotNull(matched)
    }

    private fun awaitText(text: String) { awaitFirstText(text) }

    private fun tap(text: String) {
        awaitText(text)
        compose.onNodeWithText(text).performClick()
    }

    private fun goBack(scenario: ActivityScenario<MainActivity>) =
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
}
