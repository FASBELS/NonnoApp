package com.example.nonnoapp.core.maps.maplibre

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.example.nonnoapp.core.maps.MapContent
import com.example.nonnoapp.core.maps.MapEvents
import com.example.nonnoapp.core.maps.MapMode
import com.example.nonnoapp.core.maps.MapPoint
import com.example.nonnoapp.core.maps.MapProvider
import com.example.nonnoapp.core.maps.requestMarkerBadge
import com.example.nonnoapp.core.maps.emergencyMarkerBadge
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolygonOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil

private object NonnoMapResources {
    @Volatile private var configured = false

    @Synchronized
    fun initialize(context: Context) {
        if (configured) return
        MapLibre.getInstance(context.applicationContext)
        HttpRequestUtil.setOkHttpClient(
            OkHttpClient.Builder()
                .cache(Cache(File(context.cacheDir, "osm-tiles"), 32L * 1024 * 1024))
                .addInterceptor { chain ->
                    chain.proceed(
                        chain
                            .request()
                            .newBuilder()
                            .header("User-Agent", "NonnoApp/1.0 (Android; academic prototype)")
                            .build(),
                    )
                }
                .build(),
        )
        HttpRequestUtil.setPrintRequestUrlOnFailure(false)
        configured = true
    }
}

private val openStreetMapStyle =
    """
    {"version":8,"sources":{"osm":{"type":"raster","tiles":["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
    "tileSize":256,"minzoom":0,"maxzoom":19,"attribution":"© OpenStreetMap contributors"}},
    "layers":[{"id":"osm","type":"raster","source":"osm"}]}
    """
        .trimIndent()

object MapLibreMapProvider : MapProvider {
    @Suppress("DEPRECATION")
    @Composable
    override fun Content(content: MapContent, events: MapEvents, modifier: Modifier) {
        val context = LocalContext.current
        val density = LocalDensity.current.density
        val uriHandler = LocalUriHandler.current
        val owner = checkNotNull(LocalView.current.findViewTreeLifecycleOwner())
        val click by rememberUpdatedState(events.onMarkerClick)
        val mapClick by rememberUpdatedState(events.onMapClick)
        val pointChanged by rememberUpdatedState(events.onPointChanged)
        val movingChanged by rememberUpdatedState(events.onMovingChanged)
        val picking by rememberUpdatedState(content.mode == MapMode.SELECT_LOCATION)
        val error by rememberUpdatedState(events.onError)
        var map by remember { mutableStateOf<MapLibreMap?>(null) }
        var mapSize by remember { mutableStateOf(IntSize.Zero) }
        val alive = remember { AtomicBoolean(true) }
        val view = remember {
            NonnoMapResources.initialize(context)
            MapView(context).apply {
                contentDescription = "Mapa de solicitudes. También puedes abrirlas desde la lista."
                onCreate(Bundle())
                addOnDidFailLoadingMapListener {
                    if (alive.get())
                        error("No se pudo cargar el mapa. Revisa internet o continúa en la lista.")
                }

                setOnTouchListener { v, event ->
                    v.parent?.requestDisallowInterceptTouchEvent(
                        event.actionMasked != MotionEvent.ACTION_UP &&
                            event.actionMasked != MotionEvent.ACTION_CANCEL,
                    )
                    if (event.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                    false
                }
                getMapAsync { loaded ->
                    if (!alive.get()) return@getMapAsync
                    loaded.uiSettings.isLogoEnabled = false
                    loaded.uiSettings.isAttributionEnabled = false
                    loaded.uiSettings.isCompassEnabled = true
                    loaded.setStyle(Style.Builder().fromJson(openStreetMapStyle)) {
                        if (alive.get()) {
                            map = loaded
                            error(null)
                        }
                    }
                    loaded.setOnMarkerClickListener { marker ->
                        marker.snippet?.let(click)
                        true
                    }
                    loaded.addOnMapClickListener { point ->
                        if (picking) mapClick(MapPoint(point.latitude, point.longitude))
                        picking
                    }
                    loaded.addOnCameraMoveStartedListener {
                        if (picking) movingChanged(true)
                    }
                    loaded.addOnCameraIdleListener {
                        if (picking) {
                            loaded.cameraPosition.target?.let { point ->
                                pointChanged(MapPoint(point.latitude, point.longitude))
                            }
                            movingChanged(false)
                        }
                    }
                }
            }
        }
        val locationIcon =
            remember(context, density) {
                val size = (24 * density).toInt().coerceAtLeast(24)
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.color = Color.WHITE
                canvas.drawCircle(size / 2f, size / 2f, size / 2.2f, paint)
                paint.color = Color.rgb(25, 118, 210)
                canvas.drawCircle(size / 2f, size / 2f, size / 3f, paint)
                IconFactory.getInstance(context).fromBitmap(bitmap)
            }
        DisposableEffect(view, owner) {
            var started = false
            var resumed = false
            fun synchronize() {
                val active = owner.lifecycle.currentState
                if (active.isAtLeast(Lifecycle.State.STARTED) && !started) {
                    view.onStart()
                    started = true
                }
                if (active.isAtLeast(Lifecycle.State.RESUMED) && !resumed) {
                    view.onResume()
                    resumed = true
                }
                if (!active.isAtLeast(Lifecycle.State.RESUMED) && resumed) {
                    view.onPause()
                    resumed = false
                }
                if (!active.isAtLeast(Lifecycle.State.STARTED) && started) {
                    view.onStop()
                    started = false
                }
            }
            val observer = LifecycleEventObserver { _, _ -> synchronize() }
            val memory =
                object : ComponentCallbacks2 {
                    override fun onConfigurationChanged(newConfig: Configuration) = Unit

                    override fun onLowMemory() {
                        view.onLowMemory()
                    }

                    override fun onTrimMemory(level: Int) {
                        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) view.onLowMemory()
                    }
                }
            context.applicationContext.registerComponentCallbacks(memory)
            owner.lifecycle.addObserver(observer)
            synchronize()
            onDispose {
                alive.set(false)
                owner.lifecycle.removeObserver(observer)
                context.applicationContext.unregisterComponentCallbacks(memory)
                if (resumed) view.onPause()
                if (started) view.onStop()
                map = null
                view.onDestroy()
            }
        }

        androidx.compose.runtime.LaunchedEffect(
            map,
            content.markers,
            content.currentLocation,
            content.searchCenter,
            content.searchRadius,
            density,
        ) {
            map?.let { loaded ->
                loaded.clear()
                content.searchRadius?.let { radius ->
                    loaded.addPolygon(
                        PolygonOptions()
                            .addAll(radius.boundary().map { LatLng(it.latitude, it.longitude) })
                            .fillColor(Color.argb(35, 25, 111, 200))
                            .strokeColor(Color.rgb(25, 111, 200)),
                    )
                }
                val badges = content.markers.distinctBy { it.title to it.urgent }
                    .associate { marker ->
                        (marker.title to marker.urgent) to IconFactory.getInstance(context)
                            .fromBitmap(if (marker.urgent) emergencyMarkerBadge(density) else requestMarkerBadge(context, marker.title, density))
                    }
                content.markers.forEach { marker ->
                    loaded.addMarker(
                        MarkerOptions()
                            .position(LatLng(marker.point.latitude, marker.point.longitude))

                            .snippet(marker.id)
                            .icon(badges.getValue(marker.title to marker.urgent)),
                    )
                }
                content.currentLocation?.let { location ->
                    loaded.addMarker(
                        MarkerOptions()
                            .position(LatLng(location.latitude, location.longitude))
                            .title("Tu ubicación")
                            .icon(locationIcon),
                    )
                }
                content.searchCenter?.let { center ->
                    loaded.addMarker(
                        MarkerOptions().position(LatLng(center.latitude, center.longitude)),
                    )
                }
            }
        }
        androidx.compose.runtime.LaunchedEffect(map, content.camera, content.searchRadius, mapSize) {
            if (mapSize.width == 0 || mapSize.height == 0) return@LaunchedEffect
            map?.let { loaded ->
                val radius = content.searchRadius
                loaded.moveCamera(
                    if (radius != null) CameraUpdateFactory.newLatLngBounds(
                        LatLngBounds.Builder().includes(
                            radius.boundary().map { LatLng(it.latitude, it.longitude) },
                        ).build(),
                        (24 * density).toInt().coerceAtMost(minOf(mapSize.width, mapSize.height) / 4),
                    ) else CameraUpdateFactory.newLatLngZoom(
                        LatLng(content.camera.target.latitude, content.camera.target.longitude),
                        content.camera.zoom,
                    ),
                )
                if (picking) {
                    loaded.cameraPosition.target?.let { point ->
                        pointChanged(MapPoint(point.latitude, point.longitude))
                    }
                    movingChanged(false)
                }
            }
        }
        Box(modifier) {
            AndroidView(factory = { view }, modifier = Modifier.matchParentSize().onSizeChanged { mapSize = it })
            Surface(
                modifier = Modifier.align(Alignment.BottomStart),
                color = MaterialTheme.colorScheme.surface,
            ) {
                TextButton(
                    onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") },
                ) {
                    Text("© OpenStreetMap contributors")
                }
            }
        }
    }
}
