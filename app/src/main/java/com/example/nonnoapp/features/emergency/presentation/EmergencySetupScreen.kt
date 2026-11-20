package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients

@Composable
internal fun EmergencySetupScreen(
    state: EmergencyUiState,
    onBack: () -> Unit,
    onNavigate: (EmergencySection) -> Unit,
    onRequestSms: () -> Unit,
    onCheck: () -> Unit,
    checking: Boolean,
    checkMessage: String?,
) {
    val recipients = selectedEmergencyRecipients(state.contacts, state.groups)
    val steps = state.preparationSteps()
    val peopleReady = steps[0].complete
    val messageReady = steps[1].complete && steps[2].complete
    val phoneReady = steps[3].complete && steps[4].complete
    val completed = listOf(peopleReady, messageReady, phoneReady).count { it }
    Column(
        Modifier.fillMaxSize()
            .background(EmergencyBackground)
            .verticalScroll(rememberScrollState()),
    ) {
        EmergencyTopBar("Preparar mi ayuda", onBack)
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                "$completed de 3 pasos completos",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                "Hazlo con calma. Preparar estos datos no envía mensajes.",
                style = MaterialTheme.typography.bodyMedium,
                color = EmergencyTextSecondary,
            )
            SetupStep(
                EmergencySymbol.CONTACT,
                "1. ¿A quién avisamos?",
                peopleReady,
                if (peopleReady) "Recibirán tu mensaje: ${recipients.joinToString { it.nombre }}."
                else
                    "Añade el nombre y celular de alguien de confianza. Luego confirma que recibirá tus avisos.",
                if (peopleReady) "Cambiar personas" else "Elegir personas",
            ) {
                onNavigate(EmergencySection.CONTACTS)
            }
            HorizontalDivider(color = EmergencyOutline)
            SetupStep(
                EmergencySymbol.MESSAGE,
                "2. ¿Qué mensaje enviamos?",
                messageReady,
                if (messageReady) "Mensaje y domicilio guardados."
                else
                    "Puedes usar el mensaje de ejemplo. Añade tu domicilio para que sepan dónde buscarte.",
                if (messageReady) "Cambiar mensaje y domicilio" else "Preparar mensaje y domicilio",
            ) {
                onNavigate(EmergencySection.CONFIG)
            }
            HorizontalDivider(color = EmergencyOutline)
            SetupStep(
                EmergencySymbol.DEVICE,
                "3. Permite enviar mensajes",
                phoneReady,
                when {
                    !steps[3].complete ->
                        "Android te pedirá permiso para enviar mensajes de texto. Permitirlo ahora no envía ninguno."
                    !steps[4].complete ->
                        "Revisa que este teléfono tenga una tarjeta SIM activa para enviar mensajes."
                    else ->
                        "Permiso activado y línea disponible. Necesitas señal y saldo o plan al pedir ayuda."
                },
                if (!steps[3].complete) "Permitir mensajes SMS" else "Revisar teléfono",
            ) {
                if (!steps[3].complete) onRequestSms() else onNavigate(EmergencySection.CONFIG)
            }
            OutlinedButton(
                onClick = onCheck,
                enabled = !checking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(if (checking) "Comprobando…" else "Comprobar sin enviar mensajes")
            }
            checkMessage?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            TextButton(
                onClick = { onNavigate(EmergencySection.HELP) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text("Necesito ayuda para prepararlo")
            }
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Volver a Emergencia")
            }
        }
    }
}

@Composable
private fun SetupStep(
    symbol: EmergencySymbol,
    title: String,
    complete: Boolean,
    description: String,
    action: String,
    onClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EmergencyIcon(symbol, Modifier.size(32.dp), tint = EmergencyBlue)
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (complete)
            Text("Completado", color = EmergencyGreen, style = MaterialTheme.typography.bodyMedium)
        Text(description, style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(action)
        }
    }
}
