package com.example.nonnoapp.features.emergency.presentation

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.features.emergency.domain.ConfiguracionAlerta
import com.example.nonnoapp.features.emergency.domain.EstadoLineas

internal enum class EmergencyConfigPart { ALL, MESSAGE, ADDRESS, PHONE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EmergencyConfigScreen(
    currentConfig: ConfiguracionAlerta?,
    lineState: EstadoLineas,
    onSave: (mensaje: String, domicilio: String, subscriptionId: Int?) -> Unit,
    onBack: () -> Unit,
    onRequestSimPermission: () -> Unit,
    modifier: Modifier = Modifier,
    saveState: EmergencyEditState = EmergencyEditState.Idle,
    onRequestSmsPermission: () -> Unit = {},
    part: EmergencyConfigPart = EmergencyConfigPart.ALL,
    title: String? = null,
    header: @Composable ColumnScope.() -> Unit = {},
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    var mensaje by rememberSaveable { mutableStateOf(currentConfig?.mensaje ?: "") }
    var domicilio by rememberSaveable { mutableStateOf(currentConfig?.referenciaDomicilio ?: "") }
    var selectedSubId by rememberSaveable { mutableStateOf(currentConfig?.subscriptionId) }
    var baselineMessage by rememberSaveable { mutableStateOf(currentConfig?.mensaje ?: "") }
    var baselineAddress by rememberSaveable {
        mutableStateOf(currentConfig?.referenciaDomicilio ?: "")
    }
    var baselineSub by rememberSaveable { mutableStateOf(currentConfig?.subscriptionId) }
    var leaveAfterSave by rememberSaveable { mutableStateOf(false) }
    var showPhoneOptions by rememberSaveable { mutableStateOf(part == EmergencyConfigPart.PHONE) }
    val saving = saveState == EmergencyEditState.Saving
    val dirty =
        mensaje != baselineMessage || domicilio != baselineAddress || selectedSubId != baselineSub
    LaunchedEffect(saveState) {
        if (saveState == EmergencyEditState.Saved) {
            baselineMessage = mensaje.trim()
            baselineAddress = domicilio.trim()
            baselineSub = selectedSubId
            mensaje = baselineMessage
            domicilio = baselineAddress
            if (leaveAfterSave) {
                leaveAfterSave = false
                onBack()
            }
        } else if (saveState is EmergencyEditState.Error) leaveAfterSave = false
    }
    val exit =
        rememberEmergencyExit(dirty, saving, onBack) {
            leaveAfterSave = true
            onSave(mensaje, domicilio, selectedSubId)
        }

    Column(modifier = modifier.fillMaxSize().background(EmergencyBackground)) {
        EmergencyTopBar(title ?: when (part) {
            EmergencyConfigPart.MESSAGE -> "Mi mensaje de ayuda"
            EmergencyConfigPart.ADDRESS -> "Mi domicilio"
            EmergencyConfigPart.PHONE -> "Permiso y línea de mensajes"
            EmergencyConfigPart.ALL -> "Mensaje y domicilio"
        }, exit)

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            header()
            if (part == EmergencyConfigPart.ALL || part == EmergencyConfigPart.MESSAGE) {
                SectionTitle(EmergencySymbol.MESSAGE, if (title != null) "2 · Tu mensaje" else "Mensaje de emergencia")
                if (title == null) Text(
                    text = "Este mensaje se enviará por SMS a tus contactos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
                OutlinedTextField(
                    value = mensaje,
                    enabled = !saving,
                    onValueChange = { mensaje = it },
                    label = { Text(if (title != null) "Mensaje" else "Escribe tu mensaje de ayuda") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmergencyBlue,
                            focusedLabelColor = EmergencyBlue,
                            cursorColor = EmergencyBlue,
                        ),
                )

                if (mensaje.isBlank()) {
                    OutlinedButton(
                        onClick = {
                            mensaje = "Necesito ayuda. Por favor, llámame o ven a mi domicilio."
                        },
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Text(if (title != null) "Poner mensaje listo" else "Usar mensaje de ejemplo")
                    }
                }

            }

            if (part == EmergencyConfigPart.ALL || part == EmergencyConfigPart.ADDRESS) {
                SectionTitle(EmergencySymbol.HOME, if (title != null) "3 · Tu casa" else "¿Dónde vives?")
                if (title == null) Text(
                    text =
                        "Escribe tu dirección y una referencia fácil de reconocer. Se incluirán en tu mensaje.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmergencyTextSecondary,
                )
                OutlinedTextField(
                    value = domicilio,
                    enabled = !saving,
                    onValueChange = { domicilio = it },
                    label = { Text(if (title != null) "Dirección y referencia" else "Dirección o referencia") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmergencyBlue,
                            focusedLabelColor = EmergencyBlue,
                            cursorColor = EmergencyBlue,
                        ),
                )
                if (title == null) Text("Se enviará el domicilio guardado; no se obtiene tu ubicación GPS.", style = MaterialTheme.typography.bodyMedium, color = EmergencyTextSecondary)
            }

            if (title != null) {
                SectionTitle(EmergencySymbol.DEVICE, "4 · Avisos por SMS")
                if (!lineState.permisoSmsConcedido) {
                    Button(
                        onClick = onRequestSmsPermission,
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text("Permitir SMS") }
                } else {
                    Text("✓ SMS permitido", style = MaterialTheme.typography.bodyLarge, color = EmergencyBlue)
                }
            }
            if (part == EmergencyConfigPart.ALL) {
                TextButton(
                    onClick = { showPhoneOptions = !showPhoneOptions },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        if (showPhoneOptions) "Ocultar opciones del teléfono"
                        else if (title != null) "Elegir SIM (opcional)"
                        else "Opciones del teléfono y SIM",
                    )
                }
            }
            if (showPhoneOptions) {
                if (title == null) SectionTitle(EmergencySymbol.DEVICE, "Línea SMS")

                SimLineStatusCard(lineState, selectedSubId) { if (!saving) selectedSubId = it }
                if (!lineState.permisoSmsConcedido && title == null) {
                    OutlinedButton(onClick = onRequestSmsPermission, enabled = !saving) {
                        Text("Activar permiso SMS")
                    }
                    Text(
                        "Activar el permiso no envía mensajes.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (!lineState.permisoLeerLineasConcedido) {
                    OutlinedButton(
                        onClick = onRequestSimPermission,
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) {
                        Text("Permitir elegir SIM (opcional)")
                    }
                    Text(
                        "Si no das este permiso, puedes usar la línea SMS predeterminada del teléfono.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (lineState.lineas.isEmpty()) {
                    TextButton(onClick = { if (!saving) selectedSubId = null }) {
                        Text("Usar línea predeterminada del sistema")
                    }
                }
            }

            if (saveState is EmergencyEditState.Error) EmergencyFormError(saveState.message)

            if (title == null && part == EmergencyConfigPart.ALL && (mensaje.isBlank() || domicilio.isBlank())) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = EmergencyAmberLight),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text =
                                buildString {
                                    if (mensaje.isBlank())
                                        append("Falta el mensaje de emergencia. ")
                                    if (domicilio.isBlank())
                                        append("Falta la referencia de domicilio.")
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmergencyAmber,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            footer()
        }

        if (saveState is EmergencyEditState.Error) {
            Box(Modifier.padding(horizontal = 16.dp)) { EmergencyFormError(saveState.message) }
        }

        Button(
            enabled = !saving,
            onClick = {
                leaveAfterSave = false
                onSave(mensaje, domicilio, selectedSubId)
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(14.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = EmergencyBlue,
                ),
        ) {
            Text(
                text =
                    when {
                        saving -> "Guardando…"
                        saveState is EmergencyEditState.Error -> "Reintentar guardado"
                        part == EmergencyConfigPart.MESSAGE -> "Guardar mensaje"
                        part == EmergencyConfigPart.ADDRESS -> "Guardar domicilio"
                        part == EmergencyConfigPart.PHONE -> "Guardar línea"
                        !dirty &&
                            (saveState == EmergencyEditState.Saved || currentConfig != null) ->
                            if (mensaje.isBlank() || domicilio.isBlank()) "Borrador guardado"
                            else "Guardado"
                        mensaje.isBlank() || domicilio.isBlank() -> "Guardar borrador"
                        else -> if (title != null) "Guardar" else "Guardar configuración"
                    },
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun SimLineStatusCard(
    lineState: EstadoLineas,
    selectedSubId: Int?,
    onSelectLine: (Int?) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (lineState.permisoSmsConcedido) EmergencyGreenLight else EmergencyRedSurface,
            ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text =
                        if (lineState.permisoSmsConcedido) "Permiso SMS concedido"
                        else "Permiso SMS pendiente",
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
                Text(
                    "Líneas disponibles:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                lineState.lineas.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedSubId == line.subscriptionId,
                            onClick = { onSelectLine(line.subscriptionId) },
                            colors = RadioButtonDefaults.colors(selectedColor = EmergencyGreen),
                        )
                        Text(
                            text =
                                "${line.nombre}${if (line.predeterminada) " (predeterminada)" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selectedSubId == null,
                        onClick = { onSelectLine(null) },
                        colors = RadioButtonDefaults.colors(selectedColor = EmergencyGreen),
                    )
                    Text(
                        "Línea predeterminada del sistema",
                        style = MaterialTheme.typography.bodyMedium,
                    )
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

/** Icono y título de sección en una sola línea, para que la metáfora acompañe al texto. */
@Composable
private fun SectionTitle(symbol: EmergencySymbol, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        EmergencyIcon(symbol, Modifier.size(32.dp), tint = EmergencyBlue)
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
