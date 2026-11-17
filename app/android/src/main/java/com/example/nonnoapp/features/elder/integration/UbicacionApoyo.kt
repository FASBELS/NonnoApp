package com.example.nonnoapp.features.elder.integration

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class UbicacionApoyo(private val context: Context) {
    @Suppress("MissingPermission")
    suspend fun obtener(): Pair<Double, Double>? {
        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        )
            return null
        return withTimeoutOrNull(10_000) {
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
