package com.example.nonnoapp.volunteer

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.nonnoapp.MainActivity
import com.example.nonnoapp.features.elder.audio.AndroidAudioController
import com.example.nonnoapp.features.elder.domain.*
import com.example.nonnoapp.features.elder.presentation.*
import com.example.nonnoapp.features.volunteer.domain.*
import com.example.nonnoapp.features.volunteer.presentation.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReleaseHelpTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun releaseRequiresConfirmationAndRemovesTask() {
        val task = VolunteerRequest("help", "Alimentos", -12.0, -77.0, "ACEPTADA")
        var released = false
        val repo = object : VolunteerRepository {
            override suspend fun nearby(area: SearchArea) = emptyList<VolunteerRequest>()
            override suspend fun assigned() = if (released) emptyList() else listOf(task)
            override suspend fun detail(id: String) = task
            override suspend fun release(id: String) { check(id == task.id); released = true }
            override suspend fun accept(id: String) = error("Unexpected acceptance")
            override suspend fun dismiss(id: String) = error("Unexpected dismissal")
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val model = VolunteerViewModel(repo)
                model.showAssigned()
                model.open(task)
                activity.setContent {
                    MaterialTheme {
                        VolunteerListScreen(
                            model.state.collectAsState().value, "5", "", Modifier, null,
                            onReturnMap = {}, onShowRequestMap = {}, onChooseZone = {},
                            onOpen = model::open, onAccept = model::accept, onRelease = model::release,
                            onDismiss = model::dismiss, onBack = {}, onRefresh = {},
                            onExplore = {}, onTasks = {}, onAlerts = {},
                        )
                    }
                }
            }
            compose.onNodeWithText("Cancelar mi ayuda").performScrollTo().performClick()
            compose.onNodeWithText("Mantener mi ayuda").performClick()
            compose.runOnIdle { check(!released) }
            compose.onNodeWithText("Cancelar mi ayuda").performClick()
            compose.onNodeWithText("Sí, cancelar mi ayuda").performClick()
            compose.onAllNodesWithText("Mis tareas").onFirst().assertExists()
            compose.onNodeWithText("Cancelar mi ayuda").assertDoesNotExist()
            compose.onNodeWithText("Alimentos").assertDoesNotExist()
            compose.runOnIdle { check(released) }
        }
    }

    @Test
    fun elderSeesNoticeWhenAcceptedHelpReturnsToPending() {
        val task = Solicitud("help", "op", "elder", CategoriaAyuda.ALIMENTOS, "Compra", "",
            true, null, EstadoSolicitud.ACEPTADA, EstadoSincronizacion.CONFIRMADA,
            OrigenSolicitud.LOCAL, System.currentTimeMillis())
        val rows = MutableStateFlow(listOf(task))
        val repo = object : SolicitudesRepository {
            override fun observar(propietarioId: String) = rows
            override suspend fun crear(input: NuevaSolicitud, operationId: String) = error("Unexpected creation")
            override suspend fun finalizar(id: String) = error("Unexpected finish")
            override suspend fun cancelar(id: String) = error("Unexpected cancellation")
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val model = AdultoMayorViewModel(SavedStateHandle(), repo,
                    AndroidAudioController(activity, activity.cacheDir), "elder")
                model.solicitudesGuardadas()
                activity.setContent { AdultoMayorRoute(model, "Ana") }
            }
            compose.onNodeWithText("Aceptada", substring = true).assertExists()
            compose.runOnIdle { rows.value = listOf(task.copy(estadoServidor = EstadoSolicitud.PENDIENTE)) }
            compose.onNodeWithText("El voluntario canceló su ayuda", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Pendiente", substring = true).assertExists()
        }
    }
}
