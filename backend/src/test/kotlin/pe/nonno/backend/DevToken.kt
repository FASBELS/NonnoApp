package pe.nonno.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import pe.nonno.backend.requests.Role
import java.time.Instant
import java.util.Date
import java.util.UUID

fun main(args: Array<String>) {
    val role = Role.valueOf(args.firstOrNull() ?: error("Use ELDER or VOLUNTEER"))
    val userId = args.getOrNull(1)?.let(UUID::fromString) ?: UUID.randomUUID()
    val secret = System.getenv("NONNO_JWT_SECRET")?.takeIf { it.length >= 32 }
        ?: error("NONNO_JWT_SECRET must have at least 32 characters")
    val databasePassword = System.getenv("NONNO_DB_PASSWORD")
        ?: error("NONNO_DB_PASSWORD is required for a local test account")
    ensureTestAccount(
        System.getenv("NONNO_DB_URL") ?: "jdbc:postgresql://127.0.0.1:5432/nonno",
        System.getenv("NONNO_DB_USER") ?: "nonno",
        databasePassword,
        userId,
        role
    )
    val token = JWT.create()
        .withIssuer(System.getenv("NONNO_JWT_ISSUER") ?: "nonno-local")
        .withAudience(System.getenv("NONNO_JWT_AUDIENCE") ?: "nonno-app")
        .withSubject(userId.toString())
        .withClaim("role", role.name)
        .withExpiresAt(Date.from(Instant.now().plusSeconds(3600)))
        .sign(Algorithm.HMAC256(secret))
    println("userId=$userId")
    println("token=$token")
}
