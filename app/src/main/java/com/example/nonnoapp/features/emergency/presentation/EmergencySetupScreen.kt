package com.example.nonnoapp.features.emergency.presentation
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
    val steps = state.preparationSteps()
    val peopleReady = steps[0].complete
    val messageReady = steps[1].complete && steps[2].complete
    val smsGranted = steps[3].complete
    val phoneReady = smsGranted && steps[4].complete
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "$completed de 3 pasos listos",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                LinearProgressIndicator(
                    progress = { completed / 3f },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                )
            }
            Surface(color = EmergencyWhite, shape = RoundedCornerShape(16.dp)) {
                Column {
                    EmergencyActionRow(
                        if (peopleReady) EmergencySymbol.CHECK else EmergencySymbol.CONTACT,
                        "Personas de confianza",
                        if (state.trusted.pending.orEmpty().isNotEmpty()) "${state.trusted.pending.size} por confirmar" else if (peopleReady) null else "Elige a quién avisar",
                    ) { onNavigate(EmergencySection.CONTACTS) }
                    HorizontalDivider(color = EmergencyOutline)
                    EmergencyActionRow(
                        if (messageReady) EmergencySymbol.CHECK else EmergencySymbol.HOME,
                        "Mensaje y domicilio",
                    ) { onNavigate(EmergencySection.CONFIG_MENU) }
                    HorizontalDivider(color = EmergencyOutline)
                    EmergencyActionRow(
                        if (phoneReady) EmergencySymbol.CHECK else EmergencySymbol.DEVICE,
                        "Respaldo por SMS",
                        when {
                            !smsGranted -> "Permite enviar SMS"
                            !phoneReady -> "Revisa tu tarjeta SIM"
                            else -> null
                        },
                    ) {
                        if (smsGranted) onNavigate(EmergencySection.PHONE) else onRequestSms()
                    }
                }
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
        }
    }
}
