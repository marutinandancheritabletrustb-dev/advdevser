package com.example.core

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

data class RazorpayHealthStatus(
    val ok: Boolean,
    val configured: Boolean,
    val mode: String,
    val webhookConfigured: Boolean,
    val message: String
)

data class RazorpayOrderResponse(
    val orderId: String,
    val keyId: String,
    val amountPaise: Long,
    val amountInr: Long,
    val currency: String,
    val receipt: String,
    val paymentDocId: String,
    val enquiryId: String,
    val mode: String
)

data class RazorpayVerificationResponse(
    val verified: Boolean,
    val orderId: String,
    val paymentId: String,
    val signature: String,
    val status: String,
    val amountInr: Long,
    val method: String,
    val paymentDocId: String,
    val enquiryId: String,
    val mode: String
)

/**
 * Hardened client for the Hire Advocate Cloudflare Worker Razorpay backend.
 *
 * Strictly zero secret keys exist in this class or inside the Android APK.
 * Every authenticated request attaches the caller's Firebase Auth ID Token,
 * disables HTTP redirects to block redirect downgrade/internal-host attacks,
 * caps response size, and strictly validates Razorpay IDs, signatures, and mode parity.
 */
object RazorpayBackendClient {

    private const val MAX_RESPONSE_BYTES = 65_536
    private val orderIdRegex = Regex("^order_[A-Za-z0-9]+$")
    private val paymentIdRegex = Regex("^pay_[A-Za-z0-9]+$")
    private val keyIdRegex = Regex("^rzp_(test|live)_[A-Za-z0-9]+$")
    private val signatureHexRegex = Regex("^[a-fA-F0-9]{64}$")

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun normalizeAndValidateBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank() || trimmed.length > 240) return null
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return null
            val host = uri.host?.lowercase() ?: return null
            if (scheme != "https") return null
            if (uri.port != -1 && uri.port != 443) return null
            if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
            if (isBlockedHost(host)) return null
            if (!Regex("^[a-z0-9.-]+$").matches(host) || !host.contains('.')) return null
            trimmed
        } catch (_: Exception) {
            null
        }
    }

    private fun isBlockedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true
        if (host == "0.0.0.0" || host == "127.0.0.1" || host.startsWith("127.")) return true
        if (host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")) return true
        if (host.startsWith("[") || host.contains(":")) return true // block raw IPv6 literals
        val rfc1918 = Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")
        if (rfc1918.matches(host)) return true
        if (Regex("^\\d+$").matches(host)) return true // block decimal IP encodings
        return false
    }

    private suspend fun getFirebaseIdToken(): String {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Please sign in to proceed with Razorpay checkout.")
        val tokenResult = user.getIdToken(false).await()
        return tokenResult.token?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Unable to fetch Firebase session token.")
    }

    private fun readBoundedBody(res: okhttp3.Response): String {
        val source = res.body?.source() ?: return ""
        source.request((MAX_RESPONSE_BYTES + 1).toLong())
        if (source.buffer.size > MAX_RESPONSE_BYTES) {
            throw IllegalStateException("Worker response exceeded safe size limit.")
        }
        return source.buffer.readUtf8()
    }

    suspend fun checkHealth(rawBaseUrl: String): Result<RazorpayHealthStatus> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeAndValidateBaseUrl(rawBaseUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Worker URL must be a valid https:// address."))
            val req = Request.Builder()
                .url("$baseUrl/health")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = readBoundedBody(res)
                if (!res.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Worker returned HTTP ${res.code}"))
                }
                val json = JSONObject(body)
                val ok = json.optBoolean("ok", false)
                val configured = json.optBoolean("configured", false)
                val mode = json.optString("mode", "unconfigured")
                val webhookOk = json.optBoolean("webhookConfigured", false)
                val msg = when {
                    !ok -> "Worker responded with unexpected health payload."
                    !configured -> "Worker is reachable, but RAZORPAY_KEY_ID / RAZORPAY_KEY_SECRET are not set yet."
                    else -> "Connected! Mode: ${mode.uppercase()} • Webhook: ${if (webhookOk) "Configured" else "Optional (Off)"}"
                }
                Result.success(RazorpayHealthStatus(ok, configured, mode, webhookOk, msg))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to reach Cloudflare Worker."))
        }
    }

    suspend fun createOrder(
        rawBaseUrl: String,
        amountInr: Long,
        invoiceNumber: String,
        enquiryId: String,
        paymentDocId: String,
        milestoneId: String?,
        idempotencyKey: String
    ): Result<RazorpayOrderResponse> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeAndValidateBaseUrl(rawBaseUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Razorpay Worker URL is not configured or invalid."))
            if (amountInr !in 1L..60_000_000L) {
                return@withContext Result.failure(IllegalArgumentException("Invoice amount must be between ₹1 and ₹6,00,00,000."))
            }
            if (enquiryId.isBlank() || paymentDocId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Invoice metadata is incomplete."))
            }
            val token = getFirebaseIdToken()
            val payload = JSONObject().apply {
                put("amountInr", amountInr)
                put("invoiceNumber", invoiceNumber.take(40))
                put("enquiryId", enquiryId.take(128))
                put("paymentDocId", paymentDocId.take(128))
                if (!milestoneId.isNullOrBlank()) put("milestoneId", milestoneId.take(128))
                put("idempotencyKey", idempotencyKey.take(80))
            }
            val req = Request.Builder()
                .url("$baseUrl/create-order")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = readBoundedBody(res)
                val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
                if (!res.isSuccessful) {
                    val err = json.optString("error").ifBlank { "Order creation failed (HTTP ${res.code})" }
                    return@withContext Result.failure(IllegalStateException(err))
                }
                val orderId = json.optString("orderId").trim()
                val keyId = json.optString("keyId").trim()
                val mode = json.optString("mode", "").trim().lowercase()
                val returnedPaise = json.optLong("amountPaise", -1L)
                val returnedInr = json.optLong("amountInr", -1L)
                val currency = json.optString("currency", "")

                if (!orderIdRegex.matches(orderId) || !keyIdRegex.matches(keyId)) {
                    return@withContext Result.failure(IllegalStateException("Worker returned malformed Razorpay orderId or keyId."))
                }
                if ((mode == "test" && !keyId.startsWith("rzp_test_")) ||
                    (mode == "live" && !keyId.startsWith("rzp_live_")) ||
                    mode !in listOf("test", "live")
                ) {
                    return@withContext Result.failure(IllegalStateException("Worker key/mode mismatch detected."))
                }
                if (currency != "INR" || returnedInr != amountInr || returnedPaise != amountInr * 100L) {
                    return@withContext Result.failure(IllegalStateException("Order amount mismatch detected. Checkout cancelled for safety."))
                }

                Result.success(
                    RazorpayOrderResponse(
                        orderId = orderId,
                        keyId = keyId,
                        amountPaise = returnedPaise,
                        amountInr = returnedInr,
                        currency = currency,
                        receipt = json.optString("receipt", invoiceNumber),
                        paymentDocId = json.optString("paymentDocId", paymentDocId),
                        enquiryId = json.optString("enquiryId", enquiryId),
                        mode = mode
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to create Razorpay order."))
        }
    }

    suspend fun verifyPayment(
        rawBaseUrl: String,
        orderId: String,
        paymentId: String,
        signature: String,
        expectedAmountInr: Long,
        paymentDocId: String,
        enquiryId: String
    ): Result<RazorpayVerificationResponse> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeAndValidateBaseUrl(rawBaseUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Razorpay Worker URL is not configured."))
            if (!orderIdRegex.matches(orderId) || !paymentIdRegex.matches(paymentId) || !signatureHexRegex.matches(signature)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid Razorpay payment confirmation data."))
            }
            val token = getFirebaseIdToken()
            val payload = JSONObject().apply {
                put("orderId", orderId)
                put("paymentId", paymentId)
                put("signature", signature)
                put("expectedAmountInr", expectedAmountInr)
                put("paymentDocId", paymentDocId)
                put("enquiryId", enquiryId)
            }
            val req = Request.Builder()
                .url("$baseUrl/verify-payment")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = readBoundedBody(res)
                val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
                if (!res.isSuccessful || !json.optBoolean("verified", false)) {
                    val err = json.optString("error").ifBlank { "Payment verification failed (HTTP ${res.code})" }
                    return@withContext Result.failure(IllegalStateException(err))
                }
                val verifiedOrderId = json.optString("orderId", "")
                val verifiedPayId = json.optString("paymentId", "")
                val verifiedAmount = json.optLong("amountInr", -1L)
                val verifiedDocId = json.optString("paymentDocId", "")
                val verifiedEnqId = json.optString("enquiryId", "")
                if (verifiedOrderId != orderId || verifiedPayId != paymentId || verifiedAmount != expectedAmountInr) {
                    return@withContext Result.failure(IllegalStateException("Verified payment details did not match invoice."))
                }
                if (verifiedDocId.isNotBlank() && verifiedDocId != paymentDocId) {
                    return@withContext Result.failure(IllegalStateException("Verified payment belongs to a different invoice."))
                }
                if (verifiedEnqId.isNotBlank() && verifiedEnqId != enquiryId) {
                    return@withContext Result.failure(IllegalStateException("Verified payment belongs to a different legal matter."))
                }
                Result.success(
                    RazorpayVerificationResponse(
                        verified = true,
                        orderId = verifiedOrderId,
                        paymentId = verifiedPayId,
                        signature = json.optString("signature", signature),
                        status = json.optString("status", "captured"),
                        amountInr = verifiedAmount,
                        method = json.optString("method", "unknown"),
                        paymentDocId = verifiedDocId,
                        enquiryId = verifiedEnqId,
                        mode = json.optString("mode", "test")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Payment verification failed."))
        }
    }
}
