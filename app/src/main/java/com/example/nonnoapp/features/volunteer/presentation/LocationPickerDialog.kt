package com.example.nonnoapp.features.volunteer.presentation

import androidx.compose.material3.OutlinedButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.nonnoapp.core.maps.MapCamera
import com.example.nonnoapp.core.maps.MapContent
import com.example.nonnoapp.core.maps.MapEvents
import com.example.nonnoapp.core.maps.MapMarker
import com.example.nonnoapp.core.maps.MapMode
import com.example.nonnoapp.core.maps.MapSurface
import com.example.nonnoapp.core.maps.reverseAddress
import com.example.nonnoapp.features.volunteer.domain.AddressResult
import com.example.nonnoapp.features.volunteer.domain.PlaceSearchRepository
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LocationPickerDialog(
    initialPoint: SearchArea,
    onDismiss: () -> Unit,
    onConfirm: (SearchArea) -> Unit,
    placeSearchRepository: PlaceSearchRepository,
    markers: List<MapMarker> = emptyList(),
    title: String = "Elige la ubicación",
    instructions: String? = null,
    confirmLabel: String = "Usar este punto",
    requirePointSelection: Boolean = false,
    homeLayout: Boolean = false,
    backdrop: @Composable () -> Unit = {},
    cancelButton: @Composable (onClick: () -> Unit) -> Unit = { onClick ->
        TextButton(onClick = onClick, colors = com.example.nonnoapp.core.ui.components.nonnoDestructiveTextButtonColors()) { Text("Cancelar") }
    },
    onLocationRequest: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AddressResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    var cameraCenter by remember { mutableStateOf(initialPoint) }
    var draftPoint by remember { mutableStateOf(initialPoint) }
    var myLocation by remember { mutableStateOf<SearchArea?>(null) }
    var ready by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var recenterKey by remember { mutableStateOf(0) }
    var selectionRevision by remember { mutableStateOf(0) }
    var gpsRequestRevision by remember { mutableStateOf<Int?>(null) }
    val pointSelected =
        recenterKey > 0 ||
            abs(draftPoint.latitude - initialPoint.latitude) > 0.00001 ||
            abs(draftPoint.longitude - initialPoint.longitude) > 0.00001
    fun centerOn(point: SearchArea) {
        selectionRevision++
        cameraCenter = point
        draftPoint = point
        ready = false
        recenterKey++
    }
    val settledPoint = if (!homeLayout && ready && !moving) draftPoint.toMapPoint() else null
    var pinnedAddress by remember(settledPoint) { mutableStateOf<String?>(null) }
    var addressChecked by remember(settledPoint) { mutableStateOf(false) }
    LaunchedEffect(context, settledPoint) {
        if (settledPoint != null) {
            delay(450)
            pinnedAddress = reverseAddress(context, settledPoint)
            addressChecked = true
        }
    }
    fun search() {
        if (searching) return
        keyboard?.hide()
        if (query.trim().length !in 3..200) {
            searchMessage = "Escribe una calle, dirección o lugar de al menos tres caracteres."
            return
        }
        val submitted = query
        searching = true
        results = emptyList()
        searchMessage = "Buscando lugares…"
        scope.launch {
            try {
                results = placeSearchRepository.search(submitted)
                searchMessage =
                    if (results.isEmpty())
                        "No encontramos ese lugar. Añade el distrito o la ciudad, o ajusta el pin manualmente."
                    else "Elige un resultado para ubicarlo en el mapa."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                searchMessage = "No se pudo buscar. Revisa tu conexión o elige el punto con el pin."
            } finally {
                searching = false
            }
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                backdrop()
                val mapHeight = (maxHeight - 390.dp).coerceAtLeast(220.dp)
                val controlHeight = Modifier.heightIn(min = if (homeLayout) 56.dp else 48.dp)
                val hintStyle = MaterialTheme.typography.bodySmall
                val fieldLabel = "Dirección o lugar en Perú"
                val scroll = if (homeLayout) Modifier.verticalScroll(rememberScrollState()) else Modifier
                Column(
                    Modifier.fillMaxSize().then(scroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        Modifier.padding(horizontal = 16.dp, vertical = if (homeLayout) 6.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (homeLayout) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                        } else Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            cancelButton(onDismiss)
                        }
                        if (!homeLayout && instructions != null) {
                            Text(
                                instructions,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        OutlinedTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                results = emptyList()
                                searchMessage = null
                            },
                            enabled = !searching,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().then(
                                if (homeLayout) Modifier.semantics { contentDescription = fieldLabel }
                                else Modifier.heightIn(min = 64.dp).semantics { contentDescription = fieldLabel },
                            ),
                            placeholder = { Text(fieldLabel) },
                            shape = if (homeLayout) OutlinedTextFieldDefaults.shape else VolunteerFieldShape,
                            colors = if (homeLayout) OutlinedTextFieldDefaults.colors() else volunteerFieldColors(),
                            textStyle = if (homeLayout) MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 18.sp,
                            ) else MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { search() }),
                        )
                        Button(
                            onClick = ::search,
                            enabled = !searching,
                            modifier = Modifier.fillMaxWidth().then(controlHeight),
                            shape = VolunteerControlShape,
                        ) {
                            Text(
                                if (searching) "Buscando…" else "Buscar",
                                style = if (homeLayout) MaterialTheme.typography.labelLarge
                                    else LocalTextStyle.current,
                            )
                        }
                        if (homeLayout && instructions != null) {
                            Text(
                                instructions,
                                style = hintStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        searchMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    if (results.isNotEmpty())
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 210.dp).padding(horizontal = 16.dp),
                        ) {
                            items(results) { result ->
                                OutlinedButton(
                                    onClick = {
                                        centerOn(result.point)
                                        results = emptyList()
                                        searchMessage =
                                            "Lugar ubicado. Ajusta el pin antes de confirmar."
                                        keyboard?.hide()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(result.name, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    BoxWithConstraints(
                        if (homeLayout) Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(mapHeight)
                        else Modifier.fillMaxWidth().weight(1f),
                    ) {
                        MapSurface(
                            content =
                                MapContent(
                                    camera =
                                        MapCamera(
                                            cameraCenter.toMapPoint(),
                                            zoom = 17.0,
                                            recenterKey = recenterKey,
                                        ),
                                    markers = markers,
                                    currentLocation = myLocation?.toMapPoint(),
                                    mode = MapMode.SELECT_LOCATION,
                                ),
                            events =
                                MapEvents(
                                    onPointChanged = {
                                        draftPoint = it.toSearchArea()
                                        ready = true
                                    },
                                    onMovingChanged = {
                                        if (it && !moving) selectionRevision++
                                        moving = it
                                    },
                                    onMapClick = { centerOn(it.toSearchArea()) },
                                    onMarkerClick = { id ->
                                        markers
                                            .firstOrNull { it.id == id }
                                            ?.let { centerOn(it.point.toSearchArea()) }
                                    },
                                ),
                            modifier = Modifier.matchParentSize(),
                        )
                        val addressText =
                            when {
                                moving -> "Ajustando el punto…"
                                !ready -> "Cargando ubicación…"
                                !addressChecked -> "Buscando dirección…"
                                else -> pinnedAddress ?: "Dirección no disponible"
                            }
                        if (!homeLayout && maxHeight >= 150.dp) {
                            Box(
                                Modifier.fillMaxWidth()
                                    .height((maxHeight / 2 - 48.dp).coerceAtLeast(52.dp)),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Surface(
                                    modifier =
                                        Modifier.padding(horizontal = 16.dp).widthIn(max = 306.dp),
                                    shape = VolunteerControlShape,
                                    color = MaterialTheme.colorScheme.inverseSurface,
                                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                    shadowElevation = 4.dp,
                                ) {
                                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                        Text(
                                            "Ubicación elegida",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                        Text(
                                            addressText,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Column(
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LocationSearchButton(
                            enabled = true,
                            pickerLayout = homeLayout,
                            onRequest = {
                                gpsRequestRevision = selectionRevision
                                onLocationRequest()
                            },
                            onLocation = {
                                myLocation = it
                                if (gpsRequestRevision == selectionRevision) {
                                    centerOn(it)
                                    results = emptyList()
                                    searchMessage = null
                                }
                            },
                        )
                        Button(
                            onClick = { onConfirm(draftPoint) },
                            enabled = ready && !moving && (!requirePointSelection || pointSelected),
                            modifier = Modifier.fillMaxWidth().then(controlHeight),
                            shape = VolunteerControlShape,
                        ) {
                            Text(
                                confirmLabel,
                                style = if (homeLayout) MaterialTheme.typography.labelLarge
                                    else LocalTextStyle.current,
                            )
                        }
                        if (homeLayout) cancelButton(onDismiss)
                    }
                }
            }
        }
    }
}
