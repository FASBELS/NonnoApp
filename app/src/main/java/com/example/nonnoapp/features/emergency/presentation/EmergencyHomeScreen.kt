package com.example.nonnoapp.features.emergency.presentation

import com.example.nonnoapp.core.ui.components.NonnoCancelButton
import com.example.nonnoapp.core.ui.components.NonnoConfirmButton

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import com.example.nonnoapp.R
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
import com.example.nonnoapp.features.emergency.domain.draftBody
import com.example.nonnoapp.features.emergency.domain.normalizedSmsRecipients
import com.example.nonnoapp.features.emergency.domain.ContactoEmergencia
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    val alertLabel = stringResource(R.string.emergency_widget_alert)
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
    val recipients = if (state.trusted.identityRegistered) state.trusted.contacts.mapNotNull { it.local() }.normalizedSmsRecipients()
        else selectedEmergencyRecipients(state.contacts, state.groups)
    val basicReady = state.trusted.contacts.isNotEmpty() || state.preparationSteps().take(3).all { it.complete }
    // Domicilio opcional con contactos sincronizados; lo demás es necesario para avisar.
    val needsPreparation = basicReady && state.preparationSteps()
        .filter { it.title != "Referencia de domicilio" || !state.trusted.identityRegistered }
        .any { !it.complete }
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
                        if (basicReady) onActivate()
                        else onNavigate(EmergencySection.PREPARATION)
                    },
                    enabled = !state.isActivating,
                    modifier =
                        Modifier.fillMaxWidth().heightIn(min = 112.dp).semantics {
                            contentDescription = if (basicReady) alertLabel else "Preparar mi ayuda"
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
                        if (basicReady) {
                            Image(
                                painter = painterResource(R.drawable.ic_alert_siren),
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                            )
                        } else {
                            EmergencyIcon(EmergencySymbol.CONTACT, Modifier.size(32.dp),
                                tint = androidx.compose.ui.graphics.Color.White)
                        }
                        Text(
                                when {
                                    state.isActivating -> "Enviando aviso…"
                                    !basicReady -> "Preparar mi ayuda"
                                    else -> alertLabel
                                },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
            }
        }
        if (needsPreparation) item("prepare-first") {
            Surface(
                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp).fillMaxWidth(),
                color = EmergencyWhite,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EmergencyAmber),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Falta preparar tu ayuda", style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = { onNavigate(EmergencySection.PREPARATION) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyBlue),
                    ) { Text("Preparar mi ayuda", style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
        val localAlert = state.alertState.alerta
        val onlineAlert = state.latestSent
        val silentSms = localAlert != null && onlineAlert != null &&
            onlineAlert.contacts.isNotEmpty() && onlineAlert.contacts.all { it.received } &&
            kotlin.math.abs(onlineAlert.time - localAlert.creadaEnEpochMillis) < 60_000L
        if (localAlert != null && !silentSms && (localAlert.enProceso ||
                localAlert.creadaEnEpochMillis >= (onlineAlert?.time ?: 0L))) {
            item("alert") { ActiveAlertCard(localAlert, { onRetry(localAlert.id) }) { onNavigate(EmergencySection.PREPARATION) } }
        } else if (onlineAlert != null) {
            item("alert") { LatestOnlineAlertCard(onlineAlert) }
            // El SMS paralelo pasa desapercibido si la alerta online llegó a todos.
            val onlineReachedAll = onlineAlert.contacts.isNotEmpty() && onlineAlert.contacts.all { it.received }
            if (localAlert != null && !onlineReachedAll &&
                kotlin.math.abs(onlineAlert.time - localAlert.creadaEnEpochMillis) < 60_000L &&
                localAlert.destinatarios.any {
                    it.estado == EstadoDestinatario.ERROR || it.estado == EstadoDestinatario.ENVIADO
                }) {
                item("lastSms") { ActiveAlertCard(localAlert, { onRetry(localAlert.id) }) { onNavigate(EmergencySection.PREPARATION) } }
            }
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
        if (basicReady && !needsPreparation) item("preparation") {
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
    if (showPermissionRationale) {
        com.example.nonnoapp.core.ui.components.NonnoConfirmDialog(
            title = "Permiso de SMS",
            message = "Así NONNO puede avisar a tus contactos aunque no tengas internet.",
            confirmText = "Permitir",
            onConfirm = {
                showPermissionRationale = false
                permissionLauncher.launch(Manifest.permission.SEND_SMS)
            },
            onDismiss = { showPermissionRationale = false },
        )
    }
    if (showPermissionDenied) {
        com.example.nonnoapp.core.ui.components.NonnoConfirmDialog(
            title = "Falta el permiso de SMS",
            message = "Actívalo en Ajustes, en Permisos, SMS.",
            confirmText = "Abrir Ajustes",
            onConfirm = {
                showPermissionDenied = false
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
            onDismiss = { showPermissionDenied = false },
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

internal fun messageDraft(phone: String, body: String): Intent =
    Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", phone, null)).putExtra("sms_body", body)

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
private fun ActiveAlertCard(alert: AlertaLocal, onRetry: () -> Unit, onPrepare: () -> Unit) {
    val context = LocalContext.current
    val failed = alert.destinatarios.filter { it.estado == EstadoDestinatario.ERROR }
    val permissionMissing = failed.any { it.error?.contains("permiso", ignoreCase = true) == true }
    val total = alert.destinatarios.size
    val delivered = alert.destinatarios.count { it.estado == EstadoDestinatario.ENTREGA_REPORTADA }
    val (title, color) = when {
        alert.enProceso -> "Enviando SMS…" to EmergencyAmber
        failed.size == total -> "El SMS no se pudo enviar" to EmergencyRed
        failed.isNotEmpty() -> "El SMS no llegó a ${failed.size} de $total contactos" to EmergencyRed
        delivered == total -> "SMS entregado a ${if (total == 1) "tu contacto" else "tus $total contactos"}" to EmergencyGreen
        else -> "SMS enviado. Esperando confirmación de entrega" to EmergencyAmber
    }
    Surface(
        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).fillMaxWidth(),
        color = EmergencyWhite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (failed.isNotEmpty()) EmergencyRed else EmergencyOutline),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = color,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(formatSentAlertTime(alert.creadaEnEpochMillis), style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary)
            if (failed.isNotEmpty() && !alert.enProceso) {
                if (permissionMissing) {
                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                        context, Manifest.permission.SEND_SMS,
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) Text("El teléfono bloqueó los SMS de NONNO.", style = MaterialTheme.typography.bodyLarge)
                    Button(
                        onClick = {
                            if (granted) context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                            ) else onPrepare()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyBlue),
                    ) { Text(if (granted) "Permitir SMS en Ajustes" else "Preparar mi ayuda", style = MaterialTheme.typography.titleMedium) }
                } else {
                    Text("Llama a quien no recibió el SMS.", style = MaterialTheme.typography.bodyLarge)
                }
                failed.forEach { dest ->
                    Button(
                        onClick = {
                            val dial = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", dest.telefono, null))
                            try {
                                context.startActivity(dial)
                            } catch (_: android.content.ActivityNotFoundException) {
                                android.widget.Toast.makeText(context, "No hay un marcador disponible.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                    ) {
                        EmergencyIcon(EmergencySymbol.PHONE, tint = androidx.compose.ui.graphics.Color.White)
                        Spacer(Modifier.width(10.dp))
                        Text("Llamar a ${dest.nombre}", style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (!permissionMissing) {
                    TextButton(onClick = onRetry) { Text("Intentar de nuevo") }
                }
            }
        }
    }
}

private fun formatSentAlertTime(time: Long): String = java.text.DateFormat.getDateTimeInstance(
    java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale.forLanguageTag("es-PE"),
).format(java.util.Date(time))
