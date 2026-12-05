package com.example.nonnoapp.core.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

data class MapPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
    }
}

data class MapMarker(val id: String, val title: String, val point: MapPoint, val urgent: Boolean = false)

data class MapCamera(val target: MapPoint, val zoom: Double, val recenterKey: Int = 0) {
    init {
        require(zoom.isFinite() && zoom in 0.0..22.0)
    }
}

enum class MapMode {
    BROWSE,
    SELECT_LOCATION,
}

data class MapContent(
    val camera: MapCamera,
    val markers: List<MapMarker> = emptyList(),
    val currentLocation: MapPoint? = null,
    val mode: MapMode = MapMode.BROWSE,
    val searchCenter: MapPoint? = null,
    val searchRadius: MapSearchRadius? = null,
)

data class MapEvents(
    val onMarkerClick: (String) -> Unit = {},
    val onPointChanged: (MapPoint) -> Unit = {},
    val onMovingChanged: (Boolean) -> Unit = {},
    val onError: (String?) -> Unit = {},
    val onMapClick: (MapPoint) -> Unit = {},
)

interface MapProvider {
    @Composable fun Content(content: MapContent, events: MapEvents, modifier: Modifier)
}

val LocalMapProvider =
    staticCompositionLocalOf<MapProvider> {
        error("Provide a MapProvider at the application or preview entry point")
    }
