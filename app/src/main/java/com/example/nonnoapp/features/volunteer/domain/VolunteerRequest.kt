package com.example.nonnoapp.features.volunteer.domain

import java.time.Instant

data class SearchArea(
    val latitude: Double,
    val longitude: Double,
    val radiusKm: Double = 10.0,
    val category: String = "",
)

data class VolunteerRequest(
    val id: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val status: String = "PENDIENTE",
    val description: String? = null,
    val distanceKm: Double? = null,
    val audioId: String? = null,
    val createdAt: Instant? = null,
)
