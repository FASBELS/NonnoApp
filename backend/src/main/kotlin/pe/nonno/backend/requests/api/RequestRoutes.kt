package pe.nonno.backend.requests.api

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.close
import io.ktor.websocket.send
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.nonno.backend.api.CreateRequestBody
import pe.nonno.backend.api.RequestPage
import pe.nonno.backend.api.toBody
import pe.nonno.backend.identity.IdentityService
import pe.nonno.backend.identity.actor
import pe.nonno.backend.requests.RequestDraft
import pe.nonno.backend.requests.RequestError
import pe.nonno.backend.requests.RequestService

fun Route.requestRoutes(service: RequestService) {
    get("/v1/requests/by-operation/{operationId}") {
        val operation = runCatching {
            UUID.fromString(call.parameters["operationId"])
        }
            .getOrElse { throw RequestError.Invalid("invalid operation") }
        call.respond(
            withContext(Dispatchers.IO) { service.byOperation(call.actor(), operation).toBody() },
        )
    }
    post("/v1/requests") {
        val body = call.receive<CreateRequestBody>()
        val result =
            withContext(Dispatchers.IO) {
                service.create(
                    call.actor(),
                    RequestDraft(
                        body.operationId,
                        body.category,
                        body.description,
                        body.location.latitude,
                        body.location.longitude,
                        body.reference,
                        body.locationConsent,
                        body.audioId,
                    ),
                )
            }
        call.response.header(HttpHeaders.Location, "/v1/requests/${result.request.id}")
        call.respond(
            if (result.created) HttpStatusCode.Created else HttpStatusCode.OK,
            result.request.toBody(),
        )
    }

    get("/v1/requests") {
        val limit =
            call.request.queryParameters["limit"]?.let {
                it.toIntOrNull() ?: throw RequestError.Invalid("invalid limit")
            } ?: 20
        val offset =
            call.request.queryParameters["offset"]?.let {
                it.toLongOrNull() ?: throw RequestError.Invalid("invalid offset")
            } ?: 0
        val actor = call.actor()
        val items = withContext(Dispatchers.IO) { service.list(actor, limit, offset) }
        call.respond(RequestPage(items.map { it.toBody() }, limit, offset))
    }

    get("/v1/requests/{id}") {
        val request =
            withContext(Dispatchers.IO) {
                service.get(call.actor(), call.requestId())
            }
        call.respond(request.toBody())
    }

    put("/v1/requests/{id}/accept") {
        val request =
            withContext(Dispatchers.IO) {
                service.accept(call.actor(), call.requestId())
            }
        call.respond(request.toBody())
    }

    put("/v1/requests/{id}/release") {
        withContext(Dispatchers.IO) { service.release(call.actor(), call.requestId()) }
        call.respond(mapOf("released" to true))
    }

    put("/v1/requests/{id}/cancel") {
        val request =
            withContext(Dispatchers.IO) {
                service.cancel(call.actor(), call.requestId())
            }
        call.respond(request.toBody())
    }

    put("/v1/requests/{id}/finish") {
        val request =
            withContext(Dispatchers.IO) {
                service.finish(call.actor(), call.requestId())
            }
        call.respond(request.toBody())
    }
}

fun Route.requestEventRoute(service: RequestService, identity: IdentityService? = null) {
    val mapper = ObjectMapper().registerModule(JavaTimeModule())
    webSocket("/v1/requests/events") {
        val actor = call.actor()
        val expiresAt = call.principal<JWTPrincipal>()?.expiresAt?.toInstant()
        val sessionId = call.principal<JWTPrincipal>()?.payload?.id
        val after = call.request.queryParameters["after"]
        val parsedCursor = after?.toLongOrNull()
        if (after != null && (parsedCursor == null || parsedCursor < 0)) {
            close(CloseReason(CloseReason.Codes.CANNOT_ACCEPT, "Invalid cursor"))
            return@webSocket
        }
        var cursor = parsedCursor ?: 0L
        val receiver = launch { for (ignored in incoming) Unit }
        try {
            while (coroutineContext.isActive && receiver.isActive) {
                if (
                    identity != null &&
                        !withContext(Dispatchers.IO) {
                            identity.validSession(actor.id, actor.role.name, sessionId)
                        }
                ) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Session ended"))
                    break
                }
                if (expiresAt != null && !Instant.now().isBefore(expiresAt)) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Token expired"))
                    break
                }
                val events = withContext(Dispatchers.IO) { service.eventsAfter(actor, cursor) }
                for (event in events) {
                    send(mapper.writeValueAsString(event.toBody()))
                    cursor = event.sequence
                }
                delay(500)
            }
        } finally {
            receiver.cancel()
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.requestId(): UUID = runCatching {
    UUID.fromString(parameters["id"])
}
    .getOrElse { throw RequestError.Invalid("invalid request id") }
