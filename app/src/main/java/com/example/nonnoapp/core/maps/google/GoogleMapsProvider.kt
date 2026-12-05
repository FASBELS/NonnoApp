package com.example.nonnoapp.core.maps.google

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Bundle
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.nonnoapp.core.maps.MapContent
import com.example.nonnoapp.core.maps.MapEvents
import com.example.nonnoapp.core.maps.MapMode
import com.example.nonnoapp.core.maps.MapPoint
import com.example.nonnoapp.core.maps.MapProvider
import com.example.nonnoapp.core.maps.currentLocationDot
import com.example.nonnoapp.core.maps.requestMarkerBadge
import com.example.nonnoapp.core.maps.emergencyMarkerBadge
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapColorScheme
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLngBounds

object GoogleMapsProvider : MapProvider {
    @Composable
    override fun Content(content: MapContent, events: MapEvents, modifier: Modifier) {
        val context = LocalContext.current
        val density = LocalDensity.current.density
        val availability =
            remember(context) {
                GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
            }
        if (availability != ConnectionResult.SUCCESS) {
            Box(modifier, contentAlignment = Alignment.Center) {
                Text(
                    "Google Maps necesita los Servicios de Google Play.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return
        }

        val owner = LocalLifecycleOwner.current
        val currentEvents by rememberUpdatedState(events)
        val picking by rememberUpdatedState(content.mode == MapMode.SELECT_LOCATION)
        var map by remember { mutableStateOf<GoogleMap?>(null) }
        var mapSize by remember { mutableStateOf(IntSize.Zero) }
        val view =
            remember(context) {
                object : MapView(context) {
                        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN ->
                                    parent?.requestDisallowInterceptTouchEvent(true)
                                MotionEvent.ACTION_UP,
                                MotionEvent.ACTION_CANCEL ->
                                    parent?.requestDisallowInterceptTouchEvent(false)
                            }
                            return super.dispatchTouchEvent(event)
                        }
                    }
                    .apply { contentDescription = "Mapa de solicitudes" }
            }

        DisposableEffect(view, owner) {
            var active = true
            view.onCreate(Bundle())
            view.getMapAsync { loaded ->
                if (!active) return@getMapAsync
                loaded.setMapColorScheme(MapColorScheme.LIGHT)
                loaded.uiSettings.isMapToolbarEnabled = false
                loaded.setOnMarkerClickListener { marker ->
                    (marker.tag as? String)?.let(currentEvents.onMarkerClick)
                    true
                }
                loaded.setOnCameraMoveStartedListener {
                    if (picking) currentEvents.onMovingChanged(true)
                }
                loaded.setOnMapClickListener { point ->
                    if (picking) currentEvents.onMapClick(point.toMapPoint())
                }
                loaded.setOnCameraIdleListener {
                    if (picking) {
                        currentEvents.onPointChanged(loaded.cameraPosition.target.toMapPoint())
                        currentEvents.onMovingChanged(false)
                    }
                }
                map = loaded
            }
            var started = false
            var resumed = false
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        view.onStart()
                        started = true
                    }
                    Lifecycle.Event.ON_RESUME -> {
                        view.onResume()
                        resumed = true
                    }
                    Lifecycle.Event.ON_PAUSE -> {
                        view.onPause()
                        resumed = false
                    }
                    Lifecycle.Event.ON_STOP -> {
                        view.onStop()
                        started = false
                    }
                    else -> Unit
                }
            }
            val memory =
                object : ComponentCallbacks2 {
                    override fun onConfigurationChanged(newConfig: Configuration) = Unit

                    override fun onLowMemory() = view.onLowMemory()

                    override fun onTrimMemory(level: Int) {
                        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) view.onLowMemory()
                    }
                }
            owner.lifecycle.addObserver(observer)
            context.applicationContext.registerComponentCallbacks(memory)
            onDispose {
                active = false
                owner.lifecycle.removeObserver(observer)
                context.applicationContext.unregisterComponentCallbacks(memory)
                if (resumed) view.onPause()
                if (started) view.onStop()
                view.onDestroy()
                map = null
            }
        }

        LaunchedEffect(map, content.camera, content.searchRadius, mapSize) {
            val loaded = map ?: return@LaunchedEffect
            if (mapSize.width == 0 || mapSize.height == 0) return@LaunchedEffect
            val radius = content.searchRadius
            loaded.moveCamera(
                if (radius != null) CameraUpdateFactory.newLatLngBounds(
                    LatLngBounds.builder().apply {
                        radius.boundary().forEach { include(it.toLatLng()) }
                    }.build(),
                    mapSize.width,
                    mapSize.height,
                    (24 * density).toInt().coerceAtMost(minOf(mapSize.width, mapSize.height) / 4),
                ) else CameraUpdateFactory.newLatLngZoom(
                    content.camera.target.toLatLng(),
                    content.camera.zoom.toFloat(),
                ),
            )
            if (picking) {
                currentEvents.onPointChanged(loaded.cameraPosition.target.toMapPoint())
                currentEvents.onMovingChanged(false)
            }
        }
        LaunchedEffect(
            map,
            content.markers,
            content.currentLocation,
            content.searchCenter,
            content.searchRadius,
            density,
        ) {
            val loaded = map ?: return@LaunchedEffect
            loaded.clear()
            content.searchRadius?.let { radius ->
                loaded.addCircle(
                    CircleOptions()
                        .center(radius.center.toLatLng())
                        .radius(radius.radiusKm * 1000)
                        .strokeColor(android.graphics.Color.rgb(25, 111, 200))
                        .fillColor(android.graphics.Color.argb(35, 25, 111, 200))
                        .strokeWidth(2 * density),
                )
            }
            val badges = content.markers.distinctBy { it.title to it.urgent }
                .associate { marker ->
                    (marker.title to marker.urgent) to BitmapDescriptorFactory.fromBitmap(
                        if (marker.urgent) emergencyMarkerBadge(density) else requestMarkerBadge(context, marker.title, density),
                    )
                }
            for (marker in content.markers) {
                loaded
                    .addMarker(
                        MarkerOptions()
                            .position(marker.point.toLatLng())

                            .icon(badges.getValue(marker.title to marker.urgent))
                            .anchor(0.5f, 1f),
                    )
                    ?.tag = marker.id
            }
            content.currentLocation?.let {
                loaded.addMarker(
                    MarkerOptions()
                        .position(it.toLatLng())
                        .title("Tu ubicación")
                        .icon(BitmapDescriptorFactory.fromBitmap(currentLocationDot(density)))
                        .anchor(0.5f, 0.5f),
                )
            }
            content.searchCenter?.let {
                loaded.addMarker(
                    MarkerOptions()
                        .position(it.toLatLng())
                        .icon(
                            BitmapDescriptorFactory.defaultMarker(
                                BitmapDescriptorFactory.HUE_AZURE,
                            ),
                        ),
                )
            }
        }
        AndroidView(factory = { view }, modifier = modifier.onSizeChanged { mapSize = it })
    }
}

private fun MapPoint.toLatLng() = LatLng(latitude, longitude)

private fun LatLng.toMapPoint() = MapPoint(latitude, longitude)
