package com.example.ui.screens

import com.example.core.AdminFinancialMetrics
import com.example.core.AdminReportsEngine
import com.example.core.PaymentSecurityAuditor
import com.example.data.DisputeStage
import com.example.data.EscrowDispute
import com.example.data.PAYOUT_CLEARING_MILLIS
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.WithdrawalStatus

enum class AdminPaymentFilter(val label: String) {
    ALL("All"),
    ISSUES("Issues"),
    ESCROW("In Escrow"),
    RELEASED("Released"),
    RESOLVED("Refund / Resolved"),
    PENDING("Unfunded"),
    FLAGGED("Flagged / Unsealed")
}

enum class AdminPaymentSort(val label: String) {
    ISSUES_FIRST("Issues First"),
    NEWEST("Newest"),
    HIGHEST_AMOUNT("Highest ₹")
}

enum class SealVerificationState(val label: String) {
    VERIFIED("SHA-256 Verified"),
    UNSEALED("Pre-V2 / Unsealed"),
    TAMPERED("Seal Mismatch")
}

data class PaymentForensicInspection(
    val payment: PaymentRecord,
    val status: PaymentStatus,
    val gstAndMathValid: Boolean,
    val sealState: SealVerificationState,
    val gatewaySignatureValid: Boolean?, // null if no gateway signature recorded
    val anomalyReason: String?,
    val inClearingWindow: Boolean,
    val clearingRemainingMillis: Long
) {
    val isFlagged: Boolean
        get() = anomalyReason != null
    val needsAttention: Boolean
        get() = isFlagged || status == PaymentStatus.DISPUTED || status == PaymentStatus.REFUND_REQUESTED
}

data class AdminPaymentsDashboardSummary(
    val financials: AdminFinancialMetrics,
    val totalCount: Int,
    val issuesCount: Int,
    val escrowCount: Int,
    val releasedCount: Int,
    val resolvedOrRefundedCount: Int,
    val pendingCount: Int,
    val flaggedOrUnsealedCount: Int,
    val inClearingCount: Int,
    val activeDisputesCount: Int,
    val verifiedSealCount: Int,
    val anomalyCount: Int,
    val withdrawalUnsealedOrFlaggedCount: Int
)

data class ArbitrationValidationResult(
    val valid: Boolean,
    val finalRefundInr: Long,
    val advocateShareInr: Long,
    val errorMessage: String?
)

object AdminPaymentsLogic {

    fun inspectPayment(
        pay: PaymentRecord,
        nowMillis: Long = System.currentTimeMillis()
    ): PaymentForensicInspection {
        val status = PaymentStatus.fromWire(pay.status)
        val mathValid = PaymentSecurityAuditor.hasValidGstAndAmountMath(pay)
        val gwSigValid = PaymentSecurityAuditor.hasValidGatewaySignature(pay)
        val sealState = when {
            pay.ledgerHash.isNullOrBlank() || pay.lastActorUid.isNullOrBlank() -> SealVerificationState.UNSEALED
            pay.verifyLedgerIntegrity() -> SealVerificationState.VERIFIED
            else -> SealVerificationState.TAMPERED
        }
        val anomaly = when {
            !mathValid -> "GST / Total / Refund math anomaly"
            gwSigValid == false -> "Gateway signature verification failed"
            sealState == SealVerificationState.TAMPERED -> "SHA-256 ledger hash mismatch"
            else -> null
        }

        val isClearingEligible = status in listOf(
            PaymentStatus.RELEASED,
            PaymentStatus.PAID,
            PaymentStatus.PARTIALLY_REFUNDED
        ) && pay.netReleasedInr > 0L && pay.clearingReleasedEarly != true

        val remainingMs = if (isClearingEligible) {
            val relMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMillis
            ((relMs + PAYOUT_CLEARING_MILLIS) - nowMillis).coerceAtLeast(0L)
        } else {
            0L
        }

        return PaymentForensicInspection(
            payment = pay,
            status = status,
            gstAndMathValid = mathValid,
            sealState = sealState,
            gatewaySignatureValid = gwSigValid,
            anomalyReason = anomaly,
            inClearingWindow = isClearingEligible && remainingMs > 0L,
            clearingRemainingMillis = remainingMs
        )
    }

    fun summarize(
        payments: List<PaymentRecord>,
        withdrawals: List<PayoutWithdrawal>,
        disputes: List<EscrowDispute>,
        nowMillis: Long = System.currentTimeMillis()
    ): AdminPaymentsDashboardSummary {
        val financials = AdminReportsEngine.computeFinancialMetrics(payments, withdrawals)
        val inspections = payments.map { inspectPayment(it, nowMillis) }

        val issuesCount = inspections.count {
            it.status == PaymentStatus.DISPUTED || it.status == PaymentStatus.REFUND_REQUESTED
        }
        val escrowCount = inspections.count { it.status == PaymentStatus.ESCROW_FUNDED }
        val releasedCount = inspections.count {
            it.status == PaymentStatus.RELEASED || it.status == PaymentStatus.PAID
        }
        val resolvedOrRefundedCount = inspections.count {
            it.status == PaymentStatus.RESOLVED ||
                it.status == PaymentStatus.REFUNDED ||
                it.status == PaymentStatus.PARTIALLY_REFUNDED
        }
        val pendingCount = inspections.count { it.status == PaymentStatus.PENDING }
        val flaggedOrUnsealedCount = inspections.count {
            it.isFlagged || it.sealState != SealVerificationState.VERIFIED
        }
        val inClearingCount = inspections.count { it.inClearingWindow }
        val verifiedSealCount = inspections.count { it.sealState == SealVerificationState.VERIFIED }
        val anomalyCount = inspections.count { it.isFlagged }
        val activeDisputesCount = disputes.count { !DisputeStage.fromWire(it.stage).isClosed }

        val withdrawalIssues = withdrawals.count { w ->
            w.amountInr <= 0L ||
                w.platformFeeInr != 0L ||
                w.netPayoutInr != w.amountInr ||
                w.ledgerHash.isNullOrBlank() ||
                w.lastActorUid.isNullOrBlank() ||
                !w.verifyLedgerIntegrity()
        }

        return AdminPaymentsDashboardSummary(
            financials = financials,
            totalCount = payments.size,
            issuesCount = issuesCount,
            escrowCount = escrowCount,
            releasedCount = releasedCount,
            resolvedOrRefundedCount = resolvedOrRefundedCount,
            pendingCount = pendingCount,
            flaggedOrUnsealedCount = flaggedOrUnsealedCount,
            inClearingCount = inClearingCount,
            activeDisputesCount = activeDisputesCount,
            verifiedSealCount = verifiedSealCount,
            anomalyCount = anomalyCount,
            withdrawalUnsealedOrFlaggedCount = withdrawalIssues
        )
    }

    fun countForFilter(summary: AdminPaymentsDashboardSummary, filter: AdminPaymentFilter): Int =
        when (filter) {
            AdminPaymentFilter.ALL -> summary.totalCount
            AdminPaymentFilter.ISSUES -> summary.issuesCount
            AdminPaymentFilter.ESCROW -> summary.escrowCount
            AdminPaymentFilter.RELEASED -> summary.releasedCount
            AdminPaymentFilter.RESOLVED -> summary.resolvedOrRefundedCount
            AdminPaymentFilter.PENDING -> summary.pendingCount
            AdminPaymentFilter.FLAGGED -> summary.flaggedOrUnsealedCount
        }

    fun filterAndSort(
        inspections: List<PaymentForensicInspection>,
        disputesByPaymentId: Map<String, List<EscrowDispute>>,
        filter: AdminPaymentFilter,
        sort: AdminPaymentSort,
        query: String
    ): List<PaymentForensicInspection> {
        val q = query.trim().lowercase()
        val filtered = inspections.filter { item ->
            val p = item.payment
            val statusMatch = when (filter) {
                AdminPaymentFilter.ALL -> true
                AdminPaymentFilter.ISSUES -> item.status == PaymentStatus.DISPUTED || item.status == PaymentStatus.REFUND_REQUESTED
                AdminPaymentFilter.ESCROW -> item.status == PaymentStatus.ESCROW_FUNDED
                AdminPaymentFilter.RELEASED -> item.status == PaymentStatus.RELEASED || item.status == PaymentStatus.PAID
                AdminPaymentFilter.RESOLVED -> item.status in listOf(
                    PaymentStatus.RESOLVED,
                    PaymentStatus.REFUNDED,
                    PaymentStatus.PARTIALLY_REFUNDED
                )
                AdminPaymentFilter.PENDING -> item.status == PaymentStatus.PENDING
                AdminPaymentFilter.FLAGGED -> item.isFlagged || item.sealState != SealVerificationState.VERIFIED
            }
            if (!statusMatch) return@filter false
            if (q.isEmpty()) return@filter true

            val linkedCases = disputesByPaymentId[p.id].orEmpty()
            p.invoiceNumber.lowercase().contains(q) ||
                p.id.lowercase().contains(q) ||
                p.clientName.lowercase().contains(q) ||
                p.advocateName.lowercase().contains(q) ||
                p.description.lowercase().contains(q) ||
                (p.gatewayOrderId?.lowercase()?.contains(q) == true) ||
                (p.gatewayTransactionId?.lowercase()?.contains(q) == true) ||
                (p.paymentReference?.lowercase()?.contains(q) == true) ||
                (p.creditNoteNumber?.lowercase()?.contains(q) == true) ||
                linkedCases.any { it.caseNumber.lowercase().contains(q) }
        }

        return when (sort) {
            AdminPaymentSort.ISSUES_FIRST -> filtered.sortedWith(
                compareByDescending<PaymentForensicInspection> { item ->
                    when {
                        item.isFlagged -> 4
                        item.status == PaymentStatus.DISPUTED || item.status == PaymentStatus.REFUND_REQUESTED -> 3
                        item.status == PaymentStatus.ESCROW_FUNDED -> 2
                        item.sealState != SealVerificationState.VERIFIED -> 1
                        else -> 0
                    }
                }.thenByDescending { it.payment.updatedAt?.seconds ?: it.payment.createdAt?.seconds ?: 0L }
            )
            AdminPaymentSort.NEWEST -> filtered.sortedByDescending {
                it.payment.updatedAt?.seconds ?: it.payment.createdAt?.seconds ?: 0L
            }
            AdminPaymentSort.HIGHEST_AMOUNT -> filtered.sortedByDescending { it.payment.effectiveTotalInr }
        }
    }

    fun availableArbitrationStatuses(current: PaymentStatus): List<PaymentStatus> =
        if (current == PaymentStatus.PENDING) {
            listOf(PaymentStatus.PAID, PaymentStatus.RESOLVED)
        } else {
            listOf(
                PaymentStatus.RELEASED,
                PaymentStatus.REFUNDED,
                PaymentStatus.PARTIALLY_REFUNDED,
                PaymentStatus.RESOLVED
            )
        }

    fun defaultArbitrationStatus(current: PaymentStatus): PaymentStatus =
        if (current == PaymentStatus.PENDING) PaymentStatus.RESOLVED else PaymentStatus.RELEASED

    fun validateArbitrationInput(
        payment: PaymentRecord,
        nextStatus: PaymentStatus,
        partialRefundText: String,
        resolutionNote: String
    ): ArbitrationValidationResult {
        val current = PaymentStatus.fromWire(payment.status)
        val total = payment.effectiveTotalInr.coerceAtLeast(0L)
        val cleanNote = resolutionNote.trim()

        if ((nextStatus == PaymentStatus.REFUNDED || nextStatus == PaymentStatus.PARTIALLY_REFUNDED) &&
            current == PaymentStatus.PENDING
        ) {
            return ArbitrationValidationResult(
                valid = false,
                finalRefundInr = 0L,
                advocateShareInr = 0L,
                errorMessage = "Unfunded invoices cannot be refunded. Mark as Paid or Resolved instead."
            )
        }

        val refundShare: Long = when (nextStatus) {
            PaymentStatus.REFUNDED -> total
            PaymentStatus.PARTIALLY_REFUNDED -> {
                if (total <= 1L) {
                    return ArbitrationValidationResult(
                        valid = false,
                        finalRefundInr = 0L,
                        advocateShareInr = total,
                        errorMessage = "Invoice total (₹$total) is too small for a split refund. Select Full Refund or Release."
                    )
                }
                val parsed = partialRefundText.trim().toLongOrNull()
                if (parsed == null || parsed !in 1L until total) {
                    return ArbitrationValidationResult(
                        valid = false,
                        finalRefundInr = 0L,
                        advocateShareInr = total,
                        errorMessage = "Enter a client refund share between ₹1 and ₹${total - 1}."
                    )
                }
                parsed
            }
            else -> payment.effectiveRefundedInr.coerceIn(0L, total)
        }

        if (cleanNote.length < 5) {
            return ArbitrationValidationResult(
                valid = false,
                finalRefundInr = refundShare,
                advocateShareInr = (total - refundShare).coerceAtLeast(0L),
                errorMessage = "Enter a binding arbitration order note (at least 5 characters)."
            )
        }

        return ArbitrationValidationResult(
            valid = true,
            finalRefundInr = refundShare,
            advocateShareInr = (total - refundShare).coerceAtLeast(0L),
            errorMessage = null
        )
    }

    fun formatClearingRemaining(millis: Long): String {
        val totalHours = (millis / 3_600_000L).coerceAtLeast(0L)
        val days = totalHours / 24L
        val hours = totalHours % 24L
        return when {
            days > 0 -> "${days}d ${hours}h left"
            hours > 0 -> "${hours}h left"
            else -> "<1h left"
        }
    }

    fun statusSummaryNote(status: PaymentStatus): String = when (status) {
        PaymentStatus.RELEASED -> "Releases net undisputed balance to the Advocate Wallet and marks linked milestone approved."
        PaymentStatus.REFUNDED -> "Issues 100% refund & GST Credit Note to Client and marks linked milestone refunded."
        PaymentStatus.PARTIALLY_REFUNDED -> "Refunds chosen amount to Client (with GST Credit Note) and releases remainder to Advocate."
        PaymentStatus.PAID -> "Confirms direct payment receipt outside Escrow Vault (₹0 online gateway capture)."
        PaymentStatus.RESOLVED -> "Closes and archives dispute/invoice with the recorded administrative resolution."
        else -> ""
    }
}
