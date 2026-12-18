package com.example

import com.example.core.PaymentGatewayRegistry
import com.example.core.PaymentSecurityAuditor
import com.example.core.SandboxGatewayAdapter
import com.example.core.SecurityEngine
import com.example.data.EscrowDispute
import com.example.data.PaymentEnvironment
import com.example.data.PaymentGatewayProvider
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.ui.screens.AdminPaymentFilter
import com.example.ui.screens.AdminPaymentSort
import com.example.ui.screens.AdminPaymentsLogic
import com.example.ui.screens.SealVerificationState
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentSecurityAuditTest {

    private fun sealedPayment(
        id: String = "pay_1",
        enquiryId: String = "enq_1",
        invoice: String = "INV-100001",
        base: Long = 10_000L,
        applyGst18: Boolean = true,
        refunded: Long = 0L,
        status: PaymentStatus = PaymentStatus.ESCROW_FUNDED,
        actorUid: String = "uid_client_1",
        withGatewaySig: Boolean = false
    ): PaymentRecord {
        val gst = SecurityEngine.computeGstBreakdown(base, applyGst18)
        val hash = SecurityEngine.computePaymentLedgerHash(
            paymentId = id,
            enquiryId = enquiryId,
            milestoneId = "ms_1",
            totalAmountInr = gst.totalAmountInr,
            refundedAmountInr = refunded,
            status = status.wireValue,
            actorUid = actorUid,
            previousHash = "GENESIS"
        )
        val orderId = if (withGatewaySig) "ord_sbx_123" else null
        val txnId = if (withGatewaySig) "pay_sbx_UPI_ABC123" else null
        val sig = if (withGatewaySig) {
            SandboxGatewayAdapter(PaymentGatewayProvider.RAZORPAY)
                .let { adapter ->
                    val capture = adapter.authorizeAndCapture(
                        com.example.core.GatewayCaptureRequest(
                            orderId = orderId!!,
                            amountInr = gst.totalAmountInr,
                            paymentMethod = "SANDBOX_UPI",
                            idempotencyKey = "IDEM-TEST-1"
                        )
                    ) as com.example.core.GatewayCaptureResult.Captured
                    // Recompute matching order+txn via SecurityEngine canonical rule
                    capture
                }
        } else null

        val realTxnId = sig?.transactionId ?: txnId
        val realSig = sig?.signature

        return PaymentRecord(
            id = id,
            enquiryId = enquiryId,
            clientId = "uid_client_1",
            clientName = "Aarav Mehta",
            advocateId = "uid_adv_1",
            advocateName = "Adv. Meera Patel",
            invoiceNumber = invoice,
            amountInr = gst.totalAmountInr,
            baseAmountInr = gst.baseAmountInr,
            gstRatePercent = gst.gstRatePercent.toLong(),
            gstAmountInr = gst.gstAmountInr,
            totalAmountInr = gst.totalAmountInr,
            refundedAmountInr = refunded,
            milestoneId = "ms_1",
            description = "Consultation & Drafting Milestone",
            status = status.wireValue,
            gatewayProvider = if (withGatewaySig) PaymentGatewayProvider.RAZORPAY.wireValue else null,
            gatewayOrderId = orderId,
            gatewayTransactionId = realTxnId,
            gatewaySignature = realSig,
            sandboxMode = true,
            ledgerHash = hash,
            previousLedgerHash = "GENESIS",
            lastActorUid = actorUid,
            createdAt = Timestamp(1000L, 0),
            updatedAt = Timestamp(2000L, 0)
        )
    }

    private fun sealedWithdrawal(
        id: String = "wdr_1",
        amountInr: Long = 5_000L,
        feeInr: Long = 0L,
        netInr: Long = 5_000L,
        status: String = "SETTLED"
    ): PayoutWithdrawal {
        val hash = SecurityEngine.computeWithdrawalLedgerHash(
            withdrawalId = id,
            advocateId = "uid_adv_1",
            payoutMethodId = "pm_1",
            amountInr = amountInr,
            status = status,
            utrNumber = "UTR99887766",
            actorUid = "uid_admin_1",
            previousHash = "GENESIS"
        )
        return PayoutWithdrawal(
            id = id,
            advocateId = "uid_adv_1",
            advocateName = "Adv. Meera Patel",
            payoutMethodId = "pm_1",
            destinationLabel = "HDFC •••• 4421",
            amountInr = amountInr,
            platformFeeInr = feeInr,
            netPayoutInr = netInr,
            status = status,
            utrNumber = "UTR99887766",
            ledgerHash = hash,
            previousLedgerHash = "GENESIS",
            lastActorUid = "uid_admin_1"
        )
    }

    @Test
    fun gatewaySelfTestDiagnostics_passesEndToEndWithZeroRealCharge() {
        val report = PaymentGatewayRegistry.runSandboxDiagnostics(PaymentGatewayProvider.RAZORPAY.wireValue)
        assertTrue(report.allPassed)
        assertEquals(PaymentEnvironment.SANDBOX_TESTING, report.environment)
        assertEquals(PaymentGatewayProvider.RAZORPAY, report.provider)
        assertNotNull(report.orderId)
        assertNotNull(report.transactionId)
        assertNotNull(report.refundId)
        assertTrue(report.signatureVerified)
    }

    @Test
    fun futureLiveGatewayStub_strictlyBlocksLiveCharges() {
        val adapter = PaymentGatewayRegistry.resolve(
            PaymentEnvironment.LIVE_PRODUCTION.wireValue,
            PaymentGatewayProvider.CASHFREE.wireValue
        )
        assertEquals(PaymentEnvironment.LIVE_PRODUCTION, adapter.environment)
        assertFalse(adapter.verifyGatewaySignature("ord_1", "txn_1", "sig"))
        val capture = adapter.authorizeAndCapture(
            com.example.core.GatewayCaptureRequest("ord_1", 1000L, "SANDBOX_UPI", "IDEM-1")
        )
        assertTrue(capture is com.example.core.GatewayCaptureResult.Declined)
    }

    @Test
    fun paymentSecurityAuditor_verifiesValidPaymentsGatewaySigsAndWithdrawals() {
        val p1 = sealedPayment(id = "pay_1", invoice = "INV-1", withGatewaySig = true)
        val p2 = sealedPayment(
            id = "pay_2",
            invoice = "INV-2",
            base = 5000L,
            applyGst18 = false,
            refunded = 2000L,
            status = PaymentStatus.PARTIALLY_REFUNDED
        )
        val w1 = sealedWithdrawal(id = "wdr_1")

        val result = PaymentSecurityAuditor.auditLedger(listOf(p1, p2), listOf(w1))
        assertEquals(2, result.totalPaymentsChecked)
        assertEquals(2, result.verifiedPayments)
        assertEquals(0, result.tamperedPayments)
        assertEquals(1, result.gatewaySignedPayments)
        assertEquals(1, result.verifiedGatewaySignatures)
        assertEquals(0, result.failedGatewaySignatures)
        assertEquals(1, result.verifiedWithdrawals)
        assertTrue(result.flaggedIds.isEmpty())
    }

    @Test
    fun paymentSecurityAuditor_flagsTamperedGstHashGatewaySigAndWithdrawalFee() {
        val gstTampered = sealedPayment(id = "pay_gst", invoice = "INV-GST")
            .copy(gstAmountInr = 999L)
        val hashTampered = sealedPayment(id = "pay_hash", invoice = "INV-HASH")
            .copy(description = "Legit")
            .copy(ledgerHash = "0000badhash")
        val sigTampered = sealedPayment(id = "pay_sig", invoice = "INV-SIG", withGatewaySig = true)
            .copy(gatewaySignature = "tampered_sig")
        val wdrBadFee = sealedWithdrawal(id = "wdr_fee", amountInr = 4000L, feeInr = 100L, netInr = 3900L)

        val result = PaymentSecurityAuditor.auditLedger(
            listOf(gstTampered, hashTampered, sigTampered),
            listOf(wdrBadFee)
        )
        assertEquals(3, result.tamperedPayments)
        assertEquals(1, result.failedGatewaySignatures)
        assertEquals(1, result.tamperedWithdrawals)
        assertEquals(4, result.flaggedIds.size)
        assertTrue(result.flaggedIds.any { it.contains("INV-GST") })
        assertTrue(result.flaggedIds.any { it.contains("INV-HASH") })
        assertTrue(result.flaggedIds.any { it.contains("INV-SIG") })
        assertTrue(result.flaggedIds.any { it.contains("wdr_fee") })
    }

    @Test
    fun adminPaymentsLogic_validatesArbitrationAndBlocksInvalidRefunds() {
        val pendingPay = sealedPayment(
            id = "pay_pend",
            invoice = "INV-PEND",
            base = 2000L,
            applyGst18 = false,
            status = PaymentStatus.PENDING
        )
        assertEquals(
            listOf(PaymentStatus.PAID, PaymentStatus.RESOLVED),
            AdminPaymentsLogic.availableArbitrationStatuses(PaymentStatus.PENDING)
        )
        val unfundedRefund = AdminPaymentsLogic.validateArbitrationInput(
            payment = pendingPay,
            nextStatus = PaymentStatus.REFUNDED,
            partialRefundText = "",
            resolutionNote = "Test order"
        )
        assertFalse(unfundedRefund.valid)

        val disputedPay = sealedPayment(
            id = "pay_disp",
            invoice = "INV-DISP",
            base = 1000L,
            applyGst18 = true, // total = 1180
            status = PaymentStatus.DISPUTED
        )
        // Out-of-range split refund (100% of total = 1180 should be rejected for PARTIALLY_REFUNDED)
        val invalidSplit = AdminPaymentsLogic.validateArbitrationInput(
            payment = disputedPay,
            nextStatus = PaymentStatus.PARTIALLY_REFUNDED,
            partialRefundText = "1180",
            resolutionNote = "Full refund should not pass as split"
        )
        assertFalse(invalidSplit.valid)

        val shortNote = AdminPaymentsLogic.validateArbitrationInput(
            payment = disputedPay,
            nextStatus = PaymentStatus.PARTIALLY_REFUNDED,
            partialRefundText = "500",
            resolutionNote = "ok"
        )
        assertFalse(shortNote.valid)

        val validSplit = AdminPaymentsLogic.validateArbitrationInput(
            payment = disputedPay,
            nextStatus = PaymentStatus.PARTIALLY_REFUNDED,
            partialRefundText = "500",
            resolutionNote = "Settled 500 refund to client and 680 to advocate."
        )
        assertTrue(validSplit.valid)
        assertEquals(500L, validSplit.finalRefundInr)
        assertEquals(680L, validSplit.advocateShareInr)
        assertNull(validSplit.errorMessage)
    }

    @Test
    fun adminPaymentsLogic_filtersFlaggedOrdersIssuesFirst() {
        val cleanEscrow = sealedPayment(id = "pay_clean", invoice = "INV-CLEAN", status = PaymentStatus.ESCROW_FUNDED)
        val disputed = sealedPayment(id = "pay_disp", invoice = "INV-DISP", status = PaymentStatus.DISPUTED)
        val tampered = sealedPayment(id = "pay_bad", invoice = "INV-BAD", status = PaymentStatus.RELEASED)
            .copy(ledgerHash = "bad")
        val legacyUnsealed = PaymentRecord(
            id = "pay_old",
            invoiceNumber = "INV-OLD",
            amountInr = 1500L,
            clientName = "Rohan",
            advocateName = "Adv. Rao",
            description = "Legacy invoice",
            status = PaymentStatus.PAID.wireValue
        )

        val payments = listOf(cleanEscrow, disputed, tampered, legacyUnsealed)
        val disputes = listOf(
            EscrowDispute(id = "d1", paymentId = "pay_disp", caseNumber = "DSP-2026-001", stage = "STAGE_2_NEGOTIATION")
        )
        val summary = AdminPaymentsLogic.summarize(payments, emptyList(), disputes, nowMillis = 10_000L)
        assertEquals(4, summary.totalCount)
        assertEquals(1, summary.issuesCount)
        assertEquals(1, summary.escrowCount)
        assertEquals(2, summary.releasedCount) // tampered (RELEASED) + legacyUnsealed (PAID)
        assertEquals(2, summary.flaggedOrUnsealedCount) // tampered + legacyUnsealed
        assertEquals(1, summary.anomalyCount)
        assertEquals(1, summary.activeDisputesCount)

        val inspections = payments.map { AdminPaymentsLogic.inspectPayment(it, 10_000L) }
        val sortedAll = AdminPaymentsLogic.filterAndSort(
            inspections = inspections,
            disputesByPaymentId = disputes.groupBy { it.paymentId },
            filter = AdminPaymentFilter.ALL,
            sort = AdminPaymentSort.ISSUES_FIRST,
            query = ""
        )
        assertEquals(listOf("pay_bad", "pay_disp", "pay_clean", "pay_old"), sortedAll.map { it.payment.id })

        val byDisputeCase = AdminPaymentsLogic.filterAndSort(
            inspections = inspections,
            disputesByPaymentId = disputes.groupBy { it.paymentId },
            filter = AdminPaymentFilter.ALL,
            sort = AdminPaymentSort.NEWEST,
            query = "DSP-2026-001"
        )
        assertEquals(listOf("pay_disp"), byDisputeCase.map { it.payment.id })
        assertEquals(SealVerificationState.UNSEALED, AdminPaymentsLogic.inspectPayment(legacyUnsealed).sealState)
    }
}
