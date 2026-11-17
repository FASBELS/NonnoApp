package com.example.nonnoapp.features.volunteer.presentation

import com.example.nonnoapp.core.maps.MapCamera
import com.example.nonnoapp.core.maps.MapMarker
import com.example.nonnoapp.core.maps.MapPoint
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.domain.VolunteerRequest

internal fun SearchArea.toMapPoint() = MapPoint(latitude, longitude)

internal fun MapPoint.toSearchArea() = SearchArea(latitude, longitude)

internal fun VolunteerRequest.toMapMarker() =
    MapMarker(id, category.replaceFirstChar { it.uppercase() }, MapPoint(latitude, longitude))

internal fun SearchArea.toMapCamera() =
    MapCamera(
        toMapPoint(),
        when {
            radiusKm <= 3 -> 14.0
            radiusKm <= 15 -> 12.0
            else -> 10.0
        },
    )
