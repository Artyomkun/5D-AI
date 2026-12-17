
package android.src.main.auth

import android.util.Log
import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.MessagingException
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import org.xbill.DNS.Lookup
import org.xbill.DNS.MXRecord
import org.xbill.DNS.Type
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Properties

class SmtpEmailSender private constructor(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val pass: String,
    val from: String
) {

    companion object {
        const val TAG = "SmtpEmailSender"
        private const val MAX_SMTP_ATTEMPTS = 3
        private const val SMTP_RETRY_DELAY_MS = 2000L

        fun getInstance(
            host: String,
            port: Int,
            user: String,
            pass: String,
            from: String
        ): SmtpEmailSender {
            return SmtpEmailSender(host, port, user, pass, from)
        }
    }

    private enum class DomainStatus {
        VALID,
        INVALID,
        UNKNOWN
    }

    private fun validateEmailSyntax(email: String): Boolean {
        return try {
            val address = InternetAddress(email, true)
            address.validate()
            address.address == email
        } catch (_: Exception) {
            false
        }
    }

    private fun validateDomain(domain: String): DomainStatus {
        return try {
            val mxRecords = Lookup(domain, Type.MX).run()

            if (mxRecords != null && mxRecords.isNotEmpty()) {
                return DomainStatus.VALID
            }

            val addresses = try {
                InetAddress.getAllByName(domain)
            } catch (_: UnknownHostException) {
                return DomainStatus.INVALID
            }

            if (addresses.isNotEmpty()) {
                DomainStatus.VALID
            } else {
                DomainStatus.INVALID
            }
        } catch (e: UnknownHostException) {
            DomainStatus.UNKNOWN
        } catch (e: Exception) {
            Log.w(TAG, "DNS validation inconclusive for $domain", e)
            DomainStatus.UNKNOWN
        }
    }

    fun sendOtpCode(
        to: String,
        code: String,
        challengeId: String
    ): Boolean {
        if (user.isBlank() || pass.isBlank()) {
            Log.w(TAG, "SMTP credentials not configured")
            return false
        }

        if (!validateEmailSyntax(to)) {
            Log.w(TAG, "Invalid recipient email syntax")
            return false
        }

        val domain = to.substringAfterLast('@')
        when (validateDomain(domain)) {
            DomainStatus.INVALID -> {
                Log.w(TAG, "Recipient domain cannot receive email")
                return false
            }

            DomainStatus.UNKNOWN -> {
                Log.w(TAG, "Recipient domain DNS status is unknown; allowing SMTP attempt")
            }

            DomainStatus.VALID -> Unit
        }

        val props = Properties().apply {
            put("mail.smtp.auth", "true")
            put("mail.smtp.starttls.enable", "true")
            put("mail.smtp.host", host)
            put("mail.smtp.port", port.toString())
            put("mail.smtp.user", user)
        }

        val session = Session.getInstance(
            props,
            object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication {
                    return PasswordAuthentication(user, pass)
                }
            }
        )

        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(from as String?))
            setRecipients(Message.RecipientType.TO, to)
            subject = "Код подтверждения"
            setText(
                """Ваш код подтверждения: $code

Идентификатор запроса: $challengeId

Код действителен 5 минут. Не передавайте его третьим лицам."""
            )
        }

        var lastError: Exception? = null
        for (attempt in 0 until MAX_SMTP_ATTEMPTS) {
            try {
                Transport.send(message)
                Log.i(TAG, "OTP email accepted by SMTP for recipient (попытка ${attempt + 1}/$MAX_SMTP_ATTEMPTS)")
                return true
            } catch (e: MessagingException) {
                lastError = e
                Log.w(TAG, "SMTP сервер не отвечает, попытка ${attempt + 1}/$MAX_SMTP_ATTEMPTS ($host:$port)", e)
                if (attempt < MAX_SMTP_ATTEMPTS - 1) {
                    Thread.sleep(SMTP_RETRY_DELAY_MS)
                }
            }
        }

        Log.e(TAG, "Не удалось отправить OTP email после $MAX_SMTP_ATTEMPTS попыток на $host:$port, получатель $to", lastError)
        return false
    }
}
