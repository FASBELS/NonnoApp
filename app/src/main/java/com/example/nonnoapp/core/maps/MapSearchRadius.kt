package com.example.nonnoapp.core.maps

import kotlin.math.*

/** A distance on the earth, independent of the map's zoom or screen size. */
data class MapSearchRadius(val center: MapPoint, val radiusKm: Double) {
    init {
        require(radiusKm.isFinite() && radiusKm in 1.0..100.0)
    }

    fun boundary(): List<MapPoint> {
        val latitude = Math.toRadians(center.latitude)
        val longitude = Math.toRadians(center.longitude)
        val distance = radiusKm / 6371.0088
        return (0..72).map { step ->
            val bearing = 2 * PI * step / 72
            val lat = asin(sin(latitude) * cos(distance) + cos(latitude) * sin(distance) * cos(bearing))
            val lon = longitude + atan2(
                sin(bearing) * sin(distance) * cos(latitude),
                cos(distance) - sin(latitude) * sin(lat),
            )
            MapPoint(Math.toDegrees(lat), (Math.toDegrees(lon) + 540) % 360 - 180)
        }
    }
}
