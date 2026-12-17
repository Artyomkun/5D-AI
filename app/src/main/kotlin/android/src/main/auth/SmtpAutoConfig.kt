package android.src.main.auth

import android.util.Log
import org.xbill.DNS.Lookup
import org.xbill.DNS.MXRecord
import org.xbill.DNS.Type

data class SmtpSettings(
    val host: String,
    val port: Int,
    val from: String,
)

object SmtpAutoConfig {
    const val DEFAULT_FROM = "noreply@5d.ai"
    private const val TAG = "SmtpAutoConfig"
    private val PROVIDERS = mapOf(
        "gmail.com" to SmtpSettings("smtp.gmail.com", 587, DEFAULT_FROM),
        "googlemail.com" to SmtpSettings("smtp.gmail.com", 587, DEFAULT_FROM),
        "yahoo.com" to SmtpSettings("smtp.mail.yahoo.com", 587, DEFAULT_FROM),
        "yahoo.co.uk" to SmtpSettings("smtp.mail.yahoo.com", 587, DEFAULT_FROM),
        "outlook.com" to SmtpSettings("smtp.office365.com", 587, DEFAULT_FROM),
        "hotmail.com" to SmtpSettings("smtp.office365.com", 587, DEFAULT_FROM),
        "live.com" to SmtpSettings("smtp.office365.com", 587, DEFAULT_FROM),
        "office365.com" to SmtpSettings("smtp.office365.com", 587, DEFAULT_FROM),
        "mail.ru" to SmtpSettings("smtp.mail.ru", 465, DEFAULT_FROM),
        "list.ru" to SmtpSettings("smtp.mail.ru", 465, DEFAULT_FROM),
        "bk.ru" to SmtpSettings("smtp.mail.ru", 465, DEFAULT_FROM),
        "inbox.ru" to SmtpSettings("smtp.mail.ru", 465, DEFAULT_FROM),
        "yandex.ru" to SmtpSettings("smtp.yandex.ru", 465, DEFAULT_FROM),
        "yandex.com" to SmtpSettings("smtp.yandex.ru", 465, DEFAULT_FROM),
        "yandex.by" to SmtpSettings("smtp.yandex.ru", 465, DEFAULT_FROM),
        "yandex.kz" to SmtpSettings("smtp.yandex.ru", 465, DEFAULT_FROM),
        "rambler.ru" to SmtpSettings("smtp.rambler.ru", 465, DEFAULT_FROM),
    )

    fun settingsForEmail(fromEmail: String): SmtpSettings {
        val domain = fromEmail.substringAfterLast('@').lowercase()
        return PROVIDERS[domain] ?: mxFallback(domain)
    }

    private fun mxFallback(domain: String): SmtpSettings {
        return try {
            val records = Lookup(domain, Type.MX).run()
            val mxRecords = records?.filterIsInstance<MXRecord>() ?: emptyList()
            val best = mxRecords.maxByOrNull { it.getPriority() }
            val host = best?.getTarget()?.toString()?.removeSuffix(".") ?: domain
            SmtpSettings(host, 587, DEFAULT_FROM)
        } catch (e: Exception) {
            Log.w(TAG, "MX lookup failed for $domain, using $domain:587", e)
            SmtpSettings(domain, 587, DEFAULT_FROM)
        }
    }
}