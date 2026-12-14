package com.example.nonnoapp.features.volunteer.presentation

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nonnoapp.core.maps.MapContent
import com.example.nonnoapp.core.maps.MapEvents
import com.example.nonnoapp.core.maps.MapSurface
import com.example.nonnoapp.core.maps.MapSearchRadius
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.domain.VolunteerRequest
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VolunteerHomeContent(
    state: VolunteerState,
    radius: String,
    category: String,
    myLocation: SearchArea?,
    modifier: Modifier,
    downloadAudio: (suspend (String, File) -> Unit)?,
    locationStatus: String?,
    onChooseZone: () -> Unit,
    onFilters: () -> Unit,
    onLocation: (SearchArea) -> Unit,
    onOpen: (VolunteerRequest) -> Unit,
    onAccept: () -> Unit,
    onRelease: () -> Unit,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onExplore: () -> Unit,
    onTasks: () -> Unit,
    onProfile: () -> Unit = {},
    onAlerts: () -> Unit = {},
    hasPendingAlerts: Boolean = false,
    alertMarkers: List<com.example.nonnoapp.core.maps.MapMarker> = emptyList(),
    onAlertMarker: (String) -> Unit = {},
    displayName: String = "Voluntario",
    tabRequest: Int = 0,
    tasksRequested: Boolean = false,
) {
    var listOpen by rememberSaveable { mutableStateOf(false) }
    var handledTabRequest by rememberSaveable { mutableIntStateOf(0) }
    var mappedRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    val sheetState =
        rememberStandardBottomSheetState(
            initialValue = SheetValue.PartiallyExpanded,
            skipHiddenState = true,
        )
    val sheetListState = rememberLazyListState()
    val selected = state.selected
    LaunchedEffect(tabRequest) {
        if (tabRequest > handledTabRequest) {
            handledTabRequest = tabRequest
            listOpen = tasksRequested
            mappedRequestId = null
            sheetRequestId = null
        }
    }
    if (selected != null && mappedRequestId == selected.id) {
        val closeMap = { mappedRequestId = null }
        BackHandler(onBack = closeMap)
        Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                com.example.nonnoapp.core.ui.components.BackButton(closeMap)
            }
            MapSurface(
                content =
                    MapContent(
                        SearchArea(selected.latitude, selected.longitude, 2.0).toMapCamera(),
                        listOf(selected.toMapMarker()),
                        myLocation?.toMapPoint(),
                    ),
                events = MapEvents(),
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            VolunteerBottomNavigation(
                state.assigned,
                state.busy,
                onExplore = {
                    mappedRequestId = null
                    listOpen = false
                    onExplore()
                },
                onTasks = {
                    mappedRequestId = null
                    listOpen = true
                    onTasks()
                },
                onAlerts = onAlerts,
            )
        }
        return
    }
    if (listOpen || state.assigned || selected != null) {
        VolunteerListScreen(
            state,
            radius,
            category,
            modifier,
            downloadAudio = downloadAudio,
            onReturnMap = {
                listOpen = false
                if (state.assigned) onExplore()
            },
            onShowRequestMap = { mappedRequestId = selected?.id },
            onChooseZone = onChooseZone,
            onOpen = { request ->
                sheetRequestId = null
                onOpen(request)
            },
            onAccept = onAccept,
            onRelease = onRelease,
            onDismiss = onDismiss,
            onBack = {
                val acceptedFromSheet =
                    state.assigned && selected?.id != null && selected.id == sheetRequestId
                sheetRequestId = null
                if (acceptedFromSheet) onExplore() else onBack()
            },
            onRefresh = onRefresh,
            onExplore = {
                listOpen = false
                onExplore()
            },
            onTasks = onTasks,
            onAlerts = onAlerts,
        )
        return
    }
    val colors = MaterialTheme.colorScheme
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val visible = state.items
    val center = state.area ?: SearchArea(-12.0464, -77.0428)
    Column(modifier.fillMaxSize().background(colors.background)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            val peekHeight = minOf(184.dp, maxHeight * 0.30f)
            val minMapHeight = minOf(160.dp, maxHeight * 0.25f)
            val maxHeaderHeight = (maxHeight - peekHeight - minMapHeight).coerceAtLeast(0.dp)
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
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.97f)
                            .testTag("volunteer_help_surface"),
                        state = sheetListState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text("Ayuda cerca de ti", style = MaterialTheme.typography.titleLarge)
                            Text(
                                locationStatus ?: "Elige una solicitud para conocer más",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            if (state.busy)
                                androidx.compose.foundation.layout.Spacer(Modifier.size(0.dp))
                            com.example.nonnoapp.core.ui.components.SystemNotice(state.error)
                        }
                        if (state.error != null && !state.busy)
                            item {
                                OutlinedButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Actualizar")
                                }
                            }
                        if (
                            state.area != null &&
                                state.items.isEmpty() &&
                                !state.busy &&
                                state.error == null
                        )
                            item {
                                Text(
                                    "No hay solicitudes en esta zona. Prueba otra ubicación o cambia los filtros.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        items(state.items, key = { it.id }) { request ->
                            RequestCard(request, !state.busy, false) {
                                sheetRequestId = request.id
                                onOpen(request)
                            }
                        }
                    }
                },
            ) {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxWidth()
                            .heightIn(max = maxHeaderHeight)
                            .verticalScroll(rememberScrollState())
                            .then(
                                if (sheetState.currentValue == SheetValue.Expanded)
                                    Modifier.clearAndSetSemantics {}
                                else Modifier,
                            ),
                    ) {
                        VolunteerProfileHeader(displayName = displayName, onProfile = onProfile)
                        Column(
                            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(
                                "Voluntariado",
                                style =
                                    MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                                color = colors.onSurface,
                            )
                            Text(
                                "Tu tiempo puede cambiar el día de alguien",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Surface(
                            onClick = onChooseZone,
                            enabled = !state.busy,
                            shape = VolunteerControlShape,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(SearchGlyph, contentDescription = null, tint = colors.primary)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "¿Dónde quieres ayudar?",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Busca una dirección o elige en el mapa",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                Text("›", fontSize = 28.sp, color = colors.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        val currentPoint = myLocation?.toMapPoint()
                        MapSurface(
                            content =
                                MapContent(
                                    center.toMapCamera(),
                                    visible.map { it.toMapMarker() } + alertMarkers,
                                    currentPoint,
                                    searchCenter =
                                        state.area?.toMapPoint()?.takeUnless { it == currentPoint },
                                    searchRadius = state.area?.let { MapSearchRadius(it.toMapPoint(), it.radiusKm) },
                                ),
                            events =
                                MapEvents(
                                    onMarkerClick = { id ->
                                        if (id.startsWith("emergency:")) onAlertMarker(id.removePrefix("emergency:"))
                                        else if (!state.busy)
                                            visible
                                                .firstOrNull { it.id == id }
                                                ?.let { request ->
                                                    sheetRequestId = null
                                                    onOpen(request)
                                                }
                                    },
                                ),
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            onClick = onFilters,
                            enabled = !state.busy,
                            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                            color = colors.surface,
                            shape = CircleShape,
                            shadowElevation = 2.dp,
                        ) {
                            Text(
                                if (state.area == null) "Zona por elegir"
                                else "Radio de $radius km · Cambiar",
                                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
        VolunteerBottomNavigation(
            state.assigned,
            state.busy,
            onExplore,
            onTasks = {
                listOpen = true
                onTasks()
            },
            onAlerts = onAlerts,
        )
    }
}

@Composable
internal fun RequestCard(
    request: VolunteerRequest,
    enabled: Boolean,
    assigned: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val (categoryBackground, categoryInk) =
        when (request.category.lowercase()) {
            "compras" -> colors.tertiaryContainer to colors.onTertiaryContainer
            "compañía",
            "compania" -> colors.secondaryContainer to colors.onSecondaryContainer
            else -> colors.primaryContainer to colors.onPrimaryContainer
        }
    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        shape = VolunteerControlShape,
        colors = CardDefaults.outlinedCardColors(containerColor = colors.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        com.example.nonnoapp.core.ui.components.RequestPeoplePhotos(request.id, request.status, Modifier.padding(16.dp))
        Row(
            Modifier.padding(16.dp).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = androidx.compose.ui.graphics.Color(com.example.nonnoapp.core.maps.categoryStyle(request.category).second).copy(alpha = .12f),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(androidx.compose.ui.res.painterResource(com.example.nonnoapp.core.maps.categoryStyle(request.category).first), null, tint = androidx.compose.ui.graphics.Color(com.example.nonnoapp.core.maps.categoryStyle(request.category).second))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    request.category.replaceFirstChar { it.uppercase() },
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (assigned) friendlyStatus(request.status)
                    else
                        request.distanceKm?.let { "Aprox. " + it.display() + " km de tu zona" }
                            ?: "Ubicación aproximada",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (assigned && request.audioId != null) {
                    Text(
                        "Incluye nota de voz",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    if (assigned) "Ver mi tarea" else "Ver solicitud",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                )
            }
            Text("›", fontSize = 30.sp, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun RequestDetails(
    request: VolunteerRequest,
    assigned: Boolean,
    busy: Boolean,
    onAccept: () -> Unit,
    onRelease: () -> Unit,
    onDismiss: () -> Unit,
    downloadAudio: (suspend (String, File) -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val (statusBackground, statusText) =
        when (request.status) {
            "PENDIENTE",
            "FINALIZADA" -> colors.secondaryContainer to colors.onSecondaryContainer
            "CANCELADA" -> colors.errorContainer to colors.onErrorContainer
            else -> colors.primaryContainer to colors.onPrimaryContainer
        }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        com.example.nonnoapp.core.ui.components.RequestPeoplePhotos(request.id, request.status)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = VolunteerControlShape,
                color = colors.primaryContainer,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        HeartGlyph,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    request.category.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Surface(color = statusBackground, contentColor = statusText, shape = CircleShape) {
                    Text(
                        friendlyStatus(request.status),
                        Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceVariant,
            contentColor = colors.onSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val message = request.description?.takeIf { it.isNotBlank() }
                val audioId = request.audioId
                if (message != null) {
                    Text(
                        "Mensaje de la solicitud",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primary,
                    )
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                }
                if (audioId != null && downloadAudio != null) {
                    if (message != null) HorizontalDivider(color = colors.outlineVariant)
                    key(request.id, audioId) { VolunteerVoiceNote(audioId, downloadAudio) }
                } else if (message == null) {
                    Text(
                        "No hay un mensaje ni una nota de voz disponible.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (assigned) {
            if (request.status == "ACEPTADA") {
                var confirming by remember(request.id) { mutableStateOf(false) }
                OutlinedButton(
                    onClick = { confirming = true },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Cancelar mi ayuda", color = colors.error) }
                if (confirming) AlertDialog(
                    onDismissRequest = { confirming = false },
                    title = { Text("¿Cancelar tu ayuda?") },
                    text = { Text("Avisaremos al adulto mayor y volveremos a publicar la solicitud para que otra persona pueda ayudar.") },
                    confirmButton = {
                        TextButton(onClick = { confirming = false; onRelease() }, enabled = !busy) {
                            Text("Sí, cancelar mi ayuda", color = colors.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirming = false }) { Text("Mantener mi ayuda") }
                    },
                )
            }
            Text(
                "El lugar de la solicitud está marcado en el mapa.",
                color = colors.onSurfaceVariant,
            )
        } else {
            Text(
                "El mapa muestra la zona aproximada hasta que aceptes la solicitud.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            Button(
                onClick = onAccept,
                enabled = !busy,
                shape = VolunteerControlShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text("Quiero ayudar", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
                Text("Ahora no, ocultar para mí")
            }
        }
    }
}

internal fun friendlyStatus(status: String) =
    when (status) {
        "PENDIENTE" -> "Disponible"
        "ACEPTADA" -> "En curso"
        "FINALIZADA" -> "Finalizada"
        "CANCELADA" -> "Cancelada"
        else -> status
    }

private fun glyph(name: String, body: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .apply {
            path(
                fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
                pathFillType = androidx.compose.ui.graphics.PathFillType.EvenOdd,
                pathBuilder = body,
            )
        }
        .build()

private val SearchGlyph =
    glyph("Search") {
        moveTo(10f, 3f)
        arcTo(7f, 7f, 0f, true, false, 14.9f, 15f)
        lineTo(20.5f, 20.6f)
        lineTo(22f, 19.1f)
        lineTo(16.4f, 13.5f)
        arcTo(7f, 7f, 0f, false, false, 10f, 3f)
        close()
        moveTo(10f, 5f)
        arcTo(5f, 5f, 0f, true, true, 10f, 15f)
        arcTo(5f, 5f, 0f, true, true, 10f, 5f)
        close()
    }
private val MapGlyph =
    glyph("Map") {
        moveTo(3f, 5f)
        lineTo(9f, 3f)
        lineTo(15f, 5f)
        lineTo(21f, 3f)
        lineTo(21f, 19f)
        lineTo(15f, 21f)
        lineTo(9f, 19f)
        lineTo(3f, 21f)
        close()
        moveTo(9f, 5f)
        lineTo(9f, 17f)
        lineTo(15f, 19f)
        lineTo(15f, 7f)
        close()
    }
private val TasksGlyph =
    glyph("Tasks") {
        moveTo(5f, 3f)
        lineTo(19f, 3f)
        lineTo(19f, 21f)
        lineTo(5f, 21f)
        close()
        moveTo(8f, 7f)
        lineTo(16f, 7f)
        lineTo(16f, 9f)
        lineTo(8f, 9f)
        close()
        moveTo(8f, 12f)
        lineTo(16f, 12f)
        lineTo(16f, 14f)
        lineTo(8f, 14f)
        close()
        moveTo(8f, 17f)
        lineTo(13f, 17f)
        lineTo(13f, 19f)
        lineTo(8f, 19f)
        close()
    }
private val HeartGlyph =
    glyph("Help") {
        moveTo(12f, 21f)
        lineTo(3f, 12f)
        curveTo(-3f, 5f, 6f, -1f, 12f, 6f)
        curveTo(18f, -1f, 27f, 5f, 21f, 12f)
        close()
    }

private val AlertsGlyph =
    glyph("Mis alertas") {
        moveTo(12f, 22f)
        curveTo(13.1f, 22f, 14f, 21.1f, 14f, 20f)
        lineTo(10f, 20f)
        curveTo(10f, 21.1f, 10.9f, 22f, 12f, 22f)
        close()
        moveTo(18f, 16f)
        lineTo(18f, 11f)
        curveTo(18f, 7.93f, 16.36f, 5.36f, 13.5f, 4.68f)
        lineTo(13.5f, 4f)
        curveTo(13.5f, 3.17f, 12.83f, 2.5f, 12f, 2.5f)
        curveTo(11.17f, 2.5f, 10.5f, 3.17f, 10.5f, 4f)
        lineTo(10.5f, 4.68f)
        curveTo(7.64f, 5.36f, 6f, 7.92f, 6f, 11f)
        lineTo(6f, 16f)
        lineTo(4f, 18f)
        lineTo(20f, 18f)
        close()
    }

@Composable
fun VolunteerBottomNavigation(
    assigned: Boolean,
    busy: Boolean,
    onExplore: () -> Unit,
    onTasks: () -> Unit,
    onAlerts: () -> Unit,
    alertsSelected: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.surface)) {
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("volunteer_navigation_surface"),
        shape = androidx.compose.ui.graphics.RectangleShape,
        color = colors.surface,
        shadowElevation = 0.dp,
    ) {
    NavigationBar(
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0),
    ) {
        NavigationBarItem(
            selected = !assigned && !alertsSelected,
            onClick = { if (!busy) onExplore() },
            enabled = !busy,
            icon = { Icon(MapGlyph, null) },
            label = { Text("Explorar") },
            colors =
                NavigationBarItemDefaults.colors(
                    indicatorColor = colors.primaryContainer,
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                ),
        )
        NavigationBarItem(
            selected = assigned && !alertsSelected,
            onClick = { if (!busy) onTasks() },
            enabled = !busy,
            icon = { Icon(TasksGlyph, null) },
            label = { Text("Mis tareas") },
            colors =
                NavigationBarItemDefaults.colors(
                    indicatorColor = colors.primaryContainer,
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                ),
        )
        NavigationBarItem(
            selected = alertsSelected,
            onClick = { if (!busy) onAlerts() },
            enabled = !busy,
            icon = { Icon(AlertsGlyph, null) },
            label = { Text("Mis alertas") },
            colors = NavigationBarItemDefaults.colors(
                indicatorColor = colors.errorContainer,
                unselectedIconColor = colors.onSurfaceVariant,
                unselectedTextColor = colors.onSurfaceVariant,
                selectedIconColor = colors.error,
                selectedTextColor = colors.error,
            ),
        )
    }
    }
    }
}
