package com.example.core

import com.example.data.PaymentRecord

/**
 * Holds the active in-flight Razorpay Checkout session metadata so
 * MainActivity (PaymentResultWithDataListener) can route Razorpay's callback
 * cleanly back into HireAdvocateViewModel for server-side HMAC verification.
 *
 * Bound to callerUid, expectedAmountInr, and a strict 15-minute TTL so stale
 * callbacks or account switches can never cross-apply a payment.
 */
data class PendingRazorpaySession(
    val payment: PaymentRecord,
    val callerUid: String,
    val orderId: String,
    val expectedAmountInr: Long,
    val idempotencyKey: String,
    val workerUrl: String,
    val mode: String,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - createdAtMillis > SESSION_TTL_MS

    companion object {
        private const val SESSION_TTL_MS = 15 * 60 * 1000L
    }
}

object RazorpayCheckoutBridge {
    @Volatile
    private var activeSession: PendingRazorpaySession? = null

    fun beginSession(session: PendingRazorpaySession) {
        activeSession = session
    }

    fun consumeSession(): PendingRazorpaySession? {
        val current = activeSession
        activeSession = null
        return current
    }

    fun clear() {
        activeSession = null
    }
}
