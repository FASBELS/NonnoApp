package pe.nonno.backend.requests

import java.util.UUID
import pe.nonno.backend.identity.actor

interface RequestRepository {
    fun create(command: NewRequest): CreateOutcome

    fun find(id: UUID): HelpRequest?

    fun findByOperation(actor: Actor, operationId: UUID): HelpRequest? =
        listFor(actor, 50, 0).firstOrNull { it.operationId == operationId }

    fun listFor(actor: Actor, limit: Int, offset: Long): List<HelpRequest>

    fun accept(id: UUID, volunteerId: UUID): HelpRequest?

    fun release(id: UUID, volunteerId: UUID): Boolean

    fun changeStatus(
        id: UUID,
        ownerId: UUID,
        allowed: Set<RequestStatus>,
        target: RequestStatus,
    ): HelpRequest?

    fun eventsAfter(actor: Actor, sequence: Long, limit: Int): List<RequestEvent>
}
