package pe.nonno.backend.requests

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID
import pe.nonno.backend.identity.actor

class RequestService(private val repository: RequestRepository) {
    fun create(actor: Actor, draft: RequestDraft): CreateOutcome {
        requireRole(actor, Role.ELDER)
        val category = draft.category.trim()
        val description = draft.description.trim()
        if (category.isBlank() || category.length > 40)
            throw RequestError.Invalid("invalid category")
        if ((description.isBlank() && draft.audioId == null) || description.length > 2000)
            throw RequestError.Invalid("text or audio required")
        if (draft.reference.length > 500) throw RequestError.Invalid("invalid reference")
        if (
            !draft.latitude.isFinite() ||
                draft.latitude !in -90.0..90.0 ||
                !draft.longitude.isFinite() ||
                draft.longitude !in -180.0..180.0
        )
            throw RequestError.Invalid("invalid location")
        val normalized = draft.copy(category = category, description = description)
        return repository.create(NewRequest(actor.id, normalized, hash(normalized)))
    }

    fun get(actor: Actor, id: UUID): HelpRequest {
        val request = repository.find(id) ?: throw RequestError.Missing()
        if (actor.id != request.ownerId && actor.id != request.volunteerId)
            throw RequestError.Missing()
        return request
    }

    fun byOperation(actor: Actor, operationId: UUID): HelpRequest {
        requireRole(actor, Role.ELDER)
        return repository.findByOperation(actor, operationId) ?: throw RequestError.Missing()
    }

    fun list(actor: Actor, limit: Int, offset: Long): List<HelpRequest> {
        if (limit !in 1..50 || offset !in 0..10_000) throw RequestError.Invalid("invalid page")
        return repository.listFor(actor, limit, offset)
    }

    fun eventsAfter(actor: Actor, sequence: Long): List<RequestEvent> {
        if (sequence < 0) throw RequestError.Invalid("invalid event cursor")
        return repository.eventsAfter(actor, sequence, 50)
    }

    fun accept(actor: Actor, id: UUID): HelpRequest {
        requireRole(actor, Role.VOLUNTEER)
        val accepted = repository.accept(id, actor.id)
        if (accepted != null) return accepted
        if (repository.find(id) == null) throw RequestError.Missing()
        throw RequestError.Conflict("request is not pending")
    }

    fun release(actor: Actor, id: UUID) {
        requireRole(actor, Role.VOLUNTEER)
        if (!repository.release(id, actor.id)) throw RequestError.Conflict("assignment unavailable")
    }

    fun cancel(actor: Actor, id: UUID): HelpRequest {
        requireRole(actor, Role.ELDER)
        return repository.changeStatus(
            id,
            actor.id,
            setOf(RequestStatus.PENDIENTE, RequestStatus.ACEPTADA),
            RequestStatus.CANCELADA,
        ) ?: unavailable(actor, id)
    }

    fun finish(actor: Actor, id: UUID): HelpRequest {
        requireRole(actor, Role.ELDER)
        return repository.changeStatus(
            id,
            actor.id,
            setOf(RequestStatus.ACEPTADA),
            RequestStatus.FINALIZADA,
        ) ?: unavailable(actor, id)
    }

    private fun unavailable(actor: Actor, id: UUID): Nothing {
        val request = repository.find(id)
        if (request == null || request.ownerId != actor.id) throw RequestError.Missing()
        throw RequestError.Conflict("request cannot change from ${request.status}")
    }

    private fun requireRole(actor: Actor, role: Role) {
        if (actor.role != role) throw RequestError.Forbidden()
    }

    private fun hash(draft: RequestDraft): String {
        val fields =
            listOf(
                draft.category,
                draft.description,
                draft.latitude.toString(),
                draft.longitude.toString(),
            )

        val metadata =
            if (draft.reference.isEmpty() && !draft.locationConsent && draft.audioId == null)
                emptyList()
            else
                listOf(
                    draft.reference,
                    draft.locationConsent.toString(),
                    draft.audioId?.toString().orEmpty(),
                )
        val payload = (fields + metadata).joinToString("\u0000")
        return MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
