package com.example.core

import com.example.data.PAYOUT_CLEARING_MILLIS
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.WithdrawalStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AdminPayoutFilter(val label: String) {
    PENDING("Pending"),
    PROCESSING("Processing"),
    SETTLED("Settled"),
    REJECTED("Rejected"),
    ALL("All")
}

enum class AdminPayoutMethodFilter(val label: String) {
    ALL("All Methods"),
    BANK_ACCOUNT("Bank (IFSC)"),
    UPI("UPI")
}

enum class AdminPayoutSourceFilter(val label: String) {
    ALL("All Sources"),
    FEE_EARNINGS("Advocate Earnings"),
    DISPUTE_REFUND("Client/Agent Refunds")
}

enum class AdminPayoutSortOption(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    HIGHEST("Highest ₹"),
    LOWEST("Lowest ₹")
}

data class AdminPayoutSummary(
    val totalCount: Int = 0,
    val requestedCount: Int = 0,
    val requestedInr: Long = 0L,
    val processingCount: Int = 0,
    val processingInr: Long = 0L,
    val settledCount: Int = 0,
    val settledInr: Long = 0L,
    val rejectedCount: Int = 0,
    val rejectedInr: Long = 0L,
    val integrityAlertCount: Int = 0,
    val clearingHoldCount: Int = 0,
    val clearingHoldInr: Long = 0L
) {
    val activeQueueCount: Int get() = requestedCount + processingCount
    val activeQueueInr: Long get() = requestedInr + processingInr

    fun countFor(filter: AdminPayoutFilter): Int = when (filter) {
        AdminPayoutFilter.PENDING -> requestedCount
        AdminPayoutFilter.PROCESSING -> processingCount
        AdminPayoutFilter.SETTLED -> settledCount
        AdminPayoutFilter.REJECTED -> rejectedCount
        AdminPayoutFilter.ALL -> totalCount
    }
}

data class UtrValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val duplicateWarning: String? = null
)

/**
 * Pure Kotlin validation, filtering, summary, and export logic for the Admin Payout Settlement Desk.
 */
object AdminPayoutsHelper {

    val quickRejectionReasons: List<String> = listOf(
        "Bank IFSC or account number mismatch",
        "Account holder name differs from Advocate profile",
        "Invalid or unreachable UPI ID",
        "Duplicate withdrawal request",
        "Hold pending verification / open dispute"
    )

    private val allowedUtrRegex = Regex("^[A-Za-z0-9/_-]{4,40}$")

    fun formatInr(amount: Long): String = AdminReportsEngine.formatInr(amount)

    fun isTerminal(status: WithdrawalStatus): Boolean =
        status == WithdrawalStatus.SETTLED ||
            status == WithdrawalStatus.REJECTED ||
            status == WithdrawalStatus.CANCELLED

    fun isValidTransition(current: WithdrawalStatus, next: WithdrawalStatus): Boolean {
        if (isTerminal(current)) return false
        return when (current) {
            WithdrawalStatus.REQUESTED -> next in setOf(
                WithdrawalStatus.PROCESSING,
                WithdrawalStatus.SETTLED,
                WithdrawalStatus.REJECTED
            )
            WithdrawalStatus.PROCESSING -> next in setOf(
                WithdrawalStatus.SETTLED,
                WithdrawalStatus.REJECTED
            )
            WithdrawalStatus.SETTLED, WithdrawalStatus.REJECTED, WithdrawalStatus.CANCELLED -> false
        }
    }

    fun clearingPayments(
        payments: List<PaymentRecord>,
        nowMillis: Long
    ): List<PaymentRecord> {
        return payments.filter { pay ->
            val st = PaymentStatus.fromWire(pay.status)
            val isReleased = st == PaymentStatus.RELEASED ||
                st == PaymentStatus.PAID ||
                st == PaymentStatus.PARTIALLY_REFUNDED
            if (!isReleased || pay.netReleasedInr <= 0L) return@filter false
            if (pay.clearingReleasedEarly == true) return@filter false
            val relMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMillis
            nowMillis < (relMs + PAYOUT_CLEARING_MILLIS)
        }.sortedBy { pay ->
            val relMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMillis
            relMs + PAYOUT_CLEARING_MILLIS
        }
    }

    fun computeSummary(
        withdrawals: List<PayoutWithdrawal>,
        clearingPayments: List<PaymentRecord>
    ): AdminPayoutSummary {
        var reqCount = 0
        var reqInr = 0L
        var procCount = 0
        var procInr = 0L
        var setCount = 0
        var setInr = 0L
        var rejCount = 0
        var rejInr = 0L
        var alerts = 0

        withdrawals.forEach { w ->
            val st = WithdrawalStatus.fromWire(w.status)
            when (st) {
                WithdrawalStatus.REQUESTED -> {
                    reqCount++
                    reqInr += w.amountInr
                }
                WithdrawalStatus.PROCESSING -> {
                    procCount++
                    procInr += w.amountInr
                }
                WithdrawalStatus.SETTLED -> {
                    setCount++
                    setInr += w.amountInr
                }
                WithdrawalStatus.REJECTED, WithdrawalStatus.CANCELLED -> {
                    rejCount++
                    rejInr += w.amountInr
                }
            }
            if (!w.verifyLedgerIntegrity()) alerts++
        }

        return AdminPayoutSummary(
            totalCount = withdrawals.size,
            requestedCount = reqCount,
            requestedInr = reqInr,
            processingCount = procCount,
            processingInr = procInr,
            settledCount = setCount,
            settledInr = setInr,
            rejectedCount = rejCount,
            rejectedInr = rejInr,
            integrityAlertCount = alerts,
            clearingHoldCount = clearingPayments.size,
            clearingHoldInr = clearingPayments.sumOf { it.netReleasedInr }
        )
    }

    fun filterAndSort(
        withdrawals: List<PayoutWithdrawal>,
        statusFilter: AdminPayoutFilter,
        methodFilter: AdminPayoutMethodFilter,
        searchQuery: String,
        sortOption: AdminPayoutSortOption,
        sourceFilter: AdminPayoutSourceFilter = AdminPayoutSourceFilter.ALL
    ): List<PayoutWithdrawal> {
        val q = searchQuery.trim().lowercase(Locale.ENGLISH)
        val filtered = withdrawals.filter { w ->
            val st = WithdrawalStatus.fromWire(w.status)
            val okStatus = when (statusFilter) {
                AdminPayoutFilter.PENDING -> st == WithdrawalStatus.REQUESTED
                AdminPayoutFilter.PROCESSING -> st == WithdrawalStatus.PROCESSING
                AdminPayoutFilter.SETTLED -> st == WithdrawalStatus.SETTLED
                AdminPayoutFilter.REJECTED -> st == WithdrawalStatus.REJECTED || st == WithdrawalStatus.CANCELLED
                AdminPayoutFilter.ALL -> true
            }
            val okMethod = when (methodFilter) {
                AdminPayoutMethodFilter.ALL -> true
                AdminPayoutMethodFilter.BANK_ACCOUNT -> w.methodType == "BANK_ACCOUNT"
                AdminPayoutMethodFilter.UPI -> w.methodType == "UPI"
            }
            val okSource = when (sourceFilter) {
                AdminPayoutSourceFilter.ALL -> true
                AdminPayoutSourceFilter.FEE_EARNINGS -> w.resolvedWithdrawalSource == "FEE_EARNINGS"
                AdminPayoutSourceFilter.DISPUTE_REFUND -> w.resolvedWithdrawalSource == "DISPUTE_REFUND"
            }
            val okQuery = q.isEmpty() ||
                w.advocateName.lowercase(Locale.ENGLISH).contains(q) ||
                w.resolvedOwnerRole.lowercase(Locale.ENGLISH).contains(q) ||
                w.resolvedWithdrawalSource.lowercase(Locale.ENGLISH).contains(q) ||
                w.accountHolderName.lowercase(Locale.ENGLISH).contains(q) ||
                w.destinationLabel.lowercase(Locale.ENGLISH).contains(q) ||
                (w.ifscCode?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (w.upiId?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                (w.utrNumber?.lowercase(Locale.ENGLISH)?.contains(q) == true) ||
                w.amountInr.toString().contains(q) ||
                w.id.lowercase(Locale.ENGLISH).contains(q)
            okStatus && okMethod && okSource && okQuery
        }

        return when (sortOption) {
            AdminPayoutSortOption.NEWEST -> filtered.sortedByDescending { it.requestedAt?.toDate()?.time ?: 0L }
            AdminPayoutSortOption.OLDEST -> filtered.sortedBy { it.requestedAt?.toDate()?.time ?: Long.MAX_VALUE }
            AdminPayoutSortOption.HIGHEST -> filtered.sortedByDescending { it.amountInr }
            AdminPayoutSortOption.LOWEST -> filtered.sortedBy { it.amountInr }
        }
    }

    fun normalizeUtrInput(raw: String): String =
        raw.replace("\n", "").replace("\r", "").replace(" ", "").take(40)

    fun validateUtr(
        rawUtr: String,
        allWithdrawals: List<PayoutWithdrawal>,
        targetWithdrawalId: String
    ): UtrValidationResult {
        val clean = rawUtr.trim()
        if (clean.isEmpty()) {
            return UtrValidationResult(false, errorMessage = "Enter Bank / UPI UTR Reference Number.")
        }
        if (clean.length < 4) {
            return UtrValidationResult(false, errorMessage = "UTR must be at least 4 characters.")
        }
        if (!allowedUtrRegex.matches(clean)) {
            return UtrValidationResult(
                false,
                errorMessage = "Use only letters, numbers, '-', '_', or '/' (no spaces)."
            )
        }
        val duplicate = allWithdrawals.firstOrNull { other ->
            other.id != targetWithdrawalId &&
                WithdrawalStatus.fromWire(other.status) == WithdrawalStatus.SETTLED &&
                other.utrNumber?.trim()?.equals(clean, ignoreCase = true) == true
        }
        val warning = duplicate?.let {
            "Warning: UTR '$clean' is already recorded on ${it.advocateName}'s ${formatInr(it.amountInr)} payout."
        }
        return UtrValidationResult(true, errorMessage = null, duplicateWarning = warning)
    }

    fun validateRejectionReason(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> "Please enter a rejection reason."
            clean.length < 5 -> "Reason must be at least 5 characters."
            else -> null
        }
    }

    fun generateSandboxUtr(): String =
        "SBX-UTR-${(10000000..99999999).random()}"

    fun buildCsvExport(
        withdrawals: List<PayoutWithdrawal>,
        filterLabel: String,
        generatedBy: String
    ): String {
        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        val sb = StringBuilder()
        val line = { cells: List<String> -> cells.joinToString(",") { AdminQueryBuilder.escapeCsvCell(it) } }

        sb.appendLine(line(listOf("Hire Advocate — Payout & Refund Register", filterLabel)))
        sb.appendLine(line(listOf("Generated On", dateFmt.format(Date()))))
        sb.appendLine(line(listOf("Authorized By", generatedBy.ifBlank { "Super Admin" })))
        sb.appendLine(line(listOf("Total Rows", withdrawals.size.toString(), "Total Amount", formatInr(withdrawals.sumOf { it.amountInr }))))
        sb.appendLine()
        sb.appendLine(
            line(
                listOf(
                    "Withdrawal ID", "Owner Name", "Owner Role", "Wallet Source", "Amount (INR)", "Fee (INR)",
                    "Method", "Destination", "Account Holder", "IFSC / UPI",
                    "Status", "UTR Reference", "SHA-256 Seal", "Requested At", "Settled At", "Note / Reason"
                )
            )
        )
        withdrawals.forEach { w ->
            val st = WithdrawalStatus.fromWire(w.status)
            val ifscOrUpi = w.ifscCode?.takeIf { it.isNotBlank() } ?: w.upiId.orEmpty()
            val reqDate = w.requestedAt?.toDate()?.let { dateFmt.format(it) } ?: "—"
            val setDate = w.settledAt?.toDate()?.let { dateFmt.format(it) } ?: "—"
            val note = w.rejectionReason?.takeIf { it.isNotBlank() } ?: w.adminNote.orEmpty()
            sb.appendLine(
                line(
                    listOf(
                        w.id,
                        w.advocateName,
                        w.resolvedOwnerRole,
                        if (w.isRefundWithdrawal) "Dispute Refund" else "Fee Earnings",
                        w.amountInr.toString(),
                        w.platformFeeInr.toString(),
                        w.methodType,
                        w.destinationLabel,
                        w.accountHolderName,
                        ifscOrUpi,
                        st.label,
                        w.utrNumber.orEmpty(),
                        if (w.verifyLedgerIntegrity()) "VERIFIED" else "ALERT",
                        reqDate,
                        setDate,
                        note
                    )
                )
            )
        }
        return sb.toString()
    }

    fun buildShareSummary(summary: AdminPayoutSummary, filterLabel: String): String {
        val nowLabel = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        return buildString {
            appendLine("*Payout & Refund Settlement Summary*")
            appendLine("View: $filterLabel | Generated: $nowLabel")
            appendLine()
            appendLine("• Requested: ${summary.requestedCount} (${formatInr(summary.requestedInr)})")
            appendLine("• Processing: ${summary.processingCount} (${formatInr(summary.processingInr)})")
            appendLine("• Settled: ${summary.settledCount} (${formatInr(summary.settledInr)})")
            appendLine("• Rejected/Cancelled: ${summary.rejectedCount} (${formatInr(summary.rejectedInr)})")
            if (summary.clearingHoldCount > 0) {
                appendLine("• 72h Clearing Hold: ${summary.clearingHoldCount} (${formatInr(summary.clearingHoldInr)})")
            }
            if (summary.integrityAlertCount > 0) {
                appendLine("• SHA-256 Alerts: ${summary.integrityAlertCount}")
            }
            appendLine()
            appendLine("Platform Fee: ₹0 (BCI Rule 36 Compliant)")
        }
    }
}
