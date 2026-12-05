package pe.nonno.backend

import com.example.nonno.files.PrivateFileService
import com.example.nonno.files.PrivateFileStorage
import com.example.nonno.files.privateFileRoutes
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.SerializationFeature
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
import io.ktor.server.plugins.callid.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import java.nio.file.Path
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.*
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.slf4j.event.Level
import pe.nonno.backend.api.ErrorBody
import pe.nonno.backend.config.JwtSettings
import pe.nonno.backend.config.ServerConfig
import pe.nonno.backend.files.PostgresFileRepository
import pe.nonno.backend.geocoding.GeocodingService
import pe.nonno.backend.geocoding.placeSearchRoutes
import pe.nonno.backend.identity.AuthProblem
import pe.nonno.backend.identity.IdentityService
import pe.nonno.backend.identity.configureJwt
import pe.nonno.backend.identity.identityRoutes
import pe.nonno.backend.notifications.FcmSender
import pe.nonno.backend.notifications.NotificationService
import pe.nonno.backend.notifications.notificationRoutes
import pe.nonno.backend.emergency.EmergencyService
import pe.nonno.backend.emergency.emergencyRoutes
import pe.nonno.backend.requests.PostgresRequestRepository
import pe.nonno.backend.requests.RequestError
import pe.nonno.backend.requests.RequestService
import pe.nonno.backend.requests.api.adultRequestRoutes
import pe.nonno.backend.requests.api.requestEventRoute
import pe.nonno.backend.requests.api.requestRoutes
import pe.nonno.backend.volunteers.JdbcVolunteerRepository
import pe.nonno.backend.volunteers.VolunteerService
import pe.nonno.backend.volunteers.volunteerRoutes

data class AppComponents(
    val databaseReady: () -> Boolean,
    val requestService: RequestService,
    val jwt: JwtSettings,
    val volunteerService: VolunteerService? = null,
    val geocodingService: GeocodingService? = null,
    val identityService: IdentityService? = null,
    val fileService: PrivateFileService? = null,
    val notificationService: NotificationService? = null,
    val emergencyService: EmergencyService? = null,
)

fun main(args: Array<String>) {
    require(args.isEmpty() || args.contentEquals(arrayOf("--migrate-only"))) {
        "Use --migrate-only or start without arguments"
    }
    val config = ServerConfig.fromEnvironment()
    val dataSource =
        HikariDataSource(
            HikariConfig().apply {
                jdbcUrl = config.databaseUrl
                username = config.databaseUser
                password = config.databasePassword
                maximumPoolSize = 10
                connectionTimeout = 5_000
                poolName = "nonno-postgres"
                addDataSourceProperty("tcpKeepAlive", "true")
            },
        )
    var geocoding: GeocodingService? = null
    var notificationScope: CoroutineScope? = null
    try {
        val database = Database.connect(dataSource)
        val flyway =
            Flyway.configure().dataSource(dataSource).locations(config.migrationLocation).load()
        require(flyway.info().all().isNotEmpty()) { "No database migrations found" }
        flyway.migrate()
        if (args.isNotEmpty()) return
        geocoding = GeocodingService.fromEnvironment()
        val files = PostgresFileRepository { dataSource.connection }
        val identity = IdentityService({ dataSource.connection }, config.jwt)
        val notifications =
            NotificationService(
                { dataSource.connection },
                System.getenv("NONNO_PUSH_ENCRYPTION_KEY")?.takeIf { it.isNotBlank() }
                    ?: config.jwt.secret,
                FcmSender.fromEnvironment(),
            )
        val emergency = EmergencyService(
            { dataSource.connection },
            System.getenv("NONNO_EMERGENCY_KEY")?.takeIf { it.isNotBlank() } ?: config.jwt.secret,
            notifications,
        )
        val requestRepository = PostgresRequestRepository(database)
        notificationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        notificationScope!!.launch {
            while (isActive) {
                try { requestRepository.expirePending() }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { org.slf4j.LoggerFactory.getLogger("NonnoRequests").warn("Request expiry deferred") }
                delay(15_000)
            }
        }
        if (notifications.sender != null) {
            notificationScope =
                notificationScope!!.also { scope ->
                    scope.launch {
                        while (isActive) {
                            try {
                                if (!emergency.dispatchOne() && !emergency.dispatchContact()) delay(500)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                delay(1_000)
                            }
                        }
                    }
                    scope.launch {
                        while (isActive) {
                            try {
                                if (!notifications.dispatchOne()) delay(1_000)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                org.slf4j.LoggerFactory.getLogger("NonnoPush")
                                    .warn("Notification dispatch deferred")
                                delay(5_000)
                            }
                        }
                    }
                }
        }
        val components =
            AppComponents(
                databaseReady = {
                    runCatching { dataSource.connection.use { it.isValid(2) } }.getOrDefault(false)
                },
                requestService = RequestService(requestRepository),
                jwt = config.jwt,
                volunteerService =
                    VolunteerService(JdbcVolunteerRepository { dataSource.connection }),
                geocodingService = geocoding,
                identityService = identity,
                fileService =
                    PrivateFileService(
                        files,
                        PrivateFileStorage(
                            Path.of(
                                System.getenv("NONNO_PRIVATE_FILES_DIR") ?: "./private-files",
                            ),
                        ),
                        files::allowedReader,
                    ),
                notificationService = notifications,
                emergencyService = emergency,
            )
        embeddedServer(Netty, host = config.host, port = config.port) {
                module(components)
            }
            .start(wait = true)
    } finally {
        notificationScope?.cancel()
        geocoding?.close()
        dataSource.close()
    }
}

fun Application.module(components: AppComponents) {
    install(CallId) {
        header("X-Request-ID")
        generate { UUID.randomUUID().toString() }
        verify { it.matches(Regex("[A-Za-z0-9_-]{1,64}")) }
    }
    install(CallLogging) {
        level = Level.INFO

        format { call ->
            "trace=${call.callId} method=${call.request.httpMethod.value} path=${call.request.path()} status=${call.response.status()?.value}"
        }
    }
    install(ContentNegotiation) {
        jackson {
            registerModule(JavaTimeModule())
            disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
        }
    }
    install(StatusPages) {
        exception<AuthProblem> { call, error ->
            call.respond(
                HttpStatusCode.fromValue(error.status),
                ErrorBody(error.code, "No se pudo completar la operación de cuenta"),
            )
        }
        exception<RequestError> { call, error ->
            val status =
                when (error) {
                    is RequestError.Invalid -> HttpStatusCode.BadRequest
                    is RequestError.Forbidden -> HttpStatusCode.Forbidden
                    is RequestError.Missing -> HttpStatusCode.NotFound
                    is RequestError.Conflict -> HttpStatusCode.Conflict
                }
            val code =
                when (error) {
                    is RequestError.Invalid -> "INVALID_REQUEST"
                    is RequestError.Forbidden -> "FORBIDDEN"
                    is RequestError.Missing -> "REQUEST_NOT_FOUND"
                    is RequestError.Conflict -> "REQUEST_CONFLICT"
                }
            call.respond(status, ErrorBody(code, error.message ?: "Request failed"))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorBody("INVALID_REQUEST", "Invalid request body"),
            )
        }
    }
    install(WebSockets) {
        pingPeriod = 20.seconds
        timeout = 40.seconds
    }
    configureJwt(components.jwt, components.identityService)
    routing {
        healthRoutes(components.databaseReady)
        components.identityService?.let { identityRoutes(it) }
        components.fileService?.let { privateFileRoutes(it, "nonno-jwt") }
        authenticate("nonno-jwt") {
            requestRoutes(components.requestService)
            adultRequestRoutes(components.requestService)
            requestEventRoute(components.requestService, components.identityService)
            components.volunteerService?.let { volunteerRoutes(it) }
            components.geocodingService?.let { placeSearchRoutes(it) }
            components.notificationService?.let { notificationRoutes(it) }
            components.emergencyService?.let { emergencyRoutes(it) }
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
