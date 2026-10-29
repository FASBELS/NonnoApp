package com.example.nonnoapp.volunteer

import android.content.Context
import android.content.pm.ApplicationInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI

data class AddressResult(val name: String, val point: SearchArea)
interface PlaceSearchRepository { suspend fun search(query: String): List<AddressResult> }

/** Always talks to NONNO's single gateway, never directly to public Nominatim. */
class GatewayPlaceSearchRepository(
    baseUrl: String,
    private val token: () -> String? = { null },
    allowLocalDevelopment: Boolean = false
) : PlaceSearchRepository {
    private val endpoint = URI(baseUrl.trimEnd('/') + "/v1/places/search").also {
        require(it.userInfo == null && it.query == null && it.fragment == null && !it.host.isNullOrBlank())
        require(it.scheme == "https" || (allowLocalDevelopment && it.scheme == "http" && it.host == "127.0.0.1"))
    }
    override suspend fun search(query: String): List<AddressResult> = withContext(Dispatchers.IO) {
        val normalized = query.trim().replace(Regex("\\s+"), " ")
        require(normalized.length in 3..200) { "Escribe al menos tres caracteres para buscar." }
        val connection = endpoint.toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8000
            connection.readTimeout = 15000
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            token()?.takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            connection.doOutput = true
            connection.outputStream.use { it.write(JSONObject().put("query", normalized).toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) throw IllegalStateException("La búsqueda no está disponible. Puedes elegir el punto en el mapa.")
            connection.inputStream.bufferedReader().use { reader ->
                val items = JSONObject(reader.readText()).getJSONArray("items")
                buildList {
                    for (index in 0 until minOf(items.length(), 5)) {
                        val item = items.getJSONObject(index)
                        val lat = item.getDouble("latitude")
                        val lon = item.getDouble("longitude")
                        val name = item.getString("name")
                        if (name.isNotBlank() && lat.isFinite() && lat in -90.0..90.0 && lon.isFinite() && lon in -180.0..180.0)
                            add(AddressResult(name, SearchArea(lat, lon)))
                    }
                }
            }
        } finally { connection.disconnect() }
    }
}

internal fun defaultPlaceSearchRepository(context: Context): PlaceSearchRepository =
    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        GatewayPlaceSearchRepository("http://127.0.0.1:8090", allowLocalDevelopment = true)
    else object : PlaceSearchRepository {
        override suspend fun search(query: String): List<AddressResult> = error("La búsqueda no está disponible. Puedes elegir el punto en el mapa.")
    }
