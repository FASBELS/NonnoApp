package com.example.nonnoapp.navigation

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.R
import com.example.nonnoapp.feature.adultomayor.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.After
import org.junit.runner.RunWith
import java.util.UUID

/** Requires local Docker + adb reverse tcp:8088 tcp:8088. Uses the real app/API/DB. */
@RunWith(AndroidJUnit4::class)
class CommunityConnectionAndroidTest {
    @get:Rule val compose=createEmptyComposeRule()
    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as NonnoApplication
    @After fun clearLocalSession() {app.closeLocalSession()}
    @Test fun realLoginNavigatesAndLogoutRevokesSession() {
        app.closeLocalSession()
        val email="android-${UUID.randomUUID()}@example.test"
        val password="Android-local-test-123!"
        val session=runBlocking {app.api.register(mapOf("email" to email,"password" to password,"fullName" to "Prueba Android",
            "role" to "ELDER","dataConsentAccepted" to true))}
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText(app.getString(R.string.login_action)).performScrollTo().performClick()
            compose.onNodeWithText(app.getString(R.string.email_label)).performTextInput(email)
            compose.onNodeWithText(app.getString(R.string.password_label)).performTextInput(password)
            androidx.test.espresso.Espresso.closeSoftKeyboard()
            compose.onNodeWithText(app.getString(R.string.sign_in_action)).performScrollTo().performClick()
            compose.waitUntil(30_000){compose.onAllNodesWithText("Cerrar sesión").fetchSemanticsNodes().isNotEmpty()}
            compose.onAllNodesWithText("Prueba Android").onFirst().assertExists()
            assertEquals(session.user.id,app.sessions.current()?.user?.id)
            compose.onNodeWithText("Cerrar sesión").performClick()
            compose.waitUntil(20_000){compose.onAllNodesWithText(app.getString(R.string.login_action)).fetchSemanticsNodes().isNotEmpty()}
            assertNull(app.sessions.current())
        }
    }
    @Test fun roomToDockerSyncUsesStableOperationAndRealOwner() = runBlocking {
        app.closeLocalSession()
        val session=app.api.register(mapOf("email" to "sync-${UUID.randomUUID()}@example.test","password" to "Android-local-test-123!",
            "fullName" to "Prueba sincronización Android","role" to "ELDER","dataConsentAccepted" to true))
        app.sessions.save(session)
        val runtime=app.adultRuntime(session.user.id)
        val operation=UUID.randomUUID().toString()
        runtime.repository.crear(NuevaSolicitud(session.user.id,CategoriaAyuda.ALIMENTOS,"Prueba Android Room Docker","",true,
            latitud=-12.0464,longitud=-77.0428),operation)
        runtime.motor.ejecutar(session.user.id)
        val remote=runtime.remoto.porOperacion(com.example.nonnoapp.feature.adultomayor.data.sync.SesionAdulto(session.user.id,session.token),operation)
        assertNotNull(remote);assertEquals(session.user.id,remote!!.propietarioId)
        runtime.motor.ejecutar(session.user.id)
        val repeated=runtime.remoto.porOperacion(com.example.nonnoapp.feature.adultomayor.data.sync.SesionAdulto(session.user.id,session.token),operation)
        assertEquals(remote.id,repeated?.id)
        app.api.request("PUT","/v1/requests/${remote.id}/cancel")
        app.api.request("POST","/v1/auth/logout")
        app.closeLocalSession()
    }
}
