package pe.nonno.backend.identity

import jakarta.mail.Message
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import java.util.Properties
import java.security.SecureRandom
import java.sql.Connection
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class EmailDestination(val email: String)
data class DemoEmailDestination(val email: String, val dni: String)

fun interface VerificationSender {
    fun send(email: String, code: String)
}

object GmailSender : VerificationSender {
    private val session = Session.getInstance(Properties().apply {
        setProperty("mail.smtp.host", "smtp.gmail.com")
        setProperty("mail.smtp.port", "465")
        setProperty("mail.smtp.ssl.enable", "true")
        setProperty("mail.smtp.ssl.checkserveridentity", "true")
        setProperty("mail.smtp.auth", "true")
        setProperty("mail.smtp.connectiontimeout", "2500")
        setProperty("mail.smtp.timeout", "4000")
        setProperty("mail.smtp.writetimeout", "4000")
        setProperty("mail.smtp.quitwait", "false")
    })

    override fun send(email: String, code: String) {
        val user = System.getenv("SMTP_USER")?.trim()
        val password = System.getenv("SMTP_PASSWORD")?.replace(" ", "")
        if (user.isNullOrBlank() || password.isNullOrBlank()) throw AuthProblem(503, "EMAIL_DISABLED")
        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(user, "NONNO", "UTF-8"))
            setRecipient(Message.RecipientType.TO, InternetAddress(email, true))
            setSubject("Verifica tu correo en Nonno", "UTF-8")
            setText("Tu código de Nonno es $code. Vence en 10 minutos. No lo compartas. Si no lo solicitaste, ignora este correo.", "UTF-8")
        }
        Transport.send(message, user, password)
    }
}

internal class EmailVerification(
    private val connect: () -> Connection,
    secret: String,
    private val sender: VerificationSender,
) {
    private val key = SecretKeySpec(secret.toByteArray(), "HmacSHA256")
    private val random = SecureRandom()

    private fun hash(email: String, code: String, dni: String?): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key)
        val purpose = if (dni == null) "verify-email" else "volunteer-dni:$dni"
        return Base64.getEncoder().encodeToString(mac.doFinal("$purpose:$email:$code".toByteArray()))
    }

    fun send(address: String, dni: String? = null) {
        val email = address.trim().lowercase()
        if (email.length > 254 || !email.matches(Regex("[^\\s@,;<>]+@[^\\s@,;<>]+\\.[^\\s@,;<>]+")))
            throw AuthProblem(400, "INVALID_EMAIL")
        val code = random.nextInt(1_000_000).toString().padStart(6, '0')
        val digest = hash(email, code, dni)
        connect().use { db ->
            db.prepareStatement("""INSERT INTO email_verifications(email,code_hash) VALUES (?,?)
                ON CONFLICT(email) DO UPDATE SET code_hash=excluded.code_hash,sent_at=now(),attempts=0
                WHERE email_verifications.sent_at <= now()-interval '1 minute'""").use {
                it.setString(1, email)
                it.setString(2, digest)
                if (it.executeUpdate() == 0) throw AuthProblem(429, "EMAIL_COOLDOWN")
            }
        }
        try {
            sender.send(email, code)
        } catch (error: Exception) {
            connect().use { db ->
                db.prepareStatement("DELETE FROM email_verifications WHERE email=? AND code_hash=?").use {
                    it.setString(1, email)
                    it.setString(2, digest)
                    it.executeUpdate()
                }
            }
            throw AuthProblem(503, "EMAIL_FAILED")
        }
    }

    fun consume(email: String, code: String, dni: String? = null) {
        if (!code.matches(Regex("[0-9]{6}"))) throw AuthProblem(422, "INVALID_CODE")
        // One atomic update counts failures and invalidates a successful code before any replay.
        val valid = connect().use { db ->
            db.prepareStatement("""UPDATE email_verifications
                SET attempts=attempts+1, code_hash=CASE WHEN code_hash=? THEN '' ELSE code_hash END
                WHERE email=? AND sent_at>now()-interval '10 minutes' AND attempts<5 AND code_hash<>''
                RETURNING code_hash=''""").use {
                it.setString(1, hash(email, code, dni))
                it.setString(2, email)
                it.executeQuery().use { rows -> rows.next() && rows.getBoolean(1) }
            }
        }
        if (!valid) throw AuthProblem(422, "INVALID_CODE")
    }
}
