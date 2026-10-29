package pe.nonno.backend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ConfigTest {
    @Test
    fun databasePasswordIsRequired() {
        assertFailsWith<IllegalStateException> { ServerConfig.fromEnvironment(emptyMap()) }
    }

    @Test
    fun jwtSecretIsRequired() {
        assertFailsWith<IllegalStateException> {
            ServerConfig.fromEnvironment(mapOf("NONNO_DB_PASSWORD" to "test-only"))
        }
    }

    @Test
    fun developmentDefaultsBindToLoopback() {
        val config = ServerConfig.fromEnvironment(mapOf(
            "NONNO_DB_PASSWORD" to "test-only",
            "NONNO_JWT_SECRET" to "test-only-secret-at-least-32-chars"
        ))
        assertEquals("127.0.0.1", config.host)
        assertEquals(8080, config.port)
        assertEquals("jdbc:postgresql://127.0.0.1:5432/nonno", config.databaseUrl)
        assertEquals("classpath:db/migration", config.migrationLocation)
    }
}
