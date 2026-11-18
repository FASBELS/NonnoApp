package com.example.nonnoapp.core.maps

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal suspend fun reverseAddress(context: Context, point: MapPoint): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context.applicationContext, Locale.forLanguageTag("es-PE"))
    return try {
        val address =
            withTimeoutOrNull(5_000) {
                if (Build.VERSION.SDK_INT >= 33) {
                    suspendCancellableCoroutine<Address?> { callback ->
                        geocoder.getFromLocation(
                            point.latitude,
                            point.longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    callback.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    callback.resume(null)
                                }
                            },
                        )
                    }
                } else {
                    @Suppress("DEPRECATION")
                    withContext(Dispatchers.IO) {
                        geocoder.getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
                    }
                }
            } ?: return null
        val street =
            listOfNotNull(
                    address.thoroughfare?.takeIf { it.isNotBlank() },
                    address.subThoroughfare?.takeIf { it.isNotBlank() },
                )
                .joinToString(" ")
        val district = address.subLocality ?: address.locality
        when {
            street.isNotBlank() ->
                listOfNotNull(street, district?.takeIf { it.isNotBlank() && it != street })
                    .joinToString(", ")
            else -> address.getAddressLine(0)?.takeIf { it.isNotBlank() }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
