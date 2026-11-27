package com.example.nonnoapp.features.volunteer.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clipToBounds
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
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onExplore: () -> Unit,
    onTasks: () -> Unit,
    onProfile: () -> Unit = {},
    displayName: String = "Voluntario",
) {
    var listOpen by rememberSaveable { mutableStateOf(false) }
    var mappedRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    val sheetState =
        rememberStandardBottomSheetState(
            initialValue = SheetValue.PartiallyExpanded,
            skipHiddenState = true,
        )
    val sheetListState = rememberLazyListState()
    val selected = state.selected
    if (selected != null && mappedRequestId == selected.id) {
        val closeMap = { mappedRequestId = null }
        BackHandler(onBack = closeMap)
        Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Box(Modifier.fillMaxWidth().height(56.dp).clipToBounds()) {
                VolunteerWaves()
                Box(Modifier.align(Alignment.CenterStart).padding(start = 20.dp)) {
                    VolunteerBack(closeMap, label = "Volver al detalle")
                }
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
        )
        return
    }
    val colors = MaterialTheme.colorScheme
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val visible = state.items
    val center = state.area ?: SearchArea(-12.0464, -77.0428)
    Column(modifier.fillMaxSize().background(colors.background)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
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
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.97f),
                        state = sheetListState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text("Ayuda cerca de ti", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                locationStatus ?: "Elige una solicitud para conocer más",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            if (state.busy)
                                LinearProgressIndicator(
                                    Modifier.fillMaxWidth().padding(top = 12.dp),
                                )
                            state.error?.let {
                                Surface(
                                    color = colors.errorContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                ) {
                                    Text(
                                        it,
                                        Modifier.padding(12.dp),
                                        color = colors.onErrorContainer,
                                    )
                                }
                            }
                        }
                        if (state.error != null && !state.busy)
                            item {
                                OutlinedButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = VolunteerControlShape, border = volunteerOutline(),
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
                Column(Modifier.fillMaxSize().padding(bottom = peekHeight)) {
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
                        Box(Modifier.fillMaxWidth().clipToBounds()) {
                            VolunteerWaves()
                            Column(Modifier.fillMaxWidth()) {
                                VolunteerProfileHeader(displayName = displayName, onProfile = onProfile)
                                Column(
                                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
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
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(1.dp, colors.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                                ) {
                                    Row(
                                        Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(SearchGlyph, contentDescription = null, tint = colors.primary)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "¿Dónde quieres ayudar?",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                "Busca una dirección o elige en el mapa",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.onSurface,
                                            )
                                        }
                                        Text("›", fontSize = 28.sp, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        val currentPoint = myLocation?.toMapPoint()
                        MapSurface(
                            content =
                                MapContent(
                                    center.toMapCamera(),
                                    visible.map { it.toMapMarker() },
                                    currentPoint,
                                    searchCenter =
                                        state.area?.toMapPoint()?.takeUnless { it == currentPoint },
                                    searchRadius = state.area?.let { MapSearchRadius(it.toMapPoint(), it.radiusKm) },
                                ),
                            events =
                                MapEvents(
                                    onMarkerClick = { id ->
                                        if (!state.busy)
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
    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        shape = VolunteerCardShape,
        border = volunteerOutline(enabled),
        colors = CardDefaults.outlinedCardColors(containerColor = colors.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 100.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = VolunteerControlShape,
                color = colors.primaryContainer,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(HeartGlyph, null, tint = colors.primary)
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
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                )
            }
        }
    }
}

@Composable
internal fun RequestDetails(
    request: VolunteerRequest,
    assigned: Boolean,
    busy: Boolean,
    onAccept: () -> Unit,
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(HeartGlyph, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    request.category.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Surface(color = statusBackground, contentColor = statusText, shape = CircleShape) {
                    Text(
                        friendlyStatus(request.status),
                        Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        request.createdAt?.let { sent ->
            Text(
                "Enviada el " + requestDateFormat.format(sent),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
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
                    HorizontalDivider(color = colors.outlineVariant)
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
            Text(
                "El lugar de la solicitud está marcado en el mapa.",
                style = MaterialTheme.typography.bodySmall,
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
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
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

@Composable
internal fun VolunteerBottomNavigation(
    assigned: Boolean,
    busy: Boolean,
    onExplore: () -> Unit,
    onTasks: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(
        modifier = Modifier.heightIn(min = 88.dp),
        containerColor = colors.surface,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0),
    ) {
        NavigationBarItem(
            selected = !assigned,
            onClick = { if (!busy) onExplore() },
            enabled = !busy,
            icon = { Icon(MapGlyph, null) },
            label = { Text("Explorar", style = MaterialTheme.typography.bodyMedium) },
            colors =
                NavigationBarItemDefaults.colors(
                    indicatorColor = colors.primaryContainer,
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
        )
        NavigationBarItem(
            selected = assigned,
            onClick = { if (!busy) onTasks() },
            enabled = !busy,
            icon = { Icon(TasksGlyph, null) },
            label = { Text("Mis tareas", style = MaterialTheme.typography.bodyMedium) },
            colors =
                NavigationBarItemDefaults.colors(
                    indicatorColor = colors.primaryContainer,
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
        )
    }
}
