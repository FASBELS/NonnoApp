package com.example.nonnoapp.features.volunteer.presentation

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
    automaticLocationEnabled: Boolean = true,
    displayName: String = "Voluntario",
    onRequestLocationConsent: () -> Unit = {},
) {
    val context = LocalContext.current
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
                delay(20_000)
                model.refreshDiscovery()
            }
        }
    }
    var radius by rememberSaveable { mutableStateOf("5") }
    var category by rememberSaveable { mutableStateOf("") }
    var myLocation by rememberSaveable(
        stateSaver = listSaver<SearchArea?, Double>(
            save = { point -> point?.let { listOf(it.latitude, it.longitude) } ?: emptyList() },
            restore = { values -> values.takeIf { it.size == 2 }?.let { SearchArea(it[0], it[1]) } },
        ),
    ) { mutableStateOf<SearchArea?>(null) }
    var locationStatus by remember { mutableStateOf<String?>(null) }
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
        if (state.area != null || state.assigned || !automaticLocationEnabled) return@LaunchedEffect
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
        locationStatus = locationStatus,
        placeSearchRepository = placeSearchRepository,
        downloadAudio = downloadAudio,
        modifier = modifier,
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
        onDismiss = model::dismiss,
        onBack = model::back,
        onRefresh = { model.refresh() },
        onExplore = { explore() },
        onTasks = model::showAssigned,
        onProfile = onProfile,
        displayName = displayName,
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
