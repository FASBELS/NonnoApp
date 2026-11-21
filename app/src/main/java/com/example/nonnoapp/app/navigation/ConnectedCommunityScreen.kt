package com.example.nonnoapp.app.navigation

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.R
import com.example.nonnoapp.core.network.ApiEnvironment
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.core.network.registerPushIfConfigured
import com.example.nonnoapp.core.network.requestEvents
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.features.elder.audio.AndroidAudioController
import com.example.nonnoapp.features.elder.data.CasaGuardada
import com.example.nonnoapp.features.elder.data.CasaGuardadaStore
import com.example.nonnoapp.features.elder.integration.IntegracionesAdulto
import com.example.nonnoapp.features.elder.presentation.AdultoMayorRoute
import com.example.nonnoapp.features.elder.presentation.AdultoMayorTheme
import com.example.nonnoapp.features.elder.presentation.AdultoMayorViewModel
import com.example.nonnoapp.features.elder.presentation.EditarCasaDialog
import com.example.nonnoapp.features.elder.presentation.coloresCancelar
import com.example.nonnoapp.features.volunteer.data.GatewayPlaceSearchRepository
import com.example.nonnoapp.features.volunteer.data.HttpVolunteerRepository
import com.example.nonnoapp.features.volunteer.presentation.VolunteerAppearance
import com.example.nonnoapp.features.volunteer.presentation.VolunteerRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

@Composable
fun ConnectedCommunityScreen(
    app: NonnoApplication,
    session: AccountSession,
    onLogout: () -> Unit,
    onEmergency: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val notificationPermission =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
        ) {}
    val events = remember(session.token) { MutableSharedFlow<String>(extraBufferCapacity = 64) }
    var message by remember { mutableStateOf<String?>(null) }
    var rating by remember { mutableStateOf<String?>(null) }
    var score by remember { mutableStateOf(5) }
    var busy by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(false) }
    var name by remember(session.user.fullName) { mutableStateOf(session.user.fullName) }
    val isVolunteer = session.user.role == "VOLUNTEER"
    val almacenCasa = remember(app, session.user.id, isVolunteer) {
        if (isVolunteer) null else CasaGuardadaStore(app, session.user.id)
    }
    var casa by remember(almacenCasa) { mutableStateOf<CasaGuardada?>(null) }
    var casaLista by remember(almacenCasa) { mutableStateOf(false) }
    var editarCasa by rememberSaveable(session.user.id) { mutableStateOf(false) }
    LaunchedEffect(almacenCasa) {
        if (almacenCasa != null) {
            try {
                casa = almacenCasa.leer()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = app.getString(R.string.adulto_casa_error_carga)
            } finally {
                casaLista = true
            }
        }
    }
    val prompts =
        remember(app) { app.getSharedPreferences("nonno_community_prompts", Context.MODE_PRIVATE) }
    val locationPromptKey = "volunteer_location_shown_${session.user.id}"
    var consent by
        rememberSaveable(session.user.id) {
            mutableStateOf(isVolunteer && !prompts.getBoolean(locationPromptKey, false))
        }
    LaunchedEffect(locationPromptKey, consent) {
        if (consent) prompts.edit().putBoolean(locationPromptKey, true).apply()
    }
    LaunchedEffect(session.token) { app.api.requestEvents(session).collect { events.emit(it) } }
    LaunchedEffect(session.token) { app.pushChanges.collect { events.emit(it) } }
    LaunchedEffect(session.token) {
        if (
            com.google.firebase.FirebaseApp.getApps(app).isNotEmpty() &&
                android.os.Build.VERSION.SDK_INT >= 33 &&
                androidx.core.content.ContextCompat.checkSelfPermission(
                    app,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        )
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        try {
            com.example.nonnoapp.core.network.registerPushIfConfigured(app)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
    }

    LaunchedEffect(session.token) {
        while (true) {
            try {
                app.api.me()
            } catch (e: CommunityApiException) {
                if (e.status == 401) {
                    onLogout()
                    break
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {}
            delay(30_000)
        }
    }
    fun action(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "No se pudo completar la operación"
            } finally {
                busy = false
            }
        }
    }
    CommunityAppearance(session.user.role) {
        Column(Modifier.fillMaxSize()) {
            message?.let {
                Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (session.user.role == "ELDER") {
                val runtime = remember(session.user.id) { app.adultRuntime(session.user.id) }
                val model: AdultoMayorViewModel =
                    viewModel(
                        key = "adult-${session.user.id}",
                        factory =
                            remember(runtime) {
                                object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(
                                        modelClass: Class<T>,
                                        extras: CreationExtras,
                                    ): T =
                                        AdultoMayorViewModel(
                                            extras.createSavedStateHandle(),
                                            runtime.repository,
                                            AndroidAudioController(app, runtime.audioDir),
                                            session.user.id,
                                            runtime.recordatorios,
                                        )
                                            as T
                                }
                            },
                    )
                LaunchedEffect(runtime) {
                    runtime.reanudar()
                    model.refrescar()
                }
                Box(Modifier.weight(1f)) {
                    AdultoMayorRoute(
                        model,
                        name,
                        casa = casa,
                        onConfigurarCasa = if (casaLista) ({ editarCasa = true }) else null,
                        integraciones =
                            IntegracionesAdulto(
                                onPerfil = { profile = true },
                                onCalificar = {
                                    rating = it
                                    score = 5
                                },
                                onEmergencia = onEmergency,
                                onSincronizar = { runtime.reanudar() },
                                cambiosSolicitud = events,
                            ),
                    )
                }
            } else {
                val token =
                    remember(session.user.id) {
                        { app.sessions.current()?.takeIf { it.user.id == session.user.id }?.token }
                    }
                val repository =
                    remember(session.user.id) {
                        HttpVolunteerRepository(ApiEnvironment.baseUrl, app.client, token)
                    }
                val places =
                    remember(session.user.id) {
                        GatewayPlaceSearchRepository(ApiEnvironment.baseUrl, app.client, token)
                    }
                VolunteerRoute(
                    repository = repository,
                    placeSearchRepository = places,
                    downloadAudio = repository::downloadAudio,
                    hasLocationConsent = repository::hasLocationConsent,
                    modifier = Modifier.weight(1f),
                    changes = events,
                    onProfile = { profile = true },
                    automaticLocationEnabled = !consent,
                )
            }
        }
        if (consent)
            AlertDialog(
                onDismissRequest = { consent = false },
                title = { Text("Ubicación para buscar ayuda cercana") },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                text = {
                    Text(
                        "¿Autorizas usar tu ubicación para buscar solicitudes cercanas? Puedes cambiar esta decisión desde tu perfil.",
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            action {
                                app.api.request(
                                    "PUT",
                                    "/v1/me/location-consent",
                                    mapOf("accepted" to true),
                                )
                                consent = false
                                events.emit("*")
                            }
                        },
                    ) {
                        Text("Autorizar")
                    }
                },
                dismissButton = { TextButton(onClick = { consent = false }) { Text("Ahora no") } },
            )
        if (editarCasa && casaLista && almacenCasa != null) {
            val buscador =
                remember(app, session.user.id) {
                    GatewayPlaceSearchRepository(ApiEnvironment.baseUrl, app.client) {
                        app.sessions.current()?.takeIf { it.user.id == session.user.id }?.token
                    }
                }
            EditarCasaDialog(
                casa = casa,
                buscador = buscador,
                onCerrar = { editarCasa = false },
                onGuardar = { seleccion ->
                    almacenCasa.guardar(seleccion)
                    casa = seleccion
                },
            )
        }
        if (profile && !editarCasa) {
            val logoutButton: @Composable () -> Unit = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        action {
                            try {
                                app.api.request("POST", "/v1/auth/logout")
                            } finally {
                                onLogout()
                            }
                        }
                    },
                ) {
                    Text("Cerrar sesión")
                }
            }
            if (!isVolunteer) {
                Dialog(
                    onDismissRequest = { profile = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFFF0F4F8),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Text(
                                "Mi perfil",
                                fontSize = 28.sp,
                                lineHeight = 39.sp,
                                fontWeight = FontWeight.Normal,
                                color = Color(0xFF102E5A),
                            )
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Nombre") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                            )
                            Text(
                                session.user.email.orEmpty(),
                                fontSize = 20.sp,
                                lineHeight = 28.sp,
                                color = Color(0xFF102E5A),
                            )
                            Text(
                                "Adulto mayor",
                                fontSize = 20.sp,
                                lineHeight = 28.sp,
                                color = Color(0xFF102E5A),
                            )
                            OutlinedButton(
                                onClick = { editarCasa = true },
                                enabled = casaLista && !busy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (casaLista && !busy) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                ),
                            ) {
                                Text(
                                    stringResource(
                                        if (casa == null) R.string.adulto_casa_configurar
                                        else R.string.adulto_casa_editar,
                                    ),
                                )
                            }
                            Column(
                                Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            ) {
                                TextButton(
                                    onClick = { profile = false },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                ) { Text("Cerrar", fontSize = 22.sp) }
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        action {
                                            app.api.request("PATCH", "/v1/me", mapOf("fullName" to name))
                                            app.sessions.save(
                                                session.copy(user = session.user.copy(fullName = name.trim())),
                                            )
                                            profile = false
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                ) { Text("Guardar", fontSize = 22.sp) }
                            }
                        }
                    }
                }
            } else {
                AlertDialog(
                    onDismissRequest = { profile = false },
                    title = { Text("Mi perfil") },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    text = {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                name,
                                { name = it },
                                label = { Text("Nombre") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(session.user.email.orEmpty())
                            Text("Voluntario: verificación declarativa")
                            TextButton(
                                onClick = {
                                    profile = false
                                    consent = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Autorizar ubicación")
                            }
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    action {
                                        app.api.request(
                                            "PUT",
                                            "/v1/me/location-consent",
                                            mapOf("accepted" to false),
                                        )
                                        message = "Ubicación revocada"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Revocar ubicación")
                            }
                            logoutButton()
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                action {
                                    app.api.request("PATCH", "/v1/me", mapOf("fullName" to name))
                                    app.sessions.save(
                                        session.copy(user = session.user.copy(fullName = name.trim())),
                                    )
                                    profile = false
                                }
                            },
                        ) { Text("Guardar") }
                    },
                    dismissButton = { TextButton(onClick = { profile = false }) { Text("Cerrar") } },
                )
            }
        }
        rating?.let { id ->
            AlertDialog(
                onDismissRequest = { rating = null },
                title = { Text("Calificar la ayuda recibida") },
                text = {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Text("Puntuación: $score de 5")
                        Slider(
                            score.toFloat(),
                            { score = it.toInt() },
                            valueRange = 1f..5f,
                            steps = 3,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            action {
                                app.api.request(
                                    "POST",
                                    "/v1/requests/$id/rating",
                                    mapOf("score" to score),
                                )
                                rating = null
                                message = "Calificación guardada"
                            }
                        },
                    ) {
                        Text("Enviar")
                    }
                },
                dismissButton = {
                    Button(onClick = { rating = null }, colors = coloresCancelar()) {
                        Text("Cancelar")
                    }
                },
            )
        }
    }
}

@Composable
private fun CommunityAppearance(role: String, content: @Composable () -> Unit) {
    if (role == "ELDER") AdultoMayorTheme(content) else VolunteerAppearance(content)
}
