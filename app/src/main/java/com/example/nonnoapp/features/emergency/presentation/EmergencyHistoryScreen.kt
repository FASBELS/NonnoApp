package com.example.nonnoapp.features.emergency.presentation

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
import com.example.nonnoapp.features.emergency.domain.AlertaLocal
import com.example.nonnoapp.features.emergency.domain.EstadoDestinatario
import com.example.nonnoapp.features.emergency.domain.OrigenAlerta
import com.example.nonnoapp.features.emergency.domain.ResultadoDestinatario
import java.text.SimpleDateFormat
import java.util.*

@Composable
internal fun EmergencyHistoryScreen(
    history: List<AlertaLocal>,
    onRetry: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().background(EmergencyBackground)) {
        EmergencyTopBar("Historial de alertas", onBack)

        if (history.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                EmergencyEmptyState(
                    EmergencySymbol.HISTORY,
                    "Sin alertas previas",
                    "Aquí podrás revisar cuándo avisaste a tus contactos y el resultado de cada SMS.",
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

@Composable
private fun HistoryAlertCard(alert: AlertaLocal, onRetry: () -> Unit) {
    val hasErrors = alert.destinatarios.any { it.estado == EstadoDestinatario.ERROR }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = EmergencyWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, EmergencyOutline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val statusColor =
                        when {
                            alert.enProceso -> EmergencyAmber
                            hasErrors -> EmergencyRed
                            else -> EmergencyGreen
                        }
                    Text(
                        text =
                            when {
                                alert.enProceso -> "En proceso"
                                hasErrors -> "Con errores"
                                else -> "SMS enviados"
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

            val originLabel =
                when (alert.origen) {
                    OrigenAlerta.PANTALLA -> "Desde la app"
                    OrigenAlerta.WIDGET -> "Desde el widget"
                    OrigenAlerta.PRUEBA -> "Prueba"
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

            Text(
                text = "\"${alert.mensaje}\"",
                style = MaterialTheme.typography.bodyLarge,
                color = EmergencyTextPrimary,
            )
            Text(
                text = alert.referenciaDomicilio,
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = EmergencyOutline)
            Spacer(Modifier.height(8.dp))

            Text(
                text = "Destinatarios (${alert.destinatarios.size})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))

            alert.destinatarios.forEach { dest ->
                HistoryRecipientRow(dest)
            }

            Text(
                "El envío no confirma lectura ni asistencia.",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )

            if (hasErrors && !alert.enProceso) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmergencyAmber),
                ) {
                    Text(
                        "Reintentar envíos fallidos",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRecipientRow(dest: ResultadoDestinatario) {
    val (label, color) =
        when (dest.estado) {
            EstadoDestinatario.EN_PROCESO -> "Enviando… (intento ${dest.intento})" to EmergencyAmber
            EstadoDestinatario.ENVIADO -> "Enviado" to EmergencyGreen
            EstadoDestinatario.ERROR -> (dest.error ?: "Error") to EmergencyRed
            EstadoDestinatario.ENTREGA_REPORTADA ->
                "Recepción informada por el operador" to EmergencyGreen
        }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = dest.nombre,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
