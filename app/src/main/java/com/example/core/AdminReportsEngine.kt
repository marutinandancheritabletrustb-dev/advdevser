package com.example.core

import com.example.data.AdminReportType
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.AuditLog
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.ComplaintRecord
import com.example.data.ComplaintStatus
import com.example.data.DisputeStage
import com.example.data.EmailDeliveryStatus
import com.example.data.EmailOutboxRecord
import com.example.data.EnquiryStatus
import com.example.data.EscrowDispute
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.RequirementStatus
import com.example.data.UserProfile
import com.example.data.VerificationStatus
import com.example.data.WithdrawalStatus
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ReportRangeOption(val label: String, val shortLabel: String, val days: Int?) {
    ALL("All Time", "All", null),
    TODAY("Today", "Today", 1),
    DAYS_7("Last 7 Days", "7D", 7),
    DAYS_30("Last 30 Days", "30D", 30),
    DAYS_90("Last 90 Days", "90D", 90)
}

enum class ReportAccentKind {
    PRIMARY,
    ESCROW,
    SUCCESS,
    WARNING,
    ERROR,
    INFO,
    GOLD
}

data class ReportKpiSpec(
    val label: String,
    val value: String,
    val subtitle: String? = null,
    val accent: ReportAccentKind = ReportAccentKind.PRIMARY
)

data class ReportChartSlice(
    val label: String,
    val value: Double,
    val formattedValue: String,
    val accent: ReportAccentKind
)

data class ReportBarItem(
    val label: String,
    val count: Long,
    val displayValue: String,
    val fraction: Float,
    val accent: ReportAccentKind
)

data class DailyPulseBucket(
    val dayLabel: String,
    val mattersCount: Int,
    val paymentsCount: Int,
    val auditsCount: Int
)

data class AdminFinancialMetrics(
    val totalInvoicesCount: Int,
    val fundedInvoicesCount: Int,
    val unfundedPendingCount: Int,
    val capturedGrossInr: Long,
    val netReleasedToAdvocatesInr: Long,
    val escrowHeldInr: Long,
    val disputedEscrowInr: Long,
    val unfundedPendingInr: Long,
    val totalRefundedInr: Long,
    val grossGstCollectedInr: Long,
    val refundedGstCreditInr: Long,
    val netGstLiabilityInr: Long,
    val settledPayoutsInr: Long,
    val pendingPayoutsInr: Long,
    val rejectedPayoutsInr: Long,
    val ledgerVerifiedCount: Int,
    val ledgerTamperedCount: Int
)

data class AdminReportDataset(
    val users: List<UserProfile> = emptyList(),
    val advocates: List<AdvocateProfile> = emptyList(),
    val enquiries: List<LegalEnquiry> = emptyList(),
    val payments: List<PaymentRecord> = emptyList(),
    val withdrawals: List<PayoutWithdrawal> = emptyList(),
    val complaints: List<ComplaintRecord> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val caseRequirements: List<CaseRequirement> = emptyList(),
    val caseBids: List<CaseBid> = emptyList(),
    val disputes: List<EscrowDispute> = emptyList(),
    val reviews: List<AdvocateReview> = emptyList(),
    val emailOutbox: List<EmailOutboxRecord> = emptyList()
)

data class AdminReportPayload(
    val kpis: List<ReportKpiSpec>,
    val financial: AdminFinancialMetrics,
    val allocationTitle: String,
    val allocationCenterLabel: String,
    val allocationCenterValue: String,
    val allocationSlices: List<ReportChartSlice>,
    val breakdownTitle: String,
    val breakdownSubtitle: String,
    val breakdownBars: List<ReportBarItem>,
    val dailyPulse: List<DailyPulseBucket>,
    val executiveHighlights: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>,
    val statusColumnIndex: Int?
)

object AdminReportsEngine {

    private val indianLocale: Locale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun formatInr(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(indianLocale)
        return if (amount < 0L) "-₹${formatter.format(-amount)}" else "₹${formatter.format(amount)}"
    }

    fun formatCompactInr(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0L) "-" else ""
        return when {
            abs >= 10_000_000L -> String.format(indianLocale, "%s₹%.2fCr", sign, abs / 10_000_000.0)
            abs >= 100_000L -> String.format(indianLocale, "%s₹%.2fL", sign, abs / 100_000.0)
            abs >= 1_000L -> String.format(indianLocale, "%s₹%.1fK", sign, abs / 1_000.0)
            else -> "$sign₹$abs"
        }
    }

    fun formatReportDate(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return "—"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(date)
    }

    fun formatReportShortDate(ts: Timestamp?): String {
        val date = ts?.toDate() ?: return "—"
        return SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(date)
    }

    fun windowStartMillis(days: Int?, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (days == null) return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (days > 1) {
                add(Calendar.DAY_OF_YEAR, -(days - 1))
            }
        }
        return cal.timeInMillis
    }

    fun Timestamp?.inWindow(days: Int?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val startMs = windowStartMillis(days, nowMillis) ?: return true
        val tsDate = this?.toDate() ?: return false
        return tsDate.time in startMs..nowMillis
    }

    fun filterDataset(
        dataset: AdminReportDataset,
        range: ReportRangeOption,
        searchQuery: String,
        nowMillis: Long = System.currentTimeMillis()
    ): AdminReportDataset {
        val q = searchQuery.trim().lowercase()
        val days = range.days

        return AdminReportDataset(
            users = dataset.users.filter { u ->
                u.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        u.displayName.lowercase().contains(q) ||
                        u.email.lowercase().contains(q) ||
                        u.role.lowercase().contains(q) ||
                        u.accountStatus.lowercase().contains(q) ||
                        (u.city ?: "").lowercase().contains(q) ||
                        (u.district ?: "").lowercase().contains(q) ||
                        (u.state ?: "").lowercase().contains(q)
                    )
            },
            advocates = dataset.advocates.filter { a ->
                a.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        a.fullName.lowercase().contains(q) ||
                        a.enrollmentNumber.lowercase().contains(q) ||
                        a.stateBarCouncil.lowercase().contains(q) ||
                        a.city.lowercase().contains(q) ||
                        a.state.lowercase().contains(q) ||
                        a.verificationStatus.lowercase().contains(q) ||
                        a.practiceAreas.any { it.lowercase().contains(q) }
                    )
            },
            enquiries = dataset.enquiries.filter { e ->
                e.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        e.subject.lowercase().contains(q) ||
                        e.clientName.lowercase().contains(q) ||
                        e.advocateName.lowercase().contains(q) ||
                        e.practiceArea.lowercase().contains(q) ||
                        e.district.lowercase().contains(q) ||
                        e.state.lowercase().contains(q) ||
                        e.status.lowercase().contains(q)
                    )
            },
            payments = dataset.payments.filter { p ->
                p.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        p.invoiceNumber.lowercase().contains(q) ||
                        p.clientName.lowercase().contains(q) ||
                        p.advocateName.lowercase().contains(q) ||
                        p.status.lowercase().contains(q) ||
                        (p.milestoneTitle ?: "").lowercase().contains(q) ||
                        (p.creditNoteNumber ?: "").lowercase().contains(q) ||
                        (p.paymentReference ?: "").lowercase().contains(q) ||
                        (p.gatewayTransactionId ?: "").lowercase().contains(q)
                    )
            },
            withdrawals = dataset.withdrawals.filter { w ->
                w.requestedAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        w.advocateName.lowercase().contains(q) ||
                        w.accountHolderName.lowercase().contains(q) ||
                        w.destinationLabel.lowercase().contains(q) ||
                        (w.utrNumber ?: "").lowercase().contains(q) ||
                        w.status.lowercase().contains(q)
                    )
            },
            complaints = dataset.complaints.filter { c ->
                c.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        c.targetName.lowercase().contains(q) ||
                        c.category.lowercase().contains(q) ||
                        c.reporterName.lowercase().contains(q) ||
                        c.description.lowercase().contains(q) ||
                        c.status.lowercase().contains(q) ||
                        (c.grievanceTrack ?: "").lowercase().contains(q)
                    )
            },
            auditLogs = dataset.auditLogs.filter { l ->
                l.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        l.action.lowercase().contains(q) ||
                        l.details.lowercase().contains(q) ||
                        l.actorEmail.lowercase().contains(q) ||
                        l.actorRole.lowercase().contains(q) ||
                        l.category.lowercase().contains(q) ||
                        l.severity.lowercase().contains(q)
                    )
            },
            caseRequirements = dataset.caseRequirements.filter { r ->
                r.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        r.title.lowercase().contains(q) ||
                        r.clientDisplayName.lowercase().contains(q) ||
                        r.practiceArea.lowercase().contains(q) ||
                        r.city.lowercase().contains(q) ||
                        r.state.lowercase().contains(q) ||
                        r.status.lowercase().contains(q)
                    )
            },
            caseBids = dataset.caseBids.filter { b ->
                b.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        b.advocateName.lowercase().contains(q) ||
                        b.advocateCity.lowercase().contains(q) ||
                        b.status.lowercase().contains(q)
                    )
            },
            disputes = dataset.disputes.filter { d ->
                d.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        d.caseNumber.lowercase().contains(q) ||
                        d.matterTitle.lowercase().contains(q) ||
                        d.clientName.lowercase().contains(q) ||
                        d.advocateName.lowercase().contains(q) ||
                        d.stage.lowercase().contains(q) ||
                        d.reasonCategory.lowercase().contains(q)
                    )
            },
            reviews = dataset.reviews.filter { rv ->
                rv.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        rv.advocateName.lowercase().contains(q) ||
                        rv.clientName.lowercase().contains(q) ||
                        rv.practiceArea.lowercase().contains(q)
                    )
            },
            emailOutbox = dataset.emailOutbox.filter { em ->
                em.createdAt.inWindow(days, nowMillis) && (
                    q.isEmpty() ||
                        em.recipientName.lowercase().contains(q) ||
                        (em.recipientEmail ?: "").lowercase().contains(q) ||
                        em.eventType.lowercase().contains(q) ||
                        em.status.lowercase().contains(q)
                    )
            }
        )
    }

    fun computeFinancialMetrics(
        payments: List<PaymentRecord>,
        withdrawals: List<PayoutWithdrawal>
    ): AdminFinancialMetrics {
        var fundedCount = 0
        var unfundedCount = 0
        var capturedGross = 0L
        var netReleased = 0L
        var escrowHeld = 0L
        var disputedEscrow = 0L
        var unfundedPending = 0L
        var totalRefunded = 0L
        var grossGst = 0L
        var refundedGst = 0L
        var ledgerVerified = 0
        var ledgerTampered = 0

        for (p in payments) {
            val st = PaymentStatus.fromWire(p.status)
            val total = p.effectiveTotalInr.coerceAtLeast(0L)
            val gst = p.effectiveGstInr.coerceAtLeast(0L)
            val refunded = if (st == PaymentStatus.REFUNDED && p.effectiveRefundedInr <= 0L) {
                total
            } else {
                p.effectiveRefundedInr.coerceIn(0L, total)
            }

            if (!p.ledgerHash.isNullOrBlank()) {
                if (p.verifyLedgerIntegrity()) ledgerVerified++ else ledgerTampered++
            }

            if (st == PaymentStatus.PENDING) {
                unfundedCount++
                unfundedPending += total
            } else {
                fundedCount++
                capturedGross += total
                grossGst += gst

                when (st) {
                    PaymentStatus.ESCROW_FUNDED -> {
                        escrowHeld += total
                    }
                    PaymentStatus.DISPUTED, PaymentStatus.REFUND_REQUESTED -> {
                        escrowHeld += total
                        disputedEscrow += total
                    }
                    PaymentStatus.RELEASED, PaymentStatus.PAID,
                    PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.RESOLVED -> {
                        netReleased += (total - refunded).coerceAtLeast(0L)
                    }
                    PaymentStatus.REFUNDED -> Unit
                    PaymentStatus.PENDING -> Unit
                }

                if (refunded > 0L) {
                    totalRefunded += refunded
                    refundedGst += DisputeEngine.computeRefundGstPreview(
                        disputedTotalInr = total,
                        disputedGstInr = gst,
                        clientRefundInr = refunded
                    ).second
                }
            }
        }

        val settledPayouts = withdrawals
            .filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.SETTLED }
            .sumOf { if (it.netPayoutInr > 0L) it.netPayoutInr else it.amountInr }

        val pendingPayouts = withdrawals
            .filter {
                val ws = WithdrawalStatus.fromWire(it.status)
                ws == WithdrawalStatus.REQUESTED || ws == WithdrawalStatus.PROCESSING
            }
            .sumOf { it.amountInr }

        val rejectedPayouts = withdrawals
            .filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.REJECTED }
            .sumOf { it.amountInr }

        return AdminFinancialMetrics(
            totalInvoicesCount = payments.size,
            fundedInvoicesCount = fundedCount,
            unfundedPendingCount = unfundedCount,
            capturedGrossInr = capturedGross,
            netReleasedToAdvocatesInr = netReleased,
            escrowHeldInr = escrowHeld,
            disputedEscrowInr = disputedEscrow,
            unfundedPendingInr = unfundedPending,
            totalRefundedInr = totalRefunded,
            grossGstCollectedInr = grossGst,
            refundedGstCreditInr = refundedGst,
            netGstLiabilityInr = (grossGst - refundedGst).coerceAtLeast(0L),
            settledPayoutsInr = settledPayouts,
            pendingPayoutsInr = pendingPayouts,
            rejectedPayoutsInr = rejectedPayouts,
            ledgerVerifiedCount = ledgerVerified,
            ledgerTamperedCount = ledgerTampered
        )
    }

    fun computeDailyPulse(
        enquiries: List<LegalEnquiry>,
        payments: List<PaymentRecord>,
        auditLogs: List<AuditLog>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DailyPulseBucket> {
        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val dayStarts = (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            cal.timeInMillis
        }

        return dayStarts.mapIndexed { idx, startMs ->
            val endMs = if (idx < dayStarts.lastIndex) dayStarts[idx + 1] else nowMillis + 1L
            val label = dayFmt.format(Date(startMs))
            val mCount = enquiries.count { tsInRange(it.createdAt, startMs, endMs) }
            val pCount = payments.count { tsInRange(it.createdAt, startMs, endMs) }
            val aCount = auditLogs.count { tsInRange(it.createdAt, startMs, endMs) }
            DailyPulseBucket(
                dayLabel = label,
                mattersCount = mCount,
                paymentsCount = pCount,
                auditsCount = aCount
            )
        }
    }

    private fun tsInRange(ts: Timestamp?, startInclusive: Long, endExclusive: Long): Boolean {
        val ms = ts?.toDate()?.time ?: return false
        return ms in startInclusive until endExclusive
    }

    private fun buildFinancialSlices(fin: AdminFinancialMetrics): List<ReportChartSlice> {
        val raw = listOf(
            ReportChartSlice("Net Released", fin.netReleasedToAdvocatesInr.toDouble(), formatCompactInr(fin.netReleasedToAdvocatesInr), ReportAccentKind.SUCCESS),
            ReportChartSlice("In Escrow", fin.escrowHeldInr.toDouble(), formatCompactInr(fin.escrowHeldInr), ReportAccentKind.INFO),
            ReportChartSlice("Refunded", fin.totalRefundedInr.toDouble(), formatCompactInr(fin.totalRefundedInr), ReportAccentKind.ERROR),
            ReportChartSlice("Unfunded Pending", fin.unfundedPendingInr.toDouble(), formatCompactInr(fin.unfundedPendingInr), ReportAccentKind.WARNING)
        )
        return raw.filter { it.value > 0.0 }.ifEmpty {
            listOf(ReportChartSlice("No Volume Yet", 1.0, "₹0", ReportAccentKind.PRIMARY))
        }
    }

    private fun barsFromCounts(
        items: List<Triple<String, Long, ReportAccentKind>>,
        valueFormatter: (Long) -> String = { "$it" }
    ): List<ReportBarItem> {
        val max = items.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
        return items.map { (label, count, accent) ->
            ReportBarItem(
                label = label,
                count = count,
                displayValue = valueFormatter(count),
                fraction = (count.toFloat() / max.toFloat()).coerceIn(0f, 1f),
                accent = accent
            )
        }
    }

    fun buildReportPayload(
        reportType: AdminReportType,
        filtered: AdminReportDataset,
        nowMillis: Long = System.currentTimeMillis()
    ): AdminReportPayload {
        val fin = computeFinancialMetrics(filtered.payments, filtered.withdrawals)
        val users = filtered.users
        val advocates = filtered.advocates
        val enquiries = filtered.enquiries
        val payments = filtered.payments
        val withdrawals = filtered.withdrawals
        val complaints = filtered.complaints
        val auditLogs = filtered.auditLogs
        val reqs = filtered.caseRequirements
        val bids = filtered.caseBids
        val disputes = filtered.disputes
        val reviews = filtered.reviews
        val emails = filtered.emailOutbox

        val pulse = computeDailyPulse(enquiries, payments, auditLogs, nowMillis)

        val activeUsers = users.count { it.accountStatus.equals("ACTIVE", ignoreCase = true) }
        val suspendedUsers = users.count { !it.accountStatus.equals("ACTIVE", ignoreCase = true) }
        val verifiedAdvocates = advocates.count { VerificationStatus.fromWire(it.verificationStatus) == VerificationStatus.VERIFIED }
        val pendingAdvocates = advocates.count { VerificationStatus.fromWire(it.verificationStatus) == VerificationStatus.PENDING }
        val rejectedAdvocates = advocates.count { VerificationStatus.fromWire(it.verificationStatus) == VerificationStatus.REJECTED }

        val activeMatters = enquiries.count { !EnquiryStatus.fromWire(it.status).terminal() }
        val completedMatters = enquiries.count { EnquiryStatus.fromWire(it.status).terminal() }
        val dualSignedMatters = enquiries.count { it.agreementStatus == "DUAL_SIGNED" }

        val openComplaints = complaints.count {
            val st = ComplaintStatus.fromWire(it.status)
            st == ComplaintStatus.OPEN || st == ComplaintStatus.INVESTIGATING
        }
        val closedComplaints = complaints.size - openComplaints

        val activeDisputes = disputes.count { !DisputeStage.fromWire(it.stage).isClosed }
        val stage4Disputes = disputes.count { DisputeStage.fromWire(it.stage) == DisputeStage.STAGE_4_ESCROW_REVIEW }
        val closedDisputes = disputes.size - activeDisputes

        val failedEmails = emails.count { EmailDeliveryStatus.fromWire(it.status) == EmailDeliveryStatus.FAILED }
        val avgRating = if (reviews.isEmpty()) 0.0 else reviews.map { it.rating.toDouble() }.average()

        val verifyPct = if (advocates.isEmpty()) 0 else ((verifiedAdvocates * 100.0) / advocates.size).toInt()
        val slaClosurePct = if (complaints.isEmpty()) 100 else ((closedComplaints * 100.0) / complaints.size).toInt()
        val disputeClearPct = if (disputes.isEmpty()) 100 else ((closedDisputes * 100.0) / disputes.size).toInt()

        val highlights = listOf(
            "Bar Council Verification Rate" to "$verifyPct% ($verifiedAdvocates/${advocates.size})",
            "Grievance Resolution Rate" to "$slaClosurePct% ($closedComplaints/${complaints.size})",
            "Dispute Closure Rate" to "$disputeClearPct% ($closedDisputes/${disputes.size})",
            "SHA-256 Payment Seals" to if (fin.ledgerTamperedCount == 0) "${fin.ledgerVerifiedCount} Verified" else "${fin.ledgerTamperedCount} Tamper Alert",
            "Net GST Liability (18%)" to formatInr(fin.netGstLiabilityInr),
            "Advocate Avg. Client Rating" to if (reviews.isEmpty()) "No Reviews" else String.format(indianLocale, "%.1f ★ (%d)", avgRating, reviews.size)
        )

        return when (reportType) {
            AdminReportType.EXECUTIVE_SUMMARY -> {
                val moduleBars = barsFromCounts(
                    listOf(
                        Triple("Verified Advocates", verifiedAdvocates.toLong(), ReportAccentKind.SUCCESS),
                        Triple("Active Matters", activeMatters.toLong(), ReportAccentKind.INFO),
                        Triple("Funded Invoices", fin.fundedInvoicesCount.toLong(), ReportAccentKind.ESCROW),
                        Triple("Pending Payouts", withdrawals.count {
                            WithdrawalStatus.fromWire(it.status) in listOf(WithdrawalStatus.REQUESTED, WithdrawalStatus.PROCESSING)
                        }.toLong(), ReportAccentKind.WARNING),
                        Triple("Open Disputes & Tickets", (activeDisputes + openComplaints).toLong(), ReportAccentKind.ERROR)
                    )
                )
                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Captured Volume", formatCompactInr(fin.capturedGrossInr), "${fin.fundedInvoicesCount} funded invoices", ReportAccentKind.ESCROW),
                        ReportKpiSpec("Held in Escrow", formatCompactInr(fin.escrowHeldInr), "${formatCompactInr(fin.disputedEscrowInr)} disputed", ReportAccentKind.INFO),
                        ReportKpiSpec("Net Released", formatCompactInr(fin.netReleasedToAdvocatesInr), "100% advocate share", ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Net GST (18%)", formatCompactInr(fin.netGstLiabilityInr), "${formatCompactInr(fin.refundedGstCreditInr)} reversed", ReportAccentKind.GOLD),
                        ReportKpiSpec("Settled Payouts", formatCompactInr(fin.settledPayoutsInr), "${formatCompactInr(fin.pendingPayoutsInr)} queued", ReportAccentKind.PRIMARY),
                        ReportKpiSpec("Users & Advocates", "${users.size} / ${advocates.size}", "$verifiedAdvocates verified • $activeUsers active", ReportAccentKind.PRIMARY)
                    ),
                    financial = fin,
                    allocationTitle = "Escrow & Revenue Allocation",
                    allocationCenterLabel = "Captured",
                    allocationCenterValue = formatCompactInr(fin.capturedGrossInr),
                    allocationSlices = buildFinancialSlices(fin),
                    breakdownTitle = "Platform Operational Funnel",
                    breakdownSubtitle = "Live counts across compliance, matters & financial queues",
                    breakdownBars = moduleBars,
                    dailyPulse = pulse,
                    executiveHighlights = highlights,
                    headers = listOf("Platform Module", "Total", "Healthy / Settled", "Attention / Pending", "Status"),
                    rows = listOf(
                        listOf("User Accounts", "${users.size}", "$activeUsers Active", "$suspendedUsers Suspended/Inactive", if (suspendedUsers == 0) "HEALTHY" else "MONITOR"),
                        listOf("Advocate Directory", "${advocates.size}", "$verifiedAdvocates Verified ($verifyPct%)", "$pendingAdvocates Pending • $rejectedAdvocates Rejected", if (pendingAdvocates > 0) "PENDING REVIEW" else "CURRENT"),
                        listOf("Legal Matters", "${enquiries.size}", "$completedMatters Closed • $dualSignedMatters Dual-Signed", "$activeMatters Active", "ACTIVE"),
                        listOf("Case Market & Bids", "${reqs.size} briefs", "${reqs.count { it.status == "AWARDED" }} Awarded (${bids.size} bids)", "${reqs.count { it.status == "OPEN" }} Open", "ACTIVE"),
                        listOf("Escrow Ledger", "${payments.size} invoices", "${formatInr(fin.netReleasedToAdvocatesInr)} Net Released", "${formatInr(fin.escrowHeldInr)} Held • ${formatInr(fin.unfundedPendingInr)} Unfunded", if (fin.ledgerTamperedCount > 0) "INTEGRITY ALERT" else "SEALED"),
                        listOf("4-Stage Disputes", "${disputes.size} cases", "$closedDisputes Closed", "$activeDisputes Active ($stage4Disputes Stage 4)", if (stage4Disputes > 0) "ACTION NEEDED" else "CLEAR"),
                        listOf("Advocate Payouts", "${withdrawals.size} reqs", "${formatInr(fin.settledPayoutsInr)} Settled", "${formatInr(fin.pendingPayoutsInr)} Queued", if (fin.pendingPayoutsInr > 0) "QUEUE" else "SETTLED"),
                        listOf("Grievances & Alerts", "${complaints.size} tickets", "$closedComplaints Closed ($slaClosurePct%)", "$openComplaints Open • $failedEmails Email Fail", if (openComplaints > 0 || failedEmails > 0) "ATTENTION" else "COMPLIANT")
                    ),
                    statusColumnIndex = 4
                )
            }

            AdminReportType.FINANCIAL_ESCROW -> {
                val statusCounts = PaymentStatus.entries.map { st ->
                    val count = payments.count { PaymentStatus.fromWire(it.status) == st }
                    val accent = when (st) {
                        PaymentStatus.RELEASED, PaymentStatus.PAID, PaymentStatus.RESOLVED -> ReportAccentKind.SUCCESS
                        PaymentStatus.ESCROW_FUNDED -> ReportAccentKind.INFO
                        PaymentStatus.DISPUTED, PaymentStatus.REFUND_REQUESTED, PaymentStatus.REFUNDED -> ReportAccentKind.ERROR
                        else -> ReportAccentKind.WARNING
                    }
                    Triple(st.label, count.toLong(), accent)
                }.filter { it.second > 0L }
                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Captured Gross", formatCompactInr(fin.capturedGrossInr), "${fin.fundedInvoicesCount} funded", ReportAccentKind.ESCROW),
                        ReportKpiSpec("Net Released", formatCompactInr(fin.netReleasedToAdvocatesInr), "Post-refund net", ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Net GST Liability", formatCompactInr(fin.netGstLiabilityInr), "Gross ${formatCompactInr(fin.grossGstCollectedInr)}", ReportAccentKind.GOLD),
                        ReportKpiSpec("Refunded / Credit", formatCompactInr(fin.totalRefundedInr), "${formatCompactInr(fin.unfundedPendingInr)} unpaid", ReportAccentKind.ERROR)
                    ),
                    financial = fin,
                    allocationTitle = "Escrow Capital Split",
                    allocationCenterLabel = "Net GST",
                    allocationCenterValue = formatCompactInr(fin.netGstLiabilityInr),
                    allocationSlices = buildFinancialSlices(fin),
                    breakdownTitle = "Invoice Status Distribution",
                    breakdownSubtitle = "Breakdown of ${payments.size} invoices (${fin.ledgerVerifiedCount} SHA-256 verified)",
                    breakdownBars = barsFromCounts(statusCounts),
                    dailyPulse = emptyList(),
                    executiveHighlights = highlights,
                    headers = listOf("Invoice #", "Client -> Advocate", "Gross (INR)", "GST / Refund", "Status", "Date"),
                    rows = payments.map { p ->
                        val st = PaymentStatus.fromWire(p.status)
                        val refunded = if (st == PaymentStatus.REFUNDED && p.effectiveRefundedInr <= 0L) p.effectiveTotalInr else p.effectiveRefundedInr
                        val taxOrRefund = buildString {
                            append("GST ${formatInr(p.effectiveGstInr)}")
                            if (refunded > 0L) append(" • -${formatInr(refunded)}")
                        }
                        listOf(
                            p.invoiceNumber.ifBlank { p.id.take(10) },
                            "${p.clientName.ifBlank { "Client" }} -> ${p.advocateName.ifBlank { "Advocate" }}",
                            formatInr(p.effectiveTotalInr),
                            taxOrRefund,
                            st.label,
                            formatReportShortDate(p.createdAt)
                        )
                    },
                    statusColumnIndex = 4
                )
            }

            AdminReportType.USERS_ADVOCATES -> {
                val advByUserId = advocates.associateBy { it.userId }
                val clientsCount = users.count { it.role.equals("CLIENT", ignoreCase = true) }
                val advRoleCount = users.count { it.role.equals("ADVOCATE", ignoreCase = true) }
                val agentCount = users.count { it.role.equals("AGENT", ignoreCase = true) }
                val adminCount = users.count { it.role.equals("ADMIN", ignoreCase = true) }

                val roleSlices = listOf(
                    ReportChartSlice("Clients", clientsCount.toDouble(), "$clientsCount", ReportAccentKind.PRIMARY),
                    ReportChartSlice("Advocates", advRoleCount.toDouble(), "$advRoleCount", ReportAccentKind.GOLD),
                    ReportChartSlice("Agents", agentCount.toDouble(), "$agentCount", ReportAccentKind.INFO),
                    ReportChartSlice("Admins", adminCount.toDouble(), "$adminCount", ReportAccentKind.ESCROW)
                ).filter { it.value > 0.0 }.ifEmpty {
                    listOf(ReportChartSlice("No Users", 1.0, "0", ReportAccentKind.PRIMARY))
                }

                val verifBars = barsFromCounts(
                    listOf(
                        Triple("Verified Advocates", verifiedAdvocates.toLong(), ReportAccentKind.SUCCESS),
                        Triple("Pending Bar Check", pendingAdvocates.toLong(), ReportAccentKind.WARNING),
                        Triple("Needs Revision", rejectedAdvocates.toLong(), ReportAccentKind.ERROR),
                        Triple("Active User Accounts", activeUsers.toLong(), ReportAccentKind.INFO),
                        Triple("Suspended / Inactive", suspendedUsers.toLong(), ReportAccentKind.ERROR)
                    )
                )

                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Total Accounts", "${users.size}", "$activeUsers active • $suspendedUsers inactive", ReportAccentKind.PRIMARY),
                        ReportKpiSpec("Verified Advocates", "$verifiedAdvocates / ${advocates.size}", "$verifyPct% verified", ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Pending Bar Checks", "$pendingAdvocates", "$rejectedAdvocates rejected", ReportAccentKind.WARNING),
                        ReportKpiSpec("Agents & Admins", "$agentCount / $adminCount", "Review avg ${if (reviews.isEmpty()) "—" else String.format(indianLocale, "%.1f★", avgRating)}", ReportAccentKind.GOLD)
                    ),
                    financial = fin,
                    allocationTitle = "Account Role Mix",
                    allocationCenterLabel = "Accounts",
                    allocationCenterValue = "${users.size}",
                    allocationSlices = roleSlices,
                    breakdownTitle = "Verification & Account Health",
                    breakdownSubtitle = "Bar Council verification funnel & account status summary",
                    breakdownBars = verifBars,
                    dailyPulse = emptyList(),
                    executiveHighlights = highlights,
                    headers = listOf("Name", "Email", "Role / Bar Reg.", "Location", "Status", "Joined"),
                    rows = users.map { u ->
                        val adv = advByUserId[u.userId.ifBlank { u.id }]
                        val roleDetails = if (adv != null && adv.enrollmentNumber.isNotBlank()) {
                            "${u.role} (${adv.enrollmentNumber} • ${VerificationStatus.fromWire(adv.verificationStatus).label})"
                        } else {
                            u.role
                        }
                        val loc = listOfNotNull(u.city, u.state).filter { it.isNotBlank() }.joinToString(", ").ifBlank {
                            adv?.let { listOf(it.city, it.state).filter { s -> s.isNotBlank() }.joinToString(", ") }
                                ?.takeIf { it.isNotBlank() } ?: "India"
                        }
                        listOf(
                            u.displayName.ifBlank { "Unnamed User" },
                            u.email.ifBlank { "—" },
                            roleDetails,
                            loc,
                            u.accountStatus.ifBlank { "ACTIVE" },
                            formatReportShortDate(u.createdAt)
                        )
                    },
                    statusColumnIndex = 4
                )
            }

            AdminReportType.MATTERS_CASES -> {
                val topAreas = enquiries
                    .groupingBy { it.practiceArea.ifBlank { "General" } }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .mapIndexed { idx, (area, cnt) ->
                        val accent = when (idx % 4) {
                            0 -> ReportAccentKind.PRIMARY
                            1 -> ReportAccentKind.GOLD
                            2 -> ReportAccentKind.ESCROW
                            else -> ReportAccentKind.INFO
                        }
                        Triple(area, cnt.toLong(), accent)
                    }
                val matterSlices = listOf(
                    ReportChartSlice("Active Matters", activeMatters.toDouble(), "$activeMatters", ReportAccentKind.INFO),
                    ReportChartSlice("Completed", enquiries.count { it.status == "COMPLETED" }.toDouble(), "${enquiries.count { it.status == "COMPLETED" }}", ReportAccentKind.SUCCESS),
                    ReportChartSlice("Closed", enquiries.count { it.status == "CLOSED" }.toDouble(), "${enquiries.count { it.status == "CLOSED" }}", ReportAccentKind.WARNING)
                ).filter { it.value > 0.0 }.ifEmpty {
                    listOf(ReportChartSlice("No Matters", 1.0, "0", ReportAccentKind.PRIMARY))
                }
                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Total Matters", "${enquiries.size}", "$activeMatters active", ReportAccentKind.PRIMARY),
                        ReportKpiSpec("Completed / Closed", "$completedMatters", "Completion ledger", ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Dual-Signed Deeds", "$dualSignedMatters", "SHA-256 sealed", ReportAccentKind.ESCROW),
                        ReportKpiSpec("Linked Disputes", "${disputes.size}", "$activeDisputes active", ReportAccentKind.WARNING)
                    ),
                    financial = fin,
                    allocationTitle = "Matter Lifecycle Split",
                    allocationCenterLabel = "Matters",
                    allocationCenterValue = "${enquiries.size}",
                    allocationSlices = matterSlices,
                    breakdownTitle = "Top Practice Areas",
                    breakdownSubtitle = "Highest client demand legal categories",
                    breakdownBars = barsFromCounts(topAreas),
                    dailyPulse = emptyList(),
                    executiveHighlights = highlights,
                    headers = listOf("Subject", "Client -> Advocate", "Area & Jurisdiction", "Agreement", "Status", "Created"),
                    rows = enquiries.map { e ->
                        val loc = listOf(e.district, e.state).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "India" }
                        listOf(
                            e.subject.ifBlank { "Legal Matter" },
                            "${e.clientName.ifBlank { "Client" }} -> ${e.advocateName.ifBlank { "Advocate" }}",
                            "${e.practiceArea.ifBlank { "General" }} • $loc",
                            e.agreementStatus ?: "DRAFT",
                            EnquiryStatus.fromWire(e.status).label,
                            formatReportShortDate(e.createdAt)
                        )
                    },
                    statusColumnIndex = 4
                )
            }

            AdminReportType.CASE_MARKET -> {
                val openReqs = reqs.count { RequirementStatus.fromWire(it.status) == RequirementStatus.OPEN }
                val awardedReqs = reqs.count { RequirementStatus.fromWire(it.status) == RequirementStatus.AWARDED }
                val closedOrMod = reqs.size - openReqs - awardedReqs
                val avgBidsPerBrief = if (reqs.isEmpty()) 0.0 else bids.size.toDouble() / reqs.size.toDouble()

                val marketSlices = listOf(
                    ReportChartSlice("Open Briefs", openReqs.toDouble(), "$openReqs", ReportAccentKind.INFO),
                    ReportChartSlice("Awarded", awardedReqs.toDouble(), "$awardedReqs", ReportAccentKind.SUCCESS),
                    ReportChartSlice("Closed / Moderated", closedOrMod.toDouble(), "$closedOrMod", ReportAccentKind.WARNING)
                ).filter { it.value > 0.0 }.ifEmpty {
                    listOf(ReportChartSlice("No Briefs", 1.0, "0", ReportAccentKind.PRIMARY))
                }
                val topCities = reqs
                    .groupingBy { it.city.ifBlank { "Other" } }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { (city, count) -> Triple(city, count.toLong(), ReportAccentKind.ESCROW) }

                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Requirements", "${reqs.size}", "$openReqs open", ReportAccentKind.PRIMARY),
                        ReportKpiSpec("Awarded Briefs", "$awardedReqs", "${if (reqs.isEmpty()) 0 else (awardedReqs * 100 / reqs.size)}% conversion", ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Total Bids", "${bids.size}", String.format(indianLocale, "%.1f avg/brief", avgBidsPerBrief), ReportAccentKind.GOLD),
                        ReportKpiSpec("Closed / Moderated", "$closedOrMod", "Admin governed", ReportAccentKind.WARNING)
                    ),
                    financial = fin,
                    allocationTitle = "Case Market Funnel",
                    allocationCenterLabel = "Briefs",
                    allocationCenterValue = "${reqs.size}",
                    allocationSlices = marketSlices,
                    breakdownTitle = "Top Requirement Cities",
                    breakdownSubtitle = "Geographic demand across Case Marketplace briefs",
                    breakdownBars = barsFromCounts(topCities),
                    dailyPulse = emptyList(),
                    executiveHighlights = highlights,
                    headers = listOf("Brief Title", "Posted By", "Practice & City", "Bids", "Status", "Posted"),
                    rows = reqs.map { r ->
                        listOf(
                            r.title.ifBlank { "Untitled Brief" },
                            r.clientDisplayName.ifBlank { r.postedByRole },
                            "${r.practiceArea} • ${r.city.ifBlank { r.state.ifBlank { "India" } }}",
                            "${r.bidCount} bids",
                            RequirementStatus.fromWire(r.status).label,
                            formatReportShortDate(r.createdAt)
                        )
                    },
                    statusColumnIndex = 4
                )
            }

            AdminReportType.PAYOUTS_UTR -> {
                val settledList = withdrawals.filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.SETTLED }
                val queueList = withdrawals.filter {
                    WithdrawalStatus.fromWire(it.status) in listOf(WithdrawalStatus.REQUESTED, WithdrawalStatus.PROCESSING)
                }
                val rejectedList = withdrawals.filter {
                    WithdrawalStatus.fromWire(it.status) in listOf(WithdrawalStatus.REJECTED, WithdrawalStatus.CANCELLED)
                }
                val bankCount = withdrawals.count { it.methodType == "BANK_ACCOUNT" }
                val upiCount = withdrawals.count { it.methodType == "UPI" }

                val payoutSlices = listOf(
                    ReportChartSlice("Settled", fin.settledPayoutsInr.toDouble(), formatCompactInr(fin.settledPayoutsInr), ReportAccentKind.SUCCESS),
                    ReportChartSlice("In Queue", fin.pendingPayoutsInr.toDouble(), formatCompactInr(fin.pendingPayoutsInr), ReportAccentKind.WARNING),
                    ReportChartSlice("Rejected", fin.rejectedPayoutsInr.toDouble(), formatCompactInr(fin.rejectedPayoutsInr), ReportAccentKind.ERROR)
                ).filter { it.value > 0.0 }.ifEmpty {
                    listOf(ReportChartSlice("No Payouts", 1.0, "₹0", ReportAccentKind.PRIMARY))
                }

                val channelBars = barsFromCounts(
                    listOf(
                        Triple("Bank Transfer (IMPS/NEFT)", bankCount.toLong(), ReportAccentKind.PRIMARY),
                        Triple("Instant UPI VPA", upiCount.toLong(), ReportAccentKind.ESCROW),
                        Triple("Settled with UTR", settledList.size.toLong(), ReportAccentKind.SUCCESS),
                        Triple("Pending Queue", queueList.size.toLong(), ReportAccentKind.WARNING),
                        Triple("Rejected / Cancelled", rejectedList.size.toLong(), ReportAccentKind.ERROR)
                    )
                )

                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Settled Payouts", formatCompactInr(fin.settledPayoutsInr), "${settledList.size} disbursements", ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Pending Queue", formatCompactInr(fin.pendingPayoutsInr), "${queueList.size} requests", ReportAccentKind.WARNING),
                        ReportKpiSpec("Platform Fee", "₹0", "BCI Rule 36 compliant", ReportAccentKind.ESCROW),
                        ReportKpiSpec("Rejected / Cancelled", "${rejectedList.size}", formatCompactInr(fin.rejectedPayoutsInr), ReportAccentKind.ERROR)
                    ),
                    financial = fin,
                    allocationTitle = "Disbursement Volume Split",
                    allocationCenterLabel = "Settled",
                    allocationCenterValue = formatCompactInr(fin.settledPayoutsInr),
                    allocationSlices = payoutSlices,
                    breakdownTitle = "Payout Rails & Queue Health",
                    breakdownSubtitle = "Bank vs UPI disbursement rails and UTR completion",
                    breakdownBars = channelBars,
                    dailyPulse = emptyList(),
                    executiveHighlights = highlights,
                    headers = listOf("Advocate", "Amount (INR)", "Destination", "UTR Reference", "Status", "Requested"),
                    rows = withdrawals.map { w ->
                        val dest = w.destinationLabel.ifBlank { w.upiId ?: w.accountHolderName.ifBlank { "Bank/UPI" } }
                        listOf(
                            w.advocateName.ifBlank { w.accountHolderName.ifBlank { "Advocate" } },
                            formatInr(if (w.netPayoutInr > 0L) w.netPayoutInr else w.amountInr),
                            dest,
                            w.utrNumber?.takeIf { it.isNotBlank() } ?: "—",
                            WithdrawalStatus.fromWire(w.status).label,
                            formatReportShortDate(w.requestedAt)
                        )
                    },
                    statusColumnIndex = 4
                )
            }

            AdminReportType.COMPLAINTS_GOVERNANCE -> {
                val resolvedCnt = complaints.count { ComplaintStatus.fromWire(it.status) == ComplaintStatus.RESOLVED }
                val dismissedCnt = complaints.count { ComplaintStatus.fromWire(it.status) == ComplaintStatus.DISMISSED }
                val investigatingCnt = complaints.count { ComplaintStatus.fromWire(it.status) == ComplaintStatus.INVESTIGATING }
                val openCnt = complaints.count { ComplaintStatus.fromWire(it.status) == ComplaintStatus.OPEN }

                val govSlices = listOf(
                    ReportChartSlice("Resolved", resolvedCnt.toDouble(), "$resolvedCnt", ReportAccentKind.SUCCESS),
                    ReportChartSlice("Investigating", investigatingCnt.toDouble(), "$investigatingCnt", ReportAccentKind.INFO),
                    ReportChartSlice("Open", openCnt.toDouble(), "$openCnt", ReportAccentKind.ERROR),
                    ReportChartSlice("Dismissed", dismissedCnt.toDouble(), "$dismissedCnt", ReportAccentKind.WARNING)
                ).filter { it.value > 0.0 }.ifEmpty {
                    listOf(ReportChartSlice("All Clear", 1.0, "0", ReportAccentKind.SUCCESS))
                }

                val catCounts = complaints
                    .groupingBy { it.category.ifBlank { "OTHER" } }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .map { (cat, cnt) -> Triple(cat.replace("_", " "), cnt.toLong(), ReportAccentKind.WARNING) }

                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Total Tickets", "${complaints.size}", "$slaClosurePct% closed", ReportAccentKind.PRIMARY),
                        ReportKpiSpec("Open / Active", "$openComplaints", "$investigatingCnt investigating", ReportAccentKind.ERROR),
                        ReportKpiSpec("Resolved", "$resolvedCnt", "SLA tracked", ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Escrow Disputes", "${disputes.size}", "$stage4Disputes awaiting Stage 4", ReportAccentKind.GOLD)
                    ),
                    financial = fin,
                    allocationTitle = "Grievance Resolution Mix",
                    allocationCenterLabel = "SLA Closed",
                    allocationCenterValue = "$slaClosurePct%",
                    allocationSlices = govSlices,
                    breakdownTitle = "Top Grievance Categories",
                    breakdownSubtitle = "IT Rules 2026 & DPDP statutory tracking",
                    breakdownBars = barsFromCounts(catCounts),
                    dailyPulse = emptyList(),
                    executiveHighlights = highlights,
                    headers = listOf("Target Subject", "Category", "Reporter", "Status", "Filed Date"),
                    rows = complaints.map { c ->
                        listOf(
                            c.targetName.ifBlank { "Platform Record" },
                            c.category.replace("_", " "),
                            c.reporterName.ifBlank { "Anonymous" },
                            ComplaintStatus.fromWire(c.status).label,
                            formatReportShortDate(c.createdAt)
                        )
                    },
                    statusColumnIndex = 3
                )
            }

            AdminReportType.AUDIT_SECURITY -> {
                val highCount = auditLogs.count { it.severity.equals("HIGH", ignoreCase = true) || it.severity.equals("CRITICAL", ignoreCase = true) }
                val warnCount = auditLogs.count { it.severity.equals("WARNING", ignoreCase = true) }
                val infoCount = (auditLogs.size - highCount - warnCount).coerceAtLeast(0)

                val secSlices = listOf(
                    ReportChartSlice("Info", infoCount.toDouble(), "$infoCount", ReportAccentKind.INFO),
                    ReportChartSlice("Warning", warnCount.toDouble(), "$warnCount", ReportAccentKind.WARNING),
                    ReportChartSlice("High Severity", highCount.toDouble(), "$highCount", ReportAccentKind.ERROR)
                ).filter { it.value > 0.0 }.ifEmpty {
                    listOf(ReportChartSlice("No Events", 1.0, "0", ReportAccentKind.PRIMARY))
                }

                val categoryCounts = auditLogs
                    .groupingBy { it.category.ifBlank { "SYSTEM" } }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(5)
                    .mapIndexed { idx, (cat, cnt) ->
                        val accent = when {
                            cat.equals("SECURITY", true) -> ReportAccentKind.ERROR
                            cat.equals("PAYMENT", true) -> ReportAccentKind.ESCROW
                            idx % 2 == 0 -> ReportAccentKind.PRIMARY
                            else -> ReportAccentKind.INFO
                        }
                        Triple(cat, cnt.toLong(), accent)
                    }

                AdminReportPayload(
                    kpis = listOf(
                        ReportKpiSpec("Total Audit Events", "${auditLogs.size}", "Immutable trail", ReportAccentKind.PRIMARY),
                        ReportKpiSpec("High & Warnings", "${highCount + warnCount}", "$highCount high alerts", if (highCount > 0) ReportAccentKind.ERROR else ReportAccentKind.WARNING),
                        ReportKpiSpec("Payment Seals", "${fin.ledgerVerifiedCount}", "${fin.ledgerTamperedCount} mismatch", if (fin.ledgerTamperedCount > 0) ReportAccentKind.ERROR else ReportAccentKind.SUCCESS),
                        ReportKpiSpec("Email Failures", "$failedEmails / ${emails.size}", "Outbox health", if (failedEmails > 0) ReportAccentKind.WARNING else ReportAccentKind.ESCROW)
                    ),
                    financial = fin,
                    allocationTitle = "Audit Severity Breakdown",
                    allocationCenterLabel = "Events",
                    allocationCenterValue = "${auditLogs.size}",
                    allocationSlices = secSlices,
                    breakdownTitle = "Top Audited Event Categories",
                    breakdownSubtitle = "Authentication, payment, dispute & admin actions",
                    breakdownBars = barsFromCounts(categoryCounts),
                    dailyPulse = emptyList(),
                    executiveHighlights = highlights,
                    headers = listOf("Action", "Actor", "Category", "Severity", "Timestamp"),
                    rows = auditLogs.map { l ->
                        val actorLabel = l.actorEmail.ifBlank { l.actorId.take(12).ifBlank { "system" } }
                        listOf(
                            l.action.ifBlank { "EVENT" },
                            "$actorLabel (${l.actorRole})",
                            l.category.ifBlank { "SYSTEM" },
                            l.severity.ifBlank { "INFO" },
                            formatReportShortDate(l.createdAt)
                        )
                    },
                    statusColumnIndex = 3
                )
            }
        }
    }

    fun buildCsvExport(
        reportType: AdminReportType,
        filterSummary: String,
        generatedBy: String,
        payload: AdminReportPayload,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for clean ₹ rendering in Excel / Google Sheets
        val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(nowMillis))

        sb.appendLine(csvRow(listOf("Hire Advocate Super Admin Report", reportType.label)))
        sb.appendLine(csvRow(listOf("Subtitle", reportType.subtitle)))
        sb.appendLine(csvRow(listOf("Applied Filters", filterSummary)))
        sb.appendLine(csvRow(listOf("Generated By", generatedBy.ifBlank { "Super Admin" }, "Generated At", generatedAt)))
        sb.appendLine()

        sb.appendLine(csvRow(listOf("EXECUTIVE KPI SUMMARY")))
        sb.appendLine(csvRow(listOf("Metric", "Value", "Context")))
        payload.kpis.forEach { kpi ->
            sb.appendLine(csvRow(listOf(kpi.label, kpi.value, kpi.subtitle.orEmpty())))
        }
        sb.appendLine()

        sb.appendLine(csvRow(listOf("DETAILED DATA REGISTER (${payload.rows.size} RECORDS)")))
        sb.appendLine(csvRow(payload.headers))
        payload.rows.forEach { row ->
            sb.appendLine(csvRow(row))
        }
        return sb.toString()
    }

    private fun csvRow(cells: List<String>): String =
        cells.joinToString(",") { cell ->
            val sanitized = cell.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
            // Guard against Excel/Sheets formula injection while preserving currency/numbers cleanly
            val safe = if (sanitized.isNotEmpty() && sanitized[0] in charArrayOf('=', '+', '@', '\t')) {
                "'$sanitized"
            } else {
                sanitized
            }
            "\"${safe.replace("\"", "\"\"")}\""
        }
}
