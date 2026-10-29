package pe.nonno.backend.requests

import java.util.UUID

interface RequestRepository {
    fun create(command: NewRequest): CreateOutcome
    fun find(id: UUID): HelpRequest?
    fun listFor(actor: Actor, limit: Int, offset: Long): List<HelpRequest>
    fun accept(id: UUID, volunteerId: UUID): HelpRequest?
    fun changeStatus(id: UUID, ownerId: UUID, allowed: Set<RequestStatus>, target: RequestStatus): HelpRequest?
    fun eventsAfter(actor: Actor, sequence: Long, limit: Int): List<RequestEvent>
}
