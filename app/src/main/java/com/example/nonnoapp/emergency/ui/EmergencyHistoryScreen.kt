package com.example.nonnoapp.emergency.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.emergency.domain.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * History screen showing past emergency alerts, ordered from most recent.
 * Each card shows the alert origin, time, message, and per-recipient status.
 */
@Composable
internal fun EmergencyHistoryScreen(
    history: List<AlertaLocal>,
    onRetry: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().background(EmergencyBackground)) {
        // ── Top bar ─────────────────────────────────────────────────────────
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = EmergencyRed,
            contentColor = Color.White,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                    Text("← Volver", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text("Historial", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(72.dp))
            }
        }

        // ── Content ─────────────────────────────────────────────────────────
        if (history.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("📋", fontSize = 56.sp)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Sin alertas previas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Las alertas enviadas aparecerán aquí",
                    style = MaterialTheme.typography.bodyLarge,
                    color = EmergencyTextSecondary,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                items(history, key = { it.id }) { alert ->
                    HistoryAlertCard(alert = alert, onRetry = { onRetry(alert.id) })
                }
            }
        }
    }
}

// ── History alert card ──────────────────────────────────────────────────────────

@Composable
private fun HistoryAlertCard(alert: AlertaLocal, onRetry: () -> Unit) {
    val hasErrors = alert.destinatarios.any { it.estado == EstadoDestinatario.ERROR }
    val allDone = alert.destinatarios.none { it.estado == EstadoDestinatario.EN_PROCESO }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = EmergencyWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (statusIcon, statusColor) = when {
                        alert.enProceso -> "⏳" to EmergencyAmber
                        hasErrors -> "⚠" to EmergencyRed
                        else -> "✅" to EmergencyGreen
                    }
                    Text(statusIcon, fontSize = 22.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            alert.enProceso -> "En proceso"
                            hasErrors -> "Con errores"
                            else -> "Completada"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                    )
                }
                Text(
                    text = dateFormat.format(Date(alert.creadaEnEpochMillis)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
            }

            Spacer(Modifier.height(8.dp))

            // Origin badge
            val originLabel = when (alert.origen) {
                OrigenAlerta.PANTALLA -> "📱 Pantalla"
                OrigenAlerta.WIDGET -> "📌 Widget"
                OrigenAlerta.PRUEBA -> "🧪 Prueba"
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFF0F0F0),
            ) {
                Text(
                    text = originLabel,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(8.dp))

            // Message
            Text(
                text = "\"${alert.mensaje}\"",
                style = MaterialTheme.typography.bodyLarge,
                color = EmergencyTextPrimary,
            )
            Text(
                text = "📍 ${alert.referenciaDomicilio}",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = EmergencyOutline)
            Spacer(Modifier.height(8.dp))

            // Recipients
            Text(
                text = "Destinatarios (${alert.destinatarios.size})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))

            alert.destinatarios.forEach { dest ->
                HistoryRecipientRow(dest)
            }

            // Retry button
            if (hasErrors && !alert.enProceso) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyAmber),
                ) {
                    Text("🔄 Reintentar envíos fallidos", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun HistoryRecipientRow(dest: ResultadoDestinatario) {
    val (icon, label, color) = when (dest.estado) {
        EstadoDestinatario.EN_PROCESO -> Triple("⏳", "Enviando… (intento ${dest.intento})", EmergencyAmber)
        EstadoDestinatario.ENVIADO -> Triple("✅", "Enviado", EmergencyGreen)
        EstadoDestinatario.ERROR -> Triple("❌", dest.error ?: "Error", EmergencyRed)
        EstadoDestinatario.ENTREGA_REPORTADA -> Triple("📬", "Entrega reportada", Color(0xFF1565C0))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 16.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = dest.nombre,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
