package pe.nonno.backend.emergency

import java.security.MessageDigest
import java.sql.Connection
import java.sql.ResultSet
import java.sql.SQLException
import java.util.Base64
import java.util.Locale
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import pe.nonno.backend.identity.AuthProblem
import pe.nonno.backend.notifications.NotificationService
import pe.nonno.backend.requests.Actor
import pe.nonno.backend.requests.Role

data class EmergencyIdentity(val dni: String, val phone: String? = null)
data class LinkRequest(val elderDni: String, val volunteerDni: String, val phone: String)
data class LinkCode(val challengeId: UUID, val code: String)
data class LinkChallenge(val id: UUID)
data class EmergencyContact(val id: UUID, val name: String, val phone: String?)
data class EmergencyContacts(
    val identityRegistered: Boolean,
    val contacts: List<EmergencyContact>,
    val primaryId: UUID?,
    val settings: EmergencySettings?,
    val pending: List<PendingContact> = emptyList(),
)
data class PendingContact(val id: UUID, val name: String, val expiresAt: String?)
data class RevealedContactCode(val code: String, val expiresAt: String)

data class EmergencySettings(val message: String, val address: String)
data class AlertRequest(val id: UUID, val latitude: Double? = null, val longitude: Double? = null)
data class EmergencyAlertStatus(val recipients: Int, val received: Int, val receivedIds: List<UUID>)
data class SentAlertContact(val name: String, val received: Boolean, val confirmed: Boolean)
data class SentEmergencyAlert(val id: UUID, val time: Long, val contacts: List<SentAlertContact>)
data class ReceivedEmergencyAlert(
    val id: UUID, val elderId: UUID, val name: String, val time: Long,
    val phone: String?, val message: String?, val address: String?,
    val latitude: Double?, val longitude: Double?, val confirmed: Boolean,
)

class EmergencyService(
    private val connect: () -> Connection,
    secret: String,
    private val notifications: NotificationService,
) {
    fun sentAlerts(actor: Actor): List<SentEmergencyAlert> {
        requireRole(actor, Role.ELDER)
        return connect().use { db ->
            db.query(
                """SELECT a.id,a.created_at,u.display_name,r.received_at,r.confirmed_at
                FROM (SELECT id,created_at FROM emergency_alerts WHERE elder_id=?
                    ORDER BY created_at DESC,id DESC LIMIT 100) a
                LEFT JOIN emergency_alert_recipients r ON r.alert_id=a.id
                LEFT JOIN users u ON u.id=r.volunteer_id
                ORDER BY a.created_at DESC,a.id DESC,u.display_name""", actor.id,
            ) { rows ->
                val result = linkedMapOf<UUID, SentEmergencyAlert>()
                while (rows.next()) {
                    val id = rows.getObject(1, UUID::class.java)
                    val alert = result.getOrPut(id) { SentEmergencyAlert(id, rows.getTimestamp(2).time, emptyList()) }
                    rows.getString(3)?.let { name ->
                        result[id] = alert.copy(contacts = alert.contacts + SentAlertContact(
                            name, rows.getTimestamp(4) != null, rows.getTimestamp(5) != null,
                        ))
                    }
                }
                result.values.toList()
            }
        }
    }
    fun inbox(actor: Actor): List<ReceivedEmergencyAlert> {
        requireRole(actor, Role.VOLUNTEER)
        return connect().use { db ->
            db.query(
                """SELECT a.id,a.elder_id,u.display_name,a.created_at,u.phone_e164,s.message,s.address,
                    a.latitude,a.longitude,(r.confirmed_at IS NOT NULL)
                FROM emergency_alert_recipients r
                JOIN emergency_alerts a ON a.id=r.alert_id
                JOIN emergency_links l ON l.elder_id=a.elder_id AND l.volunteer_id=r.volunteer_id
                JOIN users u ON u.id=a.elder_id AND u.status='ACTIVE'
                LEFT JOIN emergency_settings s ON s.elder_id=a.elder_id
                WHERE r.volunteer_id=? AND a.created_at>now()-interval '1 hour'
                ORDER BY a.created_at DESC,a.id DESC LIMIT 100""", actor.id,
            ) { rows -> buildList {
                while (rows.next()) add(ReceivedEmergencyAlert(
                    rows.getObject(1, UUID::class.java), rows.getObject(2, UUID::class.java),
                    rows.getString(3), rows.getTimestamp(4).time, rows.getString(5),
                    rows.getString(6), rows.getString(7), rows.getObject(8)?.let { rows.getDouble(8) },
                    rows.getObject(9)?.let { rows.getDouble(9) }, rows.getBoolean(10),
                ))
            } }
        }
    }
    private val key = SecretKeySpec(secret.toByteArray(), "HmacSHA256")

    private fun digest(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(
            Mac.getInstance("HmacSHA256").apply { init(key) }.doFinal(value.toByteArray()),
        )

    private fun dniKey(dni: String): String {
        if (!dni.matches(Regex("[0-9]{8}"))) throw AuthProblem(400, "INVALID_DNI")
        return digest("emergency-dni:$dni")
    }

    fun registerIdentity(actor: Actor, input: EmergencyIdentity) {
        val dni = dniKey(input.dni)
        val phone = input.phone?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizePhone)
        try {
            transaction { db ->
                if (phone != null) db.update(
                    "UPDATE users SET phone_e164=? WHERE id=? AND phone_e164 IS NULL",
                    phone, actor.id,
                )
                val saved = db.update(
                    """INSERT INTO emergency_identities(user_id,dni_key)
                    SELECT id,? FROM users WHERE id=? AND phone_e164 IS NOT NULL
                    ON CONFLICT(user_id) DO UPDATE SET dni_key=excluded.dni_key
                    WHERE emergency_identities.dni_key=excluded.dni_key""",
                    dni, actor.id,
                )
                if (saved == 0) throw AuthProblem(409, "IDENTITY_UNAVAILABLE")
            }
        } catch (e: SQLException) {
            if (e.sqlState == "23505") throw AuthProblem(409, "IDENTITY_UNAVAILABLE")
            throw e
        }
    }

    fun roster(actor: Actor): EmergencyContacts = connect().use { db ->
        val ownColumn = if (actor.role == Role.ELDER) "elder_id" else "volunteer_id"
        val otherColumn = if (actor.role == Role.ELDER) "volunteer_id" else "elder_id"
        val registered = db.query("SELECT 1 FROM emergency_identities WHERE user_id=?", actor.id) { it.next() }
        val people = db.query(
            """SELECT u.id,u.display_name,u.phone_e164 FROM emergency_links l
            JOIN users u ON u.id=l.$otherColumn AND u.status='ACTIVE'
            WHERE l.$ownColumn=? ORDER BY u.display_name,u.id""",
            actor.id,
        ) { rows ->
            buildList {
                while (rows.next()) add(
                    EmergencyContact(
                        rows.getObject(1, UUID::class.java),
                        rows.getString(2),
                        if (actor.role == Role.ELDER) rows.getString(3) else null,
                    ),
                )
            }
        }
        val primary = if (actor.role == Role.ELDER) {
            db.query("SELECT volunteer_id FROM emergency_primary_contacts WHERE elder_id=?", actor.id) {
                if (it.next()) it.getObject(1, UUID::class.java) else null
            }?.takeIf { id -> people.any { it.id == id } }
        } else null
        val settings = if (actor.role == Role.ELDER) {
            db.query("SELECT message,address FROM emergency_settings WHERE elder_id=?", actor.id) {
                if (it.next()) EmergencySettings(it.getString(1), it.getString(2)) else null
            }
        } else null
        val pending = db.query(
            """SELECT c.id,u.display_name,c.sent_at FROM emergency_challenges c
            JOIN users u ON u.id=c.$otherColumn AND u.status='ACTIVE'
            WHERE c.$ownColumn=? AND c.used_at IS NULL AND c.rejected_at IS NULL
            AND c.attempts<5 AND c.created_at>now()-interval '7 days'
            ORDER BY c.created_at DESC""", actor.id,
        ) { rows -> buildList { while (rows.next()) add(PendingContact(
            rows.getObject(1, UUID::class.java), rows.getString(2),
            rows.getTimestamp(3)?.toInstant()?.plusSeconds(600)?.toString(),
        )) } }
        EmergencyContacts(registered, people, primary, settings, pending)
    }

    fun saveSettings(actor: Actor, input: EmergencySettings) {
        requireRole(actor, Role.ELDER)
        val message = input.message.trim()
        val address = input.address.trim()
        if (message.length > 320 || address.length > 220)
            throw AuthProblem(400, "INVALID_EMERGENCY_SETTINGS")
        connect().use { db ->
            db.update(
                """INSERT INTO emergency_settings(elder_id,message,address) VALUES (?,?,?)
                ON CONFLICT(elder_id) DO UPDATE SET message=excluded.message,address=excluded.address""",
                actor.id, message, address,
            )
        }
    }

    fun challenge(actor: Actor, input: LinkRequest): LinkChallenge {
        requireRole(actor, Role.VOLUNTEER)
        val volunteerDni = dniKey(input.volunteerDni)
        val elderDni = dniKey(input.elderDni)
        val phone = normalizePhone(input.phone.trim())
        val id = UUID.randomUUID()
        val code = contactCode(id)
        val requestedId = transaction { db ->
            val elder = db.query(
                """SELECT u.id,u.phone_e164 FROM users u JOIN emergency_identities i ON i.user_id=u.id
                WHERE i.dni_key=? AND u.role='ELDER' AND u.status='ACTIVE' AND u.phone_e164 IS NOT NULL""",
                elderDni,
            ) { r -> if (r.next()) r.getObject(1, UUID::class.java) to r.getString(2) else null }
            val volunteer = db.query(
                """SELECT u.display_name FROM users u JOIN emergency_identities i ON i.user_id=u.id
                WHERE u.id=? AND i.dni_key=? AND u.phone_e164=? AND u.status='ACTIVE'""",
                actor.id, volunteerDni, phone,
            ) { r -> if (r.next()) r.getString(1) else null }
            if (elder == null || volunteer == null) throw AuthProblem(400, "IDENTITY_CHECK_FAILED")
            db.query("SELECT id FROM users WHERE id IN (?,?) ORDER BY id FOR UPDATE", elder.first, actor.id) {
                while (it.next()) Unit
            }
            val existing = db.query(
                """SELECT id FROM emergency_challenges WHERE elder_id=? AND volunteer_id=?
                AND used_at IS NULL AND rejected_at IS NULL AND attempts<5
                AND created_at>now()-interval '7 days' ORDER BY created_at DESC LIMIT 1""",
                elder.first, actor.id,
            ) { if (it.next()) it.getObject(1, UUID::class.java) else null }
            if (existing != null) return@transaction existing
            if (db.query(
                    """SELECT count(*), count(*) FILTER (WHERE created_at>now()-interval '1 minute')
                    FROM emergency_challenges WHERE (elder_id=? OR volunteer_id=?)
                    AND created_at>now()-interval '1 hour'""",
                    elder.first, actor.id,
                ) { it.next(); it.getInt(1) >= 5 || it.getInt(2) > 0 }
            ) throw AuthProblem(429, "VERIFICATION_RATE_LIMIT")
            if (db.query("SELECT 1 FROM emergency_links WHERE elder_id=? AND volunteer_id=?", elder.first, actor.id) {
                    it.next()
                }
            ) throw AuthProblem(409, "CONTACT_ALREADY_LINKED")
            db.update(
                """INSERT INTO emergency_challenges(id,elder_id,volunteer_id,code_key)
                VALUES (?,?,?,?)""",
                id, elder.first, actor.id, digest("emergency-code:$id:$code"),
            )
            id
        }
        return LinkChallenge(requestedId)
    }

    private fun contactCode(id: UUID): String {
        val bytes = Base64.getUrlDecoder().decode(digest("contact-display:$id"))
        val number = java.nio.ByteBuffer.wrap(bytes).int.toLong() and 0xffffffffL
        return String.format(Locale.ROOT, "%06d", number % 1_000_000)
    }

    fun reveal(actor: Actor, id: UUID): RevealedContactCode {
        requireRole(actor, Role.ELDER)
        return transaction { db ->
            val sent = db.query(
                """SELECT sent_at FROM emergency_challenges WHERE id=? AND elder_id=?
                AND used_at IS NULL AND rejected_at IS NULL AND attempts<5
                AND created_at>now()-interval '7 days' FOR UPDATE""", id, actor.id,
            ) { if (!it.next()) throw AuthProblem(404, "CONTACT_REQUEST_NOT_FOUND")
                it.getTimestamp(1)?.toInstant() }
            if (sent != null && sent.plusSeconds(600).isBefore(java.time.Instant.now()))
                throw AuthProblem(410, "CONTACT_CODE_EXPIRED")
            val started = sent ?: db.query(
                "UPDATE emergency_challenges SET sent_at=now() WHERE id=? RETURNING sent_at", id,
            ) { it.next(); it.getTimestamp(1).toInstant() }
            RevealedContactCode(contactCode(id), started.plusSeconds(600).toString())
        }
    }

    fun reject(actor: Actor, id: UUID) {
        connect().use { db ->
            val column = if (actor.role == Role.ELDER) "elder_id" else "volunteer_id"
            if (db.update("UPDATE emergency_challenges SET rejected_at=now() WHERE id=? AND $column=? AND used_at IS NULL AND rejected_at IS NULL", id, actor.id) == 0)
                throw AuthProblem(404, "CONTACT_REQUEST_NOT_FOUND")
        }
    }

    fun dispatchContact(): Boolean {
        if (notifications.sender == null) return false
        return transaction { db ->
            val request = db.query(
                """SELECT c.id,c.elder_id FROM emergency_challenges c
                JOIN users e ON e.id=c.elder_id AND e.status='ACTIVE'
                JOIN users v ON v.id=c.volunteer_id AND v.status='ACTIVE'
                WHERE c.used_at IS NULL AND c.rejected_at IS NULL AND c.notified_at IS NULL
                AND c.created_at>now()-interval '7 days' AND c.push_attempts<5 AND c.push_after<=now()
                ORDER BY c.created_at LIMIT 1 FOR UPDATE OF c SKIP LOCKED""",
            ) { if (it.next()) it.getObject(1, UUID::class.java) to it.getObject(2, UUID::class.java) else null }
                ?: return@transaction false
            val sent = notifications.sendContactRequest(db, request.second, request.first)
            db.update("""UPDATE emergency_challenges SET push_attempts=push_attempts+1,
                notified_at=CASE WHEN ? THEN now() ELSE NULL END,
                push_after=now()+interval '1 minute' WHERE id=?""", sent, request.first)
            true
        }
    }

    fun verify(actor: Actor, input: LinkCode) {
        requireRole(actor, Role.VOLUNTEER)
        if (!input.code.matches(Regex("[0-9]{6}"))) throw AuthProblem(400, "INVALID_CODE")
        val linked = transaction { db ->
            val challenge = db.query(
                """SELECT elder_id,code_key FROM emergency_challenges
                WHERE id=? AND volunteer_id=? AND used_at IS NULL AND attempts<5
                AND rejected_at IS NULL AND sent_at>now()-interval '10 minutes' FOR UPDATE""",
                input.challengeId, actor.id,
            ) { r -> if (r.next()) r.getObject(1, UUID::class.java) to r.getString(2) else null }
                ?: return@transaction false
            val valid = MessageDigest.isEqual(
                challenge.second.toByteArray(),
                digest("emergency-code:${input.challengeId}:${input.code}").toByteArray(),
            )
            if (valid) {
                db.update("UPDATE emergency_challenges SET used_at=now() WHERE id=?", input.challengeId)
                db.update("UPDATE emergency_challenges SET used_at=now() WHERE elder_id=? AND volunteer_id=? AND used_at IS NULL", challenge.first, actor.id)
                db.update("INSERT INTO emergency_links(elder_id,volunteer_id) VALUES (?,?) ON CONFLICT DO NOTHING",
                    challenge.first, actor.id)
            } else {
                db.update("UPDATE emergency_challenges SET attempts=attempts+1 WHERE id=?", input.challengeId)
            }
            valid
        }
        if (!linked) throw AuthProblem(400, "INVALID_OR_EXPIRED_CODE")
    }

    fun unlink(actor: Actor, contact: UUID) {
        val elder = if (actor.role == Role.ELDER) actor.id else contact
        val volunteer = if (actor.role == Role.VOLUNTEER) actor.id else contact
        transaction { db ->
            db.update("DELETE FROM emergency_links WHERE elder_id=? AND volunteer_id=?", elder, volunteer)
            db.update(
                "UPDATE emergency_challenges SET used_at=now() WHERE elder_id=? AND volunteer_id=? AND used_at IS NULL",
                elder, volunteer,
            )
        }
    }

    fun setPrimary(actor: Actor, volunteer: UUID) {
        requireRole(actor, Role.ELDER)
        connect().use { db ->
            if (db.update(
                    """INSERT INTO emergency_primary_contacts(elder_id,volunteer_id)
                    SELECT l.elder_id,l.volunteer_id FROM emergency_links l
                    JOIN users u ON u.id=l.volunteer_id AND u.status='ACTIVE'
                    WHERE l.elder_id=? AND l.volunteer_id=?
                    ON CONFLICT(elder_id) DO UPDATE SET volunteer_id=excluded.volunteer_id""",
                    actor.id, volunteer,
                ) == 0
            ) throw AuthProblem(404, "CONTACT_NOT_FOUND")
        }
    }

    fun activate(actor: Actor, alert: UUID, latitude: Double? = null, longitude: Double? = null): EmergencyAlertStatus {
        requireRole(actor, Role.ELDER)
        if ((latitude == null) != (longitude == null) || latitude?.let { it !in -90.0..90.0 } == true || longitude?.let { it !in -180.0..180.0 } == true)
            throw AuthProblem(400, "INVALID_ALERT_LOCATION")
        if (notifications.sender == null) throw AuthProblem(503, "EMERGENCY_PUSH_UNAVAILABLE")
        return transaction { db ->
            db.query("SELECT id FROM users WHERE id=? FOR UPDATE", actor.id) { it.next() }
            val existing = db.query("SELECT elder_id FROM emergency_alerts WHERE id=?", alert) {
                if (it.next()) it.getObject(1, UUID::class.java) else null
            }
            if (existing != null) {
                if (existing != actor.id) throw AuthProblem(404, "ALERT_NOT_FOUND")
                return@transaction status(db, actor.id, alert)
            }
            if (db.query(
                    "SELECT 1 FROM emergency_alerts WHERE elder_id=? AND created_at>now()-interval '30 seconds'",
                    actor.id,
                ) { it.next() }
            ) throw AuthProblem(429, "ALERT_ALREADY_ACTIVE")
            db.update(
                "INSERT INTO emergency_alerts(id,elder_id,latitude,longitude) VALUES (?,?,?,?)",
                alert, actor.id, latitude, longitude,
            )
            db.update(
                """INSERT INTO emergency_alert_recipients(alert_id,volunteer_id)
                SELECT ?,l.volunteer_id FROM emergency_links l JOIN users u ON u.id=l.volunteer_id
                WHERE l.elder_id=? AND u.status='ACTIVE'""", alert, actor.id,
            )
            status(db, actor.id, alert)
        }
    }

    fun status(actor: Actor, alert: UUID): EmergencyAlertStatus {
        requireRole(actor, Role.ELDER)
        return connect().use { status(it, actor.id, alert) }
    }

    private fun status(db: Connection, elder: UUID, alert: UUID): EmergencyAlertStatus =
        db.query(
            """SELECT count(r.volunteer_id),count(r.received_at),
            coalesce(array_agg(r.volunteer_id) FILTER (WHERE r.received_at IS NOT NULL), '{}')
            FROM emergency_alerts a LEFT JOIN emergency_alert_recipients r ON r.alert_id=a.id
            WHERE a.id=? AND a.elder_id=? GROUP BY a.id""", alert, elder,
        ) {
            if (!it.next()) throw AuthProblem(404, "ALERT_NOT_FOUND")
            val ids = (it.getArray(3).array as Array<*>).filterIsInstance<UUID>()
            EmergencyAlertStatus(it.getInt(1), it.getInt(2), ids)
        }

    fun receive(actor: Actor, alert: UUID) {
        requireRole(actor, Role.VOLUNTEER)
        connect().use {
            it.update(
                """UPDATE emergency_alert_recipients r SET received_at=coalesce(r.received_at,now())
                FROM emergency_alerts a JOIN emergency_links l ON l.elder_id=a.elder_id
                WHERE a.id=? AND a.id=r.alert_id AND r.volunteer_id=? AND l.volunteer_id=r.volunteer_id
                AND a.created_at>now()-interval '1 minute'""",
                alert, actor.id,
            )
        }
    }

    fun confirmOnTheWay(actor: Actor, alert: UUID) {
        requireRole(actor, Role.VOLUNTEER)
        transaction { db ->
            val elder = db.query(
                """SELECT a.elder_id,u.display_name,r.confirmed_at
                FROM emergency_alert_recipients r JOIN emergency_alerts a ON a.id=r.alert_id
                JOIN emergency_links l ON l.elder_id=a.elder_id AND l.volunteer_id=r.volunteer_id
                JOIN users u ON u.id=r.volunteer_id AND u.status='ACTIVE'
                WHERE r.alert_id=? AND r.volunteer_id=? AND a.created_at>now()-interval '1 hour' FOR UPDATE OF r""",
                alert, actor.id,
            ) { rows ->
                if (!rows.next()) null else Triple(
                    rows.getObject(1, UUID::class.java), rows.getString(2), rows.getTimestamp(3),
                )
            } ?: throw AuthProblem(404, "ALERT_NOT_FOUND")
            if (elder.third == null) {
                db.update(
                    "UPDATE emergency_alert_recipients SET confirmed_at=now() WHERE alert_id=? AND volunteer_id=? AND confirmed_at IS NULL",
                    alert, actor.id,
                )
                notifications.sendEmergencyConfirmation(db, elder.first, alert, elder.second)
            }
        }
    }

    fun dispatchOne(): Boolean = transaction { db ->
        val entry = db.query(
            """SELECT a.id,r.volunteer_id,u.display_name FROM emergency_alert_recipients r
            JOIN emergency_alerts a ON a.id=r.alert_id
            JOIN emergency_links l ON l.elder_id=a.elder_id AND l.volunteer_id=r.volunteer_id
            JOIN users u ON u.id=a.elder_id AND u.status='ACTIVE'
            JOIN users v ON v.id=r.volunteer_id AND v.status='ACTIVE'
            WHERE r.dispatched_at IS NULL AND a.created_at>now()-interval '30 seconds'
            ORDER BY a.created_at LIMIT 1 FOR UPDATE OF r SKIP LOCKED""",
        ) {
            if (it.next()) Triple(it.getObject(1, UUID::class.java), it.getObject(2, UUID::class.java), it.getString(3))
            else null
        }
            ?: return@transaction false
        notifications.sendEmergency(db, entry.second, entry.first, entry.third)
        db.update("UPDATE emergency_alert_recipients SET dispatched_at=now() WHERE alert_id=? AND volunteer_id=?",
            entry.first, entry.second)
        true
    }

    private fun requireRole(actor: Actor, role: Role) {
        if (actor.role != role) throw AuthProblem(403, "EMERGENCY_ROLE_REQUIRED")
    }

    private fun normalizePhone(value: String): String {
        val normalized = if (value.matches(Regex("9[0-9]{8}"))) "+51$value" else value
        if (!normalized.matches(Regex("\\+[1-9][0-9]{7,14}")))
            throw AuthProblem(400, "INVALID_PHONE")
        return normalized
    }

    private fun <T> transaction(block: (Connection) -> T): T = connect().use { db ->
        db.autoCommit = false
        try {
            block(db).also { db.commit() }
        } catch (error: Exception) {
            db.rollback()
            throw error
        }
    }
}

private fun <T> Connection.query(sql: String, vararg values: Any?, result: (ResultSet) -> T): T =
    prepareStatement(sql).use { statement ->
        values.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
        statement.executeQuery().use(result)
    }

private fun Connection.update(sql: String, vararg values: Any?): Int =
    prepareStatement(sql).use { statement ->
        values.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
        statement.executeUpdate()
    }
