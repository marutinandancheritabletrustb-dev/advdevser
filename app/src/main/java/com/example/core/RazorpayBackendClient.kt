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
    val mode: String
)

/**
 * Client for the Hire Advocate Cloudflare Worker Razorpay backend.
 *
 * Strictly zero secret keys exist in this class or inside the Android APK.
 * Every authenticated request attaches the caller's Firebase Auth ID Token
 * and talks only to an HTTPS worker URL configured by Super Admin.
 */
object RazorpayBackendClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun normalizeAndValidateBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return null
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return null
            val host = uri.host?.lowercase() ?: return null
            if (scheme != "https") return null
            if (host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" ||
                host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("169.254.")
            ) {
                return null
            }
            if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
            trimmed
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun getFirebaseIdToken(): String {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Please sign in to proceed with Razorpay checkout.")
        val tokenResult = user.getIdToken(false).await()
        return tokenResult.token?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Unable to fetch Firebase session token.")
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
                val body = res.body?.string().orEmpty()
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
        milestoneId: String?,
        idempotencyKey: String
    ): Result<RazorpayOrderResponse> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeAndValidateBaseUrl(rawBaseUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Razorpay Worker URL is not configured or invalid."))
            if (amountInr <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Invoice amount must be at least ₹1."))
            }
            val token = getFirebaseIdToken()
            val payload = JSONObject().apply {
                put("amountInr", amountInr)
                put("invoiceNumber", invoiceNumber.take(40))
                put("enquiryId", enquiryId.take(128))
                if (!milestoneId.isNullOrBlank()) put("milestoneId", milestoneId.take(128))
                put("idempotencyKey", idempotencyKey.take(80))
            }
            val req = Request.Builder()
                .url("$baseUrl/create-order")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
                if (!res.isSuccessful) {
                    val err = json.optString("error").ifBlank { "Order creation failed (HTTP ${res.code})" }
                    return@withContext Result.failure(IllegalStateException(err))
                }
                val orderId = json.optString("orderId")
                val keyId = json.optString("keyId")
                if (orderId.isBlank() || keyId.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Worker response missing orderId or keyId."))
                }
                Result.success(
                    RazorpayOrderResponse(
                        orderId = orderId,
                        keyId = keyId,
                        amountPaise = json.optLong("amountPaise", amountInr * 100L),
                        amountInr = json.optLong("amountInr", amountInr),
                        currency = json.optString("currency", "INR"),
                        receipt = json.optString("receipt", invoiceNumber),
                        mode = json.optString("mode", "test")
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
        expectedAmountInr: Long
    ): Result<RazorpayVerificationResponse> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeAndValidateBaseUrl(rawBaseUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Razorpay Worker URL is not configured."))
            val token = getFirebaseIdToken()
            val payload = JSONObject().apply {
                put("orderId", orderId)
                put("paymentId", paymentId)
                put("signature", signature)
                put("expectedAmountInr", expectedAmountInr)
            }
            val req = Request.Builder()
                .url("$baseUrl/verify-payment")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
                if (!res.isSuccessful || !json.optBoolean("verified", false)) {
                    val err = json.optString("error").ifBlank { "Payment verification failed (HTTP ${res.code})" }
                    return@withContext Result.failure(IllegalStateException(err))
                }
                Result.success(
                    RazorpayVerificationResponse(
                        verified = true,
                        orderId = json.optString("orderId", orderId),
                        paymentId = json.optString("paymentId", paymentId),
                        signature = json.optString("signature", signature),
                        status = json.optString("status", "captured"),
                        amountInr = json.optLong("amountInr", expectedAmountInr),
                        method = json.optString("method", "unknown"),
                        mode = json.optString("mode", "test")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Payment verification failed."))
        }
    }
}
