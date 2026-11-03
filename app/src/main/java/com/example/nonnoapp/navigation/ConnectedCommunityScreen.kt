package com.example.nonnoapp.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.core.network.requestEvents
import com.example.nonnoapp.core.session.AccountSession
import com.example.nonnoapp.feature.adultomayor.audio.AndroidAudioController
import com.example.nonnoapp.feature.adultomayor.integration.IntegracionesAdulto
import com.example.nonnoapp.feature.adultomayor.presentation.*
import com.example.nonnoapp.volunteer.*
import com.example.nonnoapp.core.network.ApiEnvironment
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.core.ui.components.IncidentReportDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

@Composable
fun ConnectedCommunityScreen(app: NonnoApplication,session: AccountSession,onLogout: ()->Unit,onEmergency: ()->Unit) {
    val scope=rememberCoroutineScope()
    val notificationPermission=androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
    val events=remember(session.token){MutableSharedFlow<String>(extraBufferCapacity=64)}
    var message by remember {mutableStateOf<String?>(null)}
    var reportConfirmation by remember(session.user.id) { mutableStateOf<String?>(null) }
    var rating by remember {mutableStateOf<String?>(null)}
    var score by remember {mutableStateOf(5)}
    var busy by remember {mutableStateOf(false)}
    var profile by remember {mutableStateOf(false)}
    var reportRequestId by rememberSaveable(session.user.id) { mutableStateOf<String?>(null) }
    var reportSending by remember { mutableStateOf(false) }
    var reportError by remember { mutableStateOf<String?>(null) }
    var name by remember(session.user.fullName){mutableStateOf(session.user.fullName)}
    var consent by rememberSaveable(session.user.id){mutableStateOf(session.user.role=="VOLUNTEER")}
    LaunchedEffect(session.token) { app.api.requestEvents(session).collect {events.emit(it)} }
    LaunchedEffect(session.token) { app.pushChanges.collect {events.emit(it)} }
    LaunchedEffect(session.token) {
        if(com.google.firebase.FirebaseApp.getApps(app).isNotEmpty() && android.os.Build.VERSION.SDK_INT>=33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(app,android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        try {com.example.nonnoapp.core.network.registerPushIfConfigured(app)}
        catch(e:CancellationException){throw e} catch(_:Exception){ /* REST and WebSocket remain available. */ }
    }
    // Also catches expiry while the app is idle, and revocation by another session.
    LaunchedEffect(session.token) { while(true) {
        try {app.api.me()} catch(e: CommunityApiException) {if(e.status==401){onLogout();break}}
        catch(e: CancellationException){throw e} catch(_: Exception) { /* Keep offline local data available. */ }
        delay(30_000)
    } }
    fun action(block: suspend ()->Unit) {if(busy)return;busy=true;scope.launch {
        try {block()} catch(e: CancellationException){throw e} catch(e: Exception){message=e.message ?: "No se pudo completar la operación"}
        finally {busy=false}
    } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick={profile=true}){Text(name)}
            TextButton(onClick=onEmergency){Text("SOS")}
            TextButton(enabled=!busy,onClick={action {try{app.api.request("POST","/v1/auth/logout")}finally{onLogout()}}}){Text("Cerrar sesión")}
        }
        message?.let {Text(it,Modifier.padding(12.dp),color=MaterialTheme.colorScheme.error)}
        reportConfirmation?.let { confirmation ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(confirmation, Modifier.weight(1f))
                    TextButton(onClick = { reportConfirmation = null }) { Text("Cerrar") }
                }
            }
        }
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(session.user.role=="ELDER") {
            val runtime=remember(session.user.id){app.adultRuntime(session.user.id)}
            val model: AdultoMayorViewModel=viewModel(key="adult-${session.user.id}",factory=remember(runtime){object:ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST") override fun <T:ViewModel> create(modelClass:Class<T>,extras:CreationExtras):T =
                    AdultoMayorViewModel(extras.createSavedStateHandle(),runtime.repository,AndroidAudioController(app,runtime.audioDir),
                        session.user.id,false,runtime.recordatorios) as T
            }})
            LaunchedEffect(runtime){runtime.reanudar();model.refrescar()}
            Box(Modifier.weight(1f)){AdultoMayorRoute(model,name,integraciones=IntegracionesAdulto(
                onCalificar={rating=it;score=5},onEmergencia=onEmergency,
                onReportar={requestId -> reportError=null;reportRequestId=requestId},
                onSincronizar={runtime.reanudar()},cambiosSolicitud=events))}
        } else {
            val repository=remember(session.user.id){HttpVolunteerRepository(ApiEnvironment.baseUrl){app.sessions.current()?.token}}
            VolunteerScreen(Modifier.weight(1f),repository=repository,changes=events,
                onReport={requestId -> reportError=null;reportRequestId=requestId})
        }
    }
    if(consent) AlertDialog(onDismissRequest={consent=false},title={Text("Ubicación para buscar ayuda cercana")},
        text={Text("¿Autorizas usar tu ubicación para buscar solicitudes cercanas? Puedes cambiar esta decisión desde tu perfil.")},
        confirmButton={TextButton(enabled=!busy,onClick={action{app.api.request("PUT","/v1/me/location-consent",mapOf("accepted" to true));consent=false;events.emit("*")}}){Text("Autorizar")}},
        dismissButton={TextButton(onClick={consent=false}){Text("Ahora no")}})
    if(profile) AlertDialog(onDismissRequest={profile=false},title={Text("Mi perfil")},text={Column {
        OutlinedTextField(name,{name=it},label={Text("Nombre")},singleLine=true)
        Text(session.user.email.orEmpty())
        Text(if(session.user.role=="VOLUNTEER") "Voluntario: verificación declarativa" else "Adulto mayor")
        if(session.user.role=="VOLUNTEER") {
            TextButton(onClick={profile=false;consent=true}){Text("Autorizar ubicación")}
            TextButton(enabled=!busy,onClick={action{app.api.request("PUT","/v1/me/location-consent",mapOf("accepted" to false));message="Ubicación revocada"}}){Text("Revocar ubicación")}
        }
    }},confirmButton={TextButton(enabled=!busy,onClick={action{app.api.request("PATCH","/v1/me",mapOf("fullName" to name));
        app.sessions.save(session.copy(user=session.user.copy(fullName=name.trim())));profile=false}}){Text("Guardar")}},
        dismissButton={TextButton(onClick={profile=false}){Text("Cerrar")}})
    rating?.let {id->AlertDialog(onDismissRequest={rating=null},title={Text("Calificar la ayuda recibida")},
        text={Column {Text("Puntuación: $score de 5");Slider(score.toFloat(),{score=it.toInt()},valueRange=1f..5f,steps=3)}},
        confirmButton={TextButton(enabled=!busy,onClick={action {
            app.api.request("POST","/v1/requests/$id/rating",mapOf("score" to score));rating=null;message="Calificación guardada"
        }}){Text("Enviar")}},dismissButton={TextButton(onClick={rating=null}){Text("Cancelar")}})}
    reportRequestId?.let { requestId ->
        IncidentReportDialog(
            requestId = requestId,
            sending = reportSending,
            error = reportError,
            onDismiss = {
                if (!reportSending) {
                    reportRequestId = null
                    reportError = null
                }
            },
            onSubmit = { reason, description ->
                if (!reportSending) {
                    reportSending = true
                    reportError = null
                    reportConfirmation = null
                    scope.launch {
                        try {
                            app.api.request(
                                method = "POST",
                                path = "/v1/incident-reports",
                                body = mapOf(
                                    "requestId" to requestId,
                                    "reason" to reason,
                                    "description" to description
                                )
                            )
                            reportRequestId = null
                            message = null
                            reportConfirmation = "Reporte enviado correctamente"
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            reportError = error.message ?: "No se pudo enviar el reporte"
                        } finally {
                            reportSending = false
                        }
                    }
                }
            }
        )
    }
}
