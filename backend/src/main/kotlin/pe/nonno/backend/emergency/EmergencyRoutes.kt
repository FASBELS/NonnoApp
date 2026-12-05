package pe.nonno.backend.emergency

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.nonno.backend.identity.AuthProblem
import pe.nonno.backend.identity.actor

fun Route.emergencyRoutes(service: EmergencyService) {
    route("/v1/emergency") {
        get("/contacts") {
            val actor = call.actor()
            call.respond(withContext(Dispatchers.IO) { service.roster(actor) })
        }
        put("/identity") {
            val actor = call.actor()
            val input = call.receive<EmergencyIdentity>()
            withContext(Dispatchers.IO) { service.registerIdentity(actor, input) }
            call.respond(HttpStatusCode.NoContent)
        }
        put("/settings") {
            val actor = call.actor()
            val input = call.receive<EmergencySettings>()
            withContext(Dispatchers.IO) { service.saveSettings(actor, input) }
            call.respond(HttpStatusCode.NoContent)
        }
        post("/contacts/challenge") {
            val actor = call.actor()
            val input = call.receive<LinkRequest>()
            call.respond(withContext(Dispatchers.IO) { service.challenge(actor, input) })
        }
        post("/contacts/requests/{id}/code") {
            val actor = call.actor()
            val id = call.contactId()
            call.respond(withContext(Dispatchers.IO) { service.reveal(actor, id) })
        }
        delete("/contacts/requests/{id}") {
            val actor = call.actor()
            val id = call.contactId()
            withContext(Dispatchers.IO) { service.reject(actor, id) }
            call.respond(HttpStatusCode.NoContent)
        }
        post("/contacts/verify") {
            val actor = call.actor()
            val input = call.receive<LinkCode>()
            withContext(Dispatchers.IO) { service.verify(actor, input) }
            call.respond(HttpStatusCode.NoContent)
        }
        delete("/contacts/{id}") {
            val actor = call.actor()
            val id = call.contactId()
            withContext(Dispatchers.IO) { service.unlink(actor, id) }
            call.respond(HttpStatusCode.NoContent)
        }
        put("/contacts/{id}/primary") {
            val actor = call.actor()
            val id = call.contactId()
            withContext(Dispatchers.IO) { service.setPrimary(actor, id) }
            call.respond(HttpStatusCode.NoContent)
        }
        get("/inbox") {
            val actor = call.actor()
            call.respond(withContext(Dispatchers.IO) { service.inbox(actor) })
        }
        get("/sent-alerts") {
            val actor = call.actor()
            call.respond(withContext(Dispatchers.IO) { service.sentAlerts(actor) })
        }
        post("/alerts") {
            val actor = call.actor()
            val input = call.receive<AlertRequest>()
            call.respond(withContext(Dispatchers.IO) { service.activate(actor, input.id, input.latitude, input.longitude) })
        }
        get("/alerts/{id}") {
            val actor = call.actor()
            val id = call.contactId()
            call.respond(withContext(Dispatchers.IO) { service.status(actor, id) })
        }
        post("/alerts/{id}/received") {
            val actor = call.actor()
            val id = call.contactId()
            withContext(Dispatchers.IO) { service.receive(actor, id) }
            call.respond(HttpStatusCode.NoContent)
        }
        post("/alerts/{id}/confirm") {
            val actor = call.actor()
            val id = call.contactId()
            withContext(Dispatchers.IO) { service.confirmOnTheWay(actor, id) }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private fun RoutingCall.contactId(): UUID =
    runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
        ?: throw AuthProblem(400, "INVALID_ID")
