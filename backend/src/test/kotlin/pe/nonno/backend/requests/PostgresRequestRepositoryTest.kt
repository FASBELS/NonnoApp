package pe.nonno.backend.requests

import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.junit.jupiter.api.Assumptions.assumeTrue
import pe.nonno.backend.ensureTestAccount
import java.sql.DriverManager
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PostgresRequestRepositoryTest {
    @Test
    fun migrationsPersistenceAndConcurrentAcceptance() {
        assumeTrue(System.getenv("NONNO_TEST_DB_URL") != null, "Set NONNO_TEST_DB_URL to run PostgreSQL integration tests")
        val baseUrl = requireNotNull(System.getenv("NONNO_TEST_DB_URL"))
        val user = System.getenv("NONNO_TEST_DB_USER") ?: "nonno"
        val password = System.getenv("NONNO_TEST_DB_PASSWORD")
            ?: System.getenv("NONNO_DB_PASSWORD")
        require(!password.isNullOrBlank()) { "Set NONNO_TEST_DB_PASSWORD or NONNO_DB_PASSWORD" }
        val schema = "nonno_test_${UUID.randomUUID().toString().replace("-", "")}"
        val scopedUrl = "$baseUrl${if ('?' in baseUrl) '&' else '?'}currentSchema=$schema"

        DriverManager.getConnection(baseUrl, user, password).use { connection ->
            connection.createStatement().use { it.execute("CREATE SCHEMA $schema") }
        }
        try {
            val flyway = Flyway.configure()
                .dataSource(baseUrl, user, password)
                .defaultSchema(schema)
                .schemas(schema)
                .load()
            assertEquals(7, flyway.migrate().migrationsExecuted)
            assertEquals(0, flyway.migrate().migrationsExecuted)

            val database = Database.connect(scopedUrl, driver = "org.postgresql.Driver", user = user, password = password)
            val repository = PostgresRequestRepository(database)
            val service = RequestService(repository)
            val owner = Actor(UUID.randomUUID(), Role.ELDER)
            ensureTestAccount(scopedUrl, user, password, owner.id, owner.role)
            val first = service.create(owner, draft()).request
            assertEquals(first.id, service.create(owner, draft(first.operationId)).request.id)
            assertFailsWith<RequestError.Conflict> {
                service.create(owner, draft(first.operationId).copy(description = "Cambió"))
            }
            assertEquals(first.id, PostgresRequestRepository(database).find(first.id)?.id)

            val duplicateDraft = draft()
            val duplicateStart = CountDownLatch(1)
            val duplicatePool = Executors.newFixedThreadPool(2)
            try {
                val attempts = (1..2).map {
                    duplicatePool.submit(Callable {
                        duplicateStart.await()
                        service.create(owner, duplicateDraft).request.id
                    })
                }
                duplicateStart.countDown()
                assertEquals(attempts[0].get(10, TimeUnit.SECONDS), attempts[1].get(10, TimeUnit.SECONDS))
            } finally {
                duplicatePool.shutdownNow()
            }

            val simultaneousDrafts = listOf(draft(), draft())
            val creationStart = CountDownLatch(1)
            val creationPool = Executors.newFixedThreadPool(2)
            try {
                val attempts = simultaneousDrafts.map { newDraft ->
                    creationPool.submit(Callable {
                        creationStart.await()
                        service.create(owner, newDraft).request.id
                    })
                }
                creationStart.countDown()
                assertEquals(2, attempts.map { it.get(10, TimeUnit.SECONDS) }.distinct().size)
            } finally {
                creationPool.shutdownNow()
            }
            val creationEvents = service.eventsAfter(owner, 0)
            assertEquals(4, creationEvents.size)
            assertTrue(creationEvents.zipWithNext().all { (a, b) -> a.sequence < b.sequence })

            val volunteerA = Actor(UUID.randomUUID(), Role.VOLUNTEER)
            val volunteerB = Actor(UUID.randomUUID(), Role.VOLUNTEER)
            ensureTestAccount(scopedUrl, user, password, volunteerA.id, volunteerA.role)
            ensureTestAccount(scopedUrl, user, password, volunteerB.id, volunteerB.role)
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val attempts = listOf(volunteerA, volunteerB).map { actor ->
                    pool.submit(Callable {
                        start.await()
                        runCatching { service.accept(actor, first.id) }
                    })
                }
                start.countDown()
                val results = attempts.map { it.get(10, TimeUnit.SECONDS) }
                assertEquals(1, results.count { it.isSuccess })
                assertEquals(1, results.count { it.exceptionOrNull() is RequestError.Conflict })
                assertNotNull(repository.find(first.id)?.volunteerId)
            } finally {
                pool.shutdownNow()
            }

            assertEquals(RequestStatus.FINALIZADA, service.finish(owner, first.id).status)
            assertFailsWith<RequestError.Conflict> { service.cancel(owner, first.id) }
            assertTrue(repository.find(first.id)?.status == RequestStatus.FINALIZADA)
        } finally {
            DriverManager.getConnection(baseUrl, user, password).use { connection ->
                connection.createStatement().use { it.execute("DROP SCHEMA $schema CASCADE") }
            }
        }
    }

    private fun draft(operationId: UUID = UUID.randomUUID()) = RequestDraft(
        operationId, "compras", "Necesito alimentos", -12.0464, -77.0428
    )
}
