package com.example.nonnoapp.emergency.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.emergency.domain.*
import java.text.SimpleDateFormat
import java.util.*

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

// ── Main emergency screen ──────────────────────────────────────────────────────

/**
 * Primary composable for the emergency module. Shows the panic button,
 * live alert state, quick actions, navigation to sub-screens, and handles
 * the SEND_SMS permission rationale flow for elderly users (Task U-13).
 */
@OptIn(ExperimentalMaterial3Api::class)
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
) {
    val context = LocalContext.current
    var showPermissionRationale by remember { mutableStateOf(false) }
    var showPermissionDenied by remember { mutableStateOf(false) }
    LaunchedEffect(requestSmsPermission) {
        if (requestSmsPermission) {
            showPermissionRationale = true
            onPermissionPromptShown()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            onActivate()
        } else {
            showPermissionDenied = true
        }
    }

    val handlePanicClick: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS,
        ) == PackageManager.PERMISSION_GRANTED

        if (state.isDemonstration || hasPermission) {
            onActivate()
        } else {
            showPermissionRationale = true
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(EmergencyBackground),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        // ── Demo banner ─────────────────────────────────────────────────────
        if (state.isDemonstration) {
            item(key = "demo-banner") {
                DemoBanner()
            }
        }

        // ── Header ──────────────────────────────────────────────────────────
        item(key = "header") {
            EmergencyHeader()
        }

        // ── Panic button ────────────────────────────────────────────────────
        item(key = "panic") {
            PanicButton(
                isActivating = state.isActivating,
                hasActiveAlert = state.alertState.alerta?.enProceso == true,
                onClick = handlePanicClick,
            )
        }

        // ── Active alert status ─────────────────────────────────────────────
        val currentAlert = state.alertState.alerta
        if (currentAlert != null) {
            item(key = "alert-status") {
                ActiveAlertCard(
                    alert = currentAlert,
                    onRetry = { onRetry(currentAlert.id) },
                )
            }
        }

        // ── Quick actions ───────────────────────────────────────────────────
        item(key = "quick-call") {
            QuickCallSection(
                primaryContact = state.primaryContact,
                onDialPrimary = onDialPrimary,
            )
        }

        item(key = "official-calls") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Números oficiales de Perú", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Se abrirá el marcador. Tú confirmas la llamada.", style = MaterialTheme.typography.bodyMedium)
                state.officialNumbers.forEach { number ->
                    OutlinedButton(onClick = { onDialOfficial(number.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("${number.nombre}: ${number.telefono}", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        }

        // ── Navigation cards ────────────────────────────────────────────────
        item(key = "nav-cards") {
            NavigationCards(
                contactCount = state.contacts.size,
                hasConfig = state.configuration != null,
                historyCount = state.history.size,
                onNavigate = onNavigate,
            )
        }

        // ── Config summary ──────────────────────────────────────────────────
        val config = state.configuration
        if (config != null) {
            item(key = "config-summary") {
                ConfigSummaryCard(config)
            }
        }
    }

    // ── Permission Rationale Dialog (Task U-13) ─────────────────────────────
    if (showPermissionRationale) {
        AlertDialog(
            onDismissRequest = { showPermissionRationale = false },
            title = {
                Text(
                    text = "Permiso para enviar SMS",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            },
            text = {
                Text(
                    text = "Nonno necesita permiso para enviar SMS a los contactos habilitados de tus grupos seleccionados. El envío usa tu SIM, cobertura y saldo o plan.\n\nLa emergencia funciona sin internet y guarda su configuración en este dispositivo.",
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionRationale = false
                        permissionLauncher.launch(Manifest.permission.SEND_SMS)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                ) {
                    Text("Permitir envío de SMS", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionRationale = false }) {
                    Text("Cancelar")
                }
            },
        )
    }

    // ── Permission Denied Dialog (Task U-13) ────────────────────────────────
    if (showPermissionDenied) {
        AlertDialog(
            onDismissRequest = { showPermissionDenied = false },
            title = {
                Text(
                    text = "Permiso de SMS denegado",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = EmergencyRed,
                )
            },
            text = {
                Text(
                    text = "Sin el permiso de SMS, la aplicación no podrá enviar los mensajes de auxilio en una emergencia.\n\nPara activarlo manualmente:\n1. Toca 'Abrir Ajustes'\n2. Entra a 'Permisos'\n3. Activa 'SMS'",
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDenied = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
                ) {
                    Text("Abrir Ajustes", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDenied = false }) {
                    Text("Entendido")
                }
            },
        )
    }
}

// ── Demo banner ─────────────────────────────────────────────────────────────────

@Composable
private fun DemoBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = DemoBannerBackground,
        contentColor = DemoBannerText,
    ) {
        Text(
            text = "⚠ Demostración: no se enviarán SMS ni se realizarán llamadas",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

// ── Header ──────────────────────────────────────────────────────────────────────

@Composable
private fun EmergencyHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(EmergencyRed, EmergencyRedDark)
                )
            )
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        Column {
            Text(
                text = "🚨 Emergencia",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pulsa el botón para alertar a tus contactos",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

// ── Panic button ────────────────────────────────────────────────────────────────

@Composable
private fun PanicButton(
    isActivating: Boolean,
    hasActiveAlert: Boolean,
    onClick: () -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "panic-pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val enabled = !isActivating && !hasActiveAlert
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size((160 * if (enabled) pulseScale else 1f).dp)
                .semantics { contentDescription = "Botón de pánico: enviar alerta de emergencia" },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = EmergencyRed,
                contentColor = Color.White,
                disabledContainerColor = EmergencyRed.copy(alpha = 0.5f),
                disabledContentColor = Color.White.copy(alpha = 0.7f),
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 8.dp,
                pressedElevation = 2.dp,
            ),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isActivating) "Enviando…" else if (hasActiveAlert) "Alerta activa" else "SOS",
                    fontSize = if (hasActiveAlert) 22.sp else 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (!isActivating && !hasActiveAlert) {
                    Text(
                        text = "PULSAR",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

// ── Active alert card ───────────────────────────────────────────────────────────

@Composable
private fun ActiveAlertCard(alert: AlertaLocal, onRetry: () -> Unit) {
    val hasErrors = alert.destinatarios.any { it.estado == EstadoDestinatario.ERROR }
    val allDone = alert.destinatarios.none { it.estado == EstadoDestinatario.EN_PROCESO }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hasErrors) Color(0xFFFFF3F3) else if (allDone) EmergencyGreenLight else Color(0xFFFFF8E1),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (alert.enProceso) "⏳ Alerta en proceso" else if (hasErrors) "⚠ Envíos con errores" else "✅ Alerta completada",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (hasErrors) EmergencyRed else if (allDone) EmergencyGreen else EmergencyAmber,
            )
            Spacer(Modifier.height(8.dp))

            alert.destinatarios.forEach { dest ->
                RecipientStatusRow(dest)
            }

            if (hasErrors && !alert.enProceso) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyAmber),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("🔄 Reintentar envíos fallidos", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun RecipientStatusRow(dest: ResultadoDestinatario) {
    val (icon, color) = when (dest.estado) {
        EstadoDestinatario.EN_PROCESO -> "⏳" to EmergencyAmber
        EstadoDestinatario.ENVIADO -> "✅" to EmergencyGreen
        EstadoDestinatario.ERROR -> "❌" to EmergencyRed
        EstadoDestinatario.ENTREGA_REPORTADA -> "📬" to Color(0xFF1565C0)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = icon, fontSize = 20.sp)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dest.nombre,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when (dest.estado) {
                    EstadoDestinatario.EN_PROCESO -> "Enviando… (intento ${dest.intento})"
                    EstadoDestinatario.ENVIADO -> "Enviado"
                    EstadoDestinatario.ERROR -> dest.error ?: "Error"
                    EstadoDestinatario.ENTREGA_REPORTADA -> "Entrega reportada"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
    }
}

// ── Quick call section ──────────────────────────────────────────────────────────

@Composable
private fun QuickCallSection(
    primaryContact: ContactoEmergencia?,
    onDialPrimary: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = EmergencyWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = primaryContact != null, onClick = onDialPrimary)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (primaryContact != null) EmergencyGreen else EmergencyOutline),
                contentAlignment = Alignment.Center,
            ) {
                Text("📞", fontSize = 22.sp)
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Llamar contacto principal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = primaryContact?.let { "${it.nombre} — ${it.telefono}" } ?: "Sin contacto configurado",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ── Navigation cards ────────────────────────────────────────────────────────────

@Composable
private fun NavigationCards(
    contactCount: Int,
    hasConfig: Boolean,
    historyCount: Int,
    onNavigate: (EmergencySection) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Configuración",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp),
        )

        NavCard(
            icon = "👥",
            title = "Contactos de emergencia",
            subtitle = if (contactCount > 0) "$contactCount contacto(s)" else "Sin contactos",
            showWarning = contactCount == 0,
            onClick = { onNavigate(EmergencySection.CONTACTS) },
        )

        NavCard(
            icon = "⚙",
            title = "Mensaje y domicilio",
            subtitle = if (hasConfig) "Configurado" else "Sin configurar",
            showWarning = !hasConfig,
            onClick = { onNavigate(EmergencySection.CONFIG) },
        )

        NavCard(
            icon = "📋",
            title = "Historial de alertas",
            subtitle = if (historyCount > 0) "$historyCount alerta(s)" else "Sin alertas previas",
            showWarning = false,
            onClick = { onNavigate(EmergencySection.HISTORY) },
        )
    }
}

@Composable
private fun NavCard(
    icon: String,
    title: String,
    subtitle: String,
    showWarning: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (showWarning) EmergencyAmberLight else EmergencyWhite,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = icon, fontSize = 28.sp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = EmergencyTextSecondary)
            }
            if (showWarning) {
                Text("⚠", fontSize = 22.sp)
            }
            Text("›", fontSize = 24.sp, color = EmergencyTextSecondary)
        }
    }
}

// ── Configuration summary ───────────────────────────────────────────────────────

@Composable
private fun ConfigSummaryCard(config: ConfiguracionAlerta) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = EmergencyWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Mensaje configurado", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "\"${config.mensaje}\"",
                style = MaterialTheme.typography.bodyLarge,
                color = EmergencyTextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "📍 ${config.referenciaDomicilio}",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )
        }
    }
}
