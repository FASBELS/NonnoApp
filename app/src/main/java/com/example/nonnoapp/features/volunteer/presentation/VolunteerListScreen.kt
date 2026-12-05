package com.example.nonnoapp.features.volunteer.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.nonnoapp.features.volunteer.domain.VolunteerRequest
import java.io.File

@Composable
internal fun VolunteerListScreen(
    state: VolunteerState,
    radius: String,
    category: String,
    modifier: Modifier,
    downloadAudio: (suspend (String, File) -> Unit)?,
    onReturnMap: () -> Unit,
    onShowRequestMap: () -> Unit,
    onChooseZone: () -> Unit,
    onOpen: (VolunteerRequest) -> Unit,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onExplore: () -> Unit,
    onTasks: () -> Unit,
    onAlerts: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val selected = state.selected
    val goBack = if (selected != null) onBack else onReturnMap
    BackHandler { if (!state.busy) goBack() }
    LaunchedEffect(selected?.id, state.assigned) { listState.scrollToItem(0) }
    Surface(modifier.fillMaxSize(), color = colors.surface) {
        Box {
            if (selected == null) VolunteerWaves()
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(72.dp).padding(start = 20.dp), contentAlignment = Alignment.CenterStart) {
                    VolunteerBack(goBack, enabled = !state.busy, label = if (selected != null && !state.assigned) "Volver" else null)
                }
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = if (selected == null) 20.dp else 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Text(
                            if (selected != null) "Detalle de la solicitud"
                            else if (state.assigned) "Mis tareas" else "Solicitudes cercanas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        if (selected == null) {
                            Text(
                                if (state.assigned) "Las solicitudes que aceptaste"
                                else
                                    "Hasta $radius km · " +
                                        category
                                            .replaceFirstChar { it.uppercase() }
                                            .ifBlank { "Todas las categorías" },
                                modifier = Modifier.padding(top = 16.dp),
                                style = if (state.assigned) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        if (state.busy)
                            androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
                    }
                    if (selected != null) {
                        state.error?.let { error -> item { com.example.nonnoapp.core.ui.components.SystemNotice(error) } }
                        item {
                            RequestDetails(
                                selected,
                                state.assigned,
                                state.busy,
                                onAccept,
                                onDismiss,
                                downloadAudio,
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = onShowRequestMap,
                                enabled = !state.busy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = VolunteerControlShape,
                                border = volunteerOutline(!state.busy),
                            ) {
                                Text("Ver ubicación en el mapa")
                            }
                        }
                    } else {
                        item {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onChooseZone, enabled = !state.busy,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = VolunteerControlShape, border = volunteerOutline(!state.busy),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                                ) {
                                    Text("Cambiar zona")
                                }
                                OutlinedButton(
                                    onClick = onRefresh, enabled = !state.busy,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = VolunteerControlShape, border = volunteerOutline(!state.busy),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                                ) {
                                    Text("Actualizar")
                                }
                            }
                        }
                        val error = state.error
                        if (error != null)
                            item {
                                com.example.nonnoapp.core.ui.components.SystemNotice(error)
                                Spacer(Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = onRefresh,
                                    enabled = !state.busy,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                                    shape = VolunteerCardShape, border = volunteerOutline(!state.busy),
                                ) {
                                    Text("Actualizar")
                                }
                            }
                        if (state.items.isEmpty() && !state.busy && error == null)
                            item {
                                Text(
                                    when {
                                        state.assigned -> "Todavía no tienes tareas asignadas."
                                        state.area == null ->
                                            "Elige una zona para ver las solicitudes cercanas."
                                        else ->
                                            "No hay solicitudes en esta zona. Prueba otra ubicación o cambia los filtros."
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        items(state.items, key = { it.id }) { request ->
                            RequestCard(request, !state.busy, state.assigned) { onOpen(request) }
                        }
                    }
                }
                VolunteerBottomNavigation(state.assigned, state.busy, onExplore, onTasks, onAlerts)
            }
        }
    }
}
