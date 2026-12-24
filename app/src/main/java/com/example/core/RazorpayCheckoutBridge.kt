package com.example.core

import com.example.data.PaymentRecord

/**
 * Holds the active in-flight Razorpay Checkout session metadata so
 * MainActivity (PaymentResultWithDataListener) can route Razorpay's callback
 * cleanly back into HireAdvocateViewModel for server-side HMAC verification.
 */
data class PendingRazorpaySession(
    val payment: PaymentRecord,
    val orderId: String,
    val idempotencyKey: String,
    val workerUrl: String,
    val mode: String
)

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
