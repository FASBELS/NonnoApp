package pe.nonno.backend

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import pe.nonno.backend.requests.RequestError
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GeocodingServiceTest {
    @TempDir lateinit var directory: Path
    private val result = PlaceResult("Plaza de Armas, Arequipa, Perú", -16.3988, -71.5369)

    @Test fun normalizedQueriesAreCachedAcrossRestartIncludingEmptyResults() = runBlocking {
        var calls = 0
        val provider: suspend (String) -> List<PlaceResult> = { calls++; if (it.contains("vacío")) emptyList() else listOf(result) }
        GeocodingService(directory, provider).use { service ->
            assertEquals(result, service.search("  Plaza   de Armas ").items.single())
            assertEquals(result, service.search("plaza de armas").items.single())
            assertEquals(1, calls)
        }
        GeocodingService(directory, provider).use { service ->
            assertEquals(result, service.search("PLAZA DE ARMAS").items.single())
            assertTrue(service.search("lugar vacío").items.isEmpty())
            assertTrue(service.search("lugar vacío").items.isEmpty())
            assertEquals(2, calls)
        }
    }

    @Test fun concurrentUsersShareOneLimiterAndNoDuplicateProviderCall() = runBlocking {
        var clock = 0L
        val starts = mutableListOf<Long>()
        GeocodingService(directory, provider = { starts.add(clock); listOf(result) }, nowNanos = { clock },
            pause = { clock += it * 1_000_000L }).use { service ->
            listOf("Lima centro", "Arequipa centro", "Lima centro", "Trujillo centro").map { query ->
                async { service.search(query) }
            }.awaitAll()
            assertEquals(3, starts.size)
            assertTrue(starts.zipWithNext().all { (a, b) -> b - a >= 1_100_000_000L })
        }
    }

    @Test fun invalidQueriesAndProviderFailureDoNotTriggerRetries() = runBlocking {
        var calls = 0
        GeocodingService(directory, provider = { calls++; error("provider down") }).use { service ->
            assertFailsWith<RequestError.Invalid> { service.search("ab") }
            assertFailsWith<RequestError.Invalid> { service.search("x".repeat(201)) }
            assertEquals(0, calls)
            assertFailsWith<GeocodingUnavailable> { service.search("Lima centro") }
            assertFailsWith<GeocodingUnavailable> { service.search("Arequipa centro") }
            assertEquals(1, calls)
        }
    }

    @Test fun secondGatewayCannotBypassTheAppWideLimiter() {
        GeocodingService(directory, provider = { listOf(result) }).use {
            assertFailsWith<Exception> { GeocodingService(directory, provider = { emptyList() }) }
        }
    }
}
