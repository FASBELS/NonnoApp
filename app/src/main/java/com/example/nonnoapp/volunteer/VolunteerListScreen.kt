package com.example.nonnoapp.volunteer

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

/** A separate page with normal list scrolling; no map, sheet anchors or drag handle. */
@Composable
internal fun VolunteerListScreen(
    state: VolunteerState,
    demonstration: Boolean,
    radius: String,
    category: String,
    modifier: Modifier,
    onReturnMap: () -> Unit,
    onChooseZone: () -> Unit,
    onFilters: () -> Unit,
    onLocation: (SearchArea) -> Unit,
    onOpen: (VolunteerRequest) -> Unit,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onExplore: () -> Unit,
    onTasks: () -> Unit,
    onReport: ((String) -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val selected = state.selected
    BackHandler { if (!state.busy) { if (selected != null) onBack() else onReturnMap() } }
    LaunchedEffect(selected?.id, state.assigned) { listState.scrollToItem(0) }
    Surface(modifier.fillMaxSize(), color = colors.surface) {
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onReturnMap, enabled = !state.busy) { Text("← Volver") }
                Spacer(Modifier.weight(1f))
                if (selected == null && !state.assigned) TextButton(onClick = onFilters, enabled = !state.busy) { Text("Filtros") }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f), state = listState,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    if (selected != null) TextButton(onClick = onBack, enabled = !state.busy) {
                        Text("← Volver")
                    }
                    Text(if (selected != null) "Detalle de la solicitud" else if (state.assigned) "Mis tareas" else "Solicitudes cercanas",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(if (demonstration) "Solicitudes de prueba" else if (state.assigned) "Las solicitudes que aceptaste"
                        else "Hasta " + radius + " km · " + category.ifBlank { "Todas las categorías" },
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                    state.error?.let { Text(it, Modifier.padding(top = 8.dp), color = colors.error) }
                }
                if (selected != null) {
                    item { RequestDetails(selected, state.assigned, state.busy, onAccept, onDismiss,
                                if (demonstration) null else onReport) }
                    item {
                        OutlinedButton(onClick = onReturnMap, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Ver ubicación en el mapa")
                        }
                    }
                } else {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!state.assigned) OutlinedButton(onClick = onChooseZone, enabled = !state.busy, modifier = Modifier.weight(1f)) { Text("Cambiar zona") }
                            OutlinedButton(onClick = onRefresh, enabled = !state.busy, modifier = Modifier.weight(1f)) { Text("Actualizar") }
                        }
                        if (!state.assigned) LocationSearchButton(enabled = !state.busy, onLocation = onLocation)
                    }
                    if (state.items.isEmpty() && !state.busy) item {
                        Text(if (state.assigned) "Todavía no tienes tareas asignadas." else "No hay solicitudes en esta zona. Prueba otra ubicación o cambia los filtros.")
                    }
                    items(state.items, key = { it.id }) { request ->
                        RequestCard(request, !state.busy, state.assigned) { onOpen(request) }
                    }
                }
            }
            VolunteerBottomNavigation(state.assigned, state.busy, onExplore, onTasks)
        }
    }
}
