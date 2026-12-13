package com.example.nonnoapp.features.emergency.presentation

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.NumeroOficial
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients
import com.example.nonnoapp.features.emergency.data.SentEmergencyAlert

@Composable
internal fun EmergencyHomeScreen(
    state: EmergencyUiState,
    onActivate: () -> Unit,
    onActivateSms: () -> Unit,
    onRetry: (String) -> Unit,
    onDialPrimary: () -> Unit,
    onNavigate: (EmergencySection) -> Unit,
    requestSmsPermission: Boolean,
    onPermissionPromptShown: () -> Unit,
    modifier: Modifier = Modifier,
    onExit: (() -> Unit)? = null,
    onRefreshLines: () -> Unit = {},
) {
    val context = LocalContext.current
    var showPermissionRationale by remember { mutableStateOf(false) }
    var showPermissionDenied by remember { mutableStateOf(false) }
    var confirmAlert by rememberSaveable { mutableStateOf(false) }
    var activateAfterPermission by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(requestSmsPermission) {
        if (requestSmsPermission) {
            activateAfterPermission = true
            showPermissionRationale = true
            onPermissionPromptShown()
        }
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) {
                onRefreshLines()
                if (activateAfterPermission) onActivateSms()
            } else showPermissionDenied = true
        }
    val recipients = if (state.trusted.identityRegistered) state.trusted.contacts.mapNotNull { it.local() }
        else selectedEmergencyRecipients(state.contacts, state.groups)
    val basicReady = state.trusted.contacts.isNotEmpty() || state.preparationSteps().take(3).all { it.complete }
    LazyColumn(
        modifier = modifier.fillMaxSize().background(EmergencyBackground),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item("heading") {
            EmergencyTopBar("Emergencia", onExit)
        }
        item("sos") {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 24.dp)) {
                if (recipients.isNotEmpty()) {
                    Text("Avisarás a", style = MaterialTheme.typography.bodyMedium, color = EmergencyTextSecondary)
                    Text(
                        recipients.take(2).joinToString { it.nombre } +
                            if (recipients.size > 2) " y ${recipients.size - 2} personas más" else "",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                }
                Button(
                    onClick = {
                        if (basicReady) confirmAlert = true
                        else onNavigate(EmergencySection.PREPARATION)
                    },
                    enabled = !state.isActivating,
                    modifier =
                        Modifier.fillMaxWidth().heightIn(min = 112.dp).semantics {
                            contentDescription = if (basicReady) "Pedir ayuda, SOS" else "Preparar mi ayuda"
                        },
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(24.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = if (basicReady) EmergencyRed else EmergencyBlue,
                            disabledContainerColor = EmergencyOutline,
                            disabledContentColor = EmergencyTextSecondary,
                        ),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        EmergencyIcon(if (basicReady) EmergencySymbol.BELL else EmergencySymbol.CONTACT,
                            Modifier.size(32.dp), tint = androidx.compose.ui.graphics.Color.White)
                        Text(
                                when {
                                    state.isActivating -> "Enviando aviso…"
                                    !basicReady -> "Preparar mi ayuda"
                                    else -> "Pedir ayuda"
                                },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
            }
        }
        val localAlert = state.alertState.alerta
        val onlineAlert = state.latestSent
        if (localAlert != null && (localAlert.enProceso ||
                localAlert.creadaEnEpochMillis >= (onlineAlert?.time ?: 0L))) {
            item("alert") { ActiveAlertCard(localAlert) { onRetry(localAlert.id) } }
        } else if (onlineAlert != null) {
            item("alert") { LatestOnlineAlertCard(onlineAlert) }
        }
        item("trusted-contacts") {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                OutlinedButton(onClick = { onNavigate(EmergencySection.CONTACTS) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                    Text("Personas de confianza" + state.trusted.pending.orEmpty().size.takeIf { it > 0 }?.let { " · $it por confirmar" }.orEmpty(),
                        style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item("primary-call") {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmergencyWhite,
                    border = BorderStroke(1.dp, EmergencyOutline),
                ) {
                    EmergencyActionRow(
                        EmergencySymbol.PHONE,
                        state.primaryContact?.let { "Llamar a ${it.nombre}" }
                            ?: "Elegir a quién llamar",
                        state.primaryContact?.telefono ?: "Añade una persona de confianza",
                    ) {
                        if (state.primaryContact != null) onDialPrimary()
                        else onNavigate(EmergencySection.CONTACTS)
                    }
                }
            }
        }
        if (basicReady) item("preparation") {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                Surface(color = EmergencyWhite, shape = RoundedCornerShape(16.dp)) {
                    EmergencyActionRow(EmergencySymbol.CHECK, "Preparar mi ayuda") {
                        onNavigate(EmergencySection.PREPARATION)
                    }
                }
            }
        }
        item("official-toggle") {
            Column(Modifier.padding(horizontal = 24.dp)) {
                OutlinedButton(
                    onClick = { onNavigate(EmergencySection.SERVICES) },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
                ) {
                    EmergencyIcon(EmergencySymbol.PHONE, tint = EmergencyBlue)
                    Spacer(Modifier.width(10.dp))
                    Text("Servicios de emergencia")
                }
            }
        }
    }
    if (confirmAlert) {
        AlertDialog(
            onDismissRequest = { confirmAlert = false },
            title = { Text("¿Enviar el aviso de ayuda?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Si tienes internet por Wi-Fi o datos móviles, enviaremos una alarma. Si falta conexión o no se confirma la recepción, usaremos SMS. Puedes repetir el aviso cada minuto.")
                    if (state.trusted.settings?.address.isNullOrBlank())
                        Text("Como no hay un domicilio guardado, la alerta por internet puede pedir permiso para compartir tu ubicación. El SMS no incluye tu ubicación actual.")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmAlert = false
                        onActivate()
                    },
                ) { Text("Enviar aviso") }
            },
            dismissButton = {
                TextButton(onClick = { confirmAlert = false }, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") }
            },
        )
    }
    if (showPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showPermissionRationale = false },
            title = { Text("Permiso para enviar SMS") },
            text = {
                Text(
                    (if (activateAfterPermission) "Si aceptas, se iniciará el envío.\n\n"
                    else "Activar este permiso no envía SMS.\n\n") +
                        "NONNO enviará tu mensaje a las personas que elegiste. Necesitas señal y saldo o plan en este teléfono.\n\nNo necesitas internet.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionRationale = false
                        permissionLauncher.launch(Manifest.permission.SEND_SMS)
                    },
                ) {
                    Text("Permitir envío de SMS")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionRationale = false }, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") }
            },
        )
    }
    if (showPermissionDenied) {
        AlertDialog(
            onDismissRequest = { showPermissionDenied = false },
            title = { Text("Permiso de SMS denegado") },
            text = {
                Text(
                    "Para enviar el aviso, activa el permiso SMS en los ajustes de NONNO. Entra a Permisos y selecciona SMS.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDenied = false
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    },
                ) {
                    Text("Abrir Ajustes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDenied = false }) { Text("Entendido") }
            },
        )
    }
}

@Composable
internal fun EmergencyServicesScreen(numbers: List<NumeroOficial>, onBack: () -> Unit, dial: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().background(EmergencyBackground)) {
        item { EmergencyTopBar("Servicios de emergencia", onBack) }
        items(numbers.size) { index ->
            val number = numbers[index]
            OfficialCallRow(number) { dial(number.id) }
            HorizontalDivider(color = EmergencyOutline)
        }
    }
}

@Composable
private fun OfficialCallRow(number: NumeroOficial, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = EmergencyWhite,
        modifier =
            Modifier.fillMaxWidth().semantics {
                contentDescription = "${number.nombre}: ${number.telefono}"
            },
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                number.telefono,
                style = MaterialTheme.typography.titleLarge,
                color = EmergencyTextPrimary,
                modifier = Modifier.widthIn(min = 48.dp),
            )
            Text(
                number.nombre,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            EmergencyIcon(EmergencySymbol.PHONE, tint = EmergencyTextSecondary)
        }
    }
}

@Composable
private fun LatestOnlineAlertCard(alert: SentEmergencyAlert) {
    Surface(
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).fillMaxWidth(),
        color = EmergencyWhite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, EmergencyOutline),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Última alerta enviada", style = MaterialTheme.typography.titleMedium)
            Text(formatSentAlertTime(alert.time), style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary)
            alert.contacts.forEach { contact ->
                Text(
                    "${contact.name}: " + when {
                        contact.confirmed -> "Confirmó que va en camino"
                        contact.received -> "Recibida en su teléfono"
                        else -> "Sin confirmación de recepción"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

@Composable
private fun ActiveAlertCard(alert: AlertaLocal, onRetry: () -> Unit) {
    val context = LocalContext.current
    val errors = alert.destinatarios.any { it.estado == EstadoDestinatario.ERROR }
    val color =
        if (alert.enProceso) EmergencyAmber else if (errors) EmergencyRed else EmergencyGreen
    Surface(
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).fillMaxWidth(),
        color = EmergencyWhite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, EmergencyOutline),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Última alerta · SMS", style = MaterialTheme.typography.titleMedium)
            Text(formatSentAlertTime(alert.creadaEnEpochMillis), style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary)
            Text(
                if (alert.enProceso) "Alerta en proceso"
                else if (errors) "Hay SMS sin confirmar o con errores" else "SMS enviados",
                style = MaterialTheme.typography.titleMedium,
                color = color,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            alert.destinatarios.forEach { dest ->
                Column {
                    Text(dest.nombre, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        when (dest.estado) {
                            EstadoDestinatario.EN_PROCESO -> dest.error ?: "Enviando… (intento ${dest.intento})"
                            EstadoDestinatario.ENVIADO -> "Enviado"
                            EstadoDestinatario.ERROR -> dest.error ?: "Error de envío"
                            EstadoDestinatario.ENTREGA_REPORTADA ->
                                "Recepción informada por el operador"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            if (dest.estado == EstadoDestinatario.ERROR) EmergencyRed
                            else EmergencyTextSecondary,
                    )
                    if (dest.estado == EstadoDestinatario.ERROR) {
                        OutlinedButton(onClick = {
                            val draft = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", dest.telefono, null))
                                .putExtra("sms_body", alert.smsBody())
                            try {
                                context.startActivity(draft)
                            } catch (_: android.content.ActivityNotFoundException) {
                                android.widget.Toast.makeText(context, "No hay una aplicación de SMS disponible.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }) { Text("Abrir Mensajes para ${dest.nombre}") }
                    }
                }
            }
            Text(
                "El envío no confirma lectura ni asistencia.",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )
            if (errors && !alert.enProceso) {
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyRed),
                ) {
                    Text("Reintentar SMS sin confirmar o fallidos")
                }
            }
        }
    }
}

private fun formatSentAlertTime(time: Long): String = java.text.DateFormat.getDateTimeInstance(
    java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale.forLanguageTag("es-PE"),
).format(java.util.Date(time))
