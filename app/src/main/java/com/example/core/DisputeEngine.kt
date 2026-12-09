package com.example.core

import com.example.data.DisputeStage
import com.example.data.EscrowDispute
import java.security.MessageDigest
import java.util.Locale

/**
 * Pure domain logic for Hire Advocate's legally corrected 4-Stage Privilege-Safe Escrow Dispute Center.
 *
 * Indian Legal Safeguards Built-In:
 * 1. BCI Rule 36: Strictly ₹0 arbitration / brokerage fee (zero % cut on advocate fees).
 * 2. BSA Section 132 (2023): Admin NEVER accesses private chats/case files; only party-submitted
 *    redacted non-privileged evidence entries are reviewed.
 * 3. Indian Contract Act s.28 / Advocates Act s.35 / Consumer Protection Act 2019:
 *    Stage 4 is a contractual escrow disbursement determination and explicitly preserves all
 *    statutory legal remedies before Bar Councils, Consumer Commissions, and Courts.
 * 4. Symmetric Court-Aware SLA: Equal 7-day Stage 1 response window for both Client & Advocate,
 *    plus a 1-time 3-day adjournment extension for court hearings, 5-day Stage 3 final evidence
 *    cutoff, and 24-hour cooling-off notice before final payout clearing.
 */
object DisputeEngine {

    const val ARBITRATION_FEE_INR = 0L
    const val STAGE_1_RESPONSE_DAYS = 7L
    const val COURT_ADJOURNMENT_DAYS = 3L
    const val STAGE_3_EVIDENCE_DAYS = 5L
    const val COOLING_OFF_HOURS = 24L

    const val STAGE_1_RESPONSE_MILLIS = STAGE_1_RESPONSE_DAYS * 24L * 60L * 60L * 1000L
    const val COURT_ADJOURNMENT_MILLIS = COURT_ADJOURNMENT_DAYS * 24L * 60L * 60L * 1000L
    const val STAGE_3_EVIDENCE_MILLIS = STAGE_3_EVIDENCE_DAYS * 24L * 60L * 60L * 1000L
    const val COOLING_OFF_MILLIS = COOLING_OFF_HOURS * 60L * 60L * 1000L

    const val BSA_PRIVILEGE_NOTICE =
        "BSA Section 132 Privilege Shield: Private client-advocate chats and Case Document Vault files remain strictly inaccessible to Super Admin. Submit ONLY non-privileged milestone proof (agreement hash, filing receipts, public court order numbers, or redacted factual summaries)."

    const val STATUTORY_NON_WAIVER_NOTICE =
        "Contractual Escrow Determination Only: This 4-stage process governs disbursement of platform-held Sandbox Escrow funds (₹0 platform fee per BCI Rule 36). Under Section 28 of the Indian Contract Act, nothing here restricts or waives statutory rights before State Bar Council Disciplinary Committees (Advocates Act, 1961 s.35), Consumer Commissions (CPA 2019), Civil Courts, or Arbitration under the Arbitration & Conciliation Act, 1996."

    const val BCI_MISCONDUCT_ROUTING_NOTE =
        "Reporting advocate professional ethics or malpractice? Platform Escrow Review only resolves milestone fee splits. Professional misconduct complaints belong with the respective State Bar Council (Advocates Act, 1961 s.35), while platform/privacy grievances go to our IT Rules & DPDP Grievance Officer."

    fun generateCaseNumber(): String {
        val code = (100000..999999).random()
        return "DSP-2026-$code"
    }

    fun generateCreditNoteNumber(): String {
        val code = (100000..999999).random()
        return "CN-DSP-$code"
    }

    fun computeSplit(totalInr: Long, clientRefundInr: Long): Pair<Long, Long> {
        val safeTotal = totalInr.coerceAtLeast(1L)
        val clampedRefund = clientRefundInr.coerceIn(0L, safeTotal)
        val advocateRelease = (safeTotal - clampedRefund).coerceAtLeast(0L)
        return clampedRefund to advocateRelease
    }

    /**
     * Pro-rata GST Credit Note breakdown returning (refundBaseInr, refundGstInr)
     * when a milestone payment with GST is partially or fully refunded.
     */
    fun computeRefundGstPreview(
        disputedTotalInr: Long,
        disputedGstInr: Long,
        clientRefundInr: Long
    ): Pair<Long, Long> {
        val safeTotal = disputedTotalInr.coerceAtLeast(1L)
        val clampedRefund = clientRefundInr.coerceIn(0L, safeTotal)
        if (clampedRefund <= 0L || disputedGstInr <= 0L) {
            return clampedRefund to 0L
        }
        val proRataGst = ((clampedRefund.toDouble() / safeTotal.toDouble()) * disputedGstInr.toDouble())
            .toLong()
            .coerceIn(0L, clampedRefund)
        val proRataBase = (clampedRefund - proRataGst).coerceAtLeast(0L)
        return proRataBase to proRataGst
    }

    fun computeDisputeSealHash(
        disputeId: String,
        paymentId: String,
        stage: String,
        clientRefundInr: Long,
        advocateReleaseInr: Long,
        actorUid: String,
        previousHash: String?,
        disputedTotalInr: Long = (clientRefundInr + advocateReleaseInr)
    ): String {
        val payload = listOf(
            "HIRE_ADVOCATE_DISPUTE_V1",
            disputeId,
            paymentId,
            stage,
            disputedTotalInr.toString(),
            clientRefundInr.toString(),
            advocateReleaseInr.toString(),
            actorUid,
            previousHash ?: "GENESIS"
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun formatCountdownLabel(deadlineMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
        if (deadlineMillis == null || deadlineMillis <= 0L) return "No active timer"
        val remaining = deadlineMillis - nowMillis
        if (remaining <= 0L) return "SLA Window Elapsed"
        val totalHours = remaining / (60L * 60L * 1000L)
        val days = totalHours / 24L
        val hours = totalHours % 24L
        return when {
            days > 0L -> "${days}d ${hours}h left"
            hours > 0L -> "${hours}h left"
            else -> "< 1h left"
        }
    }

    fun activeDeadlineMillis(dispute: EscrowDispute): Long {
        val stage = DisputeStage.fromWire(dispute.stage)
        return when (stage) {
            DisputeStage.STAGE_1_FILED, DisputeStage.STAGE_2_NEGOTIATION -> dispute.responseDeadlineMillis
            DisputeStage.STAGE_3_FINAL_EVIDENCE ->
                if (dispute.evidenceCutoffMillis > 0L) dispute.evidenceCutoffMillis else dispute.responseDeadlineMillis
            DisputeStage.RESOLVED_MUTUAL, DisputeStage.RESOLVED_ESCROW_ORDER -> dispute.coolingOffUntilMillis
            else -> 0L
        }
    }

    fun isCoolingOffActive(dispute: EscrowDispute, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return dispute.coolingOffUntilMillis > nowMillis
    }
}
