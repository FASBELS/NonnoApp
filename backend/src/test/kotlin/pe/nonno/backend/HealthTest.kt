package pe.nonno.backend

import io.ktor.http.HttpStatusCode
import io.ktor.client.request.get
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthTest {
    @Test
    fun livenessDoesNotDependOnDatabase() = testApplication {
        application { module(databaseReady = { false }) }
        assertEquals(HttpStatusCode.OK, client.get("/health/live").status)
        assertEquals(HttpStatusCode.ServiceUnavailable, client.get("/health/ready").status)
    }

    @Test
    fun readinessReportsAvailableDatabase() = testApplication {
        application { module(databaseReady = { true }) }
        assertEquals(HttpStatusCode.OK, client.get("/health/ready").status)
    }
}
