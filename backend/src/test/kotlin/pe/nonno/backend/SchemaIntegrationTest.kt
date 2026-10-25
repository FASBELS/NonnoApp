package pe.nonno.backend

import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.junit.jupiter.api.Assumptions.assumeTrue
import pe.nonno.backend.requests.Actor
import pe.nonno.backend.requests.PostgresRequestRepository
import pe.nonno.backend.requests.RequestDraft
import pe.nonno.backend.requests.RequestService
import pe.nonno.backend.requests.Role
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SchemaIntegrationTest {
    @Test
    fun dockerMigrationsMatchPackagedMigrations() {
        val packaged = Path.of("src/main/resources/db/migration")
        val docker = Path.of("../sql")
        val names = Files.list(packaged).use { files ->
            files.filter { it.fileName.toString().endsWith(".sql") }
                .map { it.fileName.toString() }.toList().sorted()
        }
        val dockerNames = Files.list(docker).use { files ->
            files.filter { it.fileName.toString().endsWith(".sql") }
                .map { it.fileName.toString() }.toList().sorted()
        }
        assertEquals(names, dockerNames)
        names.forEach { name ->
            assertContentEquals(Files.readAllBytes(packaged.resolve(name)), Files.readAllBytes(docker.resolve(name)))
        }
    }

    @Test
    fun completeSchemaEnforcesParticipantsMediaAndRatings() {
        assumeTrue(System.getenv("NONNO_TEST_DB_URL") != null, "Set NONNO_TEST_DB_URL")
        val baseUrl = requireNotNull(System.getenv("NONNO_TEST_DB_URL"))
        val user = System.getenv("NONNO_TEST_DB_USER") ?: "nonno"
        val password = System.getenv("NONNO_TEST_DB_PASSWORD") ?: System.getenv("NONNO_DB_PASSWORD")
        require(!password.isNullOrBlank()) { "Test database password is required" }
        val schema = "nonno_schema_test_${UUID.randomUUID().toString().replace("-", "")}"
        val scopedUrl = "$baseUrl${if ('?' in baseUrl) '&' else '?'}currentSchema=$schema"
        DriverManager.getConnection(baseUrl, user, password).use { connection ->
            connection.createStatement().use { it.execute("CREATE SCHEMA $schema") }
        }
        try {
            val migrations = Flyway.configure().dataSource(baseUrl, user, password)
                .defaultSchema(schema).schemas(schema).load().migrate()
            assertEquals(7, migrations.migrationsExecuted)
            val elder = Actor(UUID.randomUUID(), Role.ELDER)
            val otherElder = Actor(UUID.randomUUID(), Role.ELDER)
            val volunteer = Actor(UUID.randomUUID(), Role.VOLUNTEER)
            listOf(elder, otherElder, volunteer).forEach {
                ensureTestAccount(scopedUrl, user, password, it.id, it.role)
            }
            val service = RequestService(PostgresRequestRepository(
                Database.connect(scopedUrl, driver = "org.postgresql.Driver", user = user, password = password)
            ))
            val request = service.create(elder, RequestDraft(
                UUID.randomUUID(), "compras", "Necesito alimentos", -12.0464, -77.0428
            )).request

            DriverManager.getConnection(scopedUrl, user, password).use { connection ->
                assertEquals(18, tableCount(connection))
                assertEquals(-12.05, approximateLatitude(connection, request.id))
                assertFailsWith<SQLException> {
                    connection.execute(
                        "INSERT INTO ratings (request_id, elder_id, volunteer_id, score) VALUES (?, ?, ?, 5)",
                        request.id, elder.id, volunteer.id
                    )
                }
                assertFailsWith<SQLException> {
                    connection.execute("INSERT INTO volunteer_profiles (user_id) VALUES (?)", elder.id)
                }
                assertFailsWith<SQLException> {
                    connection.execute(
                        "INSERT INTO user_consents (user_id, purpose, document_version, " +
                            "accepted_at, revoked_at) VALUES (?, 'LOCATION_SHARING', 'v1', " +
                            "now(), now() - INTERVAL '1 hour')",
                        elder.id
                    )
                }

                val tokenHash = "c".repeat(64)
                connection.execute(
                    "INSERT INTO notification_devices (user_id, token_ciphertext, token_sha256) " +
                        "VALUES (?, ?, ?)",
                    volunteer.id, byteArrayOf(1, 2, 3), tokenHash
                )
                assertFailsWith<SQLException> {
                    connection.execute(
                        "INSERT INTO notification_devices (user_id, token_ciphertext, token_sha256) " +
                            "VALUES (?, ?, ?)",
                        volunteer.id, byteArrayOf(4, 5, 6), tokenHash
                    )
                }
                val dedupeKey = "reminder:${request.id}:1"
                connection.execute(
                    "INSERT INTO notification_jobs (recipient_id, request_id, kind, dedupe_key) " +
                        "VALUES (?, ?, 'REMINDER', ?)",
                    elder.id, request.id, dedupeKey
                )
                assertFailsWith<SQLException> {
                    connection.execute(
                        "INSERT INTO notification_jobs (recipient_id, request_id, kind, dedupe_key) " +
                            "VALUES (?, ?, 'REMINDER', ?)",
                        elder.id, request.id, dedupeKey
                    )
                }

                val otherFile = UUID.randomUUID()
                val voiceFile = UUID.randomUUID()
                connection.execute(
                    "INSERT INTO private_files (id, owner_id, kind, storage_key, media_type, size_bytes, checksum_sha256) " +
                        "VALUES (?, ?, 'VOICE_NOTE', ?, 'audio/mp4', 100, ?)",
                    otherFile, otherElder.id, "voice/$otherFile", "a".repeat(64)
                )
                assertFailsWith<SQLException> {
                    connection.execute(
                        "INSERT INTO request_voice_notes (request_id, owner_id, file_id) VALUES (?, ?, ?)",
                        request.id, elder.id, otherFile
                    )
                }
                connection.execute(
                    "INSERT INTO private_files (id, owner_id, kind, storage_key, media_type, size_bytes, checksum_sha256) " +
                        "VALUES (?, ?, 'VOICE_NOTE', ?, 'audio/mp4', 100, ?)",
                    voiceFile, elder.id, "voice/$voiceFile", "b".repeat(64)
                )
                connection.execute(
                    "INSERT INTO request_voice_notes (request_id, owner_id, file_id) VALUES (?, ?, ?)",
                    request.id, elder.id, voiceFile
                )
            }

            service.accept(volunteer, request.id)
            service.finish(elder, request.id)
            DriverManager.getConnection(scopedUrl, user, password).use { connection ->
                assertEquals(null, approximateLatitude(connection, request.id))
                connection.execute(
                    "INSERT INTO ratings (request_id, elder_id, volunteer_id, score) VALUES (?, ?, ?, 5)",
                    request.id, elder.id, volunteer.id
                )
                assertFailsWith<SQLException> {
                    connection.execute(
                        "INSERT INTO ratings (request_id, elder_id, volunteer_id, score) VALUES (?, ?, ?, 4)",
                        request.id, elder.id, volunteer.id
                    )
                }
            }
        } finally {
            DriverManager.getConnection(baseUrl, user, password).use { connection ->
                connection.createStatement().use { it.execute("DROP SCHEMA $schema CASCADE") }
            }
        }
    }

    private fun Connection.execute(sql: String, vararg values: Any) {
        prepareStatement(sql).use { statement ->
            values.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
            statement.executeUpdate()
        }
    }

    private fun tableCount(connection: Connection): Int = connection.createStatement().use { statement ->
        statement.executeQuery(
            "SELECT count(*) FROM pg_tables WHERE schemaname = current_schema() " +
                "AND tablename <> 'flyway_schema_history'"
        ).use { result -> result.next(); result.getInt(1) }
    }

    private fun approximateLatitude(connection: Connection, requestId: UUID): Double? =
        connection.prepareStatement(
            "SELECT approximate_latitude FROM request_discovery WHERE id = ?"
        ).use { statement ->
            statement.setObject(1, requestId)
            statement.executeQuery().use { result ->
                if (result.next()) result.getDouble(1) else null
            }
        }
}
