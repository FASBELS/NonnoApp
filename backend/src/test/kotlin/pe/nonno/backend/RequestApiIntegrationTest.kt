package pe.nonno.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.junit.jupiter.api.Assumptions.assumeTrue
import pe.nonno.backend.requests.PostgresRequestRepository
import pe.nonno.backend.requests.RequestService
import pe.nonno.backend.requests.Role
import java.sql.DriverManager
import java.time.Instant
import java.util.Date
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RequestApiIntegrationTest {
    private val json = ObjectMapper()
    private val jwt = JwtSettings("nonno-test", "nonno-app", "test-secret-longer-than-thirty-two-characters")

    @Test
    fun authenticatedRequestCycle() {
        assumeTrue(System.getenv("NONNO_TEST_DB_URL") != null, "Set NONNO_TEST_DB_URL for API integration tests")
        val baseUrl = requireNotNull(System.getenv("NONNO_TEST_DB_URL"))
        val user = System.getenv("NONNO_TEST_DB_USER") ?: "nonno"
        val password = System.getenv("NONNO_TEST_DB_PASSWORD") ?: System.getenv("NONNO_DB_PASSWORD")
        require(!password.isNullOrBlank()) { "Database test password is required" }
        val schema = "nonno_api_test_${UUID.randomUUID().toString().replace("-", "")}"
        val scopedUrl = "$baseUrl${if ('?' in baseUrl) '&' else '?'}currentSchema=$schema"
        DriverManager.getConnection(baseUrl, user, password).use { connection ->
            connection.createStatement().use { it.execute("CREATE SCHEMA $schema") }
        }
        try {
            Flyway.configure().dataSource(baseUrl, user, password)
                .defaultSchema(schema).schemas(schema).load().migrate()
            val database = Database.connect(
                scopedUrl,
                driver = "org.postgresql.Driver", user = user, password = password
            )
            val service = RequestService(PostgresRequestRepository(database))
            val ownerId = UUID.randomUUID()
            val volunteerId = UUID.randomUUID()
            val otherVolunteerId = UUID.randomUUID()
            val otherId = UUID.randomUUID()
            listOf(
                ownerId to Role.ELDER,
                volunteerId to Role.VOLUNTEER,
                otherVolunteerId to Role.VOLUNTEER,
                otherId to Role.ELDER
            ).forEach { (id, role) -> ensureTestAccount(scopedUrl, user, password, id, role) }
            testApplication {
                application { module(AppComponents({ true }, service, jwt)) }
                val ownerToken = token(ownerId, "ELDER")
                val volunteerToken = token(volunteerId, "VOLUNTEER")
                val otherToken = token(otherId, "ELDER")
                val operationId = UUID.randomUUID()
                val body = """{"operationId":"$operationId","category":"compras","description":"Necesito alimentos","location":{"latitude":-12.0464,"longitude":-77.0428}}"""

                assertEquals(HttpStatusCode.Unauthorized, client.post("/v1/requests") {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }.status)
                assertEquals(HttpStatusCode.Unauthorized, client.get("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer ${token(UUID.randomUUID(), "ADMIN")}")
                }.status)
                assertEquals(HttpStatusCode.Unauthorized, client.get("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer ${token(ownerId, "ELDER", Instant.now().minusSeconds(60))}")
                }.status)
                assertEquals(HttpStatusCode.Forbidden, client.post("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $volunteerToken")
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }.status)
                assertEquals(HttpStatusCode.BadRequest, client.post("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                    contentType(ContentType.Application.Json)
                    setBody(body.replace(operationId.toString(), "invalid-uuid"))
                }.status)
                assertEquals(HttpStatusCode.BadRequest, client.post("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                    contentType(ContentType.Application.Json)
                    setBody(body.replace("-12.0464", "999.0"))
                }.status)

                val created = client.post("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
                assertEquals(HttpStatusCode.Created, created.status)
                val id = json.readTree(created.bodyAsText())["id"].asText()
                val repeated = client.post("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
                assertEquals(HttpStatusCode.OK, repeated.status)
                assertEquals(id, json.readTree(repeated.bodyAsText())["id"].asText())
                assertEquals(HttpStatusCode.Conflict, client.post("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                    contentType(ContentType.Application.Json)
                    setBody(body.replace("Necesito alimentos", "Necesito medicinas"))
                }.status)

                assertEquals(HttpStatusCode.NotFound, client.get("/v1/requests/$id") {
                    header(HttpHeaders.Authorization, "Bearer $otherToken")
                }.status)
                assertEquals(HttpStatusCode.NotFound, client.get("/v1/requests/$id") {
                    header(HttpHeaders.Authorization, "Bearer $volunteerToken")
                }.status)
                val ownerList = client.get("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                }
                assertEquals(1, json.readTree(ownerList.bodyAsText())["items"].size())
                assertEquals(HttpStatusCode.BadRequest, client.get("/v1/requests?limit=abc") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                }.status)
                val volunteerList = client.get("/v1/requests") {
                    header(HttpHeaders.Authorization, "Bearer $volunteerToken")
                }
                assertEquals(0, json.readTree(volunteerList.bodyAsText())["items"].size())
                val accepted = client.put("/v1/requests/$id/accept") {
                    header(HttpHeaders.Authorization, "Bearer $volunteerToken")
                }
                assertEquals(HttpStatusCode.OK, accepted.status)
                assertEquals("ACEPTADA", json.readTree(accepted.bodyAsText())["status"].asText())
                assertEquals(HttpStatusCode.Conflict, client.put("/v1/requests/$id/accept") {
                    header(HttpHeaders.Authorization, "Bearer ${token(otherVolunteerId, "VOLUNTEER")}")
                }.status)
                assertEquals(HttpStatusCode.OK, client.get("/v1/requests/$id") {
                    header(HttpHeaders.Authorization, "Bearer $volunteerToken")
                }.status)
                val finished = client.put("/v1/requests/$id/finish") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                }
                assertEquals("FINALIZADA", json.readTree(finished.bodyAsText())["status"].asText())
                assertEquals(HttpStatusCode.Conflict, client.put("/v1/requests/$id/cancel") {
                    header(HttpHeaders.Authorization, "Bearer $ownerToken")
                }.status)
                val events = service.eventsAfter(pe.nonno.backend.requests.Actor(ownerId, pe.nonno.backend.requests.Role.ELDER), 0)
                assertEquals(listOf("PENDIENTE", "ACEPTADA", "FINALIZADA"), events.map { it.status.name })
                assertTrue(events.zipWithNext().all { (a, b) -> a.sequence < b.sequence })
                assertEquals(
                    listOf("ACEPTADA", "FINALIZADA"),
                    service.eventsAfter(
                        pe.nonno.backend.requests.Actor(volunteerId, pe.nonno.backend.requests.Role.VOLUNTEER), 0
                    ).map { it.status.name }
                )
                val websocketClient = createClient { install(WebSockets) }
                websocketClient.webSocket(
                    "/v1/requests/events?after=0",
                    request = { header(HttpHeaders.Authorization, "Bearer $ownerToken") }
                ) {
                    val statuses: List<String> = (1..3).map {
                        val frame = withTimeout(5_000) { incoming.receive() } as Frame.Text
                        json.readTree(frame.readText())["status"].asText()
                    }
                    assertEquals(listOf("PENDIENTE", "ACEPTADA", "FINALIZADA"), statuses)
                }
                websocketClient.webSocket(
                    "/v1/requests/events?after=invalid",
                    request = { header(HttpHeaders.Authorization, "Bearer $ownerToken") }
                ) {
                    assertEquals(
                        CloseReason.Codes.CANNOT_ACCEPT.code,
                        withTimeout(5_000) { closeReason.await() }?.code
                    )
                }
            }
        } finally {
            DriverManager.getConnection(baseUrl, user, password).use { connection ->
                connection.createStatement().use { it.execute("DROP SCHEMA $schema CASCADE") }
            }
        }
    }

    private fun token(
        id: UUID,
        role: String,
        expiresAt: Instant = Instant.now().plusSeconds(300)
    ): String = JWT.create()
        .withIssuer(jwt.issuer)
        .withAudience(jwt.audience)
        .withSubject(id.toString())
        .withClaim("role", role)
        .withExpiresAt(Date.from(expiresAt))
        .sign(Algorithm.HMAC256(jwt.secret))
}
