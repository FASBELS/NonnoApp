package pe.nonno.backend.geocoding

import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileTime
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pe.nonno.backend.api.ErrorBody
import pe.nonno.backend.requests.RequestError

data class PlaceSearchInput(val query: String)

data class PlaceResult(val name: String, val latitude: Double, val longitude: Double)

data class PlaceSearchPage(
    val items: List<PlaceResult>,
    val attribution: String = "© OpenStreetMap contributors",
)

class GeocodingUnavailable : RuntimeException()

class GeocodingService(
    private val cacheDirectory: Path,
    private val provider: suspend (String) -> List<PlaceResult>,
    private val nowNanos: () -> Long = System::nanoTime,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) : AutoCloseable {
    private val mutex = Mutex()
    private val json = ObjectMapper()
    private var nextRequest = nowNanos()
    private var blockedUntil = nowNanos()
    private val channel: FileChannel
    private val lock: java.nio.channels.FileLock

    init {
        Files.createDirectories(cacheDirectory)
        channel =
            FileChannel.open(
                cacheDirectory.resolve("gateway.lock"),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
            )
        lock =
            try {
                channel.tryLock()
                    ?: error("Geocoding gateway already running with this cache directory")
            } catch (error: Exception) {
                channel.close()
                throw error
            }
        val remaining =
            (Files.getLastModifiedTime(cacheDirectory.resolve("gateway.lock")).toMillis() + 1100 -
                    System.currentTimeMillis())
                .coerceAtLeast(0)
        nextRequest = nowNanos() + remaining * 1_000_000L
    }

    suspend fun search(query: String): PlaceSearchPage {
        val normalized = query.trim().replace(Regex("\\s+"), " ")
        if (normalized.length !in 3..200 || normalized.any { it.isISOControl() })
            throw pe.nonno.backend.requests.RequestError.Invalid(
                "query must contain 3 to 200 characters",
            )
        return mutex.withLock {
            val key =
                MessageDigest.getInstance("SHA-256")
                    .digest(normalized.lowercase(Locale.ROOT).toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
            val cached = cacheDirectory.resolve("$key.json")
            val stored =
                withContext(Dispatchers.IO) {
                    runCatching {
                        if (
                            !Files.exists(cached) ||
                                Files.getLastModifiedTime(cached)
                                    .toInstant()
                                    .isBefore(Instant.now().minus(Duration.ofDays(7)))
                        )
                            null
                        else
                            json.readTree(Files.readString(cached)).map {
                                PlaceResult(
                                    it["name"].asText(),
                                    it["latitude"].asDouble(),
                                    it["longitude"].asDouble(),
                                )
                            }
                    }
                        .getOrNull()
                }
            if (stored != null) return@withLock PlaceSearchPage(stored)
            if (nowNanos() < blockedUntil) throw GeocodingUnavailable()
            val waitMillis = ((nextRequest - nowNanos()) / 1_000_000L).coerceAtLeast(0)
            if (waitMillis > 0) pause(waitMillis + 1)

            nextRequest = nowNanos() + 1_100_000_000L
            withContext(Dispatchers.IO) {
                Files.setLastModifiedTime(
                    cacheDirectory.resolve("gateway.lock"),
                    FileTime.from(Instant.now()),
                )
            }
            val items =
                try {
                    provider(normalized).take(5)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    blockedUntil = nowNanos() + 60_000_000_000L
                    throw GeocodingUnavailable()
                }
            withContext(Dispatchers.IO) {
                Files.writeString(cached, json.writeValueAsString(items))

                Files.list(cacheDirectory).use { entries ->
                    entries
                        .filter { it.fileName.toString().matches(Regex("[a-f0-9]{64}\\.json")) }
                        .sorted(compareByDescending { Files.getLastModifiedTime(it) })
                        .skip(512)
                        .forEach { Files.deleteIfExists(it) }
                }
            }
            PlaceSearchPage(items)
        }
    }

    override fun close() {
        lock.release()
        channel.close()
    }

    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()): GeocodingService {
            val endpoint =
                URI(
                    env["NONNO_GEOCODING_PROVIDER_URL"]
                        ?: "https://nominatim.openstreetmap.org/search",
                )
            require(
                endpoint.scheme == "https" &&
                    endpoint.host != null &&
                    endpoint.rawQuery == null &&
                    endpoint.fragment == null,
            )
            val userAgent =
                env["NONNO_GEOCODING_USER_AGENT"]
                    ?: "NonnoApp/1.0 (community assistance academic prototype; address search gateway)"
            require(
                userAgent.length >= 12 && !userAgent.contains('\n') && !userAgent.contains('\r'),
            )
            val cacheRoot = Path.of(env["NONNO_GEOCODING_CACHE_DIR"] ?: "build/geocoding-cache")

            val namespace =
                MessageDigest.getInstance("SHA-256")
                    .digest(endpoint.toString().toByteArray())
                    .joinToString("") { "%02x".format(it) }
            val client =
                HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(8))
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build()
            val json = ObjectMapper()
            return GeocodingService(
                cacheRoot.resolve(namespace),
                provider = { query ->
                    withContext(Dispatchers.IO) {
                        val encoded = URLEncoder.encode(query, Charsets.UTF_8)
                        val uri =
                            URI(
                                "$endpoint?q=$encoded&format=jsonv2&limit=5&countrycodes=pe&accept-language=es",
                            )
                        val request =
                            HttpRequest.newBuilder(uri)
                                .timeout(Duration.ofSeconds(12))
                                .header("User-Agent", userAgent)
                                .header("Accept", "application/json")
                                .GET()
                                .build()
                        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
                        if (response.statusCode() != 200 || response.body().length > 1_000_000)
                            throw GeocodingUnavailable()
                        val root = json.readTree(response.body())
                        if (!root.isArray) throw GeocodingUnavailable()
                        root.take(5).map { item ->
                            val lat =
                                item["lat"]?.asText()?.toDoubleOrNull()
                                    ?: throw GeocodingUnavailable()
                            val lon =
                                item["lon"]?.asText()?.toDoubleOrNull()
                                    ?: throw GeocodingUnavailable()
                            val name =
                                item["display_name"]?.asText()?.takeIf { it.isNotBlank() }
                                    ?: throw GeocodingUnavailable()
                            if (
                                !lat.isFinite() ||
                                    lat !in -90.0..90.0 ||
                                    !lon.isFinite() ||
                                    lon !in -180.0..180.0
                            )
                                throw GeocodingUnavailable()
                            PlaceResult(name, lat, lon)
                        }
                    }
                },
            )
        }
    }
}

fun Route.placeSearchRoutes(service: GeocodingService) {
    post("/v1/places/search") {
        val input = call.receive<PlaceSearchInput>()
        try {
            call.respond(service.search(input.query))
        } catch (_: GeocodingUnavailable) {
            call.respond(
                HttpStatusCode.ServiceUnavailable,
                ErrorBody(
                    "GEOCODING_UNAVAILABLE",
                    "Address search unavailable. Choose a point on the map.",
                ),
            )
        }
    }
}
