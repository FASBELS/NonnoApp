package pe.nonno.backend.notifications

import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.security.*
import java.security.spec.PKCS8EncodedKeySpec
import java.sql.Connection
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.nonno.backend.identity.AuthProblem
import pe.nonno.backend.identity.actor

data class DeviceBody(val token: String)

fun interface PushSender {
    fun send(token: String, requestId: String, kind: String): Int
}

class FcmSender private constructor(path: Path) : PushSender {
    private val json = ObjectMapper()
    private val account = json.readTree(Files.readString(path))
    private val project =
        account["project_id"].asText().also { require(it.matches(Regex("[a-z0-9-]+"))) }
    private val email = account["client_email"].asText()
    private val key =
        KeyFactory.getInstance("RSA")
            .generatePrivate(
                PKCS8EncodedKeySpec(
                    Base64.getDecoder()
                        .decode(
                            account["private_key"]
                                .asText()
                                .replace("-----BEGIN PRIVATE KEY-----", "")
                                .replace("-----END PRIVATE KEY-----", "")
                                .replace(Regex("\\s"), ""),
                        ),
                ),
            )
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private var cachedToken = ""
    private var validUntil = Instant.EPOCH

    @Synchronized
    private fun accessToken(): String {
        if (Instant.now().isBefore(validUntil)) return cachedToken
        val now = Instant.now().epochSecond
        val b64 = Base64.getUrlEncoder().withoutPadding()
        fun encode(value: Any) = b64.encodeToString(json.writeValueAsBytes(value))
        val unsigned =
            encode(mapOf("alg" to "RS256", "typ" to "JWT")) +
                "." +
                encode(
                    mapOf(
                        "iss" to email,
                        "scope" to "https://www.googleapis.com/auth/firebase.messaging",
                        "aud" to "https://oauth2.googleapis.com/token",
                        "iat" to now,
                        "exp" to now + 3600,
                    ),
                )
        val signature =
            Signature.getInstance("SHA256withRSA")
                .apply {
                    initSign(key)
                    update(unsigned.toByteArray())
                }
                .sign()
        val assertion = unsigned + "." + b64.encodeToString(signature)
        val body =
            "grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=" +
                URLEncoder.encode(assertion, Charsets.UTF_8)
        val response =
            http.send(
                HttpRequest.newBuilder(URI("https://oauth2.googleapis.com/token"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build(),
                HttpResponse.BodyHandlers.ofString(),
            )
        check(response.statusCode() == 200) { "FCM credentials could not be authorized" }
        val data = json.readTree(response.body())
        cachedToken = data["access_token"].asText()
        validUntil = Instant.now().plusSeconds(data["expires_in"].asLong() - 60)
        return cachedToken
    }

    override fun send(token: String, requestId: String, kind: String): Int {
        val emergencyRecipient = kind.takeIf { it.startsWith("EMERGENCY:") }
            ?.substringAfter(':')?.substringBefore(':')
        val message = if (emergencyRecipient != null) {
            mapOf(
                "token" to token,
                "data" to mapOf(
                    "alertId" to requestId,
                    "kind" to "EMERGENCY",
                    "recipient" to emergencyRecipient,
                    "elderName" to kind.substringAfter(':').substringAfter(':'),
                ),
                "android" to mapOf("priority" to "HIGH", "ttl" to "25s"),
            )
        } else if (kind.startsWith("CONTACT_REQUEST:")) {
            mapOf(
                "token" to token,
                "data" to mapOf("kind" to "CONTACT_REQUEST", "challengeId" to requestId,
                    "recipient" to kind.substringAfter(':')),
                "android" to mapOf("priority" to "HIGH", "ttl" to "86400s"),
            )
        } else {
            mapOf(
                "token" to token,
                "data" to mapOf("requestId" to requestId, "kind" to kind),
                "notification" to mapOf(
                    "title" to "NONNO",
                    "body" to "Tienes una actualización de ayuda comunitaria.",
                ),
            )
        }
        val body =
            json.writeValueAsString(mapOf("message" to message))
        return http
            .send(
                HttpRequest.newBuilder(
                        URI("https://fcm.googleapis.com/v1/projects/$project/messages:send"),
                    )
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer ${accessToken()}")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build(),
                HttpResponse.BodyHandlers.discarding(),
            )
            .statusCode()
    }

    companion object {
        fun fromEnvironment(): PushSender? =
            System.getenv("NONNO_FCM_SERVICE_ACCOUNT")
                ?.takeIf { it.isNotBlank() }
                ?.let { FcmSender(Path.of(it)) }
    }
}

class NotificationService(
    private val connect: () -> Connection,
    secret: String,
    val sender: PushSender? = null,
) {
    private val key =
        SecretKeySpec(
            MessageDigest.getInstance("SHA-256")
                .digest(("nonno-device-tokens:" + secret).toByteArray()),
            "AES",
        )

    private fun encrypt(value: String): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key)
        return c.iv + c.doFinal(value.toByteArray())
    }

    private fun decrypt(value: ByteArray): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, value.copyOfRange(0, 12)))
        return String(c.doFinal(value.copyOfRange(12, value.size)), Charsets.UTF_8)
    }

    fun sendEmergency(db: Connection, recipient: UUID, alert: UUID, elderName: String) {
        val transport = sender ?: return
        val devices = db.prepareStatement(
            """SELECT token_ciphertext FROM notification_devices
            WHERE user_id=? AND revoked_at IS NULL ORDER BY last_seen_at DESC LIMIT 3""",
        ).use { statement ->
            statement.setObject(1, recipient)
            statement.executeQuery().use { rows ->
                buildList { while (rows.next()) add(rows.getBytes(1)) }
            }
        }
        devices.forEach { token ->
            runCatching { transport.send(decrypt(token), alert.toString(), "EMERGENCY:$recipient:$elderName") }
        }
    }

    fun sendContactRequest(db: Connection, recipient: UUID, challenge: UUID): Boolean {
        val transport = sender ?: return false
        var sent = false
        db.prepareStatement("SELECT token_ciphertext FROM notification_devices WHERE user_id=? AND revoked_at IS NULL").use { q ->
            q.setObject(1, recipient)
            q.executeQuery().use { rows ->
                while (rows.next()) {
                    val code = runCatching { transport.send(decrypt(rows.getBytes(1)), challenge.toString(), "CONTACT_REQUEST:$recipient") }.getOrDefault(503)
                    if (code in 200..299) sent = true
                }
            }
        }
        return sent
    }

    fun register(user: UUID, token: String) {
        if (token.length !in 20..4096 || token.any { it.isWhitespace() })
            throw AuthProblem(400, "INVALID_DEVICE_TOKEN")
        val hash =
            MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).joinToString("") {
                "%02x".format(it)
            }
        connect().use { db ->
            db.prepareStatement(
                    """INSERT INTO notification_devices(user_id,token_ciphertext,token_sha256) VALUES (?,?,?)
            ON CONFLICT(token_sha256) DO UPDATE SET user_id=excluded.user_id,token_ciphertext=excluded.token_ciphertext,last_seen_at=now(),revoked_at=NULL""",
                )
                .use {
                    it.setObject(1, user)
                    it.setBytes(2, encrypt(token))
                    it.setString(3, hash)
                    it.executeUpdate()
                }
            db.prepareStatement("""UPDATE emergency_challenges SET push_after=now(),push_attempts=0
                WHERE elder_id=? AND notified_at IS NULL AND rejected_at IS NULL AND used_at IS NULL
                AND created_at>now()-interval '7 days' AND push_after<now()-interval '1 minute'""").use {
                it.setObject(1, user)
                it.executeUpdate()
            }
        }
    }

    fun revoke(user: UUID) {
        connect().use { db ->
            db.prepareStatement(
                    "UPDATE notification_devices SET revoked_at=now() WHERE user_id=? AND revoked_at IS NULL",
                )
                .use {
                    it.setObject(1, user)
                    it.executeUpdate()
                }
        }
    }

    fun list(user: UUID): List<Map<String, Any?>> =
        connect().use { db ->
            db.prepareStatement(
                    """SELECT id,request_id,kind,status,created_at FROM notification_jobs
        WHERE recipient_id=? ORDER BY created_at DESC LIMIT 50""",
                )
                .use {
                    it.setObject(1, user)
                    it.executeQuery().use { r ->
                        buildList {
                            while (r.next()) add(
                                mapOf(
                                    "id" to r.getString("id"),
                                    "requestId" to r.getString("request_id"),
                                    "kind" to r.getString("kind"),
                                    "status" to r.getString("status"),
                                    "createdAt" to
                                        r.getTimestamp("created_at").toInstant().toString(),
                                ),
                            )
                        }
                    }
                }
        }

    fun dispatchOne(): Boolean {
        val transport = sender ?: return false
        return connect().use { db ->
            db.autoCommit = false
            try {
                val job =
                    db.createStatement().use {
                        it.executeQuery(
                                "SELECT id,recipient_id,request_id,kind FROM notification_jobs WHERE status='PENDING' AND available_at<=now() ORDER BY available_at,id LIMIT 1 FOR UPDATE SKIP LOCKED",
                            )
                            .use { r ->
                                if (r.next())
                                    listOf(
                                        r.getObject(1, UUID::class.java),
                                        r.getObject(2, UUID::class.java),
                                        r.getObject(3, UUID::class.java),
                                        r.getString(4),
                                    )
                                else null
                            }
                    }
                if (job == null) {
                    db.commit()
                    return@use false
                }
                val eligible =
                    """SELECT d.id,d.token_ciphertext FROM notification_devices d WHERE d.user_id=? AND d.revoked_at IS NULL
                    AND NOT EXISTS(SELECT 1 FROM notification_attempts a WHERE a.device_id=d.id AND a.job_id=? AND a.outcome IN ('SENT','REJECTED'))
                    AND (SELECT count(*) FROM notification_attempts a WHERE a.device_id=d.id AND a.job_id=?)<5"""
                db.prepareStatement(eligible).use { q ->
                    q.setObject(1, job[1])
                    q.setObject(2, job[0])
                    q.setObject(3, job[0])
                    q.executeQuery().use { r ->
                        while (r.next()) {
                            val code = runCatching {
                                transport.send(
                                    decrypt(r.getBytes(2)),
                                    job[2].toString(),
                                    job[3].toString(),
                                )
                            }
                                .getOrDefault(503)
                            db.prepareStatement(
                                    "INSERT INTO notification_attempts(job_id,device_id,outcome,provider_code) VALUES (?,?,?,?)",
                                )
                                .use {
                                    it.setObject(1, job[0])
                                    it.setObject(2, r.getObject(1))
                                    it.setString(
                                        3,
                                        if (code in 200..299) "SENT"
                                        else if (code == 404 || code == 400) "REJECTED"
                                        else "RETRY",
                                    )
                                    it.setString(4, code.toString())
                                    it.executeUpdate()
                                }
                            if (code == 404)
                                db.prepareStatement(
                                        "UPDATE notification_devices SET revoked_at=now() WHERE id=?",
                                    )
                                    .use {
                                        it.setObject(1, r.getObject(1))
                                        it.executeUpdate()
                                    }
                        }
                    }
                }
                val pending =
                    db.prepareStatement(eligible).use { q ->
                        q.setObject(1, job[1])
                        q.setObject(2, job[0])
                        q.setObject(3, job[0])
                        q.executeQuery().use { it.next() }
                    }
                val sent =
                    db.prepareStatement(
                            "SELECT 1 FROM notification_attempts WHERE job_id=? AND outcome='SENT' LIMIT 1",
                        )
                        .use {
                            it.setObject(1, job[0])
                            it.executeQuery().use { r -> r.next() }
                        }
                val attempted =
                    db.prepareStatement(
                            "SELECT 1 FROM notification_attempts WHERE job_id=? LIMIT 1",
                        )
                        .use {
                            it.setObject(1, job[0])
                            it.executeQuery().use { r -> r.next() }
                        }
                val status =
                    if (pending) "PENDING"
                    else if (sent) "SENT" else if (attempted) "FAILED" else "PENDING"
                db.prepareStatement(
                        "UPDATE notification_jobs SET status=?,sent_at=CASE WHEN ? THEN now() ELSE NULL END,available_at=now()+interval '5 minutes' WHERE id=?",
                    )
                    .use {
                        it.setString(1, status)
                        it.setBoolean(2, status == "SENT")
                        it.setObject(3, job[0])
                        it.executeUpdate()
                    }
                db.commit()
                true
            } catch (e: Exception) {
                db.rollback()
                throw e
            }
        }
    }
}

fun Route.notificationRoutes(service: NotificationService) {
    post("/v1/devices") {
        val body = call.receive<DeviceBody>()
        withContext(Dispatchers.IO) { service.register(call.actor().id, body.token) }
        call.respond(HttpStatusCode.NoContent)
    }
    delete("/v1/devices") {
        withContext(Dispatchers.IO) { service.revoke(call.actor().id) }
        call.respond(HttpStatusCode.NoContent)
    }
    get("/v1/notifications") {
        call.respond(withContext(Dispatchers.IO) { service.list(call.actor().id) })
    }
}
