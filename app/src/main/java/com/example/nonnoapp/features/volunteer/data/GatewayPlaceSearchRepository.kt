package com.example.nonnoapp.features.volunteer.data

import com.example.nonnoapp.core.network.HttpStatusException
import com.example.nonnoapp.core.network.RestClient
import com.example.nonnoapp.features.volunteer.domain.AddressResult
import com.example.nonnoapp.features.volunteer.domain.PlaceSearchRepository
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import okhttp3.OkHttpClient
import org.json.JSONObject

class GatewayPlaceSearchRepository(
    baseUrl: String,
    client: OkHttpClient,
    token: () -> String?,
) : PlaceSearchRepository {
    private val transport = RestClient(baseUrl, client, token = token)

    override suspend fun search(query: String): List<AddressResult> {
        val normalized = query.trim().replace(Regex("\\s+"), " ")
        require(normalized.length in 3..200) { "Escribe al menos tres caracteres para buscar." }
        val response =
            try {
                transport.request(
                    "POST",
                    "/v1/places/search",
                    JSONObject().put("query", normalized).toString(),
                )
            } catch (error: HttpStatusException) {
                throw IllegalStateException(
                    "La búsqueda no está disponible. Puedes elegir el punto en el mapa.",
                    error,
                )
            }
        val items = JSONObject(response).getJSONArray("items")
        return buildList {
            for (index in 0 until minOf(items.length(), 5)) {
                val item = items.getJSONObject(index)
                val latitude = item.getDouble("latitude")
                val longitude = item.getDouble("longitude")
                val name = item.getString("name")
                if (
                    name.isNotBlank() &&
                        latitude.isFinite() &&
                        latitude in -90.0..90.0 &&
                        longitude.isFinite() &&
                        longitude in -180.0..180.0
                ) {
                    add(AddressResult(name, SearchArea(latitude, longitude)))
                }
            }
        }
    }
}
