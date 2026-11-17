package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients

@Composable
internal fun EmergencyPreparationPanel(
    state: EmergencyUiState,
    onNavigate: (EmergencySection) -> Unit,
    onCheck: () -> Unit,
    checking: Boolean,
    checkMessage: String?,
    onRequestSms: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showRecipients by rememberSaveable { mutableStateOf(false) }
    val steps = state.preparationSteps()
    val missing = steps.filterNot { it.complete }
    val recipients = selectedEmergencyRecipients(state.contacts, state.groups)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            if (missing.isEmpty()) "Configuración completa"
            else "Preparación pendiente: ${missing.size} requisitos",
            style = MaterialTheme.typography.titleMedium,
        )
        val shown = if (expanded) steps else missing.take(1)
        shown.forEach { step ->
            Row(Modifier.fillMaxWidth()) {
                Text(
                    "${if (step.complete) "Completo" else "Pendiente"}: ${step.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (!step.complete)
                    TextButton(
                        onClick = {
                            if (step.section == EmergencySection.HOME) onRequestSms()
                            else onNavigate(step.section)
                        },
                    ) {
                        Text("Revisar")
                    }
            }
        }
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Ocultar requisitos" else "Ver todos los requisitos")
        }
        Text(
            "${recipients.size} ${if (recipients.size == 1) "persona recibirá" else "personas recibirán"} tu SMS.",
            style = MaterialTheme.typography.bodyLarge,
        )
        if (recipients.isNotEmpty())
            Text(recipients.joinToString { it.nombre }, style = MaterialTheme.typography.bodyMedium)
        if (state.contacts.isNotEmpty()) {
            TextButton(onClick = { showRecipients = !showRecipients }) {
                Text(
                    if (showRecipients) "Ocultar destinatarios"
                    else "Quién recibe y quién queda fuera",
                )
            }
            if (showRecipients)
                state.contacts.forEach { contact ->
                    Text(
                        "${contact.nombre}: ${recipientExplanation(contact, state.groups)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
        }
        OutlinedButton(onClick = onCheck, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
            Text(if (checking) "Comprobando…" else "Comprobar configuración")
        }
        checkMessage?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Text(
            "Esta comprobación no envía SMS. El envío real necesita señal y saldo o plan.",
            style = MaterialTheme.typography.bodyMedium,
            color = EmergencyTextSecondary,
        )
    }
}

@Composable
internal fun EmergencyHelpScreen(
    state: EmergencyUiState,
    onBack: () -> Unit,
    onNavigate: (EmergencySection) -> Unit,
    onCheck: () -> Unit,
    checkMessage: String?,
    checking: Boolean,
) {
    Column(
        Modifier.fillMaxSize()
            .background(EmergencyBackground)
            .verticalScroll(rememberScrollState()),
    ) {
        EmergencyTopBar("Cómo usar Emergencia", onBack)
        Column(
            Modifier.padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("1. Elige a quién avisar", style = MaterialTheme.typography.titleMedium)
            Text(
                "Escribe el nombre y celular de alguien de confianza. Guarda el contacto y confirma que recibirá tus avisos. No necesita instalar NONNO para recibir el mensaje.",
            )
            TextButton(onClick = { onNavigate(EmergencySection.CONTACTS) }) {
                Text("Revisar contactos y grupos")
            }
            Text("2. Prepara el mensaje", style = MaterialTheme.typography.titleMedium)
            Text(
                "Guarda el texto de ayuda y una referencia de domicilio. Puedes guardar un borrador incompleto y terminarlo después. El envío necesita ambos datos.",
            )
            TextButton(onClick = { onNavigate(EmergencySection.CONFIG) }) {
                Text("Preparar mensaje y domicilio")
            }
            Text("3. Revisa permisos y línea", style = MaterialTheme.typography.titleMedium)
            Text(
                "Concede el permiso de SMS y usa la SIM predeterminada o elige una. Necesitas señal y saldo o plan. No necesitas internet ni iniciar sesión.",
            )
            Text(
                "4. Pulsa Pedir ayuda cuando lo necesites",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Tocar Pedir ayuda (SOS) envía mensajes de texto reales a las personas que elegiste. El widget abre Emergencia e intenta iniciar el mismo envío. No hay llamadas automáticas ni escalamiento entre grupos.",
            )
            Text("Llamadas y resultados", style = MaterialTheme.typography.titleMedium)
            Text(
                "El contacto principal es para la llamada de respaldo. Los accesos oficiales abren el marcador y tú confirmas la llamada. No hagas llamadas de prueba a servicios oficiales.",
            )
            Text(
                "Un SMS enviado no confirma que se haya leído ni que alguien esté ayudando. La recepción informada por el operador tampoco confirma asistencia. Solo se reintentan los fallidos, con el mensaje, destinatarios y SIM del intento original. Si el resultado es desconocido, comprueba con el contacto antes de reintentar.",
            )
            Text("Comprobar antes de necesitarlo", style = MaterialTheme.typography.titleMedium)
        }
        EmergencyPreparationPanel(
            state,
            onNavigate,
            onCheck,
            checking,
            checkMessage,
            onRequestSms = { onNavigate(EmergencySection.CONFIG) },
        )
    }
}
