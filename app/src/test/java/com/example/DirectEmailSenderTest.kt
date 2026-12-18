package com.example

import com.example.core.DirectEmailConfig
import com.example.core.DirectEmailPayload
import com.example.core.DirectEmailSender
import com.example.core.DirectEmailTransport
import com.example.core.EmailNotificationEngine
import com.example.core.SmtpSecurityMode
import com.example.data.EmailSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class DirectEmailSenderTest {

    @Test
    fun sanitizeHeader_stripsCrLfAndNullBytes() {
        val raw = "Urgent Notice\r\nBcc: attacker@evil.com\n\u0000"
        val sanitized = DirectEmailSender.sanitizeHeader(raw)
        assertFalse(sanitized.contains("\r"))
        assertFalse(sanitized.contains("\n"))
        assertFalse(sanitized.contains("\u0000"))
        assertEquals("Urgent Notice  Bcc: attacker@evil.com", sanitized)
    }

    @Test
    fun isSafePublicHttpsUrl_blocksLocalhostPrivateAndHttp() {
        assertTrue(DirectEmailSender.isSafePublicHttpsUrl("https://api.resend.com/emails"))
        assertTrue(DirectEmailSender.isSafePublicHttpsUrl("https://api.brevo.com/v3/smtp/email"))
        assertFalse(DirectEmailSender.isSafePublicHttpsUrl("http://api.resend.com/emails"))
        assertFalse(DirectEmailSender.isSafePublicHttpsUrl("https://localhost/send"))
        assertFalse(DirectEmailSender.isSafePublicHttpsUrl("https://127.0.0.1:8080/send"))
        assertFalse(DirectEmailSender.isSafePublicHttpsUrl("https://169.254.169.254/latest/meta-data"))
        assertFalse(DirectEmailSender.isSafePublicHttpsUrl("https://10.0.0.5/relay"))
    }

    @Test
    fun buildMimeDocument_formatsMultipartAlternativeAndRfc2047Subject() {
        val mime = DirectEmailSender.buildMimeDocument(
            payload = DirectEmailPayload(
                fromName = "Hire Advocate Desk",
                fromEmail = "admin@hireadvocate.in",
                replyToEmail = "support@hireadvocate.in",
                toEmail = "client@example.com",
                toName = "Ramesh Patel",
                subject = "Payout Settled ₹15,000",
                textBody = "Dear Ramesh, Payout settled.",
                htmlBody = "<html><body><p>Dear Ramesh, Payout settled.</p></body></html>"
            ),
            messageId = "test123@hireadvocate.in",
            dateHeader = "Thu, 18 Dec 2026 10:00:00 +0000"
        )
        assertTrue(mime.contains("MIME-Version: 1.0"))
        assertTrue(mime.contains("Content-Type: multipart/alternative; boundary="))
        assertTrue(mime.contains("Content-Type: text/plain; charset=UTF-8"))
        assertTrue(mime.contains("Content-Type: text/html; charset=UTF-8"))
        assertTrue(mime.contains("Subject: =?UTF-8?B?"))
        assertTrue(mime.contains("Reply-To: <support@hireadvocate.in>"))
    }

    @Test
    fun buildCustomAdminEmail_escapesHtmlAndPreservesReferenceId() {
        val settings = EmailSettings(senderName = "Hire Advocate Admin")
        val rendered = EmailNotificationEngine.buildCustomAdminEmail(
            settings = settings,
            recipientName = "<img src=x onerror=alert(1)>Priya",
            subject = "Compliance\r\nUpdate",
            bodyParagraphs = "Hello\n<script>hack()</script>",
            categoryLabel = "Grievance & Compliance",
            referenceId = "CMP-908"
        )
        assertEquals("Compliance  Update", rendered.subject)
        assertFalse(rendered.html.contains("<script>"))
        assertFalse(rendered.html.contains("<img "))
        assertTrue(rendered.html.contains("&lt;script&gt;hack()&lt;/script&gt;"))
        assertTrue(rendered.text.contains("CMP-908"))
    }

    @Test
    fun directSmtpSend_completesProtocolHandshakeWithLocalServerSocket() = runBlocking {
        val serverSocket = ServerSocket(0)
        val port = serverSocket.localPort
        val receivedCommands = mutableListOf<String>()
        val capturedData = AtomicReference("")
        val doneLatch = CountDownLatch(1)

        val serverThread = Thread {
            serverSocket.use { ss ->
                ss.accept().use { client ->
                    val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))
                    fun reply(line: String) {
                        writer.write(line)
                        writer.write("\r\n")
                        writer.flush()
                    }
                    reply("220 localhost ESMTP TestReady")
                    while (true) {
                        val cmd = reader.readLine() ?: break
                        receivedCommands.add(cmd)
                        when {
                            cmd.startsWith("EHLO") -> {
                                reply("250-localhost Hello")
                                reply("250 AUTH LOGIN PLAIN")
                            }
                            cmd == "AUTH LOGIN" -> reply("334 VXNlcm5hbWU6")
                            cmd == DirectEmailSender.encodeBase64("sender@example.com".toByteArray(StandardCharsets.UTF_8)) ->
                                reply("334 UGFzc3dvcmQ6")
                            cmd == DirectEmailSender.encodeBase64("app-pass-1234".toByteArray(StandardCharsets.UTF_8)) ->
                                reply("235 2.7.0 Authentication successful")
                            cmd.startsWith("MAIL FROM:") -> reply("250 2.1.0 OK")
                            cmd.startsWith("RCPT TO:") -> reply("250 2.1.5 OK")
                            cmd == "DATA" -> {
                                reply("354 End data with <CR><LF>.<CR><LF>")
                                val dataSb = StringBuilder()
                                while (true) {
                                    val dataLine = reader.readLine() ?: break
                                    if (dataLine == ".") break
                                    dataSb.appendLine(dataLine)
                                }
                                capturedData.set(dataSb.toString())
                                reply("250 2.0.0 Queued for delivery")
                            }
                            cmd == "QUIT" -> {
                                reply("221 Bye")
                                break
                            }
                            else -> reply("500 Unknown command: $cmd")
                        }
                    }
                }
            }
            doneLatch.countDown()
        }
        serverThread.start()

        val config = DirectEmailConfig(
            enabled = true,
            transport = DirectEmailTransport.DIRECT_SMTP,
            smtpHost = "127.0.0.1",
            smtpPort = port,
            securityMode = SmtpSecurityMode.PLAIN,
            username = "sender@example.com",
            hasSavedSecret = true
        )
        val result = DirectEmailSender.sendEmail(
            config = config,
            secret = "app-pass-1234",
            payload = DirectEmailPayload(
                fromName = "Hire Advocate",
                fromEmail = "sender@example.com",
                replyToEmail = "reply@example.com",
                toEmail = "advocate@example.com",
                toName = "Adv. Mehta",
                subject = "Direct SMTP Unit Test",
                textBody = "Plain text body verified.",
                htmlBody = "<html><body><b>HTML body verified.</b></body></html>"
            )
        )

        assertTrue("Expected server thread to finish", doneLatch.await(5, TimeUnit.SECONDS))
        assertTrue("Expected SMTP send success, got error=${result.errorDetail}", result.success)
        assertTrue(receivedCommands.any { it.startsWith("MAIL FROM:<sender@example.com>") })
        assertTrue(receivedCommands.any { it.startsWith("RCPT TO:<advocate@example.com>") })
        assertTrue(capturedData.get().contains("Subject: Direct SMTP Unit Test"))
        assertTrue(capturedData.get().contains("multipart/alternative"))
    }
}
