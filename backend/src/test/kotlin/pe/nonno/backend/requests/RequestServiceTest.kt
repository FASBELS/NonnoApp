package pe.nonno.backend.requests

import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RequestServiceTest {
    private val owner = Actor(UUID.randomUUID(), Role.ELDER)
    private val volunteer = Actor(UUID.randomUUID(), Role.VOLUNTEER)
    private val repository = FakeRequestRepository()
    private val service = RequestService(repository)

    @Test
    fun repeatedCreationReturnsSameRequest() {
        val draft = draft()
        val first = service.create(owner, draft)
        val repeated = service.create(owner, draft)

        assertEquals(first.request.id, repeated.request.id)
        assertEquals(true, first.created)
        assertEquals(false, repeated.created)
        assertEquals(1, repository.size)
        assertFailsWith<RequestError.Conflict> {
            service.create(owner, draft.copy(description = "Otra tarea"))
        }
    }

    @Test
    fun onlyOneVolunteerCanAccept() {
        val id = service.create(owner, draft()).request.id
        val accepted = service.accept(volunteer, id)

        assertEquals(volunteer.id, accepted.volunteerId)
        assertEquals(RequestStatus.ACEPTADA, accepted.status)
        assertFailsWith<RequestError.Conflict> {
            service.accept(Actor(UUID.randomUUID(), Role.VOLUNTEER), id)
        }
    }

    @Test
    fun ownerCanFinishAcceptedRequestOnly() {
        val id = service.create(owner, draft()).request.id
        assertFailsWith<RequestError.Conflict> { service.finish(owner, id) }
        service.accept(volunteer, id)
        assertEquals(RequestStatus.FINALIZADA, service.finish(owner, id).status)
        assertFailsWith<RequestError.Conflict> { service.cancel(owner, id) }
    }

    @Test
    fun ownerCanCancelPendingRequest() {
        val id = service.create(owner, draft()).request.id
        assertEquals(RequestStatus.CANCELADA, service.cancel(owner, id).status)
        assertFailsWith<RequestError.Conflict> { service.accept(volunteer, id) }
    }

    @Test
    fun rolesAndOwnershipAreEnforced() {
        val request = service.create(owner, draft()).request
        val other = Actor(UUID.randomUUID(), Role.ELDER)

        assertFailsWith<RequestError.Forbidden> { service.create(volunteer, draft()) }
        assertFailsWith<RequestError.Forbidden> { service.accept(owner, request.id) }
        assertFailsWith<RequestError.Missing> { service.get(other, request.id) }
        assertFailsWith<RequestError.Missing> { service.cancel(other, request.id) }
    }

    @Test
    fun invalidLocationIsRejected() {
        assertFailsWith<RequestError.Invalid> {
            service.create(owner, draft().copy(latitude = Double.NaN))
        }
        assertEquals(0, repository.size)
    }

    private fun draft() = RequestDraft(
        operationId = UUID.randomUUID(),
        category = "compras",
        description = "Necesito alimentos",
        latitude = -12.0464,
        longitude = -77.0428
    )
}

private class FakeRequestRepository : RequestRepository {
    private val requests = mutableMapOf<UUID, HelpRequest>()
    private val operations = mutableMapOf<Pair<UUID, UUID>, Pair<UUID, String>>()
    val size get() = requests.size

    override fun create(command: NewRequest): CreateOutcome {
        val key = command.ownerId to command.draft.operationId
        operations[key]?.let { (id, hash) ->
            if (hash != command.payloadHash) throw RequestError.Conflict("operation id reused")
            return CreateOutcome(requests.getValue(id), false)
        }
        val now = Instant.now()
        val draft = command.draft
        val request = HelpRequest(
            UUID.randomUUID(), command.ownerId, draft.operationId, draft.category,
            draft.description, draft.latitude, draft.longitude, RequestStatus.PENDIENTE,
            null, now, now
        )
        requests[request.id] = request
        operations[key] = request.id to command.payloadHash
        return CreateOutcome(request, true)
    }

    override fun find(id: UUID) = requests[id]

    override fun listFor(actor: Actor, limit: Int, offset: Long): List<HelpRequest> = requests.values
        .filter { if (actor.role == Role.ELDER) it.ownerId == actor.id else it.volunteerId == actor.id }
        .take(limit)

    override fun eventsAfter(actor: Actor, sequence: Long, limit: Int): List<RequestEvent> = emptyList()

    override fun accept(id: UUID, volunteerId: UUID): HelpRequest? {
        val request = requests[id]?.takeIf { it.status == RequestStatus.PENDIENTE } ?: return null
        return request.copy(status = RequestStatus.ACEPTADA, volunteerId = volunteerId).also {
            requests[id] = it
        }
    }

    override fun changeStatus(
        id: UUID,
        ownerId: UUID,
        allowed: Set<RequestStatus>,
        target: RequestStatus
    ): HelpRequest? {
        val request = requests[id]?.takeIf { it.ownerId == ownerId && it.status in allowed } ?: return null
        return request.copy(status = target).also { requests[id] = it }
    }
}
