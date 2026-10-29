package pe.nonno.backend

import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class GeocodingRouteTest {
    @TempDir lateinit var directory: Path

    @Test fun explicitSearchReturnsNamedResultsAndRejectsInvalidInput() {
        var calls = 0
        GeocodingService(directory, provider = {
            calls++
            listOf(PlaceResult("Plaza de Armas, Arequipa, Perú", -16.3988, -71.5369))
        }).use { service ->
            testApplication {
                application { geocodingDevModule(service) }
                assertEquals(0, calls)
                assertEquals(HttpStatusCode.BadRequest, client.post("/v1/places/search") {
                    contentType(ContentType.Application.Json); setBody("""{"query":"ab"}""")
                }.status)
                val response = client.post("/v1/places/search") {
                    contentType(ContentType.Application.Json); setBody("""{"query":"Plaza de Armas, Arequipa"}""")
                }
                assertEquals(HttpStatusCode.OK, response.status)
                val json = ObjectMapper().readTree(response.bodyAsText())
                assertEquals("Plaza de Armas, Arequipa, Perú", json["items"][0]["name"].asText())
                assertEquals(-16.3988, json["items"][0]["latitude"].asDouble())
                assertFalse(json.has("query"))
                assertEquals(1, calls)
            }
        }
    }

    @Test fun providerFailureReturnsRecoverableErrorWithoutLeakingProviderDetails() {
        GeocodingService(directory, provider = { error("private provider details") }).use { service ->
            testApplication {
                application { geocodingDevModule(service) }
                val response = client.post("/v1/places/search") {
                    contentType(ContentType.Application.Json); setBody("""{"query":"Lima centro"}""")
                }
                assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
                assertFalse(response.bodyAsText().contains("private provider details"))
            }
        }
    }
}
