package com.example.nonnoapp.features.volunteer.presentation

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.example.nonnoapp.features.volunteer.domain.PlaceSearchRepository
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.domain.VolunteerRequest
import java.io.File

@Composable
internal fun VolunteerScreen(
    state: VolunteerState,
    radius: String,
    category: String,
    myLocation: SearchArea?,
    locationStatus: String?,
    placeSearchRepository: PlaceSearchRepository,
    downloadAudio: suspend (String, File) -> Unit,
    onChooseArea: (SearchArea) -> Unit,
    onApplyFilters: (String, String, SearchArea?) -> Unit,
    onLocation: (SearchArea) -> Unit,
    onOpen: (VolunteerRequest) -> Unit,
    onAccept: () -> Unit,
    onRelease: () -> Unit,
    onDismiss: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onExplore: () -> Unit,
    onTasks: () -> Unit,
    onProfile: () -> Unit,
    onAlerts: () -> Unit,
    emergencyAlertsPending: Boolean,
    alertMarkers: List<com.example.nonnoapp.core.maps.MapMarker>,
    onAlertMarker: (String) -> Unit,
    displayName: String,
    onLocationRequest: () -> Unit,
    modifier: Modifier = Modifier,
    tabRequest: Int = 0,
    tasksRequested: Boolean = false,
) {
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    VolunteerAppearance {
        if (pickerOpen)
            LocationPickerDialog(
                initialPoint = state.area ?: myLocation ?: SearchArea(-12.0464, -77.0428),
                onDismiss = { pickerOpen = false },
                onConfirm = {
                    pickerOpen = false
                    onChooseArea(it)
                },
                placeSearchRepository = placeSearchRepository,
                markers = if (state.assigned) emptyList() else state.items.map { it.toMapMarker() },
                onLocationRequest = onLocationRequest,
            )
        if (filtersOpen)
            VolunteerFilters(
                radius,
                category,
                initialCenter = state.area ?: myLocation,
                myLocation = myLocation,
                onLocationRequest = onLocationRequest,
                onDismiss = { filtersOpen = false },
                onApply = { km, filter, center ->
                    filtersOpen = false
                    onApplyFilters(km, filter.trim(), center)
                },
            )
        VolunteerHomeContent(
            state,
            radius,
            category,
            myLocation,
            modifier,
            downloadAudio = downloadAudio,
            locationStatus = locationStatus,
            onChooseZone = { pickerOpen = true },
            onFilters = { filtersOpen = true },
            onLocation = onLocation,
            onOpen = onOpen,
            onAccept = onAccept,
            onRelease = onRelease,
            onDismiss = onDismiss,
            onBack = onBack,
            onRefresh = onRefresh,
            onExplore = onExplore,
            onTasks = onTasks,
            onProfile = onProfile,
            onAlerts = onAlerts,
            hasPendingAlerts = emergencyAlertsPending,
            alertMarkers = alertMarkers,
            onAlertMarker = onAlertMarker,
            displayName = displayName,
            tabRequest = tabRequest,
            tasksRequested = tasksRequested,
        )
    }
}
