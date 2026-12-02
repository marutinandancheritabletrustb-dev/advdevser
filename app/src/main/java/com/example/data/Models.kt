package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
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
    RESPONSE_RECEIVED("RESPONSE_RECEIVED", "Response Received", 3),
    DISCUSSION("DISCUSSION", "Engagement Discussion", 4),
    CONFIRMED("CONFIRMED", "Engagement Confirmed", 5),
    IN_PROGRESS("IN_PROGRESS", "In Progress", 6),
    COMPLETED("COMPLETED", "Completed", 7),
    CLOSED("CLOSED", "Closed", 7);

    fun terminal(): Boolean = this == COMPLETED || this == CLOSED

    companion object {
        fun fromWire(raw: String?): EnquiryStatus =
            entries.firstOrNull { it.wireValue == raw } ?: SUBMITTED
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
    PENDING("PENDING", "Pending"),
    PAID("PAID", "Paid"),
    DISPUTED("DISPUTED", "Payment Issue / Disputed"),
    REFUND_REQUESTED("REFUND_REQUESTED", "Refund Requested"),
    REFUNDED("REFUNDED", "Refunded"),
    RESOLVED("RESOLVED", "Issue Resolved");

    companion object {
        fun fromWire(raw: String?): PaymentStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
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
    val blockedUserIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdvocateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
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
    val reviewStatus: String = "SUBMITTED",
    val reviewerNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LegalEnquiry(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val advocateId: String = "",
    val advocateName: String = "",
    val agentId: String? = null,
    val agentName: String? = null,
    val subject: String = "",
    val practiceArea: String = "",
    val description: String = "",
    val state: String = "",
    val district: String = "",
    val courtName: String? = null,
    val conflictParty: String? = null,
    val preferredChannel: String = "IN_APP_CHAT",
    val attachmentNames: List<String> = emptyList(),
    val status: String = "SUBMITTED",
    val advocateResponse: String? = null,
    val milestoneSummary: String? = null,
    val feeEstimateInr: Long? = null,
    val consentDeclared: Boolean = true,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val enquiryId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "CLIENT",
    val body: String = "",
    val attachmentName: String? = null,
    val attachmentType: String = "NONE",
    val readByRecipient: Boolean = false,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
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
    val paymentReference: String? = null,
    val issueNote: String? = null,
    val adminResolutionNote: String? = null,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ComplaintRecord(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val category: String = "OTHER",
    val description: String = "",
    val status: String = "OPEN",
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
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
    val complianceNotice: String = "BCI Rule 36 compliance mode active. Paid ranking, solicitation, public star ratings, and referral commissions remain disabled pending legal counsel approval.",
    val updatedBy: String = "system",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
