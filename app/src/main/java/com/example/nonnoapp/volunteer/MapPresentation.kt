package com.example.nonnoapp.volunteer

import com.example.nonnoapp.maps.MapCamera
import com.example.nonnoapp.maps.MapMarker
import com.example.nonnoapp.maps.MapPoint

internal fun SearchArea.toMapPoint() = MapPoint(latitude, longitude)
internal fun MapPoint.toSearchArea() = SearchArea(latitude, longitude)
internal fun VolunteerRequest.toMapMarker() =
    MapMarker(id, category.replaceFirstChar { it.uppercase() }, MapPoint(latitude, longitude))
internal fun SearchArea.toMapCamera() = MapCamera(toMapPoint(),
    when { radiusKm <= 3 -> 14.0; radiusKm <= 15 -> 12.0; else -> 10.0 })
