package com.example.nonnoapp.features.volunteer.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal fun hasVolunteerLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

internal suspend fun currentVolunteerLocation(context: Context): Location? {
    val fine =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    val coarse =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers =
        listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).filter {
            (fine || it != LocationManager.GPS_PROVIDER) && manager.isProviderEnabled(it)
        }
    if (providers.isEmpty()) return null
    return withTimeoutOrNull(20_000) {
        suspendCancellableCoroutine { continuation ->
            val listener =
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        manager.removeUpdates(this)
                        if (continuation.isActive) continuation.resume(location)
                    }

                    @Deprecated("Legacy callback")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) =
                        Unit

                    override fun onProviderEnabled(provider: String) = Unit

                    override fun onProviderDisabled(provider: String) = Unit
                }
            continuation.invokeOnCancellation { manager.removeUpdates(listener) }
            try {
                providers.forEach {
                    manager.requestLocationUpdates(it, 1000L, 0f, listener, Looper.getMainLooper())
                }
            } catch (_: SecurityException) {
                manager.removeUpdates(listener)
                if (continuation.isActive) continuation.resume(null)
            } catch (_: IllegalArgumentException) {
                manager.removeUpdates(listener)
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }
}
