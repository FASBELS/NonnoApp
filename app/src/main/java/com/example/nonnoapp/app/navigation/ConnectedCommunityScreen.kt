package com.example.nonnoapp.app.navigation

import com.example.nonnoapp.core.ui.components.NonnoCancelButton
import com.example.nonnoapp.core.ui.components.NonnoConfirmButton

import com.example.nonnoapp.core.ui.components.screenMotion

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import com.example.nonnoapp.features.elder.presentation.AdultoPerfilScreen
import com.example.nonnoapp.features.elder.presentation.AdultoMayorRoute
import com.example.nonnoapp.features.elder.presentation.AdultoMayorTheme
import com.example.nonnoapp.features.elder.presentation.AdultoMayorViewModel
import com.example.nonnoapp.features.elder.presentation.EditarCasaDialog
import com.example.nonnoapp.features.volunteer.data.GatewayPlaceSearchRepository
import com.example.nonnoapp.features.volunteer.data.HttpVolunteerRepository
import com.example.nonnoapp.features.volunteer.presentation.VolunteerAppearance
import com.example.nonnoapp.features.volunteer.presentation.VolunteerRoute
import com.example.nonnoapp.features.volunteer.presentation.VolunteerProfileScreen
import com.example.nonnoapp.features.emergency.presentation.TrustedContactsScreen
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
    val loginPermissions =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
        ) {}
    val events = remember(session.token) { MutableSharedFlow<String>(extraBufferCapacity = 64) }
    var message by remember { mutableStateOf<String?>(null) }
    var rating by remember { mutableStateOf<String?>(null) }
    var score by remember { mutableStateOf(5) }
    var busy by remember { mutableStateOf(false) }
    var profile by rememberSaveable(session.user.id) { mutableStateOf(false) }
    var name by rememberSaveable(session.user.id, session.user.fullName) { mutableStateOf(session.user.fullName) }
    var email by rememberSaveable(session.user.id, session.user.email) {
        mutableStateOf(session.user.email.orEmpty())
    }
    var trustedProfile by rememberSaveable(session.user.id) { mutableStateOf(false) }
    val isVolunteer = session.user.role == "VOLUNTEER"
    val emergencyRemote = remember(app, session.user.id) { app.emergencyRemote(session.user.id) }
    val emergencyInbox by emergencyRemote.inbox.collectAsState()
    var openAlertsRequest by rememberSaveable(session.user.id) { mutableIntStateOf(0) }
    var openAlertId by rememberSaveable(session.user.id) { mutableStateOf<String?>(null) }
    var alertsWindowOpen by rememberSaveable(session.user.id) { mutableStateOf(false) }
    var profileFromAlerts by rememberSaveable(session.user.id) { mutableStateOf(false) }
    var volunteerTabRequest by rememberSaveable(session.user.id) { mutableIntStateOf(0) }
    var volunteerTasksRequested by rememberSaveable(session.user.id) { mutableStateOf(false) }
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
    LaunchedEffect(session.token) {
        app.pushChanges.collect { change ->
            if (isVolunteer && change.startsWith("emergency:")) {
                trustedProfile = false
                profile = false
            }
            events.emit(change)
        }
    }
    LaunchedEffect(session.token) {
        fun missing(permission: String) = androidx.core.content.ContextCompat.checkSelfPermission(app, permission) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val elderKey = "elder_location_shown_${session.user.id}"
        val firstEntry = session.user.role == "ELDER" && !prompts.getBoolean(elderKey, false)
        val pending = buildList {
            if (firstEntry && missing(android.Manifest.permission.ACCESS_COARSE_LOCATION) &&
                missing(android.Manifest.permission.ACCESS_FINE_LOCATION)
            ) {
                add(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                add(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (android.os.Build.VERSION.SDK_INT >= 33 && missing(android.Manifest.permission.POST_NOTIFICATIONS))
                add(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        if (pending.isNotEmpty()) loginPermissions.launch(pending.toTypedArray())
        if (firstEntry) prompts.edit().putBoolean(elderKey, true).apply()
        try {
            com.example.nonnoapp.core.network.registerPushIfConfigured(app)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
    }

    LaunchedEffect(session.token) {
        while (true) {
            try {
                app.api.renewSession()
                app.api.me()
                if (!isVolunteer) emergencyRemote.refresh()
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
                message = when (e) {
                    is CommunityApiException -> e.message
                    is java.io.IOException -> "No pudimos conectar con NONNO. Revisa tu conexión a internet y vuelve a intentarlo."
                    else -> "No pudimos completar esta acción. Vuelve a intentarlo; si el problema continúa, regresa a la pantalla anterior."
                }
            } finally {
                busy = false
            }
        }
    }
    val elderScreenState = rememberSaveableStateHolder()
    val volunteerScreenState = rememberSaveableStateHolder()
    CommunityAppearance(session.user.role) {
        if (trustedProfile && isVolunteer) {
            androidx.activity.compose.BackHandler { trustedProfile = false }
            TrustedContactsScreen(emergencyRemote, session.user.id, volunteer = true, onBack = { trustedProfile = false })
            return@CommunityAppearance
        }
        Column(Modifier.fillMaxSize().screenMotion(profile)) {
            if (isVolunteer) com.example.nonnoapp.features.emergency.presentation.ReceivedAlertsPanel(
                app = app,
                owner = session.user.id,
                openRequest = openAlertsRequest,
                openAlertId = openAlertId,
                showWindow = alertsWindowOpen,
                modifier = if (alertsWindowOpen && !profile) Modifier.weight(1f) else Modifier,
                onCloseWindow = { alertsWindowOpen = false },
                onExplore = {
                    volunteerTasksRequested = false
                    volunteerTabRequest++
                    alertsWindowOpen = false
                },
                onTasks = {
                    volunteerTasksRequested = true
                    volunteerTabRequest++
                    alertsWindowOpen = false
                },
                onLink = {
                    profileFromAlerts = true
                    alertsWindowOpen = false
                    openAlertsRequest = 0
                    openAlertId = null
                    profile = true
                },
            )
            com.example.nonnoapp.core.ui.components.SystemNotice(message) { message = null }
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
                if (profile) {
                    fun cerrarPerfil() {
                        message = null
                        profile = false
                    }
                    var verifyEmail by remember { mutableStateOf(false) }
                    fun guardarPerfil(code: String) {
                            action {
                                val actualizado = try {
                                    app.api.updateProfile(
                                        name.trim(),
                                        email.trim().ifEmpty { null },
                                        session.user.id,
                                        code,
                                    )
                                } catch (e: CommunityApiException) {
                                    when (e.status) {
                                        400 -> message = "Revisa el nombre y el correo electrónico."
                                        409 -> message = "Otra cuenta ya usa este correo electrónico."
                                        else -> throw e
                                    }
                                    return@action
                                }
                                app.sessions.updateAccount(actualizado)
                                cerrarPerfil()
                            }
                    }
                    if (verifyEmail) {
                        EmailCodeDialog(email.trim(), app.api, onDismiss = { verifyEmail = false }) {
                            verifyEmail = false
                            guardarPerfil(it)
                        }
                    }
                    AdultoPerfilScreen(
                        nombre = name,
                        correo = email,
                        correoRequerido = session.user.email != null,
                        ocupado = busy,
                        error = null,
                        casaLista = casaLista,
                        onNombre = {
                            name = it
                            message = null
                        },
                        onCorreo = {
                            email = it
                            message = null
                        },
                        onVolver = ::cerrarPerfil,
                        onCasa = {
                            message = null
                            editarCasa = true
                        },
                        onGuardar = {
                            if (email.isNotBlank() && !email.trim().equals(session.user.email, true))
                                verifyEmail = true
                            else guardarPerfil("")
                        },
                        onCerrarSesion = {
                            action {
                                try {
                                    app.api.request("POST", "/v1/auth/logout", expectedOwner = session.user.id)
                                } finally {
                                    onLogout()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    elderScreenState.SaveableStateProvider(session.user.id) {
                        Box(Modifier.weight(1f)) {
                            AdultoMayorRoute(
                                model,
                                session.user.fullName,
                                casa = casa,
                                onConfigurarCasa = if (casaLista) ({ message = null; editarCasa = true }) else null,
                                integraciones =
                                    IntegracionesAdulto(
                                        onPerfil = {
                                            name = session.user.fullName
                                            email = session.user.email.orEmpty()
                                            message = null
                                            profile = true
                                        },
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
                    }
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
                if (profile) {
                    VolunteerProfileScreen(
                        displayName = session.user.fullName,
                        name = name,
                        email = session.user.email.orEmpty(),
                        busy = busy,
                        error = null,
                        onTrustedContacts = { trustedProfile = true },
                        onNameChange = { name = it; message = null },
                        onBack = {
                            name = session.user.fullName
                            message = null
                            profile = false
                            if (profileFromAlerts) {
                                alertsWindowOpen = true
                                openAlertsRequest++
                                profileFromAlerts = false
                            }
                        },
                        onSave = {
                            action {
                                app.api.request("PATCH", "/v1/me", mapOf("fullName" to name.trim()))
                                app.sessions.save(session.copy(user = session.user.copy(fullName = name.trim())))
                                message = null
                                profile = false
                                if (profileFromAlerts) {
                                    alertsWindowOpen = true
                                    openAlertsRequest++
                                    profileFromAlerts = false
                                }
                            }
                        },
                        onLogout = {
                            action {
                                try {
                                    app.api.request("POST", "/v1/auth/logout")
                                } finally {
                                    onLogout()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    if (!alertsWindowOpen) volunteerScreenState.SaveableStateProvider(session.user.id) {
                        VolunteerRoute(
                            repository = repository,
                            placeSearchRepository = places,
                            downloadAudio = repository::downloadAudio,
                            hasLocationConsent = repository::hasLocationConsent,
                            modifier = Modifier.weight(1f),
                            changes = events,
                            onProfile = { profileFromAlerts = false; name = session.user.fullName; message = null; profile = true },
                            onAlerts = {
                                openAlertId = null
                                alertsWindowOpen = true
                                openAlertsRequest++
                            },
                            tabRequest = volunteerTabRequest,
                            tasksRequested = volunteerTasksRequested,
                            emergencyAlerts = emergencyInbox,
                            onAlertMarker = { id -> openAlertId = id; openAlertsRequest++ },
                            automaticLocationEnabled = !consent,
                            displayName = session.user.fullName,
                            onRequestLocationConsent = { consent = true },
                        )
                    }
                }
            }
        }
        if (consent)
            AlertDialog(
                onDismissRequest = { consent = false },
                title = { Text("Ubicación para buscar ayuda cercana") },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                text = {
                    Text(
                        "¿Autorizas usar tu ubicación para buscar solicitudes cercanas? También puedes elegir una zona en el mapa.",
                    )
                },
                confirmButton = {
                    NonnoConfirmButton(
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
                dismissButton = { NonnoCancelButton(onClick = { consent = false }) { Text("Ahora no") } },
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
        rating?.let { id ->
            AlertDialog(
                onDismissRequest = { rating = null },
                title = { Text("Calificar la ayuda recibida") },
                text = {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Text(
                            "$score de 5 · " + listOf("Sin estrellas", "Muy mala", "Mala", "Regular", "Buena", "Excelente")[score.coerceIn(0, 5)],
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Text(
                            "Toca una estrella para calificar. Tócala de nuevo para quitarla.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            (1..5).forEach { n ->
                                com.example.nonnoapp.core.ui.components.BorderedStar(
                                    n <= score,
                                    44,
                                    Modifier
                                        .clickable(enabled = !busy) { score = if (score == n) n - 1 else n }
                                        .semantics { contentDescription = "$n de 5 estrellas" }
                                        .padding(4.dp),
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    NonnoConfirmButton(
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
                                com.example.nonnoapp.core.ui.components.RatingRefresh.version.intValue++
                            }
                        },
                    ) {
                        Text("Enviar")
                    }
                },
                dismissButton = {
                    NonnoCancelButton(onClick = { rating = null }) {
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
