package com.example.nonnoapp.volunteer

import com.example.nonnoapp.feature.adultomayor.data.remote.RetrofitSolicitudesRemotas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.*

data class SearchArea(val latitude: Double, val longitude: Double, val radiusKm: Double = 10.0, val category: String = "")
data class VolunteerRequest(val id: String, val category: String, val latitude: Double, val longitude: Double,
    val status: String = "PENDIENTE", val description: String? = null, val distanceKm: Double? = null,
    val audioId: String? = null)
class VolunteerApiException(val statusCode: Int, message: String) : Exception(message)

interface VolunteerRepository {
    val demonstration: Boolean
    suspend fun nearby(area: SearchArea): List<VolunteerRequest>
    suspend fun refreshNearby(area: SearchArea): List<VolunteerRequest> = nearby(area)
    suspend fun assigned(): List<VolunteerRequest>
    suspend fun preview(request: VolunteerRequest): VolunteerRequest = request
    suspend fun detail(id: String): VolunteerRequest
    suspend fun accept(id: String): VolunteerRequest
    suspend fun dismiss(id: String)
}

/** Supply a live session token; never store it in source code or build configuration. */
class HttpVolunteerRepository(baseUrl: String, client: OkHttpClient, private val token: () -> String?) : VolunteerRepository {
    val placeSearch: PlaceSearchRepository = GatewayPlaceSearchRepository(
        baseUrl,
        token,
        allowLocalDevelopment = com.example.nonnoapp.BuildConfig.DEBUG
    )
    override val demonstration = false
    private val base = baseUrl.trimEnd('/').also {
        com.example.nonnoapp.core.network.ApiEnvironment.validate(it)
    }
    private val privateAudio by lazy { RetrofitSolicitudesRemotas.crear("$base/", client) }

    internal suspend fun hasLocationConsent(): Boolean =
        request("GET", "/v1/me/location-consent").getBoolean("accepted")

    internal suspend fun downloadAudio(id: String, destination: File) {
        privateAudio.descargarAudioPrivado(sessionToken(), safeId(id), destination)
    }

    override suspend fun nearby(area: SearchArea): List<VolunteerRequest> {
        request("PUT","/v1/volunteer/location",JSONObject().put("latitude",area.latitude).put("longitude",area.longitude).put("radiusKm",area.radiusKm))
        return refreshNearby(area)
    }

    override suspend fun refreshNearby(area: SearchArea): List<VolunteerRequest> {
        val category = URLEncoder.encode(area.category.trim(), "UTF-8")
        return pages("/v1/volunteer/nearby?latitude=${area.latitude}&longitude=${area.longitude}&radiusKm=${area.radiusKm}" +
            if (category.isEmpty()) "" else "&category=$category", approximate = true)
    }
    override suspend fun assigned() = pages("/v1/requests?", approximate = false)
    override suspend fun preview(request: VolunteerRequest): VolunteerRequest {
        val content = request("GET", "/v1/volunteer/nearby/${safeId(request.id)}")
        return request.copy(
            description = content.getString("description"),
            audioId = if (content.isNull("audioId")) null else content.getString("audioId")
        )
    }
    override suspend fun detail(id: String) = request("GET", "/v1/requests/${safeId(id)}").fullRequest()
    override suspend fun accept(id: String) = request("PUT", "/v1/requests/${safeId(id)}/accept").fullRequest()
    override suspend fun dismiss(id: String) { request("PUT", "/v1/volunteer/dismissals/${safeId(id)}") }

    private suspend fun pages(path: String, approximate: Boolean): List<VolunteerRequest> {
        val separator = if (path.endsWith('?')) "" else "&"
        val result = mutableListOf<VolunteerRequest>()
        // The server caps offsets at 10000; refresh starts a fresh query.
        for (offset in 0..10000 step 50) {
            val items = request("GET", "$path${separator}limit=50&offset=$offset").getJSONArray("items")
            for (index in 0 until items.length()) {
                val item = items.getJSONObject(index)
                result += if (approximate) {
                    val location = item.getJSONObject("approximateLocation")
                    VolunteerRequest(item.getString("id"), item.getString("category"),
                        location.getDouble("latitude"), location.getDouble("longitude"),
                        distanceKm = item.getDouble("approximateDistanceKm"))
                } else item.fullRequest()
            }
            if (items.length() < 50) break
        }
        return result.distinctBy { it.id }
    }

    private suspend fun request(method: String, path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
        val jwt = sessionToken()
        val connection = URI(base + path).toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("Authorization", "Bearer $jwt")
            connection.setRequestProperty("Accept", "application/json")
            body?.let {
                connection.doOutput=true
                connection.setRequestProperty("Content-Type","application/json; charset=utf-8")
                connection.outputStream.use {output->output.write(it.toString().toByteArray(Charsets.UTF_8))}
            }
            val status = connection.responseCode
            if (status !in 200..299) throw VolunteerApiException(status, when (status) {
                401 -> "Tu sesión venció. Vuelve a iniciar sesión."
                403 -> "No tienes permiso. Para buscar, también debes autorizar compartir tu ubicación."
                404 -> "La solicitud ya no está disponible."
                409 -> "La solicitud cambió o ya fue aceptada. Actualiza la lista."
                else -> "No se pudo completar la operación. Inténtalo nuevamente."
            })
            if (status == 204) JSONObject() else connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally { connection.disconnect() }
    }
    private fun sessionToken() = token()?.takeIf { it.isNotBlank() }
        ?: throw VolunteerApiException(401, "Inicia sesión para continuar.")

    private fun safeId(id: String) = java.util.UUID.fromString(id).toString()
    private fun JSONObject.fullRequest(): VolunteerRequest {
        val location = getJSONObject("location")
        return VolunteerRequest(getString("id"), getString("category"), location.getDouble("latitude"),
            location.getDouble("longitude"), getString("status"), getString("description"),
            audioId = if (isNull("audioId")) null else optString("audioId").takeIf { it.isNotBlank() })
    }
}

/** In-memory data for the entry point until identity and navigation are integrated. */
class DemoVolunteerRepository : VolunteerRepository {
    override val demonstration = true
    private val requests = linkedMapOf(
        "demo-compras" to VolunteerRequest("demo-compras", "compras", -12.05, -77.04, description = "Ayuda para comprar alimentos."),
        "demo-compania" to VolunteerRequest("demo-compania", "compañía", -12.04, -77.03, description = "Conversar y acompañar durante la tarde.")
    )
    private val dismissed = mutableSetOf<String>()
    /** Explicit demo action: relocate only unassigned fictional requests near the chosen area. */
    fun movePendingDemoTo(area: SearchArea) {
        requests.entries.forEachIndexed { index, entry ->
            if (entry.value.status == "PENDIENTE") {
                val latitude = (area.latitude + 0.005 * (index + 1)).coerceIn(-89.99, 89.99)
                val longitude = ((area.longitude + 0.005 * (index + 1) + 540.0) % 360.0) - 180.0
                entry.setValue(entry.value.copy(latitude = round(latitude * 100) / 100,
                    longitude = round(longitude * 100) / 100))
            }
        }
    }
    override suspend fun nearby(area: SearchArea) = requests.values.filter {
        it.status == "PENDIENTE" && it.id !in dismissed &&
            (area.category.isBlank() || it.category == area.category.trim())
    }.map {
        val a = sin(Math.toRadians(it.latitude - area.latitude) / 2).pow(2) +
            cos(Math.toRadians(area.latitude)) * cos(Math.toRadians(it.latitude)) *
            sin(Math.toRadians(it.longitude - area.longitude) / 2).pow(2)
        it.copy(description = null, distanceKm = 6371.0088 * 2 * asin(sqrt(a.coerceIn(0.0, 1.0))))
    }.filter { requireNotNull(it.distanceKm) <= area.radiusKm }.sortedBy { it.distanceKm }
    override suspend fun assigned() = requests.values.filter { it.status != "PENDIENTE" }
    override suspend fun preview(request: VolunteerRequest) =
        request.copy(description = requests[request.id]?.description)
    override suspend fun detail(id: String) = requests.getValue(id).also {
        if (it.status == "PENDIENTE") throw VolunteerApiException(404, "Acepta la solicitud para ver el detalle.")
    }
    override suspend fun accept(id: String): VolunteerRequest {
        val current = requests.getValue(id)
        if (current.status != "PENDIENTE") throw VolunteerApiException(409, "La solicitud ya fue aceptada.")
        return current.copy(status = "ACEPTADA").also { requests[id] = it }
    }
    override suspend fun dismiss(id: String) { dismissed.add(id) }
}

internal fun Double.display() = String.format(Locale.getDefault(), "%.2f", this)
