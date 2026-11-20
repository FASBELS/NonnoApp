package com.example.nonnoapp.features.emergency.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.core.content.ContextCompat
import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.NumeroOficial
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients

@Composable
internal fun EmergencyHomeScreen(
    state: EmergencyUiState,
    onActivate: () -> Unit,
    onRetry: (String) -> Unit,
    onDialPrimary: () -> Unit,
    onNavigate: (EmergencySection) -> Unit,
    onDialOfficial: (String) -> Unit,
    requestSmsPermission: Boolean,
    onPermissionPromptShown: () -> Unit,
    modifier: Modifier = Modifier,
    onExit: (() -> Unit)? = null,
    onRefreshLines: () -> Unit = {},
) {
    val context = LocalContext.current
    var showPermissionRationale by remember { mutableStateOf(false) }
    var showPermissionDenied by remember { mutableStateOf(false) }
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
                if (activateAfterPermission) onActivate()
            } else showPermissionDenied = true
        }
    val activate = {
        val missingSetup = state.preparationSteps().take(3).firstOrNull { !it.complete }
        if (missingSetup != null) onNavigate(EmergencySection.PREPARATION)
        else if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
                PackageManager.PERMISSION_GRANTED
        ) {
            onActivate()
        } else {
            activateAfterPermission = true
            showPermissionRationale = true
        }
    }
    val recipients = selectedEmergencyRecipients(state.contacts, state.groups)
    var showOfficialCalls by rememberSaveable { mutableStateOf(false) }
    val basicReady = state.preparationSteps().take(3).all { it.complete }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(EmergencyBackground),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item("heading") {
            EmergencyTopBar("Emergencia", onExit)
            Text(
                "Pide ayuda a alguien de confianza.",
                Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = EmergencyTextSecondary,
            )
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
                    onClick = activate,
                    enabled = !state.isActivating && state.alertState.alerta?.enProceso != true,
                    modifier =
                        Modifier.fillMaxWidth().heightIn(min = 112.dp).semantics {
                            contentDescription = if (basicReady) "Pedir ayuda por mensaje SMS, SOS" else "Preparar mi ayuda, sin enviar mensajes"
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
                        EmergencyIcon(if (basicReady) EmergencySymbol.MESSAGE else EmergencySymbol.CONTACT,
                            Modifier.size(32.dp), tint = androidx.compose.ui.graphics.Color.White)
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    state.isActivating -> "Enviando aviso…"
                                    state.alertState.alerta?.enProceso == true ->
                                        "Alerta en proceso"
                                    !basicReady -> "Preparar mi ayuda"
                                    else -> "Pedir ayuda"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (basicReady) "Enviar mensaje de ayuda" else "Elige personas y guarda tus datos",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    if (basicReady) "Envía tu mensaje y domicilio por SMS."
                    else "Preparar tus datos no envía mensajes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
            }
        }
        state.alertState.alerta?.let { alert ->
            item("alert") { ActiveAlertCard(alert) { onRetry(alert.id) } }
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
        item("preparation") {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                Text("Preparar mi ayuda", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Surface(color = EmergencyWhite, shape = RoundedCornerShape(16.dp)) {
                    Column {
                        EmergencyActionRow(EmergencySymbol.GROUP, "Personas y grupos",
                            "Añadir contactos y elegir a quién avisar") { onNavigate(EmergencySection.PEOPLE_MENU) }
                        HorizontalDivider(color = EmergencyOutline)
                        EmergencyActionRow(EmergencySymbol.MESSAGE, "Mensaje y domicilio",
                            "Qué enviar y dónde encontrarte") { onNavigate(EmergencySection.CONFIG_MENU) }
                    }
                }
                TextButton(onClick = { onNavigate(EmergencySection.PREPARATION) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    EmergencyIcon(EmergencySymbol.CHECK, tint = EmergencyBlue)
                    Spacer(Modifier.width(10.dp))
                    Text("Comprobar mi preparación")
                }
            }
        }
        item("official-toggle") {
            Column(Modifier.padding(horizontal = 24.dp)) {
                OutlinedButton(
                    onClick = { showOfficialCalls = !showOfficialCalls },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
                ) {
                    EmergencyIcon(EmergencySymbol.PHONE, tint = EmergencyBlue)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (showOfficialCalls) "Ocultar números de emergencia"
                        else "Servicios de emergencia",
                    )
                }
            }
        }
        if (showOfficialCalls) {
            item("calls") {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    SectionHeading(
                        "Servicios de emergencia",
                        "El marcador se abrirá para que confirmes la llamada.",
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmergencyWhite,
                        border = BorderStroke(1.dp, EmergencyOutline),
                    ) {
                        Column {
                            state.officialNumbers.forEachIndexed { index, number ->
                                if (index > 0)
                                    HorizontalDivider(
                                        Modifier.padding(horizontal = 16.dp),
                                        color = EmergencyOutline,
                                    )
                                OfficialCallRow(number) { onDialOfficial(number.id) }
                            }
                        }
                    }
                }
            }
        }
        item("history") {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                TextButton(
                    onClick = { onNavigate(EmergencySection.HISTORY) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    EmergencyIcon(EmergencySymbol.HISTORY, tint = EmergencyBlue)
                    Spacer(Modifier.width(10.dp))
                    Text("Avisos anteriores")
                }
            }
        }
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
                TextButton(onClick = { showPermissionRationale = false }) { Text("Cancelar") }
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
private fun SectionHeading(title: String, description: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(6.dp))
    Text(description, style = MaterialTheme.typography.bodyMedium, color = EmergencyTextSecondary)
    Spacer(Modifier.height(16.dp))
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
private fun ActiveAlertCard(alert: AlertaLocal, onRetry: () -> Unit) {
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
            Text(
                if (alert.enProceso) "Alerta en proceso"
                else if (errors) "Envíos con errores" else "SMS enviados",
                style = MaterialTheme.typography.titleMedium,
                color = color,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            alert.destinatarios.forEach { dest ->
                Column {
                    Text(dest.nombre, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        when (dest.estado) {
                            EstadoDestinatario.EN_PROCESO -> "Enviando… (intento ${dest.intento})"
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
                    Text("Reintentar envíos fallidos")
                }
            }
        }
    }
}
