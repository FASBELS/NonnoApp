package com.example.nonnoapp.volunteer

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.launch
import com.example.nonnoapp.maps.MapContent
import com.example.nonnoapp.maps.MapEvents
import com.example.nonnoapp.maps.MapSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VolunteerHomeContent(
    state: VolunteerState,
    demonstration: Boolean,
    radius: String,
    category: String,
    myLocation: SearchArea?,
    modifier: Modifier,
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
    var listOpen by rememberSaveable { mutableStateOf(false) }
    if (listOpen) {
        VolunteerListScreen(state, demonstration, radius, category, modifier,
            onReturnMap = { listOpen = false }, onChooseZone = onChooseZone, onFilters = onFilters,
            onLocation = onLocation, onOpen = onOpen, onAccept = onAccept, onDismiss = onDismiss,
            onBack = onBack, onRefresh = onRefresh,
            onExplore = { listOpen = false; onExplore() }, onTasks = onTasks, onReport = onReport)
        return
    }
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded, skipHiddenState = true)
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val scope = rememberCoroutineScope()
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var firstMapFrame by remember { mutableStateOf(true) }
    LaunchedEffect(state.selected?.id, state.assigned) {
        if (firstMapFrame) {
            firstMapFrame = false
            sheetState.partialExpand()
        }
        else if (state.selected != null || state.assigned) sheetState.expand()
        else sheetState.partialExpand()
    }
    val selected = state.selected
    val visible = selected?.let { listOf(it) } ?: state.items
    val center = selected?.let { SearchArea(it.latitude, it.longitude, 2.0) }
        ?: state.area ?: SearchArea(-12.0464, -77.0428)
    Column(modifier.fillMaxSize().background(colors.background)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val density = LocalDensity.current
            val peekHeight = minOf(144.dp, maxHeight * 0.45f)
            val bodyHeight = maxHeight
            BottomSheetScaffold(
                scaffoldState = scaffoldState,
                modifier = Modifier.fillMaxSize(),
                sheetPeekHeight = peekHeight,
                sheetSwipeEnabled = true,
                sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                sheetContainerColor = colors.surface,
                sheetShadowElevation = 5.dp,
                containerColor = colors.background,
                sheetContent = {
                    LazyColumn(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.97f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            if (selected != null) TextButton(onClick = onBack, enabled = !state.busy) {
                                Text("← Volver a " + if (state.assigned) "mis tareas" else "solicitudes")
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (selected != null) "Un pequeño gesto, gran ayuda" else if (state.assigned) "Mis tareas" else "Ayuda cerca de ti",
                                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                                    Text(if (demonstration) "Solicitudes de prueba · mapa real" else if (state.assigned) "Tu apoyo ya está en camino"
                                        else "Elige una solicitud para conocer más", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        if (sheetState.currentValue == SheetValue.Expanded) sheetState.partialExpand() else sheetState.expand()
                                    }
                                }) { Text(if (sheetState.currentValue == SheetValue.Expanded) "Ver mapa" else "Ampliar") }
                                if (selected == null) IconButton(onClick = onRefresh, enabled = !state.busy) { Icon(RefreshGlyph, "Actualizar solicitudes") }
                            }
                            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                            state.error?.let {
                                Surface(color = colors.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Text(it, Modifier.padding(12.dp), color = colors.onErrorContainer)
                                }
                            }
                        }
                        if (selected != null) {
                            item { RequestDetails(selected, state.assigned, state.busy, onAccept, onDismiss,
                                if (demonstration) null else onReport) }
                        } else {
                            if (!state.assigned) item {
                                LocationSearchButton(enabled = !state.busy, onLocation = onLocation)
                                Text("Hasta " + radius + " km" + if (category.isNotBlank()) " · " + category else " · Todas las categorías",
                                    style = MaterialTheme.typography.labelMedium, color = colors.primary)
                            }
                            if (state.items.isEmpty() && !state.busy) item {
                                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (state.assigned) "Tu próxima ayuda comienza aquí" else "No hay solicitudes en esta zona", fontWeight = FontWeight.Bold)
                                    Text(if (state.assigned) "Explora el mapa y acepta una solicitud para verla en tus tareas."
                                        else "Prueba otra ubicación o amplía el radio de búsqueda.", color = colors.onSurfaceVariant)
                                    OutlinedButton(onClick = if (state.assigned) onExplore else onChooseZone) {
                                        Text(if (state.assigned) "Explorar solicitudes" else "Cambiar zona")
                                    }
                                }
                            }
                            items(state.items, key = { it.id }) { request -> RequestCard(request, !state.busy, state.assigned) { onOpen(request) } }
                        }
                    }
                }
            ) {
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxWidth().onSizeChanged { headerHeightPx = it.height }
                        .then(if (sheetState.currentValue == SheetValue.Expanded) Modifier.clearAndSetSemantics {} else Modifier)) {
                        VolunteerCanvaHeader(demonstration)
                        if (selected == null) Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Voluntariado", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
                            Text("Tu tiempo puede cambiar el día de alguien", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        if (selected == null) {
                            Surface(onClick = onChooseZone, enabled = !state.busy, shape = RoundedCornerShape(20.dp), shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, colors.outlineVariant),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(SearchGlyph, contentDescription = null, tint = colors.primary)
                                    Column(Modifier.weight(1f)) {
                                        Text("¿Dónde quieres ayudar?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(if (state.area != null) "Zona elegida · Cambiar ubicación" else "Busca una dirección o elige en el mapa",
                                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                    Text("›", fontSize = 28.sp, color = colors.onSurfaceVariant)
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = true, onClick = { scope.launch { sheetState.partialExpand() } }, label = { Text("Mapa") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primaryContainer, selectedLabelColor = colors.primary))
                                FilterChip(selected = false, onClick = { listOpen = true }, label = { Text("Lista") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primaryContainer, selectedLabelColor = colors.primary))
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = onFilters, enabled = !state.busy && !state.assigned) {
                                    Icon(FilterGlyph, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Filtros")
                                }
                            }
                        }
                    }
                    // Keep attribution inside the actually visible map, above the moving sheet.
                    val offset = runCatching { sheetState.requireOffset() }.getOrNull()
                    val visibleMapHeight = with(density) { ((offset ?: (bodyHeight - peekHeight).toPx()) - headerHeightPx).coerceAtLeast(1f).toDp() }
                        .coerceIn(1.dp, bodyHeight.coerceAtLeast(1.dp))
                    Box(Modifier.fillMaxWidth().height(visibleMapHeight)) {
                        MapSurface(content = MapContent(center.toMapCamera(), visible.map { it.toMapMarker() }, myLocation?.toMapPoint()),
                            events = MapEvents(onMarkerClick = { id ->
                                if (!state.busy && selected == null) visible.firstOrNull { it.id == id }?.let(onOpen)
                            }), modifier = Modifier.fillMaxSize())
                        if (selected == null) Surface(Modifier.align(Alignment.TopStart).padding(12.dp), color = colors.surface,
                            shape = CircleShape, shadowElevation = 2.dp) {
                            Text(if (state.assigned) "Tus tareas en el mapa" else "Explorando a " + radius + " km",
                                Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        VolunteerBottomNavigation(state.assigned, state.busy, onExplore, onTasks = { listOpen = true; onTasks() })
    }
}

@Composable
internal fun RequestCard(request: VolunteerRequest, enabled: Boolean, assigned: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (categoryBackground, categoryInk) = when (request.category.lowercase()) {
        "compras" -> colors.tertiaryContainer to colors.onTertiaryContainer
        "compañía", "compania" -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.primaryContainer to colors.onPrimaryContainer
    }
    OutlinedCard(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = colors.surface), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = categoryBackground, modifier = Modifier.size(46.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(HeartGlyph, null, tint = categoryInk) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(request.category.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(if (assigned) friendlyStatus(request.status) else request.distanceKm?.let { "Aprox. " + it.display() + " km de tu zona" }
                    ?: "Ubicación aproximada", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(if (assigned) "Ver mi tarea" else "Ver solicitud", style = MaterialTheme.typography.labelMedium, color = colors.primary)
            }
            Text("›", fontSize = 30.sp, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun RequestDetails(request: VolunteerRequest, assigned: Boolean, busy: Boolean, onAccept: () -> Unit, onDismiss: () -> Unit, onReport: ((String) -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(request.category.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
            Text(friendlyStatus(request.status), Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(if (assigned) request.description.orEmpty() else "Antes de aceptar, solo mostramos la zona aproximada para cuidar la privacidad de la persona.",
            style = MaterialTheme.typography.bodyLarge)
        if (!assigned) {
            Text("Al aceptar podrás ver el detalle y el punto de encuentro.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onAccept, enabled = !busy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text("Quiero ayudar", fontWeight = FontWeight.Bold) }
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Ahora no, ocultar para mí") }
        } else Text("El lugar de la solicitud está marcado en el mapa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (assigned && onReport != null) {
            OutlinedButton(onClick = { onReport(request.id) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Reportar un problema")
            }
        }
    }
}

internal fun friendlyStatus(status: String) = when (status) {
    "PENDIENTE" -> "Disponible"
    "ACEPTADA" -> "En curso"
    "FINALIZADA" -> "Finalizada"
    "CANCELADA" -> "Cancelada"
    else -> status
}

@Composable
internal fun VolunteerFilters(initialRadius: String, initialCategory: String, onDismiss: () -> Unit, onApply: (String, String) -> Unit) {
    var radius by remember { mutableStateOf(initialRadius) }
    var category by remember { mutableStateOf(initialCategory) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Encuentra dónde ayudar") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Distancia de búsqueda")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("5", "10", "25", "50", "100")) { value ->
                    FilterChip(selected = radius == value, onClick = { radius = value }, label = { Text(value + " km") })
                }
            }
            OutlinedTextField(radius, { radius = it }, label = { Text("Radio de 1 a 100 km") }, singleLine = true)
            OutlinedTextField(category, { category = it }, label = { Text("Categoría (opcional)") }, supportingText = { Text("Por ejemplo: compras o compañía") }, singleLine = true)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { TextButton(onClick = {
        val km = radius.toDoubleOrNull()
        if (km == null || !km.isFinite() || km !in 1.0..100.0) error = "El radio debe estar entre 1 y 100 km."
        else if (category.trim().length > 40) error = "La categoría puede tener hasta 40 caracteres."
        else onApply(radius, category)
    }) { Text("Aplicar filtros") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
}

private fun glyph(name: String, body: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .apply { path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black), pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd, pathBuilder = body) }.build()
private val SearchGlyph = glyph("Search") { moveTo(10f, 3f); arcTo(7f,7f,0f,true,false,14.9f,15f); lineTo(20.5f,20.6f); lineTo(22f,19.1f); lineTo(16.4f,13.5f); arcTo(7f,7f,0f,false,false,10f,3f); close(); moveTo(10f,5f); arcTo(5f,5f,0f,true,true,10f,15f); arcTo(5f,5f,0f,true,true,10f,5f); close() }
private val FilterGlyph = glyph("Filters") { moveTo(3f,5f); lineTo(21f,5f); lineTo(21f,7f); lineTo(3f,7f); close(); moveTo(6f,11f); lineTo(18f,11f); lineTo(18f,13f); lineTo(6f,13f); close(); moveTo(9f,17f); lineTo(15f,17f); lineTo(15f,19f); lineTo(9f,19f); close() }
private val MapGlyph = glyph("Map") { moveTo(3f,5f); lineTo(9f,3f); lineTo(15f,5f); lineTo(21f,3f); lineTo(21f,19f); lineTo(15f,21f); lineTo(9f,19f); lineTo(3f,21f); close(); moveTo(9f,5f); lineTo(9f,17f); lineTo(15f,19f); lineTo(15f,7f); close() }
private val TasksGlyph = glyph("Tasks") { moveTo(5f,3f); lineTo(19f,3f); lineTo(19f,21f); lineTo(5f,21f); close(); moveTo(8f,7f); lineTo(16f,7f); lineTo(16f,9f); lineTo(8f,9f); close(); moveTo(8f,12f); lineTo(16f,12f); lineTo(16f,14f); lineTo(8f,14f); close(); moveTo(8f,17f); lineTo(13f,17f); lineTo(13f,19f); lineTo(8f,19f); close() }
private val RefreshGlyph = glyph("Refresh") { moveTo(20f,4f); lineTo(20f,10f); lineTo(14f,10f); lineTo(16.3f,7.7f); arcTo(6f,6f,0f,true,false,18f,14f); lineTo(20f,14f); arcTo(8f,8f,0f,true,true,17.7f,6.3f); close() }
private val HeartGlyph = glyph("Help") { moveTo(12f,21f); lineTo(3f,12f); curveTo(-3f,5f,6f,-1f,12f,6f); curveTo(18f,-1f,27f,5f,21f,12f); close() }

@Composable
internal fun VolunteerBottomNavigation(assigned: Boolean, busy: Boolean, onExplore: () -> Unit, onTasks: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp, windowInsets = WindowInsets(0)) {
        NavigationBarItem(selected = !assigned, onClick = { if (!busy) onExplore() }, enabled = !busy,
            icon = { Icon(MapGlyph, null) }, label = { Text("Explorar") },
            colors = NavigationBarItemDefaults.colors(indicatorColor = colors.primaryContainer, selectedIconColor = colors.primary, selectedTextColor = colors.primary))
        NavigationBarItem(selected = assigned, onClick = { if (!busy) onTasks() }, enabled = !busy,
            icon = { Icon(TasksGlyph, null) }, label = { Text("Mis tareas") },
            colors = NavigationBarItemDefaults.colors(indicatorColor = colors.primaryContainer, selectedIconColor = colors.primary, selectedTextColor = colors.primary))
    }
}
