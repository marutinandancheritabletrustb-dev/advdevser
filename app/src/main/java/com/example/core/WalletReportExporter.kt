package com.example.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.AdminIncomeSummary
import com.example.data.AdminMonthlyIncomeBucket
import com.example.data.AdminWalletDirection
import com.example.data.AdminWalletEntry
import com.example.data.AdminWalletEntryType
import com.example.data.AdminWalletReportType
import com.example.data.AdminWalletStatus
import com.example.data.BidStatus
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutMethod
import com.example.data.PayoutWithdrawal
import com.example.data.PlatformComplianceConfig
import com.example.data.RoleWalletReportType
import com.example.data.UserRole
import com.example.data.WithdrawalStatus
import com.google.firebase.Timestamp
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

data class ExcelSheet(
    val name: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val totalRow: List<String>? = null
)

data class WalletReportData(
    val fileBaseName: String,
    val title: String,
    val subtitle: String,
    val filterSummary: String,
    val ownerLabel: String,
    val kpis: List<ReportKpiItem>,
    val highlights: List<Pair<String, String>> = emptyList(),
    val sheets: List<ExcelSheet>
) {
    val primaryHeaders: List<String> get() = sheets.firstOrNull()?.headers.orEmpty()
    val primaryRows: List<List<String>>
        get() {
            val first = sheets.firstOrNull() ?: return emptyList()
            return if (first.totalRow != null) first.rows + listOf(first.totalRow) else first.rows
        }
}

internal val UserRole.displayLabel: String
    get() = when (this) {
        UserRole.CLIENT -> "Client"
        UserRole.ADVOCATE -> "Advocate"
        UserRole.AGENT -> "Agent"
    }

object WalletReportExporter {

    private val PURE_NUMBER_REGEX = Regex("^-?\\d+(\\.\\d+)?$")
    private val inrFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }

    fun formatInr(amount: Long): String = inrFormat.format(amount)

    fun formatDate(ts: Timestamp?): String {
        val d = ts?.toDate() ?: return "—"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN")).format(d)
    }

    fun formatShortDate(ts: Timestamp?): String {
        val d = ts?.toDate() ?: return "—"
        return SimpleDateFormat("dd MMM yyyy", Locale("en", "IN")).format(d)
    }

    private fun monthKey(ts: Timestamp?): String {
        val d = ts?.toDate() ?: Date()
        return SimpleDateFormat("yyyy-MM", Locale.US).format(d)
    }

    private fun monthLabelFromKey(key: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(key) ?: return key
            SimpleDateFormat("MMM yyyy", Locale("en", "IN")).format(parsed)
        } catch (_: Exception) {
            key
        }
    }

    fun isInRange(ts: Timestamp?, range: ReportRangeOption): Boolean {
        val days = range.days ?: return true
        val millis = ts?.toDate()?.time ?: return false
        val cal = Calendar.getInstance()
        if (days == 1) {
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return millis >= cal.timeInMillis
        }
        val cutoff = System.currentTimeMillis() - (days.toLong() * 86_400_000L)
        return millis >= cutoff
    }

    fun computeAdminIncomeSummary(
        requirements: List<CaseRequirement>,
        bids: List<CaseBid>,
        payments: List<PaymentRecord>,
        withdrawals: List<PayoutWithdrawal>,
        walletEntries: List<AdminWalletEntry>,
        complianceConfig: PlatformComplianceConfig,
        range: ReportRangeOption = ReportRangeOption.ALL
    ): AdminIncomeSummary {
        val filteredReqs = requirements.filter { isInRange(it.createdAt, range) }
        val filteredBids = bids.filter { isInRange(it.createdAt, range) }
        val filteredPayments = payments.filter { isInRange(it.createdAt, range) }
        val filteredWithdrawals = withdrawals.filter { isInRange(it.requestedAt, range) }
        val filteredEntries = walletEntries.filter { isInRange(it.createdAt, range) }

        val postingFeesInr = filteredReqs.sumOf { it.platformPostingFeeInr.coerceAtLeast(0L) }
        val postingFeesCount = filteredReqs.count { it.platformPostingFeeInr > 0L }

        val bidFeesInr = filteredBids.sumOf { it.platformBidFeeInr.coerceAtLeast(0L) }
        val bidFeesCount = filteredBids.count { it.platformBidFeeInr > 0L }

        val sealedUnitFee = complianceConfig.caseMarketSealedBidFeeInr.coerceAtLeast(0L)
        val sealedBids = filteredBids.filter { it.isSealed && it.status != BidStatus.WITHDRAWN.wireValue }
        val sealedBidFeesCount = sealedBids.size
        val sealedBidFeesInr = if (sealedUnitFee > 0L) sealedBids.size.toLong() * sealedUnitFee else 0L
        val sealedBidIsEstimated = sealedBidFeesInr > 0L

        val awardedBids = filteredBids.filter { it.status == BidStatus.AWARDED.wireValue }
        val awardCommissionInr = awardedBids.sumOf { bid ->
            val pct = bid.platformFeePercentSnapshot.coerceIn(0.0, 25.0)
            if (pct > 0.0) ((bid.proposedFeeInr.coerceAtLeast(0L) * pct) / 100.0).roundToLong() else 0L
        }
        val awardedCasesCount = awardedBids.size

        val totalPlatformIncomeInr = postingFeesInr + bidFeesInr + sealedBidFeesInr + awardCommissionInr

        // Wallet treasury ledger calculations use ALL wallet entries for true available balance,
        // while reporting range-filtered cashflow metrics accurately.
        val allDeposited = walletEntries
            .filter {
                it.resolvedType == AdminWalletEntryType.DEPOSIT &&
                    it.resolvedDirection == AdminWalletDirection.CREDIT &&
                    it.resolvedStatus == AdminWalletStatus.COMPLETED
            }
            .sumOf { it.amountInr.coerceAtLeast(0L) }

        val allFeeSettled = walletEntries
            .filter {
                it.resolvedType == AdminWalletEntryType.FEE_SETTLEMENT &&
                    it.resolvedDirection == AdminWalletDirection.CREDIT &&
                    it.resolvedStatus == AdminWalletStatus.COMPLETED
            }
            .sumOf { it.amountInr.coerceAtLeast(0L) }

        val allWithdrawnCompleted = walletEntries
            .filter {
                it.resolvedType == AdminWalletEntryType.WITHDRAWAL &&
                    it.resolvedDirection == AdminWalletDirection.DEBIT &&
                    it.resolvedStatus == AdminWalletStatus.COMPLETED
            }
            .sumOf { it.amountInr.coerceAtLeast(0L) }

        val allPendingWithdrawals = walletEntries
            .filter {
                it.resolvedType == AdminWalletEntryType.WITHDRAWAL &&
                    it.resolvedDirection == AdminWalletDirection.DEBIT &&
                    it.resolvedStatus == AdminWalletStatus.PENDING
            }
            .sumOf { it.amountInr.coerceAtLeast(0L) }

        val allAdjustmentsNet = walletEntries
            .filter {
                it.resolvedType == AdminWalletEntryType.ADJUSTMENT &&
                    it.resolvedStatus == AdminWalletStatus.COMPLETED
            }
            .sumOf {
                if (it.resolvedDirection == AdminWalletDirection.CREDIT) it.amountInr.coerceAtLeast(0L)
                else -it.amountInr.coerceAtLeast(0L)
            }

        val availableBalanceInr = (allDeposited + allFeeSettled + allAdjustmentsNet - allWithdrawnCompleted - allPendingWithdrawals)
            .coerceAtLeast(0L)

        // All-time total income for unsettled fee calculation
        val allTimePosting = requirements.sumOf { it.platformPostingFeeInr.coerceAtLeast(0L) }
        val allTimeBid = bids.sumOf { it.platformBidFeeInr.coerceAtLeast(0L) }
        val allTimeSealed = if (sealedUnitFee > 0L) {
            bids.count { it.isSealed && it.status != BidStatus.WITHDRAWN.wireValue }.toLong() * sealedUnitFee
        } else 0L
        val allTimeAward = bids
            .filter { it.status == BidStatus.AWARDED.wireValue }
            .sumOf { bid ->
                val pct = bid.platformFeePercentSnapshot.coerceIn(0.0, 25.0)
                if (pct > 0.0) ((bid.proposedFeeInr.coerceAtLeast(0L) * pct) / 100.0).roundToLong() else 0L
            }
        val allTimePlatformIncome = allTimePosting + allTimeBid + allTimeSealed + allTimeAward
        val unsettledPlatformFeesInr = (allTimePlatformIncome - allFeeSettled).coerceAtLeast(0L)

        // Escrow & GST pass-through separation (NOT Admin income)
        val fundedStatuses = setOf(
            PaymentStatus.ESCROW_FUNDED.wireValue,
            PaymentStatus.DISPUTED.wireValue,
            PaymentStatus.RELEASED.wireValue,
            PaymentStatus.PARTIALLY_REFUNDED.wireValue,
            PaymentStatus.REFUNDED.wireValue
        )
        val fundedPayments = filteredPayments.filter { it.status in fundedStatuses }
        val escrowVolumeInr = fundedPayments.sumOf { it.effectiveTotalInr }
        val escrowHeldInr = filteredPayments
            .filter { it.status == PaymentStatus.ESCROW_FUNDED.wireValue || it.status == PaymentStatus.DISPUTED.wireValue }
            .sumOf { (it.effectiveTotalInr - it.effectiveRefundedInr).coerceAtLeast(0L) }
        val escrowReleasedInr = filteredPayments
            .filter { it.status == PaymentStatus.RELEASED.wireValue || it.status == PaymentStatus.PARTIALLY_REFUNDED.wireValue }
            .sumOf { it.netReleasedInr }
        val escrowRefundedInr = filteredPayments.sumOf { it.effectiveRefundedInr }

        val grossGstCollectedInr = fundedPayments.sumOf { it.effectiveGstInr }
        val refundedGstCreditInr = fundedPayments.sumOf { p ->
            if (p.effectiveTotalInr > 0L && p.effectiveRefundedInr > 0L && p.effectiveGstInr > 0L) {
                ((p.effectiveGstInr.toDouble() * p.effectiveRefundedInr.toDouble()) / p.effectiveTotalInr.toDouble()).roundToLong()
            } else 0L
        }
        val netGstLiabilityInr = (grossGstCollectedInr - refundedGstCreditInr).coerceAtLeast(0L)

        val advocatePayoutsSettledInr = filteredWithdrawals
            .filter { it.status == WithdrawalStatus.SETTLED.wireValue }
            .sumOf { it.netPayoutInr.coerceAtLeast(0L) }
        val advocatePayoutsPendingInr = filteredWithdrawals
            .filter { it.status == WithdrawalStatus.REQUESTED.wireValue || it.status == WithdrawalStatus.PROCESSING.wireValue }
            .sumOf { it.netPayoutInr.coerceAtLeast(0L) }

        val verifiedWalletEntries = filteredEntries.count { it.verifyIntegrity() }
        val tamperedWalletEntries = filteredEntries.count { !it.verifyIntegrity() }

        // Build Monthly P&L buckets
        val bucketKeys = mutableSetOf<String>()
        filteredReqs.forEach { if (it.createdAt != null) bucketKeys += monthKey(it.createdAt) }
        filteredBids.forEach { if (it.createdAt != null) bucketKeys += monthKey(it.createdAt) }
        fundedPayments.forEach { if (it.createdAt != null) bucketKeys += monthKey(it.createdAt) }
        filteredEntries.forEach { if (it.createdAt != null) bucketKeys += monthKey(it.createdAt) }

        val monthlyBuckets = bucketKeys.sortedDescending().map { key ->
            val mPost = filteredReqs.filter { it.createdAt != null && monthKey(it.createdAt) == key }
                .sumOf { it.platformPostingFeeInr.coerceAtLeast(0L) }
            val mBids = filteredBids.filter { it.createdAt != null && monthKey(it.createdAt) == key }
            val mBidFee = mBids.sumOf { it.platformBidFeeInr.coerceAtLeast(0L) }
            val mSealed = if (sealedUnitFee > 0L) {
                mBids.count { it.isSealed && it.status != BidStatus.WITHDRAWN.wireValue }.toLong() * sealedUnitFee
            } else 0L
            val mAward = mBids.filter { it.status == BidStatus.AWARDED.wireValue }.sumOf { bid ->
                val pct = bid.platformFeePercentSnapshot.coerceIn(0.0, 25.0)
                if (pct > 0.0) ((bid.proposedFeeInr.coerceAtLeast(0L) * pct) / 100.0).roundToLong() else 0L
            }
            val mEntries = filteredEntries.filter { it.createdAt != null && monthKey(it.createdAt) == key }
            val mDep = mEntries.filter {
                it.resolvedType == AdminWalletEntryType.DEPOSIT && it.resolvedStatus == AdminWalletStatus.COMPLETED
            }.sumOf { it.amountInr.coerceAtLeast(0L) }
            val mWd = mEntries.filter {
                it.resolvedType == AdminWalletEntryType.WITHDRAWAL && it.resolvedStatus == AdminWalletStatus.COMPLETED
            }.sumOf { it.amountInr.coerceAtLeast(0L) }
            val mPay = fundedPayments.filter { it.createdAt != null && monthKey(it.createdAt) == key }
            val mEscrow = mPay.sumOf { it.effectiveTotalInr }
            val mGst = mPay.sumOf { it.effectiveGstInr }
            AdminMonthlyIncomeBucket(
                monthKey = key,
                monthLabel = monthLabelFromKey(key),
                postingFeesInr = mPost,
                bidFeesInr = mBidFee,
                sealedBidFeesInr = mSealed,
                awardCommissionInr = mAward,
                totalIncomeInr = mPost + mBidFee + mSealed + mAward,
                depositsInr = mDep,
                withdrawalsInr = mWd,
                escrowVolumeInr = mEscrow,
                gstPassThroughInr = mGst
            )
        }

        val rangeDeposited = filteredEntries
            .filter { it.resolvedType == AdminWalletEntryType.DEPOSIT && it.resolvedStatus == AdminWalletStatus.COMPLETED }
            .sumOf { it.amountInr.coerceAtLeast(0L) }
        val rangeFeeSettled = filteredEntries
            .filter { it.resolvedType == AdminWalletEntryType.FEE_SETTLEMENT && it.resolvedStatus == AdminWalletStatus.COMPLETED }
            .sumOf { it.amountInr.coerceAtLeast(0L) }
        val rangeWithdrawn = filteredEntries
            .filter { it.resolvedType == AdminWalletEntryType.WITHDRAWAL && it.resolvedStatus == AdminWalletStatus.COMPLETED }
            .sumOf { it.amountInr.coerceAtLeast(0L) }

        return AdminIncomeSummary(
            postingFeesInr = postingFeesInr,
            postingFeesCount = postingFeesCount,
            bidFeesInr = bidFeesInr,
            bidFeesCount = bidFeesCount,
            sealedBidFeesInr = sealedBidFeesInr,
            sealedBidFeesCount = sealedBidFeesCount,
            awardCommissionInr = awardCommissionInr,
            awardedCasesCount = awardedCasesCount,
            totalPlatformIncomeInr = totalPlatformIncomeInr,
            totalDepositedInr = if (range == ReportRangeOption.ALL) allDeposited else rangeDeposited,
            totalFeeSettledInr = if (range == ReportRangeOption.ALL) allFeeSettled else rangeFeeSettled,
            totalWithdrawnCompletedInr = if (range == ReportRangeOption.ALL) allWithdrawnCompleted else rangeWithdrawn,
            pendingWithdrawalsInr = allPendingWithdrawals,
            adjustmentsNetInr = allAdjustmentsNet,
            availableBalanceInr = availableBalanceInr,
            unsettledPlatformFeesInr = unsettledPlatformFeesInr,
            escrowVolumeInr = escrowVolumeInr,
            escrowHeldInr = escrowHeldInr,
            escrowReleasedInr = escrowReleasedInr,
            escrowRefundedInr = escrowRefundedInr,
            grossGstCollectedInr = grossGstCollectedInr,
            refundedGstCreditInr = refundedGstCreditInr,
            netGstLiabilityInr = netGstLiabilityInr,
            bciEscrowFeeInr = 0L,
            advocatePayoutsSettledInr = advocatePayoutsSettledInr,
            advocatePayoutsPendingInr = advocatePayoutsPendingInr,
            verifiedWalletEntries = verifiedWalletEntries,
            tamperedWalletEntries = tamperedWalletEntries,
            sealedBidIsEstimated = sealedBidIsEstimated,
            monthlyBuckets = monthlyBuckets
        )
    }

    // ==================== ROLE WALLET REPORTS (CLIENT / AGENT / ADVOCATE) ====================

    fun buildRoleWalletReport(
        reportType: RoleWalletReportType,
        role: UserRole,
        ownerName: String,
        payments: List<PaymentRecord>,
        withdrawals: List<PayoutWithdrawal>,
        payoutMethods: List<PayoutMethod>,
        range: ReportRangeOption
    ): WalletReportData {
        val fPayments = payments.filter { isInRange(it.createdAt, range) }
        val fWithdrawals = withdrawals.filter { isInRange(it.requestedAt, range) }
        val ownerLabel = "${ownerName.ifBlank { "Account Holder" }} (${role.displayLabel})"
        val stamp = SimpleDateFormat("dd MMM yyyy", Locale("en", "IN")).format(Date())
        val filterSummary = "Range: ${range.label} • Account: $ownerLabel • Generated: $stamp"

        return when (reportType) {
            RoleWalletReportType.STATEMENT -> {
                val totalGross = fPayments.sumOf { it.effectiveTotalInr }
                val totalHeld = fPayments.filter { it.status == PaymentStatus.ESCROW_FUNDED.wireValue || it.status == PaymentStatus.DISPUTED.wireValue }
                    .sumOf { (it.effectiveTotalInr - it.effectiveRefundedInr).coerceAtLeast(0L) }
                val totalReleased = fPayments.filter { it.status == PaymentStatus.RELEASED.wireValue || it.status == PaymentStatus.PARTIALLY_REFUNDED.wireValue }
                    .sumOf { it.netReleasedInr }
                val totalRefunded = fPayments.sumOf { it.effectiveRefundedInr }
                val headers = listOf("Date", "Invoice #", "Description", "Counterparty", "Base INR", "GST INR", "Total INR", "Refunded INR", "Net INR", "Status", "Integrity")
                val rows = fPayments.map { p ->
                    val other = if (role == UserRole.ADVOCATE) p.clientName else p.advocateName
                    listOf(
                        formatShortDate(p.createdAt),
                        p.invoiceNumber.ifBlank { p.id.take(8) },
                        p.milestoneTitle ?: p.description.ifBlank { "Legal Retainer" },
                        other.ifBlank { "—" },
                        p.effectiveBaseInr.toString(),
                        p.effectiveGstInr.toString(),
                        p.effectiveTotalInr.toString(),
                        p.effectiveRefundedInr.toString(),
                        p.netReleasedInr.toString(),
                        PaymentStatus.fromWire(p.status).label,
                        if (p.verifyLedgerIntegrity()) "VERIFIED" else "CHECK"
                    )
                }
                val totalRow = listOf(
                    "TOTAL", "", "${fPayments.size} Records", "",
                    fPayments.sumOf { it.effectiveBaseInr }.toString(),
                    fPayments.sumOf { it.effectiveGstInr }.toString(),
                    totalGross.toString(),
                    totalRefunded.toString(),
                    fPayments.sumOf { it.netReleasedInr }.toString(),
                    "", ""
                )
                WalletReportData(
                    fileBaseName = "Wallet_Statement_${role.name}_${range.shortLabel}",
                    title = "My Wallet Statement (${role.displayLabel})",
                    subtitle = "Complete escrow, milestone, release & refund statement • BCI Rule 36 Fee: ₹0",
                    filterSummary = filterSummary,
                    ownerLabel = ownerLabel,
                    kpis = listOf(
                        ReportKpiItem("Total Volume", formatInr(totalGross), "#1B365D", "${fPayments.size} txns"),
                        ReportKpiItem("In Escrow", formatInr(totalHeld), "#0F766E"),
                        ReportKpiItem("Released", formatInr(totalReleased), "#15803D"),
                        ReportKpiItem("Refunded", formatInr(totalRefunded), "#B45309")
                    ),
                    highlights = listOf(
                        "Platform Escrow Fee" to "₹0 (BCI Rule 36)",
                        "SHA-256 Verified" to "${fPayments.count { it.verifyLedgerIntegrity() }} / ${fPayments.size}",
                        "Linked Bank/UPI" to "${payoutMethods.size} (${payoutMethods.count { it.resolvedVerificationStatus.wireValue == "VERIFIED" }} verified)"
                    ),
                    sheets = listOf(ExcelSheet("Wallet Statement", headers, rows, totalRow))
                )
            }

            RoleWalletReportType.GST_INVOICES -> {
                val headers = listOf("Date", "Invoice #", "Credit Note #", "SAC Code", "Base INR", "GST Rate %", "GST Amount INR", "Gross Total INR", "Mode", "Status")
                val rows = fPayments.map { p ->
                    listOf(
                        formatShortDate(p.createdAt),
                        p.invoiceNumber.ifBlank { p.id.take(8) },
                        p.creditNoteNumber.orEmpty().ifBlank { "—" },
                        "998211",
                        p.effectiveBaseInr.toString(),
                        "${p.gstRatePercent ?: 0L}%",
                        p.effectiveGstInr.toString(),
                        p.effectiveTotalInr.toString(),
                        if (p.sandboxMode == false) "LIVE" else "SANDBOX",
                        PaymentStatus.fromWire(p.status).label
                    )
                }
                val totalRow = listOf(
                    "TOTAL", "${fPayments.size} Invoices", "", "",
                    fPayments.sumOf { it.effectiveBaseInr }.toString(),
                    "",
                    fPayments.sumOf { it.effectiveGstInr }.toString(),
                    fPayments.sumOf { it.effectiveTotalInr }.toString(),
                    "", ""
                )
                WalletReportData(
                    fileBaseName = "GST_Invoices_${role.name}_${range.shortLabel}",
                    title = "GST & Tax Invoice Register",
                    subtitle = "Legal services SAC 998211 invoice summary & credit note ledger",
                    filterSummary = filterSummary,
                    ownerLabel = ownerLabel,
                    kpis = listOf(
                        ReportKpiItem("Invoices", fPayments.size.toString(), "#1B365D"),
                        ReportKpiItem("Base Fees", formatInr(fPayments.sumOf { it.effectiveBaseInr }), "#0F766E"),
                        ReportKpiItem("Total GST", formatInr(fPayments.sumOf { it.effectiveGstInr }), "#B45309"),
                        ReportKpiItem("Gross Total", formatInr(fPayments.sumOf { it.effectiveTotalInr }), "#15803D")
                    ),
                    sheets = listOf(ExcelSheet("GST Invoices", headers, rows, totalRow))
                )
            }

            RoleWalletReportType.REFUNDS_DISPUTES -> {
                val filtered = fPayments.filter {
                    it.effectiveRefundedInr > 0L ||
                        it.status == PaymentStatus.DISPUTED.wireValue ||
                        it.status == PaymentStatus.REFUNDED.wireValue ||
                        it.status == PaymentStatus.PARTIALLY_REFUNDED.wireValue
                }
                val headers = listOf("Date", "Invoice #", "Credit Note #", "Status", "Total INR", "Refunded INR", "Base Reversed INR", "GST Reversed INR", "Net INR", "Reason / Note")
                val rows = filtered.map { p ->
                    listOf(
                        formatShortDate(p.refundedAt ?: p.updatedAt ?: p.createdAt),
                        p.invoiceNumber.ifBlank { p.id.take(8) },
                        p.creditNoteNumber.orEmpty().ifBlank { "—" },
                        PaymentStatus.fromWire(p.status).label,
                        p.effectiveTotalInr.toString(),
                        p.effectiveRefundedInr.toString(),
                        p.refundedBaseInr.toString(),
                        p.refundedGstInr.toString(),
                        p.netReleasedInr.toString(),
                        p.refundReason ?: p.issueNote ?: p.adminResolutionNote ?: "—"
                    )
                }
                val totalRow = listOf(
                    "TOTAL", "${filtered.size} Items", "", "",
                    filtered.sumOf { it.effectiveTotalInr }.toString(),
                    filtered.sumOf { it.effectiveRefundedInr }.toString(),
                    filtered.sumOf { it.refundedBaseInr }.toString(),
                    filtered.sumOf { it.refundedGstInr }.toString(),
                    filtered.sumOf { it.netReleasedInr }.toString(),
                    ""
                )
                WalletReportData(
                    fileBaseName = "Refunds_Disputes_${role.name}_${range.shortLabel}",
                    title = "Refunds & Credit Notes Register",
                    subtitle = "Disputed escrow holds, 50-50 splits, proportional GST reversals & credit notes",
                    filterSummary = filterSummary,
                    ownerLabel = ownerLabel,
                    kpis = listOf(
                        ReportKpiItem("Records", filtered.size.toString(), "#1B365D"),
                        ReportKpiItem("Total Refunded", formatInr(filtered.sumOf { it.effectiveRefundedInr }), "#B45309"),
                        ReportKpiItem("GST Reversed", formatInr(filtered.sumOf { it.refundedGstInr }), "#0F766E"),
                        ReportKpiItem("Dispute Fee", "₹0", "#15803D", "BCI Rule 36")
                    ),
                    sheets = listOf(ExcelSheet("Refunds & Disputes", headers, rows, totalRow))
                )
            }

            RoleWalletReportType.BANK_ACCOUNTS -> {
                val headers = listOf("Type", "Account Holder", "Bank / UPI (Masked)", "IFSC", "Account Type", "Default", "Verification", "SHA-256 Seal", "Updated")
                val rows = payoutMethods.map { m ->
                    listOf(
                        if (m.methodType == "UPI") "UPI" else "Bank Account",
                        m.accountHolderName,
                        m.destinationLabel,
                        m.ifscCode.orEmpty().ifBlank { "—" },
                        m.accountType.orEmpty().ifBlank { "—" },
                        if (m.defaultMethod) "YES" else "NO",
                        m.resolvedVerificationStatus.label,
                        if (m.hasValidSecuritySeal()) "VALID" else "CHECK",
                        formatShortDate(m.updatedAt ?: m.createdAt)
                    )
                }
                WalletReportData(
                    fileBaseName = "Bank_UPI_Vault_${role.name}",
                    title = "Bank Account & UPI Vault Register",
                    subtitle = "Masked payment methods only — full bank numbers are never stored or exported",
                    filterSummary = filterSummary,
                    ownerLabel = ownerLabel,
                    kpis = listOf(
                        ReportKpiItem("Saved Methods", payoutMethods.size.toString(), "#1B365D"),
                        ReportKpiItem("Verified", payoutMethods.count { it.resolvedVerificationStatus.wireValue == "VERIFIED" }.toString(), "#15803D"),
                        ReportKpiItem("Pending", payoutMethods.count { it.resolvedVerificationStatus.wireValue == "PENDING" }.toString(), "#B45309"),
                        ReportKpiItem("Sealed", payoutMethods.count { it.hasValidSecuritySeal() }.toString(), "#0F766E")
                    ),
                    sheets = listOf(ExcelSheet("Bank & UPI Vault", headers, rows))
                )
            }

            RoleWalletReportType.WITHDRAWALS -> {
                val headers = listOf("Requested Date", "Withdrawal ID", "Role", "Wallet Source", "Destination", "Method", "Amount INR", "Fee INR", "Net Payout INR", "Status", "UTR Reference", "Integrity")
                val rows = fWithdrawals.map { w ->
                    listOf(
                        formatShortDate(w.requestedAt),
                        w.id.take(10),
                        w.resolvedOwnerRole,
                        if (w.isRefundWithdrawal) "Dispute Refund" else "Fee Earnings",
                        w.destinationLabel,
                        if (w.methodType == "UPI") "UPI" else "Bank Transfer",
                        w.amountInr.toString(),
                        w.platformFeeInr.toString(),
                        w.netPayoutInr.toString(),
                        WithdrawalStatus.fromWire(w.status).label,
                        w.utrNumber.orEmpty().ifBlank { "Pending" },
                        if (w.verifyLedgerIntegrity()) "VERIFIED" else "CHECK"
                    )
                }
                val totalRow = listOf(
                    "TOTAL", "${fWithdrawals.size} Payouts", "", "", "", "",
                    fWithdrawals.sumOf { it.amountInr }.toString(),
                    fWithdrawals.sumOf { it.platformFeeInr }.toString(),
                    fWithdrawals.sumOf { it.netPayoutInr }.toString(),
                    "", "", ""
                )
                WalletReportData(
                    fileBaseName = "Withdrawals_${role.name}_${range.shortLabel}",
                    title = "${role.displayLabel} Withdrawal & Refund Register",
                    subtitle = "Fee earnings & dispute refund payouts, UTR numbers & ₹0 platform fee compliance",
                    filterSummary = filterSummary,
                    ownerLabel = ownerLabel,
                    kpis = listOf(
                        ReportKpiItem("Settled", formatInr(fWithdrawals.filter { it.status == WithdrawalStatus.SETTLED.wireValue }.sumOf { it.netPayoutInr }), "#15803D"),
                        ReportKpiItem("Pending", formatInr(fWithdrawals.filter { it.status == WithdrawalStatus.REQUESTED.wireValue || it.status == WithdrawalStatus.PROCESSING.wireValue }.sumOf { it.netPayoutInr }), "#B45309"),
                        ReportKpiItem("Payout Fee", "₹0", "#0F766E", "BCI Rule 36"),
                        ReportKpiItem("Verified Chain", "${fWithdrawals.count { it.verifyLedgerIntegrity() }}/${fWithdrawals.size}", "#1B365D")
                    ),
                    sheets = listOf(ExcelSheet("Withdrawals", headers, rows, totalRow))
                )
            }
        }
    }

    // ==================== ADMIN PERSONAL WALLET & PLATFORM INCOME REPORTS ====================

    fun buildAdminWalletReport(
        reportType: AdminWalletReportType,
        adminEmail: String,
        summary: AdminIncomeSummary,
        requirements: List<CaseRequirement>,
        bids: List<CaseBid>,
        payments: List<PaymentRecord>,
        withdrawals: List<PayoutWithdrawal>,
        walletEntries: List<AdminWalletEntry>,
        adminBankAccounts: List<PayoutMethod>,
        complianceConfig: PlatformComplianceConfig,
        range: ReportRangeOption
    ): WalletReportData {
        val fReqs = requirements.filter { isInRange(it.createdAt, range) }
        val fBids = bids.filter { isInRange(it.createdAt, range) }
        val fPayments = payments.filter { isInRange(it.createdAt, range) }
        val fWithdrawals = withdrawals.filter { isInRange(it.requestedAt, range) }
        val fEntries = walletEntries.filter { isInRange(it.createdAt, range) }
        val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN")).format(Date())
        val filterSummary = "Range: ${range.label} • Super Admin: ${adminEmail.ifBlank { "Admin" }} • Generated: $stamp"

        val feeBreakdownSheet = ExcelSheet(
            name = "Fee Income Breakdown",
            headers = listOf("Fee Source", "Unit Config", "Billable Count", "Amount INR", "Share %", "Notes"),
            rows = run {
                val total = summary.totalPlatformIncomeInr.coerceAtLeast(1L).toDouble()
                listOf(
                    listOf(
                        "Case Market Posting Fees",
                        "₹${complianceConfig.caseMarketPostingFeeInr}/post",
                        summary.postingFeesCount.toString(),
                        summary.postingFeesInr.toString(),
                        String.format(Locale.US, "%.1f%%", (summary.postingFeesInr * 100.0) / total),
                        "Recorded on CaseRequirement"
                    ),
                    listOf(
                        "Advocate Bid Fees",
                        "₹${complianceConfig.caseMarketBidFeeInr}/bid",
                        summary.bidFeesCount.toString(),
                        summary.bidFeesInr.toString(),
                        String.format(Locale.US, "%.1f%%", (summary.bidFeesInr * 100.0) / total),
                        "Recorded on CaseBid"
                    ),
                    listOf(
                        "Sealed Bid Add-on Fees",
                        "₹${complianceConfig.caseMarketSealedBidFeeInr}/sealed",
                        summary.sealedBidFeesCount.toString(),
                        summary.sealedBidFeesInr.toString(),
                        String.format(Locale.US, "%.1f%%", (summary.sealedBidFeesInr * 100.0) / total),
                        if (summary.sealedBidIsEstimated) "Estimated from live config" else "₹0 configured"
                    ),
                    listOf(
                        "Award Commission %",
                        "${complianceConfig.caseMarketPlatformFeePercent}%",
                        summary.awardedCasesCount.toString(),
                        summary.awardCommissionInr.toString(),
                        String.format(Locale.US, "%.1f%%", (summary.awardCommissionInr * 100.0) / total),
                        "From awarded bid snapshot %"
                    ),
                    listOf(
                        "Escrow / Dispute / Payout Fee",
                        "₹0 (Mandatory)",
                        fPayments.size.toString(),
                        "0",
                        "0.0%",
                        "BCI Rule 36 Compliant"
                    )
                )
            },
            totalRow = listOf("TOTAL PLATFORM INCOME", "", "", summary.totalPlatformIncomeInr.toString(), "100.0%", "Excludes GST pass-through")
        )

        val monthlySheet = ExcelSheet(
            name = "Monthly P&L",
            headers = listOf("Month", "Posting Fees INR", "Bid Fees INR", "Sealed Bid INR", "Award Comm INR", "Total Income INR", "Deposits INR", "Withdrawals INR", "Escrow Vol INR", "GST Pass-Thru INR"),
            rows = summary.monthlyBuckets.map { m ->
                listOf(
                    m.monthLabel,
                    m.postingFeesInr.toString(),
                    m.bidFeesInr.toString(),
                    m.sealedBidFeesInr.toString(),
                    m.awardCommissionInr.toString(),
                    m.totalIncomeInr.toString(),
                    m.depositsInr.toString(),
                    m.withdrawalsInr.toString(),
                    m.escrowVolumeInr.toString(),
                    m.gstPassThroughInr.toString()
                )
            },
            totalRow = listOf(
                "TOTAL",
                summary.monthlyBuckets.sumOf { it.postingFeesInr }.toString(),
                summary.monthlyBuckets.sumOf { it.bidFeesInr }.toString(),
                summary.monthlyBuckets.sumOf { it.sealedBidFeesInr }.toString(),
                summary.monthlyBuckets.sumOf { it.awardCommissionInr }.toString(),
                summary.monthlyBuckets.sumOf { it.totalIncomeInr }.toString(),
                summary.monthlyBuckets.sumOf { it.depositsInr }.toString(),
                summary.monthlyBuckets.sumOf { it.withdrawalsInr }.toString(),
                summary.monthlyBuckets.sumOf { it.escrowVolumeInr }.toString(),
                summary.monthlyBuckets.sumOf { it.gstPassThroughInr }.toString()
            )
        )

        val ledgerSheet = ExcelSheet(
            name = "Wallet Ledger",
            headers = listOf("Date", "Entry ID", "Type", "Direction", "Amount INR", "Category", "Bank/UPI", "UTR / Ref", "Status", "Integrity", "Note"),
            rows = fEntries.map { e ->
                listOf(
                    formatDate(e.createdAt),
                    e.id.take(10),
                    e.resolvedType.label,
                    e.resolvedDirection.wireValue,
                    e.amountInr.toString(),
                    e.resolvedCategory.label,
                    e.bankAccountLabel.orEmpty().ifBlank { "—" },
                    e.referenceUtr.orEmpty().ifBlank { "—" },
                    e.resolvedStatus.label,
                    if (e.verifyIntegrity()) "VERIFIED" else "CHECK",
                    e.note.orEmpty()
                )
            },
            totalRow = listOf(
                "SUMMARY", "${fEntries.size} Entries", "", "",
                summary.availableBalanceInr.toString(),
                "Available Wallet Balance", "", "", "", "${summary.verifiedWalletEntries}/${fEntries.size}", ""
            )
        )

        val bankSheet = ExcelSheet(
            name = "Admin Bank & UPI",
            headers = listOf("Type", "Holder Name", "Bank / UPI (Masked)", "IFSC", "Account Type", "Default", "Status", "SHA-256 Seal", "Updated"),
            rows = adminBankAccounts.map { m ->
                listOf(
                    if (m.methodType == "UPI") "UPI" else "Bank Account",
                    m.accountHolderName,
                    m.destinationLabel,
                    m.ifscCode.orEmpty().ifBlank { "—" },
                    m.accountType.orEmpty().ifBlank { "—" },
                    if (m.defaultMethod) "YES" else "NO",
                    m.resolvedVerificationStatus.label,
                    if (m.hasValidSecuritySeal()) "VALID" else "CHECK",
                    formatShortDate(m.updatedAt ?: m.createdAt)
                )
            }
        )

        val payoutSheet = ExcelSheet(
            name = "Payouts & Refunds",
            headers = listOf("Requested", "Owner", "Role", "Source", "Destination", "Amount INR", "Fee INR", "Net INR", "Status", "UTR", "Integrity"),
            rows = fWithdrawals.map { w ->
                listOf(
                    formatShortDate(w.requestedAt),
                    w.advocateName,
                    w.resolvedOwnerRole,
                    if (w.isRefundWithdrawal) "Dispute Refund" else "Fee Earnings",
                    w.destinationLabel,
                    w.amountInr.toString(),
                    w.platformFeeInr.toString(),
                    w.netPayoutInr.toString(),
                    WithdrawalStatus.fromWire(w.status).label,
                    w.utrNumber.orEmpty().ifBlank { "Pending" },
                    if (w.verifyLedgerIntegrity()) "VERIFIED" else "CHECK"
                )
            },
            totalRow = listOf(
                "TOTAL", "${fWithdrawals.size} Requests", "", "", "",
                fWithdrawals.sumOf { it.amountInr }.toString(),
                fWithdrawals.sumOf { it.platformFeeInr }.toString(),
                fWithdrawals.sumOf { it.netPayoutInr }.toString(),
                "", "", ""
            )
        )

        val commonKpis = listOf(
            ReportKpiItem("Wallet Balance", formatInr(summary.availableBalanceInr), "#0F766E"),
            ReportKpiItem("Platform Income", formatInr(summary.totalPlatformIncomeInr), "#1B365D", if (summary.sealedBidIsEstimated) "Incl. est. sealed" else "Verified fees"),
            ReportKpiItem("Unsettled Fees", formatInr(summary.unsettledPlatformFeesInr), "#B45309"),
            ReportKpiItem("Withdrawn", formatInr(summary.totalWithdrawnCompletedInr), "#15803D")
        )

        return when (reportType) {
            AdminWalletReportType.INCOME_ALL -> WalletReportData(
                fileBaseName = "Admin_Complete_Income_Report_${range.shortLabel}",
                title = "Admin Complete Platform Income & Treasury Report",
                subtitle = "All platform fee revenue, deposits, withdrawals, monthly P&L & bank vault (Multi-sheet Excel)",
                filterSummary = filterSummary,
                ownerLabel = adminEmail.ifBlank { "Super Admin" },
                kpis = commonKpis,
                highlights = listOf(
                    "Total Deposited" to formatInr(summary.totalDepositedInr),
                    "Fees Settled to Wallet" to formatInr(summary.totalFeeSettledInr),
                    "Pending Withdrawals" to formatInr(summary.pendingWithdrawalsInr),
                    "GST Pass-Through (Not Income)" to formatInr(summary.netGstLiabilityInr),
                    "BCI Rule 36 Escrow Fee" to "₹0 (Compliant)",
                    "Ledger Hash Integrity" to "${summary.verifiedWalletEntries} OK / ${summary.tamperedWalletEntries} Flagged"
                ),
                sheets = listOf(feeBreakdownSheet, monthlySheet, ledgerSheet, bankSheet)
            )

            AdminWalletReportType.FEE_SOURCE -> {
                val itemRows = buildList {
                    fReqs.filter { it.platformPostingFeeInr > 0L }.forEach { r ->
                        add(listOf(formatShortDate(r.createdAt), "POSTING_FEE", r.title.take(40), r.clientDisplayName, r.platformPostingFeeInr.toString(), r.status))
                    }
                    fBids.filter { it.platformBidFeeInr > 0L || it.isSealed || it.status == BidStatus.AWARDED.wireValue }.forEach { b ->
                        if (b.platformBidFeeInr > 0L) {
                            add(listOf(formatShortDate(b.createdAt), "BID_FEE", "Bid ${b.id.take(8)}", b.advocateName, b.platformBidFeeInr.toString(), b.status))
                        }
                        if (b.isSealed && complianceConfig.caseMarketSealedBidFeeInr > 0L && b.status != BidStatus.WITHDRAWN.wireValue) {
                            add(listOf(formatShortDate(b.createdAt), "SEALED_BID_EST", "Sealed ${b.id.take(8)}", b.advocateName, complianceConfig.caseMarketSealedBidFeeInr.toString(), b.status))
                        }
                        if (b.status == BidStatus.AWARDED.wireValue && b.platformFeePercentSnapshot > 0.0) {
                            val comm = ((b.proposedFeeInr * b.platformFeePercentSnapshot) / 100.0).roundToLong()
                            if (comm > 0L) add(listOf(formatShortDate(b.updatedAt ?: b.createdAt), "AWARD_COMMISSION", "${b.platformFeePercentSnapshot}% of ₹${b.proposedFeeInr}", b.advocateName, comm.toString(), "AWARDED"))
                        }
                    }
                }
                val itemizedSheet = ExcelSheet(
                    name = "Itemized Fees",
                    headers = listOf("Date", "Fee Type", "Reference", "User", "Amount INR", "Status"),
                    rows = itemRows,
                    totalRow = listOf("TOTAL", "${itemRows.size} Events", "", "", summary.totalPlatformIncomeInr.toString(), "")
                )
                WalletReportData(
                    fileBaseName = "Admin_Fee_Source_Report_${range.shortLabel}",
                    title = "Platform Fee Source Breakdown",
                    subtitle = "Case posting, bid fees, sealed bid add-ons & awarded commission %",
                    filterSummary = filterSummary,
                    ownerLabel = adminEmail.ifBlank { "Super Admin" },
                    kpis = listOf(
                        ReportKpiItem("Posting Fees", formatInr(summary.postingFeesInr), "#1B365D", "${summary.postingFeesCount} posts"),
                        ReportKpiItem("Bid Fees", formatInr(summary.bidFeesInr), "#0F766E", "${summary.bidFeesCount} bids"),
                        ReportKpiItem("Sealed Add-on", formatInr(summary.sealedBidFeesInr), "#7C3AED", "${summary.sealedBidFeesCount} sealed"),
                        ReportKpiItem("Award Comm.", formatInr(summary.awardCommissionInr), "#15803D", "${summary.awardedCasesCount} awards")
                    ),
                    sheets = listOf(feeBreakdownSheet, itemizedSheet)
                )
            }

            AdminWalletReportType.MONTHLY_PL -> WalletReportData(
                fileBaseName = "Admin_Monthly_PL_${range.shortLabel}",
                title = "Admin Monthly P&L & Cashflow Statement",
                subtitle = "Monthly platform fee revenue, deposits, withdrawals & GST pass-through",
                filterSummary = filterSummary,
                ownerLabel = adminEmail.ifBlank { "Super Admin" },
                kpis = commonKpis,
                sheets = listOf(monthlySheet, feeBreakdownSheet)
            )

            AdminWalletReportType.WALLET_LEDGER -> WalletReportData(
                fileBaseName = "Admin_Wallet_Ledger_${range.shortLabel}",
                title = "Admin Personal Wallet & Treasury Ledger",
                subtitle = "SHA-256 hash-chained deposits, fee settlements, withdrawals & UTRs",
                filterSummary = filterSummary,
                ownerLabel = adminEmail.ifBlank { "Super Admin" },
                kpis = commonKpis,
                highlights = listOf(
                    "Verified Entries" to "${summary.verifiedWalletEntries}",
                    "Tampered / Unverified" to "${summary.tamperedWalletEntries}",
                    "Pending Withdrawals" to formatInr(summary.pendingWithdrawalsInr)
                ),
                sheets = listOf(ledgerSheet)
            )

            AdminWalletReportType.GST_COMPLIANCE -> {
                val gstSheet = ExcelSheet(
                    name = "GST & BCI Rule 36",
                    headers = listOf("Invoice #", "Date", "Client", "Advocate", "Base INR", "GST INR", "Total INR", "Refunded INR", "Platform Fee INR", "Status"),
                    rows = fPayments.map { p ->
                        listOf(
                            p.invoiceNumber.ifBlank { p.id.take(8) },
                            formatShortDate(p.createdAt),
                            p.clientName,
                            p.advocateName,
                            p.effectiveBaseInr.toString(),
                            p.effectiveGstInr.toString(),
                            p.effectiveTotalInr.toString(),
                            p.effectiveRefundedInr.toString(),
                            "0",
                            PaymentStatus.fromWire(p.status).label
                        )
                    },
                    totalRow = listOf(
                        "TOTAL", "${fPayments.size} Txns", "", "",
                        fPayments.sumOf { it.effectiveBaseInr }.toString(),
                        summary.grossGstCollectedInr.toString(),
                        fPayments.sumOf { it.effectiveTotalInr }.toString(),
                        summary.escrowRefundedInr.toString(),
                        "0",
                        "BCI Rule 36 OK"
                    )
                )
                WalletReportData(
                    fileBaseName = "Admin_GST_BCI_Compliance_${range.shortLabel}",
                    title = "GST Pass-Through & BCI Rule 36 Audit",
                    subtitle = "GST is strictly separated as pass-through tax (NOT Admin income). Escrow fee = ₹0.",
                    filterSummary = filterSummary,
                    ownerLabel = adminEmail.ifBlank { "Super Admin" },
                    kpis = listOf(
                        ReportKpiItem("Gross GST", formatInr(summary.grossGstCollectedInr), "#B45309"),
                        ReportKpiItem("GST Credit Notes", formatInr(summary.refundedGstCreditInr), "#7C3AED"),
                        ReportKpiItem("Net GST Liability", formatInr(summary.netGstLiabilityInr), "#B91C1C"),
                        ReportKpiItem("Escrow Fee Taken", "₹0", "#15803D", "BCI Rule 36")
                    ),
                    sheets = listOf(gstSheet)
                )
            }

            AdminWalletReportType.BANK_ACCOUNTS -> WalletReportData(
                fileBaseName = "Admin_Treasury_Bank_UPI",
                title = "Admin Treasury Bank Account & UPI Register",
                subtitle = "Masked Admin accounts only — full numbers never stored or exported",
                filterSummary = filterSummary,
                ownerLabel = adminEmail.ifBlank { "Super Admin" },
                kpis = listOf(
                    ReportKpiItem("Admin Accounts", adminBankAccounts.size.toString(), "#1B365D"),
                    ReportKpiItem("Default Ready", adminBankAccounts.count { it.defaultMethod }.toString(), "#15803D"),
                    ReportKpiItem("Seal Valid", adminBankAccounts.count { it.hasValidSecuritySeal() }.toString(), "#0F766E"),
                    ReportKpiItem("Total Withdrawn", formatInr(summary.totalWithdrawnCompletedInr), "#B45309")
                ),
                sheets = listOf(bankSheet)
            )

            AdminWalletReportType.ADVOCATE_PAYOUTS -> WalletReportData(
                fileBaseName = "Admin_Advocate_Payout_Reconciliation_${range.shortLabel}",
                title = "Advocate Payout Reconciliation Report",
                subtitle = "Reconciliation of settled, pending & rejected advocate withdrawals",
                filterSummary = filterSummary,
                ownerLabel = adminEmail.ifBlank { "Super Admin" },
                kpis = listOf(
                    ReportKpiItem("Settled Payouts", formatInr(summary.advocatePayoutsSettledInr), "#15803D"),
                    ReportKpiItem("Pending Payouts", formatInr(summary.advocatePayoutsPendingInr), "#B45309"),
                    ReportKpiItem("Payout Fee", "₹0", "#0F766E", "BCI Rule 36"),
                    ReportKpiItem("Total Requests", fWithdrawals.size.toString(), "#1B365D")
                ),
                sheets = listOf(payoutSheet)
            )
        }
    }

    // ==================== SAFE EXPORT IMPLEMENTATIONS (PDF / EXCEL .XLS / CSV / SHARE) ====================

    private fun sanitizeFormula(raw: String): String {
        val v = raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        if (v.isEmpty()) return ""
        val first = v.first()
        val isDangerous = first == '=' || first == '+' || first == '@' || first == '\t' ||
            (first == '-' && !PURE_NUMBER_REGEX.matches(v.trim()))
        return if (isDangerous) "'$v" else v
    }

    private fun escapeCsvCell(raw: String): String {
        val safe = sanitizeFormula(raw)
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    private fun escapeXml(raw: String): String {
        val safe = sanitizeFormula(raw)
        return buildString(safe.length + 12) {
            for (ch in safe) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> if (ch.code >= 0x20 || ch == '\t') append(ch)
                }
            }
        }
    }

    private fun safeFileName(base: String, ext: String): String {
        val clean = base.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "Wallet_Report" }
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "${clean}_$ts.$ext"
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun exportCsv(context: Context, report: WalletReportData): Result<String> {
        return runCatching {
            val dir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
            val file = File(dir, safeFileName(report.fileBaseName, "csv"))
            val sb = StringBuilder()
            // UTF-8 BOM for clean Excel/Sheets INR symbol rendering
            sb.append('\uFEFF')
            sb.append(escapeCsvCell(report.title)).append('\n')
            sb.append(escapeCsvCell(report.filterSummary)).append('\n')
            sb.append('\n')
            val sheet = report.sheets.firstOrNull()
            if (sheet != null) {
                sb.append(sheet.headers.joinToString(",") { escapeCsvCell(it) }).append('\n')
                sheet.rows.forEach { row ->
                    sb.append(row.joinToString(",") { escapeCsvCell(it) }).append('\n')
                }
                sheet.totalRow?.let { total ->
                    sb.append(total.joinToString(",") { escapeCsvCell(it) }).append('\n')
                }
            }
            FileOutputStream(file).use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
            shareFile(context, file, "text/csv", "Share CSV Report")
            file.name
        }
    }

    /**
     * Generates a genuine multi-sheet Microsoft Excel 2003 SpreadsheetML (.xls) XML workbook.
     * Opens natively in Excel, Google Sheets, WPS, and LibreOffice with styled headers,
     * typed Number/String cells, bold totals, and full XML/formula-injection protection.
     */
    fun exportExcelXls(context: Context, report: WalletReportData): Result<String> {
        return runCatching {
            val dir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
            val file = File(dir, safeFileName(report.fileBaseName, "xls"))
            val sb = StringBuilder(4096)
            sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
            sb.append("""<?mso-application progid="Excel.Sheet"?>""").append('\n')
            sb.append("""<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:o="urn:schemas-microsoft-com:office:office" xmlns:x="urn:schemas-microsoft-com:office:excel" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">""").append('\n')
            sb.append(
                """
                <Styles>
                  <Style ss:ID="Title"><Font ss:Bold="1" ss:Size="14" ss:Color="#102442"/></Style>
                  <Style ss:ID="Subtitle"><Font ss:Italic="1" ss:Size="9" ss:Color="#526074"/></Style>
                  <Style ss:ID="Header"><Font ss:Bold="1" ss:Size="10" ss:Color="#FFFFFF"/><Interior ss:Color="#1B365D" ss:Pattern="Solid"/></Style>
                  <Style ss:ID="Cell"><Font ss:Size="10" ss:Color="#102442"/></Style>
                  <Style ss:ID="CellAlt"><Font ss:Size="10" ss:Color="#102442"/><Interior ss:Color="#F4F6FA" ss:Pattern="Solid"/></Style>
                  <Style ss:ID="Num"><Font ss:Size="10" ss:Color="#102442"/><Alignment ss:Horizontal="Right"/></Style>
                  <Style ss:ID="NumAlt"><Font ss:Size="10" ss:Color="#102442"/><Interior ss:Color="#F4F6FA" ss:Pattern="Solid"/><Alignment ss:Horizontal="Right"/></Style>
                  <Style ss:ID="Total"><Font ss:Bold="1" ss:Size="10" ss:Color="#102442"/><Interior ss:Color="#E6ECF5" ss:Pattern="Solid"/></Style>
                  <Style ss:ID="TotalNum"><Font ss:Bold="1" ss:Size="10" ss:Color="#102442"/><Interior ss:Color="#E6ECF5" ss:Pattern="Solid"/><Alignment ss:Horizontal="Right"/></Style>
                </Styles>
                """.trimIndent()
            ).append('\n')

            val usedNames = mutableSetOf<String>()
            report.sheets.forEachIndexed { sheetIdx, sheet ->
                var cleanName = sheet.name.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().take(28).ifBlank { "Sheet${sheetIdx + 1}" }
                if (!usedNames.add(cleanName.lowercase(Locale.US))) {
                    cleanName = "${cleanName.take(24)}_${sheetIdx + 1}"
                    usedNames.add(cleanName.lowercase(Locale.US))
                }
                val colCount = sheet.headers.size.coerceAtLeast(1)
                sb.append("""<Worksheet ss:Name="${escapeXml(cleanName)}"><Table>""").append('\n')
                sb.append("""<Row><Cell ss:MergeAcross="${colCount - 1}" ss:StyleID="Title"><Data ss:Type="String">${escapeXml(report.title)}</Data></Cell></Row>""").append('\n')
                sb.append("""<Row><Cell ss:MergeAcross="${colCount - 1}" ss:StyleID="Subtitle"><Data ss:Type="String">${escapeXml(report.filterSummary)}</Data></Cell></Row>""").append('\n')
                sb.append("""<Row></Row>""").append('\n')

                // Header
                sb.append("<Row>")
                sheet.headers.forEach { h ->
                    sb.append("""<Cell ss:StyleID="Header"><Data ss:Type="String">${escapeXml(h)}</Data></Cell>""")
                }
                sb.append("</Row>\n")

                // Rows
                sheet.rows.forEachIndexed { rIdx, row ->
                    val alt = rIdx % 2 == 1
                    sb.append("<Row>")
                    row.forEachIndexed { cIdx, cell ->
                        val header = sheet.headers.getOrNull(cIdx).orEmpty()
                        val numericCol = header.contains("INR", true) || header.contains("Amount", true) || header.contains("Count", true)
                        val trimmed = cell.trim()
                        val isNum = numericCol && PURE_NUMBER_REGEX.matches(trimmed)
                        if (isNum) {
                            val style = if (alt) "NumAlt" else "Num"
                            sb.append("""<Cell ss:StyleID="$style"><Data ss:Type="Number">$trimmed</Data></Cell>""")
                        } else {
                            val style = if (alt) "CellAlt" else "Cell"
                            sb.append("""<Cell ss:StyleID="$style"><Data ss:Type="String">${escapeXml(trimmed)}</Data></Cell>""")
                        }
                    }
                    sb.append("</Row>\n")
                }

                // Total Row
                sheet.totalRow?.let { total ->
                    sb.append("<Row>")
                    total.forEachIndexed { cIdx, cell ->
                        val header = sheet.headers.getOrNull(cIdx).orEmpty()
                        val numericCol = header.contains("INR", true) || header.contains("Amount", true)
                        val trimmed = cell.trim()
                        val isNum = numericCol && PURE_NUMBER_REGEX.matches(trimmed)
                        if (isNum) {
                            sb.append("""<Cell ss:StyleID="TotalNum"><Data ss:Type="Number">$trimmed</Data></Cell>""")
                        } else {
                            sb.append("""<Cell ss:StyleID="Total"><Data ss:Type="String">${escapeXml(trimmed)}</Data></Cell>""")
                        }
                    }
                    sb.append("</Row>\n")
                }

                sb.append("</Table></Worksheet>\n")
            }
            sb.append("</Workbook>")
            FileOutputStream(file).use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
            shareFile(context, file, "application/vnd.ms-excel", "Share Excel (.xls) Report")
            file.name
        }
    }

    fun exportPdf(
        context: Context,
        report: WalletReportData,
        generatedByEmail: String,
        onError: ((String) -> Unit)? = null
    ) {
        ProDocumentPrintEngine.printAdminExecutiveReport(
            context = context,
            reportTitle = report.title,
            subtitle = report.subtitle,
            filterSummary = report.filterSummary,
            kpis = report.kpis,
            columns = report.primaryHeaders,
            rows = report.primaryRows,
            generatedByEmail = generatedByEmail.ifBlank { report.ownerLabel },
            executiveHighlights = report.highlights,
            onError = onError
        )
    }

    fun shareTextSummary(context: Context, report: WalletReportData) {
        val text = buildString {
            appendLine(report.title)
            appendLine(report.filterSummary)
            appendLine("────────────────────────")
            report.kpis.forEach { kpi ->
                append("• ${kpi.label}: ${kpi.value}")
                if (!kpi.subtitle.isNullOrBlank()) append(" (${kpi.subtitle})")
                appendLine()
            }
            if (report.highlights.isNotEmpty()) {
                appendLine()
                report.highlights.forEach { (k, v) -> appendLine("• $k: $v") }
            }
            appendLine("────────────────────────")
            appendLine("Hire Advocate • BCI Rule 36 Fee: ₹0 • Masked & SHA-256 Verified")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, report.title)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Report Summary").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
