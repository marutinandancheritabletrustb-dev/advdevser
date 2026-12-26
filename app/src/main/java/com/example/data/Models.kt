package com.example.data

import androidx.annotation.Keep
import com.example.core.SecurityEngine
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val wireValue: String) {
    CLIENT("CLIENT"),
    ADVOCATE("ADVOCATE"),
    AGENT("AGENT");

    companion object {
        fun fromWire(raw: String?): UserRole =
            entries.firstOrNull { it.wireValue == raw } ?: CLIENT
    }
}

enum class EnquiryStatus(val wireValue: String, val label: String, val stepIndex: Int) {
    SUBMITTED("SUBMITTED", "Enquiry Submitted", 0),
    UNDER_REVIEW("UNDER_REVIEW", "Under Review", 1),
    MATCHING("MATCHING", "Professional Matching", 2),
    RESPONSE_RECEIVED("RESPONSE_RECEIVED", "Proposal Received", 3),
    DISCUSSION("DISCUSSION", "Scope & Terms", 4),
    CONFIRMED("CONFIRMED", "Agreement Signed", 5),
    IN_PROGRESS("IN_PROGRESS", "Milestones Active", 6),
    COMPLETED("COMPLETED", "Completed", 7),
    CLOSED("CLOSED", "Closed", 7);

    fun terminal(): Boolean = this == COMPLETED || this == CLOSED

    companion object {
        fun fromWire(raw: String?): EnquiryStatus =
            entries.firstOrNull { it.wireValue == raw } ?: SUBMITTED
    }
}

enum class AgreementStatus(val wireValue: String, val label: String) {
    DRAFT("DRAFT", "Draft Agreement"),
    ADVOCATE_SIGNED("ADVOCATE_SIGNED", "Signed by Advocate"),
    CLIENT_SIGNED("CLIENT_SIGNED", "Signed by Client"),
    DUAL_SIGNED("DUAL_SIGNED", "Dual-Signed & Sealed");

    companion object {
        fun fromWire(raw: String?): AgreementStatus =
            entries.firstOrNull { it.wireValue == raw } ?: DRAFT
    }
}

enum class MilestoneStatus(val wireValue: String, val label: String) {
    PROPOSED("PROPOSED", "Proposed"),
    ESCROW_FUNDED("ESCROW_FUNDED", "Escrow Funded"),
    IN_PROGRESS("IN_PROGRESS", "In Progress"),
    DELIVERED("DELIVERED", "Deliverable Ready"),
    REVISION_REQUESTED("REVISION_REQUESTED", "Revision Requested"),
    APPROVED("APPROVED", "Approved & Released"),
    DISPUTED("DISPUTED", "In Dispute"),
    REFUNDED("REFUNDED", "Refunded");

    companion object {
        fun fromWire(raw: String?): MilestoneStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PROPOSED
    }
}

enum class VerificationStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Pending Review"),
    VERIFIED("VERIFIED", "Credentials Checked"),
    REJECTED("REJECTED", "Needs Revision");

    companion object {
        fun fromWire(raw: String?): VerificationStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

enum class PaymentStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Awaiting Funding"),
    ESCROW_FUNDED("ESCROW_FUNDED", "Held in Escrow Vault"),
    RELEASED("RELEASED", "Released to Advocate"),
    PAID("PAID", "Paid (Direct)"),
    PARTIALLY_REFUNDED("PARTIALLY_REFUNDED", "Partially Refunded"),
    DISPUTED("DISPUTED", "Escrow Disputed"),
    REFUND_REQUESTED("REFUND_REQUESTED", "Refund Requested"),
    REFUNDED("REFUNDED", "Refunded to Client"),
    RESOLVED("RESOLVED", "Arbitrated & Resolved");

    fun isTerminal(): Boolean = this == REFUNDED || this == RESOLVED

    companion object {
        fun fromWire(raw: String?): PaymentStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

enum class SandboxPaymentMethod(val wireValue: String, val label: String, val subtitle: String) {
    SANDBOX_UPI("SANDBOX_UPI", "Test UPI (Instant)", "Simulated VPA: testclient@okaxis • ₹0 real charge"),
    SANDBOX_CARD("SANDBOX_CARD", "Test Corporate Card", "Simulated Visa •••• 4242 • ₹0 real charge"),
    SANDBOX_NETBANKING("SANDBOX_NETBANKING", "Test NetBanking / NEFT", "Simulated IMPS/NEFT Vault • ₹0 real charge"),
    SANDBOX_ESCROW_REFUND("SANDBOX_ESCROW_REFUND", "Escrow Refund Credit Note", "Advocate -> Client Test Reversal"),
    MANUAL_REFERENCE("MANUAL_REFERENCE", "Direct Chamber Receipt", "Offline UTR / Cheque Reference");

    companion object {
        fun fromWire(raw: String?): SandboxPaymentMethod =
            entries.firstOrNull { it.wireValue == raw } ?: SANDBOX_UPI
    }
}

enum class ComplaintStatus(val wireValue: String, val label: String) {
    OPEN("OPEN", "Open"),
    INVESTIGATING("INVESTIGATING", "Investigating"),
    RESOLVED("RESOLVED", "Resolved"),
    DISMISSED("DISMISSED", "Dismissed");

    companion object {
        fun fromWire(raw: String?): ComplaintStatus =
            entries.firstOrNull { it.wireValue == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String? = null,
    val role: String = "CLIENT",
    val accountStatus: String = "ACTIVE",
    val preferredLanguage: String = "EN",
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val agencyName: String? = null,
    val agentLicenseNote: String? = null,
    val consentAccepted: Boolean = true,
    val photoUrl: String? = null,
    val blockedUserIds: List<String> = emptyList(),
    val favoriteAdvocateIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdvocateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val photoUrl: String? = null,
    val chamberLogoUrl: String? = null,
    val enrollmentNumber: String = "",
    val enrollmentDate: String = "",
    val stateBarCouncil: String = "",
    val barAssociation: String? = null,
    val qualifications: String = "",
    val professionalQualifications: String? = null,
    val practiceAreas: List<String> = emptyList(),
    val courts: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val officeAddress: String = "",
    val chamberAddress: String? = null,
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val pinCode: String = "",
    val latitude: Double = 21.1702,
    val longitude: Double = 72.8311,
    val workingLocations: List<String> = emptyList(),
    val availabilityStatus: String = "AVAILABLE",
    val workingHours: String? = null,
    val professionalContact: String? = null,
    val yearsOfPractice: Long = 0L,
    val bioSummary: String? = null,
    val verificationStatus: String = "PENDING",
    val verificationNote: String? = null,
    val listedPublicly: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VerificationDocument(
    @DocumentId val id: String = "",
    val advocateId: String = "",
    val documentTitle: String = "",
    val documentType: String = "ENROLLMENT_CERTIFICATE",
    val fileName: String = "",
    val enrollmentReference: String? = null,
    val mimeType: String? = null,
    val attachmentType: String? = null,
    val fileSizeBytes: Long? = null,
    val base64Data: String? = null,
    val reviewStatus: String = "SUBMITTED",
    val reviewerNote: String? = null,
    val revisionReasons: List<String> = emptyList(),
    val revisionCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isApproved: Boolean
        get() = reviewStatus.equals("APPROVED", ignoreCase = true)

    val isRevisionRequested: Boolean
        get() = reviewStatus.equals("REVISION_REQUESTED", ignoreCase = true)

    val isRejected: Boolean
        get() = reviewStatus.equals("REJECTED", ignoreCase = true)

    val canAdvocateModify: Boolean
        get() = !isApproved

    val hasFileContent: Boolean
        get() = !base64Data.isNullOrBlank()

    val resolvedAttachmentType: String
        get() = attachmentType?.uppercase()?.takeIf { it.isNotBlank() }
            ?: if (
                mimeType?.startsWith("image/", ignoreCase = true) == true ||
                fileName.endsWith(".jpg", true) ||
                fileName.endsWith(".jpeg", true) ||
                fileName.endsWith(".png", true) ||
                fileName.endsWith(".webp", true)
            ) "IMAGE" else "PDF"

    val statusDisplayLabel: String
        get() = when (reviewStatus.uppercase()) {
            "APPROVED", "VERIFIED" -> "Approved"
            "REVISION_REQUESTED" -> "Needs Update"
            "REJECTED" -> "Rejected"
            else -> "Under Review"
        }

    val documentTypeLabel: String
        get() = when (documentType.uppercase()) {
            "ENROLLMENT_CERTIFICATE" -> "Enrollment Certificate"
            "BAR_ID" -> "Bar Council ID"
            "DEGREE_CERTIFICATE" -> "Law Degree"
            else -> "Other Document"
        }
}

val VERIFICATION_DOC_TYPE_OPTIONS: List<Pair<String, String>> = listOf(
    "ENROLLMENT_CERTIFICATE" to "Enrollment Cert",
    "BAR_ID" to "Bar ID Card",
    "DEGREE_CERTIFICATE" to "Law Degree",
    "OTHER" to "Other"
)

val VERIFICATION_REVISION_REASON_OPTIONS: List<String> = listOf(
    "Blurry / Low Quality",
    "Number Unreadable",
    "Wrong Document",
    "Cropped / Incomplete",
    "Name Mismatch",
    "Expired / Outdated"
)

@Keep
@IgnoreExtraProperties
data class LegalEnquiry(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientPhotoUrl: String? = null,
    val advocateId: String = "",
    val advocateName: String = "",
    val advocatePhotoUrl: String? = null,
    val agentId: String? = null,
    val agentName: String? = null,
    val subject: String = "",
    val practiceArea: String = "",
    val description: String = "",
    val state: String = "",
    val district: String = "",
    val courtName: String? = null,
    val cnrNumber: String? = null,
    val stateCourtCode: String? = null,
    val sciCategoryCode: String? = null,
    @get:PropertyName("isPil")
    @PropertyName("isPil")
    val isPil: Boolean? = null,
    val nextHearingDate: String? = null,
    val nextHearingStage: String? = null,
    val nextHearingItemNo: String? = null,
    val conflictParty: String? = null,
    val preferredChannel: String = "IN_APP_CHAT",
    val attachmentNames: List<String> = emptyList(),
    val status: String = "SUBMITTED",
    val advocateResponse: String? = null,
    val milestoneSummary: String? = null,
    val feeEstimateInr: Long? = null,
    val agreementStatus: String? = null,
    val agreementTerms: String? = null,
    val agreementHash: String? = null,
    val agreementLogoUrl: String? = null,
    val includeAdvocateLogo: Boolean? = null,
    val maxRevisions: Long? = null,
    val advocateSignedAt: Timestamp? = null,
    val clientSignedAt: Timestamp? = null,
    val blockedByUids: List<String> = emptyList(),
    val consentDeclared: Boolean = true,
    val participantUids: List<String> = emptyList(),
    val sourceRequirementId: String? = null,
    val sourceBidId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EngagementMilestone(
    @DocumentId val id: String = "",
    val enquiryId: String = "",
    val clientId: String = "",
    val advocateId: String = "",
    val orderIndex: Long = 1L,
    val title: String = "",
    val scopeDescription: String = "",
    val amountInr: Long = 0L,
    val dueLabel: String? = null,
    val status: String = "PROPOSED",
    val deliverableNote: String? = null,
    val deliverableFileName: String? = null,
    val revisionsUsed: Long = 0L,
    val maxRevisions: Long = 2L,
    val revisionFeedback: String? = null,
    val paymentId: String? = null,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class DocumentCategory(val wireValue: String, val label: String) {
    PLEADING("PLEADING", "Pleading / Draft"),
    EVIDENCE("EVIDENCE", "Evidence / Exhibit"),
    COURT_ORDER("COURT_ORDER", "Court Order / Notice"),
    ID_PROOF("ID_PROOF", "ID / Vakalatnama"),
    CONTRACT("CONTRACT", "Agreement / Deed"),
    OTHER("OTHER", "Other Document");

    companion object {
        fun fromWire(raw: String?): DocumentCategory =
            entries.firstOrNull { it.wireValue == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class CaseDocument(
    @DocumentId val id: String = "",
    val enquiryId: String = "",
    val uploaderId: String = "",
    val uploaderName: String = "",
    val uploaderRole: String = "CLIENT",
    val uploaderPhotoUrl: String? = null,
    val title: String = "",
    val category: String = "OTHER",
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val fileType: String = "DOC",
    val sizeBytes: Long = 0L,
    val fileData: String = "",
    val notes: String? = null,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val enquiryId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "CLIENT",
    val senderPhotoUrl: String? = null,
    val body: String = "",
    val attachmentName: String? = null,
    val attachmentType: String = "NONE",
    val attachmentMimeType: String? = null,
    val attachmentData: String? = null,
    val attachmentSizeBytes: Long? = null,
    val readByRecipient: Boolean = false,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdvocateReview(
    @DocumentId val id: String = "",
    val enquiryId: String = "",
    val advocateId: String = "",
    val advocateName: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientPhotoUrl: String? = null,
    val practiceArea: String = "",
    val rating: Long = 5L,
    val comment: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val enquiryId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val advocateId: String = "",
    val advocateName: String = "",
    val invoiceNumber: String = "",
    val amountInr: Long = 0L,
    val description: String = "",
    val status: String = "PENDING",
    val milestoneId: String? = null,
    val milestoneTitle: String? = null,
    val direction: String? = "CLIENT_TO_ADVOCATE",
    val baseAmountInr: Long? = null,
    val gstRatePercent: Long? = null,
    val gstAmountInr: Long? = null,
    val totalAmountInr: Long? = null,
    val refundedAmountInr: Long? = null,
    val refundReason: String? = null,
    val creditNoteNumber: String? = null,
    val paymentMethod: String? = null,
    val sandboxMode: Boolean? = true,
    val ledgerHash: String? = null,
    val previousLedgerHash: String? = null,
    val lastActorUid: String? = null,
    val escrowFundedAt: Timestamp? = null,
    val releasedAt: Timestamp? = null,
    val refundedAt: Timestamp? = null,
    val paymentReference: String? = null,
    val gatewayProvider: String? = null,
    val gatewayOrderId: String? = null,
    val gatewayTransactionId: String? = null,
    val gatewaySignature: String? = null,
    val idempotencyKey: String? = null,
    val issueNote: String? = null,
    val adminResolutionNote: String? = null,
    val clearingReleasedEarly: Boolean? = null,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveBaseInr: Long get() = baseAmountInr ?: amountInr
    val effectiveGstInr: Long get() = gstAmountInr ?: 0L
    val effectiveTotalInr: Long get() = totalAmountInr ?: amountInr
    val effectiveRefundedInr: Long get() = refundedAmountInr ?: 0L
    val netReleasedInr: Long get() = (effectiveTotalInr - effectiveRefundedInr).coerceAtLeast(0L)
    val isSplitSettlement: Boolean
        get() = direction == "SPLIT_SETTLEMENT" ||
            (PaymentStatus.fromWire(status) == PaymentStatus.PARTIALLY_REFUNDED &&
                effectiveRefundedInr in 1L until effectiveTotalInr)
    val refundedBaseInr: Long
        get() = when {
            effectiveRefundedInr <= 0L || effectiveTotalInr <= 0L -> 0L
            effectiveRefundedInr >= effectiveTotalInr -> effectiveBaseInr
            effectiveGstInr <= 0L -> effectiveRefundedInr.coerceAtMost(effectiveBaseInr)
            else -> ((effectiveRefundedInr * effectiveBaseInr) / effectiveTotalInr).coerceIn(0L, effectiveBaseInr)
        }
    val refundedGstInr: Long
        get() = (effectiveRefundedInr - refundedBaseInr).coerceAtLeast(0L)

    fun verifyLedgerIntegrity(): Boolean {
        val recorded = ledgerHash ?: return false
        val actor = lastActorUid ?: return false
        val expected = SecurityEngine.computePaymentLedgerHash(
            paymentId = id,
            enquiryId = enquiryId,
            milestoneId = milestoneId,
            totalAmountInr = effectiveTotalInr,
            refundedAmountInr = effectiveRefundedInr,
            status = status,
            actorUid = actor,
            previousHash = previousLedgerHash
        )
        return recorded.equals(expected, ignoreCase = true)
    }
}

enum class GrievanceTrack(
    val wireValue: String,
    val label: String,
    val ackSla: String,
    val resolutionSla: String
) {
    CLIENT_COMPLAINT(
        wireValue = "CLIENT_COMPLAINT",
        label = "Client Complaint",
        ackSla = "24–48 Hours",
        resolutionSla = "7 Days (IT Rules) / 30 Days (Consumer)"
    ),
    ADVOCATE_COMPLAINT(
        wireValue = "ADVOCATE_COMPLAINT",
        label = "Advocate Complaint",
        ackSla = "24 Hours",
        resolutionSla = "7 Days (IT Rules 2026)"
    ),
    DATA_PRIVACY_SECURITY(
        wireValue = "DATA_PRIVACY_SECURITY",
        label = "Data Privacy / Security (DPDP & CERT-In)",
        ackSla = "Within 24 Hours (6-Hr CERT-In Triage)",
        resolutionSla = "7 Days (DPDP / IT Rules)"
    );

    companion object {
        fun fromWire(raw: String?): GrievanceTrack =
            entries.firstOrNull { it.wireValue == raw } ?: CLIENT_COMPLAINT
    }
}

@Keep
@IgnoreExtraProperties
data class ComplaintRecord(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val grievanceTrack: String? = "CLIENT_COMPLAINT",
    val category: String = "OTHER",
    val description: String = "",
    val status: String = "OPEN",
    val assignedOfficer: String? = null,
    val slaAcknowledgementTarget: String? = null,
    val slaResolutionTarget: String? = null,
    val actionTaken: String? = null,
    val adminNote: String? = null,
    val acknowledgedAt: Timestamp? = null,
    val resolvedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConsentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val policyVersion: String = "v2026.12-IN",
    val consentScope: String = "CORE_PLATFORM_AND_DPDP",
    val status: String = "ACCEPTED",
    val languageCode: String = "EN",
    @ServerTimestamp val acceptedAt: Timestamp? = null,
    val withdrawnAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val actorRole: String = "CLIENT",
    val action: String = "",
    val category: String = "AUTH",
    val severity: String = "INFO",
    val targetId: String? = null,
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformComplianceConfig(
    @DocumentId val id: String = "",
    val marketplaceProposalsEnabled: Boolean = true,
    val paymentsModuleEnabled: Boolean = true,
    val paidRankingEnabled: Boolean = false,
    val publicRatingsEnabled: Boolean = false,
    val agentCommissionEnabled: Boolean = false,
    val advocatePhotosPublic: Boolean = false,
    val paymentEnvironment: String = "SANDBOX_TESTING",
    val paymentGatewayProvider: String = "SANDBOX_SIMULATOR",
    val razorpayWorkerUrl: String = "",
    val requirePaymentPinForAll: Boolean = true,
    val complianceNotice: String = "Operates strictly as a BCI Rule 36 compliant factual information, milestone collaboration, and sandbox fee tracking platform. No solicitation, advertising, paid ranking, or real money payment processing during testing.",
    val caseMarketEnabled: Boolean = true,
    val requireVerifiedAdvocateToBid: Boolean = true,
    val sealedBidsEnabled: Boolean = true,
    val revealBidderContactBeforeAward: Boolean = true,
    val maxOpenRequirementsPerClient: Long = 10L,
    val maxActiveBidsPerAdvocate: Long = 25L,
    val caseMarketPostingFeeInr: Long = 0L,
    val caseMarketBidFeeInr: Long = 0L,
    val caseMarketSealedBidFeeInr: Long = 0L,
    val caseMarketPlatformFeePercent: Double = 0.0,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasAnyCaseMarketFee: Boolean
        get() = caseMarketPostingFeeInr > 0L ||
            caseMarketBidFeeInr > 0L ||
            caseMarketSealedBidFeeInr > 0L ||
            caseMarketPlatformFeePercent > 0.0
}

enum class NotificationCategory(val wireValue: String, val label: String) {
    PAYMENT("PAYMENT", "Payments & Escrow"),
    DISPUTE("DISPUTE", "Escrow Disputes"),
    MILESTONE("MILESTONE", "Milestones"),
    AGREEMENT("AGREEMENT", "Digital Agreement"),
    ENQUIRY("ENQUIRY", "Legal Matters"),
    CASE_MARKET("CASE_MARKET", "Case Market & Bids"),
    CHAT("CHAT", "Messages"),
    DOCUMENT("DOCUMENT", "Case Docs"),
    VERIFICATION("VERIFICATION", "Verification"),
    GRIEVANCE("GRIEVANCE", "Grievance Desk"),
    ACCOUNT("ACCOUNT", "Account & Security");

    companion object {
        fun fromWire(raw: String?): NotificationCategory =
            entries.firstOrNull { it.wireValue == raw } ?: ENQUIRY
    }
}

const val ADMIN_NOTIFICATION_RECIPIENT = "ADMIN_BROADCAST"

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val recipientRole: String = "CLIENT",
    val senderId: String = "",
    val senderName: String = "",
    val category: String = "ENQUIRY",
    val title: String = "",
    val body: String = "",
    val enquiryId: String? = null,
    val paymentId: String? = null,
    val complaintId: String? = null,
    val requirementId: String? = null,
    val bidId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val readAt: Timestamp? = null
)

// ==================== FREELANCING ADVOCATE PAYOUTS & WITHDRAWALS ====================

const val PAYOUT_CLEARING_DAYS = 3L
const val PAYOUT_CLEARING_MILLIS = 3L * 24L * 60L * 60L * 1000L
const val PAYOUT_MIN_AMOUNT_INR = 500L

enum class PayoutMethodType(val wireValue: String, val label: String) {
    BANK_ACCOUNT("BANK_ACCOUNT", "Bank Account (IMPS / NEFT)"),
    UPI("UPI", "UPI ID (Instant)");

    companion object {
        fun fromWire(raw: String?): PayoutMethodType =
            entries.firstOrNull { it.wireValue == raw } ?: BANK_ACCOUNT
    }
}

enum class WithdrawalStatus(val wireValue: String, val label: String) {
    REQUESTED("REQUESTED", "Requested"),
    PROCESSING("PROCESSING", "Processing"),
    SETTLED("SETTLED", "Settled (Paid)"),
    REJECTED("REJECTED", "Rejected"),
    CANCELLED("CANCELLED", "Cancelled");

    fun locksWalletBalance(): Boolean =
        this == REQUESTED || this == PROCESSING || this == SETTLED

    fun isTerminal(): Boolean =
        this == SETTLED || this == REJECTED || this == CANCELLED

    companion object {
        fun fromWire(raw: String?): WithdrawalStatus =
            entries.firstOrNull { it.wireValue == raw } ?: REQUESTED
    }
}

enum class PayoutVerificationStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Pending Verification"),
    VERIFIED("VERIFIED", "Admin Verified"),
    REJECTED("REJECTED", "Rejected");

    companion object {
        fun fromWire(raw: String?, fallbackVerified: Boolean = false): PayoutVerificationStatus =
            entries.firstOrNull { it.wireValue == raw?.uppercase() }
                ?: if (fallbackVerified) VERIFIED else PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class PayoutMethod(
    @DocumentId val id: String = "",
    val advocateId: String = "",
    val ownerRole: String? = null,
    val ownerName: String? = null,
    val methodType: String = "BANK_ACCOUNT",
    val accountHolderName: String = "",
    val bankName: String? = null,
    val accountNumberMasked: String? = null,
    val accountNumberLast4: String? = null,
    val ifscCode: String? = null,
    val accountType: String? = null,
    val upiId: String? = null,
    val defaultMethod: Boolean = false,
    val verifiedByAdmin: Boolean = false,
    val verificationStatus: String? = null,
    val rejectionReason: String? = null,
    val verifiedAt: Timestamp? = null,
    val verifiedByUid: String? = null,
    val verifiedByName: String? = null,
    val accountFingerprint: String? = null,
    val securitySeal: String? = null,
    val lastActorUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedOwnerRole: String
        get() = ownerRole?.uppercase()?.takeIf { it in setOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN") } ?: "ADVOCATE"

    val resolvedVerificationStatus: PayoutVerificationStatus
        get() = PayoutVerificationStatus.fromWire(verificationStatus, verifiedByAdmin)

    val destinationLabel: String
        get() = if (PayoutMethodType.fromWire(methodType) == PayoutMethodType.UPI) {
            upiId?.ifBlank { "UPI Account" } ?: "UPI Account"
        } else {
            val bank = bankName?.ifBlank { "Bank Account" } ?: "Bank Account"
            val last4 = accountNumberLast4?.takeLast(4).orEmpty()
            val ifsc = ifscCode?.uppercase().orEmpty()
            buildString {
                append(bank)
                if (last4.isNotBlank()) append(" •••• $last4")
                if (ifsc.isNotBlank()) append(" ($ifsc)")
            }
        }

    fun hasValidSecuritySeal(): Boolean {
        val seal = securitySeal ?: return true // Legacy pre-seal record
        if (seal.isBlank()) return false
        val expected = SecurityEngine.computePayoutMethodSeal(
            methodId = id,
            ownerUid = advocateId,
            ownerRole = resolvedOwnerRole,
            methodType = methodType,
            accountHolderName = accountHolderName,
            bankName = bankName,
            accountNumberMasked = accountNumberMasked,
            accountNumberLast4 = accountNumberLast4,
            ifscCode = ifscCode,
            accountType = accountType,
            upiId = upiId,
            accountFingerprint = accountFingerprint,
            verificationStatus = resolvedVerificationStatus.wireValue,
            verifiedByAdmin = verifiedByAdmin,
            actorUid = lastActorUid
        )
        return seal.equals(expected, ignoreCase = true)
    }
}

@Keep
@IgnoreExtraProperties
data class PayoutWithdrawal(
    @DocumentId val id: String = "",
    val advocateId: String = "",
    val advocateName: String = "",
    val payoutMethodId: String = "",
    val ownerRole: String? = null,
    val withdrawalSource: String? = null,
    val methodType: String = "BANK_ACCOUNT",
    val destinationLabel: String = "",
    val accountHolderName: String = "",
    val ifscCode: String? = null,
    val upiId: String? = null,
    val amountInr: Long = 0L,
    val platformFeeInr: Long = 0L,
    val netPayoutInr: Long = 0L,
    val status: String = "REQUESTED",
    val sandboxMode: Boolean = true,
    val utrNumber: String? = null,
    val adminNote: String? = null,
    val rejectionReason: String? = null,
    val ledgerHash: String? = null,
    val previousLedgerHash: String? = null,
    val lastActorUid: String? = null,
    @ServerTimestamp val requestedAt: Timestamp? = null,
    val processedAt: Timestamp? = null,
    val settledAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedOwnerRole: String
        get() = ownerRole?.uppercase()?.takeIf { it in setOf("CLIENT", "AGENT", "ADVOCATE") } ?: "ADVOCATE"

    val resolvedWithdrawalSource: String
        get() = withdrawalSource?.uppercase()?.takeIf { it in setOf("FEE_EARNINGS", "DISPUTE_REFUND") } ?: "FEE_EARNINGS"

    val isRefundWithdrawal: Boolean
        get() = resolvedWithdrawalSource == "DISPUTE_REFUND"

    fun verifyLedgerIntegrity(): Boolean {
        val recorded = ledgerHash ?: return false
        val actor = lastActorUid ?: return false
        val expected = SecurityEngine.computeWithdrawalLedgerHash(
            withdrawalId = id,
            advocateId = advocateId,
            payoutMethodId = payoutMethodId,
            amountInr = amountInr,
            status = status,
            utrNumber = utrNumber,
            actorUid = actor,
            previousHash = previousLedgerHash
        )
        return recorded.equals(expected, ignoreCase = true)
    }
}

data class ClearingPaymentItem(
    val payment: PaymentRecord,
    val netInr: Long,
    val releasedAtMillis: Long,
    val unlockAtMillis: Long,
    val cleared: Boolean,
    val remainingMillis: Long
)

data class AdvocateWalletSummary(
    val escrowLockedInr: Long = 0L,
    val pendingClearingInr: Long = 0L,
    val totalClearedLifetimeInr: Long = 0L,
    val inProcessingPayoutInr: Long = 0L,
    val totalWithdrawnInr: Long = 0L,
    val availableToWithdrawInr: Long = 0L,
    val clearingItems: List<ClearingPaymentItem> = emptyList()
)

data class ClientRefundWalletSummary(
    val totalRefundedLifetimeInr: Long = 0L,
    val frozenRefundHoldInr: Long = 0L,
    val inProcessingPayoutInr: Long = 0L,
    val totalWithdrawnInr: Long = 0L,
    val availableToWithdrawInr: Long = 0L,
    val eligibleRefundCount: Int = 0
)

const val REFUND_WITHDRAWAL_MIN_AMOUNT_INR = 1L

enum class AdminDatabaseTable(
    val collectionName: String,
    val displayName: String,
    val description: String
) {
    ADVOCATES("advocates", "Advocates & Verification Docs", "Advocate directory profiles and Bar Council verification records"),
    CASE_REQUIREMENTS("case_requirements", "Case Market Requirements", "Client and Agent open legal case requirement postings"),
    CASE_BIDS("case_bids", "Case Market Advocate Bids", "Advocate fee proposals, milestone schedules, and award statuses"),
    ENQUIRIES("enquiries", "Legal Enquiries & Milestones", "Client matters, digital agreements, and milestones"),
    PAYMENTS("payments", "Escrow Payments & GST Invoices", "Two-way escrow ledger, GST invoices, and credit notes"),
    DISPUTES("disputes", "Escrow Disputes & Evidence Vault", "4-stage privilege-safe escrow disputes and settlement records"),
    PAYOUT_METHODS("payout_methods", "Advocate Bank & UPI Vault", "Saved masked IFSC bank accounts and UPI IDs"),
    WITHDRAWALS("withdrawals", "Payout Withdrawals & UTRs", "Advocate withdrawal requests and settlement receipts"),
    COMPLAINTS("complaints", "Complaints & Grievances", "3-track statutory grievance & dispute tickets"),
    REVIEWS("reviews", "Advocate Reviews", "Post-completion verified client star ratings"),
    NOTIFICATIONS("notifications", "Notifications Feed", "All client, advocate, agent, and admin alerts"),
    CONSENTS("consents", "DPDP Consent Ledger", "Recorded user privacy and policy consent logs"),
    AUDIT_LOGS("audit_logs", "Operational Audit Logs", "Platform security and compliance audit trail")
}

enum class AdminReportType(
    val label: String,
    val subtitle: String
) {
    EXECUTIVE_SUMMARY("Executive Summary", "Platform-wide KPIs, escrow volume, payouts & governance"),
    FINANCIAL_ESCROW("Financial & GST", "Escrow invoices, 18% GST breakdown, refunds & net settlements"),
    USERS_ADVOCATES("Users & Advocates", "User directory, active/inactive statuses & verified advocates"),
    MATTERS_CASES("Matters & Cases", "Legal engagements, jurisdictions & digital agreement statuses"),
    CASE_MARKET("Case Market & Bids", "Open case requirements, advocate bids, award rates & moderations"),
    PAYOUTS_UTR("Payouts & UTR", "Advocate withdrawal queue & UTR disbursement register"),
    COMPLAINTS_GOVERNANCE("Grievances", "Statutory complaints, categories & SLA redressal tracker"),
    AUDIT_SECURITY("Audit & Security", "Immutable platform security, payment & operational audit trail")
}

// ==================== PAYMENT GATEWAY READINESS (SANDBOX TESTING NOW -> LIVE READY) ====================

enum class PaymentEnvironment(val wireValue: String, val label: String, val liveChargesEnabled: Boolean) {
    SANDBOX_TESTING("SANDBOX_TESTING", "Sandbox Testing Mode (₹0 Real Charge)", false),
    LIVE_PRODUCTION("LIVE_PRODUCTION", "Live Gateway (Locked — Future Integration)", true);

    companion object {
        fun fromWire(raw: String?): PaymentEnvironment =
            entries.firstOrNull { it.wireValue == raw } ?: SANDBOX_TESTING
    }
}

enum class PaymentGatewayProvider(
    val wireValue: String,
    val displayName: String,
    val subtitle: String,
    val readyForSandbox: Boolean
) {
    SANDBOX_SIMULATOR(
        wireValue = "SANDBOX_SIMULATOR",
        displayName = "Hire Advocate Sandbox Vault",
        subtitle = "Active testing gateway • ₹0 charged • Order, Escrow, Refund & SHA-256 Seal",
        readyForSandbox = true
    ),
    RAZORPAY(
        wireValue = "RAZORPAY",
        displayName = "Razorpay (Cloudflare Worker)",
        subtitle = "Official Razorpay Checkout SDK — UPI, Cards & NetBanking (Test Mode via Worker)",
        readyForSandbox = true
    ),
    CASHFREE(
        wireValue = "CASHFREE",
        displayName = "Cashfree Easy Split (Future Ready)",
        subtitle = "Automated Escrow Split & Instant IMPS/UPI Advocate Payouts",
        readyForSandbox = false
    ),
    PHONEPE_PG(
        wireValue = "PHONEPE_PG",
        displayName = "PhonePe Payment Gateway (Future Ready)",
        subtitle = "Zero-friction Indian UPI Intent & QR Collect integration slot",
        readyForSandbox = false
    ),
    STRIPE_INDIA(
        wireValue = "STRIPE_INDIA",
        displayName = "Stripe India (Future Ready)",
        subtitle = "Domestic & International Cards for NRI legal clients",
        readyForSandbox = false
    );

    companion object {
        fun fromWire(raw: String?): PaymentGatewayProvider =
            entries.firstOrNull { it.wireValue == raw } ?: SANDBOX_SIMULATOR
    }
}

enum class SandboxCheckoutScenario(val wireValue: String, val label: String, val subtitle: String) {
    INSTANT_SUCCESS("INSTANT_SUCCESS", "Instant Approved", "Simulates instant bank authorization & escrow lock"),
    OTP_3DS_SUCCESS("OTP_3DS_SUCCESS", "3DS / OTP Verified", "Simulates OTP challenge + verified bank capture"),
    BANK_DECLINED("BANK_DECLINED", "Simulate Decline (Test Retry)", "Tests graceful error recovery without charging or mutating escrow");

    companion object {
        fun fromWire(raw: String?): SandboxCheckoutScenario =
            entries.firstOrNull { it.wireValue == raw } ?: INSTANT_SUCCESS
    }
}

// ==================== ADMIN ENTERPRISE BACKUP & RECOVERY ====================

enum class BackupTableOption(
    val collectionName: String,
    val displayName: String,
    val subtitle: String,
    val defaultSelected: Boolean = true
) {
    USERS("users", "Users & Roles", "Registered clients, advocates, agents & account statuses"),
    ADVOCATES("advocates", "Advocates & Verification Docs", "Directory profiles, chamber logos & Bar Council verification docs"),
    CASE_REQUIREMENTS("case_requirements", "Case Market Requirements", "Posted client & agent case briefs and bid tallies"),
    CASE_BIDS("case_bids", "Case Market Advocate Bids", "Advocate bids, proposed fees, and sealed proposals"),
    ENQUIRIES("enquiries", "Legal Matters & Milestones", "Enquiries, digital agreements & milestone schedules (BSA s.132 chats excluded)"),
    PAYMENTS("payments", "Escrow Payments & GST Invoices", "Two-way escrow ledger, GST breakdowns & SHA-256 seals"),
    DISPUTES("disputes", "Escrow Disputes & Redacted Evidence", "4-stage privilege-safe escrow disputes & determination orders"),
    PAYOUT_METHODS("payout_methods", "Advocate Bank & UPI Vault", "Masked IFSC bank accounts & UPI payout destinations"),
    WITHDRAWALS("withdrawals", "Payout Withdrawals & UTRs", "Advocate withdrawal queue & UTR settlement receipts"),
    COMPLAINTS("complaints", "Complaints & Grievances", "3-track statutory grievance tickets & officer notes"),
    REVIEWS("reviews", "Advocate Reviews", "Verified post-completion client ratings & comments"),
    NOTIFICATIONS("notifications", "Notifications Feed", "Role-scoped platform & admin alert records"),
    CONSENTS("consents", "DPDP Consent Ledger", "Versioned DPDP Act consent & withdrawal history"),
    AUDIT_LOGS("audit_logs", "Audit & Security Trail", "Operational, payment & compliance audit records"),
    PLATFORM_CONFIG("platform_config", "Platform & Compliance Config", "BCI Rule 36 toggles & gateway readiness settings");

    companion object {
        val defaultSelection: Set<BackupTableOption> = entries.filter { it.defaultSelected }.toSet()
        fun fromCollectionName(name: String): BackupTableOption? =
            entries.firstOrNull { it.collectionName.equals(name, ignoreCase = true) }
    }
}

enum class BackupFrequency(val wireValue: String, val label: String, val intervalMillis: Long) {
    MANUAL_ONLY("MANUAL_ONLY", "Manual Only", 0L),
    EVERY_12_HOURS("EVERY_12_HOURS", "Every 12 Hours", 12L * 60L * 60L * 1000L),
    DAILY("DAILY", "Daily Backup", 24L * 60L * 60L * 1000L),
    WEEKLY("WEEKLY", "Weekly Backup", 7L * 24L * 60L * 60L * 1000L),
    MONTHLY("MONTHLY", "Monthly Backup", 30L * 24L * 60L * 60L * 1000L);

    companion object {
        fun fromWire(raw: String?): BackupFrequency =
            entries.firstOrNull { it.wireValue == raw } ?: DAILY
    }
}

enum class BackupType(val wireValue: String, val label: String) {
    MANUAL("MANUAL", "Manual Backup"),
    SCHEDULED_DAILY("SCHEDULED_DAILY", "Daily Auto Backup"),
    SCHEDULED_RECURRING("SCHEDULED_RECURRING", "Scheduled Backup"),
    PRE_RESET_SAFETY("PRE_RESET_SAFETY", "Pre-Reset Safety"),
    IMPORTED_FILE("IMPORTED_FILE", "Imported Archive");

    companion object {
        fun fromWire(raw: String?): BackupType =
            entries.firstOrNull { it.wireValue == raw } ?: MANUAL
    }
}

@Keep
@IgnoreExtraProperties
data class BackupScheduleConfig(
    @DocumentId val id: String = "backup_schedule",
    val enabled: Boolean = true,
    val frequency: String = "DAILY",
    val scheduledHour24: Long = 2L,
    val scheduledMinute: Long = 0L,
    val retentionCount: Long = 7L,
    val includedTables: List<String> = BackupTableOption.entries.map { it.collectionName },
    val autoBackupBeforeReset: Boolean = true,
    val autoSaveLocalCopy: Boolean = true,
    val lastRunAt: Timestamp? = null,
    val nextScheduledAtMillis: Long = 0L,
    val lastBackupId: String? = null,
    val lastStatus: String = "IDLE",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BackupSnapshotRecord(
    @DocumentId val id: String = "",
    val label: String = "",
    val backupType: String = "MANUAL",
    val storageMode: String = "CLOUD_AND_LOCAL",
    val includedTables: List<String> = emptyList(),
    val totalRecords: Long = 0L,
    val tableCountsSummary: String = "",
    val payloadSizeBytes: Long = 0L,
    val checksumSha256: String = "",
    val encryptionFormat: String = "JSON_SHA256_V1",
    val payloadJson: String? = null,
    val localFileName: String? = null,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val status: String = "COMPLETED",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class LedgerIntegrityAuditResult(
    val totalPaymentsChecked: Int = 0,
    val verifiedPayments: Int = 0,
    val unsealedOrLegacyPayments: Int = 0,
    val tamperedPayments: Int = 0,
    val gatewaySignedPayments: Int = 0,
    val verifiedGatewaySignatures: Int = 0,
    val failedGatewaySignatures: Int = 0,
    val totalWithdrawalsChecked: Int = 0,
    val verifiedWithdrawals: Int = 0,
    val unsealedWithdrawals: Int = 0,
    val tamperedWithdrawals: Int = 0,
    val flaggedIds: List<String> = emptyList(),
    val auditedAtMillis: Long = System.currentTimeMillis()
)

// ==================== 4-STAGE PRIVILEGE-SAFE ESCROW DISPUTE CENTER ====================

enum class DisputeStage(
    val wireValue: String,
    val label: String,
    val shortLabel: String,
    val stepNumber: Int,
    val isClosed: Boolean
) {
    STAGE_1_FILED("STAGE_1_FILED", "Stage 1 • Issue Filed (7-Day SLA)", "1. Filed", 1, false),
    STAGE_2_NEGOTIATION("STAGE_2_NEGOTIATION", "Stage 2 • Negotiation & Counter-Offers", "2. Negotiate", 2, false),
    STAGE_3_FINAL_EVIDENCE("STAGE_3_FINAL_EVIDENCE", "Stage 3 • Final Evidence Cutoff (5-Day)", "3. Cutoff", 3, false),
    STAGE_4_ESCROW_REVIEW("STAGE_4_ESCROW_REVIEW", "Stage 4 • Escrow Review (Evidence Locked)", "4. Review", 4, false),
    RESOLVED_MUTUAL("RESOLVED_MUTUAL", "Resolved • Mutual Settlement", "Settled", 4, true),
    RESOLVED_ESCROW_ORDER("RESOLVED_ESCROW_ORDER", "Resolved • Contractual Escrow Order", "Determined", 4, true),
    WITHDRAWN("WITHDRAWN", "Withdrawn by Filer", "Withdrawn", 4, true);

    fun isTerminal(): Boolean = isClosed

    companion object {
        fun fromWire(raw: String?): DisputeStage =
            entries.firstOrNull { it.wireValue == raw } ?: STAGE_1_FILED
    }
}

enum class DisputeReasonCategory(val wireValue: String, val label: String) {
    DELIVERABLE_NOT_RECEIVED("DELIVERABLE_NOT_RECEIVED", "Deliverable Not Received / Incomplete"),
    SCOPE_MISMATCH("SCOPE_MISMATCH", "Milestone Scope Mismatch"),
    DELAY_MISSED_DEADLINE("DELAY_MISSED_DEADLINE", "Filing / Court Hearing Delay"),
    FEE_BILLING_MISMATCH("FEE_BILLING_MISMATCH", "Fee / GST Breakdown Mismatch"),
    MUTUAL_TERMINATION("MUTUAL_TERMINATION", "Mutual Termination / Partial Split"),
    CLIENT_NON_RESPONSE("CLIENT_NON_RESPONSE", "Client Approval / Communication Delay"),
    OTHER("OTHER", "Other Milestone Escrow Issue");

    companion object {
        fun fromWire(raw: String?): DisputeReasonCategory =
            entries.firstOrNull { it.wireValue == raw } ?: SCOPE_MISMATCH
    }
}

enum class DisputeEvidenceCategory(val wireValue: String, val label: String) {
    MILESTONE_DELIVERY_PROOF("MILESTONE_DELIVERY_PROOF", "Milestone Delivery / Filing Timestamp Proof"),
    ENGAGEMENT_AGREEMENT_REF("ENGAGEMENT_AGREEMENT_REF", "Signed Agreement / Scope Reference Hash"),
    COURT_CAUSE_LIST_FILING("COURT_CAUSE_LIST_FILING", "Public Cause List / CNR / Filing Receipt"),
    INVOICE_PAYMENT_PROOF("INVOICE_PAYMENT_PROOF", "GST Invoice / Escrow Reference Proof"),
    COMMUNICATION_LOG_REDACTED("COMMUNICATION_LOG_REDACTED", "Redacted Communication Summary (Non-Privileged)"),
    OTHER_REDACTED_PROOF("OTHER_REDACTED_PROOF", "Other Redacted Administrative Evidence");

    companion object {
        fun fromWire(raw: String?): DisputeEvidenceCategory =
            entries.firstOrNull { it.wireValue == raw } ?: OTHER_REDACTED_PROOF
    }
}

@Keep
@IgnoreExtraProperties
data class EscrowDispute(
    @DocumentId val id: String = "",
    val caseNumber: String = "",
    val paymentId: String = "",
    val enquiryId: String = "",
    val milestoneId: String? = null,
    val matterTitle: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val advocateId: String = "",
    val advocateName: String = "",
    val participantUids: List<String> = emptyList(),
    val filedByUid: String = "",
    val filedByRole: String = "CLIENT",
    val filedByName: String = "",
    val reasonCategory: String = "SCOPE_MISMATCH",
    val issueSummary: String = "",
    val stage: String = "STAGE_1_FILED",
    val disputedTotalInr: Long = 0L,
    val disputedBaseFeeInr: Long = 0L,
    val disputedGstInr: Long = 0L,
    val proposedClientRefundInr: Long = 0L,
    val proposedAdvocateReleaseInr: Long = 0L,
    val lastOfferByUid: String = "",
    val lastOfferByRole: String = "CLIENT",
    val lastOfferNote: String? = null,
    val offerCount: Long = 1L,
    val arbitrationFeeInr: Long = 0L, // Strictly ₹0 per BCI Rule 36
    val responseDeadlineMillis: Long = 0L,
    val evidenceCutoffMillis: Long = 0L,
    val coolingOffUntilMillis: Long = 0L,
    val adjournmentUsed: Boolean = false,
    val adjournmentReason: String? = null,
    val evidenceLocked: Boolean = false,
    val chargebackHold: Boolean = false,
    val privilegeRedactionConfirmed: Boolean = true,
    val statutoryRightsPreserved: Boolean = true,
    val finalClientRefundInr: Long = 0L,
    val finalAdvocateReleaseInr: Long = 0L,
    val resolutionSummary: String? = null,
    val resolvedByRole: String? = null,
    val creditNoteNumber: String? = null,
    val ledgerHash: String? = null,
    val previousLedgerHash: String? = null,
    val sandboxMode: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val resolvedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DisputeEntry(
    @DocumentId val id: String = "",
    val disputeId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: String = "CLIENT",
    val entryType: String = "FILING", // FILING, STATEMENT, COUNTER_OFFER, EVIDENCE, ADJOURNMENT, STAGE_ESCALATION, ACCEPTANCE, WITHDRAWAL, ESCROW_DETERMINATION, CHARGEBACK_HOLD
    val title: String = "",
    val body: String = "",
    val evidenceCategory: String? = null,
    val referenceCode: String? = null,
    val proposedClientRefundInr: Long? = null,
    val proposedAdvocateReleaseInr: Long? = null,
    val privilegeRedactionConfirmed: Boolean = true,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

// ==================== TRANSACTIONAL EMAIL NOTIFICATION SYSTEM ====================

enum class EmailEventCategory(val label: String) {
    PAYMENTS_AND_PAYOUTS("Payments, Escrow & Payouts"),
    DISPUTES("4-Stage Escrow Disputes"),
    WORK_AND_AGREEMENTS("Matter Lifecycle & Agreements"),
    CASE_MARKET("Case Market & Bidding"),
    VERIFICATION_AND_COMPLIANCE("Verification, Grievances & Security")
}

enum class EmailEventType(
    val wireValue: String,
    val label: String,
    val recipientSummary: String,
    val triggerDescription: String,
    val category: EmailEventCategory,
    val defaultEnabled: Boolean = true
) {
    PAYMENT_FUNDED(
        wireValue = "PAYMENT_FUNDED",
        label = "Escrow Funded / Payment Receipt",
        recipientSummary = "Client & Advocate",
        triggerDescription = "Sent when a client funds milestone escrow or settles a GST invoice.",
        category = EmailEventCategory.PAYMENTS_AND_PAYOUTS
    ),
    PAYMENT_RELEASED(
        wireValue = "PAYMENT_RELEASED",
        label = "Escrow Released to Advocate Wallet",
        recipientSummary = "Advocate & Client",
        triggerDescription = "Sent when client approves deliverables and escrow funds release to Advocate wallet.",
        category = EmailEventCategory.PAYMENTS_AND_PAYOUTS
    ),
    PAYMENT_REFUNDED(
        wireValue = "PAYMENT_REFUNDED",
        label = "Refund & GST Credit Note Issued",
        recipientSummary = "Client & Advocate",
        triggerDescription = "Sent when an escrow refund or partial settlement credit note is processed.",
        category = EmailEventCategory.PAYMENTS_AND_PAYOUTS
    ),
    WITHDRAWAL_REQUESTED(
        wireValue = "WITHDRAWAL_REQUESTED",
        label = "Withdrawal Request Confirmation",
        recipientSummary = "Advocate",
        triggerDescription = "Sent immediately when an Advocate submits a bank/UPI payout request.",
        category = EmailEventCategory.PAYMENTS_AND_PAYOUTS
    ),
    WITHDRAWAL_SETTLED(
        wireValue = "WITHDRAWAL_SETTLED",
        label = "Withdrawal Settled (UTR Issued)",
        recipientSummary = "Advocate",
        triggerDescription = "Sent when Super Admin approves and settles a payout with bank UTR reference.",
        category = EmailEventCategory.PAYMENTS_AND_PAYOUTS
    ),
    WITHDRAWAL_FAILED(
        wireValue = "WITHDRAWAL_FAILED",
        label = "Withdrawal Failed / Rejected",
        recipientSummary = "Advocate",
        triggerDescription = "Sent when a payout fails or is rejected so the Advocate can update bank/UPI details.",
        category = EmailEventCategory.PAYMENTS_AND_PAYOUTS
    ),
    DISPUTE_OPENED_OR_ESCALATED(
        wireValue = "DISPUTE_OPENED_OR_ESCALATED",
        label = "Dispute Opened / Escalated (Stage 1–4)",
        recipientSummary = "Counterparty",
        triggerDescription = "Sent when an escrow dispute is filed, counter-offered, or escalated with SLA deadlines.",
        category = EmailEventCategory.DISPUTES
    ),
    DISPUTE_RESOLVED(
        wireValue = "DISPUTE_RESOLVED",
        label = "Dispute Resolved / Escrow Order",
        recipientSummary = "Client & Advocate",
        triggerDescription = "Sent when a mutual split is accepted or a Stage 4 Contractual Escrow Order is issued.",
        category = EmailEventCategory.DISPUTES
    ),
    MATTER_COMPLETED_CLOSED(
        wireValue = "MATTER_COMPLETED_CLOSED",
        label = "Work Completed / Matter Archived",
        recipientSummary = "Client & Advocate",
        triggerDescription = "Sent when a matter is marked Completed or Closed and enters read-only archival.",
        category = EmailEventCategory.WORK_AND_AGREEMENTS
    ),
    AGREEMENT_DUAL_SIGNED(
        wireValue = "AGREEMENT_DUAL_SIGNED",
        label = "Digital Engagement Dual-Signed",
        recipientSummary = "Client & Advocate",
        triggerDescription = "Sent with SHA-256 verification hash once both parties execute the agreement.",
        category = EmailEventCategory.WORK_AND_AGREEMENTS
    ),
    ADVOCATE_VERIFICATION(
        wireValue = "ADVOCATE_VERIFICATION",
        label = "Bar Council Verification Decision",
        recipientSummary = "Advocate",
        triggerDescription = "Sent when Admin verifies or rejects an Advocate's Bar Council enrollment profile.",
        category = EmailEventCategory.VERIFICATION_AND_COMPLIANCE
    ),
    GRIEVANCE_UPDATE(
        wireValue = "GRIEVANCE_UPDATE",
        label = "Grievance / Compliance Ticket Update",
        recipientSummary = "Reporter",
        triggerDescription = "Sent when Grievance Officer updates or resolves a filed compliance complaint.",
        category = EmailEventCategory.VERIFICATION_AND_COMPLIANCE
    ),
    SECURITY_ALERT(
        wireValue = "SECURITY_ALERT",
        label = "Account Status / Security Alert",
        recipientSummary = "Account Holder",
        triggerDescription = "Sent on account suspension, reactivation, or critical administrative security notices.",
        category = EmailEventCategory.VERIFICATION_AND_COMPLIANCE
    ),
    CASE_REQUIREMENT_POSTED(
        wireValue = "CASE_REQUIREMENT_POSTED",
        label = "Case Requirement Published",
        recipientSummary = "Client / Agent",
        triggerDescription = "Confirmation sent when a new case requirement is published on Case Market.",
        category = EmailEventCategory.CASE_MARKET
    ),
    CASE_BID_RECEIVED(
        wireValue = "CASE_BID_RECEIVED",
        label = "New Advocate Bid Received",
        recipientSummary = "Client / Agent",
        triggerDescription = "Sent when an Advocate submits a bid on an open case requirement.",
        category = EmailEventCategory.CASE_MARKET
    ),
    CASE_BID_SHORTLISTED(
        wireValue = "CASE_BID_SHORTLISTED",
        label = "Bid Shortlisted by Client",
        recipientSummary = "Advocate",
        triggerDescription = "Sent when a Client or Agent shortlists an Advocate's bid for final consideration.",
        category = EmailEventCategory.CASE_MARKET
    ),
    CASE_BID_AWARDED(
        wireValue = "CASE_BID_AWARDED",
        label = "Case Bid Awarded & Workspace Created",
        recipientSummary = "Advocate & Client",
        triggerDescription = "Sent when a bid is awarded and the Matter Workspace + Agreement + Milestones are initialized.",
        category = EmailEventCategory.CASE_MARKET
    ),
    CASE_REQUIREMENT_MODERATED(
        wireValue = "CASE_REQUIREMENT_MODERATED",
        label = "Case Requirement Moderated / Closed",
        recipientSummary = "Requirement Owner",
        triggerDescription = "Sent when Super Admin closes or moderates a Case Market requirement.",
        category = EmailEventCategory.CASE_MARKET
    );

    companion object {
        fun fromWire(raw: String?): EmailEventType =
            entries.firstOrNull { it.wireValue == raw } ?: PAYMENT_FUNDED

        fun allDefaultEnabledWireValues(): List<String> =
            entries.filter { it.defaultEnabled }.map { it.wireValue }
    }
}

enum class EmailDeliveryStatus(val wireValue: String, val label: String) {
    SANDBOX_QUEUED("SANDBOX_QUEUED", "Sandbox Queued"),
    QUEUED("QUEUED", "Queued (Live)"),
    PENDING_RELAY("PENDING_RELAY", "Pending Relay"),
    SENT("SENT", "Sent"),
    DISPATCHED_VIA_CLIENT("DISPATCHED_VIA_CLIENT", "Sent via Mail App"),
    FAILED("FAILED", "Failed"),
    PAUSED("PAUSED", "Paused");

    companion object {
        fun fromWire(raw: String?): EmailDeliveryStatus =
            entries.firstOrNull { it.wireValue == raw } ?: SANDBOX_QUEUED
    }
}

enum class EmailDeliveryMode(val wireValue: String, val label: String) {
    SANDBOX_OUTBOX("SANDBOX_OUTBOX", "Sandbox Outbox (Testing)"),
    TRIGGER_EMAIL_LIVE("TRIGGER_EMAIL_LIVE", "Trigger Email (Paid Blaze)"),
    ADMIN_MANUAL_CLIENT("ADMIN_MANUAL_CLIENT", "Admin Mail App Dispatch");

    companion object {
        fun fromWire(raw: String?): EmailDeliveryMode =
            entries.firstOrNull { it.wireValue == raw } ?: SANDBOX_OUTBOX
    }
}

@Keep
@IgnoreExtraProperties
data class EmailSettings(
    @DocumentId val id: String = "global",
    val masterEmailEnabled: Boolean = true,
    val sandboxHoldMode: Boolean = true,
    val senderName: String = "Hire Advocate Notifications",
    val senderEmail: String = "noreply@hireadvocate.in",
    val replyToEmail: String = "marutinandancheritabletrustb@gmail.com",
    val smtpProviderLabel: String = "Brevo Free API (300/day) / Gmail Free SMTP (500/day)",
    val footerLegalText: String = "Automated transactional notice from Hire Advocate. Private attorney-client chats and legal case files are never included in emails (BSA 2023 s.132). Platform & escrow review fee: Rs. 0 (BCI Rule 36).",
    val enabledEvents: List<String> = EmailEventType.allDefaultEnabledWireValues(),
    val updatedBy: String = "system",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmailOutboxRecord(
    @DocumentId val id: String = "",
    val to: List<String> = emptyList(),
    val replyTo: String? = null,
    val message: Map<String, String> = emptyMap(),
    val eventType: String = "PAYMENT_FUNDED",
    val recipientUid: String = "",
    val recipientName: String = "",
    val recipientRole: String = "CLIENT",
    val recipientEmail: String? = null,
    val subjectPreview: String = "",
    val summaryPreview: String? = null,
    val status: String = "SANDBOX_QUEUED",
    val deliveryMode: String = "SANDBOX_OUTBOX",
    val referenceId: String? = null,
    val triggeredByUid: String = "",
    val sandboxMode: Boolean = true,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val messageSubject: String get() = message["subject"]?.takeIf { it.isNotBlank() } ?: subjectPreview
    val messageText: String get() = message["text"].orEmpty()
    val messageHtml: String get() = message["html"].orEmpty()
}

// ==================== CASE MARKETPLACE: REQUIREMENT POSTING & ADVOCATE BIDDING ====================

enum class RequirementUrgency(val wireValue: String, val label: String) {
    STANDARD("STANDARD", "Standard"),
    PRIORITY("PRIORITY", "Priority (1–2 Weeks)"),
    URGENT("URGENT", "Urgent Hearing / Filing");

    companion object {
        fun fromWire(raw: String?): RequirementUrgency =
            entries.firstOrNull { it.wireValue == raw } ?: STANDARD
    }
}

enum class RequirementBudgetType(val wireValue: String, val label: String) {
    FIXED("FIXED", "Fixed Fee Estimate"),
    RANGE("RANGE", "Budget Range");

    companion object {
        fun fromWire(raw: String?): RequirementBudgetType =
            entries.firstOrNull { it.wireValue == raw } ?: RANGE
    }
}

enum class RequirementStatus(val wireValue: String, val label: String) {
    OPEN("OPEN", "Open for Bids"),
    AWARDED("AWARDED", "Awarded & Workspace Active"),
    CLOSED("CLOSED", "Closed"),
    CANCELLED("CANCELLED", "Cancelled"),
    MODERATED_REMOVED("MODERATED_REMOVED", "Moderated / Removed");

    fun isTerminal(): Boolean = this != OPEN

    companion object {
        fun fromWire(raw: String?): RequirementStatus =
            entries.firstOrNull { it.wireValue == raw } ?: OPEN
    }
}

enum class BidStatus(val wireValue: String, val label: String) {
    PENDING("PENDING", "Submitted"),
    SHORTLISTED("SHORTLISTED", "Shortlisted"),
    AWARDED("AWARDED", "Awarded"),
    NOT_SELECTED("NOT_SELECTED", "Not Selected"),
    WITHDRAWN("WITHDRAWN", "Withdrawn"),
    MODERATED_REMOVED("MODERATED_REMOVED", "Moderated");

    fun isActive(): Boolean = this == PENDING || this == SHORTLISTED

    companion object {
        fun fromWire(raw: String?): BidStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

enum class BidSortOrder(val label: String) {
    NEAREST("Nearest Map Distance"),
    HIGHEST_RATING("Highest Rating"),
    LOWEST_FEE("Lowest Fee Estimate"),
    FASTEST_DELIVERY("Fastest Delivery")
}

@Keep
@IgnoreExtraProperties
data class ProposedBidMilestone(
    val orderIndex: Long = 1L,
    val title: String = "",
    val scopeDescription: String = "",
    val amountInr: Long = 0L,
    val dueLabel: String? = null
)

@Keep
@IgnoreExtraProperties
data class CaseRequirement(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val clientDisplayName: String = "",
    val postedByRole: String = "CLIENT",
    val agentId: String? = null,
    val agentName: String? = null,
    val title: String = "",
    val practiceArea: String = "Civil",
    val courtType: String? = null,
    val description: String = "",
    val urgency: String = "STANDARD",
    val budgetType: String = "RANGE",
    val budgetMinInr: Long = 5000L,
    val budgetMaxInr: Long = 25000L,
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val latitude: Double = 21.1702,
    val longitude: Double = 72.8311,
    val sealAllBids: Boolean = false,
    val status: String = "OPEN",
    val bidCount: Long = 0L,
    val awardedBidId: String? = null,
    val awardedAdvocateId: String? = null,
    val linkedEnquiryId: String? = null,
    val closingAtMillis: Long? = null,
    val moderationReason: String? = null,
    val platformPostingFeeInr: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CaseBid(
    @DocumentId val id: String = "",
    val requirementId: String = "",
    val clientId: String = "",
    val advocateId: String = "",
    val advocateName: String = "",
    val advocatePhotoUrl: String? = null,
    val advocateEnrollmentNumber: String = "",
    val advocateRating: Double = 0.0,
    val advocateTotalReviews: Long = 0L,
    val advocateVerified: Boolean = false,
    val advocateChamberAddress: String = "",
    val advocateCity: String = "",
    val advocateDistrict: String = "",
    val advocateState: String = "",
    val advocateLatitude: Double = 21.1702,
    val advocateLongitude: Double = 72.8311,
    val advocateContactPhone: String? = null,
    val advocateContactEmail: String? = null,
    val distanceKmSnapshot: Double = 0.0,
    val proposedFeeInr: Long = 0L,
    val estimatedDays: Long = 7L,
    val proposalSummary: String = "",
    val proposedMilestones: List<ProposedBidMilestone> = emptyList(),
    val isSealed: Boolean = false,
    val status: String = "PENDING",
    val clientNote: String? = null,
    val platformBidFeeInr: Long = 0L,
    val platformFeePercentSnapshot: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class EnrichedCaseBid(
    val bid: CaseBid,
    val advocateProfile: AdvocateProfile?,
    val liveDistanceKm: Double,
    val liveRating: Double,
    val liveReviewCount: Int,
    val liveVerified: Boolean,
    val liveChamberAddress: String,
    val liveContactPhone: String?,
    val liveContactEmail: String?
)

// ==================== ADMIN PROFILE, ROLE ASSIGNMENT & USER ONBOARDING ====================

enum class AdminAccountOnboardingMode(val wireValue: String, val label: String) {
    GOOGLE_PRE_REG("GOOGLE_PRE_REG", "Google Sign-In Pre-Registration"),
    TEMP_PASSWORD("TEMP_PASSWORD", "Create Login with Temp Password");

    companion object {
        fun fromWire(raw: String?): AdminAccountOnboardingMode =
            entries.firstOrNull { it.wireValue == raw } ?: GOOGLE_PRE_REG
    }
}

enum class ProvisionableRole(val wireValue: String, val label: String, val subtitle: String) {
    CLIENT("CLIENT", "Client", "Search nearby advocates, post Case Market briefs & track matters"),
    ADVOCATE("ADVOCATE", "Advocate", "Receive enquiries, submit bids & withdraw cleared fees"),
    AGENT("AGENT", "Authorized Agent", "Coordinate client matters & post Agent Case briefs"),
    ADMIN("ADMIN", "Super Admin", "Full Super Admin Console access (revocable by Primary Admin)");

    companion object {
        fun fromWire(raw: String?): ProvisionableRole =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: CLIENT
    }
}

@Keep
@IgnoreExtraProperties
data class AdminRoleDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "Super Admin",
    val phone: String? = null,
    val designation: String = "Super Administrator",
    val bio: String? = null,
    val alertEmail: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val photoUrl: String? = null,
    val grantedBy: String = "",
    val inviteId: String? = null,
    val isPrimary: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminInviteRecord(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String? = null,
    val designation: String = "Super Administrator",
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val onboardingMode: String = "GOOGLE_PRE_REG",
    val status: String = "PENDING", // PENDING, CLAIMED, REVOKED
    val grantedByUid: String = "",
    val grantedByEmail: String = "",
    val claimedUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val claimedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PreRegisteredUserRecord(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String? = null,
    val role: String = "CLIENT",
    val accountStatus: String = "ACTIVE",
    val preferredLanguage: String = "EN",
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val onboardingMode: String = "GOOGLE_PRE_REG",
    val status: String = "PENDING", // PENDING, CLAIMED, CANCELLED
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val claimedUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val claimedAt: Timestamp? = null
)

data class AdminAuthSecurityState(
    val uid: String = "",
    val authEmail: String = "",
    val displayName: String = "",
    val isEmailVerified: Boolean = false,
    val isGoogleLinked: Boolean = false,
    val isPasswordLinked: Boolean = false,
    val isPrimaryAdmin: Boolean = false,
    val lastAuthSyncAtMillis: Long = System.currentTimeMillis()
)

// ==================== ADVOCATE eCOURTS CASE DIARY ====================

enum class DiarySourceType(val wire: String, val label: String) {
    APP_MATTER("APP_MATTER", "App Matter"),
    EXTERNAL("EXTERNAL", "External");

    companion object {
        fun fromWire(value: String?): DiarySourceType =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: EXTERNAL
    }
}

enum class DiaryCaseStatus(val wire: String, val label: String) {
    PENDING("PENDING", "Pending"),
    DISPOSED("DISPOSED", "Disposed");

    companion object {
        fun fromWire(value: String?): DiaryCaseStatus =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class DiaryHearingRecord(
    val hearingDate: String = "",       // YYYY-MM-DD
    val businessOnDate: String = "",    // Purpose / proceedings summary
    val stage: String? = null,
    val courtHall: String? = null,
    val judgeName: String? = null,
    val itemNumber: String? = null,
    val orderUrl: String? = null,
    val nextDateSet: String? = null     // YYYY-MM-DD adjourned to
)

@Keep
@IgnoreExtraProperties
data class DiaryOrderLink(
    val title: String = "",
    val orderDate: String = "",         // YYYY-MM-DD
    val url: String = ""                // Validated https:// or http://
)

@Keep
@IgnoreExtraProperties
data class CaseDiaryEntry(
    @DocumentId val id: String = "",
    val advocateId: String = "",
    val linkedEnquiryId: String? = null,
    val sourceType: String = "EXTERNAL",     // APP_MATTER | EXTERNAL
    val caseTitle: String = "",              // Petitioner vs Respondent
    val petitioner: String = "",
    val respondent: String = "",
    val clientContactName: String? = null,
    val clientContactPhone: String? = null,
    // eCourts Identification & Bench Fields
    val cnrNumber: String? = null,
    val practiceArea: String = "",
    val filingNumber: String? = null,
    val filingYear: String? = null,
    val registrationNumber: String? = null,
    val registrationYear: String? = null,
    val state: String = "",
    val district: String = "",
    val courtComplex: String = "",
    val courtHall: String? = null,
    val judgeName: String? = null,
    val itemNumber: String? = null,
    val subordinateCourt: String? = null,
    val iaStatus: String? = null,
    val sciCategoryCode: String? = null,
    val pilMatter: Boolean = false,
    // Criminal / Statutory Details
    val policeStation: String? = null,
    val firNumber: String? = null,
    val firYear: String? = null,
    val actsAndSections: String? = null,
    // Status & Schedule
    val caseStatus: String = "PENDING",      // PENDING | DISPOSED
    val caseStage: String = "",
    val firstHearingDate: String? = null,    // YYYY-MM-DD
    val nextHearingDate: String? = null,     // YYYY-MM-DD
    val nextHearingTime: String? = null,     // e.g. "10:30 AM"
    val decisionDate: String? = null,        // YYYY-MM-DD
    val nextPurpose: String? = null,
    // Private Notes, Orders & Bounded Hearing History
    val orderLinks: List<DiaryOrderLink> = emptyList(),
    val privateNotes: String? = null,
    val hearingHistory: List<DiaryHearingRecord> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// ==================== ADMIN PERSONAL WALLET & MULTI-FORMAT WALLET REPORTS ====================

enum class AdminWalletEntryType(val wireValue: String, val label: String) {
    DEPOSIT("DEPOSIT", "Money Added (Deposit)"),
    WITHDRAWAL("WITHDRAWAL", "Bank/UPI Withdrawal"),
    FEE_SETTLEMENT("FEE_SETTLEMENT", "Platform Fee Settlement"),
    ADJUSTMENT("ADJUSTMENT", "Treasury Adjustment");

    companion object {
        fun fromWire(raw: String?): AdminWalletEntryType =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: ADJUSTMENT
    }
}

enum class AdminWalletDirection(val wireValue: String, val label: String) {
    CREDIT("CREDIT", "Credit (+)"),
    DEBIT("DEBIT", "Debit (−)");

    companion object {
        fun fromWire(raw: String?): AdminWalletDirection =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: CREDIT
    }
}

enum class AdminWalletStatus(val wireValue: String, val label: String) {
    COMPLETED("COMPLETED", "Completed"),
    PENDING("PENDING", "Pending"),
    CANCELLED("CANCELLED", "Cancelled");

    companion object {
        fun fromWire(raw: String?): AdminWalletStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class AdminWalletFeeCategory(val wireValue: String, val label: String) {
    ALL_PLATFORM_FEES("ALL_PLATFORM_FEES", "All Platform Fees"),
    POSTING_FEE("POSTING_FEE", "Case Posting Fees"),
    BID_FEE("BID_FEE", "Advocate Bid Fees"),
    SEALED_BID_FEE("SEALED_BID_FEE", "Sealed Bid Add-on Fees"),
    AWARD_COMMISSION("AWARD_COMMISSION", "Award Commission %"),
    TREASURY_DEPOSIT("TREASURY_DEPOSIT", "Capital / Deposit"),
    TREASURY_WITHDRAWAL("TREASURY_WITHDRAWAL", "Bank / UPI Payout"),
    ADJUSTMENT("ADJUSTMENT", "Manual Adjustment");

    companion object {
        fun fromWire(raw: String?): AdminWalletFeeCategory =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: ADJUSTMENT
    }
}

@Keep
@IgnoreExtraProperties
data class AdminWalletEntry(
    @DocumentId val id: String = "",
    val entryType: String = "DEPOSIT",
    val direction: String = "CREDIT",
    val amountInr: Long = 0L,
    val feeCategory: String? = null,
    val bankAccountId: String? = null,
    val bankAccountLabel: String? = null,
    val referenceUtr: String? = null,
    val note: String? = null,
    val status: String = "COMPLETED",
    val actorUid: String = "",
    val actorName: String? = null,
    val sandboxMode: Boolean = true,
    val ledgerHash: String? = null,
    val previousLedgerHash: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedType: AdminWalletEntryType get() = AdminWalletEntryType.fromWire(entryType)
    val resolvedDirection: AdminWalletDirection get() = AdminWalletDirection.fromWire(direction)
    val resolvedStatus: AdminWalletStatus get() = AdminWalletStatus.fromWire(status)
    val resolvedCategory: AdminWalletFeeCategory get() = AdminWalletFeeCategory.fromWire(feeCategory)

    fun verifyIntegrity(): Boolean {
        val recorded = ledgerHash ?: return false
        if (recorded.length != 64 || actorUid.isBlank()) return false
        val expected = SecurityEngine.computeAdminWalletLedgerHash(
            entryId = id,
            entryType = entryType,
            direction = direction,
            amountInr = amountInr,
            feeCategory = feeCategory,
            bankAccountId = bankAccountId,
            referenceUtr = referenceUtr,
            status = status,
            actorUid = actorUid,
            previousHash = previousLedgerHash
        )
        return recorded.equals(expected, ignoreCase = true)
    }
}

data class AdminMonthlyIncomeBucket(
    val monthKey: String,
    val monthLabel: String,
    val postingFeesInr: Long,
    val bidFeesInr: Long,
    val sealedBidFeesInr: Long,
    val awardCommissionInr: Long,
    val totalIncomeInr: Long,
    val depositsInr: Long,
    val withdrawalsInr: Long,
    val escrowVolumeInr: Long,
    val gstPassThroughInr: Long
)

data class AdminIncomeSummary(
    val postingFeesInr: Long = 0L,
    val postingFeesCount: Int = 0,
    val bidFeesInr: Long = 0L,
    val bidFeesCount: Int = 0,
    val sealedBidFeesInr: Long = 0L,
    val sealedBidFeesCount: Int = 0,
    val awardCommissionInr: Long = 0L,
    val awardedCasesCount: Int = 0,
    val totalPlatformIncomeInr: Long = 0L,
    val totalDepositedInr: Long = 0L,
    val totalFeeSettledInr: Long = 0L,
    val totalWithdrawnCompletedInr: Long = 0L,
    val pendingWithdrawalsInr: Long = 0L,
    val adjustmentsNetInr: Long = 0L,
    val availableBalanceInr: Long = 0L,
    val unsettledPlatformFeesInr: Long = 0L,
    val escrowVolumeInr: Long = 0L,
    val escrowHeldInr: Long = 0L,
    val escrowReleasedInr: Long = 0L,
    val escrowRefundedInr: Long = 0L,
    val grossGstCollectedInr: Long = 0L,
    val refundedGstCreditInr: Long = 0L,
    val netGstLiabilityInr: Long = 0L,
    val bciEscrowFeeInr: Long = 0L,
    val advocatePayoutsSettledInr: Long = 0L,
    val advocatePayoutsPendingInr: Long = 0L,
    val verifiedWalletEntries: Int = 0,
    val tamperedWalletEntries: Int = 0,
    val sealedBidIsEstimated: Boolean = false,
    val monthlyBuckets: List<AdminMonthlyIncomeBucket> = emptyList()
)

enum class RoleWalletReportType(val title: String, val subtitle: String, val advocateOnly: Boolean = false) {
    STATEMENT(
        title = "Full Wallet Statement",
        subtitle = "Complete escrow, milestone, release & refund ledger"
    ),
    GST_INVOICES(
        title = "GST & Tax Invoices",
        subtitle = "Base fee, 18% GST, SAC 998211 & invoice references"
    ),
    REFUNDS_DISPUTES(
        title = "Refunds & Credit Notes",
        subtitle = "Disputed holds, reversals & credit note summary"
    ),
    BANK_ACCOUNTS(
        title = "Bank & UPI Vault Register",
        subtitle = "Masked accounts, IFSC, UPI & Admin verification status"
    ),
    WITHDRAWALS(
        title = "Withdrawal & Refund Payouts",
        subtitle = "Source, clearing status, UTR numbers & ₹0 payout fee audit",
        advocateOnly = false
    )
}

enum class AdminWalletReportType(val title: String, val subtitle: String) {
    INCOME_ALL(
        title = "Complete Platform Income Report",
        subtitle = "All platform fees, deposits, withdrawals & net balance"
    ),
    FEE_SOURCE(
        title = "Fee Source Breakdown",
        subtitle = "Case posting, bid fees, sealed bids & award commissions"
    ),
    MONTHLY_PL(
        title = "Monthly P&L Statement",
        subtitle = "Month-by-month income, treasury cashflow & escrow volume"
    ),
    WALLET_LEDGER(
        title = "Admin Wallet & Treasury Ledger",
        subtitle = "SHA-256 verified deposits, withdrawals, settlements & UTRs"
    ),
    GST_COMPLIANCE(
        title = "GST & BCI Rule 36 Audit",
        subtitle = "Pass-through GST separation & ₹0 escrow/dispute fee proof"
    ),
    BANK_ACCOUNTS(
        title = "Admin Treasury Bank & UPI Register",
        subtitle = "Masked Admin accounts, verification & security seals"
    ),
    ADVOCATE_PAYOUTS(
        title = "Advocate Payout Reconciliation",
        subtitle = "Settled, pending & rejected advocate withdrawals with UTR"
    )
}

