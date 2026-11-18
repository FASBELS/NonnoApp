package pe.nonno.backend.requests

import java.time.Instant
import java.util.UUID

enum class Role {
    ELDER,
    VOLUNTEER,
}

enum class RequestStatus {
    PENDIENTE,
    ACEPTADA,
    FINALIZADA,
    CANCELADA,
}

data class Actor(val id: UUID, val role: Role)

data class RequestDraft(
    val operationId: UUID,
    val category: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val reference: String = "",
    val locationConsent: Boolean = false,
    val audioId: UUID? = null,
)

data class HelpRequest(
    val id: UUID,
    val ownerId: UUID,
    val operationId: UUID,
    val category: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val status: RequestStatus,
    val volunteerId: UUID?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val reference: String = "",
    val locationConsent: Boolean = false,
    val audioId: UUID? = null,
)

data class NewRequest(val ownerId: UUID, val draft: RequestDraft, val payloadHash: String)

data class CreateOutcome(val request: HelpRequest, val created: Boolean)

data class RequestEvent(
    val sequence: Long,
    val id: UUID,
    val requestId: UUID,
    val status: RequestStatus,
    val occurredAt: Instant,
)

sealed class RequestError(message: String) : RuntimeException(message) {
    class Invalid(message: String) : RequestError(message)

    class Forbidden : RequestError("operation not allowed")

    class Missing : RequestError("request not found")

    class Conflict(message: String) : RequestError(message)
}
