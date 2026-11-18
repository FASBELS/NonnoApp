package pe.nonno.backend.requests.api

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.nonno.backend.identity.actor
import pe.nonno.backend.requests.HelpRequest
import pe.nonno.backend.requests.RequestDraft
import pe.nonno.backend.requests.RequestError
import pe.nonno.backend.requests.RequestService
import pe.nonno.backend.requests.Role

data class AdultCreate(
    val operationId: UUID,
    val categoria: String,
    val descripcion: String,
    val referencia: String,
    val consentimiento: Boolean,
    val audioId: UUID? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
)

data class AdultState(val estado: String)

data class AdultRequest(
    val id: UUID,
    val operationId: UUID,
    val propietarioId: UUID,
    val categoria: String,
    val descripcion: String,
    val referencia: String,
    val consentimiento: Boolean,
    val estado: String,
    val creadaEn: Long,
    val actualizadaEn: Long,
    val audioId: UUID?,
    val latitud: Double,
    val longitud: Double,
)

private val categories =
    mapOf(
        "ALIMENTOS" to "compras",
        "MEDICINAS" to "medicinas",
        "SERVICIOS" to "servicios",
        "COMPANIA" to "compañía",
        "OTRO" to "otro",
    )

fun HelpRequest.toAdult() =
    AdultRequest(
        id,
        operationId,
        ownerId,
        categories.entries.firstOrNull { it.value == category }?.key ?: category,
        description,
        reference,
        locationConsent,
        status.name,
        createdAt.toEpochMilli(),
        updatedAt.toEpochMilli(),
        audioId,
        latitude,
        longitude,
    )

fun Route.adultRequestRoutes(service: RequestService) {
    post("/v1/solicitudes") {
        val body = call.receive<AdultCreate>()
        if (!body.consentimiento || body.latitud == null || body.longitud == null)
            throw RequestError.Invalid("location consent and coordinates required")
        if (body.categoria !in setOf("ALIMENTOS", "MEDICINAS", "SERVICIOS", "COMPANIA", "OTRO"))
            throw RequestError.Invalid("invalid category")
        val result =
            withContext(Dispatchers.IO) {
                service.create(
                    call.actor(),
                    RequestDraft(
                        body.operationId,
                        categories.getValue(body.categoria),
                        body.descripcion,
                        body.latitud,
                        body.longitud,
                        body.referencia,
                        body.consentimiento,
                        body.audioId,
                    ),
                )
            }
        call.respond(
            if (result.created) HttpStatusCode.Created else HttpStatusCode.OK,
            result.request.toAdult(),
        )
    }
    get("/v1/solicitudes/por-operacion/{operationId}") {
        val operation = runCatching {
            UUID.fromString(call.parameters["operationId"])
        }
            .getOrElse { throw RequestError.Invalid("invalid operation") }
        call.respond(
            withContext(Dispatchers.IO) { service.byOperation(call.actor(), operation).toAdult() },
        )
    }
    get("/v1/solicitudes/mias") {
        val actor = call.actor()
        if (actor.role != Role.ELDER) throw RequestError.Forbidden()

        val all =
            withContext(Dispatchers.IO) {
                buildList {
                    for (offset in 0L..10_000L step 50) {
                        val page = service.list(actor, 50, offset)
                        addAll(page.map { it.toAdult() })
                        if (page.size < 50) break
                    }
                }
            }
        call.respond(all)
    }
    patch("/v1/solicitudes/{id}/estado") {
        val id = runCatching {
            UUID.fromString(call.parameters["id"])
        }
            .getOrElse { throw RequestError.Invalid("invalid id") }
        val body = call.receive<AdultState>()
        val actor = call.actor()
        val result =
            withContext(Dispatchers.IO) {
                when (body.estado) {
                    "CANCELADA" -> service.cancel(actor, id)
                    "FINALIZADA" -> service.finish(actor, id)
                    else -> throw RequestError.Invalid("invalid target state")
                }
            }
        call.respond(result.toAdult())
    }
}
