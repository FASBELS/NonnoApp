package pe.nonno.backend.requests

import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.javatime.timestamp
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.transactions.TransactionManager
import java.time.Instant
import java.util.UUID

private object Requests : Table("requests") {
    val id = uuid("id")
    val ownerId = uuid("owner_id")
    val operationId = uuid("operation_id")
    val payloadHash = text("payload_hash")
    val category = text("category")
    val description = text("description")
    val latitude = double("latitude")
    val longitude = double("longitude")
    val status = enumerationByName<RequestStatus>("status", 16)
    val volunteerId = uuid("volunteer_id").nullable()
    val createdAt = timestamp("created_at")
    val updatedAt = timestamp("updated_at")
    override val primaryKey = PrimaryKey(id)
}

private object RequestEvents : Table("request_events") {
    val sequence = long("sequence").autoIncrement()
    val id = uuid("id")
    val requestId = reference("request_id", Requests.id)
    val status = enumerationByName<RequestStatus>("status", 16)
    val occurredAt = timestamp("occurred_at")
    override val primaryKey = PrimaryKey(sequence)
}

class PostgresRequestRepository(private val database: Database) : RequestRepository {
    override fun create(command: NewRequest): CreateOutcome = transaction(database) {
        val draft = command.draft
        val now = Instant.now()
        val inserted = Requests.insertIgnore {
            it[id] = UUID.randomUUID()
            it[ownerId] = command.ownerId
            it[operationId] = draft.operationId
            it[payloadHash] = command.payloadHash
            it[category] = draft.category
            it[description] = draft.description
            it[latitude] = draft.latitude
            it[longitude] = draft.longitude
            it[status] = RequestStatus.PENDIENTE
            it[createdAt] = now
            it[updatedAt] = now
        }
        val row = Requests.selectAll().where {
            (Requests.ownerId eq command.ownerId) and (Requests.operationId eq draft.operationId)
        }.single()
        if (row[Requests.payloadHash] != command.payloadHash) {
            throw RequestError.Conflict("operation id already used with different data")
        }
        val request = row.toRequest()
        val created = inserted.insertedCount > 0
        if (created) appendEvent(request)
        CreateOutcome(request, created)
    }

    override fun find(id: UUID): HelpRequest? = transaction(database) {
        Requests.selectAll().where { Requests.id eq id }.singleOrNull()?.toRequest()
    }

    override fun listFor(actor: Actor, limit: Int, offset: Long): List<HelpRequest> = transaction(database) {
        val filter = if (actor.role == Role.ELDER) Requests.ownerId eq actor.id
        else Requests.volunteerId eq actor.id
        Requests.selectAll().where { filter }
            .orderBy(Requests.createdAt to SortOrder.DESC, Requests.id to SortOrder.DESC)
            .limit(limit)
            .offset(offset)
            .map { it.toRequest() }
    }

    override fun accept(id: UUID, volunteerId: UUID): HelpRequest? = transaction(database) {
        val changed = Requests.update({
            (Requests.id eq id) and (Requests.status eq RequestStatus.PENDIENTE)
        }) {
            it[status] = RequestStatus.ACEPTADA
            it[Requests.volunteerId] = volunteerId
            it[updatedAt] = Instant.now()
        }
        if (changed == 0) null else Requests.selectAll().where { Requests.id eq id }.single()
            .toRequest().also { appendEvent(it) }
    }

    override fun changeStatus(
        id: UUID,
        ownerId: UUID,
        allowed: Set<RequestStatus>,
        target: RequestStatus
    ): HelpRequest? = transaction(database) {
        val changed = Requests.update({
            (Requests.id eq id) and (Requests.ownerId eq ownerId) and (Requests.status inList allowed.toList())
        }) {
            it[status] = target
            it[updatedAt] = Instant.now()
        }
        if (changed == 0) null else Requests.selectAll().where { Requests.id eq id }.single()
            .toRequest().also { appendEvent(it) }
    }

    override fun eventsAfter(actor: Actor, sequence: Long, limit: Int): List<RequestEvent> = transaction(database) {
        val filter = if (actor.role == Role.ELDER) Requests.ownerId eq actor.id
        else (Requests.volunteerId eq actor.id) and (RequestEvents.status neq RequestStatus.PENDIENTE)
        RequestEvents.innerJoin(Requests).selectAll()
            .where { (RequestEvents.sequence greater sequence) and filter }
            .orderBy(RequestEvents.sequence to SortOrder.ASC)
            .limit(limit)
            .map { it.toEvent() }
    }

    private fun appendEvent(request: HelpRequest) {
        // Keep each participant's event cursor in commit order.
        listOfNotNull(request.ownerId, request.volunteerId)
            .map { it.mostSignificantBits xor it.leastSignificantBits }
            .distinct()
            .sorted()
            .forEach { key ->
                TransactionManager.current().exec("SELECT pg_advisory_xact_lock($key)")
            }
        RequestEvents.insert {
            it[id] = UUID.randomUUID()
            it[requestId] = request.id
            it[status] = request.status
            it[occurredAt] = request.updatedAt
        }
    }

    private fun ResultRow.toEvent() = RequestEvent(
        sequence = this[RequestEvents.sequence],
        id = this[RequestEvents.id],
        requestId = this[RequestEvents.requestId],
        status = this[RequestEvents.status],
        occurredAt = this[RequestEvents.occurredAt]
    )

    private fun ResultRow.toRequest() = HelpRequest(
        id = this[Requests.id],
        ownerId = this[Requests.ownerId],
        operationId = this[Requests.operationId],
        category = this[Requests.category],
        description = this[Requests.description],
        latitude = this[Requests.latitude],
        longitude = this[Requests.longitude],
        status = this[Requests.status],
        volunteerId = this[Requests.volunteerId],
        createdAt = this[Requests.createdAt],
        updatedAt = this[Requests.updatedAt]
    )
}
