package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.core.network.CommunityApiException
import com.example.nonnoapp.features.emergency.data.RemoteEmergency
import com.example.nonnoapp.features.emergency.data.TrustedContact
import com.example.nonnoapp.features.emergency.telephony.EmergencyAlarmMode
import com.example.nonnoapp.features.emergency.telephony.alarmMode
import com.example.nonnoapp.features.emergency.telephony.saveAlarmMode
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
    var loaded by remember(remote) { mutableStateOf(false) }
    var mode by remember(owner) { mutableStateOf(alarmMode(context, owner)) }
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

    LaunchedEffect(remote) {
        try {
            remote.loadCache()
            loaded = true
            remote.refresh()
        } catch (_: IOException) {
            loaded = true
        }
    }
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        EmergencyTopBar(if (volunteer) "Voluntario / Contacto" else "Personas de confianza", onBack)
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) content@{
            if (!loaded || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!loaded) return@content
            status?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (!roster.identityRegistered && !volunteer) {
                Text("Registra tu DNI para recibir el código en tu celular.", style = MaterialTheme.typography.titleMedium)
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
            }
            if (volunteer) {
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
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = volunteerButtonColors(),
                        enabled = !busy && elderDni.length == 8 && ownDni.length == 8 && phone.isNotBlank(),
                        onClick = {
                            runAction {
                                if (!roster.identityRegistered) remote.registerIdentity(ownDni, phone)
                                challenge = remote.challenge(elderDni, ownDni, phone)
                                ownDni = ""
                                elderDni = ""
                                phone = ""
                            }
                        },
                    ) { Text("Enviar código al adulto mayor") }
                } else {
                    Text("Pídele el código al adulto mayor.", style = MaterialTheme.typography.titleMedium)
                    EmergencyNumberField(code, { code = it }, "Código SMS", 6, volunteer = true)
                    Button(modifier = Modifier.heightIn(min = 48.dp), colors = volunteerButtonColors(),
                        enabled = !busy && code.length == 6, onClick = {
                        runAction {
                            remote.verify(requireNotNull(challenge), code)
                            status = "Vínculo confirmado"
                            challenge = null
                            code = ""
                        }
                    }) { Text("Confirmar vínculo") }
                    TextButton(enabled = !busy, onClick = { challenge = null; code = "" }) {
                        Text("Pedir otro código")
                    }
                }
                Text("Alarma al recibir un aviso", style = MaterialTheme.typography.titleMedium)
                Column {
                    val colors = MaterialTheme.colorScheme
                    EmergencyAlarmMode.entries.forEach { option ->
                        val selected = mode == option
                        Box(
                            Modifier.heightIn(min = 44.dp).selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = {
                                    mode = option
                                    saveAlarmMode(context, owner, option)
                                },
                            ),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Surface(
                                color = if (selected) colors.primaryContainer else colors.surface,
                                contentColor = colors.primary,
                                border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline),
                                shape = CircleShape,
                            ) {
                                Text(
                                    option.label,
                                    Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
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
                Button(onClick = { remove = null; runAction { remote.unlink(id) } }) { Text("Quitar") }
            },
            dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancelar") } },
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
