package pe.nonno.backend.identity

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.sql.SQLException
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.nonno.backend.config.JwtSettings
import pe.nonno.backend.requests.Role

class AuthProblem(val status: Int, val code: String) : RuntimeException(code)

data class Registration @JvmOverloads constructor(
    val role: String,
    val fullName: String,
    val email: String,
    val phone: String = "",
    val password: String,
    val dataConsentAccepted: Boolean,
    val photoBase64: String? = null,
    val verificationCode: String = "",
    val demoDni: String? = null,
)

data class DemoQuery(val dni: String)
data class DemoIdentity(
    val nombre: String,
    val policiales: Boolean,
    val penales: Boolean,
    val judiciales: Boolean,
)

data class Credentials(val email: String, val password: String)
data class RefreshCredentials(val refreshToken: String)

data class UserProfile(
    val id: UUID,
    val role: String,
    val fullName: String,
    val email: String?,
    val phone: String?,
)

data class SessionBody(
    val token: String,
    val expiresAt: Long,
    val user: UserProfile,
    val refreshToken: String,
    val refreshExpiresAt: Long,
)

data class ProfileUpdate(val fullName: String, val email: String? = null, val verificationCode: String = "")

data class PhotoBody(val photoBase64: String)
data class RequestPersonPhoto(
    val id: UUID,
    val name: String,
    val role: String,
    val photoBase64: String?,
    val ratingAverage: Double? = null,
    val ratingCount: Int = 0,
)

/** Promedio de calificaciones recibidas como voluntario. average es null si nunca fue calificado. */
data class RatingSummary(val average: Double?, val count: Int)

data class ConsentBody(val accepted: Boolean)

object Passwords {
    private const val ITERATIONS = 600_000

    private fun derive(password: String, salt: ByteArray, rounds: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, rounds, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun hash(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val enc = Base64.getEncoder()
        return listOf(
                "pbkdf2-sha256",
                ITERATIONS.toString(),
                enc.encodeToString(salt),
                enc.encodeToString(derive(password, salt, ITERATIONS)),
            )
            .joinToString(":")
    }

    fun verify(password: String, encoded: String): Boolean = runCatching {
        val parts = encoded.split(':')
        if (
            parts.size != 4 ||
                parts[0] != "pbkdf2-sha256" ||
                parts[1].toInt() !in ITERATIONS..2_000_000
        )
            return false
        val decoder = Base64.getDecoder()
        MessageDigest.isEqual(
            decoder.decode(parts[3]),
            derive(password, decoder.decode(parts[2]), parts[1].toInt()),
        )
    }
        .getOrDefault(false)
}

class IdentityService @JvmOverloads constructor(
    private val connect: () -> Connection,
    private val jwt: JwtSettings,
    sender: VerificationSender = GmailSender,
    private val demoEmails: Map<String, String> = mapOf(
        "00000001" to System.getenv("NONNO_DNI_00000001_EMAIL").orEmpty(),
        "00000002" to System.getenv("NONNO_DNI_00000002_EMAIL").orEmpty(),
    ),
) {
    private val verification = EmailVerification(connect, jwt.secret, sender)

    fun sendCode(email: String) = verification.send(email)
    private val dummyHash by lazy { Passwords.hash(UUID.randomUUID().toString()) }
    private val random = SecureRandom()

    private fun <T> transaction(block: (Connection) -> T): T =
        connect().use { db ->
            db.autoCommit = false
            try {
                block(db).also { db.commit() }
            } catch (e: Exception) {
                db.rollback()
                throw e
            }
        }

    fun demoIdentity(dni: String): DemoIdentity {
        if (!dni.matches(Regex("0000000[0-9]"))) throw AuthProblem(400, "INVALID_DEMO_DNI")
        return connect().use { db ->
            db.prepareStatement("SELECT nombre, policiales, penales, judiciales FROM dni_simulados WHERE dni = ?").use { query ->
                query.setString(1, dni)
                query.executeQuery().use { rows ->
                    if (!rows.next()) throw AuthProblem(404, "DEMO_DNI_NOT_FOUND")
                    DemoIdentity(rows.getString(1), rows.getBoolean(2), rows.getBoolean(3), rows.getBoolean(4))
                }
            }
        }
    }

    private fun approvedEmail(dni: String, email: String, name: String? = null): String {
        val identity = demoIdentity(dni)
        if ((name != null && name != identity.nombre) ||
            identity.policiales || identity.penales || identity.judiciales
        ) throw AuthProblem(403, "DEMO_NOT_APPROVED")
        val assigned = demoEmails[dni].orEmpty().trim().lowercase()
        if (assigned.isBlank() || demoEmails.values.count { it.trim().lowercase() == assigned } != 1)
            throw AuthProblem(503, "DEMO_EMAIL_NOT_CONFIGURED")
        if (email.trim().lowercase() != assigned) throw AuthProblem(403, "DEMO_EMAIL_MISMATCH")
        return assigned
    }

    fun sendDemoCode(dni: String, email: String) {
        verification.send(approvedEmail(dni, email), dni)
    }

    fun register(input: Registration): SessionBody {
        val role =
            runCatching { Role.valueOf(input.role) }.getOrNull()
                ?: throw AuthProblem(400, "INVALID_ROLE")
        val name = input.fullName.trim()
        val email = input.email.trim().lowercase(java.util.Locale.ROOT)
        val phone = input.phone.trim().let { if (it.matches(Regex("9[0-9]{8}"))) "+51$it" else it }
        if (
            name.length !in 1..120 ||
                email.length > 254 ||
                !email.matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) ||
                input.password.length !in 8..128 ||
                !input.dataConsentAccepted ||
                (phone.isNotEmpty() && !phone.matches(Regex("\\+[1-9][0-9]{7,14}")))
        )
            throw AuthProblem(400, "INVALID_REGISTRATION")
        val dni = if (role == Role.VOLUNTEER) {
            val number = input.demoDni ?: throw AuthProblem(400, "DEMO_DNI_REQUIRED")
            approvedEmail(number, email, name)
            number
        } else null
        val photo = decodePhoto(input.photoBase64 ?: throw AuthProblem(400, "PHOTO_REQUIRED"))
        verification.consume(email, input.verificationCode, dni)
        val hash = Passwords.hash(input.password)
        return try {
            transaction { db ->
                val id = UUID.randomUUID()
                db.prepareStatement(
                        "INSERT INTO users(id,role,status,display_name,email,phone_e164,password_hash,email_verified_at) VALUES (?,?,'ACTIVE',?,?,?,?,now())",
                    )
                    .use {
                        it.setObject(1, id)
                        it.setString(2, role.name)
                        it.setString(3, name)
                        it.setString(4, email)
                        it.setString(5, phone.ifEmpty { null })
                        it.setString(6, hash)
                        it.executeUpdate()
                    }
                val table = if (role == Role.ELDER) "elder_profiles" else "volunteer_profiles"
                db.prepareStatement("INSERT INTO $table(user_id) VALUES (?)").use {
                    it.setObject(1, id)
                    it.executeUpdate()
                }
                savePhoto(db, id, photo)
                consent(db, id, "DATA_PROCESSING", true)
                issue(db, UserProfile(id, role.name, name, email, phone.ifEmpty { null }))
            }
        } catch (e: SQLException) {
            if (e.sqlState == "23505") throw AuthProblem(409, "ACCOUNT_EXISTS") else throw e
        }
    }

    private fun decodePhoto(encoded: String): ByteArray {
        if (encoded.length > 1_400_000) throw AuthProblem(400, "PHOTO_TOO_LARGE")
        val bytes = try { Base64.getDecoder().decode(encoded) } catch (_: IllegalArgumentException) {
            throw AuthProblem(400, "INVALID_PHOTO")
        }
        if (bytes.isEmpty() || bytes.size > 1_048_576) throw AuthProblem(400, "INVALID_PHOTO")
        // Decode dimensions before allocating the complete image.
        try { javax.imageio.ImageIO.createImageInputStream(java.io.ByteArrayInputStream(bytes)).use { stream ->
            val readers = javax.imageio.ImageIO.getImageReaders(stream)
            if (!readers.hasNext()) throw AuthProblem(400, "INVALID_PHOTO")
            val reader = readers.next()
            try {
                reader.input = stream
                if (reader.formatName.lowercase() !in setOf("jpeg", "jpg", "png") ||
                    reader.getWidth(0) !in 1..2048 || reader.getHeight(0) !in 1..2048)
                    throw AuthProblem(400, "INVALID_PHOTO")
                if (reader.read(0) == null) throw AuthProblem(400, "INVALID_PHOTO")
            } finally { reader.dispose() }
        } } catch (e: AuthProblem) { throw e } catch (_: Exception) { throw AuthProblem(400,"INVALID_PHOTO") }
        return bytes
    }

    private fun savePhoto(db: Connection, id: UUID, bytes: ByteArray) {
        db.prepareStatement("INSERT INTO account_photo_bytes(user_id,content) VALUES (?,?) ON CONFLICT(user_id) DO UPDATE SET content=excluded.content,updated_at=now()").use {
            it.setObject(1,id); it.setBytes(2,bytes); it.executeUpdate()
        }
    }

    fun updatePhoto(id: UUID, body: PhotoBody) {
        val bytes = decodePhoto(body.photoBase64)
        transaction { savePhoto(it,id,bytes) }
    }

    fun requestPeople(actor: pe.nonno.backend.requests.Actor, requestId: UUID): List<RequestPersonPhoto> = connect().use { db ->
        db.prepareStatement("""SELECT r.owner_id,r.volunteer_id FROM requests r WHERE r.id=? AND
            (r.owner_id=? OR r.volunteer_id=? OR (?='VOLUNTEER' AND r.status='PENDIENTE'))""").use { statement ->
            statement.setObject(1, requestId); statement.setObject(2, actor.id)
            statement.setObject(3, actor.id); statement.setString(4, actor.role.name)
            statement.executeQuery().use { rows ->
                if (!rows.next()) throw AuthProblem(404, "REQUEST_NOT_FOUND")
                val people = listOfNotNull(rows.getObject(1, UUID::class.java), rows.getObject(2, UUID::class.java))
                people.mapNotNull { person ->
                    db.prepareStatement("SELECT u.display_name,u.role,p.content FROM users u LEFT JOIN account_photo_bytes p ON p.user_id=u.id WHERE u.id=? AND u.status='ACTIVE'").use { query ->
                        query.setObject(1, person)
                        query.executeQuery().use { photo ->
                            if (!photo.next()) null else {
                                val summary = ratingSummary(db, person)
                                RequestPersonPhoto(person, photo.getString(1), photo.getString(2),
                                    photo.getBytes(3)?.let { Base64.getEncoder().encodeToString(it) },
                                    summary.average, summary.count)
                            }
                        }
                    }
                }
            }
        }
    }

    fun ratingSummary(userId: UUID): RatingSummary = connect().use { ratingSummary(it, userId) }

    private fun ratingSummary(db: java.sql.Connection, userId: UUID): RatingSummary =
        db.prepareStatement("SELECT AVG(score)::float8, COUNT(*) FROM ratings WHERE volunteer_id=?").use { q ->
            q.setObject(1, userId)
            q.executeQuery().use { r ->
                r.next()
                val count = r.getInt(2)
                RatingSummary(if (count == 0) null else Math.round(r.getDouble(1) * 10) / 10.0, count)
            }
        }

    fun photo(id: UUID): PhotoBody = connect().use { db ->
        db.prepareStatement("SELECT content FROM account_photo_bytes WHERE user_id=?").use {
            it.setObject(1,id)
            it.executeQuery().use { r ->
                if (!r.next()) throw AuthProblem(404,"PHOTO_NOT_FOUND")
                PhotoBody(Base64.getEncoder().encodeToString(r.getBytes(1)))
            }
        }
    }

    fun login(input: Credentials): SessionBody {
        if (input.email.length > 254 || input.password.length !in 1..128)
            throw AuthProblem(401, "INVALID_CREDENTIALS")
        return transaction { db ->
            val found =
                db.prepareStatement("SELECT * FROM users WHERE lower(email)=? AND status='ACTIVE'")
                    .use {
                        it.setString(1, input.email.trim().lowercase(java.util.Locale.ROOT))
                        it.executeQuery().use { r ->
                            if (r.next()) profile(r) to r.getString("password_hash") else null
                        }
                    }
            val valid = Passwords.verify(input.password, found?.second ?: dummyHash)
            if (!valid || found == null) throw AuthProblem(401, "INVALID_CREDENTIALS")
            issue(db, found.first)
        }
    }

    private fun issue(db: Connection, user: UserProfile): SessionBody {
        val sessionId = UUID.randomUUID()
        val refreshToken = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(32).also(random::nextBytes))
        val refreshExpiry = Instant.now().plusSeconds(90L * 24 * 3600)
        db.prepareStatement(
                "INSERT INTO auth_sessions(id,user_id,refresh_token_hash,expires_at) VALUES (?,?,?,?)",
            )
            .use {
                it.setObject(1, sessionId)
                it.setObject(2, user.id)
                it.setString(3, refreshHash(refreshToken))
                it.setTimestamp(4, java.sql.Timestamp.from(refreshExpiry))
                it.executeUpdate()
            }
        return issueAccess(user, sessionId, refreshToken, refreshExpiry)
    }

    private fun refreshHash(token: String): String =
        MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString("") {
            "%02x".format(it)
        }

    private fun issueAccess(
        user: UserProfile,
        sessionId: UUID,
        refreshToken: String,
        refreshExpiry: Instant,
    ): SessionBody {
        val now = Instant.now()
        val expires = minOf(now.plusSeconds(3600), refreshExpiry)
        val token =
            JWT.create()
                .withIssuer(jwt.issuer)
                .withAudience(jwt.audience)
                .withSubject(user.id.toString())
                .withJWTId(sessionId.toString())
                .withClaim("role", user.role)
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(expires))
                .sign(Algorithm.HMAC256(jwt.secret))
        return SessionBody(token, expires.toEpochMilli(), user, refreshToken, refreshExpiry.toEpochMilli())
    }

    fun refresh(input: RefreshCredentials): SessionBody {
        if (!input.refreshToken.matches(Regex("[A-Za-z0-9_-]{43}")))
            throw AuthProblem(401, "INVALID_SESSION")
        return connect().use { db ->
            db.prepareStatement(
                    """SELECT u.*, s.id AS session_id, s.expires_at AS refresh_expires
                    FROM auth_sessions s JOIN users u ON u.id=s.user_id
                    WHERE s.refresh_token_hash=? AND s.revoked_at IS NULL
                      AND s.expires_at>now() AND u.status='ACTIVE'""",
                )
                .use {
                    it.setString(1, refreshHash(input.refreshToken))
                    it.executeQuery().use { r ->
                        if (!r.next()) throw AuthProblem(401, "INVALID_SESSION")
                        issueAccess(
                            profile(r), r.getObject("session_id", UUID::class.java),
                            input.refreshToken, r.getTimestamp("refresh_expires").toInstant(),
                        )
                    }
                }
        }
    }

    fun validSession(id: UUID, role: String, session: String?): Boolean {
        val sid = runCatching { UUID.fromString(session) }.getOrNull() ?: return false
        return connect().use { db ->
            db.prepareStatement(
                    """SELECT 1 FROM auth_sessions s JOIN users u ON u.id=s.user_id
            WHERE s.id=? AND s.user_id=? AND u.role=? AND u.status='ACTIVE' AND s.revoked_at IS NULL AND s.expires_at>now()""",
                )
                .use {
                    it.setObject(1, sid)
                    it.setObject(2, id)
                    it.setString(3, role)
                    it.executeQuery().use { r -> r.next() }
                }
        }
    }

    fun me(id: UUID): UserProfile =
        connect().use { db ->
            db.prepareStatement("SELECT * FROM users WHERE id=? AND status='ACTIVE'").use {
                it.setObject(1, id)
                it.executeQuery().use { r ->
                    if (r.next()) profile(r) else throw AuthProblem(401, "INVALID_SESSION")
                }
            }
        }

    fun update(id: UUID, input: ProfileUpdate): UserProfile {
        val name = input.fullName.trim()
        if (name.length !in 1..120) throw AuthProblem(400, "INVALID_NAME")
        val email = input.email?.trim()?.lowercase(java.util.Locale.ROOT)
        if (email != null && (email.length > 254 || !email.matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))))
            throw AuthProblem(400, "INVALID_EMAIL")
        return try {
            transaction { db ->
                val current = db.prepareStatement("SELECT email FROM users WHERE id=? FOR UPDATE").use {
                    it.setObject(1, id)
                    it.executeQuery().use { rows ->
                        if (!rows.next()) throw AuthProblem(401, "INVALID_SESSION")
                        rows.getString(1)
                    }
                }
                if (email != null && email != current) verification.consume(email, input.verificationCode)
                db.prepareStatement(
                    """UPDATE users SET display_name=?, email=COALESCE(?, email),
                       email_verified_at=CASE WHEN email IS DISTINCT FROM COALESCE(?, email)
                           THEN now() ELSE email_verified_at END, updated_at=now()
                       WHERE id=? AND status='ACTIVE' RETURNING *""",
                ).use {
                    it.setString(1, name)
                    it.setString(2, email)
                    it.setString(3, email)
                    it.setObject(4, id)
                    it.executeQuery().use { result ->
                        if (result.next()) profile(result) else throw AuthProblem(401, "INVALID_SESSION")
                    }
                }
            }
        } catch (e: SQLException) {
            if (e.sqlState == "23505") throw AuthProblem(409, "ACCOUNT_EXISTS") else throw e
        }
    }

    fun logout(session: String) {
        transaction { db ->
            db.prepareStatement(
                    "UPDATE auth_sessions SET revoked_at=now() WHERE id=? AND revoked_at IS NULL",
                )
                .use {
                    it.setObject(1, UUID.fromString(session))
                    it.executeUpdate()
                }
            db.prepareStatement(
                "UPDATE notification_devices SET revoked_at=now() WHERE session_id=? AND revoked_at IS NULL",
            ).use {
                it.setObject(1, UUID.fromString(session))
                it.executeUpdate()
            }
        }
    }

    fun hasLocationConsent(id: UUID): Boolean =
        connect().use { db ->
            db.prepareStatement(
                    """SELECT EXISTS (SELECT 1 FROM user_consents WHERE user_id = ? AND purpose = 'LOCATION_SHARING'
           AND revoked_at IS NULL AND accepted_at <= now())""",
                )
                .use {
                    it.setObject(1, id)
                    it.executeQuery().use { result ->
                        result.next()
                        result.getBoolean(1)
                    }
                }
        }

    fun locationConsent(id: UUID, accepted: Boolean) = transaction { db ->
        consent(db, id, "LOCATION_SHARING", accepted)
        if (!accepted)
            db.prepareStatement("DELETE FROM volunteer_locations WHERE volunteer_id=?").use {
                it.setObject(1, id)
                it.executeUpdate()
            }
    }

    private fun consent(db: Connection, id: UUID, purpose: String, accepted: Boolean) {
        db.prepareStatement(
                "UPDATE user_consents SET revoked_at=now() WHERE user_id=? AND purpose=? AND revoked_at IS NULL",
            )
            .use {
                it.setObject(1, id)
                it.setString(2, purpose)
                it.executeUpdate()
            }
        if (accepted)
            db.prepareStatement(
                    "INSERT INTO user_consents(user_id,purpose,document_version) VALUES (?,?,'1')",
                )
                .use {
                    it.setObject(1, id)
                    it.setString(2, purpose)
                    it.executeUpdate()
                }
    }

    private fun profile(r: java.sql.ResultSet) =
        UserProfile(
            r.getObject("id", UUID::class.java),
            r.getString("role"),
            r.getString("display_name"),
            r.getString("email"),
            r.getString("phone_e164"),
        )
}

fun Route.identityRoutes(service: IdentityService) {
    post("/v1/auth/email-code") {
        val body = call.receive<EmailDestination>()
        withContext(Dispatchers.IO) { service.sendCode(body.email) }
        call.respond(mapOf("sent" to true))
    }
    post("/v1/auth/demo-email-code") {
        val body = call.receive<DemoEmailDestination>()
        withContext(Dispatchers.IO) { service.sendDemoCode(body.dni, body.email) }
        call.respond(mapOf("sent" to true))
    }
    post("/v1/auth/demo-dni") {
        val body = call.receive<DemoQuery>()
        call.respond(withContext(Dispatchers.IO) { service.demoIdentity(body.dni) })
    }
    post("/v1/auth/register") {
        val body = call.receive<Registration>()
        call.respond(HttpStatusCode.Created, withContext(Dispatchers.IO) { service.register(body) })
    }
    post("/v1/auth/login") {
        val body = call.receive<Credentials>()
        call.respond(withContext(Dispatchers.IO) { service.login(body) })
    }
    post("/v1/auth/refresh") {
        val body = call.receive<RefreshCredentials>()
        call.respond(withContext(Dispatchers.IO) { service.refresh(body) })
    }
    authenticate("nonno-jwt") {
        get("/v1/requests/{id}/people") {
            val actor = call.actor()
            val id = runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull()
                ?: throw AuthProblem(400, "INVALID_ID")
            call.respond(withContext(Dispatchers.IO) { service.requestPeople(actor, id) })
        }
        get("/v1/me/photo") {
            val id = call.actor().id
            call.respond(withContext(Dispatchers.IO) { service.photo(id) })
        }
        put("/v1/me/photo") {
            val id = call.actor().id
            val body = call.receive<PhotoBody>()
            withContext(Dispatchers.IO) { service.updatePhoto(id,body) }
            call.respond(HttpStatusCode.NoContent)
        }
        get("/v1/users/{id}/rating") {
            call.actor()
            val id = runCatching { UUID.fromString(call.parameters["id"]) }
                .getOrElse { throw AuthProblem(400, "INVALID_ID") }
            call.respond(withContext(Dispatchers.IO) { service.ratingSummary(id) })
        }
        get("/v1/me") { call.respond(withContext(Dispatchers.IO) { service.me(call.actor().id) }) }
        patch("/v1/me") {
            val body = call.receive<ProfileUpdate>()
            call.respond(withContext(Dispatchers.IO) { service.update(call.actor().id, body) })
        }
        get("/v1/me/location-consent") {
            val id = call.actor().id
            call.respond(
                ConsentBody(withContext(Dispatchers.IO) { service.hasLocationConsent(id) }),
            )
        }
        put("/v1/me/location-consent") {
            val body = call.receive<ConsentBody>()
            withContext(Dispatchers.IO) { service.locationConsent(call.actor().id, body.accepted) }
            call.respond(HttpStatusCode.NoContent)
        }
        post("/v1/auth/logout") {
            val id = requireNotNull(call.principal<JWTPrincipal>()).payload.id
            withContext(Dispatchers.IO) { service.logout(id) }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
