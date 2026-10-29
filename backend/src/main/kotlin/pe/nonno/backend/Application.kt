package pe.nonno.backend

import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.authenticate
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import pe.nonno.backend.requests.PostgresRequestRepository
import pe.nonno.backend.requests.RequestError
import pe.nonno.backend.requests.RequestService
import kotlin.time.Duration.Companion.seconds

data class AppComponents(
    val databaseReady: () -> Boolean,
    val requestService: RequestService,
    val jwt: JwtSettings,
    val volunteerService: VolunteerService? = null,
    val geocodingService: GeocodingService? = null
)

fun main(args: Array<String>) {
    require(args.isEmpty() || args.contentEquals(arrayOf("--migrate-only"))) {
        "Use --migrate-only or start without arguments"
    }
    val config = ServerConfig.fromEnvironment()
    val dataSource = HikariDataSource(HikariConfig().apply {
        jdbcUrl = config.databaseUrl
        username = config.databaseUser
        password = config.databasePassword
        maximumPoolSize = 10
        connectionTimeout = 5_000
        poolName = "nonno-postgres"
        addDataSourceProperty("tcpKeepAlive", "true")
    })
    var geocoding: GeocodingService? = null
    try {
        val database = Database.connect(dataSource)
        val flyway = Flyway.configure().dataSource(dataSource)
            .locations(config.migrationLocation).load()
        require(flyway.info().all().isNotEmpty()) { "No database migrations found" }
        flyway.migrate()
        if (args.isNotEmpty()) return
        geocoding = GeocodingService.fromEnvironment()
        val components = AppComponents(
            databaseReady = {
                runCatching { dataSource.connection.use { it.isValid(2) } }.getOrDefault(false)
            },
            requestService = RequestService(PostgresRequestRepository(database)),
            jwt = config.jwt,
            volunteerService = VolunteerService(JdbcVolunteerRepository { dataSource.connection }),
            geocodingService = geocoding
        )
        embeddedServer(Netty, host = config.host, port = config.port) {
            module(components)
        }.start(wait = true)
    } finally {
        geocoding?.close()
        dataSource.close()
    }
}

fun Application.module(components: AppComponents) {
    install(ContentNegotiation) {
        jackson {
            registerModule(JavaTimeModule())
            disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
        }
    }
    install(StatusPages) {
        exception<RequestError> { call, error ->
            val status = when (error) {
                is RequestError.Invalid -> HttpStatusCode.BadRequest
                is RequestError.Forbidden -> HttpStatusCode.Forbidden
                is RequestError.Missing -> HttpStatusCode.NotFound
                is RequestError.Conflict -> HttpStatusCode.Conflict
            }
            val code = when (error) {
                is RequestError.Invalid -> "INVALID_REQUEST"
                is RequestError.Forbidden -> "FORBIDDEN"
                is RequestError.Missing -> "REQUEST_NOT_FOUND"
                is RequestError.Conflict -> "REQUEST_CONFLICT"
            }
            call.respond(status, ErrorBody(code, error.message ?: "Request failed"))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorBody("INVALID_REQUEST", "Invalid request body"))
        }
    }
    install(WebSockets) {
        pingPeriod = 20.seconds
        timeout = 40.seconds
    }
    configureJwt(components.jwt)
    routing {
        healthRoutes(components.databaseReady)
        authenticate("nonno-jwt") {
            requestRoutes(components.requestService)
            requestEventRoute(components.requestService)
            components.volunteerService?.let { volunteerRoutes(it) }
            components.geocodingService?.let { placeSearchRoutes(it) }
        }
    }
}

fun Application.module(databaseReady: () -> Boolean) {
    routing { healthRoutes(databaseReady) }
}

private fun Route.healthRoutes(databaseReady: () -> Boolean) {
    get("/health/live") { call.respondText("ok") }
    get("/health/ready") {
        if (databaseReady()) call.respondText("ready")
        else call.respondText("database unavailable", status = HttpStatusCode.ServiceUnavailable)
    }
}
