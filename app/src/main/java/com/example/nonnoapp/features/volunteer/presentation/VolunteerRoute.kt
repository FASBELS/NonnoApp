package com.example.nonnoapp.features.volunteer.presentation

import com.example.nonnoapp.core.ui.components.screenMotion
import com.example.nonnoapp.features.emergency.data.isActive

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nonnoapp.features.volunteer.domain.PlaceSearchRepository
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.domain.VolunteerRepository
import com.example.nonnoapp.features.volunteer.location.currentVolunteerLocation
import com.example.nonnoapp.features.volunteer.location.hasVolunteerLocationPermission
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VolunteerRoute(
    repository: VolunteerRepository,
    placeSearchRepository: PlaceSearchRepository,
    downloadAudio: suspend (String, File) -> Unit,
    hasLocationConsent: suspend () -> Boolean,
    modifier: Modifier = Modifier,
    changes: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
    onProfile: () -> Unit = {},
    onAlerts: () -> Unit = {},
    emergencyAlerts: List<com.example.nonnoapp.features.emergency.data.ReceivedAlert> = emptyList(),
    onAlertMarker: (String) -> Unit = {},
    automaticLocationEnabled: Boolean = true,
    displayName: String = "Voluntario",
    onRequestLocationConsent: () -> Unit = {},
    tabRequest: Int = 0,
    tasksRequested: Boolean = false,
) {
    val context = LocalContext.current
    val app = context.applicationContext as com.example.nonnoapp.NonnoApplication
    val owner = app.sessions.remembered()?.user?.id.orEmpty()
    val searchPreferences = remember(owner) {
        context.getSharedPreferences("volunteer-search-$owner", android.content.Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()
    val model: VolunteerViewModel =
        viewModel(
            key = "volunteer-" + System.identityHashCode(repository),
            factory =
                remember(repository) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            VolunteerViewModel(repository) as T
                    }
                },
        )
    val state by model.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(model, changes) {
        changes.collect {
            if (model.state.value.area != null || model.state.value.assigned) model.refresh()
        }
    }
    LaunchedEffect(model, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(8_000)
                model.refreshLive()
            }
        }
    }
    var radius by rememberSaveable(owner) { mutableStateOf(searchPreferences.getString("radius", "5") ?: "5") }
    var category by rememberSaveable(owner) { mutableStateOf(searchPreferences.getString("category", "") ?: "") }
    LaunchedEffect(model, owner) {
        val latitude = searchPreferences.getString("latitude", null)?.toDoubleOrNull()
        val longitude = searchPreferences.getString("longitude", null)?.toDoubleOrNull()
        if (model.state.value.area == null && !model.state.value.assigned && latitude != null && longitude != null) {
            model.searchArea(SearchArea(latitude, longitude), radius, category)
        }
    }
    LaunchedEffect(state.area, owner) {
        state.area?.let { area ->
            searchPreferences.edit()
                .putString("latitude", area.latitude.toString())
                .putString("longitude", area.longitude.toString())
                .putString("radius", area.radiusKm.toString())
                .putString("category", area.category)
                .apply()
        }
    }
    var handledTabRequest by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(tabRequest) {
        if (tabRequest > handledTabRequest) {
            handledTabRequest = tabRequest
            if (tasksRequested) model.showAssigned()
            else model.state.value.area?.let { model.searchArea(it, radius, category) }
                ?: model.showDiscoveryWithoutArea()
        }
    }
    var myLocation by rememberSaveable(
        stateSaver = listSaver<SearchArea?, Double>(
            save = { point -> point?.let { listOf(it.latitude, it.longitude) } ?: emptyList() },
            restore = { values -> values.takeIf { it.size == 2 }?.let { SearchArea(it[0], it[1]) } },
        ),
    ) { mutableStateOf<SearchArea?>(null) }
    var locationStatus by remember { mutableStateOf<String?>(null) }
    var alertMarkers by remember { mutableStateOf<List<com.example.nonnoapp.core.maps.MapMarker>>(emptyList()) }
    val resolvedAlertAddresses = remember { mutableMapOf<String, SearchArea?>() }
    var alertClock by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { alertClock = System.currentTimeMillis(); delay(1000) }
    }
    val activeEmergencyAlerts = emergencyAlerts.filter { it.isActive(alertClock) }
    LaunchedEffect(activeEmergencyAlerts, placeSearchRepository) {
        val latestByElder = activeEmergencyAlerts
            .groupBy { it.elderId ?: it.id }
            .values
            .mapNotNull { it.maxByOrNull { alert -> alert.time } }
            .sortedByDescending { it.time }
        alertMarkers = latestByElder.mapNotNull { alert ->
            val savedPoint = if (alert.latitude != null && alert.longitude != null) {
                SearchArea(alert.latitude, alert.longitude)
            } else null
            val address = alert.address?.takeIf(String::isNotBlank)
            if (savedPoint == null && address == null) return@mapNotNull null
            try {
                val point = savedPoint ?: resolvedAlertAddresses.getOrPut(requireNotNull(address)) {
                    placeSearchRepository.search(requireNotNull(address)).firstOrNull()?.point
                } ?: return@mapNotNull null
                com.example.nonnoapp.core.maps.MapMarker("emergency:${alert.id}", "Alerta urgente", com.example.nonnoapp.core.maps.MapPoint(point.latitude, point.longitude), urgent = true)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { null }
        }
    }
    fun chooseArea(area: SearchArea) {
        locationStatus = null
        model.searchArea(area, radius, category)
    }
    fun explore(newRadius: String = radius, newCategory: String = category) {
        if (state.assigned && state.area == null) {
            model.showDiscoveryWithoutArea()
            return
        }
        val center = state.area ?: return
        model.search(
            center.latitude.toString(),
            center.longitude.toString(),
            newRadius,
            newCategory,
        )
    }
    LaunchedEffect(model, automaticLocationEnabled, state.area, state.assigned) {
        if (model.state.value.area != null || state.assigned || !automaticLocationEnabled) {
            locationStatus = null
            return@LaunchedEffect
        }
        if (!hasVolunteerLocationPermission(context)) {
            locationStatus = "Pulsa Usar mi ubicación o elige una zona en el mapa."
            return@LaunchedEffect
        }
        locationStatus = "Buscando tu ubicación…"
        try {
            if (!hasLocationConsent()) {
                locationStatus =
                    "Usa «Usar mi ubicación» en los filtros para autorizarla."
                return@LaunchedEffect
            }
            val location = currentVolunteerLocation(context)
            if (location == null) {
                locationStatus =
                    "No pudimos ubicarte. Puedes reintentar o elegir una zona en el mapa."
            } else if (model.state.value.area == null && !model.state.value.assigned) {
                val point = SearchArea(location.latitude, location.longitude)
                myLocation = point
                chooseArea(point)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            locationStatus = "No pudimos iniciar la búsqueda. Revisa tu conexión o elige una zona."
        }
    }
    VolunteerScreen(
        state = state,
        radius = radius,
        category = category,
        myLocation = myLocation,
        locationStatus = locationStatus.takeIf { state.area == null && myLocation == null },
        placeSearchRepository = placeSearchRepository,
        downloadAudio = downloadAudio,
        modifier = modifier.screenMotion(state.assigned to state.selected),
        onChooseArea = ::chooseArea,
        onApplyFilters = { km, filter, center ->
            radius = km
            category = filter.trim()
            if (center != null) model.searchArea(center, km, filter.trim())
            else explore(km, filter.trim())
        },
        onLocation = {
            myLocation = it
            chooseArea(it)
        },
        onOpen = model::open,
        onAccept = model::accept,
        onRelease = model::release,
        onDismiss = model::dismiss,
        onBack = model::back,
        onRefresh = { model.refresh() },
        onExplore = { explore() },
        onTasks = model::showAssigned,
        onProfile = onProfile,
        onAlerts = onAlerts,
        emergencyAlertsPending = emergencyAlerts.isNotEmpty(),
        alertMarkers = alertMarkers,
        onAlertMarker = onAlertMarker,
        displayName = displayName,
        tabRequest = tabRequest,
        tasksRequested = tasksRequested,
        onLocationRequest = {
            scope.launch {
                try {
                    if (!hasLocationConsent()) onRequestLocationConsent()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    locationStatus = "No pudimos comprobar el permiso de ubicación. Revisa tu conexión."
                }
            }
        },
    )
}
