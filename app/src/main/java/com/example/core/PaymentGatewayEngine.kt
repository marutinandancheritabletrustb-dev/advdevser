package com.example.core

import com.example.data.LedgerIntegrityAuditResult
import com.example.data.PaymentEnvironment
import com.example.data.PaymentGatewayProvider
import com.example.data.PaymentRecord
import com.example.data.PayoutWithdrawal
import com.example.data.SandboxCheckoutScenario
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

/**
 * Result of creating a gateway payment order (Step 1 of Pro Checkout).
 * Designed identically to Razorpay / Cashfree / PhonePe / Stripe order contracts
 * so plugging in a live backend gateway requires zero UI refactoring.
 */
data class GatewayOrderRequest(
    val invoiceNumber: String,
    val enquiryId: String,
    val milestoneId: String?,
    val clientId: String,
    val advocateId: String,
    val amountInr: Long,
    val paymentMethod: String,
    val idempotencyKey: String = PaymentGatewayRegistry.newIdempotencyKey()
)

data class GatewayOrderResponse(
    val orderId: String,
    val provider: PaymentGatewayProvider,
    val environment: PaymentEnvironment,
    val amountInr: Long,
    val currency: String = "INR",
    val idempotencyKey: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class GatewayCaptureRequest(
    val orderId: String,
    val amountInr: Long,
    val paymentMethod: String,
    val idempotencyKey: String,
    val payerHint: String = "",
    val sandboxScenario: SandboxCheckoutScenario = SandboxCheckoutScenario.INSTANT_SUCCESS
)

sealed class GatewayCaptureResult {
    data class Captured(
        val provider: PaymentGatewayProvider,
        val orderId: String,
        val transactionId: String,
        val paymentReference: String,
        val signature: String,
        val idempotencyKey: String,
        val sandboxMode: Boolean
    ) : GatewayCaptureResult()

    data class Declined(
        val errorCode: String,
        val userMessage: String,
        val retryable: Boolean = true
    ) : GatewayCaptureResult()
}

data class GatewayRefundResult(
    val refundId: String,
    val provider: PaymentGatewayProvider,
    val amountInr: Long,
    val sandboxMode: Boolean,
    val signature: String
)

/**
 * Clean, plug-and-play Payment Gateway Adapter contract.
 *
 * Currently routes strictly through [SandboxGatewayAdapter] (₹0 real money charged).
 * When real payment testing / production begins, implement a Cloud-Function-backed
 * adapter (Razorpay / Cashfree / PhonePe / Stripe) that obtains order_id & verifies
 * HMAC signatures server-side — never store live gateway secrets inside the APK.
 */
interface PaymentGatewayAdapter {
    val provider: PaymentGatewayProvider
    val environment: PaymentEnvironment

    fun createOrder(request: GatewayOrderRequest): Result<GatewayOrderResponse>
    fun authorizeAndCapture(request: GatewayCaptureRequest): GatewayCaptureResult
    fun initiateRefund(originalTransactionId: String, refundAmountInr: Long, reason: String): Result<GatewayRefundResult>
    fun verifyGatewaySignature(orderId: String, transactionId: String, providedSignature: String): Boolean
}

/**
 * Active Sandbox Testing Gateway (₹0 Real Charge).
 * Produces realistic order IDs, transaction IDs, idempotency keys, and deterministic
 * SHA-256 verification signatures so every flow, receipt, and audit check behaves
 * identically to a production Indian escrow gateway.
 */
class SandboxGatewayAdapter(
    override val provider: PaymentGatewayProvider = PaymentGatewayProvider.SANDBOX_SIMULATOR
) : PaymentGatewayAdapter {

    override val environment: PaymentEnvironment = PaymentEnvironment.SANDBOX_TESTING

    private val random = SecureRandom()

    private fun randomAlphaNum(length: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(length) {
            repeat(length) {
                append(chars[random.nextInt(chars.length)])
            }
        }
    }

    private fun computeSandboxSignature(orderId: String, transactionId: String): String {
        val canonical = "HIRE_ADVOCATE_SBX_SIG_V1|${provider.wireValue}|$orderId|$transactionId"
        return SecurityEngine.sha256Hex(canonical)
    }

    override fun createOrder(request: GatewayOrderRequest): Result<GatewayOrderResponse> {
        if (request.amountInr <= 0L) {
            return Result.failure(IllegalArgumentException("Order amount must be greater than ₹0."))
        }
        val prefix = when (provider) {
            PaymentGatewayProvider.RAZORPAY -> "ord_rzp_sbx"
            PaymentGatewayProvider.CASHFREE -> "ord_cf_sbx"
            PaymentGatewayProvider.PHONEPE_PG -> "ord_pp_sbx"
            PaymentGatewayProvider.STRIPE_INDIA -> "pi_stp_sbx"
            PaymentGatewayProvider.SANDBOX_SIMULATOR -> "ord_sbx"
        }
        val orderId = "${prefix}_${System.currentTimeMillis().toString(36).uppercase()}_${randomAlphaNum(6)}"
        return Result.success(
            GatewayOrderResponse(
                orderId = orderId,
                provider = provider,
                environment = environment,
                amountInr = request.amountInr,
                idempotencyKey = request.idempotencyKey
            )
        )
    }

    override fun authorizeAndCapture(request: GatewayCaptureRequest): GatewayCaptureResult {
        if (request.amountInr <= 0L) {
            return GatewayCaptureResult.Declined(
                errorCode = "INVALID_AMOUNT",
                userMessage = "Invalid escrow amount. Please check the invoice total.",
                retryable = false
            )
        }
        if (request.sandboxScenario == SandboxCheckoutScenario.BANK_DECLINED) {
            return GatewayCaptureResult.Declined(
                errorCode = "SBX_BANK_DECLINED",
                userMessage = "Sandbox Simulation: Issuing bank declined authorization (Insufficient balance / OTP timeout). No funds were charged. You may retry safely with the same idempotency key.",
                retryable = true
            )
        }

        val railTag = when (request.paymentMethod) {
            "SANDBOX_UPI" -> "UPI"
            "SANDBOX_CARD" -> "CARD"
            "SANDBOX_NETBANKING" -> "NB"
            else -> "ESC"
        }
        val txnId = "pay_sbx_${railTag}_${randomAlphaNum(10)}"
        val refPrefix = if (request.sandboxScenario == SandboxCheckoutScenario.OTP_3DS_SUCCESS) "SBX-3DS" else "SBX-$railTag"
        val cleanHint = request.payerHint.trim().take(24)
        val paymentRef = buildString {
            append("$refPrefix-${System.currentTimeMillis() % 100000000L}-${randomAlphaNum(4)}")
            if (cleanHint.isNotBlank()) append(" [$cleanHint]")
        }
        val signature = computeSandboxSignature(request.orderId, txnId)

        return GatewayCaptureResult.Captured(
            provider = provider,
            orderId = request.orderId,
            transactionId = txnId,
            paymentReference = paymentRef,
            signature = signature,
            idempotencyKey = request.idempotencyKey,
            sandboxMode = true
        )
    }

    override fun initiateRefund(
        originalTransactionId: String,
        refundAmountInr: Long,
        reason: String
    ): Result<GatewayRefundResult> {
        if (refundAmountInr <= 0L) {
            return Result.failure(IllegalArgumentException("Refund amount must be at least ₹1."))
        }
        val refundId = "rfnd_sbx_${randomAlphaNum(10)}"
        val signature = computeSandboxSignature(originalTransactionId.ifBlank { "LEGACY" }, refundId)
        return Result.success(
            GatewayRefundResult(
                refundId = refundId,
                provider = provider,
                amountInr = refundAmountInr,
                sandboxMode = true,
                signature = signature
            )
        )
    }

    override fun verifyGatewaySignature(orderId: String, transactionId: String, providedSignature: String): Boolean {
        if (orderId.isBlank() || transactionId.isBlank() || providedSignature.isBlank()) return false
        val expected = computeSandboxSignature(orderId, transactionId)
        return MessageDigest.isEqual(
            expected.lowercase().toByteArray(Charsets.UTF_8),
            providedSignature.lowercase().toByteArray(Charsets.UTF_8)
        )
    }
}

/**
 * Safety guard stub for future Live Payment Gateways (Razorpay / Cashfree / PhonePe / Stripe).
 * Strictly prevents any accidental live charge while real payment testing is not yet enabled,
 * and contains zero hardcoded credentials.
 */
class FutureLiveGatewayStub(
    override val provider: PaymentGatewayProvider
) : PaymentGatewayAdapter {

    override val environment: PaymentEnvironment = PaymentEnvironment.LIVE_PRODUCTION

    private fun lockedError(): IllegalStateException = IllegalStateException(
        "Live payment processing (${provider.displayName}) is locked during Testing Mode. " +
            "Connect your verified server-side gateway webhook & secret credentials before enabling LIVE_PRODUCTION."
    )

    override fun createOrder(request: GatewayOrderRequest): Result<GatewayOrderResponse> =
        Result.failure(lockedError())

    override fun authorizeAndCapture(request: GatewayCaptureRequest): GatewayCaptureResult =
        GatewayCaptureResult.Declined(
            errorCode = "LIVE_MODE_LOCKED",
            userMessage = lockedError().message ?: "Live payment gateway is locked.",
            retryable = false
        )

    override fun initiateRefund(originalTransactionId: String, refundAmountInr: Long, reason: String): Result<GatewayRefundResult> =
        Result.failure(lockedError())

    override fun verifyGatewaySignature(orderId: String, transactionId: String, providedSignature: String): Boolean = false
}

object PaymentGatewayRegistry {
    /**
     * Generates a unique idempotency key per checkout attempt so double-taps or network retries
     * never create duplicate escrow charges.
     */
    fun newIdempotencyKey(): String =
        "IDEM-${UUID.randomUUID().toString().replace("-", "").take(16).uppercase()}"

    /**
     * Resolves the active adapter.
     * In SANDBOX_TESTING mode, all providers route safely through [SandboxGatewayAdapter]
     * (charging ₹0 real money while tagging the selected future provider slot).
     */
    fun resolve(
        environmentWire: String?,
        providerWire: String?
    ): PaymentGatewayAdapter {
        val env = PaymentEnvironment.fromWire(environmentWire)
        val provider = PaymentGatewayProvider.fromWire(providerWire)
        return if (env == PaymentEnvironment.LIVE_PRODUCTION && provider != PaymentGatewayProvider.SANDBOX_SIMULATOR) {
            FutureLiveGatewayStub(provider)
        } else {
            SandboxGatewayAdapter(provider)
        }
    }
}

/**
 * Full-ledger cryptographic integrity auditor for Super Admin Payment & Security Console.
 * Independently recomputes SHA-256 ledger seals across every payment and withdrawal record.
 */
object PaymentSecurityAuditor {
    fun auditLedger(
        payments: List<PaymentRecord>,
        withdrawals: List<PayoutWithdrawal>
    ): LedgerIntegrityAuditResult {
        var verifiedPayments = 0
        var unsealedPayments = 0
        var tamperedPayments = 0
        val flagged = mutableListOf<String>()

        for (p in payments) {
            val mathOk = if (p.baseAmountInr != null && p.gstAmountInr != null && p.totalAmountInr != null) {
                (p.baseAmountInr + p.gstAmountInr == p.totalAmountInr) && (p.amountInr == p.totalAmountInr)
            } else true

            when {
                !mathOk -> {
                    tamperedPayments++
                    flagged.add("PAY:${p.invoiceNumber.ifBlank { p.id }} (GST/Total mismatch)")
                }
                p.ledgerHash.isNullOrBlank() || p.lastActorUid.isNullOrBlank() -> {
                    unsealedPayments++
                }
                p.verifyLedgerIntegrity() -> {
                    verifiedPayments++
                }
                else -> {
                    tamperedPayments++
                    flagged.add("PAY:${p.invoiceNumber.ifBlank { p.id }} (SHA-256 mismatch)")
                }
            }
        }

        var verifiedWithdrawals = 0
        for (w in withdrawals) {
            if (w.platformFeeInr != 0L || w.netPayoutInr != w.amountInr) {
                flagged.add("WDR:${w.id} (Fee/Net mismatch)")
            } else if (w.ledgerHash.isNullOrBlank() || w.lastActorUid.isNullOrBlank()) {
                // Legacy unsealed withdrawal
            } else if (w.verifyLedgerIntegrity()) {
                verifiedWithdrawals++
            } else {
                flagged.add("WDR:${w.id} (SHA-256 mismatch)")
            }
        }

        return LedgerIntegrityAuditResult(
            totalPaymentsChecked = payments.size,
            verifiedPayments = verifiedPayments,
            unsealedOrLegacyPayments = unsealedPayments,
            tamperedPayments = tamperedPayments,
            totalWithdrawalsChecked = withdrawals.size,
            verifiedWithdrawals = verifiedWithdrawals,
            flaggedIds = flagged,
            auditedAtMillis = System.currentTimeMillis()
        )
    }
}
