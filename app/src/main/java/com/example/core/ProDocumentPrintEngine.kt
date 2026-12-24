package com.example.core

import android.content.Context
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.AdvocateProfile
import com.example.data.AgreementStatus
import com.example.data.BackupSnapshotRecord
import com.example.data.DisputeEntry
import com.example.data.DisputeReasonCategory
import com.example.data.DisputeStage
import com.example.data.EngagementMilestone
import com.example.data.EscrowDispute
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.WithdrawalStatus
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportKpiItem(
    val label: String,
    val value: String,
    val accentHex: String = "#1B365D",
    val subtitle: String? = null
)

/**
 * Native Android Print & PDF Export Engine (PrintManager + Hardened WebView).
 *
 * Security hardening:
 * - JavaScript and file/content access are strictly disabled on the rendering WebView.
 * - All user-supplied strings are HTML-entity escaped before template insertion.
 * - Embedded logos are strictly validated against safe base64 image data URIs.
 * - Works with zero storage permissions via Android's system Print / Save-as-PDF dialog.
 */
object ProDocumentPrintEngine {

    private val SAFE_IMAGE_DATA_URI = Regex("^data:image/(png|jpeg|jpg|webp);base64,[A-Za-z0-9+/=\\r\\n]+$")

    // Keep reference until print job starts so WebView isn't GC'd before onPageFinished
    private var activePrintWebView: WebView? = null

    private fun esc(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        return buildString(value.length + 16) {
            for (ch in value) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(ch)
                }
            }
        }
    }

    private fun safeImageUri(uri: String?): String? {
        val trimmed = uri?.trim() ?: return null
        if (trimmed.length > 140_000) return null
        return if (SAFE_IMAGE_DATA_URI.matches(trimmed)) trimmed else null
    }

    private fun fmtDate(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return "Pending"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(date)
    }

    private fun fmtNow(): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())

    private fun baseCss(): String = """
        <style>
            @page { size: A4; margin: 14mm; }
            body {
                font-family: 'Georgia', 'Times New Roman', serif;
                color: #162032;
                margin: 0;
                padding: 0;
                line-height: 1.5;
                font-size: 12px;
            }
            .sans { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Arial, sans-serif; }
            .mono { font-family: 'Courier New', Courier, monospace; }
            .page-frame {
                border: 2px solid #1B365D;
                padding: 20px 24px;
                position: relative;
            }
            .inner-border {
                border: 1px solid #C9A227;
                padding: 18px 22px;
            }
            .header-band {
                background: #102442;
                color: #FFFFFF;
                padding: 18px 22px;
                border-bottom: 4px solid #C9A227;
                display: flex;
                justify-content: space-between;
                align-items: center;
            }
            .brand-title { font-size: 20px; font-weight: 700; letter-spacing: 0.6px; color: #FFFFFF; margin: 0; }
            .brand-sub { font-size: 10px; color: #E5C86A; letter-spacing: 0.8px; text-transform: uppercase; margin-top: 3px; }
            .logo-box {
                width: 68px;
                height: 68px;
                border-radius: 10px;
                border: 2px solid #C9A227;
                background: #FFFFFF;
                display: flex;
                align-items: center;
                justify-content: center;
                overflow: hidden;
                flex-shrink: 0;
            }
            .logo-box img { width: 100%; height: 100%; object-fit: contain; }
            .badge {
                display: inline-block;
                padding: 4px 10px;
                border-radius: 999px;
                font-size: 10px;
                font-weight: 700;
                text-transform: uppercase;
                letter-spacing: 0.5px;
            }
            .badge-gold { background: #FDF6DC; color: #8A6808; border: 1px solid #C9A227; }
            .badge-green { background: #E6F7EF; color: #0B6B44; border: 1px solid #168F5E; }
            .badge-amber { background: #FFF4E0; color: #9A5500; border: 1px solid #E5A024; }
            .badge-navy { background: #EAF0F9; color: #1B365D; border: 1px solid #1B365D; }
            .section-title {
                font-size: 13px;
                font-weight: 700;
                color: #102442;
                border-bottom: 1.5px solid #C9A227;
                padding-bottom: 4px;
                margin: 16px 0 8px 0;
                text-transform: uppercase;
                letter-spacing: 0.5px;
            }
            .meta-grid {
                width: 100%;
                border-collapse: collapse;
                margin: 12px 0;
            }
            .meta-grid td {
                vertical-align: top;
                padding: 8px 10px;
                border: 1px solid #DCE3EE;
                width: 50%;
            }
            .meta-label { font-size: 9px; text-transform: uppercase; color: #5C6B82; letter-spacing: 0.6px; font-weight: 700; }
            .meta-val { font-size: 12px; color: #102442; font-weight: 600; margin-top: 2px; }
            table.ledger {
                width: 100%;
                border-collapse: collapse;
                margin: 12px 0;
                font-size: 10.5px;
                table-layout: auto;
            }
            table.ledger thead { display: table-header-group; }
            table.ledger tr { break-inside: avoid; page-break-inside: avoid; }
            table.ledger th {
                background: #102442;
                color: #FFFFFF;
                padding: 8px 9px;
                text-align: left;
                font-weight: 600;
                font-size: 9.5px;
                text-transform: uppercase;
                letter-spacing: 0.4px;
            }
            table.ledger td {
                padding: 7px 9px;
                border-bottom: 1px solid #DCE3EE;
                vertical-align: top;
                word-wrap: break-word;
                overflow-wrap: anywhere;
            }
            table.ledger tr:nth-child(even) td { background: #F8FAFD; }
            .num { text-align: right; font-family: 'Courier New', monospace; font-weight: 600; }
            .total-row td {
                background: #EEF3FA !important;
                font-weight: 700;
                font-size: 12.5px;
                border-top: 2px solid #102442;
                border-bottom: 2px solid #102442;
            }
            .seal-box {
                margin-top: 14px;
                padding: 10px 14px;
                background: #F1FAF6;
                border: 1px solid #168F5E;
                border-radius: 6px;
                font-size: 10.5px;
            }
            .clause { margin: 8px 0; text-align: justify; }
            .clause-title { font-weight: 700; color: #102442; }
            .sig-table { width: 100%; border-collapse: collapse; margin-top: 18px; }
            .sig-table td {
                width: 50%;
                padding: 12px 14px;
                border: 1px solid #C9A227;
                background: #FFFDF7;
                vertical-align: top;
            }
            .kpi-table { width: 100%; border-collapse: separate; border-spacing: 8px; margin: 10px -8px; }
            .kpi-cell {
                background: #F6F8FC;
                border: 1px solid #D4DFEF;
                border-top: 3px solid #1B365D;
                border-radius: 6px;
                padding: 10px 12px;
                text-align: left;
            }
            .footer-note {
                margin-top: 16px;
                padding-top: 8px;
                border-top: 1px solid #DCE3EE;
                font-size: 9.5px;
                color: #5C6B82;
                text-align: center;
            }
        </style>
    """.trimIndent()

    private fun launchPrintJob(
        context: Context,
        jobName: String,
        htmlDocument: String,
        onError: ((String) -> Unit)? = null
    ) {
        try {
            val webView = WebView(context).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.loadsImagesAutomatically = true
                settings.blockNetworkLoads = true
            }
            activePrintWebView = webView
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    if (activePrintWebView === view) {
                        activePrintWebView = null
                    }
                    runCatching { view.destroy() }
                    val reason = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && detail.didCrash()) {
                        "Document renderer stopped unexpectedly. Please try printing again."
                    } else {
                        "Document renderer was reclaimed by the system. Please try again."
                    }
                    onError?.invoke(reason)
                    return true
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    try {
                        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                        if (printManager == null) {
                            onError?.invoke("System Print Service is unavailable on this device.")
                            return
                        }
                        val adapter = view.createPrintDocumentAdapter(jobName)
                        val attrs = PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                            .build()
                        printManager.print(jobName, adapter, attrs)
                    } catch (e: Exception) {
                        onError?.invoke(e.localizedMessage ?: "Failed to open Android Print / PDF dialog.")
                    } finally {
                        activePrintWebView = null
                    }
                }
            }
            webView.loadDataWithBaseURL(null, htmlDocument, "text/html", "UTF-8", null)
        } catch (e: Exception) {
            activePrintWebView = null
            onError?.invoke(e.localizedMessage ?: "Unable to prepare document for printing.")
        }
    }

    /**
     * 1. Professional GST Legal Invoice / Payment Receipt / Credit Note (PDF & Printer)
     */
    fun printPaymentReceipt(
        context: Context,
        payment: PaymentRecord,
        advocateProfile: AdvocateProfile? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val status = PaymentStatus.fromWire(payment.status)
        val isCreditNote = !payment.creditNoteNumber.isNullOrBlank()
        val docHeading = if (isCreditNote) "OFFICIAL LEGAL CREDIT NOTE & RECEIPT" else "PRO GST LEGAL INVOICE & PAYMENT RECEIPT"
        val logoUri = safeImageUri(advocateProfile?.chamberLogoUrl)
        val integrityOk = payment.verifyLedgerIntegrity()
        val gstRate = payment.gstRatePercent ?: 0L
        val halfGst = payment.effectiveGstInr / 2L

        val logoHtml = if (logoUri != null) {
            """<div class="logo-box"><img src="$logoUri" alt="Advocate Chamber Logo"/></div>"""
        } else {
            """<div class="logo-box sans" style="background:#1B365D;color:#E5C86A;font-weight:700;font-size:20px;">&#9878;</div>"""
        }

        val sandboxBanner = if (payment.sandboxMode != false) {
            """<div class="sans" style="background:#FFF4E0;border:1px solid #E5A024;color:#8A4B00;padding:8px 12px;border-radius:6px;font-size:10.5px;font-weight:700;margin:10px 0;">
                SANDBOX TEST RECEIPT — Non-Monetary Escrow Testing Record (₹0 Real Charge)
            </div>"""
        } else ""

        val html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"/>${baseCss()}</head>
            <body class="sans">
                <div class="header-band">
                    <div>
                        <p class="brand-title">$docHeading</p>
                        <div class="brand-sub">Hire Advocate • SAC 998211 Legal Consultancy &amp; Representation • BCI Rule 36 Compliant</div>
                    </div>
                    $logoHtml
                </div>
                <div style="padding:18px 22px;border:1px solid #DCE3EE;border-top:none;">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                        <div>
                            <span class="badge badge-navy">Invoice: ${esc(payment.invoiceNumber)}</span>
                            ${if (isCreditNote) """ <span class="badge badge-gold">Credit Note: ${esc(payment.creditNoteNumber)}</span>""" else ""}
                        </div>
                        <span class="badge ${if (status == PaymentStatus.RELEASED || status == PaymentStatus.PAID) "badge-green" else "badge-amber"}">${esc(status.label)}</span>
                    </div>
                    $sandboxBanner
                    <table class="meta-grid">
                        <tr>
                            <td>
                                <div class="meta-label">Billed To (Client)</div>
                                <div class="meta-val">${esc(payment.clientName)}</div>
                                <div style="font-size:10.5px;color:#5C6B82;margin-top:4px;">Client ID: <span class="mono">${esc(payment.clientId)}</span></div>
                                <div style="font-size:10.5px;color:#5C6B82;">Matter Ref: <span class="mono">${esc(payment.enquiryId)}</span></div>
                            </td>
                            <td>
                                <div class="meta-label">Issued By (Advocate / Chamber)</div>
                                <div class="meta-val">${esc(payment.advocateName)}</div>
                                ${if (!advocateProfile?.enrollmentNumber.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;margin-top:3px;">Bar Enrollment: <b>${esc(advocateProfile?.enrollmentNumber)}</b> (${esc(advocateProfile?.stateBarCouncil)})</div>""" else ""}
                                ${if (!advocateProfile?.officeAddress.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">${esc(advocateProfile?.officeAddress)}, ${esc(advocateProfile?.city)}, ${esc(advocateProfile?.state)}</div>""" else ""}
                            </td>
                        </tr>
                        <tr>
                            <td>
                                <div class="meta-label">Transaction &amp; Payment Rail</div>
                                <div class="meta-val">${esc(payment.paymentMethod ?: "ESCROW VAULT")}</div>
                                ${if (!payment.gatewayProvider.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">Gateway: <b>${esc(payment.gatewayProvider)}</b></div>""" else ""}
                                ${if (!payment.gatewayOrderId.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">Order ID: <span class="mono">${esc(payment.gatewayOrderId)}</span></div>""" else ""}
                                ${if (!payment.gatewayTransactionId.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">Txn ID: <span class="mono">${esc(payment.gatewayTransactionId)}</span></div>""" else ""}
                                ${if (!payment.paymentReference.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">Reference / UTR: <span class="mono">${esc(payment.paymentReference)}</span></div>""" else ""}
                            </td>
                            <td>
                                <div class="meta-label">Key Audit Timestamps</div>
                                <div style="font-size:10.5px;color:#162032;">Issued: <b>${esc(fmtDate(payment.createdAt))}</b></div>
                                ${if (payment.escrowFundedAt != null) """<div style="font-size:10.5px;color:#162032;">Escrow Funded: <b>${esc(fmtDate(payment.escrowFundedAt))}</b></div>""" else ""}
                                ${if (payment.releasedAt != null) """<div style="font-size:10.5px;color:#0B6B44;">Released: <b>${esc(fmtDate(payment.releasedAt))}</b></div>""" else ""}
                                ${if (payment.refundedAt != null) """<div style="font-size:10.5px;color:#9A5500;">Refunded: <b>${esc(fmtDate(payment.refundedAt))}</b></div>""" else ""}
                            </td>
                        </tr>
                    </table>

                    <div class="section-title">Itemized Fee &amp; Tax Breakdown (INR)</div>
                    <table class="ledger">
                        <thead>
                            <tr>
                                <th style="width:14%;">SAC Code</th>
                                <th style="width:56%;">Particulars / Legal Service Milestone</th>
                                <th style="width:30%;text-align:right;">Amount (₹)</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td class="mono">998211</td>
                                <td>
                                    <b>${esc(payment.milestoneTitle?.takeIf { it.isNotBlank() } ?: "Legal Professional Fee")}</b><br/>
                                    <span style="color:#5C6B82;font-size:10.5px;">${esc(payment.description)}</span>
                                </td>
                                <td class="num">₹${payment.effectiveBaseInr}.00</td>
                            </tr>
                            ${if (gstRate > 0L) """
                            <tr>
                                <td class="mono">CGST 9%</td>
                                <td>Central Goods &amp; Services Tax (9% on SAC 998211)</td>
                                <td class="num">₹$halfGst.00</td>
                            </tr>
                            <tr>
                                <td class="mono">SGST 9%</td>
                                <td>State Goods &amp; Services Tax (9% on SAC 998211)</td>
                                <td class="num">₹${payment.effectiveGstInr - halfGst}.00</td>
                            </tr>
                            """ else """
                            <tr>
                                <td class="mono">RCM 0%</td>
                                <td>GST under Reverse Charge Mechanism (Notfn. 13/2017-CT Rate — Individual Advocate Legal Services)</td>
                                <td class="num">₹0.00</td>
                            </tr>
                            """}
                            <tr>
                                <td class="mono">BCI-36</td>
                                <td>Platform Commission / Fee-Split (Bar Council of India Rule 36 Compliant)</td>
                                <td class="num">₹0.00</td>
                            </tr>
                            <tr class="total-row">
                                <td colspan="2">GROSS INVOICE TOTAL</td>
                                <td class="num">₹${payment.effectiveTotalInr}.00</td>
                            </tr>
                            ${if (payment.effectiveRefundedInr > 0L) """
                            <tr>
                                <td colspan="2" style="color:#9A5500;font-weight:700;">Less: Advocate-to-Client Refund (${esc(payment.creditNoteNumber ?: "Credit Note")})</td>
                                <td class="num" style="color:#9A5500;">- ₹${payment.effectiveRefundedInr}.00</td>
                            </tr>
                            <tr class="total-row">
                                <td colspan="2" style="color:#0B6B44;">NET SETTLED TO ADVOCATE</td>
                                <td class="num" style="color:#0B6B44;">₹${payment.netReleasedInr}.00</td>
                            </tr>
                            """ else ""}
                        </tbody>
                    </table>

                    ${if (!payment.refundReason.isNullOrBlank()) """<div style="font-size:11px;margin-top:8px;"><b>Refund / Credit Note Remark:</b> ${esc(payment.refundReason)}</div>""" else ""}
                    ${if (!payment.adminResolutionNote.isNullOrBlank()) """<div style="font-size:11px;margin-top:6px;"><b>Super Admin Arbitration Order:</b> ${esc(payment.adminResolutionNote)}</div>""" else ""}

                    <div class="seal-box">
                        <div style="font-weight:700;color:#0B6B44;">&#128737; ${if (integrityOk) "CRYPTOGRAPHIC SHA-256 LEDGER SEAL VERIFIED" else "ELECTRONIC RECEIPT AUDIT RECORD"}</div>
                        <div class="mono" style="font-size:10px;color:#162032;word-break:break-all;margin-top:3px;">
                            Ledger Hash: ${esc(payment.ledgerHash ?: "UNSEALED-LEGACY")}<br/>
                            Previous Hash: ${esc(payment.previousLedgerHash ?: "GENESIS")}
                        </div>
                    </div>

                    <div class="footer-note">
                        This is a computer-generated official receipt from Hire Advocate • Generated on ${esc(fmtNow())}<br/>
                        Compliant with Bar Council of India Rule 36 (Zero Fee-Split) &amp; Information Technology Act, 2000.
                    </div>
                </div>
            </body>
            </html>
        """.trimIndent()

        launchPrintJob(context, "HireAdvocate_Receipt_${payment.invoiceNumber}", html, onError)
    }

    /**
     * 2. Official Advocate Payout Advice & UTR Settlement Voucher (PDF & Printer)
     */
    fun printPayoutAdvice(
        context: Context,
        withdrawal: PayoutWithdrawal,
        advocateProfile: AdvocateProfile? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val status = WithdrawalStatus.fromWire(withdrawal.status)
        val logoUri = safeImageUri(advocateProfile?.chamberLogoUrl)
        val logoHtml = if (logoUri != null) {
            """<div class="logo-box"><img src="$logoUri" alt="Advocate Logo"/></div>"""
        } else {
            """<div class="logo-box sans" style="background:#1B365D;color:#E5C86A;font-weight:700;font-size:20px;">&#9878;</div>"""
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"/>${baseCss()}</head>
            <body class="sans">
                <div class="header-band">
                    <div>
                        <p class="brand-title">ADVOCATE PAYOUT ADVICE &amp; UTR VOUCHER</p>
                        <div class="brand-sub">Hire Advocate Escrow Disbursement Desk • ₹0 Platform Commission (BCI Rule 36 Safe)</div>
                    </div>
                    $logoHtml
                </div>
                <div style="padding:18px 22px;border:1px solid #DCE3EE;border-top:none;">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                        <span class="badge badge-navy">Payout ID: ${esc(withdrawal.id)}</span>
                        <span class="badge ${if (status == WithdrawalStatus.SETTLED) "badge-green" else "badge-amber"}">${esc(status.label)}</span>
                    </div>
                    ${if (withdrawal.sandboxMode) """<div style="background:#FFF4E0;border:1px solid #E5A024;color:#8A4B00;padding:8px 12px;border-radius:6px;font-size:10.5px;font-weight:700;margin-bottom:12px;">SANDBOX PAYOUT ADVICE — TEST DISBURSEMENT RECORD</div>""" else ""}
                    <table class="meta-grid">
                        <tr>
                            <td>
                                <div class="meta-label">Beneficiary Advocate</div>
                                <div class="meta-val">${esc(withdrawal.advocateName)}</div>
                                <div style="font-size:10.5px;color:#5C6B82;">Account Holder: <b>${esc(withdrawal.accountHolderName)}</b></div>
                            </td>
                            <td>
                                <div class="meta-label">Payout Destination</div>
                                <div class="meta-val">${esc(withdrawal.destinationLabel)}</div>
                                ${if (!withdrawal.ifscCode.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">IFSC Code: <span class="mono">${esc(withdrawal.ifscCode)}</span></div>""" else ""}
                                ${if (!withdrawal.upiId.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">UPI VPA: <span class="mono">${esc(withdrawal.upiId)}</span></div>""" else ""}
                            </td>
                        </tr>
                        <tr>
                            <td>
                                <div class="meta-label">Bank / UPI UTR Reference</div>
                                <div class="meta-val mono">${esc(withdrawal.utrNumber ?: "Awaiting Settlement")}</div>
                            </td>
                            <td>
                                <div class="meta-label">Timeline</div>
                                <div style="font-size:10.5px;">Requested: <b>${esc(fmtDate(withdrawal.requestedAt))}</b></div>
                                ${if (withdrawal.settledAt != null) """<div style="font-size:10.5px;color:#0B6B44;">Settled: <b>${esc(fmtDate(withdrawal.settledAt))}</b></div>""" else ""}
                            </td>
                        </tr>
                    </table>
                    <table class="ledger">
                        <thead>
                            <tr><th>Description</th><th style="text-align:right;">Amount (INR)</th></tr>
                        </thead>
                        <tbody>
                            <tr><td>Gross Cleared Escrow Withdrawal</td><td class="num">₹${withdrawal.amountInr}.00</td></tr>
                            <tr><td>Platform Fee / Commission (BCI Rule 36 Compliant)</td><td class="num">₹0.00</td></tr>
                            <tr class="total-row"><td>NET PAYOUT TRANSFERRED</td><td class="num">₹${withdrawal.netPayoutInr}.00</td></tr>
                        </tbody>
                    </table>
                    ${if (!withdrawal.adminNote.isNullOrBlank()) """<div style="font-size:11px;margin-top:8px;"><b>Disbursement Remark:</b> ${esc(withdrawal.adminNote)}</div>""" else ""}
                    ${if (!withdrawal.rejectionReason.isNullOrBlank()) """<div style="font-size:11px;color:#B3261E;margin-top:8px;"><b>Rejection Reason:</b> ${esc(withdrawal.rejectionReason)}</div>""" else ""}
                    <div class="seal-box">
                        <div style="font-weight:700;color:#0B6B44;">&#128737; SHA-256 PAYOUT LEDGER SEAL</div>
                        <div class="mono" style="font-size:10px;word-break:break-all;margin-top:3px;">${esc(withdrawal.ledgerHash ?: "RECORDED")}</div>
                    </div>
                    <div class="footer-note">Generated on ${esc(fmtNow())} • Hire Advocate Disbursement Vault</div>
                </div>
            </body>
            </html>
        """.trimIndent()

        launchPrintJob(context, "HireAdvocate_Payout_${withdrawal.id}", html, onError)
    }

    /**
     * 3. Real Formal Indian Legal Engagement Agreement (with Optional Advocate Chamber Logo)
     */
    fun printLegalAgreement(
        context: Context,
        enquiry: LegalEnquiry,
        milestones: List<EngagementMilestone>,
        advocateProfile: AdvocateProfile? = null,
        includeLogo: Boolean = true,
        customLogoDataUri: String? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val agreementStatus = AgreementStatus.fromWire(enquiry.agreementStatus)
        val totalFee = milestones.sumOf { it.amountInr }.takeIf { it > 0L } ?: (enquiry.feeEstimateInr ?: 0L)
        val resolvedLogo = if (includeLogo) {
            safeImageUri(customLogoDataUri ?: enquiry.agreementLogoUrl ?: advocateProfile?.chamberLogoUrl)
        } else null

        val headerLogoBlock = if (resolvedLogo != null) {
            """
            <div style="display:flex;align-items:center;justify-content:space-between;border-bottom:2px double #1B365D;padding-bottom:12px;margin-bottom:14px;">
                <div style="display:flex;align-items:center;gap:14px;">
                    <div class="logo-box" style="width:72px;height:72px;"><img src="$resolvedLogo" alt="Advocate Chamber Logo"/></div>
                    <div>
                        <div style="font-size:17px;font-weight:700;color:#102442;">${esc(enquiry.advocateName)}</div>
                        <div class="sans" style="font-size:10.5px;color:#5C6B82;">
                            ${esc(advocateProfile?.qualifications ?: "Advocate & Legal Counsel")}
                            ${if (!advocateProfile?.enrollmentNumber.isNullOrBlank()) " • Bar Enrollment: ${esc(advocateProfile?.enrollmentNumber)}" else ""}
                        </div>
                        ${if (!advocateProfile?.officeAddress.isNullOrBlank()) """<div class="sans" style="font-size:10px;color:#5C6B82;">${esc(advocateProfile?.officeAddress)}, ${esc(advocateProfile?.city)}, ${esc(advocateProfile?.state)}</div>""" else ""}
                    </div>
                </div>
                <div style="text-align:right;" class="sans">
                    <span class="badge badge-gold">LEGAL ENGAGEMENT DEED</span>
                    <div style="font-size:10px;color:#5C6B82;margin-top:4px;">Ref: <span class="mono">${esc(enquiry.id)}</span></div>
                </div>
            </div>
            """
        } else {
            """
            <div style="text-align:center;border-bottom:2px double #1B365D;padding-bottom:12px;margin-bottom:14px;">
                <div style="font-size:18px;font-weight:700;color:#102442;letter-spacing:0.8px;">LEGAL ENGAGEMENT &amp; RETAINER AGREEMENT</div>
                <div class="sans" style="font-size:10.5px;color:#5C6B82;margin-top:3px;">
                    Executed under Indian Contract Act, 1872 &amp; Information Technology Act, 2000 (Section 10A)
                </div>
                <div class="sans" style="margin-top:6px;">
                    <span class="badge badge-navy">Matter Ref: ${esc(enquiry.id)}</span>
                    <span class="badge ${if (agreementStatus == AgreementStatus.DUAL_SIGNED) "badge-green" else "badge-gold"}">${esc(agreementStatus.label)}</span>
                </div>
            </div>
            """
        }

        val milestoneRowsHtml = if (milestones.isNotEmpty()) {
            milestones.sortedBy { it.orderIndex }.joinToString("") { ms ->
                """
                <tr>
                    <td class="mono">#${ms.orderIndex}</td>
                    <td><b>${esc(ms.title)}</b><br/><span style="font-size:10px;color:#5C6B82;">${esc(ms.scopeDescription)}</span></td>
                    <td>${esc(ms.dueLabel ?: "As mutually agreed")}</td>
                    <td class="num">${ms.maxRevisions}</td>
                    <td class="num">₹${ms.amountInr}.00</td>
                </tr>
                """
            }
        } else {
            """
            <tr>
                <td class="mono">#1</td>
                <td><b>${esc(enquiry.subject)}</b><br/><span style="font-size:10px;color:#5C6B82;">${esc(enquiry.milestoneSummary ?: "Consolidated Legal Representation & Advisory")}</span></td>
                <td>As scheduled</td>
                <td class="num">${enquiry.maxRevisions ?: 2L}</td>
                <td class="num">₹$totalFee.00</td>
            </tr>
            """
        }

        val customTermsHtml = esc(
            enquiry.agreementTerms?.takeIf { it.isNotBlank() }
                ?: "Professional legal services, drafting, advisory, and representation for '${enquiry.subject}' before the competent court/forum in ${enquiry.district}, ${enquiry.state}."
        ).replace("\n", "<br/>")

        val html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"/>${baseCss()}</head>
            <body>
                <div class="page-frame">
                    <div class="inner-border">
                        $headerLogoBlock
                        ${if (resolvedLogo != null) """
                        <div style="text-align:center;margin-bottom:12px;">
                            <div style="font-size:16px;font-weight:700;color:#102442;letter-spacing:0.6px;text-decoration:underline;">LEGAL ENGAGEMENT &amp; PROFESSIONAL FEE AGREEMENT</div>
                            <div class="sans" style="font-size:10px;color:#5C6B82;margin-top:3px;">Executed pursuant to the Indian Contract Act, 1872 &amp; Information Technology Act, 2000 (Sec. 10A)</div>
                        </div>
                        """ else ""}

                        <p class="clause">
                            <b>THIS LEGAL ENGAGEMENT AGREEMENT</b> (&ldquo;Agreement&rdquo;) is made and executed electronically on
                            <b>${esc(fmtDate(enquiry.advocateSignedAt ?: enquiry.clientSignedAt ?: enquiry.updatedAt ?: enquiry.createdAt))}</b>
                            at <b>${esc(enquiry.district)}, ${esc(enquiry.state)}, India</b>, BY AND BETWEEN:
                        </p>

                        <table class="meta-grid sans">
                            <tr>
                                <td>
                                    <div class="meta-label">PARTY OF THE FIRST PART (THE CLIENT)</div>
                                    <div class="meta-val">${esc(enquiry.clientName)}</div>
                                    <div style="font-size:10.5px;color:#5C6B82;">Client UID: <span class="mono">${esc(enquiry.clientId)}</span></div>
                                    ${if (!enquiry.agentName.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">Authorized Coordinator: <b>${esc(enquiry.agentName)}</b></div>""" else ""}
                                </td>
                                <td>
                                    <div class="meta-label">PARTY OF THE SECOND PART (THE ADVOCATE)</div>
                                    <div class="meta-val">${esc(enquiry.advocateName)}</div>
                                    <div style="font-size:10.5px;color:#5C6B82;">Bar Enrollment: <b>${esc(advocateProfile?.enrollmentNumber ?: "Verified Bar Member")}</b></div>
                                    <div style="font-size:10.5px;color:#5C6B82;">State Bar Council: ${esc(advocateProfile?.stateBarCouncil ?: "India")}</div>
                                </td>
                            </tr>
                            <tr>
                                <td>
                                    <div class="meta-label">MATTER SUBJECT &amp; PRACTICE AREA</div>
                                    <div class="meta-val">${esc(enquiry.subject)}</div>
                                    <div style="font-size:10.5px;color:#5C6B82;">Area: ${esc(enquiry.practiceArea)} • Court/Forum: ${esc(enquiry.courtName ?: "${enquiry.district} Court")}</div>
                                </td>
                                <td>
                                    <div class="meta-label">CONFLICT CHECK &amp; CONTRACT VALUE</div>
                                    <div class="meta-val">₹$totalFee.00 INR</div>
                                    <div style="font-size:10.5px;color:#5C6B82;">Opposing Party Declared: ${esc(enquiry.conflictParty?.takeIf { it.isNotBlank() } ?: "None Declared")}</div>
                                </td>
                            </tr>
                        </table>

                        <div class="section-title sans">1. Scope of Legal Services &amp; Specific Terms</div>
                        <div class="clause">$customTermsHtml</div>

                        <div class="section-title sans">2. Schedule of Milestones, Deliverables &amp; Professional Fees</div>
                        <table class="ledger sans">
                            <thead>
                                <tr>
                                    <th style="width:8%;">No.</th>
                                    <th style="width:48%;">Milestone &amp; Deliverable Scope</th>
                                    <th style="width:16%;">Timeline</th>
                                    <th style="width:12%;text-align:right;">Revisions</th>
                                    <th style="width:16%;text-align:right;">Fee (₹)</th>
                                </tr>
                            </thead>
                            <tbody>
                                $milestoneRowsHtml
                                <tr class="total-row">
                                    <td colspan="4">TOTAL AGREED PROFESSIONAL FEE (EXCL. APPLICABLE GST / STATUTORY COURT FEES)</td>
                                    <td class="num">₹$totalFee.00</td>
                                </tr>
                            </tbody>
                        </table>

                        <div class="section-title sans">3. Statutory &amp; Regulatory Covenants</div>
                        <div class="clause">
                            <span class="clause-title">3.1 Bar Council of India (BCI Rule 36) &amp; Zero Commission:</span>
                            Both parties confirm that this legal engagement originated solely from the Client&rsquo;s voluntary enquiry without advertisement, touting, or solicitation. The platform charges ₹0 commission or fee-split on legal fees; 100% of net released fees belong exclusively to the Advocate.
                        </div>
                        <div class="clause">
                            <span class="clause-title">3.2 Escrow Vault, Clearing &amp; Refund Protection:</span>
                            Milestone fees locked in Escrow are released upon Client deliverable approval. Released funds undergo a 3-day (72-hour) security clearing window for dispute safety prior to Bank/UPI disbursement. Unused or cancelled milestones may be refunded in full or part via GST Credit Note or Super Admin Arbitration.
                        </div>
                        <div class="clause">
                            <span class="clause-title">3.3 Attorney-Client Privilege &amp; DPDP Act, 2023 Confidentiality:</span>
                            All confidential instructions, chats, and case documents exchanged between Client and Advocate are strictly privileged under Section 132 of the Bharatiya Sakshya Adhiniyam, 2023 (BSA) and isolated from third parties and platform administrators.
                        </div>
                        <div class="clause">
                            <span class="clause-title">3.4 Electronic Execution &amp; Jurisdiction:</span>
                            This Agreement is validly executed by digital affirmation under Section 10A of the Information Technology Act, 2000, sealed with a SHA-256 tamper-evident hash, and governed by the laws of India with jurisdiction at ${esc(enquiry.district)}, ${esc(enquiry.state)}.
                        </div>

                        <div class="section-title sans">4. Digital Signatures &amp; Cryptographic Attestation</div>
                        <table class="sig-table sans">
                            <tr>
                                <td>
                                    <div class="meta-label">FOR &amp; ON BEHALF OF THE CLIENT</div>
                                    <div style="font-size:14px;font-weight:700;color:#102442;margin-top:6px;">${esc(enquiry.clientName)}</div>
                                    <div style="margin-top:6px;">
                                        <span class="badge ${if (enquiry.clientSignedAt != null) "badge-green" else "badge-amber"}">
                                            ${if (enquiry.clientSignedAt != null) "DIGITALLY SIGNED" else "AWAITING SIGNATURE"}
                                        </span>
                                    </div>
                                    <div style="font-size:10px;color:#5C6B82;margin-top:6px;">
                                        Signed At: <b>${esc(fmtDate(enquiry.clientSignedAt))}</b>
                                    </div>
                                </td>
                                <td>
                                    <div class="meta-label">ADVOCATE / LEGAL COUNSEL</div>
                                    <div style="font-size:14px;font-weight:700;color:#102442;margin-top:6px;">${esc(enquiry.advocateName)}</div>
                                    <div style="margin-top:6px;">
                                        <span class="badge ${if (enquiry.advocateSignedAt != null) "badge-green" else "badge-amber"}">
                                            ${if (enquiry.advocateSignedAt != null) "DIGITALLY SIGNED" else "AWAITING SIGNATURE"}
                                        </span>
                                    </div>
                                    <div style="font-size:10px;color:#5C6B82;margin-top:6px;">
                                        Signed At: <b>${esc(fmtDate(enquiry.advocateSignedAt))}</b>
                                    </div>
                                </td>
                            </tr>
                        </table>

                        <div class="seal-box sans">
                            <div style="font-weight:700;color:#0B6B44;">&#128274; SHA-256 TAMPER-EVIDENT CONTRACT FINGERPRINT</div>
                            <div class="mono" style="font-size:9.5px;word-break:break-all;margin-top:3px;">
                                ${esc(enquiry.agreementHash ?: "DRAFT — NOT YET CRYPTOGRAPHICALLY SEALED")}
                            </div>
                        </div>

                        <div class="footer-note sans">
                            Generated via Hire Advocate Legal Workspace on ${esc(fmtNow())} • Electronic Legal Record (IT Act 2000)
                        </div>
                    </div>
                </div>
            </body>
            </html>
        """.trimIndent()

        launchPrintJob(context, "Legal_Agreement_${enquiry.id}", html, onError)
    }

    /**
     * 4. Executive Super Admin Report PDF & Print Export
     */
    fun printAdminExecutiveReport(
        context: Context,
        reportTitle: String,
        subtitle: String,
        filterSummary: String,
        kpis: List<ReportKpiItem>,
        columns: List<String>,
        rows: List<List<String>>,
        generatedByEmail: String,
        executiveHighlights: List<Pair<String, String>> = emptyList(),
        onError: ((String) -> Unit)? = null
    ) {
        val kpiGridHtml = if (kpis.isNotEmpty()) {
            val cards = kpis.joinToString("") { kpi ->
                val subHtml = if (!kpi.subtitle.isNullOrBlank()) {
                    """<div style="font-size:9.5px;color:#5C6B82;margin-top:3px;">${esc(kpi.subtitle)}</div>"""
                } else ""
                """
                <div class="kpi-cell" style="flex:1 1 28%;min-width:150px;box-sizing:border-box;border-top-color:${esc(kpi.accentHex)};">
                    <div class="meta-label">${esc(kpi.label)}</div>
                    <div style="font-size:15px;font-weight:700;color:#102442;margin-top:3px;">${esc(kpi.value)}</div>
                    $subHtml
                </div>
                """
            }
            """<div style="display:flex;flex-wrap:wrap;gap:8px;margin:10px 0;">$cards</div>"""
        } else ""

        val highlightsHtml = if (executiveHighlights.isNotEmpty()) {
            val itemsHtml = executiveHighlights.joinToString("") { (k, v) ->
                """
                <div style="flex:1 1 28%;min-width:150px;box-sizing:border-box;padding:7px 10px;border:1px solid #DCE3EE;border-radius:6px;background:#FAFBFD;">
                    <div class="meta-label">${esc(k)}</div>
                    <div style="font-size:11.5px;font-weight:700;color:#102442;margin-top:2px;">${esc(v)}</div>
                </div>
                """
            }
            """
            <div class="section-title">Governance &amp; Integrity Scorecard</div>
            <div style="display:flex;flex-wrap:wrap;gap:6px;margin-bottom:10px;">$itemsHtml</div>
            """
        } else ""

        val thHtml = columns.joinToString("") { col ->
            val isNumericCol = col.contains("INR", ignoreCase = true) || col.contains("Amount", ignoreCase = true)
            """<th${if (isNumericCol) """ style="text-align:right;" """ else ""}>${esc(col)}</th>"""
        }
        val rowsHtml = if (rows.isEmpty()) {
            """<tr><td colspan="${columns.size.coerceAtLeast(1)}" style="text-align:center;color:#5C6B82;padding:18px;">No records matched the selected report filters.</td></tr>"""
        } else {
            rows.joinToString("") { row ->
                "<tr>" + row.mapIndexed { idx, cell ->
                    val colHeader = columns.getOrNull(idx).orEmpty()
                    val isNumericCol = colHeader.contains("INR", ignoreCase = true) || colHeader.contains("Amount", ignoreCase = true)
                    val trimmedCell = cell.ifBlank { "—" }
                    if (isNumericCol) """<td class="num">${esc(trimmedCell)}</td>""" else """<td>${esc(trimmedCell)}</td>"""
                }.joinToString("") + "</tr>"
            }
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"/>${baseCss()}</head>
            <body class="sans">
                <div class="header-band">
                    <div>
                        <p class="brand-title">${esc(reportTitle)}</p>
                        <div class="brand-sub">${esc(subtitle)} • Hire Advocate Super Admin Console</div>
                    </div>
                    <div class="logo-box" style="background:#1B365D;color:#E5C86A;font-weight:700;font-size:18px;">PRO</div>
                </div>
                <div style="padding:16px 20px;border:1px solid #DCE3EE;border-top:none;">
                    <div style="font-size:10.5px;color:#5C6B82;margin-bottom:8px;">
                        <b>Applied Filters:</b> ${esc(filterSummary.ifBlank { "All Time" })} &nbsp;|&nbsp;
                        <b>Records Included:</b> ${rows.size} &nbsp;|&nbsp;
                        <b>Generated:</b> ${esc(fmtNow())}
                    </div>

                    $kpiGridHtml

                    $highlightsHtml

                    <div class="section-title">Detailed Data Register (${rows.size} Records)</div>
                    <table class="ledger">
                        <thead><tr>$thHtml</tr></thead>
                        <tbody>$rowsHtml</tbody>
                    </table>

                    <div class="footer-note">
                        Official Super Admin Management Report • Authorized by ${esc(generatedByEmail.ifBlank { "Super Admin" })} • ${esc(fmtNow())}<br/>
                        Confidential Internal Governance Record — Attorney-Client Privileged Messages &amp; Case Files Excluded per BSA s.132.
                    </div>
                </div>
            </body>
            </html>
        """.trimIndent()

        val safeJob = reportTitle.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(42)
        launchPrintJob(context, "Admin_Report_$safeJob", html, onError)
    }

    /**
     * 5. Enterprise Database Backup Manifest & Cryptographic Integrity Certificate (PDF / Printer)
     */
    fun printBackupManifestCertificate(
        context: Context,
        snapshot: BackupSnapshotRecord,
        onError: ((String) -> Unit)? = null
    ) {
        val tablesHtml = snapshot.includedTables.joinToString("") { table ->
            """<span class="badge badge-navy" style="margin:2px 4px 2px 0;">${esc(table.uppercase())}</span>"""
        }
        val breakdownRows = snapshot.tableCountsSummary
            .split("•")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString("") { entry ->
                val parts = entry.split(":", limit = 2)
                val col = parts.getOrNull(0)?.trim().orEmpty()
                val cnt = parts.getOrNull(1)?.trim().orEmpty()
                """<tr><td class="mono">${esc(col)}</td><td class="num">${esc(cnt)}</td></tr>"""
            }

        val html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"/>${baseCss()}</head>
            <body class="sans">
                <div class="header-band">
                    <div>
                        <p class="brand-title">DATABASE BACKUP MANIFEST &amp; INTEGRITY CERTIFICATE</p>
                        <div class="brand-sub">Hire Advocate Super Admin Vault • SHA-256 Tamper-Evident Recovery Record</div>
                    </div>
                    <div class="logo-box" style="background:#1B365D;color:#E5C86A;font-weight:700;font-size:16px;">VAULT</div>
                </div>
                <div style="padding:18px 22px;border:1px solid #DCE3EE;border-top:none;">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                        <span class="badge badge-navy">Snapshot ID: ${esc(snapshot.id)}</span>
                        <span class="badge badge-green">${esc(snapshot.status)}</span>
                    </div>

                    <table class="meta-grid">
                        <tr>
                            <td>
                                <div class="meta-label">Backup Label &amp; Trigger</div>
                                <div class="meta-val">${esc(snapshot.label)}</div>
                                <div style="font-size:10.5px;color:#5C6B82;">Type: <b>${esc(snapshot.backupType)}</b> • Storage: <b>${esc(snapshot.storageMode)}</b></div>
                            </td>
                            <td>
                                <div class="meta-label">Archive Size &amp; Format</div>
                                <div class="meta-val">${snapshot.totalRecords} Records (${esc(BackupEngine.formatByteSize(snapshot.payloadSizeBytes))})</div>
                                <div style="font-size:10.5px;color:#5C6B82;">Format: <span class="mono">${esc(snapshot.encryptionFormat)}</span></div>
                            </td>
                        </tr>
                        <tr>
                            <td>
                                <div class="meta-label">Authorized Super Admin</div>
                                <div class="meta-val">${esc(snapshot.createdByEmail)}</div>
                                <div style="font-size:10.5px;color:#5C6B82;">UID: <span class="mono">${esc(snapshot.createdByUid)}</span></div>
                            </td>
                            <td>
                                <div class="meta-label">Backup Timestamp</div>
                                <div class="meta-val">${esc(fmtDate(snapshot.createdAt))}</div>
                                ${if (!snapshot.localFileName.isNullOrBlank()) """<div style="font-size:10.5px;color:#5C6B82;">Local File: <span class="mono">${esc(snapshot.localFileName)}</span></div>""" else ""}
                            </td>
                        </tr>
                    </table>

                    <div class="section-title">Included Collections (${snapshot.includedTables.size})</div>
                    <div style="margin:6px 0 12px 0;">$tablesHtml</div>

                    ${if (breakdownRows.isNotBlank()) """
                    <table class="ledger">
                        <thead><tr><th>Collection / Table</th><th style="text-align:right;">Records Captured</th></tr></thead>
                        <tbody>
                            $breakdownRows
                            <tr class="total-row"><td>TOTAL SNAPSHOT RECORDS</td><td class="num">${snapshot.totalRecords}</td></tr>
                        </tbody>
                    </table>
                    """ else ""}

                    <div class="seal-box">
                        <div style="font-weight:700;color:#0B6B44;">&#128737; SHA-256 PAYLOAD INTEGRITY CHECKSUM</div>
                        <div class="mono" style="font-size:10px;word-break:break-all;margin-top:3px;">${esc(snapshot.checksumSha256)}</div>
                    </div>

                    <div class="footer-note">
                        Official Super Admin Disaster Recovery Manifest • Generated on ${esc(fmtNow())}<br/>
                        Attorney-Client Privileged Messages &amp; Case Documents strictly excluded per BSA Section 132.
                    </div>
                </div>
            </body>
            </html>
        """.trimIndent()

        launchPrintJob(context, "HireAdvocate_BackupCert_${snapshot.id.take(24)}", html, onError)
    }

    /**
     * 6. Official 4-Stage Escrow Dispute Determination & Settlement Order (PDF & Printer)
     * Complies with BCI Rule 36 (₹0 arbitration fee), BSA 2023 s.132 (redacted evidence vault only),
     * and Indian Contract Act s.28 (explicit non-waiver of statutory legal remedies).
     */
    fun printDisputeResolutionOrder(
        context: Context,
        dispute: EscrowDispute,
        entries: List<DisputeEntry>,
        onError: ((String) -> Unit)? = null
    ) {
        val stageEnum = DisputeStage.fromWire(dispute.stage)
        val reasonEnum = DisputeReasonCategory.fromWire(dispute.reasonCategory)
        val effectiveRefund = if (stageEnum.isClosed && stageEnum != DisputeStage.WITHDRAWN) {
            dispute.finalClientRefundInr
        } else {
            dispute.proposedClientRefundInr
        }
        val effectiveRelease = if (stageEnum.isClosed && stageEnum != DisputeStage.WITHDRAWN) {
            dispute.finalAdvocateReleaseInr
        } else {
            dispute.proposedAdvocateReleaseInr
        }
        val gstPreview = DisputeEngine.computeRefundGstPreview(
            disputedTotalInr = dispute.disputedTotalInr,
            disputedGstInr = dispute.disputedGstInr,
            clientRefundInr = effectiveRefund
        )

        val timelineRows = entries.sortedBy { it.createdAt?.seconds ?: 0L }.joinToString("") { entry ->
            """
            <tr>
                <td class="mono" style="white-space:nowrap;">${esc(fmtDate(entry.createdAt))}</td>
                <td><b>${esc(entry.entryType.replace("_", " "))}</b><br/><span style="font-size:10px;color:#5C6B82;">${esc(entry.authorName)} (${esc(entry.authorRole)})</span></td>
                <td><b>${esc(entry.title)}</b><br/><span style="font-size:10.5px;color:#2E3A4D;">${esc(entry.body)}</span>${if (!entry.referenceCode.isNullOrBlank()) """<br/><span class="mono" style="font-size:9.5px;color:#1B365D;">Ref: ${esc(entry.referenceCode)}</span>""" else ""}</td>
            </tr>
            """
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"/>${baseCss()}</head>
            <body class="sans">
                <div class="header-band">
                    <div>
                        <p class="brand-title">ESCROW DISPUTE DETERMINATION &amp; SETTLEMENT ORDER</p>
                        <div class="brand-sub">Hire Advocate 4-Stage Privilege-Safe Dispute Center • ₹0 Arbitration Fee (BCI Rule 36 Safe)</div>
                    </div>
                    <div class="logo-box sans" style="background:#1B365D;color:#E5C86A;font-weight:700;font-size:20px;">&#9878;</div>
                </div>
                <div style="padding:18px 22px;border:1px solid #DCE3EE;border-top:none;">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
                        <span class="badge badge-navy">Case No: ${esc(dispute.caseNumber)}</span>
                        <span class="badge ${if (stageEnum.isClosed) "badge-green" else "badge-amber"}">${esc(stageEnum.label)}</span>
                    </div>
                    ${if (dispute.sandboxMode) """<div style="background:#FFF4E0;border:1px solid #E5A024;color:#8A4B00;padding:8px 12px;border-radius:6px;font-size:10.5px;font-weight:700;margin-bottom:12px;">SANDBOX TESTING RECORD — NO REAL BANK FUNDS DEBITED OR SETTLED</div>""" else ""}
                    ${if (dispute.chargebackHold) """<div style="background:#FDECEC;border:1px solid #B3261E;color:#8E1B14;padding:8px 12px;border-radius:6px;font-size:10.5px;font-weight:700;margin-bottom:12px;">CHARGEBACK / BANK DISPUTE HOLD ACTIVE — PAYOUT FROZEN PENDING BANK RECONCILIATION</div>""" else ""}
                    <table class="meta-grid">
                        <tr>
                            <td>
                                <div class="meta-label">Client (Payer)</div>
                                <div class="meta-val">${esc(dispute.clientName)}</div>
                                <div style="font-size:10.5px;color:#5C6B82;">UID: <span class="mono">${esc(dispute.clientId.take(16))}</span></div>
                            </td>
                            <td>
                                <div class="meta-label">Advocate (Service Provider)</div>
                                <div class="meta-val">${esc(dispute.advocateName)}</div>
                                <div style="font-size:10.5px;color:#5C6B82;">UID: <span class="mono">${esc(dispute.advocateId.take(16))}</span></div>
                            </td>
                        </tr>
                        <tr>
                            <td>
                                <div class="meta-label">Matter &amp; Payment Ref</div>
                                <div class="meta-val">${esc(dispute.matterTitle)}</div>
                                <div style="font-size:10.5px;color:#5C6B82;">Payment ID: <span class="mono">${esc(dispute.paymentId)}</span> • Reason: <b>${esc(reasonEnum.label)}</b></div>
                            </td>
                            <td>
                                <div class="meta-label">Filing &amp; Resolution</div>
                                <div style="font-size:10.5px;">Filed by: <b>${esc(dispute.filedByName)} (${esc(dispute.filedByRole)})</b></div>
                                <div style="font-size:10.5px;">Opened: <b>${esc(fmtDate(dispute.createdAt))}</b></div>
                                ${if (dispute.resolvedAt != null) """<div style="font-size:10.5px;color:#0B6B44;">Resolved: <b>${esc(fmtDate(dispute.resolvedAt))}</b></div>""" else ""}
                            </td>
                        </tr>
                    </table>

                    <div class="section-title">Escrow Split &amp; GST Credit Note Allocation</div>
                    <table class="ledger">
                        <thead>
                            <tr><th>Line Item</th><th style="text-align:right;">Amount (INR)</th></tr>
                        </thead>
                        <tbody>
                            <tr><td>Total Escrow Amount in Dispute (Base ₹${dispute.disputedBaseFeeInr} + GST ₹${dispute.disputedGstInr})</td><td class="num">₹${dispute.disputedTotalInr}.00</td></tr>
                            <tr><td>Dispute / Arbitration Platform Fee (BCI Rule 36 Compliant)</td><td class="num">₹0.00</td></tr>
                            <tr><td>Allocation to Client Refund ${if (!dispute.creditNoteNumber.isNullOrBlank()) "(Credit Note: ${esc(dispute.creditNoteNumber)})" else ""}</td><td class="num">₹$effectiveRefund.00</td></tr>
                            <tr><td>Pro-Rata GST Credit Adjustment (18% Proportional)</td><td class="num">₹${gstPreview.second}.00</td></tr>
                            <tr class="total-row"><td>ALLOCATION TO ADVOCATE ESCROW RELEASE</td><td class="num">₹$effectiveRelease.00</td></tr>
                        </tbody>
                    </table>

                    ${if (!dispute.resolutionSummary.isNullOrBlank()) """
                    <div style="background:#EEF6F2;border:1px solid #B7DEC9;padding:10px 14px;border-radius:6px;margin-bottom:12px;">
                        <div style="font-weight:700;color:#0B6B44;font-size:11px;margin-bottom:4px;">DETERMINATION / SETTLEMENT SUMMARY (${esc(dispute.resolvedByRole ?: "ESCROW DESK")})</div>
                        <div style="font-size:11.5px;color:#1B2430;">${esc(dispute.resolutionSummary)}</div>
                    </div>
                    """ else ""}

                    <div class="section-title">Redacted Dispute Audit Trail (${entries.size} Entries)</div>
                    <table class="ledger">
                        <thead>
                            <tr><th>Timestamp</th><th>Event &amp; Actor</th><th>Redacted Record</th></tr>
                        </thead>
                        <tbody>
                            ${if (timelineRows.isNotBlank()) timelineRows else """<tr><td colspan="3" style="text-align:center;color:#5C6B82;">No entries recorded yet.</td></tr>"""}
                        </tbody>
                    </table>

                    <div style="background:#F4F7FB;border:1px solid #DCE3EE;padding:10px 14px;border-radius:6px;font-size:10px;color:#2E3A4D;line-height:1.45;margin-top:10px;">
                        <b>BSA 2023 s.132 Privilege Shield:</b> This dispute record is strictly isolated from private attorney-client chat messages and confidential case documents. Only party-redacted administrative submissions were reviewed.<br/>
                        <b>Statutory Non-Waiver Notice (Indian Contract Act s.28 / Advocates Act 1961 s.35 / CPA 2019):</b> ${esc(DisputeEngine.STATUTORY_NON_WAIVER_NOTICE)}
                    </div>

                    <div class="seal-box">
                        <div style="font-weight:700;color:#0B6B44;">&#128737; SHA-256 TAMPER-EVIDENT DISPUTE LEDGER SEAL</div>
                        <div class="mono" style="font-size:10px;word-break:break-all;margin-top:3px;">${esc(dispute.ledgerHash ?: "RECORDED")}</div>
                    </div>

                    <div class="footer-note">Generated on ${esc(fmtNow())} • Hire Advocate 4-Stage Privilege-Safe Escrow Dispute Center</div>
                </div>
            </body>
            </html>
        """.trimIndent()

        launchPrintJob(context, "HireAdvocate_Dispute_${dispute.caseNumber}", html, onError)
    }
}
