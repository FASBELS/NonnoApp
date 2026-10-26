package com.example.nonnoapp.volunteer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.nonnoapp.maps.MapCamera
import com.example.nonnoapp.maps.MapContent
import com.example.nonnoapp.maps.MapEvents
import com.example.nonnoapp.maps.MapMode
import com.example.nonnoapp.maps.MapSurface

/** Reusable point picker for either role. Only confirmation publishes the draft location. */
@Composable
fun LocationPickerDialog(
    initialPoint: SearchArea,
    onDismiss: () -> Unit,
    onConfirm: (SearchArea) -> Unit,
    placeSearchRepository: PlaceSearchRepository? = null
) {
    val context = LocalContext.current
    val places = placeSearchRepository ?: remember { defaultPlaceSearchRepository(context) }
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
                results = places.search(submitted)
                searchMessage = if (results.isEmpty()) "No encontramos ese lugar. Añade el distrito o la ciudad, o ajusta el pin manualmente."
                    else "Elige un resultado para ubicarlo en el mapa."
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { searchMessage = "No se pudo buscar. Revisa tu conexión o elige el punto con el pin." }
            finally { searching = false }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Elige la ubicación", style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(value = query, onValueChange = { query = it; results = emptyList(); searchMessage = null },
                        enabled = !searching, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Dirección o lugar en Perú") },
                        placeholder = { Text("Ej.: Plaza de Armas, Arequipa") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }))
                    Button(onClick = ::search, enabled = !searching, modifier = Modifier.fillMaxWidth()) {
                        Text(if (searching) "Buscando…" else "Buscar")
                    }
                    Text("La búsqueda se envía a OpenStreetMap/Nominatim. Usa calles o lugares públicos, sin datos personales.", style = MaterialTheme.typography.bodySmall)
                    searchMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    MapSurface(content = MapContent(
                        camera = MapCamera(cameraCenter.toMapPoint(), zoom = 17.0, recenterKey = recenterKey),
                        currentLocation = myLocation?.toMapPoint(), mode = MapMode.SELECT_LOCATION),
                        events = MapEvents(onPointChanged = { draftPoint = it.toSearchArea(); ready = true },
                            onMovingChanged = { moving = it }), modifier = Modifier.fillMaxSize())
                    if (results.isNotEmpty()) Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth().heightIn(max = 180.dp), shadowElevation = 4.dp) {
                        LazyColumn {
                            items(results) { result ->
                                TextButton(onClick = {
                                    cameraCenter = result.point
                                    draftPoint = result.point
                                    ready = false
                                    recenterKey++
                                    results = emptyList()
                                    searchMessage = "Lugar ubicado. Ajusta el pin antes de confirmar."
                                    keyboard?.hide()
                                }, modifier = Modifier.fillMaxWidth()) { Text(result.name) }
                            }
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (moving) "Ajustando el punto…" else "El lugar elegido es el que está bajo la punta del pin.")
                    LocationSearchButton(enabled = true, onLocation = {
                        myLocation = it
                        cameraCenter = it
                        draftPoint = it
                        results = emptyList()
                        searchMessage = null
                        ready = false
                        recenterKey++
                    })
                    Button(onClick = { onConfirm(draftPoint) }, enabled = ready && !moving, modifier = Modifier.fillMaxWidth()) {
                        Text("Usar este punto")
                    }
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
                }
            }
        }
    }
}
