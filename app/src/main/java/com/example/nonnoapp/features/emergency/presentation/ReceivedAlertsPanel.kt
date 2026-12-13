package com.example.nonnoapp.features.emergency.presentation

import com.example.nonnoapp.core.ui.components.NonnoCancelButton
import com.example.nonnoapp.core.ui.components.NonnoConfirmButton

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.nonnoapp.NonnoApplication
import com.example.nonnoapp.features.emergency.data.ReceivedAlert
import com.example.nonnoapp.features.emergency.data.ReceivedAlerts
import com.example.nonnoapp.features.emergency.data.isActive
import com.example.nonnoapp.core.ui.components.screenMotion
import com.example.nonnoapp.features.volunteer.presentation.VolunteerBack
import com.example.nonnoapp.features.volunteer.presentation.VolunteerCardShape
import com.example.nonnoapp.features.volunteer.presentation.VolunteerControlShape
import com.example.nonnoapp.features.volunteer.presentation.VolunteerWaves
import com.example.nonnoapp.features.volunteer.presentation.volunteerOutline

private const val ALERT_SPOTLIGHT_MILLIS = 5 * 60 * 1000L

@Composable
fun ReceivedAlertsPanel(
    app: NonnoApplication,
    owner: String,
    openRequest: Int = 0,
    openAlertId: String? = null,
    showWindow: Boolean = false,
    modifier: Modifier = Modifier,
    onCloseWindow: () -> Unit = {},
    onExplore: () -> Unit = {},
    onTasks: () -> Unit = {},
    onLink: () -> Unit = {},
) {
    val store = remember(owner) { ReceivedAlerts(app, owner) }
    val savedAlerts by store.alerts.collectAsState()
    var history by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var refreshVersion by remember { mutableIntStateOf(0) }
    var syncError by remember { mutableStateOf<String?>(null) }
    var clock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(owner) {
        while (true) { clock = System.currentTimeMillis(); delay(1000) }
    }
    val alerts = savedAlerts.filter { it.isActive(clock) }
    var confirmingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val remote = remember(owner) { app.emergencyRemote(owner) }
    val contacts by remote.contacts.collectAsState()
    LaunchedEffect(owner) {
        store.consumeRequestedOpen()?.let { id ->
            store.markPresented(id)
            selected = id
            history = false
        }
        runCatching { remote.loadCache() }
    }
    LaunchedEffect(openRequest, openAlertId) {
        if (openRequest > 0) {
            history = openAlertId == null
            selected = openAlertId
            openAlertId?.let(store::markPresented)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { clock = System.currentTimeMillis(); store.reload(); refreshVersion++ }
    LaunchedEffect(owner, refreshVersion) {
        if (app.sessions.remembered()?.user?.id != owner) return@LaunchedEffect
        var knownIds = store.alerts.value.mapTo(mutableSetOf()) { it.id }
        while (true) {
            try {
                val incoming = remote.refreshInbox()
                store.merge(incoming)
                remote.updateInboxCache(store.alerts.value)
                val newlyReceived = incoming.filter { it.isActive() }.filterNot { it.id in knownIds }.maxByOrNull { it.time }
                knownIds = incoming.mapTo(mutableSetOf()) { it.id }
                if (newlyReceived != null && !store.wasPresented(newlyReceived.id)) {
                    store.markPresented(newlyReceived.id)
                    history = false
                    selected = newlyReceived.id
                }
                remote.refresh()
                syncError = null
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                syncError = "No pudimos actualizar las alertas. Mostramos las guardadas en este teléfono; volveremos a intentarlo automáticamente cuando haya conexión."
            }
            delay(15000)
        }
    }
    LaunchedEffect(owner) {
        app.pushChanges.collect {
            if (it.startsWith("emergency:")) {
                store.reload()
                val id = it.removePrefix("emergency:").takeIf(String::isNotBlank)
                val requestedId = store.consumeRequestedOpen()
                if (requestedId != null && requestedId != id) store.requestOpen(requestedId)
                if (id != null && (requestedId == id || !store.wasPresented(id))) {
                    store.markPresented(id)
                    selected = id
                    history = false
                }
                refreshVersion++
            }
        }
    }
    val newest = alerts.firstOrNull()
    LaunchedEffect(newest?.id, newest?.time) {
        val remaining = newest?.let { it.time + ALERT_SPOTLIGHT_MILLIS - System.currentTimeMillis() } ?: 0L
        if (remaining > 0) delay(remaining)
        clock = System.currentTimeMillis()
    }
    val alert = alerts.firstOrNull { it.id == selected }
    LaunchedEffect(alert?.id, alert?.time, newest?.id) {
        if (alert != null && alert.id == newest?.id) {
            val remaining = alert.time + ALERT_SPOTLIGHT_MILLIS - System.currentTimeMillis()
            if (remaining > 0) {
                delay(remaining)
                if (selected == alert.id) {
                    selected = null
                    history = true
                }
                clock = System.currentTimeMillis()
            }
        }
    }
    val activeAlert = newest?.takeIf { clock - it.time < ALERT_SPOTLIGHT_MILLIS }
    fun confirmOnTheWay(alertId: String) {
        if (alerts.none { it.id == alertId && it.isActive() }) return
        if (confirmingId != null || alerts.firstOrNull { it.id == alertId }?.confirmed == true) return
        com.example.nonnoapp.features.emergency.telephony.silenceEmergencyAlarm(app, alertId)
        scope.launch {
            confirmingId = alertId
            try {
                remote.confirmOnTheWay(alertId)
                store.markConfirmed(alertId)
                remote.updateInboxCache(store.alerts.value)
                com.example.nonnoapp.features.emergency.telephony.showEmergencyResponseNotification(app, owner, alertId, confirmed = true)
                syncError = "Avisamos a tu contacto que recibiste la alerta y vas en camino."
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                syncError = "No pudimos confirmar que vas en camino. Revisa tu conexión e inténtalo otra vez."
            } finally {
                confirmingId = null
            }
        }
    }
    com.example.nonnoapp.core.ui.components.SystemNotice(syncError)
    if (alert != null) AlertDialog(
        onDismissRequest = { selected = null; history = true },
        containerColor = EmergencyRedSurface,
        titleContentColor = EmergencyRedDark, textContentColor = EmergencyTextPrimary,
        title = { Text(if (alert.id == newest?.id && clock - alert.time < ALERT_SPOTLIGHT_MILLIS) "ALERTA ACTUAL · ${alert.name} necesita ayuda" else "Alerta de ${alert.name}") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Recibida: ${formatAlertTime(alert.time)}")
            Text(alert.message?.takeIf { it.isNotBlank() } ?: "No dejó un mensaje. Llama para saber qué necesita.")
            AlertLocationDescription(alert)
            AlertContactActions(alert, confirming = confirmingId == alert.id, onConfirm = { confirmOnTheWay(alert.id) }, onFeedback = { syncError = it })
        } },
        confirmButton = { NonnoConfirmButton(onClick = { selected = null; history = true }) { Text("Cerrar") } },
    )
    if (showWindow) {
        MyContactsAlertsScreen(
            alerts = alerts, contacts = contacts.contacts, activeAlert = activeAlert,
            modifier = modifier,
            onBack = onCloseWindow,
            onOpen = { selected = it; store.markPresented(it); com.example.nonnoapp.features.emergency.telephony.silenceEmergencyAlarm(app, it) }, onConfirm = ::confirmOnTheWay,
            confirmingId = confirmingId, onFeedback = { syncError = it },
            onExplore = onExplore,
            onTasks = onTasks,
            onLink = { history = false; onLink() },
        )
    }
}

private fun formatAlertTime(time: Long): String = java.text.DateFormat.getDateTimeInstance(
    java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale.forLanguageTag("es-PE"),
).format(java.util.Date(time))

@Composable
private fun AlertLocationDescription(alert: ReceivedAlert) {
    val address = alert.address?.takeIf { it.isNotBlank() }
    when {
        address != null -> Text("Dirección configurada: $address")
        alert.latitude != null && alert.longitude != null -> Text("Ubicación en vivo capturada al enviar la alerta. El marcador muestra ese punto.")
        else -> Text("No se recibió dirección ni ubicación. Llama para confirmar dónde está.")
    }
}

@Composable
private fun AlertContactActions(
    alert: ReceivedAlert,
    confirming: Boolean,
    onConfirm: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    fun launch(intent: Intent) {
        try { context.startActivity(intent) }
        catch (_: android.content.ActivityNotFoundException) { onFeedback("No hay una aplicación disponible para abrir esta opción. Usa el teléfono o la dirección que aparecen en la alerta.") }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (alert.confirmed) {
            Text("Confirmaste que vas en camino. Tu contacto recibió el aviso.", color = EmergencyGreen, style = MaterialTheme.typography.titleSmall)
        } else {
            Button(
                onClick = onConfirm,
                enabled = !confirming,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed),
            ) {
                Text(if (confirming) "Enviando confirmación…" else "Confirmar · Voy en camino")
            }
        }
        alert.phone?.takeIf { it.isNotBlank() }?.let { phone ->
            Button(onClick = { launch(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed)) {
                Text("Llamar a ${alert.name}")
            }
        }
    }
}

@Composable
private fun MyContactsAlertsScreen(
    alerts: List<ReceivedAlert>,
    contacts: List<com.example.nonnoapp.features.emergency.data.TrustedContact>,
    activeAlert: ReceivedAlert?,
    modifier: Modifier,
    onBack: () -> Unit, onOpen: (String) -> Unit, onConfirm: (String) -> Unit,
    confirmingId: String?, onFeedback: (String) -> Unit,
    onExplore: () -> Unit, onTasks: () -> Unit, onLink: () -> Unit,
) {
    val history = alerts.filterNot { it.id == activeAlert?.id }
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize().screenMotion("my-alerts"), color = colors.surface) {
        Box {
            VolunteerWaves()
            Column(Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 20.dp, end = 12.dp, top = 16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                Text("Mis alertas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                com.example.nonnoapp.core.ui.components.BackButton(onBack, alignEnd = false)
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column {
                        Text(
                            "Alertas de las personas mayores vinculadas contigo. Se actualizan automáticamente.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                if (alerts.isEmpty()) item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = VolunteerControlShape,
                        border = volunteerOutline(),
                        colors = CardDefaults.outlinedCardColors(containerColor = colors.surface),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Aún no hay alertas de tus contactos.", style = MaterialTheme.typography.titleMedium)
                            Text("Para enlazarte, abre tu perfil y entra en Voluntario / Contacto.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            Button(onClick = onLink, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = VolunteerControlShape) {
                                Text("Ir a mi perfil")
                            }
                        }
                    }
                }
                if (activeAlert != null) item {
                    val current = activeAlert
                    Card(colors = CardDefaults.cardColors(containerColor = colors.errorContainer),
                        shape = VolunteerCardShape, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ALERTA ACTUAL", color = colors.onErrorContainer, style = MaterialTheme.typography.titleMedium)
                            Text(current.name, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                            Text(formatAlertTime(current.time), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            Text(current.message?.takeIf { it.isNotBlank() } ?: "No dejó un mensaje. Llama para saber qué necesita.", style = MaterialTheme.typography.bodyMedium)
                            AlertLocationDescription(current)
                            AlertContactActions(current, confirmingId == current.id, { onConfirm(current.id) }, onFeedback)
                        }
                    }
                }
                if (history.isNotEmpty()) item {
                    Text(if (activeAlert == null) "Historial de alertas" else "Alertas anteriores", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                items(history.size, key = { history[it].id }) { index ->
                    val alert = history[index]
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(alert.id) },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EmergencyIcon(EmergencySymbol.BELL, Modifier.size(22.dp), tint = colors.error)
                            Column(Modifier.weight(1f)) {
                                Text(alert.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                Text("${formatAlertTime(alert.time)} · ${if (alert.confirmed) "Contacto va en camino · toca para ver detalle" else "Toca para ver el detalle"}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
                item { Text("Adultos mayores vinculados", style = MaterialTheme.typography.titleLarge) }
                if (contacts.isEmpty()) item { Text("Para recibir alertas, enlaza una persona desde tu perfil > Voluntario / Contacto.") }
                items(contacts.size, key = { contacts[it].id }) { index ->
                    val contact = contacts[index]
                    OutlinedCard(Modifier.fillMaxWidth(), shape = VolunteerControlShape, border = volunteerOutline(), colors = CardDefaults.outlinedCardColors(containerColor = colors.surface)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(contact.name, style = MaterialTheme.typography.titleMedium)
                            Text(if (alerts.any { it.elderId == contact.id }) "Tiene alertas en esta bandeja" else "Sin alertas registradas en esta bandeja")
                        }
                    }
                }
            }
            com.example.nonnoapp.features.volunteer.presentation.VolunteerBottomNavigation(
                assigned = false,
                busy = false,
                onExplore = onExplore,
                onTasks = onTasks,
                onAlerts = {},
                alertsSelected = true,
            )
            }
        }
    }
}
