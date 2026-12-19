package com.example.core

/**
 * Scalability & Cloud Storage readiness helpers for 1 lakh+ (100,000+) users.
 *
 * Firestore documents have a strict 1 MiB ceiling and bill per document read.
 * This utility enforces safe query windows, inline payload budgets, and
 * URL-first media resolution so the app seamlessly adopts Firebase Cloud Storage
 * download URLs once enabled in the Firebase Console without breaking legacy records.
 */
object StorageScaleHelper {
    // Bounded real-time listener window limits (prevents O(N^2) read amplification)
    const val MARKET_PAGE_SIZE: Long = 30L
    const val MARKET_MAX_WINDOW: Long = 240L
    const val ADVOCATES_PAGE_SIZE: Long = 60L
    const val NOTIFICATIONS_LIMIT: Long = 60L
    const val ADMIN_NOTIFICATIONS_LIMIT: Long = 80L
    const val ENQUIRIES_LIMIT: Long = 80L
    const val CHAT_MESSAGES_LIMIT: Long = 120L
    const val CASE_DOCUMENTS_LIMIT: Long = 80L
    const val REVIEWS_LIMIT: Long = 150L
    const val PAYMENTS_LIMIT: Long = 100L
    const val MILESTONES_LIMIT: Long = 50L
    const val COMPLAINTS_LIMIT: Long = 50L
    const val PAYOUT_METHODS_LIMIT: Long = 20L
    const val WITHDRAWALS_LIMIT: Long = 100L
    const val DISPUTES_LIMIT: Long = 60L
    const val DISPUTE_ENTRIES_LIMIT: Long = 100L
    const val EMAIL_HISTORY_LIMIT: Long = 60L
    const val CASE_DIARY_LIMIT: Long = 250L
    const val ADMIN_LIST_LIMIT: Long = 200L
    const val ADMIN_AUDIT_LIMIT: Long = 200L

    // Hard Firestore payload guardrails (keeps every document well below 1 MiB)
    const val MAX_INLINE_BASE64_CHARS: Int = 700_000
    const val MAX_INLINE_PHOTO_URL_CHARS: Int = 140_000
    const val MAX_RAW_INLINE_FILE_BYTES: Long = 520_000L

    enum class MediaSourceType {
        REMOTE_HTTPS_URL,
        INLINE_DATA_URI,
        INLINE_BASE64,
        EMPTY
    }

    sealed class PayloadBudgetCheck {
        data object Ok : PayloadBudgetCheck()
        data class TooLarge(val message: String) : PayloadBudgetCheck()
    }

    fun classifyMediaSource(raw: String?): MediaSourceType {
        val value = raw?.trim().orEmpty()
        return when {
            value.isEmpty() -> MediaSourceType.EMPTY
            value.startsWith("https://", ignoreCase = true) -> MediaSourceType.REMOTE_HTTPS_URL
            value.startsWith("data:", ignoreCase = true) -> MediaSourceType.INLINE_DATA_URI
            else -> MediaSourceType.INLINE_BASE64
        }
    }

    fun checkInlineFileBudget(rawBytes: Long): PayloadBudgetCheck {
        return if (rawBytes <= 0L) {
            PayloadBudgetCheck.TooLarge("Selected file is empty.")
        } else if (rawBytes > MAX_RAW_INLINE_FILE_BYTES) {
            val kb = rawBytes / 1024L
            PayloadBudgetCheck.TooLarge(
                "File is ${kb} KB. Until Firebase Cloud Storage is enabled, keep uploads under 500 KB (compress image or PDF) to stay within Firestore's 1 MB document limit."
            )
        } else {
            PayloadBudgetCheck.Ok
        }
    }

    /**
     * Generates deterministic, security-rule-friendly Cloud Storage object paths
     * ready for migration from inline Firestore base64 fields.
     */
    fun buildStoragePath(
        folder: String,
        ownerOrParentId: String,
        documentId: String,
        fileName: String
    ): String {
        val safeFolder = folder.trim('/').lowercase().replace(Regex("[^a-z0-9/_-]"), "")
        val safeOwner = ownerOrParentId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "shared" }
        val safeDoc = documentId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "item" }
        val safeName = fileName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120).ifBlank { "file.bin" }
        return "$safeFolder/$safeOwner/${safeDoc}_$safeName"
    }

    val PRODUCTION_SCALE_CHECKLIST: List<String> = listOf(
        "Enable Firebase Cloud Storage in Firebase Console (Blaze plan recommended for 1L+ users) and store new KYC, chat, and case files at paths from buildStoragePath().",
        "Deploy firestore.indexes.json via Firebase CLI: firebase deploy --only firestore:indexes.",
        "Keep real-time listeners bounded with .limit(...) and paginate older records on demand.",
        "Schedule automatic Cloud Firestore exports to Cloud Storage for disaster recovery."
    )
}
