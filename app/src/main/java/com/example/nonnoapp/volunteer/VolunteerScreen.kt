package com.example.nonnoapp.volunteer

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.semantics.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
fun VolunteerScreen(modifier: Modifier = Modifier, repository: VolunteerRepository? = null,
    placeSearchRepository: PlaceSearchRepository? = null,
    changes: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
    onProfile: () -> Unit = {},
    automaticLocationEnabled: Boolean = true) {
    val source = repository ?: remember { DemoVolunteerRepository() }
    val context = LocalContext.current
    val downloadAudio = remember(source) { (source as? HttpVolunteerRepository)?.let { it::downloadAudio } }
    val places = placeSearchRepository ?: remember(source) {
        (source as? HttpVolunteerRepository)?.placeSearch ?: defaultPlaceSearchRepository(context)
    }
    val model: VolunteerViewModel = viewModel(key = if (source.demonstration) "volunteer-demo" else "volunteer-" + System.identityHashCode(source), factory = remember(source) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = VolunteerViewModel(source) as T
        }
    })
    val state by model.state.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(model, changes) {
        changes.collect {
            if (model.state.value.area != null || model.state.value.assigned) model.refresh()
        }
    }
    LaunchedEffect(model, lifecycle) {
        if (!model.demonstration) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(20_000)
                model.refreshDiscovery()
            }
        }
    }
    var radius by rememberSaveable { mutableStateOf("5") }
    var category by rememberSaveable { mutableStateOf("") }
    var myLocation by remember { mutableStateOf<SearchArea?>(null) }
    var locationStatus by remember { mutableStateOf<String?>(null) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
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
        model.search(center.latitude.toString(), center.longitude.toString(), newRadius, newCategory)
    }
    LaunchedEffect(model, automaticLocationEnabled, state.area, state.assigned) {
        if (state.area != null || state.assigned || !automaticLocationEnabled) return@LaunchedEffect
        if (model.demonstration) {
            chooseArea(SearchArea(-12.0464, -77.0428))
            return@LaunchedEffect
        }
        if (!hasVolunteerLocationPermission(context)) {
            locationStatus = "Pulsa Usar mi ubicación o elige una zona en el mapa."
            return@LaunchedEffect
        }
        locationStatus = "Buscando tu ubicación…"
        try {
            val connected = source as? HttpVolunteerRepository
            if (connected != null && !connected.hasLocationConsent()) {
                locationStatus = "Autoriza el uso de tu ubicación en Mi perfil para ver solicitudes cercanas."
                return@LaunchedEffect
            }
            val location = currentVolunteerLocation(context)
            if (location == null) {
                locationStatus = "No pudimos ubicarte. Puedes reintentar o elegir una zona en el mapa."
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
    VolunteerAppearance {
        if (pickerOpen) LocationPickerDialog(
            initialPoint = state.area ?: myLocation ?: SearchArea(-12.0464, -77.0428),
            onDismiss = { pickerOpen = false },
            onConfirm = { pickerOpen = false; chooseArea(it) }, placeSearchRepository = places,
            markers = if (state.assigned) emptyList() else state.items.map { it.toMapMarker() })
        if (filtersOpen) VolunteerFilters(radius, category, onDismiss = { filtersOpen = false }, onApply = { km, filter ->
            radius = km
            category = filter.trim()
            filtersOpen = false
            explore(km, filter.trim())
        })
        VolunteerHomeContent(state, model.demonstration, radius, category, myLocation, modifier,
            downloadAudio = downloadAudio,
            locationStatus = locationStatus,
            onChooseZone = { pickerOpen = true }, onFilters = { filtersOpen = true },
            onLocation = { myLocation = it; chooseArea(it) }, onOpen = model::open,
            onAccept = model::accept, onDismiss = model::dismiss, onBack = model::back,
            onRefresh = { model.refresh() }, onExplore = { explore() }, onTasks = model::showAssigned, onProfile = onProfile)
    }
}
