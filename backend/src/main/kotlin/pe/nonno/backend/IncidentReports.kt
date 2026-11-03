package pe.nonno.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.util.UUID

data class IncidentReportInput(
    val requestId: String,
    val reason: String,
    val description: String
)

data class IncidentReportCreated(
    val id: String,
    val status: String
)

class IncidentReportService(
    private val connect: () -> Connection
) {
    fun create(
        reporterId: UUID,
        input: IncidentReportInput
    ): IncidentReportCreated {
        val requestId = runCatching {
            UUID.fromString(input.requestId)
        }.getOrNull() ?: throw AuthProblem(400, "INVALID_REQUEST_ID")

        val description = input.description.trim()
        val allowedReasons = setOf("SAFETY", "MISCONDUCT", "OTHER")

        if (input.reason !in allowedReasons ||
            description.length !in 1..2000
        ) {
            throw AuthProblem(400, "INVALID_INCIDENT_REPORT")
        }

        return connect().use { db ->
            db.autoCommit = false

            try {
                // Solo los participantes pueden reportar esta solicitud.
                val allowed = db.prepareStatement(
                    """
                    SELECT id
                    FROM requests
                    WHERE id = ?
                      AND (owner_id = ? OR volunteer_id = ?)
                    FOR SHARE
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, requestId)
                    statement.setObject(2, reporterId)
                    statement.setObject(3, reporterId)

                    statement.executeQuery().use { result ->
                        result.next()
                    }
                }

                if (!allowed) {
                    throw AuthProblem(403, "INCIDENT_REPORT_NOT_ALLOWED")
                }

                val reportId = UUID.randomUUID()

                db.prepareStatement(
                    """
                    INSERT INTO incident_reports (
                        id,
                        reporter_id,
                        request_id,
                        reason,
                        description
                    )
                    VALUES (?, ?, ?, ?, ?)
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, reportId)
                    statement.setObject(2, reporterId)
                    statement.setObject(3, requestId)
                    statement.setString(4, input.reason)
                    statement.setString(5, description)
                    statement.executeUpdate()
                }

                db.commit()

                IncidentReportCreated(
                    id = reportId.toString(),
                    status = "OPEN"
                )
            } catch (error: Exception) {
                db.rollback()
                throw error
            }
        }
    }
}

fun Route.incidentReportRoutes(service: IncidentReportService) {
    authenticate("nonno-jwt") {
        post("/v1/incident-reports") {
            // La identidad proviene de la sesión, no del formulario.
            val reporterId = call.actor().id
            val input = call.receive<IncidentReportInput>()

            val created = withContext(Dispatchers.IO) {
                service.create(reporterId, input)
            }

            call.respond(HttpStatusCode.Created, created)
        }
    }
}