package pe.nonno.backend.requests

import java.time.Instant
import java.util.UUID
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.SqlExpressionBuilder.neq
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.javatime.timestamp
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import pe.nonno.backend.identity.actor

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
    val reference = text("reference")
    val locationConsent = bool("location_consent")
    override val primaryKey = PrimaryKey(id)
}

private object VoiceNotes : Table("request_voice_notes") {
    val requestId = uuid("request_id")
    val ownerId = uuid("owner_id")
    val fileId = uuid("file_id")
}

private object Media : Table("private_files") {
    val id = uuid("id")
    val ownerId = uuid("owner_id")
    val kind = text("kind")
    val status = text("status")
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
    override fun create(command: NewRequest): CreateOutcome =
        transaction(database) {
            val draft = command.draft
            draft.audioId?.let { audio ->
                if (
                    Media.selectAll()
                        .where {
                            (Media.id eq audio) and
                                (Media.ownerId eq command.ownerId) and
                                (Media.kind eq "VOICE_NOTE") and
                                (Media.status eq "READY")
                        }
                        .forUpdate()
                        .singleOrNull() == null
                )
                    throw RequestError.Invalid("invalid owned audio")
            }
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
                it[reference] = draft.reference
                it[locationConsent] = draft.locationConsent
            }
            val row =
                Requests.selectAll()
                    .where {
                        (Requests.ownerId eq command.ownerId) and
                            (Requests.operationId eq draft.operationId)
                    }
                    .single()
            if (row[Requests.payloadHash] != command.payloadHash) {
                throw RequestError.Conflict("operation id already used with different data")
            }
            val created = inserted.insertedCount > 0
            if (created && draft.locationConsent)
                TransactionManager.current()
                    .exec(
                        """
            INSERT INTO user_consents(user_id,purpose,document_version)
            SELECT '${command.ownerId}','LOCATION_SHARING','1'
            WHERE NOT EXISTS(SELECT 1 FROM user_consents WHERE user_id='${command.ownerId}'
                AND purpose='LOCATION_SHARING' AND revoked_at IS NULL)
        """
                            .trimIndent(),
                    )
            if (created && draft.audioId != null) {

                val used =
                    VoiceNotes.selectAll()
                        .where { VoiceNotes.fileId eq draft.audioId }
                        .singleOrNull()
                if (used != null) throw RequestError.Conflict("audio already linked")
                VoiceNotes.insert {
                    it[requestId] = row[Requests.id]
                    it[ownerId] = command.ownerId
                    it[fileId] = draft.audioId
                }
            }
            val request = row.toRequest()
            if (created) appendEvent(request)
            CreateOutcome(request, created)
        }

    override fun find(id: UUID): HelpRequest? =
        transaction(database) {
            Requests.selectAll().where { Requests.id eq id }.singleOrNull()?.toRequest()
        }

    override fun findByOperation(actor: Actor, operationId: UUID): HelpRequest? =
        transaction(database) {
            Requests.selectAll()
                .where { (Requests.ownerId eq actor.id) and (Requests.operationId eq operationId) }
                .singleOrNull()
                ?.toRequest()
        }

    override fun listFor(actor: Actor, limit: Int, offset: Long): List<HelpRequest> =
        transaction(database) {
            val filter =
                if (actor.role == Role.ELDER) Requests.ownerId eq actor.id
                else Requests.volunteerId eq actor.id
            Requests.selectAll()
                .where { filter }
                .orderBy(Requests.createdAt to SortOrder.DESC, Requests.id to SortOrder.DESC)
                .limit(limit)
                .offset(offset)
                .map { it.toRequest() }
        }

    fun expirePending(): Int = transaction(database) {
        val cutoff = Instant.now().minusSeconds(7200)
        val expired = Requests.selectAll().where {
            (Requests.status eq RequestStatus.PENDIENTE) and (Requests.updatedAt lessEq cutoff)
        }.limit(100).map { it[Requests.id] }
        var count = 0
        expired.forEach { id ->
            val changed = Requests.update({
                (Requests.id eq id) and (Requests.status eq RequestStatus.PENDIENTE) and (Requests.updatedAt lessEq cutoff)
            }) { it[status] = RequestStatus.CANCELADA; it[updatedAt] = Instant.now() }
            if (changed > 0) {
                val request = Requests.selectAll().where { Requests.id eq id }.single().toRequest()
                // An undelivered invitation must not outlive the request it describes.
                TransactionManager.current().exec(
                    """UPDATE notification_jobs SET status='CANCELLED'
                    WHERE request_id='${request.id}' AND status='PENDING'
                      AND kind IN ('NEARBY_REQUEST','REQUEST_CREATED')""",
                )
                appendEvent(request, "REQUEST_EXPIRED")
                count++
            }
        }
        count
    }

    override fun accept(id: UUID, volunteerId: UUID): HelpRequest? =
        transaction(database) {
            val changed =
                Requests.update(
                    {
                        (Requests.id eq id) and (Requests.status eq RequestStatus.PENDIENTE) and (Requests.updatedAt greater Instant.now().minusSeconds(7200))
                    },
                ) {
                    it[status] = RequestStatus.ACEPTADA
                    it[Requests.volunteerId] = volunteerId
                    it[updatedAt] = Instant.now()
                }
            if (changed == 0) null
            else
                Requests.selectAll()
                    .where { Requests.id eq id }
                    .single()
                    .toRequest()
                    .also { appendEvent(it) }
        }

    override fun release(id: UUID, volunteerId: UUID): Boolean = transaction(database) {
        val changed = Requests.update({
            (Requests.id eq id) and (Requests.volunteerId eq volunteerId) and
                (Requests.status eq RequestStatus.ACEPTADA)
        }) {
            it[status] = RequestStatus.PENDIENTE
            it[Requests.volunteerId] = null
            it[updatedAt] = Instant.now()
        }
        if (changed == 0) return@transaction false
        exec("""UPDATE notification_jobs SET status='CANCELLED'
            WHERE request_id='$id' AND status='PENDING' AND kind IN ('REQUEST_ACCEPTED','NEARBY_REQUEST','REQUEST_CREATED')""")
        val reopened = Requests.selectAll().where { Requests.id eq id }.single().toRequest()
        appendEvent(reopened, "VOLUNTEER_CANCELLED")
        true
    }

    override fun changeStatus(
        id: UUID,
        ownerId: UUID,
        allowed: Set<RequestStatus>,
        target: RequestStatus,
    ): HelpRequest? =
        transaction(database) {
            val changed =
                Requests.update(
                    {
                        (Requests.id eq id) and
                            (Requests.ownerId eq ownerId) and
                            (Requests.status inList allowed.toList())
                    },
                ) {
                    it[status] = target
                    it[updatedAt] = Instant.now()
                }
            if (changed == 0) null
            else
                Requests.selectAll()
                    .where { Requests.id eq id }
                    .single()
                    .toRequest()
                    .also { appendEvent(it) }
        }

    override fun eventsAfter(actor: Actor, sequence: Long, limit: Int): List<RequestEvent> =
        transaction(database) {
            val filter =
                if (actor.role == Role.ELDER) Requests.ownerId eq actor.id
                else
                    (Requests.volunteerId eq actor.id) and
                        (RequestEvents.status neq RequestStatus.PENDIENTE)
            RequestEvents.innerJoin(Requests)
                .selectAll()
                .where { (RequestEvents.sequence greater sequence) and filter }
                .orderBy(RequestEvents.sequence to SortOrder.ASC)
                .limit(limit)
                .map { it.toEvent() }
        }

    private fun appendEvent(request: HelpRequest, kindOverride: String? = null) {

        listOfNotNull(request.ownerId, request.volunteerId)
            .map { it.mostSignificantBits xor it.leastSignificantBits }
            .distinct()
            .sorted()
            .forEach { key ->
                TransactionManager.current().exec("SELECT pg_advisory_xact_lock($key)")
            }
        val inserted = RequestEvents.insert {
            it[id] = UUID.randomUUID()
            it[requestId] = request.id
            it[status] = request.status
            it[occurredAt] = request.updatedAt
        }
        val sequence = inserted[RequestEvents.sequence]
        val kind = kindOverride ?:
            when (request.status) {
                RequestStatus.PENDIENTE -> "NEARBY_REQUEST"
                RequestStatus.ACEPTADA -> "REQUEST_ACCEPTED"
                RequestStatus.CANCELADA -> "REQUEST_CANCELLED"
                RequestStatus.FINALIZADA -> "REQUEST_FINISHED"
            }

        listOfNotNull(request.ownerId, request.volunteerId).distinct().forEach { recipient ->
            TransactionManager.current()
                .exec(
                    """
                INSERT INTO notification_jobs(recipient_id,request_id,event_sequence,kind,dedupe_key)
                VALUES ('$recipient','${request.id}',$sequence,'${if (kind == "NEARBY_REQUEST") "REQUEST_CREATED" else kind}','event:$sequence:$recipient')
                ON CONFLICT (dedupe_key) DO NOTHING
            """
                        .trimIndent(),
                )
        }
        if (request.status == RequestStatus.PENDIENTE && request.locationConsent)
            TransactionManager.current()
                .exec(
                    """
            INSERT INTO notification_jobs(recipient_id,request_id,event_sequence,kind,dedupe_key)
            SELECT l.volunteer_id,'${request.id}',$sequence,'NEARBY_REQUEST','event:$sequence:'||l.volunteer_id::text
            FROM volunteer_locations l JOIN volunteer_profiles p ON p.user_id=l.volunteer_id
            WHERE l.expires_at>now() AND p.availability='AVAILABLE'
              AND EXISTS(SELECT 1 FROM user_consents c WHERE c.user_id=l.volunteer_id AND c.purpose='LOCATION_SHARING' AND c.revoked_at IS NULL)
              AND 6371.0088*2*asin(sqrt(least(1.0,greatest(0.0,
                power(sin(radians(l.latitude-(${request.latitude}))/2),2)+cos(radians(l.latitude))*cos(radians(${request.latitude}))*
                power(sin(radians(l.longitude-(${request.longitude}))/2),2)))))<=p.service_radius_km
            ON CONFLICT(dedupe_key) DO NOTHING
        """
                        .trimIndent(),
                )
    }

    private fun ResultRow.toEvent() =
        RequestEvent(
            sequence = this[RequestEvents.sequence],
            id = this[RequestEvents.id],
            requestId = this[RequestEvents.requestId],
            status = this[RequestEvents.status],
            occurredAt = this[RequestEvents.occurredAt],
        )

    private fun ResultRow.toRequest() =
        HelpRequest(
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
            updatedAt = this[Requests.updatedAt],
            reference = this[Requests.reference],
            locationConsent = this[Requests.locationConsent],
            audioId =
                VoiceNotes.selectAll()
                    .where { VoiceNotes.requestId eq this@toRequest[Requests.id] }
                    .singleOrNull()
                    ?.get(VoiceNotes.fileId),
        )
}
