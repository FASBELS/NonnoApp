package com.example.nonnoapp.features.volunteer.domain

data class AddressResult(val name: String, val point: SearchArea)

interface PlaceSearchRepository {
    suspend fun search(query: String): List<AddressResult>
}
