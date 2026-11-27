package com.example.nonnoapp.features.volunteer.data

import com.example.nonnoapp.core.network.ApiEnvironment
import com.example.nonnoapp.core.network.HttpStatusException
import com.example.nonnoapp.core.network.RestClient
import com.example.nonnoapp.features.elder.data.remote.RetrofitSolicitudesRemotas
import com.example.nonnoapp.features.volunteer.domain.SearchArea
import com.example.nonnoapp.features.volunteer.domain.VolunteerException
import com.example.nonnoapp.features.volunteer.domain.VolunteerFailure
import com.example.nonnoapp.features.volunteer.domain.VolunteerRepository
import com.example.nonnoapp.features.volunteer.domain.VolunteerRequest
import java.io.File
import java.net.URLEncoder
import java.time.Instant
import java.time.format.DateTimeParseException
import okhttp3.OkHttpClient
import org.json.JSONObject

class HttpVolunteerRepository(
    baseUrl: String,
    client: OkHttpClient,
    private val token: () -> String?,
) : VolunteerRepository {
    private val base = baseUrl.trimEnd('/').also { ApiEnvironment.validate(it) }
    private val transport = RestClient(base, client, token = token)
    private val privateAudio by lazy { RetrofitSolicitudesRemotas.crear("$base/", client) }

    suspend fun hasLocationConsent(): Boolean =
        request("GET", "/v1/me/location-consent").getBoolean("accepted")

    suspend fun downloadAudio(id: String, destination: File) {
        privateAudio.descargarAudioPrivado(sessionToken(), safeId(id), destination)
    }

    override suspend fun nearby(area: SearchArea): List<VolunteerRequest> {
        request(
            "PUT",
            "/v1/volunteer/location",
            JSONObject()
                .put("latitude", area.latitude)
                .put("longitude", area.longitude)
                .put("radiusKm", area.radiusKm),
        )
        return refreshNearby(area)
    }

    override suspend fun refreshNearby(area: SearchArea): List<VolunteerRequest> {
        val category = URLEncoder.encode(area.category.trim(), "UTF-8")
        return pages(
            "/v1/volunteer/nearby?latitude=${area.latitude}&longitude=${area.longitude}&radiusKm=${area.radiusKm}" +
                if (category.isEmpty()) "" else "&category=$category",
            approximate = true,
        )
    }

    override suspend fun assigned() = pages("/v1/requests?", approximate = false)

    override suspend fun preview(request: VolunteerRequest): VolunteerRequest {
        val content = request("GET", "/v1/volunteer/nearby/${safeId(request.id)}")
        return request.copy(
            description = content.getString("description"),
            audioId = if (content.isNull("audioId")) null else content.getString("audioId"),
        )
    }

    override suspend fun detail(id: String) =
        request("GET", "/v1/requests/${safeId(id)}").fullRequest()

    override suspend fun accept(id: String) =
        request("PUT", "/v1/requests/${safeId(id)}/accept").fullRequest()

    override suspend fun dismiss(id: String) {
        request("PUT", "/v1/volunteer/dismissals/${safeId(id)}")
    }

    private suspend fun pages(path: String, approximate: Boolean): List<VolunteerRequest> {
        val separator = if (path.endsWith('?')) "" else "&"
        val result = mutableListOf<VolunteerRequest>()

        for (offset in 0..10000 step 50) {
            val items =
                request("GET", "$path${separator}limit=50&offset=$offset").getJSONArray("items")
            for (index in 0 until items.length()) {
                val item = items.getJSONObject(index)
                result +=
                    if (approximate) {
                        val location = item.getJSONObject("approximateLocation")
                        VolunteerRequest(
                            item.getString("id"),
                            item.getString("category"),
                            location.getDouble("latitude"),
                            location.getDouble("longitude"),
                            distanceKm = item.getDouble("approximateDistanceKm"),
                            createdAt = item.requestCreatedAt(),
                        )
                    } else item.fullRequest()
            }
            if (items.length() < 50) break
        }
        return result.distinctBy { it.id }
    }

    private suspend fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
    ): JSONObject =
        try {
            transport.request(method, path, body?.toString()).let {
                if (it.isBlank()) JSONObject() else JSONObject(it)
            }
        } catch (error: HttpStatusException) {
            throw when (error.status) {
                401 ->
                    VolunteerException(
                        VolunteerFailure.SESSION_EXPIRED,
                        "Tu sesión venció. Vuelve a iniciar sesión.",
                        error,
                    )
                403 ->
                    VolunteerException(
                        VolunteerFailure.ACCESS_DENIED,
                        "No tienes permiso. Para buscar, también debes autorizar compartir tu ubicación.",
                        error,
                    )
                404 ->
                    VolunteerException(
                        VolunteerFailure.REQUEST_UNAVAILABLE,
                        "La solicitud ya no está disponible.",
                        error,
                    )
                409 ->
                    VolunteerException(
                        VolunteerFailure.REQUEST_CONFLICT,
                        "La solicitud cambió o ya fue aceptada. Actualiza la lista.",
                        error,
                    )
                else ->
                    VolunteerException(
                        VolunteerFailure.SERVER_ERROR,
                        "No se pudo completar la operación. Inténtalo nuevamente.",
                        error,
                    )
            }
        }

    private fun sessionToken() =
        token()?.takeIf { it.isNotBlank() }
            ?: throw VolunteerException(
                VolunteerFailure.SESSION_EXPIRED,
                "Inicia sesión para continuar.",
            )

    private fun safeId(id: String) = java.util.UUID.fromString(id).toString()

    private fun JSONObject.requestCreatedAt(): Instant? {
        val value = optString("createdAt").takeIf { it.isNotBlank() } ?: return null
        return try {
            Instant.parse(value)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun JSONObject.fullRequest(): VolunteerRequest {
        val location = getJSONObject("location")
        return VolunteerRequest(
            getString("id"),
            getString("category"),
            location.getDouble("latitude"),
            location.getDouble("longitude"),
            getString("status"),
            getString("description"),
            audioId =
                if (isNull("audioId")) null else optString("audioId").takeIf { it.isNotBlank() },
            createdAt = requestCreatedAt(),
        )
    }
}
