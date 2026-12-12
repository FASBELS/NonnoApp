package com.example.nonnoapp.features.elder.integration

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class UbicacionApoyo(private val context: Context) {
    /** Reutiliza solo posiciones recientes y precisas; no guarda un historial de ubicación. */
    @Suppress("MissingPermission")
    suspend fun obtenerParaSolicitud(): Pair<Double, Double>? {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null

        return withTimeoutOrNull(20_000) {
            val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
            // La consulta de caché nunca debe consumir el tiempo reservado para una posición nueva.
            val cached = withTimeoutOrNull(1_000) { client.lastLocation.esperarUbicacion() }
            val location = cached?.takeIf {
                ubicacionValidaParaSolicitud(it, SystemClock.elapsedRealtimeNanos(), fine)
            } ?: run {
                val cancellation = CancellationTokenSource()
                val request = CurrentLocationRequest.Builder()
                    .setPriority(if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                    // Una posición histórica ya fue revisada: pedir una nueva si no era adecuada.
                    .setMaxUpdateAgeMillis(0)
                    .setDurationMillis(19_000)
                    .build()
                client.getCurrentLocation(request, cancellation.token)
                    .esperarUbicacion { cancellation.cancel() }
                    ?.takeIf {
                        ubicacionValidaParaSolicitud(it, SystemClock.elapsedRealtimeNanos(), fine)
                    }
            }
            location?.let { it.latitude to it.longitude }
        }
    }

    /**
     * Para emergencias: nunca retrasa el aviso más de ~4 s. Usa la última posición conocida
     * (hasta 10 min) y, si no hay, intenta una nueva brevemente. Sin ubicación, el aviso sale igual.
     */
    @Suppress("MissingPermission")
    suspend fun obtenerParaEmergencia(): Pair<Double, Double>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED) return null
        // La ubicación nunca debe retrasar la alerta más de 1,5 s.
        return withTimeoutOrNull(1_500) {
            val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
            val cached = withTimeoutOrNull(500) { client.lastLocation.esperarUbicacion() }
                ?.takeIf { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos in 0L..600_000_000_000L }
            val location = cached ?: run {
                val cancellation = CancellationTokenSource()
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellation.token)
                    .esperarUbicacion { cancellation.cancel() }
            }
            location?.let { it.latitude to it.longitude }
        }
    }

    @Suppress("MissingPermission")
    suspend fun obtener(): Pair<Double, Double>? {
        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        )
            return null
        return withTimeoutOrNull(20_000) {
            suspendCancellableCoroutine { continuation ->
                val cancellation = CancellationTokenSource()
                continuation.invokeOnCancellation { cancellation.cancel() }
                LocationServices.getFusedLocationProviderClient(context.applicationContext)
                    .getCurrentLocation(
                        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        cancellation.token,
                    )
                    .addOnSuccessListener { l ->
                        if (continuation.isActive)
                            continuation.resume(l?.let { it.latitude to it.longitude })
                    }
                    .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
            }
        }
    }
}

private suspend fun Task<Location>.esperarUbicacion(onCancel: () -> Unit = {}): Location? =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { onCancel() }
        addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
        addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
        addOnCanceledListener { continuation.cancel() }
    }

internal fun ubicacionValidaParaSolicitud(
    location: Location,
    nowNanos: Long,
    finePermission: Boolean,
): Boolean {
    val ageNanos = nowNanos - location.elapsedRealtimeNanos
    val maxAccuracyMeters = if (finePermission) 200f else 1_000f
    return location.elapsedRealtimeNanos > 0 && ageNanos in 0L..30_000_000_000L &&
        location.hasAccuracy() && location.accuracy.isFinite() &&
        location.accuracy > 0f && location.accuracy <= maxAccuracyMeters &&
        location.latitude.isFinite() && location.latitude in -90.0..90.0 &&
        location.longitude.isFinite() && location.longitude in -180.0..180.0
}
