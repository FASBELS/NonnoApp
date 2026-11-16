package com.example.nonnoapp.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Coordinates and camera state contain no types from a map SDK or a feature. */
data class MapPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
    }
}

data class MapMarker(val id: String, val title: String, val point: MapPoint)
data class MapCamera(val target: MapPoint, val zoom: Double, val recenterKey: Int = 0) {
    init { require(zoom.isFinite() && zoom in 0.0..22.0) }
}
enum class MapMode { BROWSE, SELECT_LOCATION }
data class MapContent(
    val camera: MapCamera,
    val markers: List<MapMarker> = emptyList(),
    val currentLocation: MapPoint? = null,
    val mode: MapMode = MapMode.BROWSE,
    val searchCenter: MapPoint? = null
)
data class MapEvents(
    val onMarkerClick: (String) -> Unit = {},
    val onPointChanged: (MapPoint) -> Unit = {},
    val onMovingChanged: (Boolean) -> Unit = {},
    val onError: (String?) -> Unit = {},
    val onMapClick: (MapPoint) -> Unit = {}
)

/** Implementations own native lifecycle, SDK conversions, markers and required attribution. */
interface MapProvider {
    @Composable
    fun Content(content: MapContent, events: MapEvents, modifier: Modifier)
}

// The composition root selects the implementation; screens never instantiate an SDK.
val LocalMapProvider = staticCompositionLocalOf<MapProvider> {
    error("Provide a MapProvider at the application or preview entry point")
}
