package pe.nonno.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import pe.nonno.backend.requests.Actor
import pe.nonno.backend.requests.Role
import java.util.UUID

fun Application.configureJwt(settings: JwtSettings) {
    install(Authentication) {
        jwt("nonno-jwt") {
            realm = "nonno"
            verifier(
                JWT.require(Algorithm.HMAC256(settings.secret))
                    .withIssuer(settings.issuer)
                    .withAudience(settings.audience)
                    .build()
            )
            validate { credential ->
                val id = runCatching { UUID.fromString(credential.payload.subject) }.getOrNull()
                val role = runCatching {
                    Role.valueOf(credential.payload.getClaim("role").asString())
                }.getOrNull()
                if (id != null && role != null && credential.payload.expiresAt != null) {
                    JWTPrincipal(credential.payload)
                } else null
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorBody("UNAUTHORIZED", "Valid session required"))
            }
        }
    }
}

fun ApplicationCall.actor(): Actor {
    val payload = requireNotNull(principal<JWTPrincipal>()).payload
    return Actor(UUID.fromString(payload.subject), Role.valueOf(payload.getClaim("role").asString()))
}
