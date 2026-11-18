package pe.nonno.backend.api

import java.time.Instant
import java.util.UUID
import pe.nonno.backend.requests.HelpRequest
import pe.nonno.backend.requests.RequestEvent

data class LocationBody(val latitude: Double, val longitude: Double)

data class CreateRequestBody(
    val operationId: UUID,
    val category: String,
    val description: String,
    val location: LocationBody,
    val reference: String = "",
    val locationConsent: Boolean = false,
    val audioId: UUID? = null,
)

data class RequestBody(
    val id: UUID,
    val operationId: UUID,
    val category: String,
    val description: String,
    val location: LocationBody,
    val status: String,
    val volunteerId: UUID?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val ownerId: UUID,
    val reference: String,
    val locationConsent: Boolean,
    val audioId: UUID?,
)

data class RequestPage(val items: List<RequestBody>, val limit: Int, val offset: Long)

data class ErrorBody(val code: String, val message: String)

data class EventBody(
    val sequence: Long,
    val eventId: UUID,
    val type: String,
    val requestId: UUID,
    val status: String,
    val occurredAt: Instant,
)

fun HelpRequest.toBody() =
    RequestBody(
        id,
        operationId,
        category,
        description,
        LocationBody(latitude, longitude),
        status.name,
        volunteerId,
        createdAt,
        updatedAt,
        ownerId,
        reference,
        locationConsent,
        audioId,
    )

fun RequestEvent.toBody() =
    EventBody(
        sequence,
        id,
        "REQUEST_STATUS_CHANGED",
        requestId,
        status.name,
        occurredAt,
    )
