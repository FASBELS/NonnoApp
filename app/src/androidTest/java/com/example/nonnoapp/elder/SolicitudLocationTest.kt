package com.example.nonnoapp.elder

import android.location.Location
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.nonnoapp.features.elder.integration.ubicacionValidaParaSolicitud
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SolicitudLocationTest {
    private val now = 100_000_000_000L

    private fun location(ageSeconds: Long = 0, accuracyMeters: Float = 30f) = Location("test").apply {
        latitude = -12.04
        longitude = -77.03
        elapsedRealtimeNanos = now - ageSeconds * 1_000_000_000L
        accuracy = accuracyMeters
    }

    @Test fun acceptsRecentAccurateLocationIncludingAgeLimit() {
        assertTrue(valid(location()))
        assertTrue(valid(location(ageSeconds = 30)))
    }

    @Test fun rejectsOldFutureAndMissingTimestamps() {
        assertFalse(valid(location(ageSeconds = 31)))
        assertFalse(valid(location(ageSeconds = -1)))
        assertFalse(valid(location().apply { elapsedRealtimeNanos = 0 }))
    }

    @Test fun rejectsMissingInvalidAndInsufficientAccuracy() {
        assertFalse(valid(location().apply { removeAccuracy() }))
        listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY, 201f).forEach {
            assertFalse(valid(location(accuracyMeters = it)))
        }
        assertTrue(valid(location(accuracyMeters = 200f)))
    }

    @Test fun respectsApproximatePermissionWithoutAcceptingUnboundedError() {
        assertTrue(ubicacionValidaParaSolicitud(location(accuracyMeters = 1_000f), now, false))
        assertFalse(ubicacionValidaParaSolicitud(location(accuracyMeters = 1_001f), now, false))
        assertFalse(valid(location(accuracyMeters = 1_000f)))
    }

    @Test fun rejectsInvalidCoordinates() {
        assertFalse(valid(location().apply { latitude = Double.NaN }))
        assertFalse(valid(location().apply { latitude = 91.0 }))
        assertFalse(valid(location().apply { longitude = Double.POSITIVE_INFINITY }))
        assertFalse(valid(location().apply { longitude = -181.0 }))
    }

    private fun valid(location: Location) = ubicacionValidaParaSolicitud(location, now, true)
}
