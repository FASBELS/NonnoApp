package pe.nonno.backend.emergency

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.nonno.backend.identity.AuthProblem
import pe.nonno.backend.identity.actor

fun interface VerificationSms {
    fun send(phone: String, text: String): Boolean

    companion object {
        fun fromEnvironment(): VerificationSms? {
            val account = System.getenv("NONNO_TWILIO_ACCOUNT")?.takeIf {
                it.matches(Regex("AC[a-fA-F0-9]{32}"))
            } ?: return null
            val token = System.getenv("NONNO_TWILIO_TOKEN")?.takeIf(String::isNotBlank) ?: return null
            val service = System.getenv("NONNO_TWILIO_MESSAGING_SERVICE")?.takeIf {
                it.matches(Regex("MG[a-fA-F0-9]{32}"))
            } ?: return null
            val authorization = Base64.getEncoder().encodeToString("$account:$token".toByteArray())
            val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
            val endpoint = URI("https://api.twilio.com/2010-04-01/Accounts/$account/Messages.json")
            return VerificationSms { phone, text ->
                val form = mapOf("To" to phone, "Body" to text, "MessagingServiceSid" to service)
                    .entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, Charsets.UTF_8)}" }
                runCatching {
                    http.send(
                        HttpRequest.newBuilder(endpoint)
                            .timeout(Duration.ofSeconds(8))
                            .header("Authorization", "Basic $authorization")
                            .header("Content-Type", "application/x-www-form-urlencoded")
                            .POST(HttpRequest.BodyPublishers.ofString(form))
                            .build(), HttpResponse.BodyHandlers.discarding(),
                    ).statusCode() in 200..299
                }.getOrDefault(false)
            }
        }
    }
}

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
        post("/alerts") {
            val actor = call.actor()
            val input = call.receive<AlertRequest>()
            call.respond(withContext(Dispatchers.IO) { service.activate(actor, input.id) })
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
    }
}

private fun RoutingCall.contactId(): UUID =
    runCatching { UUID.fromString(parameters["id"]) }.getOrNull()
        ?: throw AuthProblem(400, "INVALID_ID")
