package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppPreferences
import com.example.core.BackupEngine
import com.example.core.DirectEmailConfig
import com.example.core.DirectEmailSender
import com.example.core.DisputeEngine
import com.example.core.EncodedAttachment
import com.example.core.IndiaLegalDirectoryData
import com.example.core.PaymentGatewayRegistry
import com.example.core.PaymentSecurityAuditor
import com.example.core.PendingRazorpaySession
import com.example.core.PreferencesManager
import com.example.core.RazorpayBackendClient
import com.example.core.RazorpayCheckoutBridge
import com.example.core.ResolvedLocation
import com.example.core.StorageScaleHelper
import com.razorpay.Checkout
import com.razorpay.PaymentData
import org.json.JSONObject
import com.example.data.AdminDatabaseTable
import com.example.data.AdminWalletDirection
import com.example.data.AdminWalletEntry
import com.example.data.AdminWalletEntryType
import com.example.data.AdminWalletFeeCategory
import com.example.data.AdminWalletStatus
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.AdvocateWalletSummary
import com.example.data.ClientRefundWalletSummary
import com.example.data.REFUND_WITHDRAWAL_MIN_AMOUNT_INR
import com.example.data.AppNotification
import com.example.data.AuditLog
import com.example.data.BackupFrequency
import com.example.data.BackupScheduleConfig
import com.example.data.BackupSnapshotRecord
import com.example.data.BackupTableOption
import com.example.data.BackupType
import com.example.data.BidStatus
import com.example.data.CaseBid
import com.example.data.CaseDiaryEntry
import com.example.data.CaseDocument
import com.example.data.CaseRequirement
import com.example.data.DiaryHearingRecord
import com.example.data.ChatMessage
import com.example.data.ClearingPaymentItem
import com.example.data.ComplaintRecord
import com.example.data.ComplaintStatus
import com.example.data.ConsentRecord
import com.example.data.DisputeEntry
import com.example.data.DisputeEvidenceCategory
import com.example.data.DisputeReasonCategory
import com.example.data.DisputeStage
import com.example.data.DocumentCategory
import com.example.data.EmailDeliveryMode
import com.example.data.EmailDeliveryStatus
import com.example.data.EmailEventType
import com.example.data.EmailOutboxRecord
import com.example.data.EmailSettings
import com.example.data.EngagementMilestone
import com.example.data.EnquiryStatus
import com.example.data.EnrichedCaseBid
import com.example.data.EscrowDispute
import com.example.data.GrievanceTrack
import com.example.data.HireAdvocateRepository
import com.example.data.LedgerIntegrityAuditResult
import com.example.data.LegalEnquiry
import com.example.data.MilestoneStatus
import com.example.data.PAYOUT_CLEARING_MILLIS
import com.example.data.PaymentGatewayProvider
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutMethod
import com.example.data.PayoutWithdrawal
import com.example.data.PlatformComplianceConfig
import com.example.data.ProposedBidMilestone
import com.example.data.RequirementBudgetType
import com.example.data.RequirementStatus
import com.example.data.RequirementUrgency
import com.example.data.SandboxCheckoutScenario
import com.example.data.SandboxPaymentMethod
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.VerificationDocument
import com.example.data.VerificationStatus
import com.example.data.WithdrawalStatus
import androidx.credentials.CredentialManager
import com.example.auth.RecentLoginRequiredException
import com.example.auth.SessionExpiredAfterSecurityChangeException
import com.example.auth.changeCurrentAccountPassword
import com.example.auth.linkPasswordToCurrentAccount
import com.example.auth.readCurrentAdminSecurityState
import com.example.auth.reauthenticateCurrentUserWithGoogle
import com.example.auth.reauthenticateCurrentUserWithPassword
import com.example.auth.refreshCurrentFirebaseUser
import com.example.auth.requestVerifiedEmailChange
import com.example.auth.sendCurrentEmailVerification
import com.example.auth.sendPasswordResetEmailTo
import com.example.data.AdminAccountOnboardingMode
import com.example.data.AdminAuthSecurityState
import com.example.data.AdminInviteRecord
import com.example.data.AdminRoleDoc
import com.example.data.PreRegisteredUserRecord
import com.example.data.ProvisionableRole
import com.example.ui.screens.PendingManualRegistration
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class AdvocateWithDistance(
    val advocate: AdvocateProfile,
    val distanceKm: Double
)

data class SearchFilters(
    val query: String = "",
    val practiceArea: String? = null,
    val selectedCaseTypes: Set<String> = emptySet(),
    val radiusKm: Int? = null, // null = All India, or 5, 10, 25, 50
    val stateFilter: String = "",
    val courtFilter: String = "",
    val languageFilter: String = "",
    val verifiedOnly: Boolean = false,
    val favoritesOnly: Boolean = false
) {
    val activeCaseTypeFilters: Set<String>
        get() = when {
            selectedCaseTypes.isNotEmpty() -> selectedCaseTypes
            !practiceArea.isNullOrBlank() -> setOf(practiceArea)
            else -> emptySet()
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HireAdvocateViewModel(
    private val repository: HireAdvocateRepository,
    private val preferencesManager: PreferencesManager,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String
) : ViewModel() {

    private companion object {
        const val TAG = "HireAdvocateVM"
        const val STOP_TIMEOUT = 5000L
    }

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _adminModeActive = MutableStateFlow(false)
    val adminModeActive: StateFlow<Boolean> = _adminModeActive.asStateFlow()

    private val _adminAuthSecurityState = MutableStateFlow(readCurrentAdminSecurityState())
    val adminAuthSecurityState: StateFlow<AdminAuthSecurityState> = _adminAuthSecurityState.asStateFlow()

    private val _adminProfileBusy = MutableStateFlow(false)
    val adminProfileBusy: StateFlow<Boolean> = _adminProfileBusy.asStateFlow()

    private val _adminSecurityFeedback = MutableStateFlow<Pair<Boolean, String>?>(null)
    val adminSecurityFeedback: StateFlow<Pair<Boolean, String>?> = _adminSecurityFeedback.asStateFlow()

    private val _pendingReauthReason = MutableStateFlow<String?>(null)
    val pendingReauthReason: StateFlow<String?> = _pendingReauthReason.asStateFlow()
    private val _pendingReauthError = MutableStateFlow<String?>(null)
    val pendingReauthError: StateFlow<String?> = _pendingReauthError.asStateFlow()
    private val _pendingEmailChangeTarget = MutableStateFlow<String?>(null)
    val pendingEmailChangeTarget: StateFlow<String?> = _pendingEmailChangeTarget.asStateFlow()
    private val _sessionReloginRequiredMessage = MutableStateFlow<String?>(null)
    val sessionReloginRequiredMessage: StateFlow<String?> = _sessionReloginRequiredMessage.asStateFlow()
    private var pendingReauthRetryAction: (() -> Unit)? = null

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isSubmittingRegistration = MutableStateFlow(false)
    val isSubmittingRegistration: StateFlow<Boolean> = _isSubmittingRegistration.asStateFlow()

    // Super Admin Dynamic DB Truncate State
    private val _adminDbUsersCount = MutableStateFlow(0)
    val adminDbUsersCount: StateFlow<Int> = _adminDbUsersCount.asStateFlow()

    private val _adminDbTableCounts = MutableStateFlow<Map<AdminDatabaseTable, Int>>(emptyMap())
    val adminDbTableCounts: StateFlow<Map<AdminDatabaseTable, Int>> = _adminDbTableCounts.asStateFlow()

    private val _adminDbCountsLoading = MutableStateFlow(false)
    val adminDbCountsLoading: StateFlow<Boolean> = _adminDbCountsLoading.asStateFlow()

    private val _adminDbTruncating = MutableStateFlow(false)
    val adminDbTruncating: StateFlow<Boolean> = _adminDbTruncating.asStateFlow()

    // Super Admin Backup & Payment Ledger Integrity Audit State
    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    private val _lastBackupExportJson = MutableStateFlow<String?>(null)
    val lastBackupExportJson: StateFlow<String?> = _lastBackupExportJson.asStateFlow()

    private val _ledgerAuditResult = MutableStateFlow<LedgerIntegrityAuditResult?>(null)
    val ledgerAuditResult: StateFlow<LedgerIntegrityAuditResult?> = _ledgerAuditResult.asStateFlow()

    // Super Admin Direct Email Dispatch State
    private val _emailBusy = MutableStateFlow(false)
    val emailBusy: StateFlow<Boolean> = _emailBusy.asStateFlow()

    private val _emailDispatchFeedback = MutableStateFlow<Pair<Boolean, String>?>(null)
    val emailDispatchFeedback: StateFlow<Pair<Boolean, String>?> = _emailDispatchFeedback.asStateFlow()

    private var dueBackupCheckedThisSession = false

    private val _searchFilters = MutableStateFlow(SearchFilters())
    val searchFilters: StateFlow<SearchFilters> = _searchFilters.asStateFlow()

    private val _activeLocation = MutableStateFlow(
        ResolvedLocation(
            latitude = 21.1702,
            longitude = 72.8311,
            city = "Surat",
            district = "Surat",
            state = "Gujarat",
            pinCode = "395001",
            fromGps = false
        )
    )
    val activeLocation: StateFlow<ResolvedLocation> = _activeLocation.asStateFlow()

    private val _selectedEnquiryId = MutableStateFlow<String?>(null)

    val preferences: StateFlow<AppPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), AppPreferences())

    private val _profileRetryTrigger = MutableStateFlow(0)

    private fun <T> Flow<T>.toSafeUiState(
        label: String,
        retryOnAuthRace: Boolean = true
    ): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .retryWhen { cause, attempt ->
                if (!retryOnAuthRace || attempt >= 2L) return@retryWhen false
                val firestoreError = generateSequence(cause) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && cause is CancellationException) return@retryWhen false
                val code = firestoreError?.code
                val shouldRetry = code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                    code == FirebaseFirestoreException.Code.UNAVAILABLE
                if (shouldRetry) {
                    Log.w(TAG, "Transient $code observing $label (attempt ${attempt + 1}/2). Retrying after token check.")
                    if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                        code == FirebaseFirestoreException.Code.UNAUTHENTICATED
                    ) {
                        repository.ensureAuthTokenReady(currentUserId, forceRefresh = true)
                    }
                    delay(450L * (attempt + 1))
                    true
                } else {
                    false
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    // Core User & Compliance Streams
    val userProfileState: StateFlow<UiState<UserProfile?>> =
        _profileRetryTrigger.flatMapLatest {
            repository.observeUserProfile(currentUserId)
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .onStart { emit(UiState.Loading) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing user profile", rootError)
                    emit(UiState.Error(rootError.localizedMessage ?: "Failed to load user profile"))
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    fun retryAccountSync() {
        viewModelScope.launch {
            repository.ensureAuthTokenReady(currentUserId, forceRefresh = true)
            _profileRetryTrigger.value += 1
            repository.claimPendingOnboardingAndSyncEmail().onSuccess { activationMsg ->
                if (!activationMsg.isNullOrBlank()) {
                    showMessage(activationMsg)
                }
            }
            val admin = repository.checkIsAdmin(currentUserId)
            _isAdmin.value = admin
            _adminAuthSecurityState.value = readCurrentAdminSecurityState()
        }
    }

    val complianceConfig: StateFlow<PlatformComplianceConfig> =
        repository.observeComplianceConfig()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(PlatformComplianceConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), PlatformComplianceConfig())

    // Public Advocate Directory with Real Coordinate Distance Calculation
    val publicAdvocatesState: StateFlow<UiState<List<AdvocateProfile>>> =
        repository.observePublicAdvocates().toSafeUiState("advocates")

    val filteredNearbyAdvocates: StateFlow<UiState<List<AdvocateWithDistance>>> =
        combine(publicAdvocatesState, activeLocation, searchFilters, userProfileState) { advState, loc, filters, profileState ->
            when (advState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(advState.message)
                is UiState.Success -> {
                    val q = filters.query.trim().lowercase()
                    val favIds = (profileState as? UiState.Success)?.data?.favoriteAdvocateIds?.toSet() ?: emptySet()
                    val filtered = advState.data
                        .map { adv ->
                            val dist = IndiaLegalDirectoryData.calculateDistanceKm(
                                loc.latitude,
                                loc.longitude,
                                adv.latitude,
                                adv.longitude
                            )
                            AdvocateWithDistance(adv, dist)
                        }
                        .filter { item ->
                            val adv = item.advocate
                            val matchesQuery = q.isEmpty() ||
                                adv.fullName.lowercase().contains(q) ||
                                adv.enrollmentNumber.lowercase().contains(q) ||
                                adv.city.lowercase().contains(q) ||
                                adv.district.lowercase().contains(q) ||
                                adv.state.lowercase().contains(q) ||
                                adv.pinCode.lowercase().contains(q) ||
                                adv.practiceAreas.any { it.lowercase().contains(q) } ||
                                adv.courts.any { it.lowercase().contains(q) } ||
                                adv.languages.any { it.lowercase().contains(q) }
                            val matchesArea = com.example.core.IndianCaseTypeCatalog.matchesAnySelection(
                                advocateAreas = adv.practiceAreas,
                                selectedFilters = filters.activeCaseTypeFilters
                            )
                            val matchesRadius = filters.radiusKm == null || item.distanceKm <= filters.radiusKm
                            val matchesState = filters.stateFilter.isBlank() ||
                                adv.state.contains(filters.stateFilter.trim(), ignoreCase = true)
                            val matchesCourt = filters.courtFilter.isBlank() ||
                                adv.courts.any { it.contains(filters.courtFilter.trim(), ignoreCase = true) }
                            val matchesLang = filters.languageFilter.isBlank() ||
                                adv.languages.any { it.contains(filters.languageFilter.trim(), ignoreCase = true) }
                            val matchesVerified = !filters.verifiedOnly || adv.verificationStatus == "VERIFIED"
                            val matchesFavorite = !filters.favoritesOnly || adv.id in favIds
                            matchesQuery && matchesArea && matchesRadius && matchesState && matchesCourt && matchesLang && matchesVerified && matchesFavorite
                        }
                        .sortedBy { it.distanceKm }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    // Verified Post-Completion Advocate Reviews
    val allReviewsState: StateFlow<UiState<List<AdvocateReview>>> =
        repository.observeAllReviews().toSafeUiState("reviews")

    // DPDP Consent Ledger
    val myConsentsState: StateFlow<UiState<List<ConsentRecord>>> =
        repository.observeMyConsents(currentUserId).toSafeUiState("consents")

    // Own Advocate Profile & Verification Docs
    val myAdvocateProfileState: StateFlow<UiState<AdvocateProfile?>> =
        repository.observeMyAdvocateProfile(currentUserId).toSafeUiState("my advocate profile")

    val myVerificationDocs: StateFlow<List<VerificationDocument>> =
        repository.observeVerificationDocs(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    // Enquiries, Messages, Payments, Complaints for Current User
    val myEnquiriesState: StateFlow<UiState<List<LegalEnquiry>>> =
        repository.observeMyEnquiries(currentUserId).toSafeUiState("enquiries")

    // Role-gated private Advocate Case Diary (zero Firestore reads for non-advocates)
    val caseDiaryState: StateFlow<UiState<List<CaseDiaryEntry>>> =
        userProfileState
            .map { (it as? UiState.Success)?.data?.role?.equals("ADVOCATE", ignoreCase = true) == true }
            .distinctUntilChanged()
            .flatMapLatest { isAdv ->
                if (!isAdv) {
                    flowOf(emptyList())
                } else {
                    repository.observeCaseDiary(currentUserId)
                }
            }
            .toSafeUiState("case diary")

    val diaryCounts: StateFlow<com.example.core.DiaryBucketCounts> =
        caseDiaryState
            .map { state ->
                val list = (state as? UiState.Success)?.data.orEmpty()
                com.example.core.CaseDiaryHelper.computeCounts(list)
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT),
                com.example.core.DiaryBucketCounts()
            )

    val myPaymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        repository.observeMyPayments(currentUserId).toSafeUiState("payments")

    val myPayoutMethodsState: StateFlow<UiState<List<PayoutMethod>>> =
        repository.observeMyPayoutMethods(currentUserId).toSafeUiState("payout methods")

    val myWithdrawalsState: StateFlow<UiState<List<PayoutWithdrawal>>> =
        repository.observeMyWithdrawals(currentUserId).toSafeUiState("withdrawals")

    val myDisputesState: StateFlow<UiState<List<EscrowDispute>>> =
        repository.observeMyDisputes(currentUserId).toSafeUiState("escrow disputes")

    private val _selectedDisputeId = MutableStateFlow<String?>(null)
    val selectedDisputeEntriesState: StateFlow<UiState<List<DisputeEntry>>> =
        combine(_selectedDisputeId, _isAdmin) { dispId, admin -> dispId to admin }
            .flatMapLatest { (dispId, admin) ->
                if (dispId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    repository.observeDisputeEntries(dispId, admin)
                }
            }
            .toSafeUiState("dispute entries")

    val advocateWalletSummary: StateFlow<AdvocateWalletSummary> =
        combine(myPaymentsState, myWithdrawalsState, myDisputesState) { payState, wdState, dispState ->
            val payments = (payState as? UiState.Success)?.data.orEmpty()
                .filter { it.advocateId == currentUserId }
            val withdrawals = (wdState as? UiState.Success)?.data.orEmpty()
                .filter { it.resolvedWithdrawalSource == "FEE_EARNINGS" }
            val disputes = (dispState as? UiState.Success)?.data.orEmpty()
            val disputesByPayment = disputes.groupBy { it.paymentId }
            val nowMs = System.currentTimeMillis()

            val escrowLockedInr = payments
                .filter { PaymentStatus.fromWire(it.status) == PaymentStatus.ESCROW_FUNDED }
                .sumOf { it.effectiveTotalInr }

            val clearingItems = payments.mapNotNull { pay ->
                val st = PaymentStatus.fromWire(pay.status)
                val wasFunded = pay.escrowFundedAt != null || pay.releasedAt != null || !pay.gatewayTransactionId.isNullOrBlank()
                val isEligible = st == PaymentStatus.RELEASED ||
                    st == PaymentStatus.PAID ||
                    st == PaymentStatus.PARTIALLY_REFUNDED ||
                    (st == PaymentStatus.RESOLVED && wasFunded)
                val net = pay.netReleasedInr
                val linkedDisputes = disputesByPayment[pay.id].orEmpty()
                val frozenByDispute = linkedDisputes.any { d ->
                    !DisputeStage.fromWire(d.stage).isClosed || d.chargebackHold
                }
                val coolingOffMax = linkedDisputes.maxOfOrNull { it.coolingOffUntilMillis } ?: 0L
                if (!isEligible || net <= 0L || frozenByDispute) {
                    null
                } else {
                    val releasedMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMs
                    val unlockAtMs = maxOf(releasedMs + PAYOUT_CLEARING_MILLIS, coolingOffMax)
                    val cleared = ((pay.clearingReleasedEarly == true) && nowMs >= coolingOffMax) || (nowMs >= unlockAtMs)
                    val remainingMs = if (cleared) 0L else (unlockAtMs - nowMs).coerceAtLeast(0L)
                    ClearingPaymentItem(
                        payment = pay,
                        netInr = net,
                        releasedAtMillis = releasedMs,
                        unlockAtMillis = unlockAtMs,
                        cleared = cleared,
                        remainingMillis = remainingMs
                    )
                }
            }.sortedBy { it.unlockAtMillis }

            val pendingClearingInr = clearingItems.filter { !it.cleared }.sumOf { it.netInr }
            val totalClearedLifetimeInr = clearingItems.filter { it.cleared }.sumOf { it.netInr }
            val inProcessingPayoutInr = withdrawals
                .filter { WithdrawalStatus.fromWire(it.status) in listOf(WithdrawalStatus.REQUESTED, WithdrawalStatus.PROCESSING) }
                .sumOf { it.amountInr }
            val totalWithdrawnInr = withdrawals
                .filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.SETTLED }
                .sumOf { it.amountInr }
            val availableToWithdrawInr = (totalClearedLifetimeInr - inProcessingPayoutInr - totalWithdrawnInr)
                .coerceAtLeast(0L)

            AdvocateWalletSummary(
                availableToWithdrawInr = availableToWithdrawInr,
                pendingClearingInr = pendingClearingInr,
                escrowLockedInr = escrowLockedInr,
                inProcessingPayoutInr = inProcessingPayoutInr,
                totalWithdrawnInr = totalWithdrawnInr,
                totalClearedLifetimeInr = totalClearedLifetimeInr,
                clearingItems = clearingItems
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), AdvocateWalletSummary())

    val clientRefundWalletSummary: StateFlow<ClientRefundWalletSummary> =
        combine(myPaymentsState, myWithdrawalsState, myDisputesState) { payState, wdState, dispState ->
            val payments = (payState as? UiState.Success)?.data.orEmpty()
                .filter { it.clientId == currentUserId }
            val withdrawals = (wdState as? UiState.Success)?.data.orEmpty()
                .filter { it.resolvedWithdrawalSource == "DISPUTE_REFUND" }
            val disputes = (dispState as? UiState.Success)?.data.orEmpty()
            val disputesByPayment = disputes.groupBy { it.paymentId }

            var totalCreditedRefundsInr = 0L
            var frozenRefundHoldInr = 0L
            val refundPayments = mutableListOf<PaymentRecord>()

            for (pay in payments) {
                val st = PaymentStatus.fromWire(pay.status)
                val refunded = when {
                    st == PaymentStatus.PARTIALLY_REFUNDED -> (pay.refundedAmountInr ?: 0L).coerceIn(0L, pay.effectiveTotalInr)
                    st == PaymentStatus.REFUNDED -> (pay.refundedAmountInr?.takeIf { it > 0L } ?: pay.effectiveTotalInr).coerceIn(0L, pay.effectiveTotalInr)
                    else -> 0L
                }
                if (refunded <= 0L) continue
                refundPayments.add(pay)
                val linkedDisputes = disputesByPayment[pay.id].orEmpty()
                val frozen = linkedDisputes.any { d ->
                    !DisputeStage.fromWire(d.stage).isClosed || d.chargebackHold
                }
                if (frozen) {
                    frozenRefundHoldInr += refunded
                } else {
                    totalCreditedRefundsInr += refunded
                }
            }

            val inProcessingPayoutInr = withdrawals
                .filter { WithdrawalStatus.fromWire(it.status) in listOf(WithdrawalStatus.REQUESTED, WithdrawalStatus.PROCESSING) }
                .sumOf { it.amountInr }
            val totalWithdrawnInr = withdrawals
                .filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.SETTLED }
                .sumOf { it.amountInr }
            val availableToWithdrawInr = (totalCreditedRefundsInr - inProcessingPayoutInr - totalWithdrawnInr)
                .coerceAtLeast(0L)

            ClientRefundWalletSummary(
                totalRefundedLifetimeInr = totalCreditedRefundsInr,
                frozenRefundHoldInr = frozenRefundHoldInr,
                inProcessingPayoutInr = inProcessingPayoutInr,
                totalWithdrawnInr = totalWithdrawnInr,
                availableToWithdrawInr = availableToWithdrawInr,
                eligibleRefundCount = refundPayments.size
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ClientRefundWalletSummary())

    val myComplaintsState: StateFlow<UiState<List<ComplaintRecord>>> =
        repository.observeMyComplaints(currentUserId).toSafeUiState("complaints")

    val myNotificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeMyNotifications(currentUserId).toSafeUiState("notifications")

    val activeChatMessages: StateFlow<UiState<List<ChatMessage>>> =
        combine(_selectedEnquiryId, _isAdmin) { enqId, admin -> enqId to admin }
            .flatMapLatest { (enqId, admin) ->
                if (enqId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    repository.observeMessages(enqId, currentUserId, admin)
                }
            }
            .toSafeUiState("messages")

    private val _selectedWorkspaceEnquiryId = MutableStateFlow<String?>(null)
    val workspaceMilestonesState: StateFlow<UiState<List<EngagementMilestone>>> =
        combine(_selectedWorkspaceEnquiryId, _isAdmin) { enqId, admin -> enqId to admin }
            .flatMapLatest { (enqId, admin) ->
                if (enqId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    repository.observeMilestones(enqId, admin)
                }
            }
            .toSafeUiState("milestones")

    val workspaceDocumentsState: StateFlow<UiState<List<CaseDocument>>> =
        combine(_selectedWorkspaceEnquiryId, _isAdmin) { enqId, admin -> enqId to admin }
            .flatMapLatest { (enqId, admin) ->
                if (enqId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    repository.observeCaseDocuments(enqId, admin)
                }
            }
            .toSafeUiState("case documents")

    // Super Admin Real-Time Monitoring Streams (Activated ONLY when isAdmin == true)
    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllUsersForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all users")

    val adminAdvocatesState: StateFlow<UiState<List<AdvocateProfile>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllAdvocatesForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all advocates")

    private val _selectedAdminAdvocateId = MutableStateFlow<String?>(null)
    val selectedAdminAdvocateDocsState: StateFlow<UiState<List<VerificationDocument>>> =
        combine(_selectedAdminAdvocateId, _isAdmin) { advId, admin -> advId to admin }
            .flatMapLatest { (advId, admin) ->
                if (!admin || advId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    repository.observeVerificationDocs(advId)
                }
            }
            .toSafeUiState("advocate verification documents")

    val adminEnquiriesState: StateFlow<UiState<List<LegalEnquiry>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllEnquiriesForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all enquiries")

    val adminPaymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllPaymentsForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all payments")

    val adminComplaintsState: StateFlow<UiState<List<ComplaintRecord>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllComplaintsForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all complaints")

    val adminAuditLogsState: StateFlow<UiState<List<AuditLog>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAuditLogsForAdmin() else flowOf(emptyList())
        }.toSafeUiState("audit logs")

    val adminNotificationsState: StateFlow<UiState<List<AppNotification>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAdminNotifications() else flowOf(emptyList())
        }.toSafeUiState("admin notifications")

    val adminWithdrawalsState: StateFlow<UiState<List<PayoutWithdrawal>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllWithdrawalsForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all withdrawals")

    val adminPayoutMethodsState: StateFlow<UiState<List<PayoutMethod>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllPayoutMethodsForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all bank & upi methods")

    val adminWalletEntriesState: StateFlow<UiState<List<AdminWalletEntry>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAdminWalletTransactions() else flowOf(emptyList())
        }.toSafeUiState("admin wallet ledger")

    val adminDisputesState: StateFlow<UiState<List<EscrowDispute>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllDisputesForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all escrow disputes")

    val backupScheduleState: StateFlow<BackupScheduleConfig> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeBackupSchedule() else flowOf(BackupScheduleConfig())
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(BackupScheduleConfig())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), BackupScheduleConfig())

    val backupSnapshotsState: StateFlow<List<BackupSnapshotRecord>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeBackupSnapshots() else flowOf(emptyList())
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val emailSettingsState: StateFlow<EmailSettings> =
        repository.observeEmailSettings()
            .catch { e ->
                if (e is CancellationException) throw e
                emit(EmailSettings())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), EmailSettings())

    val adminEmailOutboxState: StateFlow<UiState<List<EmailOutboxRecord>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllEmailOutboxForAdmin() else flowOf(emptyList())
        }.toSafeUiState("email outbox")

    val myEmailHistoryState: StateFlow<UiState<List<EmailOutboxRecord>>> =
        repository.observeMyEmailHistory(currentUserId).toSafeUiState("my email notifications")

    // Case Market (Requirement Posting & Advocate Bidding) Streams
    private val _selectedRequirementId = MutableStateFlow<String?>(null)
    val selectedRequirementId: StateFlow<String?> = _selectedRequirementId.asStateFlow()

    private val _advocateMarketSubTabHint = MutableStateFlow<String?>(null)
    val advocateMarketSubTabHint: StateFlow<String?> = _advocateMarketSubTabHint.asStateFlow()

    private val _openRequirementsLimit = MutableStateFlow(StorageScaleHelper.MARKET_PAGE_SIZE)
    private val _isLoadingMoreOpenRequirements = MutableStateFlow(false)
    val isLoadingMoreOpenRequirements: StateFlow<Boolean> = _isLoadingMoreOpenRequirements.asStateFlow()

    val openCaseRequirementsState: StateFlow<UiState<List<CaseRequirement>>> =
        _openRequirementsLimit.flatMapLatest { limit ->
            repository.observeOpenCaseRequirements(limit)
                .onEach { _isLoadingMoreOpenRequirements.value = false }
        }.toSafeUiState("open case requirements")

    val hasMoreOpenRequirements: StateFlow<Boolean> =
        combine(openCaseRequirementsState, _openRequirementsLimit) { state, limit ->
            val count = (state as? UiState.Success)?.data?.size ?: 0
            count >= limit.toInt() && limit < StorageScaleHelper.MARKET_MAX_WINDOW
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

    fun loadMoreOpenCaseRequirements() {
        val current = _openRequirementsLimit.value
        if (current >= StorageScaleHelper.MARKET_MAX_WINDOW || _isLoadingMoreOpenRequirements.value) return
        _isLoadingMoreOpenRequirements.value = true
        _openRequirementsLimit.value = (current + StorageScaleHelper.MARKET_PAGE_SIZE)
            .coerceAtMost(StorageScaleHelper.MARKET_MAX_WINDOW)
    }

    val myCaseRequirementsState: StateFlow<UiState<List<CaseRequirement>>> =
        repository.observeMyCaseRequirements(currentUserId).toSafeUiState("my case requirements")

    val myCaseBidsState: StateFlow<UiState<List<CaseBid>>> =
        repository.observeMyBids(currentUserId).toSafeUiState("my case bids")

    val adminAllRequirementsState: StateFlow<UiState<List<CaseRequirement>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllCaseRequirementsForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all case requirements")

    val adminAllBidsState: StateFlow<UiState<List<CaseBid>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllBidsForAdmin() else flowOf(emptyList())
        }.toSafeUiState("all case bids")

    // Admin Profile, Team Registry & Onboarding Streams
    val myAdminProfileState: StateFlow<UiState<AdminRoleDoc?>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeMyAdminProfile(currentUserId) else flowOf(null)
        }.toSafeUiState("admin profile")

    val adminTeamListState: StateFlow<UiState<List<AdminRoleDoc>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllAdmins() else flowOf(emptyList())
        }.toSafeUiState("admin team")

    val adminInvitesState: StateFlow<UiState<List<AdminInviteRecord>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAdminInvites() else flowOf(emptyList())
        }.toSafeUiState("admin invites")

    val preRegisteredUsersState: StateFlow<UiState<List<PreRegisteredUserRecord>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observePreRegisteredUsers() else flowOf(emptyList())
        }.toSafeUiState("pre-registered users")

    private val rawSelectedRequirementBidsState: StateFlow<UiState<List<CaseBid>>> =
        combine(
            _selectedRequirementId,
            myCaseRequirementsState,
            adminAllRequirementsState,
            _isAdmin
        ) { reqId, myReqsState, adminReqsState, admin ->
            if (reqId.isNullOrBlank()) {
                null
            } else {
                val myReq = (myReqsState as? UiState.Success)?.data?.firstOrNull { it.id == reqId }
                val admReq = (adminReqsState as? UiState.Success)?.data?.firstOrNull { it.id == reqId }
                val ownerId = myReq?.clientId ?: admReq?.clientId ?: currentUserId
                val authorized = admin || myReq != null || ownerId == currentUserId
                if (authorized) Triple(reqId, ownerId, admin) else null
            }
        }.flatMapLatest { querySpec ->
            if (querySpec == null) {
                flowOf(emptyList())
            } else {
                repository.observeBidsForRequirement(
                    requirementId = querySpec.first,
                    ownerClientId = querySpec.second,
                    isAdmin = querySpec.third
                )
            }
        }.toSafeUiState("requirement bids")

    val selectedRequirementBidsState: StateFlow<UiState<List<EnrichedCaseBid>>> =
        combine(
            rawSelectedRequirementBidsState,
            _selectedRequirementId,
            myCaseRequirementsState,
            adminAllRequirementsState,
            openCaseRequirementsState
        ) { bidsState, reqId, myReqsState, adminReqsState, openReqsState ->
            val req = (myReqsState as? UiState.Success)?.data?.firstOrNull { it.id == reqId }
                ?: (adminReqsState as? UiState.Success)?.data?.firstOrNull { it.id == reqId }
                ?: (openReqsState as? UiState.Success)?.data?.firstOrNull { it.id == reqId }
            bidsState to req
        }.combine(
            combine(publicAdvocatesState, allReviewsState, complianceConfig, _isAdmin) { advState, revState, cfg, admin ->
                QuadEnrichContext(
                    advocates = (advState as? UiState.Success)?.data.orEmpty().associateBy { it.id },
                    reviewsByAdvocate = (revState as? UiState.Success)?.data.orEmpty().groupBy { it.advocateId },
                    config = cfg,
                    isAdmin = admin
                )
            }
        ) { (bidsState, req), ctx ->
            when (bidsState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(bidsState.message)
                is UiState.Success -> {
                    val enriched = bidsState.data.map { bid ->
                        val adv = ctx.advocates[bid.advocateId]
                        val revs = ctx.reviewsByAdvocate[bid.advocateId].orEmpty()
                        val liveRating = if (revs.isNotEmpty()) {
                            revs.map { it.rating.toDouble() }.average()
                        } else {
                            bid.advocateRating
                        }
                        val liveReviews = if (revs.isNotEmpty()) revs.size else bid.advocateTotalReviews.toInt()
                        val liveLat = adv?.latitude ?: bid.advocateLatitude
                        val liveLon = adv?.longitude ?: bid.advocateLongitude
                        val reqLat = req?.latitude ?: _activeLocation.value.latitude
                        val reqLon = req?.longitude ?: _activeLocation.value.longitude
                        val liveDistKm = IndiaLegalDirectoryData.calculateDistanceKm(reqLat, reqLon, liveLat, liveLon)
                        val liveAddr = if (adv != null) {
                            listOfNotNull(
                                adv.chamberAddress?.trim()?.takeIf { it.isNotBlank() },
                                adv.officeAddress.trim().takeIf { it.isNotBlank() },
                                "${adv.city}, ${adv.district}, ${adv.state} ${adv.pinCode}".trim()
                            ).distinct().joinToString(" • ").ifBlank { bid.advocateChamberAddress }
                        } else {
                            bid.advocateChamberAddress
                        }
                        val revealContact = ctx.config.revealBidderContactBeforeAward ||
                            BidStatus.fromWire(bid.status) == BidStatus.AWARDED ||
                            ctx.isAdmin
                        EnrichedCaseBid(
                            bid = bid,
                            advocateProfile = adv,
                            liveDistanceKm = liveDistKm,
                            liveRating = liveRating,
                            liveReviewCount = liveReviews,
                            liveVerified = adv?.let { it.verificationStatus == VerificationStatus.VERIFIED.wireValue } ?: bid.advocateVerified,
                            liveChamberAddress = liveAddr,
                            liveContactPhone = if (revealContact) bid.advocateContactPhone else null,
                            liveContactEmail = if (revealContact) bid.advocateContactEmail else null
                        )
                    }
                    UiState.Success(enriched)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    private data class QuadEnrichContext(
        val advocates: Map<String, AdvocateProfile>,
        val reviewsByAdvocate: Map<String, List<AdvocateReview>>,
        val config: PlatformComplianceConfig,
        val isAdmin: Boolean
    )

    init {
        viewModelScope.launch {
            repository.claimPendingOnboardingAndSyncEmail().onSuccess { activationMsg ->
                if (!activationMsg.isNullOrBlank()) {
                    showMessage(activationMsg)
                }
            }
            val admin = repository.checkIsAdmin(currentUserId)
            _isAdmin.value = admin
            _adminAuthSecurityState.value = readCurrentAdminSecurityState()
            if (admin) {
                repository.recordAuditLog(
                    actorRole = "ADMIN",
                    action = "ADMIN_SESSION_VERIFIED",
                    category = "SECURITY",
                    severity = "INFO",
                    targetId = currentUserId,
                    details = "Super Admin authenticated ($currentUserEmail)"
                )
            }
        }
        viewModelScope.launch {
            preferencesManager.preferencesFlow.collect { prefs ->
                if (!_activeLocation.value.fromGps) {
                    val currentLoc = _activeLocation.value
                    val matchedPreset = com.example.core.IndiaLocationDirectory.resolveLocation(
                        cityOrDistrict = prefs.manualCity,
                        stateName = prefs.manualState
                    )
                    val resolvedPin = when {
                        matchedPreset != null -> matchedPreset.pinCode
                        currentLoc.city.equals(prefs.manualCity, ignoreCase = true) -> currentLoc.pinCode
                        else -> ""
                    }
                    _activeLocation.value = ResolvedLocation(
                        latitude = prefs.manualLat,
                        longitude = prefs.manualLng,
                        city = prefs.manualCity,
                        district = matchedPreset?.district ?: prefs.manualCity,
                        state = prefs.manualState,
                        pinCode = resolvedPin,
                        fromGps = false
                    )
                }
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun setAdminMode(active: Boolean) {
        if (_isAdmin.value) {
            _adminModeActive.value = active
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            preferencesManager.setLanguage(code)
            if ((userProfileState.value as? UiState.Success)?.data != null) {
                repository.updateUserProfile(preferredLanguage = code)
            }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setDarkTheme(enabled)
        }
    }

    fun setLocation(loc: ResolvedLocation) {
        _activeLocation.value = loc
        viewModelScope.launch {
            preferencesManager.setManualLocation(
                city = loc.city,
                state = loc.state,
                lat = loc.latitude,
                lng = loc.longitude,
                useGps = loc.fromGps
            )
        }
    }

    fun updateFilters(transform: (SearchFilters) -> SearchFilters) {
        _searchFilters.value = transform(_searchFilters.value)
    }

    fun openChatForEnquiry(enquiryId: String?) {
        _selectedEnquiryId.value = enquiryId
    }

    // ==================== USER & ROLE MUTATIONS ====================

    fun completeOnboardingRole(
        role: UserRole,
        displayName: String,
        phone: String?,
        city: String?,
        state: String?,
        agencyName: String? = null,
        agentLicenseNote: String? = null
    ) {
        viewModelScope.launch {
            val lang = preferences.value.languageCode
            val existing = (userProfileState.value as? UiState.Success)?.data
            if (existing != null && !_isAdmin.value && existing.role != role.wireValue) {
                showMessage("Only Super Admin can change your account role after registration.")
                return@launch
            }
            val res = if (existing == null) {
                repository.createUserProfile(
                    displayName = displayName.ifBlank { currentUserDisplayName },
                    email = currentUserEmail,
                    phone = phone,
                    role = role,
                    preferredLanguage = lang,
                    city = city ?: activeLocation.value.city,
                    district = city ?: activeLocation.value.district,
                    state = state ?: activeLocation.value.state,
                    agencyName = agencyName,
                    agentLicenseNote = agentLicenseNote
                )
            } else {
                repository.updateUserProfile(
                    displayName = displayName.ifBlank { existing.displayName },
                    phone = phone,
                    role = role,
                    city = city,
                    state = state,
                    agencyName = agencyName,
                    agentLicenseNote = agentLicenseNote
                )
            }
            res.onSuccess { showMessage("Account role set to ${role.name}") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to save account profile") }
        }
    }

    fun submitManualRegistration(
        registration: PendingManualRegistration,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmittingRegistration.value = true
            try {
                preferencesManager.setLanguage(registration.preferredLanguage)
                val existingUser = (userProfileState.value as? UiState.Success)?.data
                val existingAdvocate = (myAdvocateProfileState.value as? UiState.Success)?.data
                val requestedRole = when (registration) {
                    is PendingManualRegistration.Client -> UserRole.CLIENT
                    is PendingManualRegistration.Advocate -> UserRole.ADVOCATE
                    is PendingManualRegistration.Agent -> UserRole.AGENT
                }
                if (existingUser != null && !_isAdmin.value && existingUser.role != requestedRole.wireValue) {
                    showMessage("This account is already registered as ${existingUser.role}. Only Super Admin can change roles after registration.")
                    onComplete(false)
                    return@launch
                }

                val userResult = when (registration) {
                    is PendingManualRegistration.Client -> {
                        if (existingUser == null) {
                            repository.createUserProfile(
                                displayName = registration.displayName.ifBlank { currentUserDisplayName },
                                email = currentUserEmail,
                                phone = registration.phone,
                                role = UserRole.CLIENT,
                                preferredLanguage = registration.preferredLanguage,
                                city = registration.city,
                                district = registration.district,
                                state = registration.state
                            )
                        } else {
                            repository.updateUserProfile(
                                displayName = registration.displayName.ifBlank { existingUser.displayName },
                                phone = registration.phone,
                                role = UserRole.CLIENT,
                                preferredLanguage = registration.preferredLanguage,
                                city = registration.city,
                                district = registration.district,
                                state = registration.state
                            )
                        }
                    }

                    is PendingManualRegistration.Advocate -> {
                        val adv = registration.advocateProfile
                        val baseResult = if (existingUser == null) {
                            repository.createUserProfile(
                                displayName = registration.displayName.ifBlank { currentUserDisplayName },
                                email = currentUserEmail,
                                phone = registration.phone,
                                role = UserRole.ADVOCATE,
                                preferredLanguage = registration.preferredLanguage,
                                city = adv.city,
                                district = adv.district,
                                state = adv.state
                            )
                        } else {
                            repository.updateUserProfile(
                                displayName = registration.displayName.ifBlank { existingUser.displayName },
                                phone = registration.phone,
                                role = UserRole.ADVOCATE,
                                preferredLanguage = registration.preferredLanguage,
                                city = adv.city,
                                district = adv.district,
                                state = adv.state
                            )
                        }
                        if (baseResult.isSuccess) {
                            repository.saveAdvocateProfile(
                                advocateId = currentUserId,
                                profile = adv.copy(userId = currentUserId),
                                isExisting = existingAdvocate != null,
                                isAdminAction = false
                            )
                        } else {
                            baseResult
                        }
                    }

                    is PendingManualRegistration.Agent -> {
                        if (existingUser == null) {
                            repository.createUserProfile(
                                displayName = registration.displayName.ifBlank { currentUserDisplayName },
                                email = currentUserEmail,
                                phone = registration.phone,
                                role = UserRole.AGENT,
                                preferredLanguage = registration.preferredLanguage,
                                city = registration.city,
                                district = registration.district,
                                state = registration.state,
                                agencyName = registration.agencyName,
                                agentLicenseNote = registration.agentLicenseNote
                            )
                        } else {
                            repository.updateUserProfile(
                                displayName = registration.displayName.ifBlank { existingUser.displayName },
                                phone = registration.phone,
                                role = UserRole.AGENT,
                                preferredLanguage = registration.preferredLanguage,
                                city = registration.city,
                                district = registration.district,
                                state = registration.state,
                                agencyName = registration.agencyName,
                                agentLicenseNote = registration.agentLicenseNote
                            )
                        }
                    }
                }

                userResult.onSuccess {
                    // Record durable DPDP consent ledger entry upon registration
                    repository.recordDpdpConsent(
                        consentScope = "CORE_PLATFORM_AND_DPDP",
                        languageCode = registration.preferredLanguage
                    )
                    val roleLabel = when (registration) {
                        is PendingManualRegistration.Client -> "User / Client"
                        is PendingManualRegistration.Advocate -> "Advocate (submitted for verification)"
                        is PendingManualRegistration.Agent -> "Authorized Agent"
                    }
                    showMessage("Registration completed as $roleLabel.")
                    onComplete(true)
                }.onFailure { err ->
                    showMessage(err.localizedMessage ?: "Could not complete registration.")
                    onComplete(false)
                }
            } finally {
                _isSubmittingRegistration.value = false
            }
        }
    }

    fun recordDpdpConsent(scope: String = "CORE_PLATFORM_AND_DPDP") {
        viewModelScope.launch {
            val lang = preferences.value.languageCode
            repository.recordDpdpConsent(consentScope = scope, languageCode = lang)
                .onSuccess { showMessage("DPDP Consent ($scope) recorded with timestamp.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not save consent record") }
        }
    }

    fun withdrawDpdpConsent(consentId: String, scope: String) {
        viewModelScope.launch {
            repository.withdrawDpdpConsent(consentId, scope)
                .onSuccess { showMessage("Consent withdrawn under DPDP Act Section 6(4).") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not withdraw consent") }
        }
    }

    fun updateProfileSettings(displayName: String, phone: String, city: String, state: String) {
        viewModelScope.launch {
            repository.updateUserProfile(displayName = displayName, phone = phone, city = city, state = state)
                .onSuccess { showMessage("Profile updated") }
                .onFailure { showMessage(it.localizedMessage ?: "Update failed") }
        }
    }

    fun updateProfilePhoto(photoDataUri: String) {
        viewModelScope.launch {
            repository.updateUserProfile(photoUrl = photoDataUri)
                .onSuccess { showMessage("Profile photo updated across your account.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update profile photo") }
        }
    }

    fun toggleFavoriteAdvocate(advocateId: String, advocateName: String = "Advocate") {
        viewModelScope.launch {
            val current = (userProfileState.value as? UiState.Success)?.data?.favoriteAdvocateIds ?: emptyList()
            val isRemoving = advocateId in current
            val updated = if (isRemoving) {
                current.filterNot { it == advocateId }
            } else {
                (current + advocateId).distinct().take(100)
            }
            repository.updateUserProfile(favoriteAdvocateIds = updated)
                .onSuccess {
                    showMessage(if (isRemoving) "Removed $advocateName from Favorites." else "Saved $advocateName to Favorite Advocates.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update favorite advocates") }
        }
    }

    fun blockUser(targetUid: String) {
        viewModelScope.launch {
            val current = (userProfileState.value as? UiState.Success)?.data?.blockedUserIds ?: emptyList()
            val updated = (current + targetUid).distinct()
            repository.updateUserProfile(blockedUserIds = updated)
                .onSuccess { showMessage("Account blocked and logged for safety.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to block account") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            val current = (userProfileState.value as? UiState.Success)?.data?.blockedUserIds ?: emptyList()
            val updated = current.filterNot { it == targetUid }
            repository.updateUserProfile(blockedUserIds = updated)
                .onSuccess {
                    logSecurityAuditEvent("USER_UNBLOCKED", "Unblocked user $targetUid", "INFO")
                    showMessage("Account unblocked.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to unblock account") }
        }
    }

    fun blockOrUnblockEnquiryUser(enquiry: LegalEnquiry, targetUid: String, targetName: String, block: Boolean) {
        viewModelScope.launch {
            val threadResult = repository.setEnquiryThreadBlocked(enquiry.id, enquiry.blockedByUids, block)
            if (threadResult.isFailure) {
                showMessage(threadResult.exceptionOrNull()?.localizedMessage ?: "Could not update block status.")
                return@launch
            }
            val currentBlocked = (userProfileState.value as? UiState.Success)?.data?.blockedUserIds ?: emptyList()
            val updatedList = if (block) {
                (currentBlocked + targetUid).distinct()
            } else {
                currentBlocked.filterNot { it == targetUid }
            }
            repository.updateUserProfile(blockedUserIds = updatedList)
            logSecurityAuditEvent(
                action = if (block) "CHAT_USER_BLOCKED" else "CHAT_USER_UNBLOCKED",
                details = "${if (block) "Blocked" else "Unblocked"} $targetName ($targetUid) on enquiry ${enquiry.id}",
                severity = if (block) "WARNING" else "INFO"
            )
            showMessage(
                if (block) "$targetName has been blocked. Messaging on this case is now frozen."
                else "$targetName has been unblocked. Messaging resumed."
            )
        }
    }

    fun deleteAccountData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteOwnAccountData()
                .onSuccess {
                    showMessage("Account data deleted per DPDP policy.")
                    onComplete()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete account") }
        }
    }

    // ==================== ADVOCATE MUTATIONS ====================

    fun saveOwnAdvocateProfile(profile: AdvocateProfile) {
        viewModelScope.launch {
            val exists = (myAdvocateProfileState.value as? UiState.Success)?.data != null
            repository.saveAdvocateProfile(
                advocateId = currentUserId,
                profile = profile.copy(userId = currentUserId),
                isExisting = exists,
                isAdminAction = false
            ).onSuccess {
                showMessage("Professional advocate profile saved & submitted for verification.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not save advocate profile.")
            }
        }
    }

    fun updateAvailability(status: String, hours: String) {
        viewModelScope.launch {
            repository.updateAdvocateAvailability(currentUserId, status, hours)
                .onSuccess { showMessage("Availability updated to $status") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update availability") }
        }
    }

    fun uploadVerificationDoc(
        title: String,
        docType: String,
        fileName: String,
        enrollmentRef: String,
        attachment: com.example.core.EncodedAttachment? = null
    ) {
        viewModelScope.launch {
            repository.submitVerificationDoc(currentUserId, title, docType, fileName, enrollmentRef, attachment)
                .onSuccess { showMessage("Certificate submitted for Admin review.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to submit document") }
        }
    }

    fun updateVerificationDoc(
        existingDoc: VerificationDocument,
        title: String,
        docType: String,
        enrollmentRef: String,
        newAttachment: com.example.core.EncodedAttachment? = null
    ) {
        if (existingDoc.isApproved) {
            showMessage("Approved certificates are locked and cannot be edited.")
            return
        }
        viewModelScope.launch {
            repository.updateVerificationDoc(currentUserId, existingDoc, title, docType, enrollmentRef, newAttachment)
                .onSuccess {
                    val msg = if (existingDoc.isRevisionRequested || existingDoc.isRejected) {
                        "Updated certificate resubmitted for Admin review."
                    } else {
                        "Certificate details updated."
                    }
                    showMessage(msg)
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update document") }
        }
    }

    fun deleteVerificationDoc(doc: VerificationDocument) {
        if (doc.isApproved) {
            showMessage("Approved certificates are locked and cannot be removed.")
            return
        }
        viewModelScope.launch {
            repository.deleteVerificationDoc(currentUserId, doc)
                .onSuccess { showMessage("Document withdrawn from review.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to withdraw document") }
        }
    }

    // ==================== ENQUIRY & CHAT MUTATIONS ====================

    fun submitEnquiry(
        advocate: AdvocateProfile,
        subject: String,
        practiceArea: String,
        description: String,
        state: String,
        district: String,
        courtName: String,
        conflictParty: String,
        preferredChannel: String,
        attachmentNames: List<String>,
        attachments: List<EncodedAttachment> = emptyList(),
        onBehalfOfClientName: String? = null,
        onSuccess: (String) -> Unit = {}
    ) {
        if (advocate.id == currentUserId || advocate.userId == currentUserId) {
            showMessage("You cannot submit a legal enquiry to your own Advocate profile.")
            return
        }
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val isAgent = profile?.role == UserRole.AGENT.wireValue
            val clientName = if (isAgent && !onBehalfOfClientName.isNullOrBlank()) {
                onBehalfOfClientName.trim()
            } else {
                profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName
            }
            val mergedAttachmentNames = (attachmentNames + attachments.map { it.fileName }).distinct().take(10)
            repository.submitLegalEnquiry(
                clientId = currentUserId,
                clientName = clientName,
                clientPhotoUrl = profile?.photoUrl,
                advocate = advocate,
                agentId = if (isAgent) currentUserId else null,
                agentName = if (isAgent) (profile?.agencyName ?: profile?.displayName) else null,
                subject = subject,
                practiceArea = practiceArea,
                description = description,
                state = state,
                district = district,
                courtName = courtName,
                conflictParty = conflictParty,
                preferredChannel = preferredChannel,
                attachmentNames = mergedAttachmentNames
            ).onSuccess { enqId ->
                if (attachments.isNotEmpty()) {
                    val tempEnquiry = LegalEnquiry(
                        id = enqId,
                        clientId = currentUserId,
                        clientName = clientName,
                        advocateId = advocate.id,
                        advocateName = advocate.fullName,
                        participantUids = listOf(currentUserId, advocate.id).distinct()
                    )
                    val uploaderRole = if (isAgent) "AGENT" else "CLIENT"
                    attachments.forEach { file ->
                        repository.uploadCaseDocument(
                            enquiry = tempEnquiry,
                            uploaderName = clientName,
                            uploaderRole = uploaderRole,
                            uploaderPhotoUrl = profile?.photoUrl,
                            title = file.fileName.substringBeforeLast('.').ifBlank { file.fileName },
                            category = DocumentCategory.EVIDENCE,
                            attachment = file,
                            notes = "Attached during initial legal enquiry submission"
                        )
                    }
                }
                showMessage("Legal enquiry submitted to ${advocate.fullName}.")
                onSuccess(enqId)
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to submit enquiry")
            }
        }
    }

    fun advocateRespondEnquiry(
        enquiryId: String,
        status: EnquiryStatus,
        response: String,
        milestone: String,
        feeEstimateInr: Long?
    ) {
        viewModelScope.launch {
            repository.advocateUpdateEnquiry(enquiryId, status, response, milestone, feeEstimateInr)
                .onSuccess { showMessage("Enquiry updated to ${status.label}") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update enquiry") }
        }
    }

    fun clientAdvanceEnquiry(enquiryId: String, status: EnquiryStatus) {
        viewModelScope.launch {
            if (status.terminal()) {
                val payments = (myPaymentsState.value as? UiState.Success)?.data.orEmpty()
                    .filter { it.enquiryId == enquiryId }
                val activeEscrow = payments.firstOrNull { pay ->
                    val ps = PaymentStatus.fromWire(pay.status)
                    ps == PaymentStatus.ESCROW_FUNDED || ps == PaymentStatus.DISPUTED || ps == PaymentStatus.REFUND_REQUESTED
                }
                if (activeEscrow != null) {
                    showMessage(
                        "Cannot mark work ${status.label} while ${activeEscrow.invoiceNumber} is ${PaymentStatus.fromWire(activeEscrow.status).label}. Release escrow or resolve the dispute first."
                    )
                    return@launch
                }
                val activeDispute = (myDisputesState.value as? UiState.Success)?.data.orEmpty()
                    .firstOrNull { it.enquiryId == enquiryId && !DisputeStage.fromWire(it.stage).isTerminal() }
                if (activeDispute != null) {
                    showMessage("Cannot close work while Escrow Dispute ${activeDispute.caseNumber} is still active.")
                    return@launch
                }
            }
            repository.clientUpdateEnquiryStatus(enquiryId, status)
                .onSuccess {
                    if (status.terminal()) {
                        showMessage("Work marked ${status.label}. Chat & case vault are now archived (read-only).")
                    } else {
                        showMessage("Status updated to ${status.label}")
                    }
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update status") }
        }
    }

    fun sendMessage(
        enquiry: LegalEnquiry,
        body: String,
        attachment: EncodedAttachment? = null
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val senderName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName
            val senderRole = if (_adminModeActive.value && _isAdmin.value) "ADMIN" else (profile?.role ?: "CLIENT")
            repository.sendChatMessage(
                enquiry = enquiry,
                senderName = senderName,
                senderRole = senderRole,
                senderPhotoUrl = profile?.photoUrl,
                body = body,
                attachment = attachment
            ).onFailure { showMessage(it.localizedMessage ?: "Failed to send message") }
        }
    }

    fun markMessageRead(enquiryId: String, messageId: String) {
        viewModelScope.launch {
            repository.markMessageRead(enquiryId, messageId)
        }
    }

    fun uploadCaseDocument(
        enquiry: LegalEnquiry,
        title: String,
        category: DocumentCategory,
        attachment: EncodedAttachment,
        notes: String?
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val uploaderName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName
            val uploaderRole = if (_adminModeActive.value && _isAdmin.value) "ADMIN" else (profile?.role ?: "CLIENT")
            repository.uploadCaseDocument(
                enquiry = enquiry,
                uploaderName = uploaderName,
                uploaderRole = uploaderRole,
                uploaderPhotoUrl = profile?.photoUrl,
                title = title,
                category = category,
                attachment = attachment,
                notes = notes
            ).onSuccess {
                showMessage("Uploaded '${attachment.fileName}' to Case Document Vault.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not upload case document")
            }
        }
    }

    fun deleteCaseDocument(enquiryId: String, docId: String) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val role = if (_adminModeActive.value && _isAdmin.value) "ADMIN" else (profile?.role ?: "CLIENT")
            repository.deleteCaseDocument(enquiryId, docId, role)
                .onSuccess { showMessage("Document removed from Case Vault.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not remove document") }
        }
    }

    fun submitAdvocateReview(enquiry: LegalEnquiry, rating: Int, comment: String?) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val clientName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName
            repository.submitAdvocateReview(
                enquiry = enquiry,
                clientName = clientName,
                clientPhotoUrl = profile?.photoUrl,
                rating = rating,
                comment = comment
            ).onSuccess {
                showMessage("Thank you! Your $rating★ rating for ${enquiry.advocateName} has been saved.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not submit review")
            }
        }
    }

    // ==================== FREELANCING WORKSPACE: MILESTONES & DIGITAL AGREEMENT ====================

    fun openMatterWorkspace(enquiryId: String) {
        _selectedWorkspaceEnquiryId.value = enquiryId
        _selectedEnquiryId.value = enquiryId
    }

    fun createMilestone(
        enquiry: LegalEnquiry,
        title: String,
        scopeDescription: String,
        amountInr: Long,
        dueLabel: String,
        maxRevisions: Int,
        orderIndex: Int
    ) {
        viewModelScope.launch {
            repository.createMilestone(enquiry, title, scopeDescription, amountInr, dueLabel, maxRevisions, orderIndex)
                .onSuccess { showMessage("Milestone '$title' added to proposal.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to create milestone") }
        }
    }

    fun deleteProposedMilestone(enquiryId: String, milestoneId: String) {
        viewModelScope.launch {
            repository.deleteProposedMilestone(enquiryId, milestoneId)
                .onSuccess { showMessage("Proposed milestone removed.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not remove milestone") }
        }
    }

    fun advocateUpdateMilestoneWork(
        enquiryId: String,
        milestoneId: String,
        nextStatus: MilestoneStatus,
        deliverableNote: String?,
        deliverableFileName: String?
    ) {
        viewModelScope.launch {
            repository.advocateUpdateMilestoneWork(enquiryId, milestoneId, nextStatus, deliverableNote, deliverableFileName)
                .onSuccess { showMessage("Milestone updated: ${nextStatus.label}") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update milestone") }
        }
    }

    fun clientRequestMilestoneRevision(
        enquiryId: String,
        milestone: EngagementMilestone,
        revisionFeedback: String
    ) {
        viewModelScope.launch {
            repository.clientRequestMilestoneRevision(enquiryId, milestone, revisionFeedback)
                .onSuccess { showMessage("Revision request sent to Advocate.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not request revision") }
        }
    }

    fun signDigitalAgreement(
        enquiry: LegalEnquiry,
        isAdvocateSigner: Boolean,
        termsText: String,
        totalFeeInr: Long,
        maxRevisions: Int,
        includeAdvocateLogo: Boolean = false,
        agreementLogoUrl: String? = null
    ) {
        viewModelScope.launch {
            repository.signDigitalAgreement(
                enquiry = enquiry,
                isAdvocateSigner = isAdvocateSigner,
                termsText = termsText,
                totalFeeInr = totalFeeInr,
                maxRevisions = maxRevisions,
                includeAdvocateLogo = includeAdvocateLogo,
                agreementLogoUrl = agreementLogoUrl
            )
                .onSuccess { showMessage("Digital Engagement Agreement signed & sealed with SHA-256.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to sign digital agreement") }
        }
    }

    fun updateAdvocateChamberLogo(logoDataUri: String?) {
        viewModelScope.launch {
            repository.updateAdvocateChamberLogo(logoDataUri)
                .onSuccess {
                    showMessage(if (logoDataUri.isNullOrBlank()) "Chamber logo removed from advocate profile." else "Advocate chamber logo saved for legal agreements.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update chamber logo") }
        }
    }

    fun updateEnquiryAgreementLogo(enquiryId: String, logoDataUri: String?, includeLogo: Boolean) {
        viewModelScope.launch {
            repository.updateEnquiryAgreementLogo(enquiryId, logoDataUri, includeLogo)
                .onSuccess {
                    showMessage(if (includeLogo) "Agreement letterhead updated with Advocate logo." else "Agreement logo hidden from letterhead.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update agreement letterhead logo") }
        }
    }

    fun updateEnquiryCourtTracking(
        enquiryId: String,
        courtName: String?,
        cnrNumber: String?,
        stateCourtCode: String?,
        sciCategoryCode: String?,
        isPil: Boolean
    ) {
        viewModelScope.launch {
            repository.updateEnquiryCourtTracking(
                enquiryId = enquiryId,
                courtName = courtName,
                cnrNumber = cnrNumber,
                stateCourtCode = stateCourtCode,
                sciCategoryCode = sciCategoryCode,
                isPil = isPil
            )
                .onSuccess {
                    showMessage("eCourts CNR & court filing details saved.")
                }
                .onFailure {
                    showMessage(it.localizedMessage ?: "Could not update court tracking details")
                }
        }
    }

    // ==================== ADVOCATE PRIVATE eCOURTS CASE DIARY ====================

    fun saveCaseDiaryEntry(
        entry: CaseDiaryEntry,
        syncLinkedEnquiryDate: Boolean = true,
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveCaseDiaryEntry(entry, syncLinkedEnquiryDate)
                .onSuccess { id ->
                    showMessage(
                        if (entry.id.isBlank()) "Case added to your Case Diary."
                        else "Case Diary details updated."
                    )
                    onSaved(id)
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not save case diary entry") }
        }
    }

    fun logDiaryHearing(
        entry: CaseDiaryEntry,
        record: DiaryHearingRecord,
        nextStage: String,
        nextHearingDate: String?,
        nextPurpose: String?,
        nextItemNo: String?,
        markDisposed: Boolean = false,
        syncNextDateToClient: Boolean = true,
        onLogged: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.logDiaryHearing(
                entry = entry,
                record = record,
                nextStage = nextStage,
                nextHearingDate = nextHearingDate,
                nextPurpose = nextPurpose,
                nextItemNo = nextItemNo,
                markDisposed = markDisposed,
                syncNextDateToClient = syncNextDateToClient
            )
                .onSuccess {
                    showMessage(
                        when {
                            markDisposed -> "Case marked Disposed and recorded in hearing history."
                            syncNextDateToClient && !entry.linkedEnquiryId.isNullOrBlank() ->
                                "Hearing logged. Next date synced to client matter."
                            else -> "Hearing logged & next date updated in your diary."
                        }
                    )
                    onLogged()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not log hearing") }
        }
    }

    fun deleteCaseDiaryEntry(diaryId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCaseDiaryEntry(diaryId)
                .onSuccess {
                    showMessage("Case removed from diary.")
                    onDeleted()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not remove case from diary") }
        }
    }

    // ==================== TWO-WAY SANDBOX ESCROW PAYMENTS & COMPLAINTS ====================

    fun createInvoice(
        enquiry: LegalEnquiry,
        amountInr: Long,
        description: String,
        applyGst18: Boolean = false,
        milestoneId: String? = null,
        milestoneTitle: String? = null
    ) {
        if (!complianceConfig.value.paymentsModuleEnabled) {
            showMessage("Payments module is currently paused by Super Admin.")
            return
        }
        val role = (userProfileState.value as? UiState.Success)?.data?.role ?: ""
        if (role != "ADMIN" && (role != "ADVOCATE" || enquiry.advocateId != currentUserId)) {
            showMessage("Only the assigned Advocate or Super Admin can issue an invoice.")
            return
        }
        viewModelScope.launch {
            repository.createPaymentRecord(enquiry, amountInr, description, role, applyGst18, milestoneId, milestoneTitle)
                .onSuccess { showMessage("Pro GST Invoice recorded (Sandbox Mode).") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to record invoice") }
        }
    }

    fun fundMilestoneEscrow(
        enquiry: LegalEnquiry,
        milestone: EngagementMilestone,
        applyGst18: Boolean,
        paymentMethod: SandboxPaymentMethod,
        sandboxScenario: SandboxCheckoutScenario = SandboxCheckoutScenario.INSTANT_SUCCESS,
        payerHint: String = "",
        idempotencyKey: String? = null
    ) {
        if (!complianceConfig.value.paymentsModuleEnabled) {
            showMessage("Payments module is currently paused by Super Admin.")
            return
        }
        if (enquiry.clientId != currentUserId) {
            showMessage("Only the client on this matter can authorize milestone escrow funding.")
            return
        }
        viewModelScope.launch {
            val providerWire = complianceConfig.value.paymentGatewayProvider
            repository.clientFundEscrowForMilestone(
                enquiry = enquiry,
                milestone = milestone,
                applyGst18 = applyGst18,
                paymentMethod = paymentMethod,
                gatewayProviderWire = providerWire,
                sandboxScenario = sandboxScenario,
                payerHint = payerHint,
                idempotencyKeyOverride = idempotencyKey
            )
                .onSuccess { showMessage("Sandbox Escrow funded! ₹0 real charge — Order ID & SHA-256 receipt sealed.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not fund escrow") }
        }
    }

    fun fundPendingInvoiceEscrow(
        payment: PaymentRecord,
        paymentMethod: SandboxPaymentMethod,
        sandboxScenario: SandboxCheckoutScenario = SandboxCheckoutScenario.INSTANT_SUCCESS,
        payerHint: String = "",
        idempotencyKey: String? = null
    ) {
        if (!complianceConfig.value.paymentsModuleEnabled) {
            showMessage("Payments module is currently paused by Super Admin.")
            return
        }
        if (payment.clientId != currentUserId) {
            showMessage("Only the billed client can fund this invoice.")
            return
        }
        viewModelScope.launch {
            val providerWire = complianceConfig.value.paymentGatewayProvider
            repository.clientFundPendingInvoiceEscrow(
                payment = payment,
                paymentMethod = paymentMethod,
                gatewayProviderWire = providerWire,
                sandboxScenario = sandboxScenario,
                payerHint = payerHint,
                idempotencyKeyOverride = idempotencyKey
            )
                .onSuccess { updated ->
                    showMessage("Escrow Vault funded (Sandbox) • Order ${updated.gatewayOrderId ?: payment.invoiceNumber} sealed with SHA-256.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not fund escrow") }
        }
    }

    private val _razorpayBusy = MutableStateFlow(false)
    val razorpayBusy: StateFlow<Boolean> = _razorpayBusy.asStateFlow()

    fun startRazorpayCheckoutForPendingInvoice(activity: Activity, payment: PaymentRecord) {
        if (_razorpayBusy.value) return
        if (!complianceConfig.value.paymentsModuleEnabled) {
            showMessage("Payments module is currently paused by Super Admin.")
            return
        }
        if (PaymentGatewayProvider.fromWire(complianceConfig.value.paymentGatewayProvider) != PaymentGatewayProvider.RAZORPAY) {
            showMessage("Razorpay gateway is not currently enabled by Super Admin.")
            return
        }
        if (payment.clientId != currentUserId) {
            showMessage("Only the billed client can pay this invoice.")
            return
        }
        if (PaymentStatus.fromWire(payment.status) != PaymentStatus.PENDING) {
            showMessage("Invoice ${payment.invoiceNumber} is already funded or settled.")
            return
        }
        val workerUrl = complianceConfig.value.razorpayWorkerUrl.trim()
        if (RazorpayBackendClient.normalizeAndValidateBaseUrl(workerUrl) == null) {
            showMessage("Razorpay Cloudflare Worker URL is not configured yet. Ask Admin to set it in Admin → Payments.")
            return
        }
        val callerUid = currentUserId
        if (callerUid.isBlank()) {
            showMessage("Please sign in to proceed with Razorpay checkout.")
            return
        }
        viewModelScope.launch {
            _razorpayBusy.value = true
            val idemKey = PaymentGatewayRegistry.newIdempotencyKey()
            val expectedAmountInr = payment.effectiveTotalInr
            val orderRes = RazorpayBackendClient.createOrder(
                rawBaseUrl = workerUrl,
                amountInr = expectedAmountInr,
                invoiceNumber = payment.invoiceNumber,
                enquiryId = payment.enquiryId,
                paymentDocId = payment.id,
                milestoneId = payment.milestoneId,
                idempotencyKey = idemKey
            )
            val order = orderRes.getOrNull()
            if (order == null) {
                _razorpayBusy.value = false
                showMessage(orderRes.exceptionOrNull()?.localizedMessage ?: "Could not create Razorpay order.")
                return@launch
            }
            if (order.amountInr != expectedAmountInr || order.amountPaise != expectedAmountInr * 100L) {
                _razorpayBusy.value = false
                showMessage("Order amount mismatch detected. Checkout cancelled for safety.")
                return@launch
            }
            RazorpayCheckoutBridge.beginSession(
                PendingRazorpaySession(
                    payment = payment,
                    callerUid = callerUid,
                    orderId = order.orderId,
                    expectedAmountInr = expectedAmountInr,
                    idempotencyKey = idemKey,
                    workerUrl = workerUrl,
                    mode = order.mode
                )
            )
            try {
                val checkout = Checkout()
                checkout.setKeyID(order.keyId)
                val profile = (userProfileState.value as? UiState.Success)?.data
                val options = JSONObject().apply {
                    put("name", "Hire Advocate")
                    put("description", "Invoice ${payment.invoiceNumber} (${order.mode.uppercase()} Mode)")
                    put("order_id", order.orderId)
                    put("currency", order.currency)
                    put("amount", order.amountPaise)
                    put("theme", JSONObject().apply { put("color", "#0D223E") })
                    put("prefill", JSONObject().apply {
                        if (!profile?.email.isNullOrBlank()) put("email", profile?.email)
                        if (!profile?.phone.isNullOrBlank()) put("contact", profile?.phone)
                    })
                    put("notes", JSONObject().apply {
                        put("invoiceNumber", payment.invoiceNumber)
                        put("enquiryId", payment.enquiryId)
                        put("paymentDocId", payment.id)
                    })
                }
                checkout.open(activity, options)
            } catch (e: Exception) {
                RazorpayCheckoutBridge.clear()
                _razorpayBusy.value = false
                showMessage(e.localizedMessage ?: "Unable to launch Razorpay Checkout.")
            }
        }
    }

    fun handleRazorpayPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        val session = RazorpayCheckoutBridge.consumeSession()
        if (session == null) {
            _razorpayBusy.value = false
            return
        }
        if (session.isExpired()) {
            _razorpayBusy.value = false
            showMessage("Checkout session expired for security. Please start a fresh payment.")
            return
        }
        if (session.callerUid != currentUserId || session.payment.clientId != currentUserId) {
            _razorpayBusy.value = false
            showMessage("Account mismatch detected on payment callback. No invoice updated.")
            return
        }
        if (session.expectedAmountInr != session.payment.effectiveTotalInr) {
            _razorpayBusy.value = false
            showMessage("Invoice amount mismatch detected on callback. No invoice updated.")
            return
        }
        val payId = paymentData?.paymentId?.takeIf { it.isNotBlank() } ?: razorpayPaymentId.orEmpty()
        val ordId = paymentData?.orderId?.takeIf { it.isNotBlank() } ?: session.orderId
        val sig = paymentData?.signature.orEmpty()
        if (ordId != session.orderId) {
            _razorpayBusy.value = false
            showMessage("Order ID mismatch detected. No invoice updated.")
            return
        }
        if (payId.isBlank() || sig.isBlank()) {
            _razorpayBusy.value = false
            showMessage("Razorpay response missing payment ID or signature. No invoice updated.")
            return
        }
        viewModelScope.launch {
            val verifyRes = RazorpayBackendClient.verifyPayment(
                rawBaseUrl = session.workerUrl,
                orderId = ordId,
                paymentId = payId,
                signature = sig,
                expectedAmountInr = session.expectedAmountInr,
                paymentDocId = session.payment.id,
                enquiryId = session.payment.enquiryId
            )
            val verified = verifyRes.getOrNull()
            if (verified == null) {
                _razorpayBusy.value = false
                showMessage("Server verification failed: ${verifyRes.exceptionOrNull()?.localizedMessage ?: "Unknown error"}")
                return@launch
            }
            repository.clientRecordVerifiedRazorpayFunding(
                payment = session.payment,
                verification = verified,
                idempotencyKey = session.idempotencyKey,
                expectedOrderId = session.orderId
            ).onSuccess {
                showMessage("Razorpay ${verified.mode.uppercase()} payment verified! Ref: ${verified.paymentId}")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Payment verified by Razorpay, but failed to update ledger.")
            }
            _razorpayBusy.value = false
        }
    }

    fun handleRazorpayPaymentError(code: Int, description: String?) {
        RazorpayCheckoutBridge.clear()
        _razorpayBusy.value = false
        val msg = description?.takeIf { it.isNotBlank() } ?: "Checkout cancelled (code $code)."
        showMessage("Razorpay: $msg")
    }

    fun releaseEscrowToAdvocate(payment: PaymentRecord) {
        viewModelScope.launch {
            repository.clientReleaseEscrow(payment)
                .onSuccess { showMessage("Escrow released to ${payment.advocateName} & ledger sealed.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not release escrow") }
        }
    }

    fun issueAdvocateRefundToClient(payment: PaymentRecord, refundAmountInr: Long, refundReason: String) {
        viewModelScope.launch {
            repository.advocateIssueRefundToClient(payment, refundAmountInr, refundReason)
                .onSuccess { showMessage("Refund of ₹$refundAmountInr issued to ${payment.clientName} with Credit Note.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not issue refund") }
        }
    }

    fun updatePaymentByClient(payment: PaymentRecord, status: PaymentStatus, reference: String?, issueNote: String?) {
        viewModelScope.launch {
            repository.clientUpdatePayment(payment, status, reference, issueNote)
                .onSuccess { showMessage("Payment updated: ${status.label}") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update payment") }
        }
    }

    fun acknowledgePaymentByAdvocate(payment: PaymentRecord, reference: String?) {
        viewModelScope.launch {
            repository.advocateAcknowledgePayment(payment, reference)
                .onSuccess { showMessage("Invoice marked as Paid (Received).") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to mark invoice as paid") }
        }
    }

    fun logSecurityAuditEvent(action: String, details: String, severity: String = "INFO") {
        viewModelScope.launch {
            val role = if (_adminModeActive.value && _isAdmin.value) "ADMIN"
            else (userProfileState.value as? UiState.Success)?.data?.role ?: "CLIENT"
            repository.recordAuditLog(
                actorRole = role,
                action = action,
                category = "SECURITY",
                severity = severity,
                targetId = currentUserId,
                details = details
            )
        }
    }

    fun submitComplaint(
        targetUserId: String,
        targetName: String,
        category: String,
        description: String,
        grievanceTrack: GrievanceTrack? = null
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val reporterName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName
            val role = profile?.role ?: "CLIENT"
            repository.fileComplaint(reporterName, role, targetUserId, targetName, category, description, grievanceTrack)
                .onSuccess { ticketId ->
                    showMessage("Grievance ticket $ticketId filed with Grievance Officer (24–48 hr SLA).")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not file grievance") }
        }
    }

    // ==================== SUPER ADMIN ACTIONS ====================

    fun adminToggleUserStatus(user: UserProfile) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            val nextStatus = if (user.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
            repository.adminUpdateUserStatus(user.id.ifBlank { user.userId }, nextStatus, user.displayName)
                .onSuccess { showMessage("${user.displayName} is now $nextStatus") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update user") }
        }
    }

    fun selectAdminAdvocateForDocs(advocateId: String?) {
        _selectedAdminAdvocateId.value = advocateId?.takeIf { it.isNotBlank() }
    }

    fun adminVerifyAdvocate(
        advocate: AdvocateProfile,
        status: VerificationStatus,
        note: String,
        listedPublicly: Boolean? = null
    ) {
        if (!_isAdmin.value) return
        val advId = advocate.id.ifBlank { advocate.userId }
        if (advId.isBlank()) {
            showMessage("Advocate document ID is missing.")
            return
        }
        viewModelScope.launch {
            repository.adminVerifyAdvocate(advId, advocate.fullName, status, note, listedPublicly)
                .onSuccess { showMessage("${advocate.fullName} marked ${status.label}") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update verification") }
        }
    }

    fun adminToggleAdvocateListing(advocate: AdvocateProfile, listedPublicly: Boolean) {
        if (!_isAdmin.value) return
        val advId = advocate.id.ifBlank { advocate.userId }
        if (advId.isBlank()) {
            showMessage("Advocate document ID is missing.")
            return
        }
        viewModelScope.launch {
            repository.adminSetAdvocateListing(advId, advocate.fullName, listedPublicly)
                .onSuccess {
                    showMessage(
                        if (listedPublicly) "${advocate.fullName} is now listed publicly."
                        else "${advocate.fullName} hidden from public directory."
                    )
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update public listing") }
        }
    }

    fun adminReviewVerificationDoc(
        advocate: AdvocateProfile,
        doc: VerificationDocument,
        reviewStatus: String,
        reviewerNote: String?,
        revisionReasons: List<String> = emptyList()
    ) {
        if (!_isAdmin.value) return
        val advId = advocate.id.ifBlank { advocate.userId }
        val docId = doc.id
        if (advId.isBlank() || docId.isBlank()) {
            showMessage("Document reference is incomplete.")
            return
        }
        viewModelScope.launch {
            repository.adminReviewVerificationDoc(
                advocateId = advId,
                advocateName = advocate.fullName,
                docId = docId,
                documentTitle = doc.documentTitle,
                reviewStatus = reviewStatus,
                reviewerNote = reviewerNote,
                revisionReasons = revisionReasons
            ).onSuccess {
                val msg = when (reviewStatus.uppercase()) {
                    "APPROVED" -> "'${doc.documentTitle}' approved and locked."
                    "REVISION_REQUESTED" -> "Revision requested for '${doc.documentTitle}'."
                    "REJECTED" -> "'${doc.documentTitle}' rejected."
                    else -> "'${doc.documentTitle}' updated."
                }
                showMessage(msg)
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to review verification document")
            }
        }
    }

    fun adminOnboardAdvocate(profile: AdvocateProfile, linkedUserId: String? = null) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            val id = linkedUserId?.trim()?.takeIf { it.isNotBlank() }
                ?: "adv_${java.util.UUID.randomUUID().toString().replace("-", "").take(14)}"
            repository.saveAdvocateProfile(
                advocateId = id,
                profile = profile.copy(userId = id),
                isExisting = false,
                isAdminAction = true
            ).onSuccess {
                showMessage("Saved ${profile.fullName} into verified directory.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not onboard advocate")
            }
        }
    }

    fun adminResolvePayment(
        payment: PaymentRecord,
        status: PaymentStatus,
        note: String,
        refundAmountInr: Long? = null
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminResolvePayment(payment, status, note, refundAmountInr)
                .onSuccess { showMessage("Arbitration complete: ${status.label}") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to arbitrate payment") }
        }
    }

    fun adminUpdateComplaint(
        complaintId: String,
        status: ComplaintStatus,
        note: String,
        actionTaken: String? = null,
        assignedOfficer: String? = null
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdateComplaint(complaintId, status, note, actionTaken, assignedOfficer)
                .onSuccess { showMessage("Grievance $complaintId updated to ${status.label}") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update grievance") }
        }
    }

    fun adminSaveCompliance(config: PlatformComplianceConfig) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminSaveComplianceConfig(config)
                .onSuccess { showMessage("Case Market & compliance settings saved & logged.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to save compliance settings") }
        }
    }

    // ==================== REAL-TIME NOTIFICATIONS ====================

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead(notificationIds: List<String>) {
        if (notificationIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(notificationIds)
                .onSuccess { showMessage("All notifications marked as read.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not mark notifications as read") }
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            repository.deleteNotification(notificationId)
                .onSuccess { showMessage("Notification removed.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not delete notification") }
        }
    }

    // ==================== ADVOCATE PAYOUTS & WITHDRAWALS ====================

    private fun currentOwnerRoleWire(): String {
        val role = (userProfileState.value as? UiState.Success)?.data?.role?.uppercase().orEmpty()
        return if (role in setOf("CLIENT", "ADVOCATE", "AGENT")) role else "ADVOCATE"
    }

    private fun currentOwnerDisplayName(): String {
        return (myAdvocateProfileState.value as? UiState.Success)?.data?.fullName
            ?.takeIf { it.isNotBlank() }
            ?: (userProfileState.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: currentUserDisplayName
    }

    fun addBankPayoutMethod(
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        ifscCode: String,
        accountType: String,
        setAsDefault: Boolean
    ) {
        viewModelScope.launch {
            repository.saveBankPayoutMethod(
                accountHolderName = accountHolderName,
                bankName = bankName,
                accountNumber = accountNumber,
                ifscCode = ifscCode,
                accountType = accountType,
                setAsDefault = setAsDefault,
                ownerRole = currentOwnerRoleWire(),
                ownerName = currentOwnerDisplayName()
            ).onSuccess {
                showMessage("Bank account saved securely (masked + SHA-256 sealed). Pending Admin verification.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not save bank account")
            }
        }
    }

    fun addUpiPayoutMethod(
        accountHolderName: String,
        upiId: String,
        setAsDefault: Boolean
    ) {
        viewModelScope.launch {
            repository.saveUpiPayoutMethod(
                accountHolderName = accountHolderName,
                upiId = upiId,
                setAsDefault = setAsDefault,
                ownerRole = currentOwnerRoleWire(),
                ownerName = currentOwnerDisplayName()
            ).onSuccess {
                showMessage("UPI ID saved securely (SHA-256 sealed). Pending Admin verification.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not save UPI ID")
            }
        }
    }

    fun updateBankPayoutMethod(
        existing: PayoutMethod,
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        ifscCode: String,
        accountType: String,
        setAsDefault: Boolean
    ) {
        viewModelScope.launch {
            repository.updateBankPayoutMethod(
                existing = existing,
                accountHolderName = accountHolderName,
                bankName = bankName,
                accountNumber = accountNumber,
                ifscCode = ifscCode,
                accountType = accountType,
                setAsDefault = setAsDefault
            ).onSuccess {
                showMessage("Bank account updated. Verification reset to Pending for security.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not update bank account")
            }
        }
    }

    fun updateUpiPayoutMethod(
        existing: PayoutMethod,
        accountHolderName: String,
        upiId: String,
        setAsDefault: Boolean
    ) {
        viewModelScope.launch {
            repository.updateUpiPayoutMethod(
                existing = existing,
                accountHolderName = accountHolderName,
                upiId = upiId,
                setAsDefault = setAsDefault
            ).onSuccess {
                showMessage("UPI ID updated. Verification reset to Pending for security.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not update UPI ID")
            }
        }
    }

    fun setDefaultPayoutMethod(methodId: String) {
        viewModelScope.launch {
            repository.setDefaultPayoutMethod(methodId)
                .onSuccess { showMessage("Default Bank/UPI method updated.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update default method") }
        }
    }

    fun deletePayoutMethod(methodId: String) {
        viewModelScope.launch {
            val activeWithdrawals = (myWithdrawalsState.value as? UiState.Success)?.data.orEmpty()
            repository.deletePayoutMethod(methodId, activeWithdrawals, actorRole = currentOwnerRoleWire())
                .onSuccess { showMessage("Bank/UPI method removed from your vault.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not remove method") }
        }
    }

    fun adminReviewPayoutMethod(
        method: PayoutMethod,
        decision: com.example.data.PayoutVerificationStatus,
        rejectionReason: String? = null
    ) {
        viewModelScope.launch {
            val adminName = (userProfileState.value as? UiState.Success)?.data?.displayName
                ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName
            repository.adminReviewPayoutMethod(
                method = method,
                decision = decision,
                adminName = adminName,
                rejectionReason = rejectionReason
            ).onSuccess {
                val msg = when (decision) {
                    com.example.data.PayoutVerificationStatus.VERIFIED -> "Verified ${method.destinationLabel}."
                    com.example.data.PayoutVerificationStatus.REJECTED -> "Rejected ${method.destinationLabel}."
                    com.example.data.PayoutVerificationStatus.PENDING -> "Verification reset to Pending."
                }
                showMessage(msg)
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not update verification status")
            }
        }
    }

    fun adminDeletePayoutMethod(method: PayoutMethod) {
        viewModelScope.launch {
            repository.adminDeletePayoutMethod(method)
                .onSuccess { showMessage("Removed ${method.destinationLabel}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not remove account") }
        }
    }

    // ==================== ADMIN PERSONAL WALLET & TREASURY ACTIONS ====================

    fun adminAddTreasuryBank(
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        ifscCode: String,
        accountType: String,
        setAsDefault: Boolean
    ) {
        viewModelScope.launch {
            val adminName = (userProfileState.value as? UiState.Success)?.data?.displayName
                ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName.ifBlank { "Super Admin" }
            repository.saveBankPayoutMethod(
                accountHolderName = accountHolderName,
                bankName = bankName,
                accountNumber = accountNumber,
                ifscCode = ifscCode,
                accountType = accountType,
                setAsDefault = setAsDefault,
                ownerRole = "ADMIN",
                ownerName = adminName
            ).onSuccess {
                showMessage("Admin treasury bank account saved & verified (SHA-256 sealed).")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not add Admin bank account")
            }
        }
    }

    fun adminAddTreasuryUpi(
        accountHolderName: String,
        upiId: String,
        setAsDefault: Boolean
    ) {
        viewModelScope.launch {
            val adminName = (userProfileState.value as? UiState.Success)?.data?.displayName
                ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName.ifBlank { "Super Admin" }
            repository.saveUpiPayoutMethod(
                accountHolderName = accountHolderName,
                upiId = upiId,
                setAsDefault = setAsDefault,
                ownerRole = "ADMIN",
                ownerName = adminName
            ).onSuccess {
                showMessage("Admin treasury UPI saved & verified (SHA-256 sealed).")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not add Admin UPI ID")
            }
        }
    }

    fun adminAddWalletMoney(
        amountInr: Long,
        bankMethod: PayoutMethod?,
        referenceUtr: String?,
        note: String?,
        availableBalanceInr: Long
    ) {
        viewModelScope.launch {
            val entries = (adminWalletEntriesState.value as? UiState.Success)?.data.orEmpty()
            val adminName = (userProfileState.value as? UiState.Success)?.data?.displayName
                ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName.ifBlank { "Super Admin" }
            repository.addAdminWalletTransaction(
                entryType = AdminWalletEntryType.DEPOSIT,
                direction = AdminWalletDirection.CREDIT,
                amountInr = amountInr,
                feeCategory = AdminWalletFeeCategory.TREASURY_DEPOSIT,
                bankAccountId = bankMethod?.id,
                bankAccountLabel = bankMethod?.destinationLabel,
                referenceUtr = referenceUtr,
                note = note,
                status = AdminWalletStatus.COMPLETED,
                actorName = adminName,
                currentAvailableBalanceInr = availableBalanceInr,
                previousLedgerHash = entries.firstOrNull()?.ledgerHash
            ).onSuccess {
                showMessage("₹$amountInr added to Admin Wallet (SHA-256 sealed).")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not add funds")
            }
        }
    }

    fun adminWithdrawWalletMoney(
        amountInr: Long,
        bankMethod: PayoutMethod,
        referenceUtr: String?,
        markCompletedImmediately: Boolean,
        note: String?,
        availableBalanceInr: Long
    ) {
        viewModelScope.launch {
            val entries = (adminWalletEntriesState.value as? UiState.Success)?.data.orEmpty()
            val adminName = (userProfileState.value as? UiState.Success)?.data?.displayName
                ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName.ifBlank { "Super Admin" }
            repository.addAdminWalletTransaction(
                entryType = AdminWalletEntryType.WITHDRAWAL,
                direction = AdminWalletDirection.DEBIT,
                amountInr = amountInr,
                feeCategory = AdminWalletFeeCategory.TREASURY_WITHDRAWAL,
                bankAccountId = bankMethod.id,
                bankAccountLabel = bankMethod.destinationLabel,
                referenceUtr = referenceUtr,
                note = note,
                status = if (markCompletedImmediately) AdminWalletStatus.COMPLETED else AdminWalletStatus.PENDING,
                actorName = adminName,
                currentAvailableBalanceInr = availableBalanceInr,
                previousLedgerHash = entries.firstOrNull()?.ledgerHash
            ).onSuccess {
                showMessage(
                    if (markCompletedImmediately) "Withdrew ₹$amountInr to ${bankMethod.destinationLabel}."
                    else "Withdrawal of ₹$amountInr queued as Pending."
                )
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not withdraw funds")
            }
        }
    }

    fun adminSettlePlatformFees(
        amountInr: Long,
        feeCategory: AdminWalletFeeCategory,
        note: String?,
        availableBalanceInr: Long
    ) {
        viewModelScope.launch {
            val entries = (adminWalletEntriesState.value as? UiState.Success)?.data.orEmpty()
            val adminName = (userProfileState.value as? UiState.Success)?.data?.displayName
                ?.takeIf { it.isNotBlank() } ?: currentUserDisplayName.ifBlank { "Super Admin" }
            repository.addAdminWalletTransaction(
                entryType = AdminWalletEntryType.FEE_SETTLEMENT,
                direction = AdminWalletDirection.CREDIT,
                amountInr = amountInr,
                feeCategory = feeCategory,
                bankAccountId = null,
                bankAccountLabel = "Platform Revenue Pool",
                referenceUtr = null,
                note = note?.ifBlank { "Settled ${feeCategory.label} into Admin Wallet" },
                status = AdminWalletStatus.COMPLETED,
                actorName = adminName,
                currentAvailableBalanceInr = availableBalanceInr,
                previousLedgerHash = entries.firstOrNull()?.ledgerHash
            ).onSuccess {
                showMessage("Settled ₹$amountInr platform fees into Admin Wallet.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not settle platform fees")
            }
        }
    }

    fun adminUpdateWalletEntryStatus(
        entry: AdminWalletEntry,
        newStatus: AdminWalletStatus,
        referenceUtr: String?,
        note: String?
    ) {
        viewModelScope.launch {
            repository.updateAdminWalletTransactionStatus(entry, newStatus, referenceUtr, note)
                .onSuccess { showMessage("Updated entry status to ${newStatus.label}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update entry") }
        }
    }

    fun adminDeleteWalletEntry(entry: AdminWalletEntry) {
        viewModelScope.launch {
            repository.deleteAdminWalletTransaction(entry)
                .onSuccess { showMessage("Wallet entry deleted.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not delete entry") }
        }
    }

    fun requestPayoutWithdrawal(method: PayoutMethod, amountInr: Long) {
        if (!complianceConfig.value.paymentsModuleEnabled) {
            showMessage("Payments and payouts are currently paused by Super Admin.")
            return
        }
        viewModelScope.launch {
            val activeRole = (userProfileState.value as? UiState.Success)?.data?.role?.uppercase()
                ?.takeIf { it in setOf("CLIENT", "AGENT", "ADVOCATE") } ?: "ADVOCATE"
            val isAdvocate = activeRole == "ADVOCATE"
            val source = if (isAdvocate) "FEE_EARNINGS" else "DISPUTE_REFUND"
            val minAllowed = if (isAdvocate) com.example.data.PAYOUT_MIN_AMOUNT_INR else REFUND_WITHDRAWAL_MIN_AMOUNT_INR
            if (method.resolvedVerificationStatus != com.example.data.PayoutVerificationStatus.VERIFIED || !method.verifiedByAdmin) {
                showMessage("Selected Bank/UPI account must be verified by Super Admin before withdrawal.")
                return@launch
            }
            if (amountInr < minAllowed) {
                showMessage("Minimum withdrawal amount is ₹$minAllowed.")
                return@launch
            }
            val ownerName = if (isAdvocate) {
                (myAdvocateProfileState.value as? UiState.Success)?.data?.fullName
                    ?.takeIf { it.isNotBlank() }
                    ?: (userProfileState.value as? UiState.Success)?.data?.displayName
                    ?.takeIf { it.isNotBlank() }
                    ?: currentUserDisplayName
            } else {
                (userProfileState.value as? UiState.Success)?.data?.displayName
                    ?.takeIf { it.isNotBlank() }
                    ?: currentUserDisplayName
            }
            val available = if (isAdvocate) {
                advocateWalletSummary.value.availableToWithdrawInr
            } else {
                clientRefundWalletSummary.value.availableToWithdrawInr
            }
            repository.requestPayoutWithdrawal(
                advocateName = ownerName,
                method = method,
                amountInr = amountInr,
                availableBalanceInr = available,
                ownerRole = activeRole,
                withdrawalSource = source
            ).onSuccess {
                val label = if (isAdvocate) "Withdrawal" else "Refund withdrawal"
                showMessage("$label of ₹$amountInr requested (₹0 fee). Super Admin notified for UTR settlement.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Could not submit withdrawal request")
            }
        }
    }

    fun cancelRequestedWithdrawal(withdrawal: PayoutWithdrawal) {
        viewModelScope.launch {
            repository.cancelRequestedWithdrawal(withdrawal)
                .onSuccess {
                    showMessage("Withdrawal cancelled. ₹${withdrawal.amountInr} restored to Available balance.")
                }.onFailure {
                    showMessage(it.localizedMessage ?: "Could not cancel withdrawal")
                }
        }
    }

    fun adminUpdateWithdrawal(
        withdrawal: PayoutWithdrawal,
        nextStatus: WithdrawalStatus,
        utrNumber: String?,
        adminNote: String?,
        rejectionReason: String?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdateWithdrawal(
                withdrawal = withdrawal,
                nextStatus = nextStatus,
                utrNumber = utrNumber,
                adminNote = adminNote,
                rejectionReason = rejectionReason
            ).onSuccess {
                val suffix = if (!utrNumber.isNullOrBlank()) " (UTR: ${utrNumber.trim()})" else ""
                val roleLabel = withdrawal.resolvedOwnerRole.lowercase().replaceFirstChar { it.uppercase() }
                showMessage("Payout ${nextStatus.label}$suffix. $roleLabel notified.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to update payout status")
            }
        }
    }

    fun adminFastForwardPaymentClearing(payment: PaymentRecord) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminFastForwardPaymentClearing(payment)
                .onSuccess {
                    showMessage("Sandbox clearing unlocked early for ${payment.invoiceNumber}. Advocate can withdraw now.")
                }.onFailure {
                    showMessage(it.localizedMessage ?: "Failed to unlock clearing period")
                }
        }
    }

    // ==================== SUPER ADMIN FULL CRUD & DYNAMIC DB RESET ====================

    fun adminSetUserSuspended(user: UserProfile, suspend: Boolean) {
        if (!_isAdmin.value) return
        val targetUid = user.id.ifBlank { user.userId }
        if (targetUid == currentUserId && suspend) {
            showMessage("You cannot deactivate your own currently signed-in Super Admin account.")
            return
        }
        viewModelScope.launch {
            val nextStatus = if (suspend) "SUSPENDED" else "ACTIVE"
            repository.adminUpdateUserStatus(targetUid, nextStatus, user.displayName)
                .onSuccess { showMessage("${user.displayName} is now ${if (suspend) "INACTIVE (Suspended)" else "ACTIVE"}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update user status") }
        }
    }

    fun adminInsertUser(
        displayName: String,
        email: String,
        phone: String?,
        role: String,
        accountStatus: String,
        city: String?,
        district: String?,
        state: String?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminInsertUser(displayName, email, phone, role, accountStatus, city, district, state)
                .onSuccess { showMessage("User '$displayName' added to database.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to insert user") }
        }
    }

    fun adminUpdateUser(
        user: UserProfile,
        displayName: String,
        phone: String?,
        role: String,
        accountStatus: String,
        city: String?,
        district: String?,
        state: String?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdateUser(user, displayName, phone, role, accountStatus, city, district, state)
                .onSuccess { showMessage("User '$displayName' updated.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update user") }
        }
    }

    fun adminDeleteUser(user: UserProfile) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            val uid = user.id.ifBlank { user.userId }
            repository.adminDeleteUser(uid, user.displayName)
                .onSuccess { showMessage("Deleted user '${user.displayName}'.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete user") }
        }
    }

    fun adminUpdateAdvocateProfile(advocateId: String, profile: AdvocateProfile) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.saveAdvocateProfile(
                advocateId = advocateId,
                profile = profile.copy(userId = profile.userId.ifBlank { advocateId }),
                isExisting = true,
                isAdminAction = true
            ).onSuccess {
                showMessage("Advocate '${profile.fullName}' updated in directory.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to update advocate profile")
            }
        }
    }

    fun adminDeleteAdvocate(advocate: AdvocateProfile) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteAdvocate(advocate.id.ifBlank { advocate.userId }, advocate.fullName)
                .onSuccess { showMessage("Advocate '${advocate.fullName}' deleted from directory.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete advocate") }
        }
    }

    fun adminInsertEnquiry(
        client: UserProfile,
        advocate: AdvocateProfile,
        subject: String,
        practiceArea: String,
        description: String,
        state: String,
        district: String,
        courtName: String?,
        feeEstimateInr: Long?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminInsertEnquiry(
                client = client,
                advocate = advocate,
                subject = subject,
                practiceArea = practiceArea,
                description = description,
                state = state,
                district = district,
                courtName = courtName,
                conflictParty = null,
                feeEstimateInr = feeEstimateInr
            ).onSuccess { showMessage("Legal matter '$subject' created.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to create matter") }
        }
    }

    fun adminUpdateEnquiry(
        enquiry: LegalEnquiry,
        subject: String,
        practiceArea: String,
        description: String,
        state: String,
        district: String,
        courtName: String?,
        status: EnquiryStatus,
        feeEstimateInr: Long?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdateEnquiry(
                enquiry = enquiry,
                subject = subject,
                practiceArea = practiceArea,
                description = description,
                state = state,
                district = district,
                courtName = courtName,
                status = status,
                milestoneSummary = enquiry.milestoneSummary,
                feeEstimateInr = feeEstimateInr,
                advocateResponse = enquiry.advocateResponse
            ).onSuccess { showMessage("Matter '$subject' updated.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update matter") }
        }
    }

    fun adminDeleteEnquiry(enquiry: LegalEnquiry) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteEnquiry(enquiry.id, enquiry.subject)
                .onSuccess { showMessage("Deleted matter '${enquiry.subject}'.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete matter") }
        }
    }

    fun adminInsertPayment(
        enquiry: LegalEnquiry,
        baseAmountInr: Long,
        description: String,
        applyGst18: Boolean,
        status: PaymentStatus
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminInsertPayment(enquiry, baseAmountInr, description, applyGst18, status)
                .onSuccess { showMessage("Payment record created (${status.label}).") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to create payment record") }
        }
    }

    fun adminUpdatePayment(
        payment: PaymentRecord,
        description: String,
        baseAmountInr: Long,
        applyGst18: Boolean,
        status: PaymentStatus,
        reference: String?,
        adminNote: String?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdatePayment(payment, description, baseAmountInr, applyGst18, status, reference, adminNote)
                .onSuccess { showMessage("Payment ${payment.invoiceNumber} updated.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update payment") }
        }
    }

    fun adminDeletePayment(payment: PaymentRecord) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeletePayment(payment.id, payment.invoiceNumber)
                .onSuccess { showMessage("Deleted invoice ${payment.invoiceNumber}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete payment") }
        }
    }

    fun adminDeleteWithdrawal(withdrawal: PayoutWithdrawal) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteWithdrawal(withdrawal.id, withdrawal.advocateName, withdrawal.amountInr)
                .onSuccess { showMessage("Deleted payout record (₹${withdrawal.amountInr}).") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete payout") }
        }
    }

    fun adminDeleteComplaint(complaint: ComplaintRecord) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteComplaint(complaint.id)
                .onSuccess { showMessage("Deleted complaint ticket ${complaint.id}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete complaint") }
        }
    }

    fun adminDeleteReview(review: AdvocateReview) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteReview(review.id)
                .onSuccess { showMessage("Deleted advocate review.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete review") }
        }
    }

    fun refreshAdminTableCounts() {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminDbCountsLoading.value = true
            try {
                repository.adminFetchTableCounts()
                    .onSuccess { (usersCount, counts) ->
                        _adminDbUsersCount.value = usersCount
                        _adminDbTableCounts.value = counts
                    }
                    .onFailure { showMessage(it.localizedMessage ?: "Failed to load database table counts") }
            } finally {
                _adminDbCountsLoading.value = false
            }
        }
    }

    fun adminTruncateSelectedTables(context: Context, selectedTables: Set<AdminDatabaseTable>) {
        if (!_isAdmin.value) return
        if (selectedTables.isEmpty()) {
            showMessage("Select at least one table to clear.")
            return
        }
        viewModelScope.launch {
            _adminDbTruncating.value = true
            try {
                val schedule = backupScheduleState.value
                if (schedule.autoBackupBeforeReset) {
                    repository.adminCreateBackup(
                        context = context,
                        selectedTables = BackupTableOption.entries.toSet(),
                        label = "Auto Pre-Reset Safety Backup",
                        backupType = BackupType.PRE_RESET_SAFETY,
                        saveLocalCopy = true,
                        encryptionPassphrase = null,
                        retentionCount = schedule.retentionCount.toInt().coerceIn(1, 30)
                    ).onSuccess { (snap, json) ->
                        _lastBackupExportJson.value = json
                        snap.localFileName?.let { preferencesManager.recordLocalBackupMeta(System.currentTimeMillis(), it) }
                    }
                }
                repository.adminTruncateSelectedTables(selectedTables)
                    .onSuccess { summary ->
                        val total = summary.values.sum()
                        val backupNote = if (schedule.autoBackupBeforeReset) " Safety backup saved first." else ""
                        showMessage("Truncated ${selectedTables.size} table(s) ($total docs cleared). Users preserved.$backupNote")
                        refreshAdminTableCounts()
                    }
                    .onFailure { showMessage(it.localizedMessage ?: "Database truncate failed") }
            } finally {
                _adminDbTruncating.value = false
            }
        }
    }

    // ==================== ADMIN BACKUP & LEDGER SECURITY AUDIT ACTIONS ====================

    fun runFullLedgerIntegrityAudit() {
        val payments = (adminPaymentsState.value as? UiState.Success)?.data.orEmpty()
        val withdrawals = (adminWithdrawalsState.value as? UiState.Success)?.data.orEmpty()
        val result = PaymentSecurityAuditor.auditLedger(payments, withdrawals)
        _ledgerAuditResult.value = result
        if (result.tamperedPayments == 0 && result.tamperedWithdrawals == 0 && result.failedGatewaySignatures == 0 && result.flaggedIds.isEmpty()) {
            showMessage(
                "SHA-256 Audit Passed: ${result.verifiedPayments}/${result.totalPaymentsChecked} payments, " +
                    "${result.verifiedGatewaySignatures}/${result.gatewaySignedPayments} gateway sigs, and " +
                    "${result.verifiedWithdrawals}/${result.totalWithdrawalsChecked} payouts verified."
            )
        } else {
            showMessage("Security Alert: ${result.flaggedIds.size} ledger record(s) flagged for Super Admin review.")
        }
    }

    fun adminSaveBackupSchedule(config: BackupScheduleConfig) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminSaveBackupSchedule(config)
                .onSuccess {
                    val freq = BackupFrequency.fromWire(config.frequency)
                    showMessage("Backup schedule saved (${if (config.enabled) freq.label else "Paused"}, Keep ${config.retentionCount}).")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to save backup schedule") }
        }
    }

    fun adminCreateBackup(
        context: Context,
        selectedTables: Set<BackupTableOption>,
        label: String,
        backupType: BackupType,
        saveLocalCopy: Boolean,
        passphrase: String?,
        retentionCount: Int,
        onReadyForExport: ((suggestedFileName: String, jsonPayload: String) -> Unit)? = null
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                repository.adminCreateBackup(
                    context = context,
                    selectedTables = selectedTables,
                    label = label,
                    backupType = backupType,
                    saveLocalCopy = saveLocalCopy,
                    encryptionPassphrase = passphrase,
                    retentionCount = retentionCount
                ).onSuccess { (snapshot, payloadJson) ->
                    _lastBackupExportJson.value = payloadJson
                    snapshot.localFileName?.let { fName ->
                        preferencesManager.recordLocalBackupMeta(System.currentTimeMillis(), fName)
                    }
                    showMessage("Backup '${snapshot.label}' saved (${snapshot.totalRecords} records, ${BackupEngine.formatByteSize(snapshot.payloadSizeBytes)}).")
                    if (onReadyForExport != null) {
                        val fName = BackupEngine.generateBackupFileName(snapshot.label, !passphrase.isNullOrBlank())
                        onReadyForExport(fName, payloadJson)
                    }
                }.onFailure {
                    showMessage(it.localizedMessage ?: "Backup failed")
                }
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun adminVerifyBackupSnapshot(snapshot: BackupSnapshotRecord, rawJsonOverride: String?, passphrase: String?) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                repository.adminVerifyBackupSnapshot(snapshot, rawJsonOverride, passphrase)
                    .onSuccess { valid ->
                        showMessage(
                            if (valid) "SHA-256 Checksum Verified: '${snapshot.label}' is 100% intact."
                            else "Integrity Warning: '${snapshot.label}' failed SHA-256 verification!"
                        )
                    }
                    .onFailure { showMessage(it.localizedMessage ?: "Verification failed") }
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun adminRestoreFromBackupJson(
        rawJson: String,
        passphrase: String?,
        selectedTables: Set<BackupTableOption>,
        snapshotIdToMark: String?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            try {
                repository.adminRestoreFromBackupJson(rawJson, passphrase, selectedTables, snapshotIdToMark)
                    .onSuccess { counts ->
                        val total = counts.values.sum()
                        showMessage("Backup verified & restored safely ($total records across ${counts.size} collection(s)).")
                        refreshAdminTableCounts()
                    }
                    .onFailure { showMessage(it.localizedMessage ?: "Backup restore failed") }
            } finally {
                _backupBusy.value = false
            }
        }
    }

    fun adminDeleteBackupSnapshot(backupId: String) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteBackupSnapshot(backupId)
                .onSuccess { showMessage("Cloud backup snapshot deleted.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete snapshot") }
        }
    }

    fun checkAndRunDueScheduledBackup(context: Context) {
        if (!_isAdmin.value || dueBackupCheckedThisSession || _backupBusy.value) return
        val cfg = backupScheduleState.value
        if (!BackupEngine.isScheduleDue(cfg)) return
        dueBackupCheckedThisSession = true
        val tables = cfg.includedTables
            .mapNotNull { BackupTableOption.fromCollectionName(it) }
            .toSet()
            .ifEmpty { BackupTableOption.entries.toSet() }
        val freq = BackupFrequency.fromWire(cfg.frequency)
        val type = if (freq == BackupFrequency.DAILY) BackupType.SCHEDULED_DAILY else BackupType.SCHEDULED_RECURRING
        adminCreateBackup(
            context = context,
            selectedTables = tables,
            label = "${freq.label} (Auto)",
            backupType = type,
            saveLocalCopy = cfg.autoSaveLocalCopy,
            passphrase = null,
            retentionCount = cfg.retentionCount.toInt().coerceIn(1, 30),
            onReadyForExport = null
        )
    }

    // ==================== 4-STAGE PRIVILEGE-SAFE ESCROW DISPUTE CENTER ====================

    fun selectDispute(disputeId: String?) {
        _selectedDisputeId.value = disputeId
    }

    private fun currentActorNameAndRole(dispute: EscrowDispute? = null): Pair<String, String> {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val name = profile?.displayName?.takeIf { it.isNotBlank() }
            ?: currentUserDisplayName.takeIf { it.isNotBlank() }
            ?: currentUserEmail.substringBefore("@").ifBlank { "Participant" }
        val role = when {
            dispute != null && currentUserId == dispute.advocateId -> "ADVOCATE"
            dispute != null && currentUserId == dispute.clientId -> "CLIENT"
            profile?.role == UserRole.ADVOCATE.wireValue -> "ADVOCATE"
            else -> "CLIENT"
        }
        return name to role
    }

    fun openEscrowDispute(
        payment: PaymentRecord,
        reasonCategory: DisputeReasonCategory,
        issueSummary: String,
        proposedClientRefundInr: Long,
        onOpened: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            val role = if (currentUserId == payment.advocateId) "ADVOCATE" else "CLIENT"
            val name = profile?.displayName?.takeIf { it.isNotBlank() }
                ?: if (role == "ADVOCATE") payment.advocateName else payment.clientName
            repository.openEscrowDispute(
                payment = payment,
                reasonCategory = reasonCategory,
                issueSummary = issueSummary,
                proposedClientRefundInr = proposedClientRefundInr,
                filerName = name,
                filerRole = role
            ).onSuccess { newId ->
                _selectedDisputeId.value = newId
                showMessage("Stage 1 Escrow Dispute opened (₹0 fee • 7-day symmetric SLA).")
                onOpened?.invoke(newId)
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to open escrow dispute.")
            }
        }
    }

    fun submitDisputeCounterOffer(
        dispute: EscrowDispute,
        proposedClientRefundInr: Long,
        note: String
    ) {
        viewModelScope.launch {
            val (name, role) = currentActorNameAndRole(dispute)
            repository.submitDisputeCounterOffer(
                dispute = dispute,
                proposedClientRefundInr = proposedClientRefundInr,
                note = note,
                actorName = name,
                actorRole = role
            ).onSuccess {
                val (r, a) = DisputeEngine.computeSplit(dispute.disputedTotalInr, proposedClientRefundInr)
                showMessage("Counter-offer submitted: Client ₹$r / Advocate ₹$a.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to submit counter-offer.")
            }
        }
    }

    fun submitDisputeEvidence(
        dispute: EscrowDispute,
        category: DisputeEvidenceCategory,
        title: String,
        body: String,
        referenceCode: String?,
        privilegeRedactionConfirmed: Boolean
    ) {
        viewModelScope.launch {
            val (name, role) = currentActorNameAndRole(dispute)
            repository.submitDisputeEvidence(
                dispute = dispute,
                category = category,
                title = title,
                body = body,
                referenceCode = referenceCode,
                privilegeRedactionConfirmed = privilegeRedactionConfirmed,
                actorName = name,
                actorRole = role
            ).onSuccess {
                showMessage("Redacted evidence added to BSA s.132 Dispute Evidence Vault.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to submit dispute evidence.")
            }
        }
    }

    fun requestDisputeAdjournment(dispute: EscrowDispute, courtReason: String) {
        viewModelScope.launch {
            val (name, role) = currentActorNameAndRole(dispute)
            repository.requestDisputeAdjournment(
                dispute = dispute,
                courtReason = courtReason,
                actorName = name,
                actorRole = role
            ).onSuccess {
                showMessage("1-time Court Engagement Adjournment applied (+${DisputeEngine.COURT_ADJOURNMENT_DAYS} days).")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to apply adjournment extension.")
            }
        }
    }

    fun escalateDisputeStage(dispute: EscrowDispute, escalationNote: String) {
        viewModelScope.launch {
            val (name, role) = currentActorNameAndRole(dispute)
            repository.escalateDisputeStage(
                dispute = dispute,
                escalationNote = escalationNote,
                actorName = name,
                actorRole = role
            ).onSuccess { target ->
                showMessage("Dispute escalated to ${target.label} (₹0 arbitration fee).")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to escalate dispute stage.")
            }
        }
    }

    fun acceptDisputeOffer(dispute: EscrowDispute, payment: PaymentRecord?) {
        viewModelScope.launch {
            val (name, role) = currentActorNameAndRole(dispute)
            repository.acceptDisputeOffer(
                dispute = dispute,
                payment = payment,
                actorName = name,
                actorRole = role
            ).onSuccess { msg ->
                showMessage(msg)
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to accept settlement proposal.")
            }
        }
    }

    fun withdrawDispute(dispute: EscrowDispute, reason: String) {
        viewModelScope.launch {
            val (name, role) = currentActorNameAndRole(dispute)
            repository.withdrawDispute(
                dispute = dispute,
                reason = reason,
                actorName = name,
                actorRole = role
            ).onSuccess {
                showMessage("Dispute ${dispute.caseNumber} withdrawn. Normal escrow terms resume.")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to withdraw dispute.")
            }
        }
    }

    fun adminIssueDisputeDetermination(
        dispute: EscrowDispute,
        payment: PaymentRecord?,
        clientRefundInr: Long,
        orderNote: String,
        chargebackHold: Boolean
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminIssueDisputeDetermination(
                dispute = dispute,
                payment = payment,
                clientRefundInr = clientRefundInr,
                orderNote = orderNote,
                chargebackHold = chargebackHold
            ).onSuccess {
                val (r, a) = DisputeEngine.computeSplit(dispute.disputedTotalInr, clientRefundInr)
                showMessage("Stage 4 Escrow Order issued: Client ₹$r / Advocate ₹$a (statutory rights preserved).")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to issue Stage 4 determination order.")
            }
        }
    }

    fun adminToggleDisputeChargebackHold(dispute: EscrowDispute, hold: Boolean, note: String) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminToggleDisputeChargebackHold(dispute, hold, note)
                .onSuccess {
                    showMessage(
                        if (hold) "Chargeback hold activated on ${dispute.caseNumber}. Payout frozen."
                        else "Chargeback hold lifted on ${dispute.caseNumber}."
                    )
                }
                .onFailure {
                    showMessage(it.localizedMessage ?: "Failed to update chargeback hold.")
                }
        }
    }

    // ==================== SUPER ADMIN EMAIL MANAGEMENT ====================

    fun clearEmailDispatchFeedback() {
        _emailDispatchFeedback.value = null
    }

    fun adminSaveEmailSettings(settings: EmailSettings) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _emailBusy.value = true
            repository.adminSaveEmailSettings(settings)
                .onSuccess {
                    val modeText = if (settings.sandboxHoldMode) "Sandbox Outbox Hold" else "Live Auto-Delivery"
                    val msg = "Email settings saved ($modeText • ${settings.enabledEvents.size} active events)."
                    _emailDispatchFeedback.value = true to msg
                    showMessage(msg)
                }
                .onFailure {
                    val msg = it.localizedMessage ?: "Failed to save email settings."
                    _emailDispatchFeedback.value = false to msg
                    showMessage(msg)
                }
            _emailBusy.value = false
        }
    }

    fun adminSaveDirectEmailConfig(
        config: DirectEmailConfig,
        newSecret: String?,
        clearSecret: Boolean = false
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _emailBusy.value = true
            runCatching {
                preferencesManager.saveDirectEmailConfig(config, newSecret, clearSecret)
            }.onSuccess {
                val (updated, _) = preferencesManager.readDirectEmailConfigAndSecret()
                val msg = if (updated.isReadyForDirectSend) {
                    "Direct delivery configured (${updated.transport.label}). App can now send live emails directly!"
                } else {
                    "Delivery settings saved on this device."
                }
                _emailDispatchFeedback.value = true to msg
                showMessage(msg)
            }.onFailure {
                val msg = it.localizedMessage ?: "Failed to save delivery configuration."
                _emailDispatchFeedback.value = false to msg
                showMessage(msg)
            }
            _emailBusy.value = false
        }
    }

    fun adminTestDirectEmailConnection(
        draftConfig: DirectEmailConfig,
        typedSecret: String?
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _emailBusy.value = true
            val (_, savedSecret) = preferencesManager.readDirectEmailConfigAndSecret()
            val effectiveSecret = typedSecret?.trim()?.takeIf { it.isNotBlank() } ?: savedSecret
            val result = DirectEmailSender.verifyConnection(draftConfig, effectiveSecret)
            if (result.success) {
                val msg = "Connection verified (${result.providerSummary}) in ${result.latencyMs} ms! Ready to send mail directly."
                _emailDispatchFeedback.value = true to msg
                showMessage(msg)
            } else {
                val msg = result.errorDetail ?: "SMTP / API connection failed."
                _emailDispatchFeedback.value = false to msg
                showMessage(msg)
            }
            _emailBusy.value = false
        }
    }

    fun adminSendTestEmail(
        toEmail: String,
        recipientName: String,
        eventType: EmailEventType,
        bypassSandbox: Boolean = true
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _emailBusy.value = true
            repository.adminSendTestEmail(toEmail, recipientName, eventType, bypassSandbox)
                .onSuccess { outcome ->
                    when (outcome.finalStatus) {
                        EmailDeliveryStatus.SENT -> {
                            val msg = "Test email sent directly to ${outcome.resolvedEmail} via ${outcome.providerSummary}!"
                            _emailDispatchFeedback.value = true to msg
                            showMessage(msg)
                        }
                        EmailDeliveryStatus.FAILED -> {
                            val msg = outcome.errorMessage ?: "Direct send failed (${outcome.providerSummary})."
                            _emailDispatchFeedback.value = false to msg
                            showMessage(msg)
                        }
                        else -> {
                            val msg = "Saved to outbox (${outcome.finalStatus.label}) for ${outcome.resolvedEmail}. Configure SMTP/API in Delivery Setup for direct live sending."
                            _emailDispatchFeedback.value = true to msg
                            showMessage(msg)
                        }
                    }
                }
                .onFailure {
                    val msg = it.localizedMessage ?: "Failed to send test email."
                    _emailDispatchFeedback.value = false to msg
                    showMessage(msg)
                }
            _emailBusy.value = false
        }
    }

    fun adminComposeAndSendEmail(
        toEmail: String,
        recipientName: String,
        recipientUid: String?,
        recipientRole: String,
        subject: String,
        body: String,
        categoryLabel: String,
        referenceId: String?,
        queueOnly: Boolean = false,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _emailBusy.value = true
            repository.adminComposeAndSendEmail(
                toEmail = toEmail,
                recipientName = recipientName,
                recipientUid = recipientUid,
                recipientRole = recipientRole,
                subject = subject,
                body = body,
                categoryLabel = categoryLabel,
                referenceId = referenceId,
                queueOnly = queueOnly
            ).onSuccess { outcome ->
                when (outcome.finalStatus) {
                    EmailDeliveryStatus.SENT -> {
                        val msg = "Email delivered directly to ${outcome.resolvedEmail} via ${outcome.providerSummary}."
                        _emailDispatchFeedback.value = true to msg
                        showMessage(msg)
                        onComplete(true)
                    }
                    EmailDeliveryStatus.FAILED -> {
                        val msg = outcome.errorMessage ?: "Direct email send failed."
                        _emailDispatchFeedback.value = false to msg
                        showMessage(msg)
                        onComplete(false)
                    }
                    else -> {
                        val msg = "Email queued (${outcome.finalStatus.label}) to ${outcome.resolvedEmail}."
                        _emailDispatchFeedback.value = true to msg
                        showMessage(msg)
                        onComplete(true)
                    }
                }
            }.onFailure {
                val msg = it.localizedMessage ?: "Failed to compose/send email."
                _emailDispatchFeedback.value = false to msg
                showMessage(msg)
                onComplete(false)
            }
            _emailBusy.value = false
        }
    }

    fun adminDispatchOutboxRecord(record: EmailOutboxRecord, overrideEmail: String? = null) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _emailBusy.value = true
            repository.adminDispatchOutboxRecord(record, overrideEmail)
                .onSuccess { outcome ->
                    if (outcome.finalStatus == EmailDeliveryStatus.SENT) {
                        val msg = "Sent directly to ${outcome.resolvedEmail} via ${outcome.providerSummary}!"
                        _emailDispatchFeedback.value = true to msg
                        showMessage(msg)
                    } else {
                        val msg = outcome.errorMessage ?: "Failed to dispatch email."
                        _emailDispatchFeedback.value = false to msg
                        showMessage(msg)
                    }
                }
                .onFailure {
                    val msg = it.localizedMessage ?: "Unable to dispatch email directly."
                    _emailDispatchFeedback.value = false to msg
                    showMessage(msg)
                }
            _emailBusy.value = false
        }
    }

    fun adminDispatchPendingQueue() {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            val outbox = (adminEmailOutboxState.value as? UiState.Success)?.data.orEmpty()
            val usersMap = (adminUsersState.value as? UiState.Success)?.data.orEmpty().associateBy { it.id }
            _emailBusy.value = true
            repository.adminDispatchPendingQueue(outbox, usersMap)
                .onSuccess { summary ->
                    val ok = summary.failedCount == 0 && (summary.sentCount > 0 || summary.attempted == 0)
                    val msg = buildString {
                        append("Queue dispatch complete: ${summary.sentCount}/${summary.attempted} sent")
                        if (summary.failedCount > 0) append(", ${summary.failedCount} failed")
                        if (summary.skippedNoEmailCount > 0) append(", ${summary.skippedNoEmailCount} missing email")
                        summary.lastError?.let { append(" • ${it.take(120)}") }
                    }
                    _emailDispatchFeedback.value = ok to msg
                    showMessage(msg)
                }
                .onFailure {
                    val msg = it.localizedMessage ?: "Queue dispatch failed."
                    _emailDispatchFeedback.value = false to msg
                    showMessage(msg)
                }
            _emailBusy.value = false
        }
    }

    fun adminUpdateEmailRecord(
        record: EmailOutboxRecord,
        nextStatus: EmailDeliveryStatus,
        resolvedEmail: String? = null,
        deliveryMode: EmailDeliveryMode? = null,
        errorMessage: String? = null
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminUpdateEmailRecord(record, nextStatus, resolvedEmail, deliveryMode, errorMessage)
                .onSuccess {
                    showMessage("Email ${record.id.take(12)} updated to ${nextStatus.label}.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update email record.") }
        }
    }

    fun adminDeleteEmailRecord(mailId: String) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteEmailRecord(mailId)
                .onSuccess { showMessage("Email record deleted from outbox.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete email record.") }
        }
    }

    // ==================== CASE MARKETPLACE: REQUIREMENT POSTING & BIDDING ====================

    fun selectCaseRequirement(requirementId: String?) {
        _selectedRequirementId.value = requirementId
    }

    fun requestAdvocateMarketTab(subTab: String?) {
        _advocateMarketSubTabHint.value = subTab
    }

    fun postOrUpdateCaseRequirement(
        editingRequirementId: String? = null,
        title: String,
        practiceArea: String,
        courtType: String?,
        description: String,
        urgency: RequirementUrgency,
        budgetType: RequirementBudgetType,
        budgetMinInr: Long,
        budgetMaxInr: Long,
        city: String,
        district: String,
        state: String,
        latitude: Double,
        longitude: Double,
        sealAllBids: Boolean,
        closingAtMillis: Long? = null,
        onSaved: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val profile = (userProfileState.value as? UiState.Success)?.data
            repository.postOrUpdateCaseRequirement(
                editingRequirementId = editingRequirementId,
                posterProfile = profile,
                title = title,
                practiceArea = practiceArea,
                courtType = courtType,
                description = description,
                urgency = urgency,
                budgetType = budgetType,
                budgetMinInr = budgetMinInr,
                budgetMaxInr = budgetMaxInr,
                city = city,
                district = district,
                state = state,
                latitude = latitude,
                longitude = longitude,
                sealAllBids = sealAllBids,
                closingAtMillis = closingAtMillis,
                complianceConfig = complianceConfig.value
            ).onSuccess { newId ->
                _selectedRequirementId.value = newId
                val postFee = complianceConfig.value.caseMarketPostingFeeInr
                showMessage(
                    if (editingRequirementId.isNullOrBlank()) "Case Requirement published on Case Market (₹$postFee fee)."
                    else "Case Requirement brief updated."
                )
                onSaved?.invoke(newId)
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to publish case requirement.")
            }
        }
    }

    fun updateCaseRequirementStatus(requirement: CaseRequirement, nextStatus: RequirementStatus) {
        viewModelScope.launch {
            repository.updateCaseRequirementStatus(requirement, nextStatus)
                .onSuccess { showMessage("Requirement updated to ${nextStatus.label}.") }
                .onFailure {
                    val raw = it.localizedMessage.orEmpty()
                    val msg = if (raw.contains("PERMISSION_DENIED", ignoreCase = true) && requirement.status == RequirementStatus.AWARDED.wireValue) {
                        "Awarded requirements cannot be reopened or changed here."
                    } else {
                        raw.ifBlank { "Failed to update requirement." }
                    }
                    showMessage(msg)
                }
        }
    }

    fun fetchRequirementForBid(requirementId: String, onLoaded: (CaseRequirement?) -> Unit) {
        viewModelScope.launch {
            repository.fetchCaseRequirementById(requirementId)
                .onSuccess { onLoaded(it) }
                .onFailure {
                    showMessage(it.localizedMessage ?: "Unable to load case requirement details.")
                    onLoaded(null)
                }
        }
    }

    private val _isSubmittingBid = MutableStateFlow(false)

    fun submitOrUpdateCaseBid(
        requirement: CaseRequirement,
        proposedFeeInr: Long,
        estimatedDays: Long,
        proposalSummary: String,
        proposedMilestones: List<ProposedBidMilestone>,
        isSealed: Boolean,
        onSubmitted: (() -> Unit)? = null
    ) {
        if (_isSubmittingBid.value) return
        viewModelScope.launch {
            _isSubmittingBid.value = true
            try {
                val adv = (myAdvocateProfileState.value as? UiState.Success)?.data
                val user = (userProfileState.value as? UiState.Success)?.data
                val allRevs = (allReviewsState.value as? UiState.Success)?.data.orEmpty()
                    .filter { it.advocateId == currentUserId }
                val avgRating = if (allRevs.isNotEmpty()) allRevs.map { it.rating.toDouble() }.average() else 0.0
                val priorBid = (myCaseBidsState.value as? UiState.Success)?.data.orEmpty()
                    .firstOrNull { it.requirementId == requirement.id }
                repository.submitOrUpdateCaseBid(
                    requirement = requirement,
                    advocateProfile = adv,
                    userProfile = user,
                    advocateRating = avgRating,
                    advocateReviewCount = allRevs.size,
                    proposedFeeInr = proposedFeeInr,
                    estimatedDays = estimatedDays,
                    proposalSummary = proposalSummary,
                    proposedMilestones = proposedMilestones,
                    isSealed = isSealed,
                    complianceConfig = complianceConfig.value
                ).onSuccess {
                    val bidFee = complianceConfig.value.caseMarketBidFeeInr
                    val msg = when {
                        priorBid == null -> "Proposal bid submitted to ${requirement.clientDisplayName} (₹$bidFee bidding fee)."
                        BidStatus.fromWire(priorBid.status) == BidStatus.WITHDRAWN -> "Bid re-submitted to ${requirement.clientDisplayName}."
                        else -> "Your bid proposal has been updated."
                    }
                    showMessage(msg)
                    onSubmitted?.invoke()
                }.onFailure { err ->
                    val raw = err.localizedMessage.orEmpty()
                    val friendly = if (raw.contains("PERMISSION_DENIED", ignoreCase = true)) {
                        val isVerified = adv?.verificationStatus == VerificationStatus.VERIFIED.wireValue
                        when {
                            priorBid != null && BidStatus.fromWire(priorBid.status) == BidStatus.AWARDED ->
                                "Awarded bids cannot be edited."
                            requirement.status != RequirementStatus.OPEN.wireValue ->
                                "This case requirement is no longer open for bidding."
                            adv == null ->
                                "Create your Advocate Directory Profile before submitting bids."
                            complianceConfig.value.requireVerifiedAdvocateToBid && !isVerified ->
                                "Admin policy requires a Verified Advocate profile before bidding. Submit your Bar Council documents first."
                            else ->
                                "Bid rejected by server policy (PERMISSION_DENIED). Please check your connection and try again."
                        }
                    } else {
                        raw.ifBlank { "Unable to submit bid." }
                    }
                    showMessage(friendly)
                }
            } finally {
                _isSubmittingBid.value = false
            }
        }
    }

    fun withdrawCaseBid(bid: CaseBid, requirement: CaseRequirement?) {
        viewModelScope.launch {
            repository.withdrawCaseBid(bid, requirement)
                .onSuccess { showMessage("Bid withdrawn. You can re-bid while the requirement remains open.") }
                .onFailure { err ->
                    val raw = err.localizedMessage.orEmpty()
                    val msg = if (raw.contains("PERMISSION_DENIED", ignoreCase = true)) {
                        "This case may already be awarded or closed. Bids cannot be withdrawn after award."
                    } else {
                        raw.ifBlank { "Failed to withdraw bid." }
                    }
                    showMessage(msg)
                }
        }
    }

    fun declineCaseBid(bid: CaseBid, requirement: CaseRequirement, note: String? = null) {
        viewModelScope.launch {
            repository.declineCaseBid(bid, requirement, note)
                .onSuccess { showMessage("${bid.advocateName}'s bid marked as Not Selected.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to decline bid.") }
        }
    }

    fun shortlistCaseBid(bid: CaseBid, requirement: CaseRequirement, shortlist: Boolean, note: String? = null) {
        viewModelScope.launch {
            repository.shortlistCaseBid(bid, requirement, shortlist, note)
                .onSuccess {
                    showMessage(if (shortlist) "${bid.advocateName} shortlisted." else "${bid.advocateName} moved back to Submitted.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update shortlist status.") }
        }
    }

    fun awardCaseBid(
        requirement: CaseRequirement,
        winningBid: CaseBid,
        allRequirementBids: List<CaseBid>,
        onWorkspaceCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val actor = (userProfileState.value as? UiState.Success)?.data
            repository.awardCaseBidAndCreateWorkspace(
                requirement = requirement,
                winningBid = winningBid,
                allRequirementBids = allRequirementBids,
                actorProfile = actor
            ).onSuccess { createdEnquiryId ->
                showMessage("Bid awarded to ${winningBid.advocateName}! Matter Workspace & Milestones ready.")
                onWorkspaceCreated(createdEnquiryId)
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to award bid.")
            }
        }
    }

    fun adminModerateCaseRequirement(requirement: CaseRequirement, newStatus: RequirementStatus, reason: String) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminModerateCaseRequirement(requirement, newStatus, reason)
                .onSuccess { showMessage("Requirement moderated -> ${newStatus.label}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Moderation failed.") }
        }
    }

    fun adminDeleteCaseRequirement(requirement: CaseRequirement) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminDeleteCaseRequirementAndBids(requirement)
                .onSuccess {
                    if (_selectedRequirementId.value == requirement.id) {
                        _selectedRequirementId.value = null
                    }
                    showMessage("Requirement & linked bids removed.")
                    refreshAdminTableCounts()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete requirement.") }
        }
    }

    // ==================== ADMIN PROFILE, CREDENTIAL LINKING & USER/ADMIN PROVISIONING ====================

    fun clearAdminSecurityFeedback() {
        _adminSecurityFeedback.value = null
    }

    fun clearPendingEmailChangeTarget() {
        _pendingEmailChangeTarget.value = null
    }

    fun clearPendingReauthError() {
        _pendingReauthError.value = null
    }

    fun dismissAdminReauthPrompt() {
        _pendingReauthReason.value = null
        _pendingReauthError.value = null
        pendingReauthRetryAction = null
    }

    fun sendCurrentAdminEmailVerification() {
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _adminSecurityFeedback.value = null
            sendCurrentEmailVerification()
                .onSuccess { res ->
                    _sessionReloginRequiredMessage.value = null
                    _adminAuthSecurityState.value = readCurrentAdminSecurityState()
                    val msg = if (res.alreadyVerified) {
                        "Your login email (${res.email}) is already verified."
                    } else {
                        "Verification link sent to ${res.email}. Open the link in your inbox (check Spam), then tap Sync Auth."
                    }
                    _adminSecurityFeedback.value = true to msg
                    showMessage(msg)
                }
                .onFailure { err ->
                    if (err is SessionExpiredAfterSecurityChangeException) {
                        _sessionReloginRequiredMessage.value = err.message
                    }
                    val msg = err.localizedMessage ?: "Could not send verification email."
                    _adminSecurityFeedback.value = false to msg
                    showMessage(msg)
                }
            _adminProfileBusy.value = false
        }
    }

    fun refreshAdminAuthSecurity(syncEmailToFirestore: Boolean = false) {
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _adminSecurityFeedback.value = null
            refreshCurrentFirebaseUser()
                .onSuccess { fresh ->
                    _adminAuthSecurityState.value = fresh
                    _sessionReloginRequiredMessage.value = null
                    if (syncEmailToFirestore) {
                        val expectedTarget = _pendingEmailChangeTarget.value
                        repository.syncVerifiedAuthEmailToProfile(expectedPendingEmail = expectedTarget)
                            .onSuccess { syncedEmail ->
                                _pendingEmailChangeTarget.value = null
                                _adminAuthSecurityState.value = readCurrentAdminSecurityState()
                                val msg = "Verified login email synced ($syncedEmail)."
                                _adminSecurityFeedback.value = true to msg
                                showMessage(msg)
                            }
                            .onFailure { err ->
                                if (err is SessionExpiredAfterSecurityChangeException) {
                                    _sessionReloginRequiredMessage.value = err.message
                                }
                                val msg = err.localizedMessage ?: "Failed to sync verified email."
                                _adminSecurityFeedback.value = false to msg
                                showMessage(msg)
                            }
                    } else {
                        if (fresh.isEmailVerified &&
                            _pendingEmailChangeTarget.value?.equals(fresh.authEmail, ignoreCase = true) == true
                        ) {
                            _pendingEmailChangeTarget.value = null
                        }
                    }
                }
                .onFailure { err ->
                    if (err is SessionExpiredAfterSecurityChangeException) {
                        _sessionReloginRequiredMessage.value = err.message
                    }
                    val msg = err.localizedMessage ?: "Could not refresh authentication session."
                    _adminSecurityFeedback.value = false to msg
                    showMessage(msg)
                }
            _adminProfileBusy.value = false
        }
    }

    fun saveAdminProfile(
        displayName: String,
        phone: String?,
        designation: String,
        bio: String?,
        alertEmail: String?,
        city: String?,
        district: String?,
        state: String?,
        photoUrl: String?,
        preferredLanguage: String = preferences.value.languageCode
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _adminSecurityFeedback.value = null
            repository.saveMyAdminProfile(
                displayName = displayName,
                phone = phone,
                designation = designation,
                bio = bio,
                alertEmail = alertEmail,
                city = city,
                district = district,
                state = state,
                photoUrl = photoUrl,
                preferredLanguage = preferredLanguage
            ).onSuccess {
                _adminAuthSecurityState.value = readCurrentAdminSecurityState()
                val msg = "Admin profile updated."
                _adminSecurityFeedback.value = true to msg
                showMessage(msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to save admin profile."
                _adminSecurityFeedback.value = false to msg
                showMessage(msg)
            }
            _adminProfileBusy.value = false
        }
    }

    fun linkAdminPasswordCredential(newPassword: String, onSuccess: () -> Unit = {}) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _adminSecurityFeedback.value = null
            linkPasswordToCurrentAccount(newPassword = newPassword)
                .onSuccess { updatedState ->
                    _adminAuthSecurityState.value = updatedState
                    repository.recordAuditLog(
                        actorRole = "ADMIN",
                        action = "ADMIN_LINKED_PASSWORD_CREDENTIAL",
                        category = "SECURITY",
                        severity = "HIGH",
                        targetId = currentUserId,
                        details = "Admin linked Email/Password login to their account."
                    )
                    val msg = "Password login linked! You can now sign in with Email/Password or Google."
                    _adminSecurityFeedback.value = true to msg
                    showMessage(msg)
                    onSuccess()
                }
                .onFailure { err ->
                    if (err is RecentLoginRequiredException) {
                        _pendingReauthError.value = null
                        pendingReauthRetryAction = { linkAdminPasswordCredential(newPassword, onSuccess) }
                        _pendingReauthReason.value = "Verify your identity to link a new password login."
                    } else {
                        val msg = err.localizedMessage ?: "Could not link password login."
                        _adminSecurityFeedback.value = false to msg
                        showMessage(msg)
                    }
                }
            _adminProfileBusy.value = false
        }
    }

    fun changeAdminPassword(currentPassword: String, newPassword: String, onSuccess: () -> Unit = {}) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _adminSecurityFeedback.value = null
            changeCurrentAccountPassword(currentPassword = currentPassword, newPassword = newPassword)
                .onSuccess { updatedState ->
                    _adminAuthSecurityState.value = updatedState
                    repository.recordAuditLog(
                        actorRole = "ADMIN",
                        action = "ADMIN_CHANGED_PASSWORD",
                        category = "SECURITY",
                        severity = "HIGH",
                        targetId = currentUserId,
                        details = "Admin updated login password."
                    )
                    val msg = "Password changed successfully."
                    _adminSecurityFeedback.value = true to msg
                    showMessage(msg)
                    onSuccess()
                }
                .onFailure { err ->
                    if (err is RecentLoginRequiredException) {
                        _pendingReauthError.value = null
                        pendingReauthRetryAction = { changeAdminPassword(currentPassword, newPassword, onSuccess) }
                        _pendingReauthReason.value = "Re-authenticate to complete your password change."
                    } else {
                        val msg = err.localizedMessage ?: "Password update failed."
                        _adminSecurityFeedback.value = false to msg
                        showMessage(msg)
                    }
                }
            _adminProfileBusy.value = false
        }
    }

    fun sendAdminPasswordReset(targetEmail: String = _adminAuthSecurityState.value.authEmail.ifBlank { currentUserEmail }) {
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _adminSecurityFeedback.value = null
            sendPasswordResetEmailTo(targetEmail)
                .onSuccess {
                    val msg = "Password reset link sent to $targetEmail."
                    _adminSecurityFeedback.value = true to msg
                    showMessage(msg)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Could not send password reset email."
                    _adminSecurityFeedback.value = false to msg
                    showMessage(msg)
                }
            _adminProfileBusy.value = false
        }
    }

    fun requestAdminLoginEmailChange(
        newEmail: String,
        currentPassword: String?,
        onSuccess: () -> Unit = {}
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _adminSecurityFeedback.value = null
            val targetEmailClean = newEmail.trim().lowercase()
            requestVerifiedEmailChange(newEmail = targetEmailClean, currentPassword = currentPassword)
                .onSuccess { msg ->
                    _pendingEmailChangeTarget.value = targetEmailClean
                    _sessionReloginRequiredMessage.value = null
                    repository.recordAuditLog(
                        actorRole = "ADMIN",
                        action = "ADMIN_REQUESTED_EMAIL_CHANGE",
                        category = "SECURITY",
                        severity = "HIGH",
                        targetId = currentUserId,
                        details = "Requested email change verification to $targetEmailClean."
                    )
                    _adminSecurityFeedback.value = true to msg
                    showMessage(msg)
                    onSuccess()
                }
                .onFailure { err ->
                    if (err is RecentLoginRequiredException) {
                        _pendingReauthError.value = null
                        pendingReauthRetryAction = {
                            requestAdminLoginEmailChange(newEmail, currentPassword, onSuccess)
                        }
                        _pendingReauthReason.value = "Re-authenticate before sending verification to ${newEmail.trim()}."
                    } else {
                        if (err is SessionExpiredAfterSecurityChangeException) {
                            _sessionReloginRequiredMessage.value = err.message
                        }
                        val msg = err.localizedMessage ?: "Could not send email change verification."
                        _adminSecurityFeedback.value = false to msg
                        showMessage(msg)
                    }
                }
            _adminProfileBusy.value = false
        }
    }

    fun reauthenticateAdminWithPassword(password: String) {
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _pendingReauthError.value = null
            reauthenticateCurrentUserWithPassword(password)
                .onSuccess {
                    _pendingReauthReason.value = null
                    _pendingReauthError.value = null
                    val retry = pendingReauthRetryAction
                    pendingReauthRetryAction = null
                    _adminProfileBusy.value = false
                    retry?.invoke()
                }
                .onFailure { err ->
                    _adminProfileBusy.value = false
                    val msg = err.localizedMessage ?: "Re-authentication failed."
                    _pendingReauthError.value = msg
                }
        }
    }

    fun reauthenticateAdminWithGoogle(context: Context, credentialManager: CredentialManager) {
        viewModelScope.launch {
            _adminProfileBusy.value = true
            _pendingReauthError.value = null
            reauthenticateCurrentUserWithGoogle(context, credentialManager)
                .onSuccess {
                    _pendingReauthReason.value = null
                    _pendingReauthError.value = null
                    val retry = pendingReauthRetryAction
                    pendingReauthRetryAction = null
                    _adminProfileBusy.value = false
                    retry?.invoke()
                }
                .onFailure { err ->
                    _adminProfileBusy.value = false
                    val msg = err.localizedMessage ?: "Google re-verification failed."
                    _pendingReauthError.value = msg
                }
        }
    }

    fun adminCreateUserOrAdmin(
        context: Context,
        displayName: String,
        email: String,
        phone: String?,
        role: ProvisionableRole,
        accountStatus: String,
        designation: String?,
        city: String?,
        district: String?,
        state: String?,
        preferredLanguage: String = "EN",
        onboardingMode: AdminAccountOnboardingMode,
        temporaryPassword: String?,
        onSuccessNotice: ((String) -> Unit)? = null,
        onErrorNotice: ((String) -> Unit)? = null
    ) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminProfileBusy.value = true
            repository.adminCreateUserOrAdmin(
                context = context,
                displayName = displayName,
                email = email,
                phone = phone,
                role = role,
                accountStatus = accountStatus,
                designation = designation,
                city = city,
                district = district,
                state = state,
                preferredLanguage = preferredLanguage,
                onboardingMode = onboardingMode,
                temporaryPassword = temporaryPassword
            ).onSuccess { msg ->
                _adminSecurityFeedback.value = true to msg
                showMessage(msg)
                onSuccessNotice?.invoke(msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to create account."
                if (onErrorNotice != null) {
                    onErrorNotice.invoke(msg)
                } else {
                    _adminSecurityFeedback.value = false to msg
                    showMessage(msg)
                }
            }
            _adminProfileBusy.value = false
        }
    }

    fun adminPromoteUserToAdmin(user: UserProfile, designation: String = "Super Administrator") {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminProfileBusy.value = true
            repository.adminPromoteUserToAdmin(user, designation)
                .onSuccess { msg ->
                    _adminSecurityFeedback.value = true to msg
                    showMessage(msg)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to promote user to Super Admin."
                    _adminSecurityFeedback.value = false to msg
                    showMessage(msg)
                }
            _adminProfileBusy.value = false
        }
    }

    fun adminRevokeAdminAccess(adminDoc: AdminRoleDoc, fallbackRole: String = "CLIENT") {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            _adminProfileBusy.value = true
            repository.adminRevokeAdminAccess(adminDoc, fallbackRole)
                .onSuccess {
                    val msg = "Revoked Super Admin rights from ${adminDoc.displayName}."
                    _adminSecurityFeedback.value = true to msg
                    showMessage(msg)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to revoke Super Admin access."
                    _adminSecurityFeedback.value = false to msg
                    showMessage(msg)
                }
            _adminProfileBusy.value = false
        }
    }

    fun adminRevokeInvite(invite: AdminInviteRecord) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminRevokeInvite(invite.id, invite.email)
                .onSuccess { showMessage("Revoked Admin invite for ${invite.email}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not revoke invite.") }
        }
    }

    fun adminCancelPreRegistration(preReg: PreRegisteredUserRecord) {
        if (!_isAdmin.value) return
        viewModelScope.launch {
            repository.adminCancelPreRegistration(preReg.id, preReg.email)
                .onSuccess { showMessage("Cancelled pre-registration for ${preReg.email}.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not cancel pre-registration.") }
        }
    }
}

