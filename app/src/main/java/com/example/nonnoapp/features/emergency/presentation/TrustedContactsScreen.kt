package com.example.nonnoapp.features.emergency.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.features.emergency.data.RevealedContactCode
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.features.emergency.data.RemoteEmergency
import com.example.nonnoapp.features.emergency.data.TrustedContact
import com.example.nonnoapp.features.volunteer.presentation.VolunteerFieldShape
import com.example.nonnoapp.features.volunteer.presentation.volunteerButtonColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
internal fun TrustedContactsScreen(
    remote: RemoteEmergency,
    owner: String,
    volunteer: Boolean,
    onBack: () -> Unit,
    onLegacy: (() -> Unit)? = null,
    onEnableCalls: (() -> Unit)? = null,
    initialRequestId: String? = null,
) {
    val context = LocalContext.current
    val roster by remote.contacts.collectAsState()
    val scope = rememberCoroutineScope()
    var ownDni by remember { mutableStateOf("") }
    var elderDni by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var challenge by rememberSaveable { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var loaded by remember(remote) { mutableStateOf(false) }
    var selectedRequest by rememberSaveable(initialRequestId) { mutableStateOf(initialRequestId) }
    var revealed by remember { mutableStateOf<RevealedContactCode?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val pending = roster.pending.orEmpty()
    val selected = pending.firstOrNull { it.id == selectedRequest }
    BackHandler(selectedRequest != null) { selectedRequest = null; revealed = null; status = null }
    var remove by rememberSaveable { mutableStateOf<String?>(null) }

    fun runAction(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = null
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: CommunityApiException) {
                status = when (e.status) {
                    400 -> if (challenge == null) "Revisa los DNI y el celular registrado." else "El código es incorrecto o venció."
                    404 -> "Esta solicitud ya no está disponible. Vuelve a Personas de confianza."
                    410 -> "El código venció. Cierra esta solicitud y pídele al voluntario que solicite otro."
                    409 -> "El vínculo ya existe o esos datos ya están registrados."
                    429 -> "Espera un minuto antes de pedir otro código."
                    503 -> "El envío de códigos no está disponible por ahora."
                    else -> "No pudimos completar la operación."
                }
            } catch (_: IOException) {
                status = "Comprueba tu conexión e inténtalo nuevamente."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(remote, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                try { remote.refresh(); loadError = false } catch (_: IOException) { loadError = true }
                delay(10_000)
            }
        }
    }
    LaunchedEffect(pending, loaded) {
        if (loaded && challenge != null && pending.none { it.id == challenge }) {
            challenge = null
            code = ""
        }
    }
    LaunchedEffect(selectedRequest) { revealed = null }
    LaunchedEffect(revealed) {
        while (revealed != null) { now = System.currentTimeMillis(); delay(1_000) }
    }
    LaunchedEffect(remote) {
        try {
            remote.loadCache()
            loaded = true
            remote.refresh()
        } catch (_: IOException) {
            loaded = true
            loadError = true
        }
    }
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        EmergencyTopBar(if (selectedRequest != null && !volunteer) "Solicitud de contacto" else if (volunteer) "Voluntario / Contacto" else "Personas de confianza", {
            if (selectedRequest != null) { selectedRequest = null; revealed = null; status = null } else onBack()
        })
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) content@{
            if (!loaded || busy) androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
            if (!loaded) return@content
            if (loadError) {
                Text("No pudimos actualizar las solicitudes. Revisa tu conexi\u00f3n.", style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(enabled = !busy, onClick = { runAction { remote.refresh(); loadError = false } }) { Text("Reintentar") }
            }
            status?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (selectedRequest != null && !volunteer) {
                if (selected == null) {
                    Text("Esta solicitud ya no está pendiente. Puede haberse completado o cancelado.", style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = { selectedRequest = null; revealed = null }) { Text("Ver personas de confianza") }
                } else {
                    Text(selected.name, style = MaterialTheme.typography.headlineSmall)
                    Text("Quiere ser tu persona de confianza.", style = MaterialTheme.typography.bodyLarge)
                    Text("Comparte el código solo si reconoces a esta persona y quieres que reciba tus avisos de emergencia.", style = MaterialTheme.typography.bodyLarge)
                    val visible = revealed
                    if (visible == null) {
                        Button(modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = !busy,
                            onClick = { runAction { revealed = remote.reveal(selected.id) } }) {
                            Text("Mostrar código", fontSize = 20.sp)
                        }
                    } else {
                        val seconds = ((java.time.Instant.parse(visible.expiresAt).toEpochMilli() - now) / 1000).coerceAtLeast(0)
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Tu código de vinculación", style = MaterialTheme.typography.titleLarge)
                                if (seconds > 0) {
                                    Text(visible.code.chunked(3).joinToString(" "), fontSize = 38.sp, fontWeight = FontWeight.Bold)
                                    Text("Vence en ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}", fontSize = 18.sp)
                                } else Text("El código venció", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        if (seconds == 0L) Text("Cierra esta solicitud y pídele al voluntario que solicite otro código.", style = MaterialTheme.typography.bodyLarge)
                    }
                    Button(modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = !busy,
                        colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors(),
                        onClick = { runAction { remote.reject(selected.id); selectedRequest = null; revealed = null; status = "Solicitud rechazada" } }) {
                        Text("Rechazar solicitud", fontSize = 20.sp)
                    }
                }
                return@content
            }
            if (!volunteer) {
                ContactNotificationPermission()
                Text("Por confirmar (${pending.size})", style = MaterialTheme.typography.titleLarge)
                if (pending.isEmpty()) Text("No tienes solicitudes pendientes.", style = MaterialTheme.typography.bodyLarge)
                pending.forEach { request ->
                    Surface(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(request.name, style = MaterialTheme.typography.titleLarge)
                            Text("Quiere ser tu persona de confianza.", style = MaterialTheme.typography.bodyLarge)
                            Button(onClick = { selectedRequest = request.id; revealed = null; status = null },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Ver solicitud", fontSize = 20.sp) }
                        }
                    }
                }
                Text("Mis personas de confianza", style = MaterialTheme.typography.titleLarge)
            }
            if (!roster.identityRegistered && !volunteer) {
                Text("Registra tu DNI para que las personas que conoces puedan solicitar vincularse contigo.", style = MaterialTheme.typography.titleMedium)
                EmergencyNumberField(ownDni, { ownDni = it }, "Mi DNI", 8)
                OutlinedTextField(
                    phone, { phone = it.take(16) }, label = { Text("Celular si tu cuenta no tiene uno") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                )
                Button(enabled = !busy && ownDni.length == 8, onClick = {
                    runAction {
                        remote.registerIdentity(ownDni, phone)
                        ownDni = ""
                        phone = ""
                    }
                }) { Text("Guardar mi DNI") }
            }
            roster.contacts.forEach { contact ->
                TrustedContactCard(
                    contact,
                    primary = roster.primaryId == contact.id,
                    enabled = !busy,
                    onPrimary = if (volunteer) null else ({ runAction { remote.setPrimary(contact.id) } }),
                    onRemove = { remove = contact.id },
                    volunteer = volunteer,
                )
                if (volunteer) key(owner, contact.id) {
                    OfflineSmsSetting(owner, contact)
                }
            }
            if (volunteer) {
                pending.filter { it.id != challenge }.forEach { request ->
                    OutlinedButton(onClick = { challenge = request.id; code = "" }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Continuar solicitud: ${request.name}", fontSize = 18.sp)
                    }
                }
                if (challenge == null) {
                    Text("Vincularme con un adulto mayor", style = MaterialTheme.typography.titleMedium)
                    EmergencyNumberField(elderDni, { elderDni = it }, "DNI del adulto mayor", 8, volunteer = true)
                    EmergencyNumberField(ownDni, { ownDni = it }, "Mi DNI", 8, volunteer = true)
                    OutlinedTextField(
                        phone, { phone = it.take(16) }, label = { Text("Mi celular") },
                        shape = VolunteerFieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                    )
                    Button(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = volunteerButtonColors(),
                        enabled = !busy && elderDni.length == 8 && ownDni.length == 8 && phone.isNotBlank(),
                        onClick = {
                            runAction {
                                if (!roster.identityRegistered) remote.registerIdentity(ownDni, phone)
                                val requested = remote.challenge(elderDni, ownDni, phone)
                                remote.refresh()
                                challenge = requested
                                ownDni = ""
                                elderDni = ""
                                phone = ""
                            }
                        },
                    ) { Text("Solicitar código", fontSize = 20.sp) }
                } else {
                    Text("Pídele al adulto mayor que abra Nonno > Emergencia > Personas de confianza y comparta su código contigo.", style = MaterialTheme.typography.titleMedium)
                    EmergencyNumberField(code, { code = it }, "Código de 6 dígitos", 6, volunteer = true)
                    Button(modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), colors = volunteerButtonColors(),
                        enabled = !busy && code.length == 6, onClick = {
                        runAction {
                            remote.verify(requireNotNull(challenge), code)
                            status = "Vínculo confirmado"
                            challenge = null
                            code = ""
                        }
                    }) { Text("Confirmar vínculo", fontSize = 20.sp) }
                    Button(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors(),
                        onClick = { runAction { remote.reject(requireNotNull(challenge)); challenge = null; code = "" } }) {
                        Text("Cancelar solicitud", fontSize = 20.sp)
                    }
                    Text("Si el c\u00f3digo venci\u00f3, cancela la solicitud y solicita uno nuevo.", style = MaterialTheme.typography.bodyLarge)
                }
                Text("Alertas de emergencia", style = MaterialTheme.typography.titleMedium)
                Text("Las alertas de emergencia usan siempre sonido y vibración. Puedes responder «Recibido» o «Voy en camino» desde la notificación.",
                    style = MaterialTheme.typography.bodyLarge)
                ContactNotificationPermission(emergency = true)
            } else {
                if (roster.identityRegistered && roster.contacts.isEmpty())
                    Text("Cuando un voluntario se vincule contigo, aparecerá aquí.")
                if (onEnableCalls != null) {
                    TextButton(onClick = onEnableCalls) { Text("Permitir llamadas desde el widget") }
                }
                if (onLegacy != null) {
                    TextButton(onClick = onLegacy) { Text("Contactos SMS guardados en el teléfono") }
                }
            }
        }
    }
    remove?.let { id ->
        AlertDialog(
            onDismissRequest = { remove = null },
            title = { Text("¿Quitar el vínculo?") },
            text = { Text("Este vínculo dejará de recibir avisos de emergencia.") },
            confirmButton = {
                Button(onClick = { remove = null; runAction { remote.unlink(id) } }, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveButtonColors()) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { remove = null }, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TrustedContactCard(
    contact: TrustedContact,
    primary: Boolean,
    enabled: Boolean,
    onPrimary: (() -> Unit)?,
    onRemove: () -> Unit,
    volunteer: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (volunteer) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EmergencyIcon(if (primary) EmergencySymbol.CHECK else EmergencySymbol.CONTACT)
                Column {
                    Text(contact.name, style = MaterialTheme.typography.titleMedium)
                    com.example.nonnoapp.core.ui.components.UserRatingStars(contact.id)
                    if (primary) Text("Contacto principal", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!primary && onPrimary != null) {
                TextButton(onClick = onPrimary, enabled = enabled) { Text("Elegir como principal") }
            }
            TextButton(onClick = onRemove, enabled = enabled) { Text("Quitar vínculo") }
        }
    }
}

@Composable
private fun EmergencyNumberField(
    value: String,
    update: (String) -> Unit,
    label: String,
    digits: Int,
    volunteer: Boolean = false,
) {
    OutlinedTextField(
        value, { update(it.filter { char -> char in '0'..'9' }.take(digits)) },
        label = { Text(label) },
        shape = if (volunteer) VolunteerFieldShape else OutlinedTextFieldDefaults.shape,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(), singleLine = true,
    )
}

@Composable
private fun OfflineSmsSetting(owner: String, contact: TrustedContact) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(
        com.example.nonnoapp.features.emergency.telephony.OFFLINE_SMS_PREFS, 0) }
    val key = "$owner/${contact.id}"
    val permission = android.Manifest.permission.RECEIVE_SMS
    fun granted() = androidx.core.content.ContextCompat.checkSelfPermission(context, permission) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    var saved by remember { mutableStateOf(prefs.getString(key, null)) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var number by rememberSaveable { mutableStateOf(saved.orEmpty()) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val normalized = com.example.nonnoapp.features.emergency.domain.normalizeEmergencyPhone(number)
    fun save() {
        val value = normalized ?: return
        prefs.edit().putString(key, value).apply()
        saved = value
        editing = false
        denied = false
    }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { if (it) save() else denied = true }
    if (!editing) {
        TextButton(onClick = { editing = true }) {
            Text(if (saved != null && granted()) "Alarma SMS activa · $saved"
                 else "Activar alarma SMS para ${contact.name}")
        }
        return
    }
    Text("Guarda en este teléfono el número desde el que ${contact.name} envía SMS. NONNO necesita permiso para recibir SMS y reconocer alertas sin internet. No guarda los mensajes. Activa también las notificaciones.")
    OutlinedTextField(number, { number = it.take(20) }, label = { Text("Celular del adulto mayor") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
    Button(enabled = normalized != null, onClick = {
        if (granted()) save() else launcher.launch(permission)
    }) { Text("Activar alarma SMS") }
    if (denied) Text("Revisa el permiso de SMS en Ajustes → Aplicaciones → NONNO → Permisos.")
    if (saved != null) TextButton(onClick = {
        prefs.edit().remove(key).apply()
        saved = null
        number = ""
        editing = false
    }) { Text("Desactivar y borrar número") }
    TextButton(onClick = { number = saved.orEmpty(); editing = false }) { Text("Cancelar") }
}

@Composable
private fun ContactNotificationPermission(emergency: Boolean = false) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME)
                allowed = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { allowed = it }
    LaunchedEffect(Unit) {
        try { com.example.nonnoapp.core.network.registerPushIfConfigured(context.applicationContext as NonnoApplication) }
        catch (_: IOException) { }
    }
    if (!allowed) {
        Text(if (emergency) "Activa las notificaciones de NONNO para recibir las alertas de emergencia."
            else "Activa los avisos para saber cuando alguien quiera vincularse contigo. También puedes revisar las solicitudes aquí.",
            style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = {
            if (!requested && android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requested = true
                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Activar avisos", fontSize = 18.sp) }
    }
}
