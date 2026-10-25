package pe.nonno.backend

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.junit.jupiter.api.Assumptions.assumeTrue
import pe.nonno.backend.requests.*
import java.sql.DriverManager
import java.time.Instant
import java.util.Date
import java.util.UUID
import kotlin.test.*

class VolunteerIntegrationTest {
    @Test fun discoveryPrivacyDismissalsRatingsAndHttpAuthorization() {
        assumeTrue(System.getenv("NONNO_TEST_DB_URL") != null, "Set NONNO_TEST_DB_URL")
        val url = requireNotNull(System.getenv("NONNO_TEST_DB_URL"))
        val user = System.getenv("NONNO_TEST_DB_USER") ?: "nonno"
        val password = System.getenv("NONNO_TEST_DB_PASSWORD") ?: System.getenv("NONNO_DB_PASSWORD")
        require(!password.isNullOrBlank())
        val schema = "nonno_volunteer_${UUID.randomUUID().toString().replace("-", "")}"
        val scoped = "$url${if ('?' in url) '&' else '?'}currentSchema=$schema"
        fun connect() = DriverManager.getConnection(scoped, user, password)
        DriverManager.getConnection(url, user, password).use { db -> db.createStatement().use { it.execute("CREATE SCHEMA $schema") } }
        try {
            Flyway.configure().dataSource(url, user, password).defaultSchema(schema).schemas(schema).load().migrate()
            val elder = Actor(UUID.randomUUID(), Role.ELDER)
            val otherElder = Actor(UUID.randomUUID(), Role.ELDER)
            val volunteer = Actor(UUID.randomUUID(), Role.VOLUNTEER)
            val otherVolunteer = Actor(UUID.randomUUID(), Role.VOLUNTEER)
            listOf(elder, otherElder, volunteer, otherVolunteer).forEach { ensureTestAccount(scoped, user, password, it.id, it.role) }
            val requests = RequestService(PostgresRequestRepository(Database.connect(scoped, driver = "org.postgresql.Driver", user = user, password = password)))
            val service = VolunteerService(JdbcVolunteerRepository(::connect))
            val query = NearbyQuery(-12.0464, -77.0428)
            val request = requests.create(elder, RequestDraft(UUID.randomUUID(), "compras", "Descripción privada", query.latitude, query.longitude)).request
            assertFailsWith<RequestError.Forbidden> { service.nearby(volunteer, query) }
            fun consent(id: UUID) = connect().use { db -> db.prepareStatement("INSERT INTO user_consents (user_id, purpose, document_version) VALUES (?, 'LOCATION_SHARING', 'v1')").use { s -> s.setObject(1, id); s.executeUpdate() } }
            consent(volunteer.id); consent(otherVolunteer.id)
            assertTrue(service.nearby(volunteer, query).items.isEmpty())
            consent(elder.id)
            val found = service.nearby(volunteer, query).items.single()
            assertEquals(request.id, found.id)
            assertEquals(-12.05, found.approximateLocation.latitude)
            assertTrue(service.nearby(volunteer, query.copy(latitude = 0.0, longitude = 0.0)).items.isEmpty())
            assertTrue(service.nearby(volunteer, query.copy(category = "otra")).items.isEmpty())
            service.dismiss(volunteer, request.id); service.dismiss(volunteer, request.id)
            assertTrue(service.nearby(volunteer, query).items.isEmpty())
            assertEquals(request.id, service.nearby(otherVolunteer, query).items.single().id)
            assertEquals(RequestStatus.PENDIENTE, requests.get(elder, request.id).status)
            assertFailsWith<RequestError.Conflict> { service.rate(elder, request.id, RatingInput(5)) }
            requests.accept(otherVolunteer, request.id)
            assertTrue(service.nearby(otherVolunteer, query).items.isEmpty())
            requests.finish(elder, request.id)
            assertFailsWith<RequestError.Missing> { service.rate(otherElder, request.id, RatingInput(5)) }
            assertEquals(5, service.rate(elder, request.id, RatingInput(5, "Gracias")).score)
            assertFailsWith<RequestError.Conflict> { service.rate(elder, request.id, RatingInput(4)) }
            assertEquals(1, service.ratings(otherVolunteer, 20, 0).items.size)
            assertTrue(service.ratings(volunteer, 20, 0).items.isEmpty())

            val jwt = JwtSettings("nonno-test", "nonno-app", "test-secret-longer-than-thirty-two-characters")
            fun token(actor: Actor) = JWT.create().withIssuer(jwt.issuer).withAudience(jwt.audience)
                .withSubject(actor.id.toString()).withClaim("role", actor.role.name)
                .withExpiresAt(Date.from(Instant.now().plusSeconds(300))).sign(Algorithm.HMAC256(jwt.secret))
            testApplication {
                application { module(AppComponents({ true }, requests, jwt, service)) }
                val path = "/v1/volunteer/nearby?latitude=-12.0464&longitude=-77.0428"
                assertEquals(HttpStatusCode.Unauthorized, client.get(path).status)
                assertEquals(HttpStatusCode.Forbidden, client.get(path) { bearerAuth(token(elder)) }.status)
                assertEquals(HttpStatusCode.BadRequest, client.get("$path&limit=abc") { bearerAuth(token(volunteer)) }.status)
                val fresh = requests.create(elder, RequestDraft(UUID.randomUUID(), "compras", "SECRETO", query.latitude, query.longitude)).request
                val nearby = client.get(path) { bearerAuth(token(otherVolunteer)) }
                assertEquals(HttpStatusCode.OK, nearby.status)
                assertFalse(nearby.bodyAsText().contains("SECRETO"))
                assertFalse(nearby.bodyAsText().contains("description"))
                assertEquals(HttpStatusCode.NoContent, client.put("/v1/volunteer/dismissals/${fresh.id}") { bearerAuth(token(volunteer)) }.status)
                assertEquals(HttpStatusCode.Forbidden, client.post("/v1/requests/${fresh.id}/rating") {
                    bearerAuth(token(volunteer)); contentType(ContentType.Application.Json); setBody("""{"score":5}""")
                }.status)
                assertEquals(HttpStatusCode.Conflict, client.post("/v1/requests/${fresh.id}/rating") {
                    bearerAuth(token(elder)); contentType(ContentType.Application.Json); setBody("""{"score":5}""")
                }.status)
                requests.accept(otherVolunteer, fresh.id)
                requests.finish(elder, fresh.id)
                assertEquals(HttpStatusCode.BadRequest, client.post("/v1/requests/${fresh.id}/rating") {
                    bearerAuth(token(elder)); contentType(ContentType.Application.Json); setBody("""{"score":4.5}""")
                }.status)
                assertEquals(HttpStatusCode.Created, client.post("/v1/requests/${fresh.id}/rating") {
                    bearerAuth(token(elder)); contentType(ContentType.Application.Json); setBody("""{"score":5,"comment":"Gracias"}""")
                }.status)
                assertEquals(HttpStatusCode.Conflict, client.post("/v1/requests/${fresh.id}/rating") {
                    bearerAuth(token(elder)); contentType(ContentType.Application.Json); setBody("""{"score":5}""")
                }.status)
                assertEquals(HttpStatusCode.OK, client.get("/v1/volunteer/ratings") { bearerAuth(token(otherVolunteer)) }.status)
            }
            requests.create(elder, RequestDraft(UUID.randomUUID(), "compras", "Pendiente con consentimiento", query.latitude, query.longitude))
            assertEquals(1, service.nearby(otherVolunteer, query).items.size)
            connect().use { db -> db.prepareStatement("UPDATE user_consents SET revoked_at = now() WHERE user_id = ?").use { s -> s.setObject(1, elder.id); s.executeUpdate() } }
            assertTrue(service.nearby(otherVolunteer, query).items.isEmpty())
        } finally {
            DriverManager.getConnection(url, user, password).use { db -> db.createStatement().use { it.execute("DROP SCHEMA $schema CASCADE") } }
        }
    }
}
