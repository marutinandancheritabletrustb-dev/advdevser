package com.example

import com.example.core.AdminReportDataset
import com.example.core.AdminReportsEngine
import com.example.core.AdminReportsEngine.inWindow
import com.example.core.ReportRangeOption
import com.example.data.AdminReportType
import com.example.data.AdvocateProfile
import com.example.data.ComplaintRecord
import com.example.data.EscrowDispute
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PayoutWithdrawal
import com.example.data.UserProfile
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class AdminReportsEngineTest {

    @Test
    fun `calendar window TODAY excludes yesterday and null timestamps`() {
        val noonTodayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = noonTodayCal.timeInMillis

        val earlyTodayCal = (noonTodayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 5)
        }
        val lateYesterdayCal = (noonTodayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 55)
        }

        val todayTs = Timestamp(Date(earlyTodayCal.timeInMillis))
        val yesterdayTs = Timestamp(Date(lateYesterdayCal.timeInMillis))
        val nullTs: Timestamp? = null

        assertTrue(todayTs.inWindow(ReportRangeOption.TODAY.days, nowMs))
        assertFalse(yesterdayTs.inWindow(ReportRangeOption.TODAY.days, nowMs))
        assertFalse(nullTs.inWindow(ReportRangeOption.TODAY.days, nowMs))
        assertTrue(nullTs.inWindow(ReportRangeOption.ALL.days, nowMs))
        assertEquals("—", AdminReportsEngine.formatReportShortDate(null))
    }

    @Test
    fun `financial metrics exclude PENDING invoices from captured gross and reverse pro-rata GST on refunds`() {
        val payments = listOf(
            PaymentRecord(
                id = "p1",
                invoiceNumber = "INV-1",
                status = "PENDING",
                baseAmountInr = 10000L,
                gstAmountInr = 1800L,
                totalAmountInr = 11800L
            ),
            PaymentRecord(
                id = "p2",
                invoiceNumber = "INV-2",
                status = "RELEASED",
                baseAmountInr = 10000L,
                gstAmountInr = 1800L,
                totalAmountInr = 11800L
            ),
            PaymentRecord(
                id = "p3",
                invoiceNumber = "INV-3",
                status = "ESCROW_FUNDED",
                baseAmountInr = 5000L,
                gstAmountInr = 900L,
                totalAmountInr = 5900L
            ),
            PaymentRecord(
                id = "p4",
                invoiceNumber = "INV-4",
                status = "PARTIALLY_REFUNDED",
                baseAmountInr = 10000L,
                gstAmountInr = 1800L,
                totalAmountInr = 11800L,
                refundedAmountInr = 5900L
            )
        )
        val withdrawals = listOf(
            PayoutWithdrawal(id = "w1", amountInr = 8000L, netPayoutInr = 8000L, status = "SETTLED"),
            PayoutWithdrawal(id = "w2", amountInr = 2500L, netPayoutInr = 2500L, status = "REQUESTED")
        )

        val metrics = AdminReportsEngine.computeFinancialMetrics(payments, withdrawals)
        assertEquals(3, metrics.fundedInvoicesCount)
        assertEquals(1, metrics.unfundedPendingCount)
        assertEquals(11800L, metrics.unfundedPendingInr)
        assertEquals(11800L + 5900L + 11800L, metrics.capturedGrossInr)
        assertEquals(5900L, metrics.escrowHeldInr)
        assertEquals(11800L + 5900L, metrics.netReleasedToAdvocatesInr)
        assertEquals(5900L, metrics.totalRefundedInr)
        assertEquals(1800L + 900L + 1800L, metrics.grossGstCollectedInr)
        assertEquals(900L, metrics.refundedGstCreditInr)
        assertEquals(3600L, metrics.netGstLiabilityInr)
        assertEquals(8000L, metrics.settledPayoutsInr)
        assertEquals(2500L, metrics.pendingPayoutsInr)
    }

    @Test
    fun `executive summary payload and csv export escape formula injection cleanly`() {
        val dataset = AdminReportDataset(
            users = listOf(UserProfile(id = "u1", displayName = "Rohan", email = "r@test.in", role = "CLIENT", accountStatus = "ACTIVE")),
            advocates = listOf(AdvocateProfile(id = "a1", userId = "u2", fullName = "Adv. Mehta", verificationStatus = "VERIFIED")),
            enquiries = listOf(LegalEnquiry(id = "e1", subject = "=SUM(A1)", clientName = "Rohan", advocateName = "Adv. Mehta", status = "IN_PROGRESS")),
            complaints = listOf(ComplaintRecord(id = "c1", targetName = "Test", status = "RESOLVED")),
            disputes = listOf(EscrowDispute(id = "d1", caseNumber = "DSP-1", stage = "STAGE_4_ESCROW_REVIEW"))
        )

        val execPayload = AdminReportsEngine.buildReportPayload(AdminReportType.EXECUTIVE_SUMMARY, dataset)
        assertEquals(6, execPayload.kpis.size)
        assertEquals(8, execPayload.rows.size)
        assertEquals(7, execPayload.dailyPulse.size)

        val mattersPayload = AdminReportsEngine.buildReportPayload(AdminReportType.MATTERS_CASES, dataset)
        val csv = AdminReportsEngine.buildCsvExport(
            reportType = AdminReportType.MATTERS_CASES,
            filterSummary = "All Time",
            generatedBy = "admin@test.in",
            payload = mattersPayload
        )
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"'=SUM(A1)\""))
    }
}
