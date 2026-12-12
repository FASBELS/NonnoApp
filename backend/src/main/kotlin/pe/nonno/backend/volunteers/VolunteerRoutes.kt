package pe.nonno.backend.volunteers

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.nonno.backend.identity.actor
import pe.nonno.backend.requests.RequestError

fun Route.volunteerRoutes(service: VolunteerService) {
    get("/v1/volunteer/nearby/{id}") {
        val id = runCatching {
            UUID.fromString(call.parameters["id"])
        }
            .getOrElse { throw RequestError.Invalid("invalid request id") }
        val actor = call.actor()
        call.response.headers.append("Cache-Control", "private, no-store")
        call.respond(withContext(Dispatchers.IO) { service.preview(actor, id) })
    }
    put("/v1/volunteer/location") {
        val query = call.receive<NearbyQuery>()
        val actor = call.actor()
        withContext(Dispatchers.IO) { service.shareLocation(actor, query) }
        call.respond(HttpStatusCode.NoContent)
    }
    get("/v1/volunteer/nearby") {
        val params = call.request.queryParameters
        fun number(name: String, default: Double? = null) =
            params[name]?.toDoubleOrNull()
                ?: default?.takeIf { params[name] == null }
                ?: throw RequestError.Invalid("invalid $name")
        fun integer(name: String, default: Int) =
            params[name]?.let {
                it.toIntOrNull() ?: throw RequestError.Invalid("invalid $name")
            } ?: default
        val query =
            NearbyQuery(
                number("latitude"),
                number("longitude"),
                number("radiusKm", 10.0),
                params["category"],
                integer("limit", 20),
                integer("offset", 0),
            )
        val actor = call.actor()
        call.respond(withContext(Dispatchers.IO) { service.nearby(actor, query) })
    }
    put("/v1/volunteer/dismissals/{id}") {
        val id = runCatching {
            UUID.fromString(call.parameters["id"])
        }
            .getOrElse { throw RequestError.Invalid("invalid request id") }
        val actor = call.actor()
        withContext(Dispatchers.IO) { service.dismiss(actor, id) }
        call.respond(HttpStatusCode.NoContent)
    }
    post("/v1/requests/{id}/rating") {
        val id = runCatching {
            UUID.fromString(call.parameters["id"])
        }
            .getOrElse { throw RequestError.Invalid("invalid request id") }
        val input = call.receive<RatingInput>()
        val actor = call.actor()
        val result = withContext(Dispatchers.IO) { service.rate(actor, id, input) }
        call.respond(HttpStatusCode.Created, result)
    }
    get("/v1/requests/{id}/rating") {
        val id = runCatching { UUID.fromString(call.parameters["id"]) }
            .getOrElse { throw RequestError.Invalid("invalid request id") }
        val actor = call.actor()
        call.respond(withContext(Dispatchers.IO) { service.ratingGiven(actor, id) })
    }
    get("/v1/volunteer/ratings") {
        fun integer(name: String, default: Int) =
            call.request.queryParameters[name]?.let {
                it.toIntOrNull() ?: throw RequestError.Invalid("invalid $name")
            } ?: default
        val limit = integer("limit", 20)
        val offset = integer("offset", 0)
        val actor = call.actor()
        call.respond(withContext(Dispatchers.IO) { service.ratings(actor, limit, offset) })
    }
}
