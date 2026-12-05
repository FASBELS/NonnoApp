package com.example.nonnoapp.features.emergency.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.features.emergency.data.SentEmergencyAlert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Delivery and human confirmation are shown as separate states. */
@Composable
fun SentAlertsSummary() {
    val app = LocalContext.current.applicationContext as NonnoApplication
    val owner = app.sessions.remembered()?.user?.id ?: return
    val remote = remember(owner) { app.emergencyRemote(owner) }
    val container = remember(owner) { com.example.nonnoapp.features.emergency.EmergencyContainer.from(app, owner) }
    val localAlerts by container.repository.history.collectAsState(initial = emptyList())
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var alerts by remember(owner) { mutableStateOf<List<SentEmergencyAlert>>(emptyList()) }
    var failed by remember(owner) { mutableStateOf(false) }
    var loaded by remember(owner) { mutableStateOf(false) }
    var expanded by remember(owner) { mutableStateOf(false) }
    val combined = (alerts + localAlerts.filter { local -> alerts.none { it.id == local.id } }.map { local ->
        SentEmergencyAlert(local.id, local.creadaEnEpochMillis, local.destinatarios.map { recipient ->
            com.example.nonnoapp.features.emergency.data.SentAlertContact(
                recipient.nombre,
                recipient.estado == com.example.nonnoapp.features.emergency.domain.EstadoDestinatario.ENTREGA_REPORTADA,
                false,
            )
        })
    }).sortedByDescending { it.time }
    LaunchedEffect(owner, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try { alerts = remote.sentAlerts(); failed = false; loaded = true }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed = true }
                delay(15_000)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Avisos a mis contactos", style = MaterialTheme.typography.titleLarge)
        com.example.nonnoapp.core.ui.components.SystemNotice(
            if (failed) "No pudimos actualizar tus avisos. Mostramos los guardados en este teléfono y volveremos a intentarlo automáticamente." else null,
        )
        if (combined.isEmpty() && loaded) Text("Aquí aparecerán las alertas enviadas a tus personas de confianza.")
        (if (expanded) combined else combined.take(5)).forEach { alert ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Solicitud de ayuda urgente", style = MaterialTheme.typography.titleMedium)
                    Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(alert.time)))
                    localAlerts.firstOrNull { it.id == alert.id }?.let { local ->
                        Text(local.mensaje)
                    }
                    if (alert.contacts.isEmpty()) Text("Este aviso no tiene contactos destinatarios registrados.")
                    alert.contacts.forEach { contact ->
                        val serverContact = alerts.firstOrNull { it.id == alert.id }?.contacts?.firstOrNull { it.name == contact.name }
                        val sms = localAlerts.firstOrNull { it.id == alert.id }?.destinatarios?.firstOrNull { it.nombre == contact.name }
                        Text("${contact.name}: " + when {
                            contact.confirmed -> "confirmó que recibió tu alerta y va en camino."
                            contact.received && serverContact == null -> "el operador reportó la entrega del SMS; no confirma que la persona lo haya leído ni que vaya en camino."
                            contact.received -> "su teléfono recibió la alerta; aún no confirma que va en camino."
                            serverContact != null -> "pendiente de confirmar la recepción."
                            sms?.estado == com.example.nonnoapp.features.emergency.domain.EstadoDestinatario.ERROR -> "no se pudo enviar el SMS. Revisa el aviso en Emergencia."
                            sms?.estado == com.example.nonnoapp.features.emergency.domain.EstadoDestinatario.EN_PROCESO -> "enviando SMS."
                            sms?.estado == com.example.nonnoapp.features.emergency.domain.EstadoDestinatario.ENVIADO -> "SMS enviado; aún no hay confirmación de entrega ni de que va en camino."
                            else -> "pendiente de confirmar la recepción."
                        })
                    }
                }
            }
        }
        if (combined.size > 5) TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Mostrar menos avisos" else "Ver todos los avisos")
        }
    }
}
