package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

enum class DirectEmailTransport(val wireValue: String, val label: String) {
    DIRECT_SMTP("DIRECT_SMTP", "Direct SMTP (Gmail / Zoho / Custom)"),
    RESEND_API("RESEND_API", "Resend HTTPS API (100 free/day)"),
    BREVO_API("BREVO_API", "Brevo HTTPS API (300 free/day)"),
    FIREBASE_EXTENSION("FIREBASE_EXTENSION", "Firebase Trigger Email (Paid Blaze)");

    companion object {
        fun fromWire(raw: String?): DirectEmailTransport =
            entries.firstOrNull { it.wireValue == raw } ?: DIRECT_SMTP
    }
}

enum class SmtpSecurityMode(val wireValue: String, val label: String, val defaultPort: Int) {
    SSL_TLS("SSL_TLS", "SSL / TLS (Port 465)", 465),
    STARTTLS("STARTTLS", "STARTTLS (Port 587)", 587),
    PLAIN("PLAIN", "Plain SMTP (Port 25)", 25);

    companion object {
        fun fromWire(raw: String?): SmtpSecurityMode =
            entries.firstOrNull { it.wireValue == raw } ?: SSL_TLS
    }
}

data class DirectEmailPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val transport: DirectEmailTransport,
    val host: String,
    val port: Int,
    val securityMode: SmtpSecurityMode,
    val apiEndpoint: String = "",
    val helperTip: String
)

data class DirectEmailConfig(
    val enabled: Boolean = false,
    val transport: DirectEmailTransport = DirectEmailTransport.DIRECT_SMTP,
    val presetId: String = "GMAIL_SSL",
    val smtpHost: String = "smtp.gmail.com",
    val smtpPort: Int = 465,
    val securityMode: SmtpSecurityMode = SmtpSecurityMode.SSL_TLS,
    val username: String = "",
    val hasSavedSecret: Boolean = false,
    val apiEndpoint: String = "https://api.resend.com/emails",
    val autoDispatchLiveEmails: Boolean = true
) {
    val isReadyForDirectSend: Boolean
        get() = enabled && when (transport) {
            DirectEmailTransport.DIRECT_SMTP ->
                smtpHost.isNotBlank() && smtpPort in 1..65535 && username.isNotBlank() && hasSavedSecret
            DirectEmailTransport.RESEND_API, DirectEmailTransport.BREVO_API ->
                hasSavedSecret && apiEndpoint.startsWith("https://", ignoreCase = true)
            DirectEmailTransport.FIREBASE_EXTENSION -> false
        }
}

data class DirectEmailPayload(
    val fromName: String,
    val fromEmail: String,
    val replyToEmail: String?,
    val toEmail: String,
    val toName: String,
    val subject: String,
    val textBody: String,
    val htmlBody: String
)

data class DirectSendResult(
    val success: Boolean,
    val providerSummary: String,
    val messageId: String? = null,
    val latencyMs: Long = 0L,
    val errorDetail: String? = null
)

/**
 * Pure-Kotlin direct email delivery engine supporting:
 * 1. Direct SMTP over SSL/TLS (465) & STARTTLS (587) with AUTH LOGIN / AUTH PLAIN and
 *    multipart/alternative UTF-8 MIME formatting (zero external Mail JAR dependency).
 * 2. HTTPS REST Email Delivery via Resend or Brevo APIs using OkHttp.
 *
 * Security invariants:
 * - Never logs credentials, passwords, or API keys.
 * - Sanitizes all header values against CR/LF/NUL header injection.
 * - Validates HTTPS URLs and blocks loopback/private network SSRF on API endpoints.
 */
object DirectEmailSender {

    val PRESETS: List<DirectEmailPreset> = listOf(
        DirectEmailPreset(
            id = "GMAIL_SSL",
            title = "Gmail SSL (465)",
            subtitle = "FREE • Up to 500 emails/day",
            transport = DirectEmailTransport.DIRECT_SMTP,
            host = "smtp.gmail.com",
            port = 465,
            securityMode = SmtpSecurityMode.SSL_TLS,
            helperTip = "100% Free with any Gmail account. Enable 2-Step Verification on Google Account, open App Passwords, create 'Hire Advocate', and paste the 16-letter code below."
        ),
        DirectEmailPreset(
            id = "GMAIL_TLS",
            title = "Gmail TLS (587)",
            subtitle = "FREE • STARTTLS • Up to 500/day",
            transport = DirectEmailTransport.DIRECT_SMTP,
            host = "smtp.gmail.com",
            port = 587,
            securityMode = SmtpSecurityMode.STARTTLS,
            helperTip = "100% Free STARTTLS fallback on port 587 using your Gmail address and 16-character Google App Password."
        ),
        DirectEmailPreset(
            id = "ZOHO_IN",
            title = "Zoho Mail India",
            subtitle = "smtp.zoho.in • SSL 465",
            transport = DirectEmailTransport.DIRECT_SMTP,
            host = "smtp.zoho.in",
            port = 465,
            securityMode = SmtpSecurityMode.SSL_TLS,
            helperTip = "Use your full Zoho domain email as username and a Zoho App-Specific Password if 2FA is active."
        ),
        DirectEmailPreset(
            id = "OUTLOOK_TLS",
            title = "Microsoft 365",
            subtitle = "smtp.office365.com • 587",
            transport = DirectEmailTransport.DIRECT_SMTP,
            host = "smtp.office365.com",
            port = 587,
            securityMode = SmtpSecurityMode.STARTTLS,
            helperTip = "Ensure Authenticated SMTP is enabled for your Microsoft 365 mailbox in Exchange Admin."
        ),
        DirectEmailPreset(
            id = "HOSTINGER_SSL",
            title = "Custom / cPanel",
            subtitle = "smtp.hostinger.com • 465",
            transport = DirectEmailTransport.DIRECT_SMTP,
            host = "smtp.hostinger.com",
            port = 465,
            securityMode = SmtpSecurityMode.SSL_TLS,
            helperTip = "Replace SMTP Host with your domain mail server (e.g., mail.yourdomain.in) and enter mailbox credentials."
        ),
        DirectEmailPreset(
            id = "RESEND_API",
            title = "Resend API",
            subtitle = "FREE • 100/day (Domain DNS)",
            transport = DirectEmailTransport.RESEND_API,
            host = "api.resend.com",
            port = 443,
            securityMode = SmtpSecurityMode.SSL_TLS,
            apiEndpoint = "https://api.resend.com/emails",
            helperTip = "Free tier gives 3,000 emails/month (100/day) over HTTPS port 443. Paste your Resend API key (re_...) and use a verified sender domain."
        ),
        DirectEmailPreset(
            id = "BREVO_API",
            title = "Brevo API",
            subtitle = "FREE BEST • 300/day (No DNS)",
            transport = DirectEmailTransport.BREVO_API,
            host = "api.brevo.com",
            port = 443,
            securityMode = SmtpSecurityMode.SSL_TLS,
            apiEndpoint = "https://api.brevo.com/v3/smtp/email",
            helperTip = "Best 100% free option with zero domain DNS setup & works on mobile networks (port 443). Paste your Brevo v3 API key (xkeysib-...)."
        )
    )

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,63}$")
    private val BASE64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun isValidEmail(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        return clean.length in 5..150 && EMAIL_REGEX.matches(clean)
    }

    fun sanitizeHeader(raw: String, maxLen: Int = 200): String =
        raw.replace("\r", " ")
            .replace("\n", " ")
            .replace("\u0000", "")
            .trim()
            .take(maxLen)

    fun isSafePublicHttpsUrl(rawUrl: String): Boolean {
        val parsed = runCatching { URL(rawUrl.trim()) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host?.lowercase()?.trim().orEmpty()
        if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
        if (host == "127.0.0.1" || host == "::1" || host == "169.254.169.254") return false
        val ip = runCatching { InetAddress.getByName(host) }.getOrNull()
        if (ip != null && (ip.isLoopbackAddress || ip.isLinkLocalAddress || ip.isSiteLocalAddress || ip.isAnyLocalAddress)) {
            return false
        }
        return true
    }

    fun encodeBase64(bytes: ByteArray, wrap76: Boolean = false): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder((bytes.size * 4) / 3 + 16)
        var i = 0
        var lineLen = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val c0 = b0 ushr 2
            val c1 = ((b0 and 0x03) shl 4) or (b1 ushr 4)
            val c2 = ((b1 and 0x0F) shl 2) or (b2 ushr 6)
            val c3 = b2 and 0x3F

            sb.append(BASE64_ALPHABET[c0])
            sb.append(BASE64_ALPHABET[c1])
            sb.append(if (hasB1) BASE64_ALPHABET[c2] else '=')
            sb.append(if (hasB2) BASE64_ALPHABET[c3] else '=')

            if (wrap76) {
                lineLen += 4
                if (lineLen >= 76 && i + 3 < bytes.size) {
                    sb.append("\r\n")
                    lineLen = 0
                }
            }
            i += 3
        }
        return sb.toString()
    }

    fun encodeRfc2047Utf8(raw: String): String {
        val clean = sanitizeHeader(raw, 240)
        if (clean.all { it.code in 32..126 && it != '=' && it != '?' }) return clean
        val encoded = encodeBase64(clean.toByteArray(StandardCharsets.UTF_8), wrap76 = false)
        return "=?UTF-8?B?$encoded?="
    }

    fun buildMimeDocument(
        payload: DirectEmailPayload,
        messageId: String,
        dateHeader: String = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).format(Date())
    ): String {
        val boundary = "=_HA_Part_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val safeFromName = encodeRfc2047Utf8(payload.fromName.ifBlank { "Hire Advocate Notifications" })
        val safeFromEmail = sanitizeHeader(payload.fromEmail, 150)
        val safeToName = encodeRfc2047Utf8(payload.toName.ifBlank { payload.toEmail.substringBefore("@") })
        val safeToEmail = sanitizeHeader(payload.toEmail, 150)
        val safeReplyTo = payload.replyToEmail?.let { sanitizeHeader(it, 150) }?.takeIf { isValidEmail(it) }
        val safeSubject = encodeRfc2047Utf8(payload.subject.ifBlank { "Notification from Hire Advocate" })

        val textB64 = encodeBase64(
            payload.textBody.ifBlank { payload.subject }.toByteArray(StandardCharsets.UTF_8),
            wrap76 = true
        )
        val htmlSource = payload.htmlBody.ifBlank {
            "<html><body><p>${EmailNotificationEngine.escapeHtml(payload.textBody)}</p></body></html>"
        }
        val htmlB64 = encodeBase64(htmlSource.toByteArray(StandardCharsets.UTF_8), wrap76 = true)

        return buildString(htmlB64.length + textB64.length + 768) {
            append("Date: ").append(sanitizeHeader(dateHeader, 80)).append("\r\n")
            append("From: ").append(safeFromName).append(" <").append(safeFromEmail).append(">\r\n")
            append("To: ").append(safeToName).append(" <").append(safeToEmail).append(">\r\n")
            if (safeReplyTo != null) {
                append("Reply-To: <").append(safeReplyTo).append(">\r\n")
            }
            append("Subject: ").append(safeSubject).append("\r\n")
            append("Message-ID: <").append(sanitizeHeader(messageId, 120)).append(">\r\n")
            append("MIME-Version: 1.0\r\n")
            append("X-Mailer: HireAdvocate-DirectMailer/1.0\r\n")
            append("Content-Type: multipart/alternative; boundary=\"").append(boundary).append("\"\r\n")
            append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: base64\r\n")
            append("\r\n")
            append(textB64).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: text/html; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: base64\r\n")
            append("\r\n")
            append(htmlB64).append("\r\n")
            append("--").append(boundary).append("--\r\n")
        }
    }

    suspend fun verifyConnection(
        config: DirectEmailConfig,
        secret: String
    ): DirectSendResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        when (config.transport) {
            DirectEmailTransport.DIRECT_SMTP -> verifySmtpConnection(config, secret, startMs)
            DirectEmailTransport.RESEND_API, DirectEmailTransport.BREVO_API -> {
                if (secret.trim().length < 8) {
                    DirectSendResult(
                        success = false,
                        providerSummary = config.transport.label,
                        latencyMs = System.currentTimeMillis() - startMs,
                        errorDetail = "Enter a valid ${config.transport.label} secret key before testing."
                    )
                } else if (!isSafePublicHttpsUrl(config.apiEndpoint)) {
                    DirectSendResult(
                        success = false,
                        providerSummary = config.transport.label,
                        latencyMs = System.currentTimeMillis() - startMs,
                        errorDetail = "API endpoint must be a valid public https:// URL."
                    )
                } else {
                    DirectSendResult(
                        success = true,
                        providerSummary = "${config.transport.label} (${config.apiEndpoint})",
                        latencyMs = System.currentTimeMillis() - startMs
                    )
                }
            }
            DirectEmailTransport.FIREBASE_EXTENSION -> DirectSendResult(
                success = false,
                providerSummary = config.transport.label,
                latencyMs = System.currentTimeMillis() - startMs,
                errorDetail = "Firebase Extension relies on server-side Cloud Functions on /mail and does not accept direct app credentials."
            )
        }
    }

    suspend fun sendEmail(
        config: DirectEmailConfig,
        secret: String,
        payload: DirectEmailPayload
    ): DirectSendResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        if (!isValidEmail(payload.toEmail)) {
            return@withContext DirectSendResult(
                success = false,
                providerSummary = config.transport.label,
                errorDetail = "Invalid recipient email address: ${payload.toEmail}"
            )
        }
        val effectiveFromEmail = when {
            config.transport == DirectEmailTransport.DIRECT_SMTP && isValidEmail(config.username) &&
                (config.smtpHost.contains("gmail", ignoreCase = true) || !isValidEmail(payload.fromEmail)) ->
                config.username.trim()
            isValidEmail(payload.fromEmail) -> payload.fromEmail.trim()
            isValidEmail(config.username) -> config.username.trim()
            else -> ""
        }
        if (!isValidEmail(effectiveFromEmail)) {
            return@withContext DirectSendResult(
                success = false,
                providerSummary = config.transport.label,
                errorDetail = "Valid sender email address (From Email or SMTP Username) is required."
            )
        }
        val normalizedPayload = payload.copy(fromEmail = effectiveFromEmail)

        when (config.transport) {
            DirectEmailTransport.DIRECT_SMTP -> sendViaSmtp(config, secret, normalizedPayload, startMs)
            DirectEmailTransport.RESEND_API -> sendViaResendApi(config, secret, normalizedPayload, startMs)
            DirectEmailTransport.BREVO_API -> sendViaBrevoApi(config, secret, normalizedPayload, startMs)
            DirectEmailTransport.FIREBASE_EXTENSION -> DirectSendResult(
                success = false,
                providerSummary = config.transport.label,
                latencyMs = System.currentTimeMillis() - startMs,
                errorDetail = "Direct transport is set to Firebase Trigger Extension. Switch to Direct SMTP, Resend API, or Brevo API to send directly from app."
            )
        }
    }

    private fun verifySmtpConnection(
        config: DirectEmailConfig,
        secret: String,
        startMs: Long
    ): DirectSendResult {
        val host = sanitizeHeader(config.smtpHost, 120)
        val user = sanitizeHeader(config.username, 150)
        if (host.isBlank() || config.smtpPort !in 1..65535) {
            return DirectSendResult(false, "Direct SMTP", errorDetail = "Enter a valid SMTP Host and Port.")
        }
        if (user.isBlank() || secret.isBlank()) {
            return DirectSendResult(false, "Direct SMTP", errorDetail = "Enter both SMTP Username and Password / App Password.")
        }

        var socket: Socket? = null
        return try {
            val conn = openAndAuthenticateSmtp(host, config.smtpPort, config.securityMode, user, secret)
            socket = conn.socket
            runCatching { conn.sendCommand("QUIT", setOf(221, 250)) }
            DirectSendResult(
                success = true,
                providerSummary = "Direct SMTP • $host:${config.smtpPort} (${config.securityMode.wireValue})",
                latencyMs = System.currentTimeMillis() - startMs
            )
        } catch (e: Exception) {
            DirectSendResult(
                success = false,
                providerSummary = "Direct SMTP • $host:${config.smtpPort}",
                latencyMs = System.currentTimeMillis() - startMs,
                errorDetail = mapFriendlyNetworkError(e, host, config.smtpPort)
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun sendViaSmtp(
        config: DirectEmailConfig,
        secret: String,
        payload: DirectEmailPayload,
        startMs: Long
    ): DirectSendResult {
        val host = sanitizeHeader(config.smtpHost, 120)
        val user = sanitizeHeader(config.username, 150)
        if (host.isBlank() || config.smtpPort !in 1..65535) {
            return DirectSendResult(false, "Direct SMTP", errorDetail = "SMTP Host/Port not configured.")
        }
        if (user.isBlank() || secret.isBlank()) {
            return DirectSendResult(false, "Direct SMTP", errorDetail = "SMTP Username or App Password is missing.")
        }

        var socket: Socket? = null
        return try {
            val conn = openAndAuthenticateSmtp(host, config.smtpPort, config.securityMode, user, secret)
            socket = conn.socket

            val envelopeFrom = if (host.contains("gmail", ignoreCase = true) && isValidEmail(user)) {
                user
            } else {
                sanitizeHeader(payload.fromEmail, 150)
            }
            val safeTo = sanitizeHeader(payload.toEmail, 150)
            val domain = envelopeFrom.substringAfter("@", "hireadvocate.in").ifBlank { "hireadvocate.in" }
            val msgId = "ha.${UUID.randomUUID().toString().replace("-", "").take(16)}@$domain"

            conn.sendCommand("MAIL FROM:<$envelopeFrom>", setOf(250))
            conn.sendCommand("RCPT TO:<$safeTo>", setOf(250, 251))
            conn.sendCommand("DATA", setOf(354))

            val mime = buildMimeDocument(payload.copy(fromEmail = envelopeFrom), msgId)
            conn.writer.write(mime)
            if (!mime.endsWith("\r\n")) conn.writer.write("\r\n")
            conn.writer.write(".\r\n")
            conn.writer.flush()
            val dataAck = conn.readReply()
            if (dataAck.code != 250) {
                throw SmtpProtocolException(dataAck.code, dataAck.message)
            }
            runCatching { conn.sendCommand("QUIT", setOf(221, 250)) }

            DirectSendResult(
                success = true,
                providerSummary = "Direct SMTP ($host:${config.smtpPort})",
                messageId = msgId,
                latencyMs = System.currentTimeMillis() - startMs
            )
        } catch (e: Exception) {
            DirectSendResult(
                success = false,
                providerSummary = "Direct SMTP ($host:${config.smtpPort})",
                latencyMs = System.currentTimeMillis() - startMs,
                errorDetail = mapFriendlyNetworkError(e, host, config.smtpPort)
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun sendViaResendApi(
        config: DirectEmailConfig,
        apiKey: String,
        payload: DirectEmailPayload,
        startMs: Long
    ): DirectSendResult {
        val cleanKey = apiKey.trim()
        val endpoint = config.apiEndpoint.trim().ifBlank { "https://api.resend.com/emails" }
        if (cleanKey.isBlank()) {
            return DirectSendResult(false, "Resend API", errorDetail = "Resend API key is missing.")
        }
        if (!isSafePublicHttpsUrl(endpoint)) {
            return DirectSendResult(false, "Resend API", errorDetail = "Invalid HTTPS API endpoint URL.")
        }
        return try {
            val fromStr = "${sanitizeHeader(payload.fromName, 100)} <${sanitizeHeader(payload.fromEmail, 150)}>"
            val json = JSONObject().apply {
                put("from", fromStr)
                put("to", JSONArray().put(sanitizeHeader(payload.toEmail, 150)))
                payload.replyToEmail?.takeIf { isValidEmail(it) }?.let { put("reply_to", sanitizeHeader(it, 150)) }
                put("subject", sanitizeHeader(payload.subject, 200))
                put("text", payload.textBody)
                put("html", payload.htmlBody)
            }
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $cleanKey")
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val parsedId = runCatching { JSONObject(body).optString("id") }.getOrNull()?.takeIf { it.isNotBlank() }
                    DirectSendResult(
                        success = true,
                        providerSummary = "Resend HTTPS API",
                        messageId = parsedId,
                        latencyMs = System.currentTimeMillis() - startMs
                    )
                } else {
                    val msg = runCatching { JSONObject(body).optString("message") }.getOrNull()?.ifBlank { body } ?: body
                    DirectSendResult(
                        success = false,
                        providerSummary = "Resend HTTPS API",
                        latencyMs = System.currentTimeMillis() - startMs,
                        errorDetail = "Resend HTTP ${resp.code}: ${msg.take(260)}"
                    )
                }
            }
        } catch (e: Exception) {
            DirectSendResult(
                success = false,
                providerSummary = "Resend HTTPS API",
                latencyMs = System.currentTimeMillis() - startMs,
                errorDetail = e.localizedMessage ?: "Failed to call Resend API."
            )
        }
    }

    private fun sendViaBrevoApi(
        config: DirectEmailConfig,
        apiKey: String,
        payload: DirectEmailPayload,
        startMs: Long
    ): DirectSendResult {
        val cleanKey = apiKey.trim()
        val endpoint = config.apiEndpoint.trim().ifBlank { "https://api.brevo.com/v3/smtp/email" }
        if (cleanKey.isBlank()) {
            return DirectSendResult(false, "Brevo API", errorDetail = "Brevo API key is missing.")
        }
        if (!isSafePublicHttpsUrl(endpoint)) {
            return DirectSendResult(false, "Brevo API", errorDetail = "Invalid HTTPS API endpoint URL.")
        }
        return try {
            val json = JSONObject().apply {
                put("sender", JSONObject().apply {
                    put("name", sanitizeHeader(payload.fromName.ifBlank { "Hire Advocate" }, 100))
                    put("email", sanitizeHeader(payload.fromEmail, 150))
                })
                put("to", JSONArray().put(JSONObject().apply {
                    put("email", sanitizeHeader(payload.toEmail, 150))
                    if (payload.toName.isNotBlank()) put("name", sanitizeHeader(payload.toName, 100))
                }))
                payload.replyToEmail?.takeIf { isValidEmail(it) }?.let {
                    put("replyTo", JSONObject().put("email", sanitizeHeader(it, 150)))
                }
                put("subject", sanitizeHeader(payload.subject, 200))
                put("textContent", payload.textBody)
                put("htmlContent", payload.htmlBody)
            }
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("api-key", cleanKey)
                .addHeader("accept", "application/json")
                .addHeader("Content-Type", "application/json")
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val parsedId = runCatching { JSONObject(body).optString("messageId") }.getOrNull()?.takeIf { it.isNotBlank() }
                    DirectSendResult(
                        success = true,
                        providerSummary = "Brevo HTTPS API",
                        messageId = parsedId,
                        latencyMs = System.currentTimeMillis() - startMs
                    )
                } else {
                    val msg = runCatching { JSONObject(body).optString("message") }.getOrNull()?.ifBlank { body } ?: body
                    DirectSendResult(
                        success = false,
                        providerSummary = "Brevo HTTPS API",
                        latencyMs = System.currentTimeMillis() - startMs,
                        errorDetail = "Brevo HTTP ${resp.code}: ${msg.take(260)}"
                    )
                }
            }
        } catch (e: Exception) {
            DirectSendResult(
                success = false,
                providerSummary = "Brevo HTTPS API",
                latencyMs = System.currentTimeMillis() - startMs,
                errorDetail = e.localizedMessage ?: "Failed to call Brevo API."
            )
        }
    }

    private class SmtpProtocolException(val code: Int, val detail: String) : Exception("SMTP $code: $detail")

    private data class SmtpReply(val code: Int, val message: String, val lines: List<String>)

    private class SmtpConnection(
        var socket: Socket,
        var reader: BufferedReader,
        var writer: BufferedWriter
    ) {
        fun readReply(): SmtpReply {
            val lines = mutableListOf<String>()
            var lastCode = -1
            while (true) {
                val line = reader.readLine() ?: throw SmtpProtocolException(-1, "SMTP server closed connection unexpectedly.")
                lines.add(line)
                if (line.length >= 3) {
                    val code = line.substring(0, 3).toIntOrNull()
                    if (code != null) lastCode = code
                }
                if (line.length < 4 || line[3] == ' ') break
            }
            return SmtpReply(lastCode, lines.joinToString(" | "), lines)
        }

        fun sendCommand(cmd: String, expectedCodes: Set<Int>): SmtpReply {
            writer.write(cmd)
            writer.write("\r\n")
            writer.flush()
            val reply = readReply()
            if (reply.code !in expectedCodes) {
                throw SmtpProtocolException(reply.code, reply.message)
            }
            return reply
        }

        fun rebindSocket(newSocket: Socket) {
            socket = newSocket
            reader = BufferedReader(InputStreamReader(BufferedInputStream(newSocket.getInputStream()), StandardCharsets.UTF_8))
            writer = BufferedWriter(OutputStreamWriter(BufferedOutputStream(newSocket.getOutputStream()), StandardCharsets.UTF_8))
        }
    }

    private fun openAndAuthenticateSmtp(
        host: String,
        port: Int,
        securityMode: SmtpSecurityMode,
        username: String,
        secret: String
    ): SmtpConnection {
        val rawSocket = Socket()
        rawSocket.connect(InetSocketAddress(host, port), 15_000)
        rawSocket.soTimeout = 20_000

        val initialSocket: Socket = if (securityMode == SmtpSecurityMode.SSL_TLS) {
            val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val ssl = sslFactory.createSocket(rawSocket, host, port, true) as SSLSocket
            ssl.soTimeout = 20_000
            ssl.startHandshake()
            ssl
        } else {
            rawSocket
        }

        val conn = SmtpConnection(
            socket = initialSocket,
            reader = BufferedReader(InputStreamReader(BufferedInputStream(initialSocket.getInputStream()), StandardCharsets.UTF_8)),
            writer = BufferedWriter(OutputStreamWriter(BufferedOutputStream(initialSocket.getOutputStream()), StandardCharsets.UTF_8))
        )

        val banner = conn.readReply()
        if (banner.code != 220) {
            throw SmtpProtocolException(banner.code, banner.message)
        }

        var ehloReply = conn.sendCommand("EHLO hireadvocate.app", setOf(250))

        if (securityMode == SmtpSecurityMode.STARTTLS) {
            conn.sendCommand("STARTTLS", setOf(220))
            val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val tlsSocket = sslFactory.createSocket(conn.socket, host, port, true) as SSLSocket
            tlsSocket.soTimeout = 20_000
            tlsSocket.startHandshake()
            conn.rebindSocket(tlsSocket)
            ehloReply = conn.sendCommand("EHLO hireadvocate.app", setOf(250))
        }

        val caps = ehloReply.lines.joinToString(" ").uppercase(Locale.US)
        val supportsLogin = caps.contains("AUTH") && caps.contains("LOGIN")
        val supportsPlain = caps.contains("AUTH") && caps.contains("PLAIN")

        if (supportsLogin || !supportsPlain) {
            conn.sendCommand("AUTH LOGIN", setOf(334))
            val userB64 = encodeBase64(username.toByteArray(StandardCharsets.UTF_8))
            conn.sendCommand(userB64, setOf(334))
            val passB64 = encodeBase64(secret.toByteArray(StandardCharsets.UTF_8))
            conn.sendCommand(passB64, setOf(235))
        } else {
            val plainToken = "\u0000$username\u0000$secret".toByteArray(StandardCharsets.UTF_8)
            val plainB64 = encodeBase64(plainToken)
            conn.sendCommand("AUTH PLAIN $plainB64", setOf(235))
        }

        return conn
    }

    private fun mapFriendlyNetworkError(e: Exception, host: String, port: Int): String {
        if (e is SmtpProtocolException) {
            val lower = e.detail.lowercase(Locale.US)
            return when {
                e.code == 535 && (host.contains("gmail", ignoreCase = true) || lower.contains("username and password not accepted") || lower.contains("badcredentials")) ->
                    "Authentication failed (SMTP 535). For Gmail, generate a 16-character App Password (Google Account → Security → 2-Step Verification → App Passwords) and paste that here."
                e.code == 535 ->
                    "SMTP Login rejected (535). Verify your SMTP Username and Password / App Password."
                e.code == 530 || e.code == 534 ->
                    "TLS or Authentication required (SMTP ${e.code}). Switch Security Mode to SSL/TLS (465) or STARTTLS (587)."
                else -> "SMTP Error ${e.code}: ${e.detail.take(240)}"
            }
        }
        return when (e) {
            is UnknownHostException -> "Cannot resolve SMTP server '$host'. Check the hostname and internet connection."
            is ConnectException -> "Connection refused by $host:$port. Try Port 465 (SSL/TLS) or Port 587 (STARTTLS), or use Resend/Brevo HTTPS API."
            is SocketTimeoutException -> "Connection timed out to $host:$port. Mobile carrier/Wi-Fi may block SMTP port $port — try Port 465 or Resend/Brevo HTTPS API."
            is SSLException -> "TLS/SSL handshake failed on $host:$port (${e.localizedMessage ?: "security mismatch"}). Try switching between SSL/TLS (465) and STARTTLS (587)."
            else -> e.localizedMessage ?: "Unexpected SMTP error connecting to $host:$port."
        }
    }
}
