package com.example

import com.example.core.AdminPayoutFilter
import com.example.core.AdminPayoutMethodFilter
import com.example.core.AdminPayoutSortOption
import com.example.core.AdminPayoutsHelper
import com.example.data.PayoutWithdrawal
import com.example.data.WithdrawalStatus
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Date

class AdminPayoutsHelperTest {

    private fun ts(epochSeconds: Long) = Timestamp(Date.from(Instant.ofEpochSecond(epochSeconds)))

    private fun sampleWithdrawals(): List<PayoutWithdrawal> = listOf(
        PayoutWithdrawal(
            id = "w1",
            advocateId = "a1",
            advocateName = "Adv. Ramesh Patel",
            payoutMethodId = "pm1",
            methodType = "BANK_ACCOUNT",
            destinationLabel = "HDFC Bank •••• 4321",
            accountHolderName = "Ramesh Patel",
            ifscCode = "HDFC0001234",
            amountInr = 25000L,
            platformFeeInr = 0L,
            netPayoutInr = 25000L,
            status = "REQUESTED",
            requestedAt = ts(1000)
        ),
        PayoutWithdrawal(
            id = "w2",
            advocateId = "a2",
            advocateName = "Adv. Priya Desai",
            payoutMethodId = "pm2",
            methodType = "UPI",
            destinationLabel = "priya@okicici",
            accountHolderName = "Priya Desai",
            upiId = "priya@okicici",
            amountInr = 12000L,
            platformFeeInr = 0L,
            netPayoutInr = 12000L,
            status = "PROCESSING",
            requestedAt = ts(2000)
        ),
        PayoutWithdrawal(
            id = "w3",
            advocateId = "a1",
            advocateName = "Adv. Ramesh Patel",
            payoutMethodId = "pm1",
            methodType = "BANK_ACCOUNT",
            destinationLabel = "HDFC Bank •••• 4321",
            accountHolderName = "Ramesh Patel",
            ifscCode = "HDFC0001234",
            amountInr = 50000L,
            platformFeeInr = 0L,
            netPayoutInr = 50000L,
            status = "SETTLED",
            utrNumber = "UTR12345678",
            requestedAt = ts(3000),
            settledAt = ts(4000)
        )
    )

    @Test
    fun computeSummary_separatesRequestedAndProcessingAccurately() {
        val summary = AdminPayoutsHelper.computeSummary(sampleWithdrawals(), emptyList())
        assertEquals(3, summary.totalCount)
        assertEquals(1, summary.requestedCount)
        assertEquals(25000L, summary.requestedInr)
        assertEquals(1, summary.processingCount)
        assertEquals(12000L, summary.processingInr)
        assertEquals(1, summary.settledCount)
        assertEquals(50000L, summary.settledInr)
        assertEquals(2, summary.activeQueueCount)
        assertEquals(37000L, summary.activeQueueInr)
    }

    @Test
    fun filterAndSort_supportsStatusMethodSearchAndAmountSort() {
        val data = sampleWithdrawals()

        val upiOnly = AdminPayoutsHelper.filterAndSort(
            withdrawals = data,
            statusFilter = AdminPayoutFilter.ALL,
            methodFilter = AdminPayoutMethodFilter.UPI,
            searchQuery = "priya",
            sortOption = AdminPayoutSortOption.NEWEST
        )
        assertEquals(listOf("w2"), upiOnly.map { it.id })

        val highest = AdminPayoutsHelper.filterAndSort(
            withdrawals = data,
            statusFilter = AdminPayoutFilter.ALL,
            methodFilter = AdminPayoutMethodFilter.ALL,
            searchQuery = "",
            sortOption = AdminPayoutSortOption.HIGHEST
        )
        assertEquals(listOf("w3", "w1", "w2"), highest.map { it.id })
    }

    @Test
    fun validateUtr_rejectsBadInputAndWarnsOnDuplicate() {
        val data = sampleWithdrawals()
        assertFalse(AdminPayoutsHelper.validateUtr("ab", data, "w1").isValid)
        assertFalse(AdminPayoutsHelper.validateUtr("BAD UTR", data, "w1").isValid)

        val dup = AdminPayoutsHelper.validateUtr("utr12345678", data, "w1")
        assertTrue(dup.isValid)
        assertNotNull(dup.duplicateWarning)

        val clean = AdminPayoutsHelper.validateUtr("SBX-UTR-99887766", data, "w1")
        assertTrue(clean.isValid)
        assertNull(clean.duplicateWarning)
    }

    @Test
    fun isValidTransition_blocksTerminalModifications() {
        assertTrue(AdminPayoutsHelper.isValidTransition(WithdrawalStatus.REQUESTED, WithdrawalStatus.PROCESSING))
        assertTrue(AdminPayoutsHelper.isValidTransition(WithdrawalStatus.REQUESTED, WithdrawalStatus.SETTLED))
        assertTrue(AdminPayoutsHelper.isValidTransition(WithdrawalStatus.PROCESSING, WithdrawalStatus.SETTLED))
        assertTrue(AdminPayoutsHelper.isValidTransition(WithdrawalStatus.PROCESSING, WithdrawalStatus.REJECTED))
        assertFalse(AdminPayoutsHelper.isValidTransition(WithdrawalStatus.SETTLED, WithdrawalStatus.REJECTED))
        assertFalse(AdminPayoutsHelper.isValidTransition(WithdrawalStatus.REJECTED, WithdrawalStatus.SETTLED))
        assertFalse(AdminPayoutsHelper.isValidTransition(WithdrawalStatus.CANCELLED, WithdrawalStatus.PROCESSING))
    }

    @Test
    fun buildCsvAndShareSummary_includeKeyFields() {
        val data = sampleWithdrawals()
        val csv = AdminPayoutsHelper.buildCsvExport(data, "All", "Super Admin")
        assertTrue(csv.contains("Withdrawal ID,Advocate Name,Amount (INR)"))
        assertTrue(csv.contains("UTR12345678"))

        val summary = AdminPayoutsHelper.computeSummary(data, emptyList())
        val text = AdminPayoutsHelper.buildShareSummary(summary, "All")
        assertTrue(text.contains("Requested: 1"))
        assertTrue(text.contains("Processing: 1"))
        assertTrue(text.contains("Settled: 1"))
    }
}
