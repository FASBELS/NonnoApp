package com.example.nonnoapp.features.volunteer.domain

interface VolunteerRepository {
    suspend fun nearby(area: SearchArea): List<VolunteerRequest>

    suspend fun refreshNearby(area: SearchArea): List<VolunteerRequest> = nearby(area)

    suspend fun assigned(): List<VolunteerRequest>

    suspend fun preview(request: VolunteerRequest): VolunteerRequest = request

    suspend fun detail(id: String): VolunteerRequest

    suspend fun release(id: String)

    suspend fun accept(id: String): VolunteerRequest

    suspend fun dismiss(id: String)
}
