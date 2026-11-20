package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.features.emergency.domain.selectedEmergencyRecipients

/** Short, labelled entry points; configuration actions never activate an alert. */
@Composable
internal fun EmergencyMenuScreen(
    peopleMenu: Boolean,
    state: EmergencyUiState,
    onBack: () -> Unit,
    onNavigate: (EmergencySection) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(EmergencyBackground)
            .verticalScroll(rememberScrollState()),
    ) {
        EmergencyTopBar(if (peopleMenu) "Personas y grupos" else "Mensaje y domicilio", onBack)
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                if (peopleMenu) "Elige quién recibirá tu aviso."
                else "Prepara lo que recibirán tus personas de confianza.",
                style = MaterialTheme.typography.bodyLarge,
                color = EmergencyTextSecondary,
            )
            Surface(color = EmergencyWhite, shape = RoundedCornerShape(16.dp)) {
                Column {
                    if (peopleMenu) {
                        EmergencyActionRow(EmergencySymbol.CONTACT, "Personas de confianza",
                            "Añade o cambia nombres y celulares") { onNavigate(EmergencySection.CONTACTS) }
                        HorizontalDivider(color = EmergencyOutline)
                        EmergencyActionRow(EmergencySymbol.GROUP, "Grupos de aviso",
                            "Elige qué personas reciben tus mensajes") { onNavigate(EmergencySection.GROUPS) }
                    } else {
                        EmergencyActionRow(EmergencySymbol.MESSAGE, "Mi mensaje de ayuda",
                            if (state.configuration?.mensaje.isNullOrBlank()) "Escribe o usa un mensaje de ejemplo" else "Mensaje guardado") {
                            onNavigate(EmergencySection.MESSAGE)
                        }
                        HorizontalDivider(color = EmergencyOutline)
                        EmergencyActionRow(EmergencySymbol.HOME, "Mi domicilio",
                            if (state.configuration?.referenciaDomicilio.isNullOrBlank()) "Indica dónde pueden encontrarte" else "Domicilio guardado") {
                            onNavigate(EmergencySection.ADDRESS)
                        }
                        HorizontalDivider(color = EmergencyOutline)
                        EmergencyActionRow(EmergencySymbol.DEVICE, "Permiso y línea de mensajes",
                            "Revisa el permiso SMS y tu SIM") { onNavigate(EmergencySection.PHONE) }
                    }
                }
            }
            if (peopleMenu) {
                val recipients = selectedEmergencyRecipients(state.contacts, state.groups)
                Text(
                    if (recipients.isEmpty()) "Todavía no hay personas incluidas para recibir avisos."
                    else "Recibirán tu aviso: ${recipients.joinToString { it.nombre }}.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                Text("Guardar estos datos no envía mensajes.", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
