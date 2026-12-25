package com.example.core

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.util.Base64
import android.view.WindowManager
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PinHashRecord(
    val saltBase64: String,
    val hashBase64: String
)

data class GstBreakdown(
    val baseAmountInr: Long,
    val gstRatePercent: Int,
    val gstAmountInr: Long,
    val totalAmountInr: Long,
    val sacCode: String = "998211"
)

object SecurityEngine {
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    const val MAX_PIN_ATTEMPTS_SOFT = 5
    const val MAX_PIN_ATTEMPTS_HARD = 8
    const val LOCKOUT_SOFT_MS = 30_000L
    const val LOCKOUT_HARD_MS = 120_000L

    fun hashPin(pin: String): PinHashRecord {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val derived = deriveKey(pin, salt)
        return PinHashRecord(
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        )
    }

    fun verifyPin(pin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (pin.length !in 4..6 || saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            val actual = deriveKey(pin, salt)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun computeGstBreakdown(baseAmountInr: Long, applyGst18: Boolean): GstBreakdown {
        val safeBase = baseAmountInr.coerceAtLeast(0L)
        val rate = if (applyGst18) 18 else 0
        val gst = if (applyGst18) (safeBase * 18L) / 100L else 0L
        return GstBreakdown(
            baseAmountInr = safeBase,
            gstRatePercent = rate,
            gstAmountInr = gst,
            totalAmountInr = safeBase + gst
        )
    }

    fun computePaymentLedgerHash(
        paymentId: String,
        enquiryId: String,
        milestoneId: String?,
        totalAmountInr: Long,
        refundedAmountInr: Long,
        status: String,
        actorUid: String,
        previousHash: String?
    ): String {
        val canonical = listOf(
            "HIRE_ADVOCATE_LEDGER_V2",
            paymentId.trim(),
            enquiryId.trim(),
            milestoneId?.trim().orEmpty(),
            totalAmountInr.toString(),
            refundedAmountInr.toString(),
            status.trim().uppercase(),
            actorUid.trim(),
            previousHash?.trim().orEmpty().ifBlank { "GENESIS" }
        ).joinToString("|")
        return sha256Hex(canonical)
    }

    fun computeAgreementHash(
        enquiryId: String,
        clientId: String,
        advocateId: String,
        subject: String,
        totalFeeInr: Long,
        maxRevisions: Int
    ): String {
        val canonical = listOf(
            "HIRE_ADVOCATE_AGREEMENT_V1",
            enquiryId.trim(),
            clientId.trim(),
            advocateId.trim(),
            subject.trim(),
            totalFeeInr.toString(),
            maxRevisions.toString()
        ).joinToString("|")
        return sha256Hex(canonical)
    }

    fun computeWithdrawalLedgerHash(
        withdrawalId: String,
        advocateId: String,
        payoutMethodId: String,
        amountInr: Long,
        status: String,
        utrNumber: String?,
        actorUid: String,
        previousHash: String?
    ): String {
        val canonical = listOf(
            "HIRE_ADVOCATE_PAYOUT_V1",
            withdrawalId.trim(),
            advocateId.trim(),
            payoutMethodId.trim(),
            amountInr.toString(),
            status.trim().uppercase(),
            utrNumber?.trim().orEmpty(),
            actorUid.trim(),
            previousHash?.trim().orEmpty().ifBlank { "GENESIS" }
        ).joinToString("|")
        return sha256Hex(canonical)
    }

    /**
     * Tamper-evident SHA-256 hash chain for Admin Personal Wallet & Treasury Ledger entries.
     */
    fun computeAdminWalletLedgerHash(
        entryId: String,
        entryType: String,
        direction: String,
        amountInr: Long,
        feeCategory: String?,
        bankAccountId: String?,
        referenceUtr: String?,
        status: String,
        actorUid: String,
        previousHash: String?
    ): String {
        val canonical = listOf(
            "HIRE_ADVOCATE_ADMIN_WALLET_V1",
            entryId.trim(),
            entryType.trim().uppercase(),
            direction.trim().uppercase(),
            amountInr.toString(),
            feeCategory.orEmpty().trim().uppercase(),
            bankAccountId.orEmpty().trim(),
            referenceUtr.orEmpty().trim(),
            status.trim().uppercase(),
            actorUid.trim(),
            previousHash?.trim().orEmpty().ifBlank { "GENESIS" }
        ).joinToString("|")
        return sha256Hex(canonical)
    }

    /**
     * One-way SHA-256 fingerprint of a normalized Bank Account (IFSC + digits) or UPI ID.
     * Detects duplicate fraud registrations across accounts without ever storing raw account numbers.
     */
    fun computePayoutMethodFingerprint(
        methodType: String,
        ifscCode: String? = null,
        rawAccountNumber: String? = null,
        upiId: String? = null
    ): String {
        val normType = methodType.trim().uppercase()
        val canonical = if (normType == "UPI") {
            "UPI|${upiId.orEmpty().trim().lowercase()}"
        } else {
            val cleanIfsc = ifscCode.orEmpty().trim().uppercase()
            val cleanDigits = rawAccountNumber.orEmpty().filter { it.isDigit() }
            "BANK|$cleanIfsc|$cleanDigits"
        }
        return sha256Hex(canonical)
    }

    /**
     * Tamper-evident SHA-256 seal covering ownership, masked details, and verification status.
     */
    fun computePayoutMethodSeal(
        methodId: String,
        ownerUid: String,
        ownerRole: String,
        methodType: String,
        accountHolderName: String,
        bankName: String?,
        accountNumberMasked: String?,
        accountNumberLast4: String?,
        ifscCode: String?,
        accountType: String?,
        upiId: String?,
        accountFingerprint: String?,
        verificationStatus: String,
        verifiedByAdmin: Boolean,
        actorUid: String?
    ): String {
        val canonical = listOf(
            methodId.trim(),
            ownerUid.trim(),
            ownerRole.trim().uppercase().ifBlank { "ADVOCATE" },
            methodType.trim().uppercase(),
            accountHolderName.trim().lowercase(),
            bankName.orEmpty().trim().lowercase(),
            accountNumberMasked.orEmpty().trim().uppercase(),
            accountNumberLast4.orEmpty().trim(),
            ifscCode.orEmpty().trim().uppercase(),
            accountType.orEmpty().trim().uppercase(),
            upiId.orEmpty().trim().lowercase(),
            accountFingerprint.orEmpty().trim().lowercase(),
            verificationStatus.trim().uppercase().ifBlank { "PENDING" },
            verifiedByAdmin.toString(),
            actorUid.orEmpty().trim()
        ).joinToString("|")
        return sha256Hex(canonical)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (byte in digest) {
            sb.append(String.format("%02x", byte))
        }
        return sb.toString()
    }

    fun shortHash(fullHash: String?): String {
        if (fullHash.isNullOrBlank()) return "UNSEALED"
        return if (fullHash.length <= 16) fullHash.uppercase()
        else "${fullHash.take(8).uppercase()}…${fullHash.takeLast(8).uppercase()}"
    }

    fun applyScreenshotProtection(activity: Activity?, enabled: Boolean) {
        val window = activity?.window ?: return
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun isBiometricOrDeviceLockAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val manager = context.getSystemService(BiometricManager::class.java) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            }
        } catch (_: Exception) {
            false
        }
    }

    fun launchBiometricPrompt(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Biometric prompt requires Android 9 or higher. Use your App PIN instead.")
            return
        }
        try {
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            } else {
                builder.setNegativeButton("Use PIN", context.mainExecutor) { _, _ ->
                    onError("Switched to PIN")
                }
            }

            val prompt = builder.build()
            val cancellationSignal = CancellationSignal()
            prompt.authenticate(
                cancellationSignal,
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString() ?: "Authentication cancelled")
                    }

                    override fun onAuthenticationFailed() {
                        // System prompt keeps listening until cancelled or succeeded
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unable to launch biometric prompt")
        }
    }
}
