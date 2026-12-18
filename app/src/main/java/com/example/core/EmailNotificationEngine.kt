package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.EmailEventType
import com.example.data.EmailSettings

/**
 * Privilege-safe transactional email template builder & local mail client fallback engine.
 *
 * Strict Legal & Security Invariants:
 * 1. BSA 2023 Section 132 Privilege Guard: NEVER include private attorney-client chat bodies
 *    or confidential case file contents in emails. Only transactional metadata (amounts, invoice
 *    numbers, UTRs, stage labels, SHA-256 hashes, matter titles) is formatted.
 * 2. XSS Protection: All dynamic values injected into HTML templates are strictly escaped via
 *    [escapeHtml].
 * 3. Firebase Trigger Email Compatibility: Produces exact `message: { subject, text, html }`
 *    payload expected by the official `firebase/firestore-send-email` extension.
 */
object EmailNotificationEngine {

    data class RenderedEmail(
        val subject: String,
        val text: String,
        val html: String,
        val summaryPreview: String
    )

    fun escapeHtml(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun buildEmail(
        settings: EmailSettings,
        eventType: EmailEventType,
        recipientName: String,
        headline: String,
        introLine: String,
        details: List<Pair<String, String>>,
        ctaHint: String = "Open Hire Advocate app to review complete records and official receipts.",
        referenceId: String? = null
    ): RenderedEmail {
        val safeRecipient = recipientName.trim().ifBlank { "Valued User" }.take(100)
        val sandboxPrefix = if (settings.sandboxHoldMode) "[SANDBOX TEST] " else ""
        val rawSubject = "$sandboxPrefix${eventType.label}: $headline"
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
            .take(195)

        val cleanDetails = details
            .filter { it.first.isNotBlank() && it.second.isNotBlank() }
            .take(12)

        val summaryPreview = buildString {
            append(headline.trim())
            if (cleanDetails.isNotEmpty()) {
                append(" • ")
                append(cleanDetails.take(2).joinToString(" | ") { "${it.first}: ${it.second}" })
            }
        }.take(380)

        val plainText = buildString {
            if (settings.sandboxHoldMode) {
                appendLine("=== SANDBOX TESTING NOTICE (No live funds / test dispatch) ===")
                appendLine()
            }
            appendLine("Dear $safeRecipient,")
            appendLine()
            appendLine(headline.trim())
            appendLine(introLine.trim())
            appendLine()
            if (cleanDetails.isNotEmpty()) {
                appendLine("Transaction / Record Summary:")
                cleanDetails.forEach { (k, v) ->
                    appendLine("• ${k.trim()}: ${v.trim()}")
                }
                appendLine()
            }
            if (!referenceId.isNullOrBlank()) {
                appendLine("Reference ID: ${referenceId.trim()}")
                appendLine()
            }
            appendLine(ctaHint.trim())
            appendLine()
            appendLine("Regards,")
            appendLine(settings.senderName.ifBlank { "Hire Advocate Notifications" })
            appendLine("Reply-To: ${settings.replyToEmail}")
            appendLine("---")
            appendLine(settings.footerLegalText)
        }.take(3950)

        val accentColor = when (eventType) {
            EmailEventType.PAYMENT_FUNDED,
            EmailEventType.PAYMENT_RELEASED,
            EmailEventType.WITHDRAWAL_SETTLED,
            EmailEventType.AGREEMENT_DUAL_SIGNED,
            EmailEventType.CASE_BID_AWARDED -> "#1B5E20"
            EmailEventType.WITHDRAWAL_FAILED,
            EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
            EmailEventType.SECURITY_ALERT,
            EmailEventType.CASE_REQUIREMENT_MODERATED -> "#B71C1C"
            EmailEventType.PAYMENT_REFUNDED,
            EmailEventType.DISPUTE_RESOLVED,
            EmailEventType.CASE_BID_SHORTLISTED -> "#B27A1E"
            else -> "#102442"
        }

        val sandboxBannerHtml = if (settings.sandboxHoldMode) {
            """
            <div style="background:#FFF8E1;border-bottom:1px solid #F3D19C;padding:10px 24px;font-size:12px;color:#7A4F01;font-weight:600;">
              SANDBOX TESTING MODE &bull; Generated for verification &amp; outbox testing before live SMTP / payment activation.
            </div>
            """.trimIndent()
        } else {
            ""
        }

        val detailRowsHtml = cleanDetails.joinToString("\n") { (k, v) ->
            """
            <tr>
              <td style="padding:8px 12px;border-bottom:1px solid #ECEFF4;color:#5B677A;font-size:13px;width:42%;">${escapeHtml(k)}</td>
              <td style="padding:8px 12px;border-bottom:1px solid #ECEFF4;color:#102442;font-size:13px;font-weight:600;">${escapeHtml(v)}</td>
            </tr>
            """.trimIndent()
        }

        val refHtml = if (!referenceId.isNullOrBlank()) {
            """<p style="margin:12px 0 0 0;font-size:12px;color:#64748B;">Reference ID: <strong>${escapeHtml(referenceId.trim())}</strong></p>"""
        } else {
            ""
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <body style="margin:0;padding:24px;background:#F4F6FA;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Arial,sans-serif;color:#1E293B;">
              <div style="max-width:600px;margin:0 auto;background:#FFFFFF;border-radius:14px;overflow:hidden;border:1px solid #E2E8F0;">
                <div style="background:#102442;padding:20px 24px;border-bottom:3px solid #C5A059;">
                  <div style="font-size:11px;letter-spacing:1.2px;text-transform:uppercase;color:#E7D3A3;font-weight:700;">${escapeHtml(settings.senderName)}</div>
                  <div style="font-size:20px;font-weight:700;color:#FFFFFF;margin-top:4px;">${escapeHtml(eventType.label)}</div>
                </div>
                $sandboxBannerHtml
                <div style="padding:24px;">
                  <p style="margin:0 0 12px 0;font-size:14px;color:#334155;">Dear <strong>${escapeHtml(safeRecipient)}</strong>,</p>
                  <div style="border-left:4px solid $accentColor;padding:10px 14px;background:#F8FAFC;border-radius:6px;margin-bottom:16px;">
                    <div style="font-size:15px;font-weight:700;color:#102442;">${escapeHtml(headline)}</div>
                    <div style="font-size:13px;color:#475569;margin-top:4px;line-height:1.5;">${escapeHtml(introLine)}</div>
                  </div>
                  <table style="width:100%;border-collapse:collapse;margin-top:12px;background:#FFFFFF;border:1px solid #E2E8F0;border-radius:8px;">
                    $detailRowsHtml
                  </table>
                  $refHtml
                  <p style="margin:18px 0 0 0;font-size:13px;color:#334155;line-height:1.5;">${escapeHtml(ctaHint)}</p>
                </div>
                <div style="background:#F8FAFC;padding:16px 24px;border-top:1px solid #E2E8F0;font-size:11px;color:#64748B;line-height:1.5;">
                  <div><strong>${escapeHtml(settings.senderName)}</strong> &bull; Reply-To: ${escapeHtml(settings.replyToEmail)}</div>
                  <div style="margin-top:6px;">${escapeHtml(settings.footerLegalText)}</div>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent().take(15800)

        return RenderedEmail(
            subject = rawSubject,
            text = plainText,
            html = html,
            summaryPreview = summaryPreview
        )
    }

    /**
     * Builds a privilege-safe custom Admin communication email with full HTML escaping,
     * responsive navy/gold executive layout, and plain-text counterpart.
     */
    fun buildCustomAdminEmail(
        settings: EmailSettings,
        recipientName: String,
        subject: String,
        bodyParagraphs: String,
        categoryLabel: String = "Official Admin Notice",
        referenceId: String? = null
    ): RenderedEmail {
        val safeRecipient = recipientName.trim().ifBlank { "Valued User" }.take(100)
        val cleanSubject = subject
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
            .ifBlank { "Official Notice from Hire Advocate" }
            .take(195)
        val cleanBody = bodyParagraphs.trim().ifBlank { "Official communication from Hire Advocate Admin Desk." }.take(3200)
        val cleanCategory = categoryLabel.trim().ifBlank { "Official Admin Notice" }.take(80)

        val plainText = buildString {
            appendLine("Dear $safeRecipient,")
            appendLine()
            appendLine(cleanBody)
            appendLine()
            if (!referenceId.isNullOrBlank()) {
                appendLine("Reference ID: ${referenceId.trim()}")
                appendLine()
            }
            appendLine("Regards,")
            appendLine(settings.senderName.ifBlank { "Hire Advocate Notifications" })
            appendLine("Reply-To: ${settings.replyToEmail}")
            appendLine("---")
            appendLine(settings.footerLegalText)
        }.take(3950)

        val htmlParagraphs = cleanBody
            .split("\n")
            .joinToString("") { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) "<div style=\"height:10px;\"></div>"
                else "<p style=\"margin:0 0 10px 0;font-size:14px;color:#334155;line-height:1.6;\">${escapeHtml(trimmed)}</p>"
            }

        val refHtml = if (!referenceId.isNullOrBlank()) {
            """<p style="margin:14px 0 0 0;font-size:12px;color:#64748B;">Reference ID: <strong>${escapeHtml(referenceId.trim())}</strong></p>"""
        } else {
            ""
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <body style="margin:0;padding:24px;background:#F4F6FA;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Arial,sans-serif;color:#1E293B;">
              <div style="max-width:600px;margin:0 auto;background:#FFFFFF;border-radius:14px;overflow:hidden;border:1px solid #E2E8F0;">
                <div style="background:#102442;padding:20px 24px;border-bottom:3px solid #C5A059;">
                  <div style="font-size:11px;letter-spacing:1.2px;text-transform:uppercase;color:#E7D3A3;font-weight:700;">${escapeHtml(settings.senderName)}</div>
                  <div style="font-size:19px;font-weight:700;color:#FFFFFF;margin-top:4px;">${escapeHtml(cleanCategory)}</div>
                </div>
                <div style="padding:24px;">
                  <p style="margin:0 0 14px 0;font-size:14px;color:#102442;">Dear <strong>${escapeHtml(safeRecipient)}</strong>,</p>
                  <div style="border-left:4px solid #C5A059;padding:12px 16px;background:#F8FAFC;border-radius:8px;">
                    $htmlParagraphs
                  </div>
                  $refHtml
                </div>
                <div style="background:#F8FAFC;padding:16px 24px;border-top:1px solid #E2E8F0;font-size:11px;color:#64748B;line-height:1.5;">
                  <div><strong>${escapeHtml(settings.senderName)}</strong> &bull; Reply-To: ${escapeHtml(settings.replyToEmail)}</div>
                  <div style="margin-top:6px;">${escapeHtml(settings.footerLegalText)}</div>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent().take(15800)

        return RenderedEmail(
            subject = cleanSubject,
            text = plainText,
            html = html,
            summaryPreview = "$cleanCategory • ${cleanBody.replace("\n", " ").take(240)}"
        )
    }

    /**
     * Launches the Android email client (`ACTION_SENDTO`) pre-filled with recipient, subject,
     * and body so Super Admin can manually dispatch or inspect any email via external mail app.
     */
    fun openInDeviceEmailClient(
        context: Context,
        toEmail: String,
        subject: String,
        plainTextBody: String
    ): Result<Unit> = runCatching {
        val cleanTo = toEmail.trim()
        require(cleanTo.contains("@")) { "Recipient email address is required." }
        val trimmedBody = plainTextBody.take(3500)
        val mailtoUri = Uri.parse(
            "mailto:${Uri.encode(cleanTo)}" +
                "?subject=${Uri.encode(subject)}" +
                "&body=${Uri.encode(trimmedBody)}"
        )
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanTo))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, trimmedBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Send Email Notification").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
