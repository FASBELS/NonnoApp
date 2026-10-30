package com.example.nonnoapp.emergency.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.emergency.domain.ConfiguracionAlerta
import com.example.nonnoapp.emergency.domain.EstadoLineas

/**
 * Configuration screen for alert message, home reference address, and SIM line
 * selection. Allows saving incomplete drafts; activation validates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EmergencyConfigScreen(
    currentConfig: ConfiguracionAlerta?,
    lineState: EstadoLineas,
    onSave: (mensaje: String, domicilio: String, subscriptionId: Int?) -> Unit,
    onBack: () -> Unit,
    onRequestSimPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mensaje by rememberSaveable { mutableStateOf(currentConfig?.mensaje ?: "") }
    var domicilio by rememberSaveable { mutableStateOf(currentConfig?.referenciaDomicilio ?: "") }
    var selectedSubId by rememberSaveable { mutableStateOf(currentConfig?.subscriptionId) }
    var saved by remember { mutableStateOf(false) }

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
                Text("Configuración", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(72.dp))
            }
        }

        // ── Form ────────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Message
            Text(
                text = "Mensaje de emergencia",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Este mensaje se enviará por SMS a tus contactos.",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )
            OutlinedTextField(
                value = mensaje,
                onValueChange = { mensaje = it; saved = false },
                label = { Text("Escribe tu mensaje de ayuda") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmergencyRed,
                    focusedLabelColor = EmergencyRed,
                    cursorColor = EmergencyRed,
                ),
            )

            HorizontalDivider(color = EmergencyOutline)

            // Address
            Text(
                text = "Referencia de domicilio",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Ayuda a que tus contactos te localicen.",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )
            OutlinedTextField(
                value = domicilio,
                onValueChange = { domicilio = it; saved = false },
                label = { Text("Dirección o referencia") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmergencyRed,
                    focusedLabelColor = EmergencyRed,
                    cursorColor = EmergencyRed,
                ),
            )

            HorizontalDivider(color = EmergencyOutline)

            // SIM line info
            Text(
                text = "Línea SMS",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            SimLineStatusCard(lineState, selectedSubId) { selectedSubId = it; saved = false }
            if (!lineState.permisoLeerLineasConcedido) {
                OutlinedButton(onClick = onRequestSimPermission, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Permitir elegir SIM (opcional)")
                }
                Text("Si no das este permiso, puedes usar la línea SMS predeterminada del teléfono.", style = MaterialTheme.typography.bodyMedium)
            }
            if (lineState.lineas.isEmpty()) {
                TextButton(onClick = { selectedSubId = null; saved = false }) { Text("Usar línea predeterminada del sistema") }
            }

            // Validation hints
            if (mensaje.isBlank() || domicilio.isBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = EmergencyAmberLight),
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("⚠", fontSize = 22.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buildString {
                                if (mensaje.isBlank()) append("Falta el mensaje de emergencia. ")
                                if (domicilio.isBlank()) append("Falta la referencia de domicilio.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmergencyAmber,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // ── Save button ─────────────────────────────────────────────────────
        Button(
            onClick = {
                onSave(mensaje, domicilio, selectedSubId)
                saved = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (saved) EmergencyGreen else EmergencyRed,
            ),
        ) {
            Text(
                text = if (saved) "✓ Guardado" else "Guardar configuración",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }
}

// ── SIM line status card ────────────────────────────────────────────────────────

@Composable
private fun SimLineStatusCard(
    lineState: EstadoLineas,
    selectedSubId: Int?,
    onSelectLine: (Int?) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (lineState.permisoSmsConcedido) EmergencyGreenLight else EmergencyRedSurface,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (lineState.permisoSmsConcedido) "✅" else "🔒",
                    fontSize = 20.sp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (lineState.permisoSmsConcedido)
                        "Permiso SMS concedido"
                    else
                        "Permiso SMS pendiente",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (lineState.permisoSmsConcedido) EmergencyGreen else EmergencyRed,
                )
            }

            if (lineState.motivo != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = lineState.motivo!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
            }

            if (lineState.lineas.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Líneas disponibles:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                lineState.lineas.forEach { line ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedSubId == line.subscriptionId,
                            onClick = { onSelectLine(line.subscriptionId) },
                            colors = RadioButtonDefaults.colors(selectedColor = EmergencyRed),
                        )
                        Text(
                            text = "${line.nombre}${if (line.predeterminada) " (predeterminada)" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                // Default option
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selectedSubId == null,
                        onClick = { onSelectLine(null) },
                        colors = RadioButtonDefaults.colors(selectedColor = EmergencyRed),
                    )
                    Text("Línea predeterminada del sistema", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (lineState.lineaPredeterminadaDisponible) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Se usará la línea predeterminada del sistema.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
            }
        }
    }
}
