package pe.nonno.backend

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.install
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import pe.nonno.backend.requests.RequestError

/** USB-only local development gateway; no database or simulated login required. */
fun main() {
    GeocodingService.fromEnvironment().use { service ->
        println("NONNO address search: http://127.0.0.1:8090 (local development only)")
        embeddedServer(Netty, host = "127.0.0.1", port = 8090) {
            geocodingDevModule(service)
        }.start(wait = true)
    }
}

fun Application.geocodingDevModule(service: GeocodingService) {
    install(ContentNegotiation) { jackson() }
    install(StatusPages) {
        exception<RequestError.Invalid> { call, _ -> call.respond(HttpStatusCode.BadRequest, ErrorBody("INVALID_REQUEST", "Invalid search")) }
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, ErrorBody("INVALID_REQUEST", "Invalid search")) }
    }
    routing { placeSearchRoutes(service) }
}
