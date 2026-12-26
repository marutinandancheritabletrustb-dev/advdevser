package com.example.data

import android.content.Context
import com.example.R
import com.example.auth.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.auth.SessionExpiredAfterSecurityChangeException
import com.example.auth.isTokenInvalidatedAuthException
import com.example.auth.isValidEmailAddress
import com.example.auth.mapFirebaseAuthException
import com.example.auth.provisionUserLoginViaSecondaryApp
import com.example.auth.updateAuthDisplayName
import com.example.core.BackupEngine
import com.example.core.DirectEmailPayload
import com.example.core.DirectEmailSender
import com.example.core.DirectSendResult
import com.example.core.DisputeEngine
import com.example.core.EmailNotificationEngine
import com.example.core.EncodedAttachment
import com.example.core.GRIEVANCE_OFFICER_NAME
import com.example.core.GatewayCaptureRequest
import com.example.core.GatewayCaptureResult
import com.example.core.GatewayOrderRequest
import com.example.core.INDIA_LEGAL_POLICY_VERSION
import com.example.core.IndiaLegalDirectoryData
import com.example.core.OperationType
import com.example.core.PaymentGatewayRegistry
import com.example.core.PreferencesManager
import com.example.core.RazorpayBackendClient
import com.example.core.RazorpayVerificationResponse
import com.example.core.SecurityEngine
import com.example.core.StorageScaleHelper
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class AdminEmailDispatchOutcome(
    val mailId: String,
    val finalStatus: EmailDeliveryStatus,
    val resolvedEmail: String,
    val providerSummary: String,
    val errorMessage: String? = null
)

data class BulkEmailDispatchSummary(
    val attempted: Int,
    val sentCount: Int,
    val failedCount: Int,
    val skippedNoEmailCount: Int,
    val lastError: String? = null
)

class HireAdvocateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val preferencesManager: PreferencesManager? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        preferencesManager = PreferencesManager(context.applicationContext)
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    /**
     * Ensures the Firebase Auth ID token is materialized (or force-refreshed) before Firestore RPCs
     * run, preventing intermittent PERMISSION_DENIED right after login or cold start with a stale JWT.
     */
    suspend fun ensureAuthTokenReady(expectedUid: String, forceRefresh: Boolean = false): Boolean {
        val user = auth.currentUser ?: return false
        if (user.uid != expectedUid) return false
        return try {
            withTimeoutOrNull(8_000L) {
                user.getIdToken(forceRefresh).await()
            }
            auth.currentUser?.uid == expectedUid
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("HireAdvocateRepo", "Auth token refresh warning (force=$forceRefresh): ${e.message}")
            auth.currentUser?.uid == expectedUid
        }
    }

    private fun currentUserEmail(): String = auth.currentUser?.email ?: "unknown@user"

    private fun sanitizeMap(raw: Map<String, Any?>): Map<String, Any> {
        val result = LinkedHashMap<String, Any>()
        for ((key, value) in raw) {
            if (value != null) {
                result[key] = value
            }
        }
        return result
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        expectedUid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // ==================== ADMIN CHECK ====================

    suspend fun checkIsAdmin(uid: String): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            // Seed primary /admins/{uid} document if missing so executive profile & team registry stay populated
            runCatching {
                val ref = db.collection("admins").document(uid)
                val snap = ref.get().await()
                if (!snap.exists()) {
                    ref.set(
                        sanitizeMap(
                            mapOf(
                                "userId" to uid,
                                "email" to (user.email ?: BOOTSTRAPPED_ADMIN_EMAIL).trim().lowercase().take(150),
                                "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Primary Super Admin").take(100),
                                "designation" to "Primary Super Administrator",
                                "alertEmail" to (user.email ?: BOOTSTRAPPED_ADMIN_EMAIL).trim().lowercase().take(150),
                                "grantedBy" to BOOTSTRAPPED_ADMIN_EMAIL,
                                "isPrimary" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    ).await()
                }
            }
            return true
        }
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // ==================== AUDIT LOGGING ====================

    suspend fun recordAuditLog(
        actorRole: String,
        action: String,
        category: String,
        severity: String = "INFO",
        targetId: String? = null,
        details: String
    ): Result<Unit> {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "audit_logs/$logId"
        return try {
            val uid = requireUserId()
            val payload = sanitizeMap(
                mapOf(
                    "actorId" to uid,
                    "actorEmail" to currentUserEmail().take(150),
                    "actorRole" to actorRole,
                    "action" to action.take(120),
                    "category" to category,
                    "severity" to severity,
                    "targetId" to targetId?.take(128),
                    "details" to details.take(600),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("audit_logs").document(logId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ==================== REAL-TIME ROLE-BASED NOTIFICATIONS (/notifications) ====================

    fun observeMyNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user notifications stream." }
        val path = "notifications"
        emitAll(
            db.collection("notifications")
                .whereEqualTo("recipientId", userId)
                .limit(StorageScaleHelper.NOTIFICATIONS_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAdminNotifications(): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "notifications"
        emitAll(
            db.collection("notifications")
                .whereEqualTo("recipientId", ADMIN_NOTIFICATION_RECIPIENT)
                .limit(StorageScaleHelper.ADMIN_NOTIFICATIONS_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun sendNotification(
        recipientId: String,
        recipientRole: String,
        category: NotificationCategory,
        title: String,
        body: String,
        senderNameOverride: String? = null,
        enquiryId: String? = null,
        paymentId: String? = null,
        complaintId: String? = null,
        requirementId: String? = null,
        bidId: String? = null
    ) {
        val cleanRecipient = recipientId.trim()
        if (cleanRecipient.isBlank()) return
        runCatching {
            val senderUid = auth.currentUser?.uid ?: return@runCatching
            // Avoid notifying self for direct user alerts (still allow ADMIN_BROADCAST)
            if (cleanRecipient == senderUid && cleanRecipient != ADMIN_NOTIFICATION_RECIPIENT) return@runCatching
            val safeRole = if (recipientRole in listOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN")) recipientRole else "CLIENT"
            val senderDisplay = senderNameOverride?.trim()?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: currentUserEmail().substringBefore("@").ifBlank { "Hire Advocate" }
            val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val payload = sanitizeMap(
                mapOf(
                    "recipientId" to cleanRecipient.take(128),
                    "recipientRole" to safeRole,
                    "senderId" to senderUid,
                    "senderName" to senderDisplay.take(120),
                    "category" to category.wireValue,
                    "title" to title.trim().ifBlank { "Account Update" }.take(160),
                    "body" to body.trim().ifBlank { "There is a new update in your account." }.take(600),
                    "enquiryId" to enquiryId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "paymentId" to paymentId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "complaintId" to complaintId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "requirementId" to requirementId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "bidId" to bidId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("notifications").document(notifId).set(payload).await()
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).update(
                mapOf(
                    "read" to true,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> {
        if (notificationIds.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            notificationIds.chunked(25).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.update(
                        db.collection("notifications").document(id),
                        mapOf("read" to true, "readAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== USER PROFILE ====================

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val activeUser = auth.currentUser
        if (activeUser == null) {
            return@flow
        }
        val uid = activeUser.uid
        check(uid == userId) { "Refusing cross-user profile stream." }
        val path = "users/$userId"

        // Wait for the current JWT ID token to be ready before opening the profile snapshot listener
        ensureAuthTokenReady(userId, forceRefresh = false)
        if (auth.currentUser?.uid != userId) return@flow

        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .retryWhen { cause, attempt ->
                    val firestoreError = generateSequence(cause) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && cause is CancellationException) return@retryWhen false
                    val code = firestoreError?.code
                    val isTransientAuthOrNet = code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                        code == FirebaseFirestoreException.Code.UNAUTHENTICATED ||
                        code == FirebaseFirestoreException.Code.UNAVAILABLE
                    val stillSignedInAsUser = auth.currentUser?.uid == userId
                    if (isTransientAuthOrNet && stillSignedInAsUser && attempt < 3L) {
                        Log.w(
                            "HireAdvocateRepo",
                            "Transient $code observing $path (attempt ${attempt + 1}/3). Refreshing auth token and retrying."
                        )
                        if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                            code == FirebaseFirestoreException.Code.UNAUTHENTICATED
                        ) {
                            ensureAuthTokenReady(userId, forceRefresh = true)
                        }
                        delay(450L * (attempt + 1))
                        true
                    } else {
                        false
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun createUserProfile(
        displayName: String,
        email: String,
        phone: String?,
        role: UserRole,
        preferredLanguage: String,
        city: String?,
        district: String?,
        state: String?,
        agencyName: String? = null,
        agentLicenseNote: String? = null,
        photoUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "Hire Advocate User" }.take(100)
            val cleanEmail = email.trim().ifBlank { currentUserEmail() }.take(150)
            val resolvedPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.photoUrl?.toString()?.take(140000)
            val payload = sanitizeMap(
                mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                    "role" to role.wireValue,
                    "accountStatus" to "ACTIVE",
                    "preferredLanguage" to preferredLanguage,
                    "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                    "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                    "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                    "agencyName" to agencyName?.trim()?.takeIf { it.isNotBlank() }?.take(120),
                    "agentLicenseNote" to agentLicenseNote?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                    "photoUrl" to resolvedPhoto?.take(140000),
                    "consentAccepted" to true,
                    "blockedUserIds" to emptyList<String>(),
                    "favoriteAdvocateIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("users").document(uid).set(payload).await()
            recordAuditLog(
                actorRole = role.wireValue,
                action = "USER_PROFILE_CREATED",
                category = "AUTH",
                targetId = uid,
                details = "Registered as ${role.wireValue} ($cleanName)"
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.ACCOUNT,
                title = "New ${role.wireValue} Registered",
                body = "$cleanName (${email.trim()}) registered as ${role.wireValue}${city?.let { " in $it" } ?: ""}.",
                senderNameOverride = cleanName
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String? = null,
        phone: String? = null,
        role: UserRole? = null,
        preferredLanguage: String? = null,
        city: String? = null,
        district: String? = null,
        state: String? = null,
        agencyName: String? = null,
        agentLicenseNote: String? = null,
        photoUrl: String? = null,
        blockedUserIds: List<String>? = null,
        favoriteAdvocateIds: List<String>? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = LinkedHashMap<String, Any>()
            displayName?.trim()?.takeIf { it.isNotBlank() }?.let { updates["displayName"] = it.take(100) }
            phone?.trim()?.let { updates["phone"] = it.take(25) }
            role?.let { updates["role"] = it.wireValue }
            preferredLanguage?.let { updates["preferredLanguage"] = it }
            city?.trim()?.let { updates["city"] = it.take(80) }
            district?.trim()?.let { updates["district"] = it.take(80) }
            state?.trim()?.let { updates["state"] = it.take(80) }
            agencyName?.trim()?.let { updates["agencyName"] = it.take(120) }
            agentLicenseNote?.trim()?.let { updates["agentLicenseNote"] = it.take(300) }
            photoUrl?.trim()?.takeIf { it.isNotBlank() }?.let { updates["photoUrl"] = it.take(140000) }
            blockedUserIds?.let { updates["blockedUserIds"] = it.take(100) }
            favoriteAdvocateIds?.let { updates["favoriteAdvocateIds"] = it.take(100) }
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("users").document(uid).update(updates).await()

            // Mirror updated photo to advocate directory document if this user has one
            if (!photoUrl.isNullOrBlank()) {
                runCatching {
                    val advRef = db.collection("advocates").document(uid)
                    if (advRef.get().await().exists()) {
                        advRef.update(
                            mapOf(
                                "photoUrl" to photoUrl.trim().take(140000),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnAccountData(): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            recordAuditLog(
                actorRole = "CLIENT",
                action = "DPDP_ACCOUNT_DELETION_EXECUTED",
                category = "SECURITY",
                severity = "WARNING",
                targetId = uid,
                details = "User executed instant DPDP Act Section 12 account & profile erasure"
            )
            // Remove public advocate directory listing & private verification docs / payout methods if present
            runCatching {
                val advRef = db.collection("advocates").document(uid)
                if (advRef.get().await().exists()) {
                    val vDocs = advRef.collection("verification_docs").get().await()
                    if (!vDocs.isEmpty) {
                        deleteDocumentRefsInChunks(vDocs.documents.map { it.reference })
                    }
                    advRef.delete().await()
                }
            }
            runCatching {
                val payoutMethods = db.collection("payout_methods")
                    .whereEqualTo("advocateId", uid)
                    .get()
                    .await()
                if (!payoutMethods.isEmpty) {
                    deleteDocumentRefsInChunks(payoutMethods.documents.map { it.reference })
                }
            }
            // Mark any active consents as withdrawn
            runCatching {
                val activeConsents = db.collection("consents")
                    .whereEqualTo("userId", uid)
                    .get()
                    .await()
                for (doc in activeConsents.documents) {
                    if (doc.getString("status") == "ACCEPTED") {
                        doc.reference.update(
                            mapOf(
                                "status" to "WITHDRAWN",
                                "withdrawnAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    // ==================== DPDP CONSENT LEDGER (/consents) ====================

    fun observeMyConsents(userId: String): Flow<List<ConsentRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user consent ledger stream." }
        val path = "consents"
        emitAll(
            db.collection("consents")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConsentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.acceptedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun recordDpdpConsent(
        consentScope: String = "CORE_PLATFORM_AND_DPDP",
        languageCode: String = "EN",
        policyVersion: String = INDIA_LEGAL_POLICY_VERSION
    ): Result<String> {
        val consentId = "cns_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "consents/$consentId"
        return try {
            val uid = requireUserId()
            val safeLang = if (languageCode in listOf("EN", "GU", "HI")) languageCode else "EN"
            val payload = mapOf(
                "userId" to uid,
                "policyVersion" to policyVersion.take(40),
                "consentScope" to consentScope,
                "status" to "ACCEPTED",
                "languageCode" to safeLang,
                "acceptedAt" to FieldValue.serverTimestamp()
            )
            db.collection("consents").document(consentId).set(payload).await()
            recordAuditLog(
                actorRole = "CLIENT",
                action = "DPDP_CONSENT_ACCEPTED",
                category = "COMPLIANCE",
                severity = "INFO",
                targetId = consentId,
                details = "Recorded DPDP consent ($consentScope, $policyVersion, lang=$safeLang)"
            )
            Result.success(consentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun withdrawDpdpConsent(consentId: String, consentScope: String): Result<Unit> {
        val path = "consents/$consentId"
        return try {
            requireUserId()
            db.collection("consents").document(consentId).update(
                mapOf(
                    "status" to "WITHDRAWN",
                    "withdrawnAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                actorRole = "CLIENT",
                action = "DPDP_CONSENT_WITHDRAWN",
                category = "COMPLIANCE",
                severity = "WARNING",
                targetId = consentId,
                details = "User withdrew DPDP consent for scope $consentScope under Section 6(4) DPDP Act"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== ADVOCATE DIRECTORY & PROFILE ====================

    fun observePublicAdvocates(limit: Long = StorageScaleHelper.ADVOCATES_PAGE_SIZE): Flow<List<AdvocateProfile>> = flow {
        val uid = requireUserId()
        val path = "advocates"
        emitAll(
            db.collection("advocates")
                .whereEqualTo("listedPublicly", true)
                .limit(limit.coerceIn(10L, StorageScaleHelper.ADMIN_LIST_LIMIT))
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdvocateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyAdvocateProfile(userId: String): Flow<AdvocateProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user advocate profile observation." }
        val path = "advocates/$userId"
        emitAll(
            db.collection("advocates").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AdvocateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun saveAdvocateProfile(
        advocateId: String,
        profile: AdvocateProfile,
        isExisting: Boolean,
        isAdminAction: Boolean = false
    ): Result<Unit> {
        val path = "advocates/$advocateId"
        return try {
            val uid = requireUserId()
            require(profile.fullName.trim().length >= 2) { "Advocate full name is required." }
            require(profile.enrollmentNumber.trim().length >= 3) { "Enrollment number is required." }
            require(profile.practiceAreas.isNotEmpty()) { "Select at least one practice area." }
            require(profile.courts.isNotEmpty()) { "Select at least one court jurisdiction." }
            require(profile.languages.isNotEmpty()) { "Select at least one language." }
            require(profile.officeAddress.trim().length >= 4) { "Office address is required." }

            val safeEnrollmentDate = profile.enrollmentDate.trim().let { if (it.length >= 4) it else "2020-01-01" }.take(30)
            val safeBarCouncil = profile.stateBarCouncil.trim().let { if (it.length >= 3) it else "Bar Council of India" }.take(120)
            val safeQualifications = profile.qualifications.trim().let { if (it.length >= 2) it else "LL.B." }.take(180)
            val safeCity = profile.city.trim().take(80)
            val safeState = profile.state.trim().take(80)
            require(safeCity.length >= 2) { "City is required (min 2 characters)." }
            require(safeState.length >= 2) { "State is required (min 2 characters)." }
            val safeDistrict = profile.district.trim().let { if (it.length >= 2) it else safeCity }.take(80)
            val safePin = profile.pinCode.trim().let { if (it.length >= 4) it else "395001" }.take(12)

            val docExists = isExisting || db.collection("advocates").document(advocateId).get().await().exists()
            val resolvedPhotoUrl = profile.photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000)
                ?: if (!isAdminAction) auth.currentUser?.photoUrl?.toString()?.take(140000) else null
            val resolvedChamberLogo = profile.chamberLogoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000)
            if (docExists) {
                val updates = LinkedHashMap<String, Any>()
                updates["fullName"] = profile.fullName.trim().take(120)
                if (resolvedPhotoUrl != null) {
                    updates["photoUrl"] = resolvedPhotoUrl
                } else if (!isAdminAction || profile.photoUrl == null) {
                    updates["photoUrl"] = FieldValue.delete()
                }
                if (resolvedChamberLogo != null) {
                    updates["chamberLogoUrl"] = resolvedChamberLogo
                } else {
                    updates["chamberLogoUrl"] = FieldValue.delete()
                }
                updates["enrollmentNumber"] = profile.enrollmentNumber.trim().take(60)
                updates["enrollmentDate"] = safeEnrollmentDate
                updates["stateBarCouncil"] = safeBarCouncil
                updates["barAssociation"] = profile.barAssociation?.trim()?.takeIf { it.isNotBlank() }?.take(140) ?: FieldValue.delete()
                updates["qualifications"] = safeQualifications
                updates["professionalQualifications"] = profile.professionalQualifications?.trim()?.takeIf { it.isNotBlank() }?.take(200) ?: FieldValue.delete()
                updates["practiceAreas"] = profile.practiceAreas.take(12)
                updates["courts"] = profile.courts.take(12)
                updates["languages"] = profile.languages.take(10)
                updates["officeAddress"] = profile.officeAddress.trim().take(300)
                updates["chamberAddress"] = profile.chamberAddress?.trim()?.takeIf { it.isNotBlank() }?.take(250) ?: FieldValue.delete()
                updates["city"] = safeCity
                updates["district"] = safeDistrict
                updates["state"] = safeState
                updates["pinCode"] = safePin
                updates["latitude"] = profile.latitude.coerceIn(-90.0, 90.0)
                updates["longitude"] = profile.longitude.coerceIn(-180.0, 180.0)
                updates["workingLocations"] = profile.workingLocations.take(15)
                updates["availabilityStatus"] = profile.availabilityStatus
                updates["workingHours"] = profile.workingHours?.trim()?.takeIf { it.isNotBlank() }?.take(120) ?: FieldValue.delete()
                updates["professionalContact"] = profile.professionalContact?.trim()?.takeIf { it.isNotBlank() }?.take(100) ?: FieldValue.delete()
                updates["yearsOfPractice"] = profile.yearsOfPractice.coerceIn(0L, 70L)
                updates["bioSummary"] = profile.bioSummary?.trim()?.takeIf { it.isNotBlank() }?.take(800) ?: FieldValue.delete()
                updates["listedPublicly"] = profile.listedPublicly
                if (isAdminAction) {
                    updates["verificationStatus"] = profile.verificationStatus
                    updates["verificationNote"] = profile.verificationNote?.trim()?.takeIf { it.isNotBlank() }?.take(400) ?: FieldValue.delete()
                }
                updates["updatedAt"] = FieldValue.serverTimestamp()
                db.collection("advocates").document(advocateId).update(updates).await()
            } else {
                val verification = if (isAdminAction) profile.verificationStatus else "PENDING"
                val ownerUid = if (isAdminAction) advocateId else uid
                val payload = sanitizeMap(
                    mapOf(
                        "userId" to ownerUid,
                        "fullName" to profile.fullName.trim().take(120),
                        "photoUrl" to resolvedPhotoUrl,
                        "chamberLogoUrl" to resolvedChamberLogo,
                        "enrollmentNumber" to profile.enrollmentNumber.trim().take(60),
                        "enrollmentDate" to safeEnrollmentDate,
                        "stateBarCouncil" to safeBarCouncil,
                        "barAssociation" to profile.barAssociation?.trim()?.takeIf { it.isNotBlank() }?.take(140),
                        "qualifications" to safeQualifications,
                        "professionalQualifications" to profile.professionalQualifications?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                        "practiceAreas" to profile.practiceAreas.take(12),
                        "courts" to profile.courts.take(12),
                        "languages" to profile.languages.take(10),
                        "officeAddress" to profile.officeAddress.trim().take(300),
                        "chamberAddress" to profile.chamberAddress?.trim()?.takeIf { it.isNotBlank() }?.take(250),
                        "city" to safeCity,
                        "district" to safeDistrict,
                        "state" to safeState,
                        "pinCode" to safePin,
                        "latitude" to profile.latitude.coerceIn(-90.0, 90.0),
                        "longitude" to profile.longitude.coerceIn(-180.0, 180.0),
                        "workingLocations" to profile.workingLocations.take(15),
                        "availabilityStatus" to profile.availabilityStatus,
                        "workingHours" to profile.workingHours?.trim()?.takeIf { it.isNotBlank() }?.take(120),
                        "professionalContact" to profile.professionalContact?.trim()?.takeIf { it.isNotBlank() }?.take(100),
                        "yearsOfPractice" to profile.yearsOfPractice.coerceIn(0L, 70L),
                        "bioSummary" to profile.bioSummary?.trim()?.takeIf { it.isNotBlank() }?.take(800),
                        "verificationStatus" to verification,
                        "verificationNote" to profile.verificationNote?.trim()?.takeIf { it.isNotBlank() }?.take(400),
                        "listedPublicly" to profile.listedPublicly,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                db.collection("advocates").document(advocateId).set(payload).await()
            }

            recordAuditLog(
                actorRole = if (isAdminAction) "ADMIN" else "ADVOCATE",
                action = if (docExists) "ADVOCATE_PROFILE_UPDATED" else "ADVOCATE_PROFILE_CREATED",
                category = "VERIFICATION",
                targetId = advocateId,
                details = "Saved advocate profile for ${profile.fullName} (${profile.enrollmentNumber})"
            )
            if (!isAdminAction) {
                sendNotification(
                    recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                    recipientRole = "ADMIN",
                    category = NotificationCategory.VERIFICATION,
                    title = if (docExists) "Advocate Profile Updated" else "New Advocate Verification Needed",
                    body = "${profile.fullName} (Bar Reg: ${profile.enrollmentNumber}, ${profile.city}) submitted professional details for verification.",
                    senderNameOverride = profile.fullName
                )
            } else if (!advocateId.startsWith("adv_") && docExists) {
                sendNotification(
                    recipientId = advocateId,
                    recipientRole = "ADVOCATE",
                    category = NotificationCategory.VERIFICATION,
                    title = "Advocate Profile Updated by Admin",
                    body = "Platform Administration updated your professional directory details (${profile.verificationStatus}).",
                    senderNameOverride = "Hire Advocate Admin"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAdvocateAvailability(advocateId: String, status: String, workingHours: String?): Result<Unit> {
        val path = "advocates/$advocateId"
        return try {
            requireUserId()
            val updates = LinkedHashMap<String, Any>()
            updates["availabilityStatus"] = status
            workingHours?.trim()?.takeIf { it.isNotBlank() }?.let { updates["workingHours"] = it.take(120) }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("advocates").document(advocateId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== VERIFICATION DOCUMENTS ====================

    fun observeVerificationDocs(advocateId: String): Flow<List<VerificationDocument>> = flow {
        val uid = requireUserId()
        val path = "advocates/$advocateId/verification_docs"
        emitAll(
            db.collection("advocates").document(advocateId).collection("verification_docs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitVerificationDoc(
        advocateId: String,
        title: String,
        docType: String,
        fileName: String,
        enrollmentReference: String?,
        attachment: com.example.core.EncodedAttachment? = null
    ): Result<Unit> {
        val docId = "vdoc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "advocates/$advocateId/verification_docs/$docId"
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            val cleanFileName = (attachment?.fileName ?: fileName).trim()
            require(cleanTitle.length >= 2) { "Document title must be at least 2 characters." }
            require(cleanFileName.isNotEmpty()) { "Document file name is required." }
            if (attachment != null) {
                require(attachment.base64Data.length <= com.example.core.DocumentAttachmentHelper.MAX_BASE64_CHARS) {
                    "Document is too large to upload directly. Please choose a smaller PDF or photo."
                }
                require(attachment.sizeBytes in 0L..524_288L) {
                    "Document size must be under 480 KB."
                }
            }
            val normalizedType = attachment?.attachmentType?.uppercase()?.takeIf { it in setOf("IMAGE", "PDF", "DOC") }
            val payload = sanitizeMap(
                mapOf(
                    "advocateId" to advocateId,
                    "documentTitle" to cleanTitle.take(140),
                    "documentType" to docType,
                    "fileName" to cleanFileName.take(200),
                    "enrollmentReference" to enrollmentReference?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                    "mimeType" to (attachment?.mimeType ?: "application/pdf").take(80),
                    "attachmentType" to normalizedType,
                    "fileSizeBytes" to attachment?.sizeBytes,
                    "base64Data" to attachment?.base64Data,
                    "reviewStatus" to "SUBMITTED",
                    "revisionCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("advocates").document(advocateId)
                .collection("verification_docs").document(docId)
                .set(payload).await()
            recordAuditLog(
                actorRole = "ADVOCATE",
                action = "VERIFICATION_DOC_SUBMITTED",
                category = "VERIFICATION",
                targetId = advocateId,
                details = "Uploaded $docType ($cleanFileName) for Bar enrollment check"
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.VERIFICATION,
                title = "Bar Verification Document Uploaded",
                body = "Advocate uploaded $cleanTitle ($docType — $cleanFileName) for Bar Council enrollment review."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ==================== LEGAL ENQUIRIES ====================

    fun observeMyEnquiries(userId: String): Flow<List<LegalEnquiry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user enquiries stream." }
        val path = "enquiries"
        emitAll(
            db.collection("enquiries")
                .whereArrayContains("participantUids", userId)
                .limit(StorageScaleHelper.ENQUIRIES_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LegalEnquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitLegalEnquiry(
        clientId: String,
        clientName: String,
        clientPhotoUrl: String? = null,
        advocate: AdvocateProfile,
        agentId: String? = null,
        agentName: String? = null,
        subject: String,
        practiceArea: String,
        description: String,
        state: String,
        district: String,
        courtName: String?,
        conflictParty: String?,
        preferredChannel: String,
        attachmentNames: List<String>
    ): Result<String> {
        val enquiryId = "enq_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "enquiries/$enquiryId"
        return try {
            val uid = requireUserId()
            require(subject.trim().length >= 3) { "Please enter a clear legal matter subject (min 3 chars)." }
            require(description.trim().length >= 10) { "Please describe your legal matter (min 10 chars)." }
            val participants = linkedSetOf(clientId, advocate.id)
            if (!agentId.isNullOrBlank()) participants.add(agentId)
            val resolvedClientPhoto = clientPhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000)
                ?: auth.currentUser?.photoUrl?.toString()?.take(140000)
            val payload = sanitizeMap(
                mapOf(
                    "clientId" to clientId,
                    "clientName" to clientName.trim().take(120),
                    "clientPhotoUrl" to resolvedClientPhoto,
                    "advocateId" to advocate.id,
                    "advocateName" to advocate.fullName.trim().take(120),
                    "advocatePhotoUrl" to advocate.photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000),
                    "agentId" to agentId?.takeIf { it.isNotBlank() },
                    "agentName" to agentName?.trim()?.takeIf { it.isNotBlank() }?.take(120),
                    "subject" to subject.trim().take(180),
                    "practiceArea" to practiceArea.trim().let { if (it.length >= 2) it else "Civil" }.take(80),
                    "description" to description.trim().take(2500),
                    "state" to state.trim().let { if (it.length >= 2) it else advocate.state.ifBlank { "Gujarat" } }.take(80),
                    "district" to district.trim().let { if (it.length >= 2) it else advocate.district.ifBlank { "Surat" } }.take(80),
                    "courtName" to courtName?.trim()?.takeIf { it.isNotBlank() }?.take(150),
                    "conflictParty" to conflictParty?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                    "preferredChannel" to preferredChannel,
                    "attachmentNames" to attachmentNames.take(10),
                    "status" to "SUBMITTED",
                    "blockedByUids" to emptyList<String>(),
                    "consentDeclared" to true,
                    "participantUids" to participants.toList(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("enquiries").document(enquiryId).set(payload).await()
            recordAuditLog(
                actorRole = if (agentId == uid) "AGENT" else "CLIENT",
                action = "LEGAL_ENQUIRY_SUBMITTED",
                category = "ENQUIRY",
                targetId = enquiryId,
                details = "Submitted $practiceArea enquiry to ${advocate.fullName}"
            )
            sendNotification(
                recipientId = advocate.id,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.ENQUIRY,
                title = "New Legal Enquiry: ${subject.trim().take(60)}",
                body = "${clientName.trim()} requested legal consultation in $practiceArea ($district, $state). Tap to review & respond.",
                senderNameOverride = clientName.trim(),
                enquiryId = enquiryId
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.ENQUIRY,
                title = "New Legal Matter Created",
                body = "${clientName.trim()} submitted '$practiceArea' enquiry to ${advocate.fullName}.",
                senderNameOverride = clientName.trim(),
                enquiryId = enquiryId
            )
            Result.success(enquiryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun advocateUpdateEnquiry(
        enquiryId: String,
        newStatus: EnquiryStatus,
        responseText: String?,
        milestoneSummary: String?,
        feeEstimateInr: Long?
    ): Result<Unit> {
        val path = "enquiries/$enquiryId"
        return try {
            requireUserId()
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = newStatus.wireValue
            responseText?.trim()?.takeIf { it.isNotBlank() }?.let { updates["advocateResponse"] = it.take(1500) }
            milestoneSummary?.trim()?.takeIf { it.isNotBlank() }?.let { updates["milestoneSummary"] = it.take(800) }
            feeEstimateInr?.takeIf { it >= 0L }?.let { updates["feeEstimateInr"] = it.coerceAtMost(50000000L) }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("enquiries").document(enquiryId).update(updates).await()
            recordAuditLog(
                actorRole = "ADVOCATE",
                action = "ENQUIRY_STAGE_UPDATED",
                category = "ENQUIRY",
                targetId = enquiryId,
                details = "Moved enquiry to ${newStatus.label}"
            )
            runCatching {
                val snap = db.collection("enquiries").document(enquiryId).get().await()
                val enqClientId = snap.getString("clientId").orEmpty()
                val enqAgentId = snap.getString("agentId").orEmpty()
                val enqAdvName = snap.getString("advocateName").orEmpty().ifBlank { "Your Advocate" }
                val enqSubject = snap.getString("subject").orEmpty().ifBlank { "Legal Matter" }
                val feeNote = feeEstimateInr?.takeIf { it > 0L }?.let { " • Estimate: ₹$it" } ?: ""
                val msgBody = "$enqAdvName moved '$enqSubject' to ${newStatus.label}$feeNote.${responseText?.trim()?.takeIf { it.isNotBlank() }?.let { " Note: ${it.take(120)}" } ?: ""}"
                if (enqClientId.isNotBlank()) {
                    sendNotification(
                        recipientId = enqClientId,
                        recipientRole = "CLIENT",
                        category = NotificationCategory.ENQUIRY,
                        title = "Matter Update: ${newStatus.label}",
                        body = msgBody,
                        senderNameOverride = enqAdvName,
                        enquiryId = enquiryId
                    )
                }
                if (enqAgentId.isNotBlank() && enqAgentId != enqClientId) {
                    sendNotification(
                        recipientId = enqAgentId,
                        recipientRole = "AGENT",
                        category = NotificationCategory.ENQUIRY,
                        title = "Coordinated Matter Update: ${newStatus.label}",
                        body = msgBody,
                        senderNameOverride = enqAdvName,
                        enquiryId = enquiryId
                    )
                }
                if (newStatus.terminal()) {
                    val enqSubject = snap.getString("subject").orEmpty().ifBlank { "Legal Matter" }
                    val enqClientName = snap.getString("clientName").orEmpty().ifBlank { "Client" }
                    if (enqClientId.isNotBlank()) {
                        queueTransactionalEmail(
                            eventType = EmailEventType.MATTER_COMPLETED_CLOSED,
                            recipientUid = enqClientId,
                            recipientName = enqClientName,
                            recipientRole = "CLIENT",
                            headline = "Matter Marked ${newStatus.label}: $enqSubject",
                            introLine = "$enqAdvName marked your legal matter as ${newStatus.label}. Chat messaging and case document uploads/deletions are now locked in read-only archival mode.",
                            details = listOf(
                                "Matter" to enqSubject,
                                "Advocate" to enqAdvName,
                                "Final Status" to newStatus.label,
                                "Archive Policy" to "Read-only archive (chat & document edits disabled)"
                            ),
                            referenceId = enquiryId
                        )
                    }
                    queueTransactionalEmail(
                        eventType = EmailEventType.MATTER_COMPLETED_CLOSED,
                        recipientUid = requireUserId(),
                        recipientName = enqAdvName,
                        recipientRole = "ADVOCATE",
                        headline = "Matter Archived (${newStatus.label}): $enqSubject",
                        introLine = "You marked '$enqSubject' as ${newStatus.label}. All records, receipts, and past messages remain viewable in read-only archive mode.",
                        details = listOf(
                            "Matter" to enqSubject,
                            "Client" to enqClientName,
                            "Final Status" to newStatus.label
                        ),
                        referenceId = enquiryId
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clientUpdateEnquiryStatus(
        enquiryId: String,
        newStatus: EnquiryStatus,
        attachmentNames: List<String>? = null
    ): Result<Unit> {
        val path = "enquiries/$enquiryId"
        return try {
            requireUserId()
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = newStatus.wireValue
            attachmentNames?.let { updates["attachmentNames"] = it.take(10) }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("enquiries").document(enquiryId).update(updates).await()
            recordAuditLog(
                actorRole = "CLIENT",
                action = "CLIENT_ENQUIRY_STATUS_UPDATED",
                category = "ENQUIRY",
                targetId = enquiryId,
                details = "Client updated enquiry status to ${newStatus.label}"
            )
            runCatching {
                val snap = db.collection("enquiries").document(enquiryId).get().await()
                val enqAdvId = snap.getString("advocateId").orEmpty()
                val enqClientName = snap.getString("clientName").orEmpty().ifBlank { "Client" }
                val enqSubject = snap.getString("subject").orEmpty().ifBlank { "Legal Matter" }
                if (enqAdvId.isNotBlank()) {
                    sendNotification(
                        recipientId = enqAdvId,
                        recipientRole = "ADVOCATE",
                        category = NotificationCategory.ENQUIRY,
                        title = "Client Updated Matter: ${newStatus.label}",
                        body = "$enqClientName updated '$enqSubject' to ${newStatus.label}.",
                        senderNameOverride = enqClientName,
                        enquiryId = enquiryId
                    )
                }
                if (newStatus.terminal()) {
                    val enqAdvName = snap.getString("advocateName").orEmpty().ifBlank { "Advocate" }
                    queueTransactionalEmail(
                        eventType = EmailEventType.MATTER_COMPLETED_CLOSED,
                        recipientUid = requireUserId(),
                        recipientName = enqClientName,
                        recipientRole = "CLIENT",
                        headline = "Work ${newStatus.label}: $enqSubject",
                        introLine = "You have marked this legal engagement as ${newStatus.label}. Chat, new file uploads, document deletion, and milestone edits are now safely locked in read-only archive mode.",
                        details = listOf(
                            "Matter" to enqSubject,
                            "Advocate" to enqAdvName,
                            "Final Status" to newStatus.label,
                            "Vault & Chat Access" to "Read-Only Archive (View & Print Receipts Enabled)"
                        ),
                        referenceId = enquiryId
                    )
                    if (enqAdvId.isNotBlank()) {
                        queueTransactionalEmail(
                            eventType = EmailEventType.MATTER_COMPLETED_CLOSED,
                            recipientUid = enqAdvId,
                            recipientName = enqAdvName,
                            recipientRole = "ADVOCATE",
                            headline = "Client Marked Work ${newStatus.label}: $enqSubject",
                            introLine = "$enqClientName finalized and closed '$enqSubject' as ${newStatus.label}. Messaging and document vault are now read-only archived.",
                            details = listOf(
                                "Matter" to enqSubject,
                                "Client" to enqClientName,
                                "Final Status" to newStatus.label
                            ),
                            referenceId = enquiryId
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setEnquiryThreadBlocked(
        enquiryId: String,
        currentBlockedBy: List<String>,
        block: Boolean
    ): Result<Unit> {
        val path = "enquiries/$enquiryId"
        return try {
            val uid = requireUserId()
            val updated = if (block) {
                (currentBlockedBy + uid).distinct().take(3)
            } else {
                currentBlockedBy.filterNot { it == uid }
            }
            db.collection("enquiries").document(enquiryId).update(
                mapOf(
                    "blockedByUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== SECURE MESSAGING ====================

    fun observeMessages(enquiryId: String, userId: String, @Suppress("UNUSED_PARAMETER") isAdmin: Boolean): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user chat observation." }
        val path = "enquiries/$enquiryId/messages"
        // Privileged Attorney-Client chats are strictly participant-scoped (no default Admin blanket read)
        val query = db.collection("enquiries").document(enquiryId).collection("messages")
            .whereArrayContains("participantUids", userId)
            .limit(StorageScaleHelper.CHAT_MESSAGES_LIMIT)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun sendChatMessage(
        enquiry: LegalEnquiry,
        senderName: String,
        senderRole: String,
        senderPhotoUrl: String? = null,
        body: String,
        attachment: EncodedAttachment? = null
    ): Result<Unit> {
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "enquiries/${enquiry.id}/messages/$msgId"
        return try {
            val uid = requireUserId()
            if (EnquiryStatus.fromWire(enquiry.status).terminal() && senderRole != "ADMIN") {
                return Result.failure(IllegalStateException("Work is ${EnquiryStatus.fromWire(enquiry.status).label}. Messaging is disabled on archived matters."))
            }
            if (enquiry.blockedByUids.isNotEmpty() && senderRole != "ADMIN") {
                return Result.failure(IllegalStateException("Messaging is blocked on this conversation."))
            }
            val cleanBody = body.trim().ifBlank {
                if (attachment != null) "Shared document: ${attachment.fileName}" else ""
            }
            require(cleanBody.isNotEmpty()) { "Message cannot be empty." }
            val resolvedPhoto = senderPhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000)
                ?: auth.currentUser?.photoUrl?.toString()?.take(140000)
            val payload = sanitizeMap(
                mapOf(
                    "enquiryId" to enquiry.id,
                    "senderId" to uid,
                    "senderName" to senderName.trim().ifBlank { "Participant" }.take(120),
                    "senderRole" to senderRole,
                    "senderPhotoUrl" to resolvedPhoto,
                    "body" to cleanBody.take(2000),
                    "attachmentName" to attachment?.fileName?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                    "attachmentType" to (attachment?.attachmentType ?: "NONE"),
                    "attachmentMimeType" to attachment?.mimeType?.take(140),
                    "attachmentData" to attachment?.base64Data?.take(700000),
                    "attachmentSizeBytes" to attachment?.sizeBytes?.coerceIn(0L, 600000L),
                    "readByRecipient" to false,
                    "participantUids" to enquiry.participantUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("enquiries").document(enquiry.id)
                .collection("messages").document(msgId)
                .set(payload).await()
            enquiry.participantUids.filter { it != uid }.forEach { targetUid ->
                val targetRole = when (targetUid) {
                    enquiry.advocateId -> "ADVOCATE"
                    enquiry.agentId -> "AGENT"
                    else -> "CLIENT"
                }
                sendNotification(
                    recipientId = targetUid,
                    recipientRole = targetRole,
                    category = NotificationCategory.CHAT,
                    title = "New Message from ${senderName.trim().ifBlank { "Participant" }}",
                    body = "${enquiry.subject}: ${cleanBody.take(140)}",
                    senderNameOverride = senderName.trim(),
                    enquiryId = enquiry.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessageRead(enquiryId: String, messageId: String): Result<Unit> {
        val path = "enquiries/$enquiryId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("enquiries").document(enquiryId)
                .collection("messages").document(messageId)
                .update(mapOf("readByRecipient" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== CASE DOCUMENTS VAULT ====================

    fun observeCaseDocuments(enquiryId: String, @Suppress("UNUSED_PARAMETER") isAdmin: Boolean = false): Flow<List<CaseDocument>> = flow {
        val uid = requireUserId()
        val path = "enquiries/$enquiryId/documents"
        // Privileged Case Documents are strictly participant-scoped (BSA s.132 / DPDP confidentiality)
        val query = db.collection("enquiries").document(enquiryId).collection("documents")
            .whereArrayContains("participantUids", uid)
            .limit(StorageScaleHelper.CASE_DOCUMENTS_LIMIT)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CaseDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun uploadCaseDocument(
        enquiry: LegalEnquiry,
        uploaderName: String,
        uploaderRole: String,
        uploaderPhotoUrl: String? = null,
        title: String,
        category: DocumentCategory,
        attachment: EncodedAttachment,
        notes: String? = null
    ): Result<String> {
        val docId = "cdoc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "enquiries/${enquiry.id}/documents/$docId"
        return try {
            val uid = requireUserId()
            if (EnquiryStatus.fromWire(enquiry.status).terminal() && uploaderRole != "ADMIN") {
                return Result.failure(IllegalStateException("Work is ${EnquiryStatus.fromWire(enquiry.status).label}. Uploading new case files is disabled on archived matters."))
            }
            val budgetCheck = StorageScaleHelper.checkInlineFileBudget(attachment.sizeBytes)
            if (budgetCheck is StorageScaleHelper.PayloadBudgetCheck.TooLarge) {
                return Result.failure(IllegalStateException(budgetCheck.message))
            }
            val safeTitle = title.trim().ifBlank { attachment.fileName.substringBeforeLast('.') }.let {
                if (it.length >= 2) it else "Case Document"
            }.take(160)
            val resolvedPhoto = uploaderPhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(StorageScaleHelper.MAX_INLINE_PHOTO_URL_CHARS)
                ?: auth.currentUser?.photoUrl?.toString()?.take(StorageScaleHelper.MAX_INLINE_PHOTO_URL_CHARS)
            val payload = sanitizeMap(
                mapOf(
                    "enquiryId" to enquiry.id,
                    "uploaderId" to uid,
                    "uploaderName" to uploaderName.trim().ifBlank { "Participant" }.take(120),
                    "uploaderRole" to uploaderRole,
                    "uploaderPhotoUrl" to resolvedPhoto,
                    "title" to safeTitle,
                    "category" to category.wireValue,
                    "fileName" to attachment.fileName.trim().ifBlank { "document" }.take(200),
                    "mimeType" to attachment.mimeType.ifBlank { "application/octet-stream" }.take(140),
                    "fileType" to attachment.attachmentType,
                    "sizeBytes" to attachment.sizeBytes.coerceIn(1L, 600000L),
                    "fileData" to attachment.base64Data.take(700000),
                    "notes" to notes?.trim()?.takeIf { it.isNotBlank() }?.take(600),
                    "participantUids" to enquiry.participantUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("enquiries").document(enquiry.id)
                .collection("documents").document(docId)
                .set(payload).await()
            recordAuditLog(
                actorRole = uploaderRole,
                action = "CASE_DOCUMENT_UPLOADED",
                category = "ENQUIRY",
                targetId = docId,
                details = "Uploaded ${category.label} '${safeTitle}' (${attachment.fileName}) to case ${enquiry.id}"
            )
            enquiry.participantUids.filter { it != uid }.forEach { targetUid ->
                val targetRole = when (targetUid) {
                    enquiry.advocateId -> "ADVOCATE"
                    enquiry.agentId -> "AGENT"
                    else -> "CLIENT"
                }
                sendNotification(
                    recipientId = targetUid,
                    recipientRole = targetRole,
                    category = NotificationCategory.DOCUMENT,
                    title = "New Case Document: $safeTitle",
                    body = "${uploaderName.trim()} uploaded ${category.label} (${attachment.fileName}) in '${enquiry.subject}'.",
                    senderNameOverride = uploaderName.trim(),
                    enquiryId = enquiry.id
                )
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCaseDocument(enquiryId: String, docId: String, actorRole: String): Result<Unit> {
        val path = "enquiries/$enquiryId/documents/$docId"
        return try {
            requireUserId()
            if (actorRole != "ADMIN") {
                val enqSnap = db.collection("enquiries").document(enquiryId).get().await()
                val enqStatus = EnquiryStatus.fromWire(enqSnap.getString("status"))
                if (enqStatus.terminal()) {
                    return Result.failure(IllegalStateException("Work is ${enqStatus.label}. Deleting case documents is disabled on archived matters."))
                }
            }
            db.collection("enquiries").document(enquiryId)
                .collection("documents").document(docId)
                .delete().await()
            recordAuditLog(
                actorRole = actorRole,
                action = "CASE_DOCUMENT_DELETED",
                category = "ENQUIRY",
                targetId = docId,
                details = "Removed case document $docId from enquiry $enquiryId"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== POST-COMPLETION ADVOCATE REVIEWS ====================

    fun observeAllReviews(): Flow<List<AdvocateReview>> = flow {
        val uid = requireUserId()
        val path = "reviews"
        emitAll(
            db.collection("reviews")
                .limit(StorageScaleHelper.REVIEWS_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdvocateReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitAdvocateReview(
        enquiry: LegalEnquiry,
        clientName: String,
        clientPhotoUrl: String? = null,
        rating: Int,
        comment: String?
    ): Result<Unit> {
        val reviewId = "rev_${enquiry.id}"
        val path = "reviews/$reviewId"
        return try {
            val uid = requireUserId()
            val safeRating = rating.coerceIn(1, 5)
            val cleanComment = comment?.trim()?.takeIf { it.isNotBlank() }?.take(1000)
            val resolvedPhoto = clientPhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000)
                ?: auth.currentUser?.photoUrl?.toString()?.take(140000)
            val docRef = db.collection("reviews").document(reviewId)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = LinkedHashMap<String, Any>()
                updates["rating"] = safeRating
                updates["comment"] = cleanComment ?: ""
                resolvedPhoto?.let { updates["clientPhotoUrl"] = it }
                updates["updatedAt"] = FieldValue.serverTimestamp()
                docRef.update(updates).await()
            } else {
                val payload = sanitizeMap(
                    mapOf(
                        "enquiryId" to enquiry.id,
                        "advocateId" to enquiry.advocateId,
                        "advocateName" to enquiry.advocateName.trim().ifBlank { "Advocate" }.take(120),
                        "clientId" to uid,
                        "clientName" to clientName.trim().ifBlank { enquiry.clientName }.take(120),
                        "clientPhotoUrl" to resolvedPhoto,
                        "practiceArea" to enquiry.practiceArea.trim().ifBlank { "Legal Matter" }.take(80),
                        "rating" to safeRating,
                        "comment" to cleanComment,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.set(payload).await()
            }
            recordAuditLog(
                actorRole = "CLIENT",
                action = "ADVOCATE_REVIEW_SUBMITTED",
                category = "ENQUIRY",
                targetId = reviewId,
                details = "Submitted $safeRating★ review for ${enquiry.advocateName} on completed matter ${enquiry.id}"
            )
            sendNotification(
                recipientId = enquiry.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.ENQUIRY,
                title = "Client Feedback Received ($safeRating★)",
                body = "${clientName.trim()} submitted feedback on '${enquiry.subject}'.",
                senderNameOverride = clientName.trim(),
                enquiryId = enquiry.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ==================== PAYMENTS & INVOICES ====================

    fun observeMyPayments(userId: String): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user payments stream." }
        val path = "payments"
        emitAll(
            db.collection("payments")
                .whereArrayContains("participantUids", userId)
                .limit(StorageScaleHelper.PAYMENTS_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // ==================== FREELANCING MILESTONES & DIGITAL AGREEMENTS ====================

    fun observeMilestones(enquiryId: String, isAdmin: Boolean = false): Flow<List<EngagementMilestone>> = flow {
        val uid = requireUserId()
        val path = "enquiries/$enquiryId/milestones"
        val baseRef = db.collection("enquiries").document(enquiryId).collection("milestones")
        val query = (if (isAdmin) baseRef else baseRef.whereArrayContains("participantUids", uid))
            .limit(StorageScaleHelper.MILESTONES_LIMIT)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(EngagementMilestone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.orderIndex }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createMilestone(
        enquiry: LegalEnquiry,
        title: String,
        scopeDescription: String,
        amountInr: Long,
        dueLabel: String,
        maxRevisions: Int,
        orderIndex: Int
    ): Result<String> {
        val milestoneId = "ms_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "enquiries/${enquiry.id}/milestones/$milestoneId"
        return try {
            val uid = requireUserId()
            if (EnquiryStatus.fromWire(enquiry.status).terminal()) {
                return Result.failure(IllegalStateException("Cannot add milestones after work is completed or closed."))
            }
            require(title.trim().length >= 3) { "Milestone title must be at least 3 characters." }
            require(scopeDescription.trim().length >= 5) { "Milestone scope must be at least 5 characters." }
            require(amountInr in 1L..50000000L) { "Milestone fee must be between ₹1 and ₹5,00,00,000." }
            val safeRevisions = maxRevisions.coerceIn(0, 10)
            val safeOrder = orderIndex.coerceIn(1, 50)
            val payload = sanitizeMap(
                mapOf(
                    "enquiryId" to enquiry.id,
                    "clientId" to enquiry.clientId,
                    "advocateId" to enquiry.advocateId,
                    "orderIndex" to safeOrder,
                    "title" to title.trim().take(140),
                    "scopeDescription" to scopeDescription.trim().take(1500),
                    "amountInr" to amountInr,
                    "dueLabel" to dueLabel.trim().takeIf { it.isNotBlank() }?.take(80),
                    "status" to MilestoneStatus.PROPOSED.wireValue,
                    "revisionsUsed" to 0,
                    "maxRevisions" to safeRevisions,
                    "participantUids" to enquiry.participantUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("enquiries").document(enquiry.id)
                .collection("milestones").document(milestoneId)
                .set(payload).await()
            recordAuditLog(
                actorRole = if (uid == enquiry.advocateId) "ADVOCATE" else "ADMIN",
                action = "MILESTONE_PROPOSED",
                category = "ENQUIRY",
                targetId = milestoneId,
                details = "Proposed milestone '$title' (₹$amountInr, max $safeRevisions revisions) on ${enquiry.id}"
            )
            sendNotification(
                recipientId = enquiry.clientId,
                recipientRole = "CLIENT",
                category = NotificationCategory.MILESTONE,
                title = "New Milestone Proposed: ₹$amountInr",
                body = "${enquiry.advocateName} proposed Milestone #$safeOrder '${title.trim()}' (₹$amountInr) for '${enquiry.subject}'. Review & fund Escrow when ready.",
                senderNameOverride = enquiry.advocateName,
                enquiryId = enquiry.id
            )
            enquiry.agentId?.takeIf { it.isNotBlank() && it != enquiry.clientId }?.let { agId ->
                sendNotification(
                    recipientId = agId,
                    recipientRole = "AGENT",
                    category = NotificationCategory.MILESTONE,
                    title = "Milestone Proposed: ₹$amountInr",
                    body = "${enquiry.advocateName} proposed '${title.trim()}' (₹$amountInr) for '${enquiry.subject}'.",
                    senderNameOverride = enquiry.advocateName,
                    enquiryId = enquiry.id
                )
            }
            Result.success(milestoneId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProposedMilestone(enquiryId: String, milestoneId: String): Result<Unit> {
        val path = "enquiries/$enquiryId/milestones/$milestoneId"
        return try {
            requireUserId()
            db.collection("enquiries").document(enquiryId)
                .collection("milestones").document(milestoneId)
                .delete().await()
            recordAuditLog(
                actorRole = "ADVOCATE",
                action = "MILESTONE_REMOVED",
                category = "ENQUIRY",
                targetId = milestoneId,
                details = "Removed proposed milestone $milestoneId before escrow funding"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun advocateUpdateMilestoneWork(
        enquiryId: String,
        milestoneId: String,
        nextStatus: MilestoneStatus,
        deliverableNote: String?,
        deliverableFileName: String?
    ): Result<Unit> {
        val path = "enquiries/$enquiryId/milestones/$milestoneId"
        return try {
            requireUserId()
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = nextStatus.wireValue
            deliverableNote?.trim()?.takeIf { it.isNotBlank() }?.let { updates["deliverableNote"] = it.take(2000) }
            deliverableFileName?.trim()?.takeIf { it.isNotBlank() }?.let { updates["deliverableFileName"] = it.take(200) }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("enquiries").document(enquiryId)
                .collection("milestones").document(milestoneId)
                .update(updates).await()
            recordAuditLog(
                actorRole = "ADVOCATE",
                action = "MILESTONE_${nextStatus.wireValue}",
                category = "ENQUIRY",
                targetId = milestoneId,
                details = "Advocate updated milestone to ${nextStatus.label}: ${deliverableNote?.take(120) ?: "Work update"}"
            )
            runCatching {
                val snap = db.collection("enquiries").document(enquiryId).get().await()
                val enqClientId = snap.getString("clientId").orEmpty()
                val enqAgentId = snap.getString("agentId").orEmpty()
                val enqAdvName = snap.getString("advocateName").orEmpty().ifBlank { "Advocate" }
                val enqSubject = snap.getString("subject").orEmpty().ifBlank { "Legal Matter" }
                val bodyMsg = if (nextStatus == MilestoneStatus.DELIVERED) {
                    "$enqAdvName submitted a milestone deliverable for '$enqSubject'. Review and approve to release Escrow."
                } else {
                    "$enqAdvName updated milestone status to ${nextStatus.label} for '$enqSubject'."
                }
                if (enqClientId.isNotBlank()) {
                    sendNotification(
                        recipientId = enqClientId,
                        recipientRole = "CLIENT",
                        category = NotificationCategory.MILESTONE,
                        title = if (nextStatus == MilestoneStatus.DELIVERED) "Deliverable Ready for Review" else "Milestone: ${nextStatus.label}",
                        body = bodyMsg,
                        senderNameOverride = enqAdvName,
                        enquiryId = enquiryId
                    )
                }
                if (enqAgentId.isNotBlank() && enqAgentId != enqClientId) {
                    sendNotification(
                        recipientId = enqAgentId,
                        recipientRole = "AGENT",
                        category = NotificationCategory.MILESTONE,
                        title = "Milestone: ${nextStatus.label}",
                        body = bodyMsg,
                        senderNameOverride = enqAdvName,
                        enquiryId = enquiryId
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clientRequestMilestoneRevision(
        enquiryId: String,
        milestone: EngagementMilestone,
        revisionFeedback: String
    ): Result<Unit> {
        val path = "enquiries/$enquiryId/milestones/${milestone.id}"
        return try {
            requireUserId()
            require(revisionFeedback.trim().length >= 5) { "Please describe what needs revision (min 5 chars)." }
            require(milestone.revisionsUsed < milestone.maxRevisions) {
                "Maximum revision rounds (${milestone.maxRevisions}) reached for this milestone."
            }
            val nextRev = (milestone.revisionsUsed + 1L).toInt()
            db.collection("enquiries").document(enquiryId)
                .collection("milestones").document(milestone.id)
                .update(
                    mapOf(
                        "status" to MilestoneStatus.REVISION_REQUESTED.wireValue,
                        "revisionsUsed" to nextRev,
                        "revisionFeedback" to revisionFeedback.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            recordAuditLog(
                actorRole = "CLIENT",
                action = "MILESTONE_REVISION_REQUESTED",
                category = "ENQUIRY",
                severity = "WARNING",
                targetId = milestone.id,
                details = "Client requested revision #$nextRev/${milestone.maxRevisions}: ${revisionFeedback.take(140)}"
            )
            sendNotification(
                recipientId = milestone.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.MILESTONE,
                title = "Revision Requested (#$nextRev/${milestone.maxRevisions})",
                body = "Client requested changes on '${milestone.title}': ${revisionFeedback.trim().take(160)}",
                enquiryId = enquiryId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun signDigitalAgreement(
        enquiry: LegalEnquiry,
        isAdvocateSigner: Boolean,
        termsText: String,
        totalFeeInr: Long,
        maxRevisions: Int,
        includeAdvocateLogo: Boolean? = null,
        agreementLogoUrl: String? = null
    ): Result<Unit> {
        val path = "enquiries/${enquiry.id}"
        return try {
            val uid = requireUserId()
            val safeTerms = termsText.trim().ifBlank {
                "Standard BCI Rule 36 Compliant Engagement Agreement for ${enquiry.subject}. Milestones are held in Sandbox Escrow Vault and released upon deliverable review."
            }.take(5000)
            val currentAgreement = AgreementStatus.fromWire(enquiry.agreementStatus)
            val nextStatus = when {
                isAdvocateSigner && (currentAgreement == AgreementStatus.CLIENT_SIGNED || currentAgreement == AgreementStatus.DUAL_SIGNED) ->
                    AgreementStatus.DUAL_SIGNED
                !isAdvocateSigner && (currentAgreement == AgreementStatus.ADVOCATE_SIGNED || currentAgreement == AgreementStatus.DUAL_SIGNED) ->
                    AgreementStatus.DUAL_SIGNED
                isAdvocateSigner -> AgreementStatus.ADVOCATE_SIGNED
                else -> AgreementStatus.CLIENT_SIGNED
            }
            val contractHash = SecurityEngine.computeAgreementHash(
                enquiryId = enquiry.id,
                clientId = enquiry.clientId,
                advocateId = enquiry.advocateId,
                subject = enquiry.subject,
                totalFeeInr = totalFeeInr.coerceAtLeast(0L),
                maxRevisions = maxRevisions.coerceIn(0, 10)
            )
            val updates = LinkedHashMap<String, Any>()
            updates["agreementStatus"] = nextStatus.wireValue
            updates["agreementHash"] = contractHash
            if (isAdvocateSigner) {
                updates["agreementTerms"] = safeTerms
                updates["maxRevisions"] = maxRevisions.coerceIn(0, 10)
                includeAdvocateLogo?.let { updates["includeAdvocateLogo"] = it }
                agreementLogoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000)?.let {
                    updates["agreementLogoUrl"] = it
                }
                updates["advocateSignedAt"] = FieldValue.serverTimestamp()
                if (nextStatus == AgreementStatus.DUAL_SIGNED) {
                    updates["status"] = EnquiryStatus.CONFIRMED.wireValue
                } else if (EnquiryStatus.fromWire(enquiry.status).stepIndex < EnquiryStatus.DISCUSSION.stepIndex) {
                    updates["status"] = EnquiryStatus.DISCUSSION.wireValue
                }
            } else {
                if (enquiry.agreementTerms.isNullOrBlank()) {
                    updates["agreementTerms"] = safeTerms
                    updates["maxRevisions"] = maxRevisions.coerceIn(0, 10)
                }
                updates["clientSignedAt"] = FieldValue.serverTimestamp()
                if (nextStatus == AgreementStatus.DUAL_SIGNED) {
                    updates["status"] = EnquiryStatus.CONFIRMED.wireValue
                }
            }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("enquiries").document(enquiry.id).update(updates).await()
            recordAuditLog(
                actorRole = if (isAdvocateSigner) "ADVOCATE" else "CLIENT",
                action = "DIGITAL_AGREEMENT_${nextStatus.wireValue}",
                category = "SECURITY",
                targetId = enquiry.id,
                details = "Digital engagement agreement signed by ${if (isAdvocateSigner) "Advocate" else "Client"} ($uid). Seal: ${SecurityEngine.shortHash(contractHash)}"
            )
            if (isAdvocateSigner) {
                sendNotification(
                    recipientId = enquiry.clientId,
                    recipientRole = "CLIENT",
                    category = NotificationCategory.AGREEMENT,
                    title = if (nextStatus == AgreementStatus.DUAL_SIGNED) "Agreement Dual-Signed & Sealed!" else "Advocate Signed Digital Agreement",
                    body = if (nextStatus == AgreementStatus.DUAL_SIGNED) {
                        "${enquiry.advocateName} counter-signed the Engagement Agreement for '${enquiry.subject}' (SHA-256 sealed)."
                    } else {
                        "${enquiry.advocateName} signed the Digital Engagement Agreement for '${enquiry.subject}'. Please review and counter-sign."
                    },
                    senderNameOverride = enquiry.advocateName,
                    enquiryId = enquiry.id
                )
            } else {
                sendNotification(
                    recipientId = enquiry.advocateId,
                    recipientRole = "ADVOCATE",
                    category = NotificationCategory.AGREEMENT,
                    title = if (nextStatus == AgreementStatus.DUAL_SIGNED) "Agreement Dual-Signed & Sealed!" else "Client Signed Digital Agreement",
                    body = if (nextStatus == AgreementStatus.DUAL_SIGNED) {
                        "${enquiry.clientName} counter-signed the Engagement Agreement for '${enquiry.subject}'. Matter is now Confirmed!"
                    } else {
                        "${enquiry.clientName} signed the Digital Engagement Agreement for '${enquiry.subject}'. Tap to review and counter-sign."
                    },
                    senderNameOverride = enquiry.clientName,
                    enquiryId = enquiry.id
                )
            }
            if (nextStatus == AgreementStatus.DUAL_SIGNED) {
                val shortSeal = SecurityEngine.shortHash(contractHash)
                queueTransactionalEmail(
                    eventType = EmailEventType.AGREEMENT_DUAL_SIGNED,
                    recipientUid = enquiry.clientId,
                    recipientName = enquiry.clientName,
                    recipientRole = "CLIENT",
                    headline = "Engagement Agreement Dual-Signed: ${enquiry.subject}",
                    introLine = "Both Client and Advocate have digitally executed the Engagement Agreement. The contract is SHA-256 sealed and matter status is Confirmed.",
                    details = listOf(
                        "Matter" to enquiry.subject,
                        "Advocate" to enquiry.advocateName,
                        "SHA-256 Seal" to shortSeal,
                        "Revision Allowance" to "${maxRevisions.coerceIn(0, 10)} revision(s)"
                    ),
                    referenceId = enquiry.id
                )
                queueTransactionalEmail(
                    eventType = EmailEventType.AGREEMENT_DUAL_SIGNED,
                    recipientUid = enquiry.advocateId,
                    recipientName = enquiry.advocateName,
                    recipientRole = "ADVOCATE",
                    headline = "Engagement Agreement Dual-Signed: ${enquiry.subject}",
                    introLine = "Your Digital Engagement Agreement with ${enquiry.clientName} is now dual-signed and cryptographically sealed.",
                    details = listOf(
                        "Matter" to enquiry.subject,
                        "Client" to enquiry.clientName,
                        "SHA-256 Seal" to shortSeal
                    ),
                    referenceId = enquiry.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== TWO-WAY SANDBOX ESCROW PAYMENTS & REFUNDS ====================

    suspend fun createPaymentRecord(
        enquiry: LegalEnquiry,
        amountInr: Long,
        description: String,
        actorRole: String,
        applyGst18: Boolean = false,
        milestoneId: String? = null,
        milestoneTitle: String? = null
    ): Result<String> {
        val paymentId = "pay_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "payments/$paymentId"
        return try {
            val uid = requireUserId()
            require(actorRole == "ADMIN" || uid == enquiry.advocateId) {
                "Only the assigned Advocate or Super Admin can issue an invoice."
            }
            require(enquiry.participantUids.contains(enquiry.clientId) && enquiry.participantUids.contains(enquiry.advocateId)) {
                "Matter participant records are incomplete."
            }
            if (EnquiryStatus.fromWire(enquiry.status).terminal() && actorRole != "ADMIN") {
                return Result.failure(IllegalStateException("Cannot issue a new invoice after work is completed or closed."))
            }
            require(amountInr in 1L..50000000L) { "Fee amount must be between ₹1 and ₹5,00,00,000." }
            require(description.trim().length >= 3) { "Invoice description is required." }
            val gst = SecurityEngine.computeGstBreakdown(amountInr, applyGst18)
            val invNum = "INV-${(100000..999999).random()}"
            val initialHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = paymentId,
                enquiryId = enquiry.id,
                milestoneId = milestoneId,
                totalAmountInr = gst.totalAmountInr,
                refundedAmountInr = 0L,
                status = PaymentStatus.PENDING.wireValue,
                actorUid = uid,
                previousHash = "GENESIS"
            )
            val payload = sanitizeMap(
                mapOf(
                    "enquiryId" to enquiry.id,
                    "clientId" to enquiry.clientId,
                    "clientName" to enquiry.clientName,
                    "advocateId" to enquiry.advocateId,
                    "advocateName" to enquiry.advocateName,
                    "invoiceNumber" to invNum,
                    "amountInr" to gst.totalAmountInr,
                    "baseAmountInr" to gst.baseAmountInr,
                    "gstRatePercent" to gst.gstRatePercent,
                    "gstAmountInr" to gst.gstAmountInr,
                    "totalAmountInr" to gst.totalAmountInr,
                    "refundedAmountInr" to 0L,
                    "direction" to "CLIENT_TO_ADVOCATE",
                    "milestoneId" to milestoneId?.takeIf { it.isNotBlank() },
                    "milestoneTitle" to milestoneTitle?.trim()?.takeIf { it.isNotBlank() }?.take(140),
                    "description" to description.trim().take(500),
                    "status" to PaymentStatus.PENDING.wireValue,
                    "sandboxMode" to true,
                    "ledgerHash" to initialHash,
                    "previousLedgerHash" to "GENESIS",
                    "lastActorUid" to uid,
                    "participantUids" to enquiry.participantUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("payments").document(paymentId).set(payload).await()
            recordAuditLog(
                actorRole = actorRole,
                action = "FEE_INVOICE_CREATED",
                category = "PAYMENT",
                targetId = paymentId,
                details = "Created $invNum (Base ₹${gst.baseAmountInr} + GST ₹${gst.gstAmountInr} = ₹${gst.totalAmountInr}, Sandbox). Hash ${SecurityEngine.shortHash(initialHash)}"
            )
            // Payment Demand Notification to Client (+ Agent if present) & Super Admin
            sendNotification(
                recipientId = enquiry.clientId,
                recipientRole = "CLIENT",
                category = NotificationCategory.PAYMENT,
                title = "Payment Requested: ₹${gst.totalAmountInr} ($invNum)",
                body = "${enquiry.advocateName} raised invoice $invNum for '${enquiry.subject}' — ${description.trim().take(120)} (Total ₹${gst.totalAmountInr}). Tap to fund Sandbox Escrow.",
                senderNameOverride = enquiry.advocateName,
                enquiryId = enquiry.id,
                paymentId = paymentId
            )
            enquiry.agentId?.takeIf { it.isNotBlank() && it != enquiry.clientId }?.let { agId ->
                sendNotification(
                    recipientId = agId,
                    recipientRole = "AGENT",
                    category = NotificationCategory.PAYMENT,
                    title = "Invoice Raised: ₹${gst.totalAmountInr} ($invNum)",
                    body = "${enquiry.advocateName} requested ₹${gst.totalAmountInr} for '${enquiry.subject}'.",
                    senderNameOverride = enquiry.advocateName,
                    enquiryId = enquiry.id,
                    paymentId = paymentId
                )
            }
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "New Invoice Created: $invNum (₹${gst.totalAmountInr})",
                body = "${enquiry.advocateName} billed ${enquiry.clientName} ₹${gst.totalAmountInr} for '${enquiry.subject}'.",
                senderNameOverride = enquiry.advocateName,
                enquiryId = enquiry.id,
                paymentId = paymentId
            )
            Result.success(paymentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clientFundEscrowForMilestone(
        enquiry: LegalEnquiry,
        milestone: EngagementMilestone,
        applyGst18: Boolean,
        paymentMethod: SandboxPaymentMethod,
        gatewayProviderWire: String = PaymentGatewayProvider.SANDBOX_SIMULATOR.wireValue,
        sandboxScenario: SandboxCheckoutScenario = SandboxCheckoutScenario.INSTANT_SUCCESS,
        payerHint: String = "",
        idempotencyKeyOverride: String? = null
    ): Result<String> {
        val paymentId = "pay_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "payments/$paymentId"
        return try {
            val uid = requireUserId()
            require(uid == enquiry.clientId) { "Only the client can fund escrow for this milestone." }
            require(MilestoneStatus.fromWire(milestone.status) == MilestoneStatus.PROPOSED) {
                "This milestone has already been funded or processed."
            }
            val gst = SecurityEngine.computeGstBreakdown(milestone.amountInr, applyGst18)
            val invNum = "ESC-${(100000..999999).random()}"
            val idemKey = idempotencyKeyOverride?.takeIf { it.isNotBlank() } ?: PaymentGatewayRegistry.newIdempotencyKey()
            val adapter = PaymentGatewayRegistry.resolve(PaymentEnvironment.SANDBOX_TESTING.wireValue, gatewayProviderWire)
            val order = adapter.createOrder(
                GatewayOrderRequest(
                    invoiceNumber = invNum,
                    enquiryId = enquiry.id,
                    milestoneId = milestone.id,
                    clientId = enquiry.clientId,
                    advocateId = enquiry.advocateId,
                    amountInr = gst.totalAmountInr,
                    paymentMethod = paymentMethod.wireValue,
                    idempotencyKey = idemKey
                )
            ).getOrThrow()

            val capture = adapter.authorizeAndCapture(
                GatewayCaptureRequest(
                    orderId = order.orderId,
                    amountInr = gst.totalAmountInr,
                    paymentMethod = paymentMethod.wireValue,
                    idempotencyKey = idemKey,
                    payerHint = payerHint,
                    sandboxScenario = sandboxScenario
                )
            )
            val captured = when (capture) {
                is GatewayCaptureResult.Captured -> capture
                is GatewayCaptureResult.Declined -> return Result.failure(IllegalStateException(capture.userMessage))
            }

            val hash = SecurityEngine.computePaymentLedgerHash(
                paymentId = paymentId,
                enquiryId = enquiry.id,
                milestoneId = milestone.id,
                totalAmountInr = gst.totalAmountInr,
                refundedAmountInr = 0L,
                status = PaymentStatus.ESCROW_FUNDED.wireValue,
                actorUid = uid,
                previousHash = "GENESIS"
            )
            val payload = sanitizeMap(
                mapOf(
                    "enquiryId" to enquiry.id,
                    "clientId" to enquiry.clientId,
                    "clientName" to enquiry.clientName,
                    "advocateId" to enquiry.advocateId,
                    "advocateName" to enquiry.advocateName,
                    "invoiceNumber" to invNum,
                    "amountInr" to gst.totalAmountInr,
                    "baseAmountInr" to gst.baseAmountInr,
                    "gstRatePercent" to gst.gstRatePercent,
                    "gstAmountInr" to gst.gstAmountInr,
                    "totalAmountInr" to gst.totalAmountInr,
                    "refundedAmountInr" to 0L,
                    "direction" to "CLIENT_TO_ADVOCATE",
                    "milestoneId" to milestone.id,
                    "milestoneTitle" to milestone.title.take(140),
                    "description" to "Escrow Vault: ${milestone.title} (${milestone.scopeDescription.take(180)})".take(500),
                    "status" to PaymentStatus.ESCROW_FUNDED.wireValue,
                    "paymentMethod" to paymentMethod.wireValue,
                    "paymentReference" to captured.paymentReference.take(120),
                    "gatewayProvider" to captured.provider.wireValue,
                    "gatewayOrderId" to captured.orderId.take(80),
                    "gatewayTransactionId" to captured.transactionId.take(80),
                    "gatewaySignature" to captured.signature.take(128),
                    "idempotencyKey" to captured.idempotencyKey.take(80),
                    "sandboxMode" to captured.sandboxMode,
                    "ledgerHash" to hash,
                    "previousLedgerHash" to "GENESIS",
                    "lastActorUid" to uid,
                    "escrowFundedAt" to FieldValue.serverTimestamp(),
                    "participantUids" to enquiry.participantUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("payments").document(paymentId).set(payload).await()
            db.collection("enquiries").document(enquiry.id)
                .collection("milestones").document(milestone.id)
                .update(
                    mapOf(
                        "status" to MilestoneStatus.ESCROW_FUNDED.wireValue,
                        "paymentId" to paymentId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            recordAuditLog(
                actorRole = "CLIENT",
                action = "ESCROW_FUNDED_SANDBOX",
                category = "PAYMENT",
                targetId = paymentId,
                details = "Client funded Sandbox Escrow $invNum (₹${gst.totalAmountInr}) via ${paymentMethod.label} [${captured.orderId}]. Seal ${SecurityEngine.shortHash(hash)}"
            )
            sendNotification(
                recipientId = enquiry.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.PAYMENT,
                title = "Escrow Funded: ₹${gst.totalAmountInr} Locked!",
                body = "${enquiry.clientName} funded Sandbox Escrow ($invNum) for Milestone '${milestone.title}' in '${enquiry.subject}'. You may now begin work.",
                senderNameOverride = enquiry.clientName,
                enquiryId = enquiry.id,
                paymentId = paymentId
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "Escrow Vault Funded: ₹${gst.totalAmountInr}",
                body = "${enquiry.clientName} locked ₹${gst.totalAmountInr} ($invNum) for ${enquiry.advocateName} ('${milestone.title}').",
                senderNameOverride = enquiry.clientName,
                enquiryId = enquiry.id,
                paymentId = paymentId
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_FUNDED,
                recipientUid = enquiry.clientId,
                recipientName = enquiry.clientName,
                recipientRole = "CLIENT",
                headline = "Escrow Funded Receipt: Rs. ${gst.totalAmountInr} ($invNum)",
                introLine = "Your milestone escrow deposit has been secured in the Hire Advocate Escrow Vault for '${enquiry.subject}'.",
                details = listOf(
                    "Invoice Number" to invNum,
                    "Milestone" to milestone.title,
                    "Total Secured" to "Rs. ${gst.totalAmountInr} (Base Rs. ${gst.baseAmountInr} + GST Rs. ${gst.gstAmountInr})",
                    "Payment Mode" to paymentMethod.label,
                    "Order Reference" to captured.orderId,
                    "Ledger Seal" to SecurityEngine.shortHash(hash)
                ),
                referenceId = paymentId
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_FUNDED,
                recipientUid = enquiry.advocateId,
                recipientName = enquiry.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Client Funded Escrow: Rs. ${gst.totalAmountInr} ($invNum)",
                introLine = "${enquiry.clientName} has secured escrow funds for Milestone '${milestone.title}'. You may now commence work.",
                details = listOf(
                    "Invoice Number" to invNum,
                    "Matter" to enquiry.subject,
                    "Milestone" to milestone.title,
                    "Escrow Amount" to "Rs. ${gst.totalAmountInr}",
                    "Platform Fee" to "Rs. 0 (BCI Rule 36 Compliant)"
                ),
                referenceId = paymentId
            )
            Result.success(paymentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clientFundPendingInvoiceEscrow(
        payment: PaymentRecord,
        paymentMethod: SandboxPaymentMethod,
        gatewayProviderWire: String = PaymentGatewayProvider.SANDBOX_SIMULATOR.wireValue,
        sandboxScenario: SandboxCheckoutScenario = SandboxCheckoutScenario.INSTANT_SUCCESS,
        payerHint: String = "",
        idempotencyKeyOverride: String? = null
    ): Result<PaymentRecord> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(uid == payment.clientId) { "Only the billed client can fund this invoice." }
            require(PaymentStatus.fromWire(payment.status) == PaymentStatus.PENDING) {
                "Invoice ${payment.invoiceNumber} is already funded or settled."
            }
            val idemKey = idempotencyKeyOverride?.takeIf { it.isNotBlank() } ?: PaymentGatewayRegistry.newIdempotencyKey()
            val adapter = PaymentGatewayRegistry.resolve(PaymentEnvironment.SANDBOX_TESTING.wireValue, gatewayProviderWire)
            val order = adapter.createOrder(
                GatewayOrderRequest(
                    invoiceNumber = payment.invoiceNumber,
                    enquiryId = payment.enquiryId,
                    milestoneId = payment.milestoneId,
                    clientId = payment.clientId,
                    advocateId = payment.advocateId,
                    amountInr = payment.effectiveTotalInr,
                    paymentMethod = paymentMethod.wireValue,
                    idempotencyKey = idemKey
                )
            ).getOrThrow()

            val capture = adapter.authorizeAndCapture(
                GatewayCaptureRequest(
                    orderId = order.orderId,
                    amountInr = payment.effectiveTotalInr,
                    paymentMethod = paymentMethod.wireValue,
                    idempotencyKey = idemKey,
                    payerHint = payerHint,
                    sandboxScenario = sandboxScenario
                )
            )
            val captured = when (capture) {
                is GatewayCaptureResult.Captured -> capture
                is GatewayCaptureResult.Declined -> return Result.failure(IllegalStateException(capture.userMessage))
            }

            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = payment.effectiveTotalInr,
                refundedAmountInr = payment.effectiveRefundedInr,
                status = PaymentStatus.ESCROW_FUNDED.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            db.collection("payments").document(payment.id).update(
                mapOf(
                    "status" to PaymentStatus.ESCROW_FUNDED.wireValue,
                    "paymentMethod" to paymentMethod.wireValue,
                    "paymentReference" to captured.paymentReference.take(120),
                    "gatewayProvider" to captured.provider.wireValue,
                    "gatewayOrderId" to captured.orderId.take(80),
                    "gatewayTransactionId" to captured.transactionId.take(80),
                    "gatewaySignature" to captured.signature.take(128),
                    "idempotencyKey" to captured.idempotencyKey.take(80),
                    "sandboxMode" to captured.sandboxMode,
                    "escrowFundedAt" to FieldValue.serverTimestamp(),
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "lastActorUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            payment.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                runCatching {
                    db.collection("enquiries").document(payment.enquiryId)
                        .collection("milestones").document(msId)
                        .update(
                            mapOf(
                                "status" to MilestoneStatus.ESCROW_FUNDED.wireValue,
                                "paymentId" to payment.id,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            recordAuditLog(
                actorRole = "CLIENT",
                action = "PAYMENT_ESCROW_FUNDED",
                category = "PAYMENT",
                targetId = payment.id,
                details = "Client locked ₹${payment.effectiveTotalInr} in Sandbox Escrow via ${paymentMethod.label} [${captured.orderId} / ${captured.transactionId}]. Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            sendNotification(
                recipientId = payment.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.PAYMENT,
                title = "Invoice Funded in Escrow: ₹${payment.effectiveTotalInr}",
                body = "${payment.clientName} funded ${payment.invoiceNumber} (₹${payment.effectiveTotalInr}) into Sandbox Escrow Vault via ${paymentMethod.label}.",
                senderNameOverride = payment.clientName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "Invoice Escrow Funded: ${payment.invoiceNumber}",
                body = "${payment.clientName} locked ₹${payment.effectiveTotalInr} for ${payment.advocateName}.",
                senderNameOverride = payment.clientName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            val updatedPayment = payment.copy(
                status = PaymentStatus.ESCROW_FUNDED.wireValue,
                paymentMethod = paymentMethod.wireValue,
                paymentReference = captured.paymentReference,
                gatewayProvider = captured.provider.wireValue,
                gatewayOrderId = captured.orderId,
                gatewayTransactionId = captured.transactionId,
                gatewaySignature = captured.signature,
                idempotencyKey = captured.idempotencyKey,
                sandboxMode = captured.sandboxMode,
                previousLedgerHash = prevHash,
                ledgerHash = nextHash,
                lastActorUid = uid,
                escrowFundedAt = Timestamp.now()
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_FUNDED,
                recipientUid = payment.clientId,
                recipientName = payment.clientName,
                recipientRole = "CLIENT",
                headline = "Invoice Escrow Receipt: Rs. ${payment.effectiveTotalInr} (${payment.invoiceNumber})",
                introLine = "Your payment for invoice ${payment.invoiceNumber} is locked safely in Escrow Vault pending deliverable sign-off.",
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Advocate" to payment.advocateName,
                    "Amount Locked" to "Rs. ${payment.effectiveTotalInr}",
                    "Payment Method" to paymentMethod.label,
                    "Gateway Ref" to captured.transactionId
                ),
                referenceId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_FUNDED,
                recipientUid = payment.advocateId,
                recipientName = payment.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Payment Received in Escrow: Rs. ${payment.effectiveTotalInr}",
                introLine = "${payment.clientName} has funded invoice ${payment.invoiceNumber} in Escrow Vault.",
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Client" to payment.clientName,
                    "Amount Locked" to "Rs. ${payment.effectiveTotalInr}",
                    "Platform Fee" to "Rs. 0"
                ),
                referenceId = payment.id
            )
            Result.success(updatedPayment)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Records an invoice escrow funding event ONLY AFTER the Cloudflare Worker backend
     * has verified the Razorpay HMAC-SHA256 signature and cross-checked the payment
     * status and amount directly with Razorpay's API.
     */
    suspend fun clientRecordVerifiedRazorpayFunding(
        payment: PaymentRecord,
        verification: RazorpayVerificationResponse,
        idempotencyKey: String,
        expectedOrderId: String? = null
    ): Result<PaymentRecord> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(uid == payment.clientId) { "Only the billed client can fund this invoice." }
            require(verification.verified) { "Razorpay payment was not verified by server." }
            require(PaymentStatus.fromWire(payment.status) == PaymentStatus.PENDING) {
                "Invoice ${payment.invoiceNumber} is already funded or settled."
            }
            require(verification.amountInr == payment.effectiveTotalInr) {
                "Verified payment amount (₹${verification.amountInr}) does not match invoice total (₹${payment.effectiveTotalInr})."
            }
            require(expectedOrderId.isNullOrBlank() || verification.orderId == expectedOrderId) {
                "Verified Razorpay order ID does not match the active checkout session."
            }
            require(verification.paymentDocId.isBlank() || verification.paymentDocId == payment.id) {
                "Verified payment belongs to a different invoice."
            }
            require(verification.enquiryId.isBlank() || verification.enquiryId == payment.enquiryId) {
                "Verified payment belongs to a different matter."
            }
            require(
                Regex("^order_[A-Za-z0-9]+$").matches(verification.orderId) &&
                    Regex("^pay_[A-Za-z0-9]+$").matches(verification.paymentId) &&
                    Regex("^[a-fA-F0-9]{64}$").matches(verification.signature)
            ) {
                "Razorpay confirmation payload format is invalid."
            }
            val methodWire = when (verification.method.lowercase()) {
                "upi" -> SandboxPaymentMethod.SANDBOX_UPI.wireValue
                "card" -> SandboxPaymentMethod.SANDBOX_CARD.wireValue
                "netbanking" -> SandboxPaymentMethod.SANDBOX_NETBANKING.wireValue
                else -> SandboxPaymentMethod.SANDBOX_UPI.wireValue
            }
            val isTestMode = verification.mode != "live"
            val modeTag = if (isTestMode) "RZP-TEST" else "RZP-LIVE"
            val refText = "$modeTag-${verification.paymentId} [${verification.method.uppercase()}]".take(120)
            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = payment.effectiveTotalInr,
                refundedAmountInr = payment.effectiveRefundedInr,
                status = PaymentStatus.ESCROW_FUNDED.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            db.collection("payments").document(payment.id).update(
                mapOf(
                    "status" to PaymentStatus.ESCROW_FUNDED.wireValue,
                    "paymentMethod" to methodWire,
                    "paymentReference" to refText,
                    "gatewayProvider" to PaymentGatewayProvider.RAZORPAY.wireValue,
                    "gatewayOrderId" to verification.orderId.take(80),
                    "gatewayTransactionId" to verification.paymentId.take(80),
                    "gatewaySignature" to verification.signature.take(128),
                    "idempotencyKey" to idempotencyKey.take(80),
                    "sandboxMode" to isTestMode,
                    "escrowFundedAt" to FieldValue.serverTimestamp(),
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "lastActorUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            payment.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                runCatching {
                    db.collection("enquiries").document(payment.enquiryId)
                        .collection("milestones").document(msId)
                        .update(
                            mapOf(
                                "status" to MilestoneStatus.ESCROW_FUNDED.wireValue,
                                "paymentId" to payment.id,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            recordAuditLog(
                actorRole = "CLIENT",
                action = "PAYMENT_ESCROW_FUNDED",
                category = "PAYMENT",
                targetId = payment.id,
                details = "Razorpay ${verification.mode.uppercase()} verified ₹${payment.effectiveTotalInr} [${verification.orderId} / ${verification.paymentId}]. Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            sendNotification(
                recipientId = payment.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.PAYMENT,
                title = "Invoice Funded via Razorpay: ₹${payment.effectiveTotalInr}",
                body = "${payment.clientName} funded ${payment.invoiceNumber} (${verification.mode.uppercase()} mode, ref ${verification.paymentId}).",
                senderNameOverride = payment.clientName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "Razorpay Escrow Funded: ${payment.invoiceNumber}",
                body = "${payment.clientName} paid ₹${payment.effectiveTotalInr} (${verification.mode.uppercase()}) for ${payment.advocateName}.",
                senderNameOverride = payment.clientName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_FUNDED,
                recipientUid = payment.clientId,
                recipientName = payment.clientName,
                recipientRole = "CLIENT",
                headline = "Razorpay Escrow Receipt: Rs. ${payment.effectiveTotalInr} (${payment.invoiceNumber})",
                introLine = "Your ${verification.mode.uppercase()} payment has been verified with Razorpay and locked safely in Escrow Vault.",
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Advocate" to payment.advocateName,
                    "Amount Verified" to "Rs. ${payment.effectiveTotalInr}",
                    "Razorpay Order" to verification.orderId,
                    "Razorpay Payment" to verification.paymentId,
                    "Ledger Seal" to SecurityEngine.shortHash(nextHash)
                ),
                referenceId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_FUNDED,
                recipientUid = payment.advocateId,
                recipientName = payment.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Payment Verified in Escrow: Rs. ${payment.effectiveTotalInr}",
                introLine = "${payment.clientName} funded invoice ${payment.invoiceNumber} via Razorpay (${verification.mode.uppercase()} mode).",
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Client" to payment.clientName,
                    "Amount Verified" to "Rs. ${payment.effectiveTotalInr}",
                    "Razorpay Ref" to verification.paymentId,
                    "Platform Fee" to "Rs. 0"
                ),
                referenceId = payment.id
            )
            Result.success(
                payment.copy(
                    status = PaymentStatus.ESCROW_FUNDED.wireValue,
                    paymentMethod = methodWire,
                    paymentReference = refText,
                    gatewayProvider = PaymentGatewayProvider.RAZORPAY.wireValue,
                    gatewayOrderId = verification.orderId,
                    gatewayTransactionId = verification.paymentId,
                    gatewaySignature = verification.signature,
                    idempotencyKey = idempotencyKey,
                    sandboxMode = isTestMode,
                    previousLedgerHash = prevHash,
                    ledgerHash = nextHash,
                    lastActorUid = uid,
                    escrowFundedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clientReleaseEscrow(payment: PaymentRecord): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(uid == payment.clientId) { "Only the client can release escrow funds." }
            require(PaymentStatus.fromWire(payment.status) == PaymentStatus.ESCROW_FUNDED) {
                "Only funded escrow invoices can be released."
            }
            require(payment.effectiveRefundedInr == 0L) {
                "Cannot release escrow after a refund has already been issued."
            }
            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = payment.effectiveTotalInr,
                refundedAmountInr = payment.effectiveRefundedInr,
                status = PaymentStatus.RELEASED.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            db.collection("payments").document(payment.id).update(
                mapOf(
                    "status" to PaymentStatus.RELEASED.wireValue,
                    "releasedAt" to FieldValue.serverTimestamp(),
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "lastActorUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            payment.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                runCatching {
                    db.collection("enquiries").document(payment.enquiryId)
                        .collection("milestones").document(msId)
                        .update(
                            mapOf(
                                "status" to MilestoneStatus.APPROVED.wireValue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                }
            }
            recordAuditLog(
                actorRole = "CLIENT",
                action = "ESCROW_RELEASED_TO_ADVOCATE",
                category = "PAYMENT",
                targetId = payment.id,
                details = "Client released ₹${payment.effectiveTotalInr} from Escrow Vault to ${payment.advocateName}. Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            sendNotification(
                recipientId = payment.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.PAYMENT,
                title = "Escrow Released: ₹${payment.effectiveTotalInr} Credited!",
                body = "${payment.clientName} approved the work and released ₹${payment.effectiveTotalInr} for ${payment.invoiceNumber}.",
                senderNameOverride = payment.clientName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "Escrow Released: ${payment.invoiceNumber} (₹${payment.effectiveTotalInr})",
                body = "${payment.clientName} released ₹${payment.effectiveTotalInr} to ${payment.advocateName}.",
                senderNameOverride = payment.clientName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_RELEASED,
                recipientUid = payment.advocateId,
                recipientName = payment.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Payment Received: Rs. ${payment.effectiveTotalInr} Released (${payment.invoiceNumber})",
                introLine = "${payment.clientName} approved deliverables and released escrow funds to your Advocate Wallet (Rs. 0 platform commission).",
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Client" to payment.clientName,
                    "Amount Credited" to "Rs. ${payment.effectiveTotalInr}",
                    "Clearing Window" to "3-day (72-hour) anti-fraud clearing window before Bank/UPI payout",
                    "Ledger Seal" to SecurityEngine.shortHash(nextHash)
                ),
                referenceId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_RELEASED,
                recipientUid = payment.clientId,
                recipientName = payment.clientName,
                recipientRole = "CLIENT",
                headline = "Escrow Release Confirmation: Rs. ${payment.effectiveTotalInr}",
                introLine = "You have authorized release of escrow payment ${payment.invoiceNumber} to ${payment.advocateName}.",
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Advocate" to payment.advocateName,
                    "Amount Released" to "Rs. ${payment.effectiveTotalInr}",
                    "Ledger Seal" to SecurityEngine.shortHash(nextHash)
                ),
                referenceId = payment.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun advocateIssueRefundToClient(
        payment: PaymentRecord,
        refundAmountInr: Long,
        refundReason: String
    ): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(uid == payment.advocateId) { "Only the assigned Advocate can issue a credit-note refund." }
            val currentStatus = PaymentStatus.fromWire(payment.status)
            require(currentStatus !in listOf(PaymentStatus.PENDING, PaymentStatus.REFUNDED, PaymentStatus.RESOLVED)) {
                "This invoice cannot be refunded in its current status (${currentStatus.label})."
            }
            val total = payment.effectiveTotalInr
            require(refundAmountInr in 1L..total) { "Refund amount must be between ₹1 and ₹$total." }
            require(refundAmountInr > payment.effectiveRefundedInr) {
                "Cumulative refund must be greater than the already refunded amount (₹${payment.effectiveRefundedInr})."
            }
            require(refundReason.trim().length >= 5) { "Please state a clear refund reason (min 5 chars)." }
            val nextStatus = if (refundAmountInr >= total) PaymentStatus.REFUNDED else PaymentStatus.PARTIALLY_REFUNDED
            val creditNote = "CN-${(100000..999999).random()}"
            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = total,
                refundedAmountInr = refundAmountInr,
                status = nextStatus.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            db.collection("payments").document(payment.id).update(
                mapOf(
                    "status" to nextStatus.wireValue,
                    "direction" to if (nextStatus == PaymentStatus.PARTIALLY_REFUNDED) "SPLIT_SETTLEMENT" else "ADVOCATE_TO_CLIENT",
                    "refundedAmountInr" to refundAmountInr,
                    "refundReason" to refundReason.trim().take(600),
                    "creditNoteNumber" to creditNote,
                    "paymentMethod" to SandboxPaymentMethod.SANDBOX_ESCROW_REFUND.wireValue,
                    "refundedAt" to FieldValue.serverTimestamp(),
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "lastActorUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (nextStatus == PaymentStatus.REFUNDED) {
                payment.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                    runCatching {
                        db.collection("enquiries").document(payment.enquiryId)
                            .collection("milestones").document(msId)
                            .update(
                                mapOf(
                                    "status" to MilestoneStatus.REFUNDED.wireValue,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                }
            }
            recordAuditLog(
                actorRole = "ADVOCATE",
                action = "ADVOCATE_REFUND_${nextStatus.wireValue}",
                category = "PAYMENT",
                severity = "WARNING",
                targetId = payment.id,
                details = "Advocate issued $creditNote refund of ₹$refundAmountInr to ${payment.clientName}: ${refundReason.take(120)}. Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            sendNotification(
                recipientId = payment.clientId,
                recipientRole = "CLIENT",
                category = NotificationCategory.PAYMENT,
                title = "Refund Issued: ₹$refundAmountInr ($creditNote)",
                body = "${payment.advocateName} issued a ${nextStatus.label.lowercase()} of ₹$refundAmountInr for ${payment.invoiceNumber}. Reason: ${refundReason.trim().take(120)}",
                senderNameOverride = payment.advocateName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "Advocate Refund Issued: $creditNote (₹$refundAmountInr)",
                body = "${payment.advocateName} refunded ₹$refundAmountInr to ${payment.clientName} on ${payment.invoiceNumber}.",
                senderNameOverride = payment.advocateName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_REFUNDED,
                recipientUid = payment.clientId,
                recipientName = payment.clientName,
                recipientRole = "CLIENT",
                headline = "Refund & Credit Note Issued: Rs. $refundAmountInr ($creditNote)",
                introLine = "${payment.advocateName} issued a ${nextStatus.label.lowercase()} for invoice ${payment.invoiceNumber}.",
                details = listOf(
                    "Credit Note" to creditNote,
                    "Original Invoice" to payment.invoiceNumber,
                    "Refund Amount" to "Rs. $refundAmountInr",
                    "Reason" to refundReason.trim().take(200)
                ),
                referenceId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_REFUNDED,
                recipientUid = payment.advocateId,
                recipientName = payment.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Credit Note Confirmation: Rs. $refundAmountInr ($creditNote)",
                introLine = "Your refund of Rs. $refundAmountInr to ${payment.clientName} has been logged with GST Credit Note $creditNote.",
                details = listOf(
                    "Credit Note" to creditNote,
                    "Original Invoice" to payment.invoiceNumber,
                    "Refund Amount" to "Rs. $refundAmountInr"
                ),
                referenceId = payment.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clientUpdatePayment(
        payment: PaymentRecord,
        newStatus: PaymentStatus,
        paymentReference: String? = null,
        issueNote: String? = null,
        sendDisputeEmail: Boolean = true
    ): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(uid == payment.clientId) { "Only the billed client can update this payment." }
            require(!PaymentStatus.fromWire(payment.status).isTerminal()) {
                "Closed or fully refunded invoices cannot be modified."
            }
            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = payment.effectiveTotalInr,
                refundedAmountInr = payment.effectiveRefundedInr,
                status = newStatus.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = newStatus.wireValue
            updates["previousLedgerHash"] = prevHash
            updates["ledgerHash"] = nextHash
            updates["lastActorUid"] = uid
            if (newStatus == PaymentStatus.PAID || newStatus == PaymentStatus.ESCROW_FUNDED) {
                paymentReference?.trim()?.takeIf { it.isNotBlank() }?.let { updates["paymentReference"] = it.take(120) }
                updates["paymentMethod"] = SandboxPaymentMethod.MANUAL_REFERENCE.wireValue
                updates["sandboxMode"] = true
                updates["escrowFundedAt"] = FieldValue.serverTimestamp()
            } else {
                issueNote?.trim()?.takeIf { it.isNotBlank() }?.let {
                    updates["issueNote"] = it.take(600)
                    updates["refundReason"] = it.take(600)
                }
            }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("payments").document(payment.id).update(updates).await()
            if (newStatus == PaymentStatus.DISPUTED || newStatus == PaymentStatus.REFUND_REQUESTED) {
                payment.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                    runCatching {
                        db.collection("enquiries").document(payment.enquiryId)
                            .collection("milestones").document(msId)
                            .update(
                                mapOf(
                                    "status" to MilestoneStatus.DISPUTED.wireValue,
                                    "revisionFeedback" to (issueNote?.trim()?.take(1000) ?: "Escrow dispute opened by client"),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                }
            }
            val sev = if (newStatus == PaymentStatus.DISPUTED || newStatus == PaymentStatus.REFUND_REQUESTED) "WARNING" else "INFO"
            recordAuditLog(
                actorRole = "CLIENT",
                action = "PAYMENT_${newStatus.wireValue}",
                category = "PAYMENT",
                severity = sev,
                targetId = payment.id,
                details = "${issueNote?.take(160) ?: "Client updated payment status to ${newStatus.label}"}. Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            sendNotification(
                recipientId = payment.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.PAYMENT,
                title = "Payment ${newStatus.label}: ${payment.invoiceNumber}",
                body = "${payment.clientName} marked ${payment.invoiceNumber} (₹${payment.effectiveTotalInr}) as ${newStatus.label}.${issueNote?.trim()?.takeIf { it.isNotBlank() }?.let { " Note: ${it.take(120)}" } ?: ""}",
                senderNameOverride = payment.clientName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            if (newStatus == PaymentStatus.DISPUTED || newStatus == PaymentStatus.REFUND_REQUESTED) {
                sendNotification(
                    recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                    recipientRole = "ADMIN",
                    category = NotificationCategory.PAYMENT,
                    title = "Escrow Dispute / Refund Requested: ${payment.invoiceNumber}",
                    body = "${payment.clientName} flagged ${payment.invoiceNumber} (₹${payment.effectiveTotalInr}) as ${newStatus.label} for arbitration.",
                    senderNameOverride = payment.clientName,
                    enquiryId = payment.enquiryId,
                    paymentId = payment.id
                )
                if (sendDisputeEmail) {
                    queueTransactionalEmail(
                        eventType = EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
                        recipientUid = payment.advocateId,
                        recipientName = payment.advocateName,
                        recipientRole = "ADVOCATE",
                        headline = "Escrow Flagged (${newStatus.label}): ${payment.invoiceNumber}",
                        introLine = "${payment.clientName} flagged payment ${payment.invoiceNumber} (Rs. ${payment.effectiveTotalInr}) as ${newStatus.label}.",
                        details = listOf(
                            "Invoice Number" to payment.invoiceNumber,
                            "Disputed Amount" to "Rs. ${payment.effectiveTotalInr}",
                            "Reason" to (issueNote?.trim()?.take(200)?.ifBlank { "Pending client clarification" } ?: "Pending client clarification")
                        ),
                        referenceId = payment.id
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun advocateAcknowledgePayment(
        payment: PaymentRecord,
        paymentReference: String? = null
    ): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(uid == payment.advocateId) { "Only the assigned Advocate can acknowledge receipt." }
            require(PaymentStatus.fromWire(payment.status) == PaymentStatus.PENDING) {
                "Only pending invoices can be marked as directly received."
            }
            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = payment.effectiveTotalInr,
                refundedAmountInr = payment.effectiveRefundedInr,
                status = PaymentStatus.PAID.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = PaymentStatus.PAID.wireValue
            paymentReference?.trim()?.takeIf { it.isNotBlank() }?.let { updates["paymentReference"] = it.take(120) }
            updates["previousLedgerHash"] = prevHash
            updates["ledgerHash"] = nextHash
            updates["lastActorUid"] = uid
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("payments").document(payment.id).update(updates).await()
            recordAuditLog(
                actorRole = "ADVOCATE",
                action = "PAYMENT_ACKNOWLEDGED_PAID",
                category = "PAYMENT",
                severity = "INFO",
                targetId = payment.id,
                details = "Advocate acknowledged payment receipt (${paymentReference ?: "Direct receipt"}). Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            sendNotification(
                recipientId = payment.clientId,
                recipientRole = "CLIENT",
                category = NotificationCategory.PAYMENT,
                title = "Payment Acknowledged: ${payment.invoiceNumber}",
                body = "${payment.advocateName} confirmed receipt of ₹${payment.effectiveTotalInr} for ${payment.invoiceNumber}.",
                senderNameOverride = payment.advocateName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.PAYMENT_RELEASED,
                recipientUid = payment.clientId,
                recipientName = payment.clientName,
                recipientRole = "CLIENT",
                headline = "Direct Chamber Payment Receipt: Rs. ${payment.effectiveTotalInr} (${payment.invoiceNumber})",
                introLine = "${payment.advocateName} acknowledged receipt of your direct chamber fee payment for ${payment.invoiceNumber}.",
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Advocate" to payment.advocateName,
                    "Amount Paid" to "Rs. ${payment.effectiveTotalInr}",
                    "Reference" to (paymentReference?.trim()?.take(80) ?: "Direct Chamber Receipt"),
                    "Ledger Seal" to SecurityEngine.shortHash(nextHash)
                ),
                referenceId = payment.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== COMPLAINTS & REPORTS ====================

    fun observeMyComplaints(userId: String): Flow<List<ComplaintRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user complaints stream." }
        val path = "complaints"
        emitAll(
            db.collection("complaints")
                .whereEqualTo("reporterId", userId)
                .limit(StorageScaleHelper.COMPLAINTS_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ComplaintRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun fileComplaint(
        reporterName: String,
        reporterRole: String,
        targetUserId: String,
        targetName: String,
        category: String,
        description: String,
        grievanceTrack: GrievanceTrack? = null
    ): Result<String> {
        val complaintId = "GRV_${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
        val path = "complaints/$complaintId"
        return try {
            val uid = requireUserId()
            require(description.trim().length >= 5) { "Please provide details of the grievance (min 5 chars)." }
            val resolvedTrack = grievanceTrack ?: when {
                category == "DATA_PRIVACY_SECURITY" -> GrievanceTrack.DATA_PRIVACY_SECURITY
                reporterRole == "ADVOCATE" -> GrievanceTrack.ADVOCATE_COMPLAINT
                else -> GrievanceTrack.CLIENT_COMPLAINT
            }
            val payload = sanitizeMap(
                mapOf(
                    "reporterId" to uid,
                    "reporterName" to reporterName.trim().ifBlank { "User" }.take(120),
                    "targetUserId" to targetUserId.trim().ifBlank { "platform" }.take(128),
                    "targetName" to targetName.trim().ifBlank { "Platform / Grievance Desk" }.take(120),
                    "grievanceTrack" to resolvedTrack.wireValue,
                    "category" to category,
                    "description" to description.trim().take(2000),
                    "status" to "OPEN",
                    "assignedOfficer" to GRIEVANCE_OFFICER_NAME.take(120),
                    "slaAcknowledgementTarget" to resolvedTrack.ackSla.take(80),
                    "slaResolutionTarget" to resolvedTrack.resolutionSla.take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("complaints").document(complaintId).set(payload).await()
            recordAuditLog(
                actorRole = reporterRole,
                action = "GRIEVANCE_FILED_${resolvedTrack.wireValue}",
                category = "COMPLAINT",
                severity = if (category in listOf("FRAUD_SUSPICIOUS", "SOLICITATION_BCI", "DATA_PRIVACY_SECURITY")) "HIGH" else "WARNING",
                targetId = complaintId,
                details = "Ticket $complaintId (${resolvedTrack.label} / $category) filed regarding $targetName"
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.GRIEVANCE,
                title = "New Statutory Grievance: #$complaintId",
                body = "$reporterName ($reporterRole) filed ${resolvedTrack.label} ($category) regarding $targetName. SLA Ack: ${resolvedTrack.ackSla}.",
                senderNameOverride = reporterName,
                complaintId = complaintId
            )
            Result.success(complaintId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ==================== PLATFORM COMPLIANCE CONFIG ====================

    fun observeComplianceConfig(): Flow<PlatformComplianceConfig> = flow {
        val uid = requireUserId()
        val path = "platform_config/compliance"
        emitAll(
            db.collection("platform_config").document("compliance")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PlatformComplianceConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformComplianceConfig()
                    } else {
                        PlatformComplianceConfig()
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    // ==================== SUPER ADMIN OPERATIONS ====================

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users")
        )
    }

    fun observeAllAdvocatesForAdmin(): Flow<List<AdvocateProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("advocates")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdvocateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "advocates")
        )
    }

    fun observeAllEnquiriesForAdmin(): Flow<List<LegalEnquiry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("enquiries")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LegalEnquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "enquiries")
        )
    }

    fun observeAllPaymentsForAdmin(): Flow<List<PaymentRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("payments")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "payments")
        )
    }

    fun observeAllComplaintsForAdmin(): Flow<List<ComplaintRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("complaints")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ComplaintRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "complaints")
        )
    }

    fun observeAuditLogsForAdmin(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("audit_logs")
                .limit(StorageScaleHelper.ADMIN_AUDIT_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "audit_logs")
        )
    }

    suspend fun adminUpdateUserStatus(targetUserId: String, newStatus: String, userName: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "accountStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_USER_${newStatus}",
                category = "USER",
                severity = if (newStatus == "SUSPENDED") "WARNING" else "INFO",
                targetId = targetUserId,
                details = "Super Admin set account status of $userName to $newStatus"
            )
            sendNotification(
                recipientId = targetUserId,
                recipientRole = "CLIENT",
                category = NotificationCategory.ACCOUNT,
                title = "Account Status Updated: $newStatus",
                body = if (newStatus == "SUSPENDED") {
                    "Your Hire Advocate account has been temporarily suspended by Platform Administration. Contact the Grievance Officer for review."
                } else {
                    "Your Hire Advocate account is now ACTIVE and restored."
                },
                senderNameOverride = "Hire Advocate Admin"
            )
            queueTransactionalEmail(
                eventType = EmailEventType.SECURITY_ALERT,
                recipientUid = targetUserId,
                recipientName = userName,
                recipientRole = "CLIENT",
                headline = "Account Status Updated: $newStatus",
                introLine = if (newStatus == "SUSPENDED") {
                    "Your Hire Advocate account has been temporarily suspended by Platform Administration. Please contact the Grievance Officer if you believe this is in error."
                } else {
                    "Your Hire Advocate account has been restored to ACTIVE status."
                },
                details = listOf(
                    "Account Holder" to userName,
                    "New Status" to newStatus
                ),
                referenceId = targetUserId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminVerifyAdvocate(
        advocateId: String,
        advocateName: String,
        newStatus: VerificationStatus,
        note: String,
        listedPublicly: Boolean? = null
    ): Result<Unit> {
        val path = "advocates/$advocateId"
        return try {
            requireUserId()
            require(advocateId.isNotBlank()) { "Advocate ID is missing." }
            val cleanNote = note.trim().take(400)
            val resolvedListed = if (newStatus == VerificationStatus.REJECTED) {
                false
            } else {
                listedPublicly ?: true
            }
            val updates = LinkedHashMap<String, Any>()
            updates["verificationStatus"] = newStatus.wireValue
            updates["verificationNote"] = cleanNote.ifBlank { FieldValue.delete() }
            updates["listedPublicly"] = resolvedListed
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("advocates").document(advocateId).update(updates).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADVOCATE_${newStatus.wireValue}",
                category = "VERIFICATION",
                severity = if (newStatus == VerificationStatus.REJECTED) "WARNING" else "INFO",
                targetId = advocateId,
                details = "Super Admin marked $advocateName as ${newStatus.label} (listed=$resolvedListed): ${cleanNote.take(180)}"
            )
            if (!advocateId.startsWith("adv_")) {
                sendNotification(
                    recipientId = advocateId,
                    recipientRole = "ADVOCATE",
                    category = NotificationCategory.VERIFICATION,
                    title = "Bar Council Verification: ${newStatus.label}",
                    body = "Your Advocate credentials status is now ${newStatus.label}.${cleanNote.takeIf { it.isNotBlank() }?.let { " Note: ${it.take(160)}" } ?: ""}",
                    senderNameOverride = "Hire Advocate Verification Desk"
                )
                queueTransactionalEmail(
                    eventType = EmailEventType.ADVOCATE_VERIFICATION,
                    recipientUid = advocateId,
                    recipientName = advocateName,
                    recipientRole = "ADVOCATE",
                    headline = "Bar Council Verification: ${newStatus.label}",
                    introLine = "The Hire Advocate Verification Desk has updated your Bar Council enrollment verification status.",
                    details = listOf(
                        "Advocate" to advocateName,
                        "Verification Decision" to newStatus.label,
                        "Directory Visibility" to if (resolvedListed) "Publicly Listed" else "Hidden from Directory",
                        "Reviewer Note" to cleanNote.ifBlank { "No additional remarks." }
                    ),
                    referenceId = advocateId
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetAdvocateListing(
        advocateId: String,
        advocateName: String,
        listedPublicly: Boolean
    ): Result<Unit> {
        val path = "advocates/$advocateId"
        return try {
            requireUserId()
            require(advocateId.isNotBlank()) { "Advocate ID is missing." }
            db.collection("advocates").document(advocateId).update(
                mapOf(
                    "listedPublicly" to listedPublicly,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = if (listedPublicly) "ADVOCATE_LISTED_PUBLIC" else "ADVOCATE_UNLISTED",
                category = "VERIFICATION",
                severity = if (listedPublicly) "INFO" else "WARNING",
                targetId = advocateId,
                details = "Super Admin set public directory visibility for $advocateName to ${if (listedPublicly) "PUBLIC" else "HIDDEN"}."
            )
            if (!advocateId.startsWith("adv_")) {
                sendNotification(
                    recipientId = advocateId,
                    recipientRole = "ADVOCATE",
                    category = NotificationCategory.VERIFICATION,
                    title = if (listedPublicly) "Directory Listing Restored" else "Directory Listing Paused",
                    body = if (listedPublicly) {
                        "Your advocate chamber profile is now visible in public client discovery."
                    } else {
                        "Platform Administration temporarily hid your chamber profile from public discovery."
                    },
                    senderNameOverride = "Hire Advocate Verification Desk"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReviewVerificationDoc(
        advocateId: String,
        advocateName: String,
        docId: String,
        documentTitle: String,
        reviewStatus: String,
        reviewerNote: String?,
        revisionReasons: List<String> = emptyList()
    ): Result<Unit> {
        val path = "advocates/$advocateId/verification_docs/$docId"
        return try {
            requireUserId()
            require(advocateId.isNotBlank() && docId.isNotBlank()) { "Advocate and document IDs are required." }
            val normalizedStatus = reviewStatus.trim().uppercase()
            require(normalizedStatus in setOf("SUBMITTED", "REVISION_REQUESTED", "APPROVED", "REJECTED")) {
                "Unsupported document review status: $reviewStatus"
            }
            val cleanReasons = revisionReasons.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(8)
            val cleanNote = reviewerNote?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val updates = LinkedHashMap<String, Any>()
            updates["reviewStatus"] = normalizedStatus
            updates["reviewerNote"] = cleanNote ?: FieldValue.delete()
            updates["revisionReasons"] = if (normalizedStatus == "REVISION_REQUESTED" && cleanReasons.isNotEmpty()) {
                cleanReasons
            } else {
                FieldValue.delete()
            }
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("advocates").document(advocateId)
                .collection("verification_docs").document(docId)
                .update(updates)
                .await()

            val reasonsText = if (cleanReasons.isNotEmpty()) " Issues: ${cleanReasons.joinToString(", ")}." else ""
            recordAuditLog(
                actorRole = "ADMIN",
                action = "VERIFICATION_DOC_$normalizedStatus",
                category = "VERIFICATION",
                severity = if (normalizedStatus == "REJECTED" || normalizedStatus == "REVISION_REQUESTED") "WARNING" else "INFO",
                targetId = advocateId,
                details = "Super Admin marked '$documentTitle' for $advocateName as $normalizedStatus.$reasonsText${cleanNote?.let { " Note: $it" } ?: ""}"
            )
            if (!advocateId.startsWith("adv_")) {
                val notifTitle = when (normalizedStatus) {
                    "APPROVED" -> "Certificate Approved"
                    "REVISION_REQUESTED" -> "Action Needed: Re-upload Certificate"
                    "REJECTED" -> "Certificate Verification Rejected"
                    else -> "Document Review Updated"
                }
                val notifBody = when (normalizedStatus) {
                    "APPROVED" -> "Your document '$documentTitle' has been verified and locked by Admin."
                    "REVISION_REQUESTED" -> "Admin asked you to update '$documentTitle'.$reasonsText${cleanNote?.let { " Note: $it" } ?: ""} Please upload a clearer copy from your dashboard."
                    "REJECTED" -> "Your document '$documentTitle' could not be accepted.${cleanNote?.let { " Reason: $it" } ?: ""}"
                    else -> "Status for '$documentTitle' was updated to $normalizedStatus."
                }
                sendNotification(
                    recipientId = advocateId,
                    recipientRole = "ADVOCATE",
                    category = NotificationCategory.VERIFICATION,
                    title = notifTitle,
                    body = notifBody,
                    senderNameOverride = "Hire Advocate Verification Desk"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVerificationDoc(
        advocateId: String,
        existingDoc: VerificationDocument,
        title: String,
        docType: String,
        enrollmentReference: String?,
        newAttachment: com.example.core.EncodedAttachment? = null
    ): Result<Unit> {
        val docId = existingDoc.id
        val path = "advocates/$advocateId/verification_docs/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank()) { "Document ID is required." }
            require(!existingDoc.isApproved) { "Approved certificates are locked and cannot be edited." }
            val cleanTitle = title.trim()
            require(cleanTitle.length >= 2) { "Document title must be at least 2 characters." }
            if (newAttachment != null) {
                require(newAttachment.base64Data.length <= com.example.core.DocumentAttachmentHelper.MAX_BASE64_CHARS) {
                    "Document is too large to upload directly. Please choose a smaller PDF or photo."
                }
                require(newAttachment.sizeBytes in 0L..524_288L) {
                    "Document size must be under 480 KB."
                }
            }
            val wasReturned = existingDoc.isRevisionRequested || existingDoc.isRejected
            val nextRevisionCount = (existingDoc.revisionCount + if (wasReturned) 1L else 0L).coerceIn(0L, 50L)

            val updates = LinkedHashMap<String, Any>()
            updates["documentTitle"] = cleanTitle.take(140)
            updates["documentType"] = docType
            updates["enrollmentReference"] = enrollmentReference?.trim()?.takeIf { it.isNotBlank() }?.take(80)
                ?: FieldValue.delete()
            if (newAttachment != null) {
                updates["fileName"] = newAttachment.fileName.trim().take(200)
                updates["mimeType"] = newAttachment.mimeType.take(80)
                updates["attachmentType"] = newAttachment.attachmentType.uppercase().takeIf { it in setOf("IMAGE", "PDF", "DOC") } ?: "PDF"
                updates["fileSizeBytes"] = newAttachment.sizeBytes
                updates["base64Data"] = newAttachment.base64Data
            }
            updates["reviewStatus"] = "SUBMITTED"
            updates["reviewerNote"] = FieldValue.delete()
            updates["revisionReasons"] = FieldValue.delete()
            updates["revisionCount"] = nextRevisionCount
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("advocates").document(advocateId)
                .collection("verification_docs").document(docId)
                .update(updates)
                .await()

            recordAuditLog(
                actorRole = "ADVOCATE",
                action = if (wasReturned) "VERIFICATION_DOC_RESUBMITTED" else "VERIFICATION_DOC_UPDATED",
                category = "VERIFICATION",
                targetId = advocateId,
                details = "${if (wasReturned) "Resubmitted" else "Updated"} $docType (${newAttachment?.fileName ?: existingDoc.fileName})"
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.VERIFICATION,
                title = if (wasReturned) "Certificate Re-uploaded for Review" else "Certificate Updated",
                body = "Advocate ${if (wasReturned) "re-uploaded" else "updated"} '$cleanTitle' (${newAttachment?.fileName ?: existingDoc.fileName})."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVerificationDoc(
        advocateId: String,
        doc: VerificationDocument
    ): Result<Unit> {
        val docId = doc.id
        val path = "advocates/$advocateId/verification_docs/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank()) { "Document ID is required." }
            require(!doc.isApproved) { "Approved certificates are locked and cannot be removed." }

            db.collection("advocates").document(advocateId)
                .collection("verification_docs").document(docId)
                .delete()
                .await()

            recordAuditLog(
                actorRole = "ADVOCATE",
                action = "VERIFICATION_DOC_WITHDRAWN",
                category = "VERIFICATION",
                targetId = advocateId,
                details = "Withdrew pending document '${doc.documentTitle}' (${doc.fileName})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolvePayment(
        payment: PaymentRecord,
        newStatus: PaymentStatus,
        resolutionNote: String,
        refundAmountInr: Long? = null
    ): Result<Unit> {
        if (payment.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing payment document ID."))
        }
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            val currentStatus = PaymentStatus.fromWire(payment.status)
            val cleanNote = resolutionNote.trim()
            require(cleanNote.length >= 5) {
                "Please enter a binding arbitration order note (at least 5 characters)."
            }
            val total = payment.effectiveTotalInr
            require(total > 0L) { "Payment total must be greater than ₹0." }

            if ((newStatus == PaymentStatus.REFUNDED || newStatus == PaymentStatus.PARTIALLY_REFUNDED) &&
                currentStatus == PaymentStatus.PENDING
            ) {
                return Result.failure(
                    IllegalStateException("Cannot issue a refund on an unfunded (Awaiting Funding) invoice. Mark as Resolved or Paid instead.")
                )
            }

            val finalRefund = when (newStatus) {
                PaymentStatus.REFUNDED -> total
                PaymentStatus.PARTIALLY_REFUNDED -> {
                    if (total <= 1L) {
                        return Result.failure(
                            IllegalArgumentException("Invoice total (₹$total) is too small for a split refund. Choose Full Refund or Release instead.")
                        )
                    }
                    val requested = refundAmountInr
                        ?: return Result.failure(IllegalArgumentException("Enter a valid client refund share between ₹1 and ₹${total - 1}."))
                    if (requested !in 1L until total) {
                        return Result.failure(
                            IllegalArgumentException("Split refund share must be between ₹1 and ₹${total - 1}. For 100% refund, select Full Refund.")
                        )
                    }
                    requested
                }
                else -> payment.effectiveRefundedInr.coerceIn(0L, total)
            }
            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = total,
                refundedAmountInr = finalRefund,
                status = newStatus.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = newStatus.wireValue
            updates["adminResolutionNote"] = cleanNote.take(600)
            updates["previousLedgerHash"] = prevHash
            updates["ledgerHash"] = nextHash
            updates["lastActorUid"] = uid
            if (newStatus == PaymentStatus.REFUNDED || newStatus == PaymentStatus.PARTIALLY_REFUNDED) {
                updates["direction"] = if (newStatus == PaymentStatus.PARTIALLY_REFUNDED) "SPLIT_SETTLEMENT" else "ADVOCATE_TO_CLIENT"
                updates["refundedAmountInr"] = finalRefund
                updates["refundReason"] = cleanNote.take(600)
                updates["creditNoteNumber"] = payment.creditNoteNumber?.takeIf { it.isNotBlank() } ?: "CN-ADM-${(10000..99999).random()}"
                updates["refundedAt"] = FieldValue.serverTimestamp()
                if (newStatus == PaymentStatus.PARTIALLY_REFUNDED && payment.releasedAt == null) {
                    updates["releasedAt"] = FieldValue.serverTimestamp()
                }
            } else if (newStatus == PaymentStatus.RELEASED && payment.releasedAt == null) {
                updates["releasedAt"] = FieldValue.serverTimestamp()
            }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("payments").document(payment.id).update(updates).await()
            payment.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                val msNext = when (newStatus) {
                    PaymentStatus.REFUNDED -> MilestoneStatus.REFUNDED.wireValue
                    PaymentStatus.RELEASED, PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.RESOLVED -> MilestoneStatus.APPROVED.wireValue
                    else -> null
                }
                if (msNext != null) {
                    runCatching {
                        db.collection("enquiries").document(payment.enquiryId)
                            .collection("milestones").document(msId)
                            .update(
                                mapOf(
                                    "status" to msNext,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                }
            }
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_ARBITRATION_${newStatus.wireValue}",
                category = "PAYMENT",
                severity = "HIGH",
                targetId = payment.id,
                details = "Admin arbitrated ${payment.invoiceNumber} -> ${newStatus.label} (Refund ₹$finalRefund): ${resolutionNote.take(140)}. Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            val arbBody = "Dispute on ${payment.invoiceNumber} resolved as ${newStatus.label}" +
                (if (finalRefund > 0L) " (Refund ₹$finalRefund)" else "") +
                ". Note: ${resolutionNote.trim().take(160)}"
            sendNotification(
                recipientId = payment.clientId,
                recipientRole = "CLIENT",
                category = NotificationCategory.PAYMENT,
                title = "Payment Dispute Arbitrated: ${newStatus.label}",
                body = arbBody,
                senderNameOverride = "Super Admin Arbitration",
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            sendNotification(
                recipientId = payment.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.PAYMENT,
                title = "Payment Dispute Arbitrated: ${newStatus.label}",
                body = arbBody,
                senderNameOverride = "Super Admin Arbitration",
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            val resolvedEmailEvent = if (finalRefund > 0L) EmailEventType.PAYMENT_REFUNDED else EmailEventType.PAYMENT_RELEASED
            queueTransactionalEmail(
                eventType = resolvedEmailEvent,
                recipientUid = payment.clientId,
                recipientName = payment.clientName,
                recipientRole = "CLIENT",
                headline = "Escrow Payment Order: ${newStatus.label} (${payment.invoiceNumber})",
                introLine = arbBody,
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Resolution Status" to newStatus.label,
                    "Refund to Client" to "Rs. $finalRefund",
                    "Ledger Seal" to SecurityEngine.shortHash(nextHash)
                ),
                referenceId = payment.id
            )
            queueTransactionalEmail(
                eventType = resolvedEmailEvent,
                recipientUid = payment.advocateId,
                recipientName = payment.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Escrow Payment Order: ${newStatus.label} (${payment.invoiceNumber})",
                introLine = arbBody,
                details = listOf(
                    "Invoice Number" to payment.invoiceNumber,
                    "Resolution Status" to newStatus.label,
                    "Refund to Client" to "Rs. $finalRefund",
                    "Ledger Seal" to SecurityEngine.shortHash(nextHash)
                ),
                referenceId = payment.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateComplaint(
        complaintId: String,
        newStatus: ComplaintStatus,
        adminNote: String,
        actionTaken: String? = null,
        assignedOfficer: String? = null
    ): Result<Unit> {
        val path = "complaints/$complaintId"
        return try {
            requireUserId()
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = newStatus.wireValue
            updates["adminNote"] = adminNote.trim().take(600)
            actionTaken?.trim()?.takeIf { it.isNotBlank() }?.let { updates["actionTaken"] = it.take(600) }
            assignedOfficer?.trim()?.takeIf { it.isNotBlank() }?.let { updates["assignedOfficer"] = it.take(120) }
            if (newStatus == ComplaintStatus.INVESTIGATING) {
                updates["acknowledgedAt"] = FieldValue.serverTimestamp()
            }
            if (newStatus == ComplaintStatus.RESOLVED || newStatus == ComplaintStatus.DISMISSED) {
                updates["resolvedAt"] = FieldValue.serverTimestamp()
            }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("complaints").document(complaintId).update(updates).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "GRIEVANCE_${newStatus.wireValue}",
                category = "COMPLAINT",
                severity = "INFO",
                targetId = complaintId,
                details = "Grievance Officer updated $complaintId -> ${newStatus.label}: ${(actionTaken ?: adminNote).take(180)}"
            )
            runCatching {
                val snap = db.collection("complaints").document(complaintId).get().await()
                val reporterId = snap.getString("reporterId").orEmpty()
                if (reporterId.isNotBlank()) {
                    sendNotification(
                        recipientId = reporterId,
                        recipientRole = "CLIENT",
                        category = NotificationCategory.GRIEVANCE,
                        title = "Grievance #$complaintId: ${newStatus.label}",
                        body = "Grievance Officer updated your ticket: ${(actionTaken ?: adminNote).take(180)}",
                        senderNameOverride = assignedOfficer ?: GRIEVANCE_OFFICER_NAME,
                        complaintId = complaintId
                    )
                    queueTransactionalEmail(
                        eventType = EmailEventType.GRIEVANCE_UPDATE,
                        recipientUid = reporterId,
                        recipientName = snap.getString("reporterName").orEmpty().ifBlank { "User" },
                        recipientRole = "CLIENT",
                        headline = "Grievance Ticket Updated: ${newStatus.label}",
                        introLine = "The Grievance Redressal Officer has updated your compliance ticket.",
                        details = listOf(
                            "Ticket ID" to complaintId,
                            "Status" to newStatus.label,
                            "Officer" to (assignedOfficer ?: GRIEVANCE_OFFICER_NAME),
                            "Remarks" to (actionTaken ?: adminNote).trim().take(240)
                        ),
                        referenceId = complaintId
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveComplianceConfig(config: PlatformComplianceConfig): Result<Unit> {
        val path = "platform_config/compliance"
        return try {
            requireUserId()
            val docRef = db.collection("platform_config").document("compliance")
            val exists = docRef.get().await().exists()
            // Strict safety guard: keep SANDBOX_TESTING active until live gateway credentials are provisioned
            val safeEnv = PaymentEnvironment.SANDBOX_TESTING.wireValue
            val safeProvider = PaymentGatewayProvider.fromWire(config.paymentGatewayProvider).wireValue
            val baseFields = mutableMapOf<String, Any>(
                "marketplaceProposalsEnabled" to config.marketplaceProposalsEnabled,
                "paymentsModuleEnabled" to config.paymentsModuleEnabled,
                "paidRankingEnabled" to config.paidRankingEnabled,
                "publicRatingsEnabled" to config.publicRatingsEnabled,
                "agentCommissionEnabled" to config.agentCommissionEnabled,
                "advocatePhotosPublic" to config.advocatePhotosPublic,
                "paymentEnvironment" to safeEnv,
                "paymentGatewayProvider" to safeProvider,
                "razorpayWorkerUrl" to (RazorpayBackendClient.normalizeAndValidateBaseUrl(config.razorpayWorkerUrl) ?: ""),
                "requirePaymentPinForAll" to config.requirePaymentPinForAll,
                "complianceNotice" to config.complianceNotice.trim().take(600),
                "caseMarketEnabled" to config.caseMarketEnabled,
                "requireVerifiedAdvocateToBid" to config.requireVerifiedAdvocateToBid,
                "sealedBidsEnabled" to config.sealedBidsEnabled,
                "revealBidderContactBeforeAward" to config.revealBidderContactBeforeAward,
                "maxOpenRequirementsPerClient" to config.maxOpenRequirementsPerClient.coerceIn(1L, 50L),
                "maxActiveBidsPerAdvocate" to config.maxActiveBidsPerAdvocate.coerceIn(1L, 100L),
                "caseMarketPostingFeeInr" to config.caseMarketPostingFeeInr.coerceIn(0L, 50_000L),
                "caseMarketBidFeeInr" to config.caseMarketBidFeeInr.coerceIn(0L, 50_000L),
                "caseMarketSealedBidFeeInr" to config.caseMarketSealedBidFeeInr.coerceIn(0L, 25_000L),
                "caseMarketPlatformFeePercent" to config.caseMarketPlatformFeePercent.coerceIn(0.0, 25.0),
                "updatedBy" to currentUserEmail().take(150),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(baseFields).await()
            } else {
                baseFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(baseFields).await()
            }
            recordAuditLog(
                actorRole = "ADMIN",
                action = "COMPLIANCE_SETTINGS_UPDATED",
                category = "COMPLIANCE",
                severity = "HIGH",
                targetId = "compliance",
                details = "Updated BCI & Case Market config (market=${config.caseMarketEnabled}, verifiedBidOnly=${config.requireVerifiedAdvocateToBid}, postFee=₹${config.caseMarketPostingFeeInr}, bidFee=₹${config.caseMarketBidFeeInr}, sealedFee=₹${config.caseMarketSealedBidFeeInr}, platformPct=${config.caseMarketPlatformFeePercent}%, gateway=$safeProvider)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ==================== FREELANCING ADVOCATE PAYOUT METHODS & WITHDRAWALS ====================

    fun observeMyPayoutMethods(advocateId: String): Flow<List<PayoutMethod>> = flow {
        if (advocateId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("payout_methods")
                .whereEqualTo("advocateId", advocateId)
                .limit(StorageScaleHelper.PAYOUT_METHODS_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(PayoutMethod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.getOrNull()
                    }.sortedWith(
                        compareByDescending<PayoutMethod> { it.defaultMethod }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .logFirestoreErrors(advocateId, OperationType.LIST, "payout_methods")
        )
    }

    fun observeMyWithdrawals(advocateId: String): Flow<List<PayoutWithdrawal>> = flow {
        if (advocateId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("withdrawals")
                .whereEqualTo("advocateId", advocateId)
                .limit(StorageScaleHelper.WITHDRAWALS_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(PayoutWithdrawal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.getOrNull()
                    }.sortedByDescending { it.requestedAt?.seconds ?: it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(advocateId, OperationType.LIST, "withdrawals")
        )
    }

    fun observeAllWithdrawalsForAdmin(): Flow<List<PayoutWithdrawal>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("withdrawals")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(PayoutWithdrawal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.getOrNull()
                    }.sortedByDescending { it.requestedAt?.seconds ?: it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "withdrawals")
        )
    }

    fun observeAllPayoutMethodsForAdmin(): Flow<List<PayoutMethod>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("payout_methods")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(PayoutMethod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.getOrNull()
                    }.sortedWith(
                        compareBy<PayoutMethod> {
                            when (it.resolvedVerificationStatus) {
                                PayoutVerificationStatus.PENDING -> 0
                                PayoutVerificationStatus.REJECTED -> 1
                                PayoutVerificationStatus.VERIFIED -> 2
                            }
                        }.thenByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, "payout_methods")
        )
    }

    private suspend fun clearOtherDefaultPayoutMethods(uid: String, keepMethodId: String) {
        runCatching {
            val snap = db.collection("payout_methods")
                .whereEqualTo("advocateId", uid)
                .get()
                .await()
            val batch = db.batch()
            var hasChanges = false
            snap.documents.forEach { doc ->
                if (doc.id != keepMethodId && doc.getBoolean("defaultMethod") == true) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "defaultMethod" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    hasChanges = true
                }
            }
            if (hasChanges) batch.commit().await()
        }
    }

    suspend fun saveBankPayoutMethod(
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        ifscCode: String,
        accountType: String,
        setAsDefault: Boolean,
        ownerRole: String = "ADVOCATE",
        ownerName: String = ""
    ): Result<String> {
        val methodId = "pm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "payout_methods/$methodId"
        return try {
            val uid = requireUserId()
            val safeRole = ownerRole.uppercase().takeIf { it in setOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN") } ?: "ADVOCATE"
            val isAdminTreasury = safeRole == "ADMIN"
            val cleanOwnerName = ownerName.trim().take(120).ifBlank { accountHolderName.trim().take(120) }
            val cleanHolder = accountHolderName.trim()
            val cleanBank = bankName.trim()
            val cleanAcc = accountNumber.filter { it.isDigit() }
            val cleanIfsc = ifscCode.trim().uppercase()
            val cleanType = if (accountType.equals("CURRENT", ignoreCase = true)) "CURRENT" else "SAVINGS"

            require(cleanHolder.length in 2..120) { "Account holder name must be 2 to 120 characters." }
            require(cleanBank.length in 2..100) { "Bank name is required." }
            require(cleanAcc.length in 9..18) { "Bank account number must be 9 to 18 digits." }
            require(Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(cleanIfsc)) {
                "Enter a valid 11-character Indian IFSC code (e.g., HDFC0001234)."
            }

            val fingerprint = SecurityEngine.computePayoutMethodFingerprint(
                methodType = PayoutMethodType.BANK_ACCOUNT.wireValue,
                ifscCode = cleanIfsc,
                rawAccountNumber = cleanAcc
            )
            // Prevent duplicate bank account registration on the same user profile
            val existingMine = db.collection("payout_methods")
                .whereEqualTo("advocateId", uid)
                .get()
                .await()
            val duplicate = existingMine.documents.any { it.getString("accountFingerprint") == fingerprint }
            require(!duplicate) { "This Bank Account ($cleanIfsc) is already linked to your vault." }

            val last4 = cleanAcc.takeLast(4)
            val masked = "XXXX${"X".repeat((cleanAcc.length - 8).coerceAtLeast(0))}$last4"
            val initialStatus = if (isAdminTreasury) PayoutVerificationStatus.VERIFIED.wireValue else PayoutVerificationStatus.PENDING.wireValue
            val seal = SecurityEngine.computePayoutMethodSeal(
                methodId = methodId,
                ownerUid = uid,
                ownerRole = safeRole,
                methodType = PayoutMethodType.BANK_ACCOUNT.wireValue,
                accountHolderName = cleanHolder,
                bankName = cleanBank,
                accountNumberMasked = masked,
                accountNumberLast4 = last4,
                ifscCode = cleanIfsc,
                accountType = cleanType,
                upiId = null,
                accountFingerprint = fingerprint,
                verificationStatus = initialStatus,
                verifiedByAdmin = isAdminTreasury,
                actorUid = uid
            )

            val payload = sanitizeMap(
                buildMap {
                    put("advocateId", uid)
                    put("ownerRole", safeRole)
                    put("ownerName", cleanOwnerName)
                    put("methodType", PayoutMethodType.BANK_ACCOUNT.wireValue)
                    put("accountHolderName", cleanHolder)
                    put("bankName", cleanBank)
                    put("accountNumberMasked", masked)
                    put("accountNumberLast4", last4)
                    put("ifscCode", cleanIfsc)
                    put("accountType", cleanType)
                    put("defaultMethod", setAsDefault)
                    put("verifiedByAdmin", isAdminTreasury)
                    put("verificationStatus", initialStatus)
                    if (isAdminTreasury) {
                        put("verifiedAt", FieldValue.serverTimestamp())
                        put("verifiedByUid", uid)
                        put("verifiedByName", cleanOwnerName)
                    }
                    put("accountFingerprint", fingerprint)
                    put("securitySeal", seal)
                    put("lastActorUid", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            )
            db.collection("payout_methods").document(methodId).set(payload).await()
            if (setAsDefault) {
                clearOtherDefaultPayoutMethods(uid, methodId)
            }
            recordAuditLog(
                actorRole = safeRole,
                action = if (isAdminTreasury) "ADMIN_TREASURY_BANK_ADDED" else "PAYOUT_BANK_ADDED",
                category = "PAYMENT",
                targetId = methodId,
                details = "[$safeRole] Added bank account $cleanBank •••• $last4 ($cleanIfsc) — status=$initialStatus."
            )
            if (!isAdminTreasury) {
                runCatching {
                    sendNotification(
                        recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                        recipientRole = "ADMIN",
                        category = NotificationCategory.VERIFICATION,
                        title = "New $safeRole Bank Account to Verify",
                        body = "$cleanOwnerName added $cleanBank •••• $last4 ($cleanIfsc). Review in Payouts → Bank & UPI Verification.",
                        senderNameOverride = cleanOwnerName
                    )
                }
            }
            Result.success(methodId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUpiPayoutMethod(
        accountHolderName: String,
        upiId: String,
        setAsDefault: Boolean,
        ownerRole: String = "ADVOCATE",
        ownerName: String = ""
    ): Result<String> {
        val methodId = "pm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "payout_methods/$methodId"
        return try {
            val uid = requireUserId()
            val safeRole = ownerRole.uppercase().takeIf { it in setOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN") } ?: "ADVOCATE"
            val isAdminTreasury = safeRole == "ADMIN"
            val cleanOwnerName = ownerName.trim().take(120).ifBlank { accountHolderName.trim().take(120) }
            val cleanHolder = accountHolderName.trim()
            val cleanUpi = upiId.trim().lowercase()

            require(cleanHolder.length in 2..120) { "Account holder name must be 2 to 120 characters." }
            require(
                Regex("^[A-Za-z0-9._-]{2,64}@[A-Za-z]{2,32}$").matches(cleanUpi) &&
                    !cleanUpi.contains("..") &&
                    !cleanUpi.endsWith(".") &&
                    !cleanUpi.endsWith("-")
            ) {
                "Enter a valid UPI ID (e.g., name@okicici or advname@ybl)."
            }

            val fingerprint = SecurityEngine.computePayoutMethodFingerprint(
                methodType = PayoutMethodType.UPI.wireValue,
                upiId = cleanUpi
            )
            val existingMine = db.collection("payout_methods")
                .whereEqualTo("advocateId", uid)
                .get()
                .await()
            val duplicate = existingMine.documents.any { it.getString("accountFingerprint") == fingerprint }
            require(!duplicate) { "This UPI ID ($cleanUpi) is already linked to your vault." }

            val initialStatus = if (isAdminTreasury) PayoutVerificationStatus.VERIFIED.wireValue else PayoutVerificationStatus.PENDING.wireValue
            val seal = SecurityEngine.computePayoutMethodSeal(
                methodId = methodId,
                ownerUid = uid,
                ownerRole = safeRole,
                methodType = PayoutMethodType.UPI.wireValue,
                accountHolderName = cleanHolder,
                bankName = null,
                accountNumberMasked = null,
                accountNumberLast4 = null,
                ifscCode = null,
                accountType = null,
                upiId = cleanUpi,
                accountFingerprint = fingerprint,
                verificationStatus = initialStatus,
                verifiedByAdmin = isAdminTreasury,
                actorUid = uid
            )

            val payload = sanitizeMap(
                buildMap {
                    put("advocateId", uid)
                    put("ownerRole", safeRole)
                    put("ownerName", cleanOwnerName)
                    put("methodType", PayoutMethodType.UPI.wireValue)
                    put("accountHolderName", cleanHolder)
                    put("upiId", cleanUpi)
                    put("defaultMethod", setAsDefault)
                    put("verifiedByAdmin", isAdminTreasury)
                    put("verificationStatus", initialStatus)
                    if (isAdminTreasury) {
                        put("verifiedAt", FieldValue.serverTimestamp())
                        put("verifiedByUid", uid)
                        put("verifiedByName", cleanOwnerName)
                    }
                    put("accountFingerprint", fingerprint)
                    put("securitySeal", seal)
                    put("lastActorUid", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            )
            db.collection("payout_methods").document(methodId).set(payload).await()
            if (setAsDefault) {
                clearOtherDefaultPayoutMethods(uid, methodId)
            }
            recordAuditLog(
                actorRole = safeRole,
                action = if (isAdminTreasury) "ADMIN_TREASURY_UPI_ADDED" else "PAYOUT_UPI_ADDED",
                category = "PAYMENT",
                targetId = methodId,
                details = "[$safeRole] Added UPI ID $cleanUpi — status=$initialStatus."
            )
            if (!isAdminTreasury) {
                runCatching {
                    sendNotification(
                        recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                        recipientRole = "ADMIN",
                        category = NotificationCategory.VERIFICATION,
                        title = "New $safeRole UPI ID to Verify",
                        body = "$cleanOwnerName added UPI ID $cleanUpi. Review in Payouts → Bank & UPI Verification.",
                        senderNameOverride = cleanOwnerName
                    )
                }
            }
            Result.success(methodId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBankPayoutMethod(
        existing: PayoutMethod,
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        ifscCode: String,
        accountType: String,
        setAsDefault: Boolean
    ): Result<Unit> {
        val path = "payout_methods/${existing.id}"
        return try {
            val uid = requireUserId()
            require(existing.advocateId == uid) { "You can only edit your own bank account." }
            val cleanHolder = accountHolderName.trim()
            val cleanBank = bankName.trim()
            val cleanAcc = accountNumber.filter { it.isDigit() }
            val cleanIfsc = ifscCode.trim().uppercase()
            val cleanType = if (accountType.equals("CURRENT", ignoreCase = true)) "CURRENT" else "SAVINGS"

            require(cleanHolder.length in 2..120) { "Account holder name must be 2 to 120 characters." }
            require(cleanBank.length in 2..100) { "Bank name is required." }
            require(cleanAcc.length in 9..18) { "Bank account number must be 9 to 18 digits." }
            require(Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(cleanIfsc)) {
                "Enter a valid 11-character Indian IFSC code (e.g., HDFC0001234)."
            }

            val last4 = cleanAcc.takeLast(4)
            val masked = "XXXX${"X".repeat((cleanAcc.length - 8).coerceAtLeast(0))}$last4"
            val fingerprint = SecurityEngine.computePayoutMethodFingerprint(
                methodType = PayoutMethodType.BANK_ACCOUNT.wireValue,
                ifscCode = cleanIfsc,
                rawAccountNumber = cleanAcc
            )
            val safeRole = existing.resolvedOwnerRole
            val seal = SecurityEngine.computePayoutMethodSeal(
                methodId = existing.id,
                ownerUid = uid,
                ownerRole = safeRole,
                methodType = PayoutMethodType.BANK_ACCOUNT.wireValue,
                accountHolderName = cleanHolder,
                bankName = cleanBank,
                accountNumberMasked = masked,
                accountNumberLast4 = last4,
                ifscCode = cleanIfsc,
                accountType = cleanType,
                upiId = null,
                accountFingerprint = fingerprint,
                verificationStatus = PayoutVerificationStatus.PENDING.wireValue,
                verifiedByAdmin = false,
                actorUid = uid
            )
            val updates = mapOf<String, Any>(
                "accountHolderName" to cleanHolder,
                "bankName" to cleanBank,
                "accountNumberMasked" to masked,
                "accountNumberLast4" to last4,
                "ifscCode" to cleanIfsc,
                "accountType" to cleanType,
                "defaultMethod" to setAsDefault,
                "verifiedByAdmin" to false,
                "verificationStatus" to PayoutVerificationStatus.PENDING.wireValue,
                "rejectionReason" to FieldValue.delete(),
                "verifiedAt" to FieldValue.delete(),
                "verifiedByUid" to FieldValue.delete(),
                "verifiedByName" to FieldValue.delete(),
                "accountFingerprint" to fingerprint,
                "securitySeal" to seal,
                "lastActorUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("payout_methods").document(existing.id).update(updates).await()
            if (setAsDefault) {
                clearOtherDefaultPayoutMethods(uid, existing.id)
            }
            recordAuditLog(
                actorRole = safeRole,
                action = "PAYOUT_BANK_UPDATED_REVERIFY",
                category = "PAYMENT",
                targetId = existing.id,
                details = "[$safeRole] Edited bank account $cleanBank •••• $last4 ($cleanIfsc). Verification reset to PENDING."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUpiPayoutMethod(
        existing: PayoutMethod,
        accountHolderName: String,
        upiId: String,
        setAsDefault: Boolean
    ): Result<Unit> {
        val path = "payout_methods/${existing.id}"
        return try {
            val uid = requireUserId()
            require(existing.advocateId == uid) { "You can only edit your own UPI ID." }
            val cleanHolder = accountHolderName.trim()
            val cleanUpi = upiId.trim().lowercase()

            require(cleanHolder.length in 2..120) { "Account holder name must be 2 to 120 characters." }
            require(
                Regex("^[A-Za-z0-9._-]{2,64}@[A-Za-z]{2,32}$").matches(cleanUpi) &&
                    !cleanUpi.contains("..") &&
                    !cleanUpi.endsWith(".") &&
                    !cleanUpi.endsWith("-")
            ) {
                "Enter a valid UPI ID (e.g., name@okicici or advname@ybl)."
            }

            val fingerprint = SecurityEngine.computePayoutMethodFingerprint(
                methodType = PayoutMethodType.UPI.wireValue,
                upiId = cleanUpi
            )
            val safeRole = existing.resolvedOwnerRole
            val seal = SecurityEngine.computePayoutMethodSeal(
                methodId = existing.id,
                ownerUid = uid,
                ownerRole = safeRole,
                methodType = PayoutMethodType.UPI.wireValue,
                accountHolderName = cleanHolder,
                bankName = null,
                accountNumberMasked = null,
                accountNumberLast4 = null,
                ifscCode = null,
                accountType = null,
                upiId = cleanUpi,
                accountFingerprint = fingerprint,
                verificationStatus = PayoutVerificationStatus.PENDING.wireValue,
                verifiedByAdmin = false,
                actorUid = uid
            )
            val updates = mapOf<String, Any>(
                "accountHolderName" to cleanHolder,
                "upiId" to cleanUpi,
                "defaultMethod" to setAsDefault,
                "verifiedByAdmin" to false,
                "verificationStatus" to PayoutVerificationStatus.PENDING.wireValue,
                "rejectionReason" to FieldValue.delete(),
                "verifiedAt" to FieldValue.delete(),
                "verifiedByUid" to FieldValue.delete(),
                "verifiedByName" to FieldValue.delete(),
                "accountFingerprint" to fingerprint,
                "securitySeal" to seal,
                "lastActorUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("payout_methods").document(existing.id).update(updates).await()
            if (setAsDefault) {
                clearOtherDefaultPayoutMethods(uid, existing.id)
            }
            recordAuditLog(
                actorRole = safeRole,
                action = "PAYOUT_UPI_UPDATED_REVERIFY",
                category = "PAYMENT",
                targetId = existing.id,
                details = "[$safeRole] Edited UPI ID $cleanUpi. Verification reset to PENDING."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setDefaultPayoutMethod(methodId: String): Result<Unit> {
        val path = "payout_methods/$methodId"
        return try {
            val uid = requireUserId()
            db.collection("payout_methods").document(methodId).update(
                mapOf(
                    "defaultMethod" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            clearOtherDefaultPayoutMethods(uid, methodId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePayoutMethod(
        methodId: String,
        activeWithdrawals: List<PayoutWithdrawal>,
        actorRole: String = "ADVOCATE"
    ): Result<Unit> {
        val path = "payout_methods/$methodId"
        return try {
            requireUserId()
            val safeRole = actorRole.uppercase().takeIf { it in setOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN") } ?: "ADVOCATE"
            val hasActive = activeWithdrawals.any {
                it.payoutMethodId == methodId &&
                    WithdrawalStatus.fromWire(it.status) in listOf(WithdrawalStatus.REQUESTED, WithdrawalStatus.PROCESSING)
            }
            require(!hasActive) {
                "This account is linked to an active withdrawal in progress. Wait until it settles before removing."
            }
            db.collection("payout_methods").document(methodId).delete().await()
            recordAuditLog(
                actorRole = safeRole,
                action = "PAYOUT_METHOD_DELETED",
                category = "PAYMENT",
                targetId = methodId,
                details = "[$safeRole] Removed saved Bank/UPI method $methodId."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReviewPayoutMethod(
        method: PayoutMethod,
        decision: PayoutVerificationStatus,
        adminName: String,
        rejectionReason: String? = null
    ): Result<Unit> {
        val path = "payout_methods/${method.id}"
        return try {
            val adminUid = requireUserId()
            val verifiedBool = decision == PayoutVerificationStatus.VERIFIED
            val cleanReason = rejectionReason?.trim()?.take(400).orEmpty()
            if (decision == PayoutVerificationStatus.REJECTED) {
                require(cleanReason.length >= 4) { "Please provide a clear rejection reason (min 4 characters)." }
            }
            val safeAdminName = adminName.trim().take(120).ifBlank { "Super Admin" }
            val seal = SecurityEngine.computePayoutMethodSeal(
                methodId = method.id,
                ownerUid = method.advocateId,
                ownerRole = method.resolvedOwnerRole,
                methodType = method.methodType,
                accountHolderName = method.accountHolderName,
                bankName = method.bankName,
                accountNumberMasked = method.accountNumberMasked,
                accountNumberLast4 = method.accountNumberLast4,
                ifscCode = method.ifscCode,
                accountType = method.accountType,
                upiId = method.upiId,
                accountFingerprint = method.accountFingerprint,
                verificationStatus = decision.wireValue,
                verifiedByAdmin = verifiedBool,
                actorUid = adminUid
            )
            val updates = mutableMapOf<String, Any>(
                "verifiedByAdmin" to verifiedBool,
                "verificationStatus" to decision.wireValue,
                "securitySeal" to seal,
                "lastActorUid" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (verifiedBool) {
                updates["verifiedAt"] = FieldValue.serverTimestamp()
                updates["verifiedByUid"] = adminUid
                updates["verifiedByName"] = safeAdminName
                updates["rejectionReason"] = FieldValue.delete()
            } else {
                updates["verifiedAt"] = FieldValue.delete()
                updates["verifiedByUid"] = FieldValue.delete()
                updates["verifiedByName"] = FieldValue.delete()
                if (cleanReason.isNotBlank()) {
                    updates["rejectionReason"] = cleanReason
                } else {
                    updates["rejectionReason"] = FieldValue.delete()
                }
            }
            db.collection("payout_methods").document(method.id).update(updates).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "PAYOUT_METHOD_${decision.wireValue}",
                category = "PAYMENT",
                targetId = method.id,
                severity = if (decision == PayoutVerificationStatus.REJECTED) "HIGH" else "INFO",
                details = "Admin set ${method.resolvedOwnerRole} account ${method.destinationLabel} -> ${decision.label}${if (cleanReason.isNotBlank()) " ($cleanReason)" else ""}."
            )
            val notifTitle = when (decision) {
                PayoutVerificationStatus.VERIFIED -> "Bank / UPI Account Verified"
                PayoutVerificationStatus.REJECTED -> "Bank / UPI Verification Rejected"
                PayoutVerificationStatus.PENDING -> "Bank / UPI Verification Revoked"
            }
            val notifBody = when (decision) {
                PayoutVerificationStatus.VERIFIED -> "Your ${method.destinationLabel} has been verified by Super Admin and is ready for secure use."
                PayoutVerificationStatus.REJECTED -> "Your ${method.destinationLabel} could not be verified: $cleanReason. Please edit and resubmit."
                PayoutVerificationStatus.PENDING -> "Verification for ${method.destinationLabel} was reset to Pending${if (cleanReason.isNotBlank()) ": $cleanReason" else "."}"
            }
            runCatching {
                sendNotification(
                    recipientId = method.advocateId,
                    recipientRole = method.resolvedOwnerRole,
                    category = NotificationCategory.VERIFICATION,
                    title = notifTitle,
                    body = notifBody,
                    senderNameOverride = safeAdminName
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeletePayoutMethod(method: PayoutMethod): Result<Unit> {
        val path = "payout_methods/${method.id}"
        return try {
            requireUserId()
            // Guard against orphaning active REQUESTED or PROCESSING withdrawals referencing this Bank/UPI method
            val activeSnap = db.collection("withdrawals")
                .whereEqualTo("payoutMethodId", method.id)
                .get()
                .await()
            val hasActive = activeSnap.documents.any { doc ->
                val st = WithdrawalStatus.fromWire(doc.getString("status").orEmpty())
                st == WithdrawalStatus.REQUESTED || st == WithdrawalStatus.PROCESSING
            }
            require(!hasActive) {
                "Cannot delete this Bank/UPI account while a REQUESTED or PROCESSING withdrawal is linked to it. Settle or reject the payout first."
            }
            db.collection("payout_methods").document(method.id).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "PAYOUT_METHOD_ADMIN_DELETED",
                category = "PAYMENT",
                targetId = method.id,
                severity = "HIGH",
                details = "Admin removed ${method.resolvedOwnerRole} method ${method.destinationLabel} (owner=${method.advocateId})."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun requestPayoutWithdrawal(
        advocateName: String,
        method: PayoutMethod,
        amountInr: Long,
        availableBalanceInr: Long,
        ownerRole: String = "ADVOCATE",
        withdrawalSource: String = "FEE_EARNINGS"
    ): Result<String> {
        val withdrawalId = "wdr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "withdrawals/$withdrawalId"
        return try {
            val uid = requireUserId()
            val safeRole = ownerRole.uppercase().takeIf { it in setOf("CLIENT", "AGENT", "ADVOCATE") } ?: "ADVOCATE"
            val safeSource = withdrawalSource.uppercase().takeIf { it in setOf("FEE_EARNINGS", "DISPUTE_REFUND") } ?: "FEE_EARNINGS"
            val minAllowed = if (safeSource == "DISPUTE_REFUND") REFUND_WITHDRAWAL_MIN_AMOUNT_INR else PAYOUT_MIN_AMOUNT_INR

            require(method.id.isNotBlank() && method.advocateId == uid) {
                "Please select one of your verified Bank or UPI payout methods."
            }
            require(amountInr >= minAllowed) {
                "Minimum withdrawal amount is ₹$minAllowed."
            }
            val methodSnap = db.collection("payout_methods").document(method.id).get().await()
            require(methodSnap.exists() && methodSnap.getString("advocateId") == uid) {
                "Selected payout method could not be verified on your account."
            }
            val isVerifiedByAdmin = methodSnap.getBoolean("verifiedByAdmin") == true
            val vStatus = PayoutVerificationStatus.fromWire(methodSnap.getString("verificationStatus"), isVerifiedByAdmin)
            require(isVerifiedByAdmin && vStatus == PayoutVerificationStatus.VERIFIED) {
                "This Bank/UPI account must be verified by Super Admin before you can request a withdrawal."
            }

            // Recompute authoritative withdrawable balance fresh from Firestore to prevent stale-UI overdrafts
            val wdSnap = db.collection("withdrawals")
                .whereEqualTo("advocateId", uid)
                .get()
                .await()
            val freshWithdrawals = wdSnap.documents.mapNotNull { doc ->
                doc.toObject(PayoutWithdrawal::class.java)?.copy(id = doc.id)
            }
            val dispSnap = db.collection("disputes")
                .whereArrayContains("participantUids", uid)
                .get()
                .await()
            val freshDisputes = dispSnap.documents.mapNotNull { doc ->
                doc.toObject(EscrowDispute::class.java)?.copy(id = doc.id)
            }.groupBy { it.paymentId }

            val freshAvailableInr = if (safeSource == "DISPUTE_REFUND") {
                val clientPaySnap = db.collection("payments")
                    .whereEqualTo("clientId", uid)
                    .get()
                    .await()
                val freshClientPayments = clientPaySnap.documents.mapNotNull { doc ->
                    doc.toObject(PaymentRecord::class.java)?.copy(id = doc.id)
                }
                val eligibleRefundsInr = freshClientPayments.sumOf { pay ->
                    val refAmt = pay.effectiveRefundedInr
                    val linkedDisputes = freshDisputes[pay.id].orEmpty()
                    val frozenByDispute = linkedDisputes.any { d ->
                        !DisputeStage.fromWire(d.stage).isClosed || d.chargebackHold
                    }
                    if (refAmt > 0L && !frozenByDispute) refAmt else 0L
                }
                val reservedRefundsInr = freshWithdrawals
                    .filter {
                        it.resolvedWithdrawalSource == "DISPUTE_REFUND" &&
                            WithdrawalStatus.fromWire(it.status) in listOf(
                                WithdrawalStatus.REQUESTED,
                                WithdrawalStatus.PROCESSING,
                                WithdrawalStatus.SETTLED
                            )
                    }
                    .sumOf { it.amountInr }
                (eligibleRefundsInr - reservedRefundsInr).coerceAtLeast(0L)
            } else {
                val paySnap = db.collection("payments")
                    .whereEqualTo("advocateId", uid)
                    .get()
                    .await()
                val freshPayments = paySnap.documents.mapNotNull { doc ->
                    doc.toObject(PaymentRecord::class.java)?.copy(id = doc.id)
                }
                val nowMs = System.currentTimeMillis()
                val freshClearedInr = freshPayments.sumOf { pay ->
                    val st = PaymentStatus.fromWire(pay.status)
                    val wasFunded = pay.escrowFundedAt != null || pay.releasedAt != null || !pay.gatewayTransactionId.isNullOrBlank()
                    val isEligible = st == PaymentStatus.RELEASED ||
                        st == PaymentStatus.PAID ||
                        st == PaymentStatus.PARTIALLY_REFUNDED ||
                        (st == PaymentStatus.RESOLVED && wasFunded)
                    val net = pay.netReleasedInr
                    val linkedDisputes = freshDisputes[pay.id].orEmpty()
                    val frozenByDispute = linkedDisputes.any { d ->
                        !DisputeStage.fromWire(d.stage).isClosed || d.chargebackHold
                    }
                    val coolingOffMax = linkedDisputes.maxOfOrNull { it.coolingOffUntilMillis } ?: 0L
                    if (!isEligible || net <= 0L || frozenByDispute) {
                        0L
                    } else {
                        val releasedMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMs
                        val unlockAtMs = maxOf(releasedMs + PAYOUT_CLEARING_MILLIS, coolingOffMax)
                        val cleared = ((pay.clearingReleasedEarly == true) && nowMs >= coolingOffMax) || (nowMs >= unlockAtMs)
                        if (cleared) net else 0L
                    }
                }
                val freshReservedInr = freshWithdrawals
                    .filter {
                        it.resolvedWithdrawalSource == "FEE_EARNINGS" &&
                            WithdrawalStatus.fromWire(it.status) in listOf(
                                WithdrawalStatus.REQUESTED,
                                WithdrawalStatus.PROCESSING,
                                WithdrawalStatus.SETTLED
                            )
                    }
                    .sumOf { it.amountInr }
                (freshClearedInr - freshReservedInr).coerceAtLeast(0L)
            }
            val authoritativeAvailable = minOf(availableBalanceInr.coerceAtLeast(0L), freshAvailableInr)
            require(amountInr <= authoritativeAvailable) {
                "Requested amount (₹$amountInr) exceeds your verified Available to Withdraw balance (₹$authoritativeAvailable)."
            }

            val roleLabel = safeRole.lowercase().replaceFirstChar { it.uppercase() }
            val sourceLabel = if (safeSource == "DISPUTE_REFUND") "Dispute Refund" else "Fee Earnings"
            val cleanOwnerName = advocateName.trim().ifBlank { roleLabel }.take(120)
            val destLabel = method.destinationLabel.take(180)
            val initialHash = SecurityEngine.computeWithdrawalLedgerHash(
                withdrawalId = withdrawalId,
                advocateId = uid,
                payoutMethodId = method.id,
                amountInr = amountInr,
                status = WithdrawalStatus.REQUESTED.wireValue,
                utrNumber = null,
                actorUid = uid,
                previousHash = "GENESIS"
            )

            val payload = sanitizeMap(
                mapOf(
                    "advocateId" to uid,
                    "advocateName" to cleanOwnerName,
                    "ownerRole" to safeRole,
                    "withdrawalSource" to safeSource,
                    "payoutMethodId" to method.id,
                    "methodType" to method.methodType,
                    "destinationLabel" to destLabel,
                    "accountHolderName" to method.accountHolderName.take(120),
                    "ifscCode" to method.ifscCode?.take(20),
                    "upiId" to method.upiId?.take(120),
                    "amountInr" to amountInr,
                    "platformFeeInr" to 0L,
                    "netPayoutInr" to amountInr,
                    "status" to WithdrawalStatus.REQUESTED.wireValue,
                    "sandboxMode" to true,
                    "ledgerHash" to initialHash,
                    "previousLedgerHash" to "GENESIS",
                    "lastActorUid" to uid,
                    "requestedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            db.collection("withdrawals").document(withdrawalId).set(payload).await()
            recordAuditLog(
                actorRole = safeRole,
                action = "PAYOUT_WITHDRAWAL_REQUESTED",
                category = "PAYMENT",
                severity = "INFO",
                targetId = withdrawalId,
                details = "[$safeRole | $sourceLabel] $cleanOwnerName requested ₹$amountInr payout (₹0 fee) to verified $destLabel. Seal ${SecurityEngine.shortHash(initialHash)}"
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "$roleLabel $sourceLabel Withdrawal: ₹$amountInr",
                body = "$cleanOwnerName ($roleLabel) requested ₹$amountInr ($sourceLabel) to verified $destLabel. Settle with UTR in Admin Payouts.",
                senderNameOverride = cleanOwnerName,
                paymentId = withdrawalId
            )
            queueTransactionalEmail(
                eventType = EmailEventType.WITHDRAWAL_REQUESTED,
                recipientUid = uid,
                recipientName = cleanOwnerName,
                recipientRole = safeRole,
                headline = "$sourceLabel Withdrawal Requested: Rs. $amountInr",
                introLine = "Your bank/UPI withdrawal request has been logged for Super Admin settlement with Rs. 0 platform withdrawal fee.",
                details = listOf(
                    "Withdrawal ID" to withdrawalId,
                    "Role / Source" to "$roleLabel • $sourceLabel",
                    "Amount Requested" to "Rs. $amountInr",
                    "Payout Fee" to "Rs. 0 (100% Net Payout)",
                    "Destination" to destLabel,
                    "Status" to WithdrawalStatus.REQUESTED.label,
                    "Ledger Seal" to SecurityEngine.shortHash(initialHash)
                ),
                referenceId = withdrawalId
            )
            Result.success(withdrawalId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelRequestedWithdrawal(withdrawal: PayoutWithdrawal): Result<Unit> {
        val path = "withdrawals/${withdrawal.id}"
        return try {
            val uid = requireUserId()
            val ownerRole = withdrawal.resolvedOwnerRole
            require(uid == withdrawal.advocateId) {
                "Only the requesting account owner can cancel this withdrawal."
            }
            require(WithdrawalStatus.fromWire(withdrawal.status) == WithdrawalStatus.REQUESTED) {
                "Only requests in REQUESTED state can be cancelled."
            }
            val prevHash = withdrawal.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computeWithdrawalLedgerHash(
                withdrawalId = withdrawal.id,
                advocateId = withdrawal.advocateId,
                payoutMethodId = withdrawal.payoutMethodId,
                amountInr = withdrawal.amountInr,
                status = WithdrawalStatus.CANCELLED.wireValue,
                utrNumber = null,
                actorUid = uid,
                previousHash = prevHash
            )
            db.collection("withdrawals").document(withdrawal.id).update(
                mapOf(
                    "status" to WithdrawalStatus.CANCELLED.wireValue,
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "lastActorUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                actorRole = ownerRole,
                action = "PAYOUT_WITHDRAWAL_CANCELLED",
                category = "PAYMENT",
                targetId = withdrawal.id,
                details = "$ownerRole cancelled withdrawal request of ₹${withdrawal.amountInr}. Balance restored to Available Wallet."
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.PAYMENT,
                title = "Withdrawal Cancelled ($ownerRole)",
                body = "${withdrawal.advocateName} cancelled their ₹${withdrawal.amountInr} payout request (${withdrawal.id.take(10)}).",
                senderNameOverride = withdrawal.advocateName,
                paymentId = withdrawal.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateWithdrawal(
        withdrawal: PayoutWithdrawal,
        nextStatus: WithdrawalStatus,
        utrNumber: String? = null,
        adminNote: String? = null,
        rejectionReason: String? = null
    ): Result<Unit> {
        val path = "withdrawals/${withdrawal.id}"
        return try {
            val uid = requireUserId()
            val currentStatus = WithdrawalStatus.fromWire(withdrawal.status)
            require(com.example.core.AdminPayoutsHelper.isValidTransition(currentStatus, nextStatus)) {
                "Cannot change payout from ${currentStatus.label} to ${nextStatus.label}."
            }
            val cleanUtr = utrNumber?.trim()?.take(80)?.takeIf { it.isNotBlank() }
            val cleanNote = adminNote?.trim()?.take(600)?.takeIf { it.isNotBlank() }
            val cleanReject = rejectionReason?.trim()?.take(600)?.takeIf { it.isNotBlank() }
            val ownerRole = withdrawal.resolvedOwnerRole
            val sourceLabel = if (withdrawal.isRefundWithdrawal) "Dispute Refund" else "Fee Earnings"

            if (nextStatus == WithdrawalStatus.SETTLED) {
                require(cleanUtr != null && cleanUtr.length >= 4 && Regex("^[A-Za-z0-9/_-]{4,40}$").matches(cleanUtr)) {
                    "A valid Bank/UPI UTR Reference Number (4-40 letters/digits/'-'/'_'/'/', no spaces) is required to mark Settled."
                }
            }
            if (nextStatus == WithdrawalStatus.REJECTED) {
                require(cleanReject != null && cleanReject.length >= 5) {
                    "Please enter a clear rejection reason (min 5 chars) so the recipient knows why."
                }
            }

            val prevHash = withdrawal.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computeWithdrawalLedgerHash(
                withdrawalId = withdrawal.id,
                advocateId = withdrawal.advocateId,
                payoutMethodId = withdrawal.payoutMethodId,
                amountInr = withdrawal.amountInr,
                status = nextStatus.wireValue,
                utrNumber = cleanUtr,
                actorUid = uid,
                previousHash = prevHash
            )

            val updates = LinkedHashMap<String, Any>()
            updates["status"] = nextStatus.wireValue
            updates["previousLedgerHash"] = prevHash
            updates["ledgerHash"] = nextHash
            updates["lastActorUid"] = uid
            updates["updatedAt"] = FieldValue.serverTimestamp()
            cleanUtr?.let { updates["utrNumber"] = it }
            cleanNote?.let { updates["adminNote"] = it }
            cleanReject?.let { updates["rejectionReason"] = it }
            if (nextStatus == WithdrawalStatus.PROCESSING) {
                updates["processedAt"] = FieldValue.serverTimestamp()
            } else if (nextStatus == WithdrawalStatus.SETTLED) {
                updates["settledAt"] = FieldValue.serverTimestamp()
            }

            db.collection("withdrawals").document(withdrawal.id).update(updates).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_PAYOUT_${nextStatus.wireValue}",
                category = "PAYMENT",
                severity = if (nextStatus == WithdrawalStatus.REJECTED) "WARNING" else "HIGH",
                targetId = withdrawal.id,
                details = "Super Admin marked $ownerRole $sourceLabel payout ₹${withdrawal.amountInr} for ${withdrawal.advocateName} as ${nextStatus.label}" +
                    (cleanUtr?.let { " | UTR: $it" } ?: "") +
                    (cleanReject?.let { " | Reason: $it" } ?: "") +
                    ". Seal ${SecurityEngine.shortHash(nextHash)}"
            )

            val (notifTitle, notifBody) = when (nextStatus) {
                WithdrawalStatus.PROCESSING ->
                    "$sourceLabel Payout Processing: ₹${withdrawal.amountInr}" to
                        "Your withdrawal of ₹${withdrawal.amountInr} to ${withdrawal.destinationLabel} is now being processed by Super Admin."
                WithdrawalStatus.SETTLED ->
                    "$sourceLabel Payout Settled: ₹${withdrawal.amountInr} (UTR: $cleanUtr)" to
                        "₹${withdrawal.amountInr} (₹0 fee) has been transferred to ${withdrawal.destinationLabel}. UTR Ref: $cleanUtr."
                WithdrawalStatus.REJECTED ->
                    "$sourceLabel Payout Rejected — ₹${withdrawal.amountInr} Restored" to
                        "Your withdrawal of ₹${withdrawal.amountInr} was rejected ($cleanReject). Full balance is restored to your Available Wallet."
                else ->
                    "Payout Update: ${nextStatus.label}" to
                        "Status of your ₹${withdrawal.amountInr} withdrawal updated to ${nextStatus.label}."
            }
            sendNotification(
                recipientId = withdrawal.advocateId,
                recipientRole = ownerRole,
                category = NotificationCategory.PAYMENT,
                title = notifTitle,
                body = notifBody,
                senderNameOverride = "Hire Advocate Payout Desk",
                paymentId = withdrawal.id
            )
            if (nextStatus == WithdrawalStatus.SETTLED || nextStatus == WithdrawalStatus.REJECTED) {
                val payoutEvent = if (nextStatus == WithdrawalStatus.SETTLED) {
                    EmailEventType.WITHDRAWAL_SETTLED
                } else {
                    EmailEventType.WITHDRAWAL_FAILED
                }
                queueTransactionalEmail(
                    eventType = payoutEvent,
                    recipientUid = withdrawal.advocateId,
                    recipientName = withdrawal.advocateName,
                    recipientRole = ownerRole,
                    headline = if (nextStatus == WithdrawalStatus.SETTLED) {
                        "$sourceLabel Withdrawal Settled: Rs. ${withdrawal.amountInr} (UTR: ${cleanUtr ?: "-"})"
                    } else {
                        "$sourceLabel Withdrawal Rejected / Failed: Rs. ${withdrawal.amountInr}"
                    },
                    introLine = notifBody,
                    details = buildList {
                        add("Withdrawal ID" to withdrawal.id)
                        add("Role / Source" to "$ownerRole • $sourceLabel")
                        add("Amount" to "Rs. ${withdrawal.amountInr} (Fee: Rs. 0)")
                        add("Destination" to withdrawal.destinationLabel)
                        add("Status" to nextStatus.label)
                        cleanUtr?.let { add("Bank / UPI UTR" to it) }
                        cleanReject?.let { add("Rejection Reason" to it) }
                        add("Ledger Seal" to SecurityEngine.shortHash(nextHash))
                    },
                    referenceId = withdrawal.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminFastForwardPaymentClearing(payment: PaymentRecord): Result<Unit> {
        if (payment.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing payment document ID."))
        }
        val path = "payments/${payment.id}"
        return try {
            requireUserId()
            val st = PaymentStatus.fromWire(payment.status)
            require(st in listOf(PaymentStatus.RELEASED, PaymentStatus.PAID, PaymentStatus.PARTIALLY_REFUNDED)) {
                "Only Released, Paid, or Partially Refunded payments can unlock the 72-hour clearing period."
            }
            require(payment.netReleasedInr > 0L) {
                "This payment has ₹0 net advocate balance remaining to clear."
            }
            require(payment.clearingReleasedEarly != true) {
                "Clearing window is already unlocked for ${payment.invoiceNumber}."
            }
            db.collection("payments").document(payment.id).update(
                mapOf(
                    "clearingReleasedEarly" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "SANDBOX_CLEARING_FAST_FORWARD",
                category = "PAYMENT",
                severity = "INFO",
                targetId = payment.id,
                details = "Super Admin unlocked 3-day Sandbox clearing early for ${payment.invoiceNumber} (₹${payment.netReleasedInr}) for ${payment.advocateName}."
            )
            sendNotification(
                recipientId = payment.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.PAYMENT,
                title = "Funds Cleared & Ready to Withdraw: ₹${payment.netReleasedInr}",
                body = "₹${payment.netReleasedInr} from ${payment.invoiceNumber} has completed clearing and is now available in your Withdrawal Wallet.",
                senderNameOverride = "Hire Advocate Payout Desk",
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== ADVOCATE CHAMBER LOGO & AGREEMENT BRANDING ====================

    suspend fun updateAdvocateChamberLogo(logoDataUri: String?): Result<Unit> {
        val uid = requireUserId()
        val path = "advocates/$uid"
        return try {
            val cleanLogo = logoDataUri?.trim()?.takeIf { it.isNotBlank() }?.take(140000)
            val updates = HashMap<String, Any>()
            updates["chamberLogoUrl"] = cleanLogo ?: FieldValue.delete()
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("advocates").document(uid).update(updates).await()
            recordAuditLog(
                actorRole = "ADVOCATE",
                action = if (cleanLogo != null) "ADVOCATE_CHAMBER_LOGO_UPDATED" else "ADVOCATE_CHAMBER_LOGO_REMOVED",
                category = "VERIFICATION",
                targetId = uid,
                details = if (cleanLogo != null) "Advocate updated official chamber logo for legal agreements." else "Advocate removed chamber logo."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEnquiryAgreementLogo(
        enquiryId: String,
        logoDataUri: String?,
        includeLogo: Boolean
    ): Result<Unit> {
        val path = "enquiries/$enquiryId"
        return try {
            requireUserId()
            val cleanLogo = logoDataUri?.trim()?.takeIf { it.isNotBlank() }?.take(140000)
            val updates = HashMap<String, Any>()
            updates["includeAdvocateLogo"] = includeLogo
            if (cleanLogo != null) {
                updates["agreementLogoUrl"] = cleanLogo
            } else if (!includeLogo) {
                updates["agreementLogoUrl"] = FieldValue.delete()
            }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("enquiries").document(enquiryId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEnquiryCourtTracking(
        enquiryId: String,
        courtName: String?,
        cnrNumber: String?,
        stateCourtCode: String?,
        sciCategoryCode: String?,
        isPil: Boolean
    ): Result<Unit> {
        val path = "enquiries/$enquiryId"
        return try {
            requireUserId()
            val updates = HashMap<String, Any>()
            val cleanCourt = courtName?.trim()?.takeIf { it.isNotBlank() }?.take(150)
            val cleanCnr = cnrNumber?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.take(20)
            val cleanCode = stateCourtCode?.trim()?.takeIf { it.isNotBlank() }?.take(60)
            val cleanSci = sciCategoryCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.take(16)
            if (cleanCourt != null) updates["courtName"] = cleanCourt else updates["courtName"] = FieldValue.delete()
            if (cleanCnr != null) updates["cnrNumber"] = cleanCnr else updates["cnrNumber"] = FieldValue.delete()
            if (cleanCode != null) updates["stateCourtCode"] = cleanCode else updates["stateCourtCode"] = FieldValue.delete()
            if (cleanSci != null) updates["sciCategoryCode"] = cleanSci else updates["sciCategoryCode"] = FieldValue.delete()
            updates["isPil"] = isPil
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("enquiries").document(enquiryId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== SUPER ADMIN FULL CRUD DATA MANAGEMENT ====================

    suspend fun adminInsertUser(
        displayName: String,
        email: String,
        phone: String?,
        role: String,
        accountStatus: String,
        city: String?,
        district: String?,
        state: String?
    ): Result<String> {
        val userId = "usr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId"
        return try {
            requireUserId()
            val cleanName = displayName.trim()
            val cleanEmail = email.trim().lowercase()
            require(cleanName.length in 1..100) { "Full name is required (1-100 chars)." }
            require(cleanEmail.length in 3..150 && cleanEmail.contains("@")) { "Valid email address is required." }
            val safeRole = role.uppercase().takeIf { it in listOf("CLIENT", "ADVOCATE", "AGENT") } ?: "CLIENT"
            val safeStatus = accountStatus.uppercase().takeIf { it in listOf("ACTIVE", "SUSPENDED") } ?: "ACTIVE"

            val payload = sanitizeMap(
                mapOf(
                    "userId" to userId,
                    "displayName" to cleanName.take(100),
                    "email" to cleanEmail.take(150),
                    "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                    "role" to safeRole,
                    "accountStatus" to safeStatus,
                    "preferredLanguage" to "EN",
                    "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                    "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                    "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                    "consentAccepted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("users").document(userId).set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_INSERT_USER",
                category = "USER",
                targetId = userId,
                details = "Super Admin inserted user '$cleanName' ($cleanEmail, $safeRole, $safeStatus)."
            )
            Result.success(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUser(
        user: UserProfile,
        displayName: String,
        phone: String?,
        role: String,
        accountStatus: String,
        city: String?,
        district: String?,
        state: String?
    ): Result<Unit> {
        val targetId = user.id.ifBlank { user.userId }
        val path = "users/$targetId"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            require(cleanName.length in 1..100) { "Full name is required." }
            val safeRole = role.uppercase().takeIf { it in listOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN") } ?: user.role
            val safeStatus = accountStatus.uppercase().takeIf { it in listOf("ACTIVE", "SUSPENDED") } ?: user.accountStatus
            val isTargetPrimary = user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            if (targetId == uid && safeStatus == "SUSPENDED") {
                return Result.failure(IllegalArgumentException("You cannot deactivate your own active Super Admin account."))
            }
            if (isTargetPrimary && (safeStatus == "SUSPENDED" || safeRole != "ADMIN")) {
                return Result.failure(IllegalArgumentException("Primary Super Admin account cannot be suspended or demoted."))
            }
            if (targetId == uid && user.role == "ADMIN" && safeRole != "ADMIN") {
                return Result.failure(IllegalArgumentException("You cannot revoke your own Super Admin role while signed in."))
            }
            val updates = LinkedHashMap<String, Any>()
            updates["displayName"] = cleanName.take(100)
            updates["role"] = safeRole
            updates["accountStatus"] = safeStatus
            phone?.trim()?.takeIf { it.isNotBlank() }?.let { updates["phone"] = it.take(25) }
            city?.trim()?.takeIf { it.isNotBlank() }?.let { updates["city"] = it.take(80) }
            district?.trim()?.takeIf { it.isNotBlank() }?.let { updates["district"] = it.take(80) }
            state?.trim()?.takeIf { it.isNotBlank() }?.let { updates["state"] = it.take(80) }
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("users").document(targetId).update(updates).await()

            // Synchronize Super Admin registry when role transitions to/from ADMIN
            if (safeRole == "ADMIN" && !user.role.equals("ADMIN", ignoreCase = true)) {
                if (!targetId.startsWith("usr_")) {
                    val adminPayload = sanitizeMap(
                        mapOf(
                            "userId" to targetId,
                            "email" to user.email.trim().lowercase().take(150),
                            "displayName" to cleanName.take(100),
                            "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                            "designation" to "Super Administrator",
                            "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "grantedBy" to currentUserEmail().take(150),
                            "isPrimary" to isTargetPrimary,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    db.collection("admins").document(targetId).set(adminPayload).await()
                } else {
                    val inviteId = "inv_${UUID.randomUUID().toString().replace("-", "").take(18)}"
                    db.collection("admin_invites").document(inviteId).set(
                        sanitizeMap(
                            mapOf(
                                "email" to user.email.trim().lowercase().take(150),
                                "displayName" to cleanName.take(100),
                                "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                                "designation" to "Super Administrator",
                                "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                "onboardingMode" to AdminAccountOnboardingMode.GOOGLE_PRE_REG.wireValue,
                                "status" to "PENDING",
                                "grantedByUid" to uid,
                                "grantedByEmail" to currentUserEmail().take(150),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    ).await()
                }
            } else if (user.role.equals("ADMIN", ignoreCase = true) && safeRole != "ADMIN") {
                runCatching {
                    val adminSnap = db.collection("admins").document(targetId).get().await()
                    if (adminSnap.exists()) {
                        db.collection("admins").document(targetId).delete().await()
                    }
                }
            }

            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_UPDATE_USER",
                category = "USER",
                targetId = targetId,
                details = "Super Admin updated user '$cleanName' ($safeRole, $safeStatus)."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteUser(targetUserId: String, displayName: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val uid = requireUserId()
            if (targetUserId == uid) {
                return Result.failure(IllegalArgumentException("You cannot delete your own currently signed-in Super Admin account."))
            }
            db.collection("users").document(targetUserId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETE_USER",
                category = "USER",
                severity = "WARNING",
                targetId = targetUserId,
                details = "Super Admin deleted user record '$displayName' ($targetUserId)."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteAdvocate(advocateId: String, fullName: String): Result<Unit> {
        val path = "advocates/$advocateId"
        return try {
            requireUserId()
            val vDocs = db.collection("advocates").document(advocateId)
                .collection("verification_docs").get().await()
            deleteDocumentRefsInChunks(vDocs.documents.map { it.reference })
            db.collection("advocates").document(advocateId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETE_ADVOCATE",
                category = "VERIFICATION",
                severity = "WARNING",
                targetId = advocateId,
                details = "Super Admin deleted Advocate profile '$fullName' ($advocateId) and ${vDocs.size()} verification docs."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminInsertEnquiry(
        client: UserProfile,
        advocate: AdvocateProfile,
        subject: String,
        practiceArea: String,
        description: String,
        state: String,
        district: String,
        courtName: String?,
        conflictParty: String?,
        feeEstimateInr: Long?
    ): Result<String> {
        val enquiryId = "enq_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "enquiries/$enquiryId"
        return try {
            requireUserId()
            val cleanSubj = subject.trim()
            val cleanDesc = description.trim()
            require(cleanSubj.length >= 3) { "Matter subject must be at least 3 characters." }
            require(cleanDesc.isNotEmpty()) { "Matter description is required." }
            val clientUid = client.id.ifBlank { client.userId }
            val advUid = advocate.id.ifBlank { advocate.userId }
            require(clientUid.isNotBlank() && advUid.isNotBlank() && clientUid != advUid) {
                "Client and Advocate must be two distinct user accounts."
            }
            val participants = listOf(clientUid, advUid)
            val payload = sanitizeMap(
                mapOf(
                    "clientId" to clientUid,
                    "clientName" to client.displayName.ifBlank { "Client" }.take(120),
                    "clientPhotoUrl" to client.photoUrl?.take(140000),
                    "advocateId" to advUid,
                    "advocateName" to advocate.fullName.ifBlank { "Advocate" }.take(120),
                    "advocatePhotoUrl" to advocate.photoUrl?.take(140000),
                    "subject" to cleanSubj.take(180),
                    "practiceArea" to practiceArea.trim().let { if (it.length >= 2) it else "Civil" }.take(80),
                    "description" to cleanDesc.take(2500),
                    "state" to state.trim().let { if (it.length >= 2) it else advocate.state.ifBlank { "Gujarat" } }.take(80),
                    "district" to district.trim().let { if (it.length >= 2) it else advocate.district.ifBlank { "Surat" } }.take(80),
                    "courtName" to courtName?.trim()?.takeIf { it.isNotBlank() }?.take(150),
                    "conflictParty" to conflictParty?.trim()?.takeIf { it.isNotBlank() }?.take(200),
                    "preferredChannel" to "IN_APP_CHAT",
                    "status" to EnquiryStatus.SUBMITTED.wireValue,
                    "feeEstimateInr" to feeEstimateInr?.coerceIn(0L, 50000000L),
                    "agreementStatus" to AgreementStatus.DRAFT.wireValue,
                    "consentDeclared" to true,
                    "participantUids" to participants,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("enquiries").document(enquiryId).set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_INSERT_ENQUIRY",
                category = "ENQUIRY",
                targetId = enquiryId,
                details = "Super Admin created matter '$cleanSubj' (${client.displayName} -> ${advocate.fullName})."
            )
            Result.success(enquiryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateEnquiry(
        enquiry: LegalEnquiry,
        subject: String,
        practiceArea: String,
        description: String,
        state: String,
        district: String,
        courtName: String?,
        status: EnquiryStatus,
        milestoneSummary: String?,
        feeEstimateInr: Long?,
        advocateResponse: String?
    ): Result<Unit> {
        val path = "enquiries/${enquiry.id}"
        return try {
            requireUserId()
            require(subject.trim().length >= 3) { "Subject must be at least 3 characters." }
            require(description.trim().isNotEmpty()) { "Description is required." }
            val updates = LinkedHashMap<String, Any>()
            updates["subject"] = subject.trim().take(180)
            updates["practiceArea"] = practiceArea.trim().let { if (it.length >= 2) it else enquiry.practiceArea.ifBlank { "Civil" } }.take(80)
            updates["description"] = description.trim().take(2500)
            updates["state"] = state.trim().let { if (it.length >= 2) it else enquiry.state.ifBlank { "Gujarat" } }.take(80)
            updates["district"] = district.trim().let { if (it.length >= 2) it else enquiry.district.ifBlank { "Surat" } }.take(80)
            courtName?.trim()?.takeIf { it.isNotBlank() }?.let { updates["courtName"] = it.take(150) }
            updates["status"] = status.wireValue
            milestoneSummary?.trim()?.takeIf { it.isNotBlank() }?.let { updates["milestoneSummary"] = it.take(800) }
            feeEstimateInr?.let { updates["feeEstimateInr"] = it.coerceIn(0L, 50000000L) }
            advocateResponse?.trim()?.takeIf { it.isNotBlank() }?.let { updates["advocateResponse"] = it.take(1500) }
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("enquiries").document(enquiry.id).update(updates).await()
            val prevStatus = EnquiryStatus.fromWire(enquiry.status)
            if ((status == EnquiryStatus.COMPLETED || status == EnquiryStatus.CLOSED) && status != prevStatus) {
                val closeHeadline = "Matter ${status.label} by Admin: ${subject.trim().take(60)}"
                val closeIntro = "Super Admin marked matter '${subject.trim()}' as ${status.label}. Chat and document uploads are now archived in read-only mode."
                queueTransactionalEmail(
                    eventType = EmailEventType.MATTER_COMPLETED_CLOSED,
                    recipientUid = enquiry.clientId,
                    recipientName = enquiry.clientName,
                    recipientRole = "CLIENT",
                    headline = closeHeadline,
                    introLine = closeIntro,
                    details = listOf("Matter" to subject.trim(), "Status" to status.label),
                    referenceId = enquiry.id
                )
                queueTransactionalEmail(
                    eventType = EmailEventType.MATTER_COMPLETED_CLOSED,
                    recipientUid = enquiry.advocateId,
                    recipientName = enquiry.advocateName,
                    recipientRole = "ADVOCATE",
                    headline = closeHeadline,
                    introLine = closeIntro,
                    details = listOf("Matter" to subject.trim(), "Status" to status.label),
                    referenceId = enquiry.id
                )
            }
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_UPDATE_ENQUIRY",
                category = "ENQUIRY",
                targetId = enquiry.id,
                details = "Super Admin updated matter '${subject.trim().take(80)}' (Status: ${status.label})."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteEnquiry(enquiryId: String, subject: String): Result<Unit> {
        val path = "enquiries/$enquiryId"
        return try {
            requireUserId()
            val milestonesSnap = db.collection("enquiries").document(enquiryId)
                .collection("milestones").get().await()
            deleteDocumentRefsInChunks(milestonesSnap.documents.map { it.reference })
            db.collection("enquiries").document(enquiryId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETE_ENQUIRY",
                category = "ENQUIRY",
                severity = "WARNING",
                targetId = enquiryId,
                details = "Super Admin deleted matter '$subject' ($enquiryId) and ${milestonesSnap.size()} milestones."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminInsertPayment(
        enquiry: LegalEnquiry,
        baseAmountInr: Long,
        description: String,
        applyGst18: Boolean,
        status: PaymentStatus
    ): Result<String> {
        val paymentId = "pay_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "payments/$paymentId"
        return try {
            val uid = requireUserId()
            require(baseAmountInr in 1L..50000000L) { "Amount must be between ₹1 and ₹5,00,00,000." }
            require(description.trim().length >= 3) { "Description must be at least 3 characters." }
            val gst = SecurityEngine.computeGstBreakdown(baseAmountInr, applyGst18)
            val initialRefunded = if (status == PaymentStatus.REFUNDED) gst.totalAmountInr else 0L
            val invNum = "INV-${(100000..999999).random()}"
            val initialHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = paymentId,
                enquiryId = enquiry.id,
                milestoneId = null,
                totalAmountInr = gst.totalAmountInr,
                refundedAmountInr = initialRefunded,
                status = status.wireValue,
                actorUid = uid,
                previousHash = "GENESIS"
            )
            val payload = sanitizeMap(
                mapOf(
                    "enquiryId" to enquiry.id,
                    "clientId" to enquiry.clientId,
                    "clientName" to enquiry.clientName,
                    "advocateId" to enquiry.advocateId,
                    "advocateName" to enquiry.advocateName,
                    "invoiceNumber" to invNum,
                    "amountInr" to gst.totalAmountInr,
                    "baseAmountInr" to gst.baseAmountInr,
                    "gstRatePercent" to gst.gstRatePercent,
                    "gstAmountInr" to gst.gstAmountInr,
                    "totalAmountInr" to gst.totalAmountInr,
                    "refundedAmountInr" to initialRefunded,
                    "direction" to if (initialRefunded > 0L) "ADVOCATE_TO_CLIENT" else "CLIENT_TO_ADVOCATE",
                    "description" to description.trim().take(500),
                    "status" to status.wireValue,
                    "sandboxMode" to true,
                    "ledgerHash" to initialHash,
                    "previousLedgerHash" to "GENESIS",
                    "lastActorUid" to uid,
                    "escrowFundedAt" to if (status in listOf(PaymentStatus.ESCROW_FUNDED, PaymentStatus.RELEASED, PaymentStatus.PAID)) FieldValue.serverTimestamp() else null,
                    "releasedAt" to if (status == PaymentStatus.RELEASED) FieldValue.serverTimestamp() else null,
                    "participantUids" to listOf(enquiry.clientId, enquiry.advocateId).distinct(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("payments").document(paymentId).set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_INSERT_PAYMENT",
                category = "PAYMENT",
                targetId = paymentId,
                details = "Super Admin created invoice $invNum (₹${gst.totalAmountInr}, ${status.label}) for ${enquiry.subject}."
            )
            Result.success(paymentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdatePayment(
        payment: PaymentRecord,
        description: String,
        baseAmountInr: Long,
        applyGst18: Boolean,
        status: PaymentStatus,
        paymentReference: String?,
        adminResolutionNote: String?
    ): Result<Unit> {
        val path = "payments/${payment.id}"
        return try {
            val uid = requireUserId()
            require(baseAmountInr in 1L..50000000L) { "Amount must be between ₹1 and ₹5,00,00,000." }
            require(description.trim().length >= 3) { "Description must be at least 3 characters." }
            val gst = SecurityEngine.computeGstBreakdown(baseAmountInr, applyGst18)
            val safeRefunded = when (status) {
                PaymentStatus.REFUNDED -> gst.totalAmountInr
                else -> payment.effectiveRefundedInr.coerceAtMost(gst.totalAmountInr)
            }
            val prevHash = payment.ledgerHash ?: "GENESIS"
            val nextHash = SecurityEngine.computePaymentLedgerHash(
                paymentId = payment.id,
                enquiryId = payment.enquiryId,
                milestoneId = payment.milestoneId,
                totalAmountInr = gst.totalAmountInr,
                refundedAmountInr = safeRefunded,
                status = status.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )
            val updates = LinkedHashMap<String, Any>()
            updates["description"] = description.trim().take(500)
            updates["amountInr"] = gst.totalAmountInr
            updates["baseAmountInr"] = gst.baseAmountInr
            updates["gstRatePercent"] = gst.gstRatePercent
            updates["gstAmountInr"] = gst.gstAmountInr
            updates["totalAmountInr"] = gst.totalAmountInr
            if (safeRefunded != payment.effectiveRefundedInr) {
                updates["refundedAmountInr"] = safeRefunded
            }
            updates["status"] = status.wireValue
            paymentReference?.trim()?.takeIf { it.isNotBlank() }?.let { updates["paymentReference"] = it.take(120) }
            adminResolutionNote?.trim()?.takeIf { it.isNotBlank() }?.let { updates["adminResolutionNote"] = it.take(600) }
            if (status == PaymentStatus.ESCROW_FUNDED && payment.escrowFundedAt == null) {
                updates["escrowFundedAt"] = FieldValue.serverTimestamp()
            }
            if (status == PaymentStatus.RELEASED && payment.releasedAt == null) {
                updates["releasedAt"] = FieldValue.serverTimestamp()
            }
            if (status == PaymentStatus.REFUNDED && payment.refundedAt == null) {
                updates["refundedAt"] = FieldValue.serverTimestamp()
            }
            updates["previousLedgerHash"] = prevHash
            updates["ledgerHash"] = nextHash
            updates["lastActorUid"] = uid
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("payments").document(payment.id).update(updates).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_UPDATE_PAYMENT",
                category = "PAYMENT",
                targetId = payment.id,
                details = "Super Admin updated payment ${payment.invoiceNumber} -> ₹${gst.totalAmountInr}, ${status.label}."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeletePayment(paymentId: String, invoiceNumber: String): Result<Unit> {
        val path = "payments/$paymentId"
        return try {
            requireUserId()
            db.collection("payments").document(paymentId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETE_PAYMENT",
                category = "PAYMENT",
                severity = "WARNING",
                targetId = paymentId,
                details = "Super Admin deleted payment record $invoiceNumber ($paymentId)."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteWithdrawal(withdrawalId: String, advocateName: String, amountInr: Long): Result<Unit> {
        val path = "withdrawals/$withdrawalId"
        return try {
            requireUserId()
            db.collection("withdrawals").document(withdrawalId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETE_WITHDRAWAL",
                category = "PAYMENT",
                severity = "WARNING",
                targetId = withdrawalId,
                details = "Super Admin deleted withdrawal record ₹$amountInr for $advocateName ($withdrawalId)."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteComplaint(complaintId: String): Result<Unit> {
        val path = "complaints/$complaintId"
        return try {
            requireUserId()
            db.collection("complaints").document(complaintId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETE_COMPLAINT",
                category = "COMPLAINT",
                severity = "WARNING",
                targetId = complaintId,
                details = "Super Admin deleted complaint/grievance ticket $complaintId."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteReview(reviewId: String): Result<Unit> {
        val path = "reviews/$reviewId"
        return try {
            requireUserId()
            db.collection("reviews").document(reviewId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETE_REVIEW",
                category = "ENQUIRY",
                severity = "WARNING",
                targetId = reviewId,
                details = "Super Admin deleted advocate review $reviewId."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== SUPER ADMIN DYNAMIC DB TRUNCATE (ALWAYS PRESERVES USERS) ====================

    private suspend fun deleteDocumentRefsInChunks(refs: List<com.google.firebase.firestore.DocumentReference>) {
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref -> batch.delete(ref) }
            batch.commit().await()
        }
    }

    suspend fun adminFetchTableCounts(): Result<Pair<Int, Map<AdminDatabaseTable, Int>>> {
        return try {
            requireUserId()
            val usersCount = db.collection("users").get().await().size()
            val counts = LinkedHashMap<AdminDatabaseTable, Int>()
            AdminDatabaseTable.entries.forEach { table ->
                val count = try {
                    db.collection(table.collectionName).get().await().size()
                } catch (_: Exception) {
                    0
                }
                counts[table] = count
            }
            Result.success(usersCount to counts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "admin_table_counts")
            Result.failure(e)
        }
    }

    suspend fun adminTruncateSelectedTables(
        selectedTables: Set<AdminDatabaseTable>
    ): Result<Map<AdminDatabaseTable, Int>> {
        if (selectedTables.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one database table to clear."))
        }
        return try {
            requireUserId()
            val deletedSummary = LinkedHashMap<AdminDatabaseTable, Int>()

            // Strictly iterate only over AdminDatabaseTable enum values; 'users', 'admins', and 'platform_config' are NEVER touched.
            for (table in selectedTables) {
                val snap = db.collection(table.collectionName).get().await()
                val parentRefs = snap.documents.map { it.reference }

                if (table == AdminDatabaseTable.ADVOCATES) {
                    for (doc in snap.documents) {
                        val vSnap = doc.reference.collection("verification_docs").get().await()
                        if (!vSnap.isEmpty) {
                            deleteDocumentRefsInChunks(vSnap.documents.map { it.reference })
                        }
                    }
                } else if (table == AdminDatabaseTable.ENQUIRIES) {
                    for (doc in snap.documents) {
                        val mSnap = doc.reference.collection("milestones").get().await()
                        if (!mSnap.isEmpty) {
                            deleteDocumentRefsInChunks(mSnap.documents.map { it.reference })
                        }
                    }
                } else if (table == AdminDatabaseTable.DISPUTES) {
                    for (doc in snap.documents) {
                        val eSnap = doc.reference.collection("entries").get().await()
                        if (!eSnap.isEmpty) {
                            deleteDocumentRefsInChunks(eSnap.documents.map { it.reference })
                        }
                    }
                }

                if (parentRefs.isNotEmpty()) {
                    deleteDocumentRefsInChunks(parentRefs)
                }
                deletedSummary[table] = parentRefs.size
            }

            val totalDeleted = deletedSummary.values.sum()
            val tableSummaryText = deletedSummary.entries.joinToString(", ") { "${it.key.collectionName}=${it.value}" }
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DB_TRUNCATE",
                category = "SECURITY",
                severity = "HIGH",
                targetId = "database",
                details = "Super Admin truncated ${selectedTables.size} table(s) ($totalDeleted docs removed: $tableSummaryText). Users table preserved intact."
            )
            Result.success(deletedSummary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "admin_truncate")
            Result.failure(e)
        }
    }

    // ==================== ADMIN ENTERPRISE BACKUP, SCHEDULE & RECOVERY ====================

    fun observeBackupSchedule(): Flow<BackupScheduleConfig> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(BackupScheduleConfig())
            return@flow
        }
        emitAll(
            db.collection("platform_config").document("backup_schedule")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(BackupScheduleConfig::class.java) ?: BackupScheduleConfig()
                    else BackupScheduleConfig()
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(BackupScheduleConfig())
                }
        )
    }

    fun observeBackupSnapshots(): Flow<List<BackupSnapshotRecord>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("backup_snapshots")
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toObject(BackupSnapshotRecord::class.java) }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
        )
    }

    suspend fun adminSaveBackupSchedule(config: BackupScheduleConfig): Result<Unit> {
        val path = "platform_config/backup_schedule"
        return try {
            requireUserId()
            val freq = BackupFrequency.fromWire(config.frequency)
            val safeTables = config.includedTables
                .filter { BackupTableOption.fromCollectionName(it) != null }
                .ifEmpty { BackupTableOption.entries.map { it.collectionName } }
            val nextMillis = if (config.enabled && freq != BackupFrequency.MANUAL_ONLY) {
                BackupEngine.computeNextScheduledTimeMillis(
                    frequency = freq,
                    hour24 = config.scheduledHour24.toInt(),
                    minute = config.scheduledMinute.toInt()
                )
            } else 0L

            val payload = sanitizeMap(
                mapOf(
                    "enabled" to config.enabled,
                    "frequency" to freq.wireValue,
                    "scheduledHour24" to config.scheduledHour24.coerceIn(0L, 23L),
                    "scheduledMinute" to config.scheduledMinute.coerceIn(0L, 59L),
                    "retentionCount" to config.retentionCount.coerceIn(1L, 30L),
                    "includedTables" to safeTables,
                    "autoBackupBeforeReset" to config.autoBackupBeforeReset,
                    "autoSaveLocalCopy" to config.autoSaveLocalCopy,
                    "lastRunAt" to config.lastRunAt,
                    "nextScheduledAtMillis" to nextMillis,
                    "lastBackupId" to config.lastBackupId?.take(128),
                    "lastStatus" to config.lastStatus.ifBlank { "CONFIGURED" }.take(40),
                    "updatedBy" to currentUserEmail().take(150),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("platform_config").document("backup_schedule").set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "BACKUP_SCHEDULE_UPDATED",
                category = "SECURITY",
                severity = "INFO",
                targetId = "backup_schedule",
                details = "Backup schedule saved: enabled=${config.enabled}, freq=${freq.wireValue}, time=${String.format("%02d:%02d", config.scheduledHour24, config.scheduledMinute)}, retention=${config.retentionCount}, tables=${safeTables.size}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Captures a full or selective database backup across allowed admin collections.
     * BSA s.132 Compliance: NEVER reads enquiries/{id}/messages or enquiries/{id}/documents.
     * Returns Pair(savedSnapshotRecord, exportReadyJsonString).
     */
    suspend fun adminCreateBackup(
        context: Context,
        selectedTables: Set<BackupTableOption>,
        label: String,
        backupType: BackupType,
        saveLocalCopy: Boolean,
        encryptionPassphrase: String? = null,
        retentionCount: Int = 7
    ): Result<Pair<BackupSnapshotRecord, String>> {
        if (selectedTables.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one table to back up."))
        }
        val backupId = "bkp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "backup_snapshots/$backupId"
        return try {
            val uid = requireUserId()
            val email = currentUserEmail()

            val collectionsData = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            val verifDocsByAdv = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            val milestonesByEnq = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            val disputeEntriesByDisp = linkedMapOf<String, Map<String, Map<String, Any?>>>()
            val countParts = mutableListOf<String>()
            var totalRecords = 0L

            for (table in selectedTables.sortedBy { it.ordinal }) {
                val snap = db.collection(table.collectionName).get().await()
                val docsMap = linkedMapOf<String, Map<String, Any?>>()
                for (doc in snap.documents) {
                    val data = doc.data ?: continue
                    docsMap[doc.id] = data
                    totalRecords++

                    if (table == BackupTableOption.ADVOCATES) {
                        val vSnap = doc.reference.collection("verification_docs").get().await()
                        if (!vSnap.isEmpty) {
                            val vMap = linkedMapOf<String, Map<String, Any?>>()
                            for (vDoc in vSnap.documents) {
                                vDoc.data?.let {
                                    vMap[vDoc.id] = it
                                    totalRecords++
                                }
                            }
                            if (vMap.isNotEmpty()) verifDocsByAdv[doc.id] = vMap
                        }
                    } else if (table == BackupTableOption.ENQUIRIES) {
                        val mSnap = doc.reference.collection("milestones").get().await()
                        if (!mSnap.isEmpty) {
                            val mMap = linkedMapOf<String, Map<String, Any?>>()
                            for (mDoc in mSnap.documents) {
                                mDoc.data?.let {
                                    mMap[mDoc.id] = it
                                    totalRecords++
                                }
                            }
                            if (mMap.isNotEmpty()) milestonesByEnq[doc.id] = mMap
                        }
                    } else if (table == BackupTableOption.DISPUTES) {
                        val eSnap = doc.reference.collection("entries").get().await()
                        if (!eSnap.isEmpty) {
                            val eMap = linkedMapOf<String, Map<String, Any?>>()
                            for (eDoc in eSnap.documents) {
                                eDoc.data?.let {
                                    eMap[eDoc.id] = it
                                    totalRecords++
                                }
                            }
                            if (eMap.isNotEmpty()) disputeEntriesByDisp[doc.id] = eMap
                        }
                    }
                }
                collectionsData[table.collectionName] = docsMap
                countParts.add("${table.collectionName}:${docsMap.size}")
            }

            val cleanLabel = label.trim().ifBlank { "${backupType.label} (${selectedTables.size} tables)" }.take(120)
            val includedNames = selectedTables.map { it.collectionName }
            val (plainJson, checksumSha256) = BackupEngine.buildBackupArchiveJson(
                label = cleanLabel,
                backupType = backupType.wireValue,
                createdByEmail = email,
                includedTables = includedNames,
                collections = collectionsData,
                verificationDocsByAdvocate = verifDocsByAdv,
                milestonesByEnquiry = milestonesByEnq,
                disputeEntriesByDispute = disputeEntriesByDisp
            )

            val useEncryption = !encryptionPassphrase.isNullOrBlank()
            val finalExportPayload = if (useEncryption) {
                BackupEngine.encryptBackupPayload(plainJson, encryptionPassphrase!!.trim())
            } else {
                plainJson
            }

            val payloadBytes = finalExportPayload.toByteArray(Charsets.UTF_8).size.toLong()
            val localFileName = if (saveLocalCopy) {
                val fName = BackupEngine.generateBackupFileName(cleanLabel, useEncryption)
                BackupEngine.saveLocalBackupFile(context, fName, finalExportPayload).getOrNull()?.name
            } else null

            if (saveLocalCopy) {
                BackupEngine.pruneLocalBackups(context, retentionCount)
            }

            // Store inline payload in Firestore when under 680 KB so cloud snapshots support 1-tap restore
            val cloudInlinePayload = if (finalExportPayload.length <= 680_000) finalExportPayload else null
            val storageMode = when {
                cloudInlinePayload != null && localFileName != null -> "CLOUD_AND_LOCAL"
                cloudInlinePayload != null -> "CLOUD_ONLY"
                else -> "LOCAL_ONLY"
            }
            val encryptionFormat = if (useEncryption) "AES256_GCM_V1" else "JSON_SHA256_V1"
            val summaryStr = countParts.joinToString(" • ").take(600)
            val notesStr = if (cloudInlinePayload == null) {
                "Archive exceeded 680 KB cloud inline limit; stored in local rolling vault & ready for SAF file export."
            } else if (useEncryption) {
                "AES-256-GCM encrypted snapshot. Passphrase required to restore."
            } else {
                "SHA-256 verified cloud + local recovery snapshot."
            }

            val snapshotPayload = sanitizeMap(
                mapOf(
                    "label" to cleanLabel,
                    "backupType" to backupType.wireValue,
                    "storageMode" to storageMode,
                    "includedTables" to includedNames,
                    "totalRecords" to totalRecords,
                    "tableCountsSummary" to summaryStr,
                    "payloadSizeBytes" to payloadBytes,
                    "checksumSha256" to checksumSha256,
                    "encryptionFormat" to encryptionFormat,
                    "payloadJson" to cloudInlinePayload,
                    "localFileName" to localFileName,
                    "createdByUid" to uid,
                    "createdByEmail" to email.take(150),
                    "status" to "COMPLETED",
                    "notes" to notesStr,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("backup_snapshots").document(backupId).set(snapshotPayload).await()

            // Update schedule lastRunAt / nextScheduledAtMillis if schedule doc exists
            runCatching {
                val schedRef = db.collection("platform_config").document("backup_schedule")
                val schedSnap = schedRef.get().await()
                val cur = if (schedSnap.exists()) {
                    schedSnap.toObject(BackupScheduleConfig::class.java) ?: BackupScheduleConfig()
                } else {
                    BackupScheduleConfig()
                }
                val freq = BackupFrequency.fromWire(cur.frequency)
                val nextMs = if (cur.enabled && freq != BackupFrequency.MANUAL_ONLY) {
                    BackupEngine.computeNextScheduledTimeMillis(freq, cur.scheduledHour24.toInt(), cur.scheduledMinute.toInt())
                } else 0L
                val schedUpdate = sanitizeMap(
                    mapOf(
                        "enabled" to cur.enabled,
                        "frequency" to cur.frequency,
                        "scheduledHour24" to cur.scheduledHour24,
                        "scheduledMinute" to cur.scheduledMinute,
                        "retentionCount" to cur.retentionCount.coerceIn(1L, 30L),
                        "includedTables" to cur.includedTables.ifEmpty { includedNames },
                        "autoBackupBeforeReset" to cur.autoBackupBeforeReset,
                        "autoSaveLocalCopy" to cur.autoSaveLocalCopy,
                        "lastRunAt" to FieldValue.serverTimestamp(),
                        "nextScheduledAtMillis" to nextMs,
                        "lastBackupId" to backupId,
                        "lastStatus" to "SUCCESS_${totalRecords}_RECS".take(40),
                        "updatedBy" to email.take(150),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                schedRef.set(schedUpdate).await()
            }

            // Enforce retention policy on cloud snapshots (prune oldest beyond retentionCount)
            runCatching {
                val allSnaps = db.collection("backup_snapshots").get().await().documents
                    .sortedByDescending { it.getTimestamp("createdAt")?.seconds ?: Long.MAX_VALUE }
                val keepLimit = retentionCount.coerceIn(1, 30)
                if (allSnaps.size > keepLimit) {
                    val toDelete = allSnaps.drop(keepLimit).map { it.reference }
                    deleteDocumentRefsInChunks(toDelete)
                }
            }

            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_BACKUP_CREATED",
                category = "SECURITY",
                severity = "INFO",
                targetId = backupId,
                details = "Created ${backupType.label} '$cleanLabel' ($totalRecords records, ${BackupEngine.formatByteSize(payloadBytes)}, SHA-256 ${SecurityEngine.shortHash(checksumSha256)})"
            )

            val createdRecord = BackupSnapshotRecord(
                id = backupId,
                label = cleanLabel,
                backupType = backupType.wireValue,
                storageMode = storageMode,
                includedTables = includedNames,
                totalRecords = totalRecords,
                tableCountsSummary = summaryStr,
                payloadSizeBytes = payloadBytes,
                checksumSha256 = checksumSha256,
                encryptionFormat = encryptionFormat,
                payloadJson = cloudInlinePayload,
                localFileName = localFileName,
                createdByUid = uid,
                createdByEmail = email,
                status = "COMPLETED",
                notes = notesStr,
                createdAt = Timestamp.now()
            )
            Result.success(createdRecord to finalExportPayload)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminVerifyBackupSnapshot(
        snapshot: BackupSnapshotRecord,
        rawJsonOverride: String? = null,
        passphrase: String? = null
    ): Result<Boolean> {
        val path = "backup_snapshots/${snapshot.id}"
        return try {
            requireUserId()
            val sourceJson = rawJsonOverride ?: snapshot.payloadJson
                ?: return Result.failure(IllegalStateException("Snapshot payload is not inline in cloud. Load the local or exported file to verify."))
            val parsed = BackupEngine.parseAndVerifyBackupArchive(sourceJson, passphrase).getOrThrow()
            val matchesRecorded = parsed.checksumVerified &&
                parsed.checksumSha256.equals(snapshot.checksumSha256, ignoreCase = true)

            if (snapshot.id.isNotBlank()) {
                db.collection("backup_snapshots").document(snapshot.id).update(
                    mapOf(
                        "status" to if (matchesRecorded) "VERIFIED" else "FAILED",
                        "notes" to if (matchesRecorded) {
                            "SHA-256 checksum independently verified (${parsed.totalRecords} records intact)."
                        } else {
                            "Integrity check failed: checksum mismatch detected."
                        }
                    )
                ).await()
            }
            Result.success(matchesRecorded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Safely restores selected collections from a verified JSON or AES-256-GCM backup archive.
     * Cryptographically verifies SHA-256 BEFORE writing any document to Firestore.
     */
    suspend fun adminRestoreFromBackupJson(
        rawJson: String,
        passphrase: String? = null,
        selectedTables: Set<BackupTableOption> = BackupTableOption.entries.toSet(),
        snapshotIdToMark: String? = null
    ): Result<Map<String, Int>> {
        if (selectedTables.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one table to restore."))
        }
        return try {
            requireUserId()
            val parsed = BackupEngine.parseAndVerifyBackupArchive(rawJson, passphrase).getOrThrow()
            if (!parsed.checksumVerified) {
                return Result.failure(IllegalStateException("Backup integrity verification FAILED (SHA-256 mismatch). Restore aborted to protect database."))
            }

            val allowedNames = selectedTables.map { it.collectionName }.toSet()
            val restoredCounts = linkedMapOf<String, Int>()
            val pendingWrites = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            // Restore in dependency-safe order (users -> advocates -> enquiries -> rest)
            val orderedTables = BackupTableOption.entries.filter { it.collectionName in allowedNames }
            for (table in orderedTables) {
                val colName = table.collectionName
                val docs = parsed.collections[colName].orEmpty()
                if (docs.isEmpty()) continue

                // Immutable audit_logs & consents only restore missing documents (never overwrite existing)
                val existingIds: Set<String> = if (colName == "audit_logs" || colName == "consents") {
                    db.collection(colName).get().await().documents.map { it.id }.toSet()
                } else emptySet()

                var countForCol = 0
                for ((docId, rawData) in docs) {
                    if (colName == "platform_config" && docId != "compliance" && docId != "backup_schedule") continue
                    if (docId in existingIds) continue
                    val clean = sanitizeMap(rawData)
                    if (clean.isEmpty()) continue
                    pendingWrites.add(db.collection(colName).document(docId) to clean)
                    countForCol++
                }
                restoredCounts[colName] = countForCol

                if (table == BackupTableOption.ADVOCATES) {
                    var subCount = 0
                    for ((advId, vDocs) in parsed.verificationDocsByAdvocate) {
                        for ((vId, rawData) in vDocs) {
                            val clean = sanitizeMap(rawData)
                            if (clean.isNotEmpty()) {
                                pendingWrites.add(
                                    db.collection("advocates").document(advId)
                                        .collection("verification_docs").document(vId) to clean
                                )
                                subCount++
                            }
                        }
                    }
                    if (subCount > 0) restoredCounts["verification_docs"] = subCount
                } else if (table == BackupTableOption.ENQUIRIES) {
                    var subCount = 0
                    for ((enqId, mDocs) in parsed.milestonesByEnquiry) {
                        for ((mId, rawData) in mDocs) {
                            val clean = sanitizeMap(rawData)
                            if (clean.isNotEmpty()) {
                                pendingWrites.add(
                                    db.collection("enquiries").document(enqId)
                                        .collection("milestones").document(mId) to clean
                                )
                                subCount++
                            }
                        }
                    }
                    if (subCount > 0) restoredCounts["milestones"] = subCount
                } else if (table == BackupTableOption.DISPUTES) {
                    var subCount = 0
                    for ((dispId, eDocs) in parsed.disputeEntriesByDispute) {
                        for ((eId, rawData) in eDocs) {
                            val clean = sanitizeMap(rawData)
                            if (clean.isNotEmpty()) {
                                pendingWrites.add(
                                    db.collection("disputes").document(dispId)
                                        .collection("entries").document(eId) to clean
                                )
                                subCount++
                            }
                        }
                    }
                    if (subCount > 0) restoredCounts["dispute_entries"] = subCount
                }
            }

            // Execute chunked batch writes (max 400 per Firestore batch)
            for (chunk in pendingWrites.chunked(400)) {
                val batch = db.batch()
                for ((ref, data) in chunk) {
                    batch.set(ref, data)
                }
                batch.commit().await()
            }

            if (!snapshotIdToMark.isNullOrBlank()) {
                runCatching {
                    db.collection("backup_snapshots").document(snapshotIdToMark).update(
                        mapOf(
                            "status" to "RESTORED",
                            "notes" to "Restored ${pendingWrites.size} record(s) across ${restoredCounts.size} table(s) by ${currentUserEmail()}."
                        )
                    ).await()
                }
            }

            val summary = restoredCounts.entries.joinToString(", ") { "${it.key}=${it.value}" }
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_BACKUP_RESTORED",
                category = "SECURITY",
                severity = "HIGH",
                targetId = snapshotIdToMark ?: "imported_backup",
                details = "Restored ${pendingWrites.size} records from '${parsed.label}' (SHA-256 ${SecurityEngine.shortHash(parsed.checksumSha256)}): $summary"
            )
            Result.success(restoredCounts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admin_restore")
            Result.failure(e)
        }
    }

    suspend fun adminDeleteBackupSnapshot(backupId: String): Result<Unit> {
        val path = "backup_snapshots/$backupId"
        return try {
            requireUserId()
            db.collection("backup_snapshots").document(backupId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_BACKUP_DELETED",
                category = "SECURITY",
                severity = "INFO",
                targetId = backupId,
                details = "Super Admin deleted cloud backup snapshot $backupId"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== 4-STAGE PRIVILEGE-SAFE ESCROW DISPUTE CENTER ====================

    fun observeMyDisputes(userId: String): Flow<List<EscrowDispute>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("disputes")
                .whereArrayContains("participantUids", userId)
                .limit(StorageScaleHelper.DISPUTES_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toObject(EscrowDispute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, "disputes")
        )
    }

    fun observeAllDisputesForAdmin(): Flow<List<EscrowDispute>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("disputes")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toObject(EscrowDispute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "disputes")
        )
    }

    fun observeDisputeEntries(disputeId: String, isAdmin: Boolean): Flow<List<DisputeEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (disputeId.isBlank() || uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = (if (isAdmin) {
            db.collection("disputes").document(disputeId).collection("entries")
        } else {
            db.collection("disputes").document(disputeId).collection("entries")
                .whereArrayContains("participantUids", uid)
        }).limit(StorageScaleHelper.DISPUTE_ENTRIES_LIMIT)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.documents
                        .mapNotNull { it.toObject(DisputeEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "disputes/$disputeId/entries")
        )
    }

    private suspend fun appendDisputeEntryInternal(
        disputeId: String,
        participantUids: List<String>,
        authorUid: String,
        authorName: String,
        authorRole: String,
        entryType: String,
        title: String,
        body: String,
        evidenceCategory: String? = null,
        referenceCode: String? = null,
        proposedClientRefundInr: Long? = null,
        proposedAdvocateReleaseInr: Long? = null,
        privilegeRedactionConfirmed: Boolean = true
    ) {
        val entryId = "ent_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val hash = SecurityEngine.sha256Hex(
            "DISPUTE_ENTRY|$disputeId|$entryId|$authorUid|$entryType|$title|${proposedClientRefundInr ?: -1}"
        )
        val payload = sanitizeMap(
            mapOf(
                "disputeId" to disputeId,
                "authorUid" to authorUid,
                "authorName" to authorName.trim().ifBlank { "Participant" }.take(120),
                "authorRole" to authorRole,
                "entryType" to entryType,
                "evidenceCategory" to evidenceCategory,
                "title" to title.trim().take(160),
                "body" to body.trim().take(2000),
                "referenceCode" to referenceCode?.trim()?.takeIf { it.isNotBlank() }?.take(120),
                "proposedClientRefundInr" to proposedClientRefundInr,
                "proposedAdvocateReleaseInr" to proposedAdvocateReleaseInr,
                "privilegeRedactionConfirmed" to privilegeRedactionConfirmed,
                "participantUids" to participantUids,
                "entryHash" to hash,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        db.collection("disputes").document(disputeId)
            .collection("entries").document(entryId)
            .set(payload).await()
    }

    suspend fun openEscrowDispute(
        payment: PaymentRecord,
        reasonCategory: DisputeReasonCategory,
        issueSummary: String,
        proposedClientRefundInr: Long,
        filerName: String,
        filerRole: String
    ): Result<String> {
        val cleanSummary = issueSummary.trim()
        if (cleanSummary.length < 15) {
            return Result.failure(IllegalArgumentException("Please describe the escrow dispute clearly (at least 15 characters)."))
        }
        val total = payment.effectiveTotalInr
        if (total <= 0L) {
            return Result.failure(IllegalArgumentException("Only funded escrow payments with a positive balance can be disputed."))
        }
        val safeRole = if (filerRole == "ADVOCATE") "ADVOCATE" else "CLIENT"
        val (clampedRefund, clampedRelease) = DisputeEngine.computeSplit(total, proposedClientRefundInr)
        val disputeId = "dsp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "disputes/$disputeId"
        return try {
            val uid = requireUserId()
            if (uid != payment.clientId && uid != payment.advocateId) {
                return Result.failure(IllegalAccessException("Only the matter's Client or Advocate can open an escrow dispute."))
            }
            val nowMs = System.currentTimeMillis()
            val responseDeadline = nowMs + DisputeEngine.STAGE_1_RESPONSE_MILLIS
            val caseNumber = DisputeEngine.generateCaseNumber()
            val participants = listOf(payment.clientId, payment.advocateId).distinct()
            val sealHash = DisputeEngine.computeDisputeSealHash(
                disputeId = disputeId,
                paymentId = payment.id,
                stage = DisputeStage.STAGE_1_FILED.wireValue,
                clientRefundInr = clampedRefund,
                advocateReleaseInr = clampedRelease,
                actorUid = uid,
                previousHash = "GENESIS"
            )

            val resolvedTitle = (payment.milestoneTitle?.takeIf { it.isNotBlank() }
                ?: payment.description.takeIf { it.isNotBlank() }
                ?: "Legal Milestone Escrow").take(180)
            val payload = sanitizeMap(
                mapOf(
                    "caseNumber" to caseNumber,
                    "paymentId" to payment.id,
                    "enquiryId" to payment.enquiryId,
                    "milestoneId" to payment.milestoneId,
                    "matterTitle" to resolvedTitle,
                    "clientId" to payment.clientId,
                    "clientName" to payment.clientName.take(120),
                    "advocateId" to payment.advocateId,
                    "advocateName" to payment.advocateName.take(120),
                    "participantUids" to participants,
                    "filedByUid" to uid,
                    "filedByRole" to safeRole,
                    "filedByName" to filerName.trim().ifBlank { if (safeRole == "CLIENT") payment.clientName else payment.advocateName }.take(120),
                    "reasonCategory" to reasonCategory.wireValue,
                    "issueSummary" to cleanSummary.take(1500),
                    "stage" to DisputeStage.STAGE_1_FILED.wireValue,
                    "disputedTotalInr" to total,
                    "disputedBaseFeeInr" to payment.effectiveBaseInr,
                    "disputedGstInr" to payment.effectiveGstInr,
                    "proposedClientRefundInr" to clampedRefund,
                    "proposedAdvocateReleaseInr" to clampedRelease,
                    "lastOfferByUid" to uid,
                    "lastOfferByRole" to safeRole,
                    "lastOfferNote" to "Initial opening proposal at Stage 1 filing.",
                    "offerCount" to 1L,
                    "arbitrationFeeInr" to DisputeEngine.ARBITRATION_FEE_INR,
                    "responseDeadlineMillis" to responseDeadline,
                    "evidenceCutoffMillis" to 0L,
                    "coolingOffUntilMillis" to 0L,
                    "adjournmentUsed" to false,
                    "evidenceLocked" to false,
                    "chargebackHold" to false,
                    "privilegeRedactionConfirmed" to true,
                    "statutoryRightsPreserved" to true,
                    "finalClientRefundInr" to 0L,
                    "finalAdvocateReleaseInr" to 0L,
                    "ledgerHash" to sealHash,
                    "previousLedgerHash" to "GENESIS",
                    "sandboxMode" to (payment.sandboxMode ?: true),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("disputes").document(disputeId).set(payload).await()

            appendDisputeEntryInternal(
                disputeId = disputeId,
                participantUids = participants,
                authorUid = uid,
                authorName = filerName,
                authorRole = safeRole,
                entryType = "FILING",
                title = "Stage 1 Dispute Opened ($caseNumber • ${reasonCategory.label})",
                body = cleanSummary,
                proposedClientRefundInr = clampedRefund,
                proposedAdvocateReleaseInr = clampedRelease,
                privilegeRedactionConfirmed = true
            )

            // If Client opened the dispute on a funded payment, mirror DISPUTED status on /payments
            if (uid == payment.clientId && PaymentStatus.fromWire(payment.status) in listOf(PaymentStatus.ESCROW_FUNDED, PaymentStatus.PAID, PaymentStatus.REFUND_REQUESTED)) {
                runCatching {
                    clientUpdatePayment(
                        payment = payment,
                        newStatus = PaymentStatus.DISPUTED,
                        issueNote = "4-Stage Escrow Dispute $caseNumber: ${reasonCategory.label} — ${cleanSummary.take(180)}",
                        sendDisputeEmail = false
                    )
                }
            }

            val otherUid = if (uid == payment.clientId) payment.advocateId else payment.clientId
            val otherRole = if (uid == payment.clientId) "ADVOCATE" else "CLIENT"
            sendNotification(
                recipientId = otherUid,
                recipientRole = otherRole,
                category = NotificationCategory.DISPUTE,
                title = "Escrow Dispute Opened: $caseNumber",
                body = "$filerName opened Stage 1 dispute for $resolvedTitle (₹$total). Proposed split: Client ₹$clampedRefund / Advocate ₹$clampedRelease. You have 7 days to respond.",
                senderNameOverride = filerName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.DISPUTE,
                title = "New Escrow Dispute $caseNumber (₹$total)",
                body = "$filerName ($safeRole) filed a 4-stage escrow dispute on ${payment.invoiceNumber}. Stage 1-3 party resolution active (₹0 fee).",
                senderNameOverride = filerName,
                enquiryId = payment.enquiryId,
                paymentId = payment.id
            )
            recordAuditLog(
                actorRole = safeRole,
                action = "ESCROW_DISPUTE_OPENED",
                category = "PAYMENT",
                severity = "WARNING",
                targetId = disputeId,
                details = "Opened $caseNumber on payment ${payment.id} (₹$total). Proposed Client ₹$clampedRefund / Advocate ₹$clampedRelease. Seal ${SecurityEngine.shortHash(sealHash)}"
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
                recipientUid = otherUid,
                recipientName = if (otherUid == payment.advocateId) payment.advocateName else payment.clientName,
                recipientRole = otherRole,
                headline = "Escrow Dispute Opened: $caseNumber (Rs. $total)",
                introLine = "$filerName opened a Stage 1 escrow dispute on ${payment.invoiceNumber}. You have 7 days to respond or submit a counter-offer (Rs. 0 arbitration fee).",
                details = listOf(
                    "Case Number" to caseNumber,
                    "Invoice" to payment.invoiceNumber,
                    "Disputed Escrow" to "Rs. $total",
                    "Proposed Split" to "Client Rs. $clampedRefund / Advocate Rs. $clampedRelease",
                    "Stage" to DisputeStage.STAGE_1_FILED.label
                ),
                referenceId = disputeId
            )
            Result.success(disputeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDisputeCounterOffer(
        dispute: EscrowDispute,
        proposedClientRefundInr: Long,
        note: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val currentStage = DisputeStage.fromWire(dispute.stage)
        if (currentStage.isClosed || currentStage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
            return Result.failure(IllegalStateException("Counter-offers can only be submitted during Stages 1–3."))
        }
        val cleanNote = note.trim()
        if (cleanNote.length < 5) {
            return Result.failure(IllegalArgumentException("Please add a brief explanation for your proposed split (min 5 chars)."))
        }
        val path = "disputes/${dispute.id}"
        return try {
            val uid = requireUserId()
            val (clampedRefund, clampedRelease) = DisputeEngine.computeSplit(dispute.disputedTotalInr, proposedClientRefundInr)
            val nextStage = if (currentStage == DisputeStage.STAGE_1_FILED) DisputeStage.STAGE_2_NEGOTIATION else currentStage
            val prevHash = dispute.ledgerHash ?: "GENESIS"
            val nextHash = DisputeEngine.computeDisputeSealHash(
                disputeId = dispute.id,
                paymentId = dispute.paymentId,
                stage = nextStage.wireValue,
                clientRefundInr = clampedRefund,
                advocateReleaseInr = clampedRelease,
                actorUid = uid,
                previousHash = prevHash
            )
            db.collection("disputes").document(dispute.id).update(
                mapOf(
                    "stage" to nextStage.wireValue,
                    "proposedClientRefundInr" to clampedRefund,
                    "proposedAdvocateReleaseInr" to clampedRelease,
                    "lastOfferByUid" to uid,
                    "lastOfferByRole" to actorRole,
                    "lastOfferNote" to cleanNote.take(600),
                    "offerCount" to (dispute.offerCount + 1L),
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = actorName,
                authorRole = actorRole,
                entryType = "COUNTER_OFFER",
                title = "Settlement Proposal #${dispute.offerCount + 1L}: Client ₹$clampedRefund / Advocate ₹$clampedRelease",
                body = cleanNote,
                proposedClientRefundInr = clampedRefund,
                proposedAdvocateReleaseInr = clampedRelease,
                privilegeRedactionConfirmed = true
            )

            val otherUid = if (uid == dispute.clientId) dispute.advocateId else dispute.clientId
            val otherRole = if (uid == dispute.clientId) "ADVOCATE" else "CLIENT"
            sendNotification(
                recipientId = otherUid,
                recipientRole = otherRole,
                category = NotificationCategory.DISPUTE,
                title = "Counter-Offer on ${dispute.caseNumber}",
                body = "$actorName proposed Client Refund ₹$clampedRefund / Advocate Release ₹$clampedRelease. Review and accept or counter in Dispute Center.",
                senderNameOverride = actorName,
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
                recipientUid = otherUid,
                recipientName = if (otherUid == dispute.advocateId) dispute.advocateName else dispute.clientName,
                recipientRole = otherRole,
                headline = "Counter-Offer Proposal on ${dispute.caseNumber}",
                introLine = "$actorName submitted Settlement Proposal #${dispute.offerCount + 1L} on ${dispute.caseNumber}.",
                details = listOf(
                    "Case Number" to dispute.caseNumber,
                    "Proposed Split" to "Client Rs. $clampedRefund / Advocate Rs. $clampedRelease",
                    "Rationale" to cleanNote.take(200),
                    "Fee" to "Rs. 0 (BCI Rule 36)"
                ),
                referenceId = dispute.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDisputeEvidence(
        dispute: EscrowDispute,
        category: DisputeEvidenceCategory,
        title: String,
        body: String,
        referenceCode: String?,
        privilegeRedactionConfirmed: Boolean,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val currentStage = DisputeStage.fromWire(dispute.stage)
        if (currentStage.isClosed || dispute.evidenceLocked || currentStage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
            return Result.failure(IllegalStateException("Evidence Vault is locked at Stage 4 Review. No new evidence can be added."))
        }
        if (!privilegeRedactionConfirmed) {
            return Result.failure(IllegalArgumentException("You must confirm BSA 2023 s.132 privilege redaction before submitting evidence."))
        }
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.length < 4 || cleanBody.length < 10) {
            return Result.failure(IllegalArgumentException("Provide a clear title (min 4 chars) and redacted summary (min 10 chars)."))
        }
        val path = "disputes/${dispute.id}/entries"
        return try {
            val uid = requireUserId()
            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = actorName,
                authorRole = actorRole,
                entryType = "EVIDENCE",
                evidenceCategory = category.wireValue,
                title = cleanTitle,
                body = cleanBody,
                referenceCode = referenceCode,
                privilegeRedactionConfirmed = true
            )
            val otherUid = if (uid == dispute.clientId) dispute.advocateId else dispute.clientId
            val otherRole = if (uid == dispute.clientId) "ADVOCATE" else "CLIENT"
            sendNotification(
                recipientId = otherUid,
                recipientRole = otherRole,
                category = NotificationCategory.DISPUTE,
                title = "Redacted Evidence Added: ${dispute.caseNumber}",
                body = "$actorName submitted '${cleanTitle.take(80)}' (${category.label}) to the privilege-safe Dispute Evidence Vault.",
                senderNameOverride = actorName,
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestDisputeAdjournment(
        dispute: EscrowDispute,
        courtReason: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val currentStage = DisputeStage.fromWire(dispute.stage)
        if (currentStage.isClosed || currentStage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
            return Result.failure(IllegalStateException("Adjournment extension is only available during Stages 1–3."))
        }
        if (dispute.adjournmentUsed) {
            return Result.failure(IllegalStateException("The 1-time 3-day Court Engagement Adjournment has already been used on this dispute."))
        }
        val cleanReason = courtReason.trim()
        if (cleanReason.length < 8) {
            return Result.failure(IllegalArgumentException("Enter the court hearing/adjournment reason (min 8 chars)."))
        }
        val path = "disputes/${dispute.id}"
        return try {
            val uid = requireUserId()
            val nowMs = System.currentTimeMillis()
            val newResponseDeadline = maxOf(dispute.responseDeadlineMillis, nowMs) + DisputeEngine.COURT_ADJOURNMENT_MILLIS
            val newEvidenceCutoff = if (dispute.evidenceCutoffMillis > 0L) {
                maxOf(dispute.evidenceCutoffMillis, nowMs) + DisputeEngine.COURT_ADJOURNMENT_MILLIS
            } else 0L

            db.collection("disputes").document(dispute.id).update(
                mapOf(
                    "adjournmentUsed" to true,
                    "adjournmentReason" to cleanReason.take(400),
                    "responseDeadlineMillis" to newResponseDeadline,
                    "evidenceCutoffMillis" to newEvidenceCutoff,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = actorName,
                authorRole = actorRole,
                entryType = "ADJOURNMENT",
                title = "Court Engagement Adjournment (+${DisputeEngine.COURT_ADJOURNMENT_DAYS} Days)",
                body = cleanReason,
                privilegeRedactionConfirmed = true
            )

            val otherUid = if (uid == dispute.clientId) dispute.advocateId else dispute.clientId
            val otherRole = if (uid == dispute.clientId) "ADVOCATE" else "CLIENT"
            sendNotification(
                recipientId = otherUid,
                recipientRole = otherRole,
                category = NotificationCategory.DISPUTE,
                title = "+3-Day Court Adjournment: ${dispute.caseNumber}",
                body = "$actorName invoked the 1-time court engagement adjournment: ${cleanReason.take(120)}",
                senderNameOverride = actorName,
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun escalateDisputeStage(
        dispute: EscrowDispute,
        escalationNote: String,
        actorName: String,
        actorRole: String
    ): Result<DisputeStage> {
        val currentStage = DisputeStage.fromWire(dispute.stage)
        val targetStage = when (currentStage) {
            DisputeStage.STAGE_1_FILED, DisputeStage.STAGE_2_NEGOTIATION -> DisputeStage.STAGE_3_FINAL_EVIDENCE
            DisputeStage.STAGE_3_FINAL_EVIDENCE -> DisputeStage.STAGE_4_ESCROW_REVIEW
            else -> return Result.failure(IllegalStateException("Dispute cannot be escalated from ${currentStage.label}."))
        }
        val cleanNote = escalationNote.trim().ifBlank {
            if (targetStage == DisputeStage.STAGE_3_FINAL_EVIDENCE) {
                "Escalated to Stage 3 Final Evidence & Offer (5-day window, ₹0 fee)."
            } else {
                "Escalated to Stage 4 Escrow Desk Review. Evidence Vault locked (₹0 fee)."
            }
        }
        val path = "disputes/${dispute.id}"
        return try {
            val uid = requireUserId()
            val nowMs = System.currentTimeMillis()
            val prevHash = dispute.ledgerHash ?: "GENESIS"
            val nextHash = DisputeEngine.computeDisputeSealHash(
                disputeId = dispute.id,
                paymentId = dispute.paymentId,
                stage = targetStage.wireValue,
                clientRefundInr = dispute.proposedClientRefundInr,
                advocateReleaseInr = dispute.proposedAdvocateReleaseInr,
                actorUid = uid,
                previousHash = prevHash
            )

            val updates = linkedMapOf<String, Any>(
                "stage" to targetStage.wireValue,
                "previousLedgerHash" to prevHash,
                "ledgerHash" to nextHash,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (targetStage == DisputeStage.STAGE_3_FINAL_EVIDENCE) {
                updates["evidenceCutoffMillis"] = nowMs + DisputeEngine.STAGE_3_EVIDENCE_MILLIS
            } else if (targetStage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
                updates["evidenceLocked"] = true
            }

            db.collection("disputes").document(dispute.id).update(updates).await()

            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = actorName,
                authorRole = actorRole,
                entryType = "STAGE_ESCALATION",
                title = "Escalated to ${targetStage.label} (₹0 BCI Rule 36 Fee)",
                body = cleanNote,
                privilegeRedactionConfirmed = true
            )

            val otherUid = if (uid == dispute.clientId) dispute.advocateId else dispute.clientId
            val otherRole = if (uid == dispute.clientId) "ADVOCATE" else "CLIENT"
            sendNotification(
                recipientId = otherUid,
                recipientRole = otherRole,
                category = NotificationCategory.DISPUTE,
                title = "${dispute.caseNumber} -> ${targetStage.shortLabel}",
                body = "$actorName escalated ${dispute.caseNumber} to ${targetStage.label}. ${if (targetStage == DisputeStage.STAGE_4_ESCROW_REVIEW) "Evidence Vault is now locked for Escrow Desk determination." else "You have 5 days to upload final redacted evidence."}",
                senderNameOverride = actorName,
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            if (targetStage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
                sendNotification(
                    recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                    recipientRole = "ADMIN",
                    category = NotificationCategory.DISPUTE,
                    title = "Stage 4 Escrow Review Required: ${dispute.caseNumber}",
                    body = "${dispute.matterTitle} (₹${dispute.disputedTotalInr}) escalated to Stage 4. Evidence locked for BSA s.132 privilege-safe Escrow Determination.",
                    senderNameOverride = actorName,
                    enquiryId = dispute.enquiryId,
                    paymentId = dispute.paymentId
                )
            }
            recordAuditLog(
                actorRole = actorRole,
                action = "DISPUTE_ESCALATED_${targetStage.wireValue}",
                category = "PAYMENT",
                severity = "WARNING",
                targetId = dispute.id,
                details = "${dispute.caseNumber} escalated to ${targetStage.label} (₹0 fee). Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
                recipientUid = otherUid,
                recipientName = if (otherUid == dispute.advocateId) dispute.advocateName else dispute.clientName,
                recipientRole = otherRole,
                headline = "Dispute Escalated: ${dispute.caseNumber} -> ${targetStage.shortLabel}",
                introLine = "$actorName escalated escrow dispute ${dispute.caseNumber} to ${targetStage.label} (Rs. 0 BCI Rule 36 fee).",
                details = listOf(
                    "Case Number" to dispute.caseNumber,
                    "Matter" to dispute.matterTitle,
                    "New Stage" to targetStage.label,
                    "Evidence Vault" to if (targetStage == DisputeStage.STAGE_4_ESCROW_REVIEW) "Locked for Review" else "5-Day Final Evidence Window"
                ),
                referenceId = dispute.id
            )
            Result.success(targetStage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptDisputeOffer(
        dispute: EscrowDispute,
        payment: PaymentRecord?,
        actorName: String,
        actorRole: String
    ): Result<String> {
        val currentStage = DisputeStage.fromWire(dispute.stage)
        if (currentStage.isClosed || currentStage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
            return Result.failure(IllegalStateException("Offer acceptance is only available during Stages 1–3."))
        }
        val path = "disputes/${dispute.id}"
        return try {
            val uid = requireUserId()
            if (uid == dispute.lastOfferByUid) {
                return Result.failure(IllegalStateException("You cannot accept your own proposal. Wait for the other party to accept or counter."))
            }
            val (finalRefund, finalRelease) = DisputeEngine.computeSplit(dispute.disputedTotalInr, dispute.proposedClientRefundInr)
            val creditNote = if (finalRefund > 0L) DisputeEngine.generateCreditNoteNumber() else null
            val coolingOffUntil = System.currentTimeMillis() + DisputeEngine.COOLING_OFF_MILLIS
            val prevHash = dispute.ledgerHash ?: "GENESIS"
            val nextHash = DisputeEngine.computeDisputeSealHash(
                disputeId = dispute.id,
                paymentId = dispute.paymentId,
                stage = DisputeStage.RESOLVED_MUTUAL.wireValue,
                clientRefundInr = finalRefund,
                advocateReleaseInr = finalRelease,
                actorUid = uid,
                previousHash = prevHash
            )

            val summaryText = "Mutually settled via two-step confirmed acceptance by $actorName ($actorRole): Client Refund ₹$finalRefund / Advocate Release ₹$finalRelease.${creditNote?.let { " GST Credit Note: $it." } ?: ""} 24-hour cooling-off notice active."
            val updates = sanitizeMap(
                mapOf(
                    "stage" to DisputeStage.RESOLVED_MUTUAL.wireValue,
                    "finalClientRefundInr" to finalRefund,
                    "finalAdvocateReleaseInr" to finalRelease,
                    "resolutionSummary" to summaryText,
                    "resolvedByRole" to "MUTUAL_$actorRole",
                    "creditNoteNumber" to creditNote,
                    "coolingOffUntilMillis" to coolingOffUntil,
                    "evidenceLocked" to true,
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "resolvedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("disputes").document(dispute.id).update(updates).await()

            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = actorName,
                authorRole = actorRole,
                entryType = "ACCEPTANCE",
                title = "Mutual Settlement Confirmed (Client ₹$finalRefund / Advocate ₹$finalRelease)",
                body = summaryText,
                proposedClientRefundInr = finalRefund,
                proposedAdvocateReleaseInr = finalRelease,
                referenceCode = creditNote,
                privilegeRedactionConfirmed = true
            )

            // Role-safe settlement execution on /payments (respecting zero-trust Firestore rules)
            var ledgerResultNote = "Mutual settlement recorded! Escrow Desk notified to finalize disbursement."
            if (payment != null && !dispute.chargebackHold) {
                if (uid == dispute.clientId && finalRefund == 0L) {
                    val relRes = clientReleaseEscrow(payment)
                    if (relRes.isSuccess) {
                        ledgerResultNote = "Mutual settlement confirmed & ₹$finalRelease released to Advocate in Escrow Ledger!"
                    }
                } else if (uid == dispute.advocateId && finalRefund > 0L) {
                    val refRes = advocateIssueRefundToClient(
                        payment = payment,
                        refundAmountInr = finalRefund,
                        refundReason = "Mutual Dispute Settlement ${dispute.caseNumber}: Client ₹$finalRefund / Advocate ₹$finalRelease"
                    )
                    if (refRes.isSuccess) {
                        ledgerResultNote = "Mutual settlement confirmed & ₹$finalRefund refund (${creditNote ?: "CN"}) applied to Escrow Ledger!"
                    }
                }
            }

            val otherUid = if (uid == dispute.clientId) dispute.advocateId else dispute.clientId
            val otherRole = if (uid == dispute.clientId) "ADVOCATE" else "CLIENT"
            sendNotification(
                recipientId = otherUid,
                recipientRole = otherRole,
                category = NotificationCategory.DISPUTE,
                title = "Dispute Settled Mutually: ${dispute.caseNumber}",
                body = "$actorName confirmed the settlement split (Client ₹$finalRefund / Advocate ₹$finalRelease). 24-hour cooling-off window active.",
                senderNameOverride = actorName,
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.DISPUTE,
                title = "Dispute Settled Mutually: ${dispute.caseNumber}",
                body = "Mutual settlement confirmed (Client ₹$finalRefund / Advocate ₹$finalRelease). Verify ledger sync & 24h cooling-off.",
                senderNameOverride = actorName,
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            recordAuditLog(
                actorRole = actorRole,
                action = "DISPUTE_MUTUAL_SETTLEMENT",
                category = "PAYMENT",
                severity = "INFO",
                targetId = dispute.id,
                details = "${dispute.caseNumber} mutually settled: Client ₹$finalRefund / Advocate ₹$finalRelease. Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_RESOLVED,
                recipientUid = dispute.clientId,
                recipientName = dispute.clientName,
                recipientRole = "CLIENT",
                headline = "Dispute Mutually Settled: ${dispute.caseNumber}",
                introLine = "Both parties confirmed a mutual escrow settlement on ${dispute.caseNumber}. 24-hour cooling-off notice active.",
                details = buildList {
                    add("Case Number" to dispute.caseNumber)
                    add("Client Refund" to "Rs. $finalRefund")
                    add("Advocate Release" to "Rs. $finalRelease")
                    creditNote?.let { add("GST Credit Note" to it) }
                },
                referenceId = dispute.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_RESOLVED,
                recipientUid = dispute.advocateId,
                recipientName = dispute.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Dispute Mutually Settled: ${dispute.caseNumber}",
                introLine = "Mutual escrow settlement confirmed on ${dispute.caseNumber}.",
                details = buildList {
                    add("Case Number" to dispute.caseNumber)
                    add("Client Refund" to "Rs. $finalRefund")
                    add("Advocate Release" to "Rs. $finalRelease")
                    creditNote?.let { add("GST Credit Note" to it) }
                },
                referenceId = dispute.id
            )
            Result.success(ledgerResultNote)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun withdrawDispute(
        dispute: EscrowDispute,
        reason: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val currentStage = DisputeStage.fromWire(dispute.stage)
        if (currentStage.isClosed || currentStage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
            return Result.failure(IllegalStateException("Disputes can only be withdrawn by the filer during Stages 1–3."))
        }
        val path = "disputes/${dispute.id}"
        return try {
            val uid = requireUserId()
            if (uid != dispute.filedByUid) {
                return Result.failure(IllegalAccessException("Only the party who filed this dispute may withdraw it."))
            }
            val cleanReason = reason.trim().ifBlank { "Withdrawn voluntarily by filer after mutual clarification." }
            val prevHash = dispute.ledgerHash ?: "GENESIS"
            val nextHash = DisputeEngine.computeDisputeSealHash(
                disputeId = dispute.id,
                paymentId = dispute.paymentId,
                stage = DisputeStage.WITHDRAWN.wireValue,
                clientRefundInr = 0L,
                advocateReleaseInr = dispute.disputedTotalInr,
                actorUid = uid,
                previousHash = prevHash
            )
            db.collection("disputes").document(dispute.id).update(
                mapOf(
                    "stage" to DisputeStage.WITHDRAWN.wireValue,
                    "resolutionSummary" to "Withdrawn by filer ($actorName): ${cleanReason.take(400)}",
                    "resolvedByRole" to actorRole,
                    "evidenceLocked" to true,
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "resolvedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = actorName,
                authorRole = actorRole,
                entryType = "WITHDRAWAL",
                title = "Dispute Withdrawn by Filer",
                body = cleanReason,
                privilegeRedactionConfirmed = true
            )

            // Restore mirrored payment & milestone status if Client filed/withdrew and payment is stuck in DISPUTED/REFUND_REQUESTED
            if (uid == dispute.clientId) {
                runCatching {
                    val paySnap = db.collection("payments").document(dispute.paymentId).get().await()
                    val pay = paySnap.toObject(PaymentRecord::class.java)
                    if (pay != null && pay.effectiveRefundedInr == 0L &&
                        PaymentStatus.fromWire(pay.status) in listOf(PaymentStatus.DISPUTED, PaymentStatus.REFUND_REQUESTED)
                    ) {
                        val restoredStatus = when {
                            pay.releasedAt != null -> PaymentStatus.RELEASED
                            pay.escrowFundedAt != null -> PaymentStatus.ESCROW_FUNDED
                            else -> PaymentStatus.PAID
                        }
                        val payPrevHash = pay.ledgerHash ?: "GENESIS"
                        val payNextHash = SecurityEngine.computePaymentLedgerHash(
                            paymentId = pay.id,
                            enquiryId = pay.enquiryId,
                            milestoneId = pay.milestoneId,
                            totalAmountInr = pay.effectiveTotalInr,
                            refundedAmountInr = 0L,
                            status = restoredStatus.wireValue,
                            actorUid = uid,
                            previousHash = payPrevHash
                        )
                        db.collection("payments").document(pay.id).update(
                            mapOf(
                                "status" to restoredStatus.wireValue,
                                "issueNote" to "Dispute ${dispute.caseNumber} withdrawn: ${cleanReason.take(200)}",
                                "previousLedgerHash" to payPrevHash,
                                "ledgerHash" to payNextHash,
                                "lastActorUid" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()

                        pay.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                            val msRef = db.collection("enquiries").document(pay.enquiryId)
                                .collection("milestones").document(msId)
                            val msSnap = msRef.get().await()
                            if (msSnap.exists() && msSnap.getString("status") == MilestoneStatus.DISPUTED.wireValue) {
                                val nextMsStatus = when {
                                    restoredStatus == PaymentStatus.RELEASED -> MilestoneStatus.APPROVED.wireValue
                                    !msSnap.getString("deliverableNote").isNullOrBlank() -> MilestoneStatus.DELIVERED.wireValue
                                    else -> MilestoneStatus.ESCROW_FUNDED.wireValue
                                }
                                msRef.update(
                                    mapOf(
                                        "status" to nextMsStatus,
                                        "revisionFeedback" to "Dispute withdrawn by client",
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        }
                    }
                }
            }

            val otherUid = if (uid == dispute.clientId) dispute.advocateId else dispute.clientId
            val otherRole = if (uid == dispute.clientId) "ADVOCATE" else "CLIENT"
            sendNotification(
                recipientId = otherUid,
                recipientRole = otherRole,
                category = NotificationCategory.DISPUTE,
                title = "Dispute Withdrawn: ${dispute.caseNumber}",
                body = "$actorName withdrew dispute ${dispute.caseNumber}. Normal escrow terms resume.",
                senderNameOverride = actorName,
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_RESOLVED,
                recipientUid = otherUid,
                recipientName = if (otherUid == dispute.advocateId) dispute.advocateName else dispute.clientName,
                recipientRole = otherRole,
                headline = "Dispute Withdrawn: ${dispute.caseNumber}",
                introLine = "$actorName voluntarily withdrew escrow dispute ${dispute.caseNumber}. Standard escrow terms have resumed.",
                details = listOf(
                    "Case Number" to dispute.caseNumber,
                    "Matter" to dispute.matterTitle,
                    "Reason" to cleanReason.take(200)
                ),
                referenceId = dispute.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Super Admin Stage 4 Contractual Escrow Release Determination.
     * Explicitly preserves all statutory legal remedies (Indian Contract Act s.28 / Advocates Act s.35 / CPA 2019).
     */
    suspend fun adminIssueDisputeDetermination(
        dispute: EscrowDispute,
        payment: PaymentRecord?,
        clientRefundInr: Long,
        orderNote: String,
        chargebackHold: Boolean = false
    ): Result<Unit> {
        val cleanOrder = orderNote.trim()
        if (cleanOrder.length < 15) {
            return Result.failure(IllegalArgumentException("Enter a reasoned determination summary (at least 15 characters)."))
        }
        val path = "disputes/${dispute.id}"
        return try {
            val uid = requireUserId()
            val (finalRefund, finalRelease) = DisputeEngine.computeSplit(dispute.disputedTotalInr, clientRefundInr)
            val creditNote = if (finalRefund > 0L) DisputeEngine.generateCreditNoteNumber() else null
            val coolingOffUntil = System.currentTimeMillis() + DisputeEngine.COOLING_OFF_MILLIS
            val prevHash = dispute.ledgerHash ?: "GENESIS"
            val nextHash = DisputeEngine.computeDisputeSealHash(
                disputeId = dispute.id,
                paymentId = dispute.paymentId,
                stage = DisputeStage.RESOLVED_ESCROW_ORDER.wireValue,
                clientRefundInr = finalRefund,
                advocateReleaseInr = finalRelease,
                actorUid = uid,
                previousHash = prevHash
            )

            val updates = sanitizeMap(
                mapOf(
                    "stage" to DisputeStage.RESOLVED_ESCROW_ORDER.wireValue,
                    "finalClientRefundInr" to finalRefund,
                    "finalAdvocateReleaseInr" to finalRelease,
                    "proposedClientRefundInr" to finalRefund,
                    "proposedAdvocateReleaseInr" to finalRelease,
                    "resolutionSummary" to cleanOrder.take(1200),
                    "resolvedByRole" to "ADMIN",
                    "creditNoteNumber" to creditNote,
                    "coolingOffUntilMillis" to coolingOffUntil,
                    "evidenceLocked" to true,
                    "chargebackHold" to chargebackHold,
                    "statutoryRightsPreserved" to true,
                    "previousLedgerHash" to prevHash,
                    "ledgerHash" to nextHash,
                    "resolvedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("disputes").document(dispute.id).update(updates).await()

            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = "Escrow Review Desk (Super Admin)",
                authorRole = "ADMIN",
                entryType = "ESCROW_DETERMINATION",
                title = "Stage 4 Contractual Escrow Order: Client ₹$finalRefund / Advocate ₹$finalRelease",
                body = "$cleanOrder\n\nStatutory Non-Waiver: ${DisputeEngine.STATUTORY_NON_WAIVER_NOTICE}",
                proposedClientRefundInr = finalRefund,
                proposedAdvocateReleaseInr = finalRelease,
                referenceCode = creditNote,
                privilegeRedactionConfirmed = true
            )

            // Sync Escrow Payment ledger directly as Super Admin when not frozen by Chargeback Hold
            if (payment != null && !chargebackHold) {
                val safeRefund = finalRefund.coerceIn(0L, payment.effectiveTotalInr)
                val targetPayStatus = when {
                    safeRefund <= 0L -> PaymentStatus.RELEASED
                    safeRefund >= payment.effectiveTotalInr -> PaymentStatus.REFUNDED
                    else -> PaymentStatus.PARTIALLY_REFUNDED
                }
                val payPrevHash = payment.ledgerHash ?: "GENESIS"
                val payNextHash = SecurityEngine.computePaymentLedgerHash(
                    paymentId = payment.id,
                    enquiryId = payment.enquiryId,
                    milestoneId = payment.milestoneId,
                    totalAmountInr = payment.effectiveTotalInr,
                    refundedAmountInr = safeRefund,
                    status = targetPayStatus.wireValue,
                    actorUid = uid,
                    previousHash = payPrevHash
                )
                val payUpdates = LinkedHashMap<String, Any>()
                payUpdates["status"] = targetPayStatus.wireValue
                payUpdates["refundedAmountInr"] = safeRefund
                payUpdates["refundReason"] = "Stage 4 Escrow Order ${dispute.caseNumber}: ${cleanOrder.take(400)}"
                creditNote?.let { payUpdates["creditNoteNumber"] = it }
                when (targetPayStatus) {
                    PaymentStatus.RELEASED -> {
                        if (payment.releasedAt == null) {
                            payUpdates["releasedAt"] = FieldValue.serverTimestamp()
                        }
                    }
                    PaymentStatus.PARTIALLY_REFUNDED -> {
                        payUpdates["direction"] = "SPLIT_SETTLEMENT"
                        payUpdates["refundedAt"] = FieldValue.serverTimestamp()
                        // CRITICAL: Stamp releasedAt on split orders so the Advocate 3-day clearing hold starts cleanly & never resets on future edits
                        if (payment.releasedAt == null) {
                            payUpdates["releasedAt"] = FieldValue.serverTimestamp()
                        }
                    }
                    else -> {
                        payUpdates["direction"] = "ADVOCATE_TO_CLIENT"
                        payUpdates["refundedAt"] = FieldValue.serverTimestamp()
                    }
                }
                payUpdates["previousLedgerHash"] = payPrevHash
                payUpdates["ledgerHash"] = payNextHash
                payUpdates["lastActorUid"] = uid
                payUpdates["updatedAt"] = FieldValue.serverTimestamp()
                db.collection("payments").document(payment.id).update(payUpdates).await()

                payment.milestoneId?.takeIf { it.isNotBlank() }?.let { msId ->
                    val targetMsStatus = if (targetPayStatus == PaymentStatus.REFUNDED) {
                        MilestoneStatus.REFUNDED.wireValue
                    } else {
                        MilestoneStatus.APPROVED.wireValue
                    }
                    runCatching {
                        db.collection("enquiries").document(payment.enquiryId)
                            .collection("milestones").document(msId)
                            .update(
                                mapOf(
                                    "status" to targetMsStatus,
                                    "revisionFeedback" to "Stage 4 Escrow Order ${dispute.caseNumber}",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                }
            }

            val noticeBody = "Stage 4 Escrow Order issued on ${dispute.caseNumber}: Client Refund ₹$finalRefund / Advocate Release ₹$finalRelease.${creditNote?.let { " Credit Note: $it." } ?: ""} Statutory legal rights remain fully preserved."
            sendNotification(
                recipientId = dispute.clientId,
                recipientRole = "CLIENT",
                category = NotificationCategory.DISPUTE,
                title = "Escrow Determination Order: ${dispute.caseNumber}",
                body = noticeBody,
                senderNameOverride = "Escrow Review Desk",
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            sendNotification(
                recipientId = dispute.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.DISPUTE,
                title = "Escrow Determination Order: ${dispute.caseNumber}",
                body = noticeBody,
                senderNameOverride = "Escrow Review Desk",
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DISPUTE_STAGE4_ORDER",
                category = "PAYMENT",
                severity = "HIGH",
                targetId = dispute.id,
                details = "Issued Stage 4 order on ${dispute.caseNumber}: Client ₹$finalRefund / Advocate ₹$finalRelease (chargebackHold=$chargebackHold). Seal ${SecurityEngine.shortHash(nextHash)}"
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_RESOLVED,
                recipientUid = dispute.clientId,
                recipientName = dispute.clientName,
                recipientRole = "CLIENT",
                headline = "Stage 4 Escrow Determination Order: ${dispute.caseNumber}",
                introLine = noticeBody,
                details = buildList {
                    add("Case Number" to dispute.caseNumber)
                    add("Client Refund" to "Rs. $finalRefund")
                    add("Advocate Release" to "Rs. $finalRelease")
                    creditNote?.let { add("GST Credit Note" to it) }
                    add("Statutory Rights" to "Preserved (Indian Contract Act s.28 / CPA 2019)")
                },
                referenceId = dispute.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_RESOLVED,
                recipientUid = dispute.advocateId,
                recipientName = dispute.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Stage 4 Escrow Determination Order: ${dispute.caseNumber}",
                introLine = noticeBody,
                details = buildList {
                    add("Case Number" to dispute.caseNumber)
                    add("Client Refund" to "Rs. $finalRefund")
                    add("Advocate Release" to "Rs. $finalRelease")
                    creditNote?.let { add("GST Credit Note" to it) }
                    add("Statutory Rights" to "Preserved (Advocates Act s.35 / Civil Court)")
                },
                referenceId = dispute.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminToggleDisputeChargebackHold(
        dispute: EscrowDispute,
        hold: Boolean,
        note: String
    ): Result<Unit> {
        val path = "disputes/${dispute.id}"
        return try {
            val uid = requireUserId()
            val cleanNote = note.trim().ifBlank {
                if (hold) "Bank/Card chargeback notice received. Escrow & payout frozen pending bank reconciliation."
                else "Bank/Card chargeback hold cleared by Super Admin."
            }
            db.collection("disputes").document(dispute.id).update(
                mapOf(
                    "chargebackHold" to hold,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendDisputeEntryInternal(
                disputeId = dispute.id,
                participantUids = dispute.participantUids,
                authorUid = uid,
                authorName = "Escrow Review Desk (Super Admin)",
                authorRole = "ADMIN",
                entryType = "CHARGEBACK_HOLD",
                title = if (hold) "Chargeback / Bank Hold Activated" else "Chargeback Hold Lifted",
                body = cleanNote,
                privilegeRedactionConfirmed = true
            )

            sendNotification(
                recipientId = dispute.clientId,
                recipientRole = "CLIENT",
                category = NotificationCategory.DISPUTE,
                title = if (hold) "Chargeback Hold Active: ${dispute.caseNumber}" else "Chargeback Hold Lifted: ${dispute.caseNumber}",
                body = cleanNote,
                senderNameOverride = "Escrow Review Desk",
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            sendNotification(
                recipientId = dispute.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.DISPUTE,
                title = if (hold) "Payout Frozen (Chargeback): ${dispute.caseNumber}" else "Chargeback Hold Lifted: ${dispute.caseNumber}",
                body = cleanNote,
                senderNameOverride = "Escrow Review Desk",
                enquiryId = dispute.enquiryId,
                paymentId = dispute.paymentId
            )
            recordAuditLog(
                actorRole = "ADMIN",
                action = if (hold) "DISPUTE_CHARGEBACK_HOLD_ON" else "DISPUTE_CHARGEBACK_HOLD_OFF",
                category = "SECURITY",
                severity = "HIGH",
                targetId = dispute.id,
                details = "${dispute.caseNumber}: chargebackHold=$hold. ${cleanNote.take(160)}"
            )
            val holdHeadline = if (hold) {
                "Chargeback Hold Activated: ${dispute.caseNumber}"
            } else {
                "Chargeback Hold Cleared: ${dispute.caseNumber}"
            }
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
                recipientUid = dispute.clientId,
                recipientName = dispute.clientName,
                recipientRole = "CLIENT",
                headline = holdHeadline,
                introLine = cleanNote,
                details = listOf("Case Number" to dispute.caseNumber, "Hold Status" to if (hold) "Frozen" else "Lifted"),
                referenceId = dispute.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
                recipientUid = dispute.advocateId,
                recipientName = dispute.advocateName,
                recipientRole = "ADVOCATE",
                headline = holdHeadline,
                introLine = cleanNote,
                details = listOf("Case Number" to dispute.caseNumber, "Hold Status" to if (hold) "Frozen" else "Lifted"),
                referenceId = dispute.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== TRANSACTIONAL EMAIL NOTIFICATION & ADMIN EMAIL MANAGEMENT ====================

    fun observeEmailSettings(): Flow<EmailSettings> = flow {
        val uid = requireUserId()
        val path = "email_settings/global"
        emitAll(
            db.collection("email_settings").document("global")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(EmailSettings::class.java) ?: EmailSettings()
                    } else {
                        EmailSettings()
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun fetchEmailSettingsOnce(): EmailSettings {
        return runCatching {
            val snap = db.collection("email_settings").document("global").get().await()
            if (snap.exists()) snap.toObject(EmailSettings::class.java) ?: EmailSettings() else EmailSettings()
        }.getOrDefault(EmailSettings())
    }

    suspend fun adminSaveEmailSettings(settings: EmailSettings): Result<Unit> {
        val path = "email_settings/global"
        return try {
            requireUserId()
            val cleanSenderName = settings.senderName.trim().ifBlank { "Hire Advocate Notifications" }.take(120)
            val cleanSenderEmail = settings.senderEmail.trim().ifBlank { "noreply@hireadvocate.in" }.take(150)
            val cleanReplyTo = settings.replyToEmail.trim().ifBlank { BOOTSTRAPPED_ADMIN_EMAIL }.take(150)
            val cleanProvider = settings.smtpProviderLabel.trim().ifBlank { "Brevo Free API (300/day) / Gmail Free SMTP (500/day)" }.take(140)
            val cleanFooter = settings.footerLegalText.trim().ifBlank {
                "Automated transactional notice from Hire Advocate. Private chats and legal files are excluded per BSA 2023 s.132."
            }.take(800)
            val cleanEvents = settings.enabledEvents.distinct().take(25)

            val payload = sanitizeMap(
                mapOf(
                    "masterEmailEnabled" to settings.masterEmailEnabled,
                    "sandboxHoldMode" to settings.sandboxHoldMode,
                    "senderName" to cleanSenderName,
                    "senderEmail" to cleanSenderEmail,
                    "replyToEmail" to cleanReplyTo,
                    "smtpProviderLabel" to cleanProvider,
                    "footerLegalText" to cleanFooter,
                    "enabledEvents" to cleanEvents,
                    "updatedBy" to currentUserEmail().take(150),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("email_settings").document("global").set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_EMAIL_SETTINGS_UPDATED",
                category = "SECURITY",
                severity = "INFO",
                targetId = "global",
                details = "Updated Email Policy: master=${settings.masterEmailEnabled}, sandboxHold=${settings.sandboxHoldMode}, events=${cleanEvents.size}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAllEmailOutboxForAdmin(): Flow<List<EmailOutboxRecord>> = flow {
        val uid = requireUserId()
        val path = "mail"
        emitAll(
            db.collection("mail")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EmailOutboxRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyEmailHistory(userId: String): Flow<List<EmailOutboxRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user email outbox observation." }
        val path = "mail"
        emitAll(
            db.collection("mail")
                .whereEqualTo("recipientUid", userId)
                .limit(StorageScaleHelper.EMAIL_HISTORY_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EmailOutboxRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    /**
     * Privacy-preserving transactional email dispatcher.
     * - Respects Admin `email_settings/global` master switch & per-event switches.
     * - Zero-trust recipient email resolution:
     *   1. If `recipientUid == currentUserId`: reads `auth.currentUser?.email` directly.
     *   2. If actor is Super Admin: reads `/users/{recipientUid}` to get verified email.
     *   3. If non-Admin triggers email to counterparty: leaves `to = []` & sets `status = PENDING_RELAY`
     *      so private user emails are never leaked across accounts, while Admin Email Console (or
     *      Cloud Function) can resolve & dispatch safely.
     */
    suspend fun queueTransactionalEmail(
        eventType: EmailEventType,
        recipientUid: String,
        recipientName: String,
        recipientRole: String,
        headline: String,
        introLine: String,
        details: List<Pair<String, String>>,
        referenceId: String? = null,
        explicitEmailOverride: String? = null
    ): Result<String?> = runCatching {
        val uid = auth.currentUser?.uid ?: return@runCatching null
        if (recipientUid.isBlank()) return@runCatching null

        val settings = fetchEmailSettingsOnce()
        if (!settings.masterEmailEnabled) return@runCatching null
        if (eventType.wireValue !in settings.enabledEvents) return@runCatching null

        val isAdminActor = checkIsAdmin(uid)
        val resolvedEmail: String? = when {
            !explicitEmailOverride.isNullOrBlank() && explicitEmailOverride.contains("@") ->
                explicitEmailOverride.trim().take(150)
            recipientUid == uid ->
                auth.currentUser?.email?.trim()?.takeIf { it.contains("@") }?.take(150)
            isAdminActor -> runCatching {
                db.collection("users").document(recipientUid).get().await()
                    .getString("email")?.trim()?.takeIf { it.contains("@") }?.take(150)
            }.getOrNull()
            else -> null
        }

        val rendered = EmailNotificationEngine.buildEmail(
            settings = settings,
            eventType = eventType,
            recipientName = recipientName,
            headline = headline,
            introLine = introLine,
            details = details,
            referenceId = referenceId
        )

        val safeRole = recipientRole.takeIf { it in setOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN") } ?: "CLIENT"
        var deliveryMode = if (settings.sandboxHoldMode) {
            EmailDeliveryMode.SANDBOX_OUTBOX.wireValue
        } else {
            EmailDeliveryMode.TRIGGER_EMAIL_LIVE.wireValue
        }
        var initialStatus = when {
            resolvedEmail.isNullOrBlank() -> EmailDeliveryStatus.PENDING_RELAY.wireValue
            settings.sandboxHoldMode -> EmailDeliveryStatus.SANDBOX_QUEUED.wireValue
            else -> EmailDeliveryStatus.QUEUED.wireValue
        }
        var directError: String? = null
        var summaryPreviewText = rendered.summaryPreview.take(400)

        // If Admin triggered this while Live + Direct SMTP/API is ready, transmit directly immediately
        if (isAdminActor && !settings.sandboxHoldMode && !resolvedEmail.isNullOrBlank() && preferencesManager != null) {
            val (directConfig, secret) = preferencesManager.readDirectEmailConfigAndSecret()
            if (directConfig.isReadyForDirectSend && directConfig.autoDispatchLiveEmails) {
                val sendRes = DirectEmailSender.sendEmail(
                    config = directConfig,
                    secret = secret,
                    payload = DirectEmailPayload(
                        fromName = settings.senderName,
                        fromEmail = settings.senderEmail,
                        replyToEmail = settings.replyToEmail,
                        toEmail = resolvedEmail,
                        toName = recipientName,
                        subject = rendered.subject,
                        textBody = rendered.text,
                        htmlBody = rendered.html
                    )
                )
                deliveryMode = EmailDeliveryMode.TRIGGER_EMAIL_LIVE.wireValue
                if (sendRes.success) {
                    initialStatus = EmailDeliveryStatus.SENT.wireValue
                    summaryPreviewText = "[${sendRes.providerSummary}] ${rendered.summaryPreview}".take(400)
                } else {
                    initialStatus = EmailDeliveryStatus.FAILED.wireValue
                    directError = sendRes.errorDetail?.take(480)
                }
            }
        }

        val mailId = "mail_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val payload = sanitizeMap(
            mapOf(
                "to" to if (resolvedEmail != null) listOf(resolvedEmail) else emptyList<String>(),
                "replyTo" to settings.replyToEmail.trim().take(150),
                "message" to mapOf(
                    "subject" to rendered.subject,
                    "text" to rendered.text,
                    "html" to rendered.html
                ),
                "eventType" to eventType.wireValue,
                "recipientUid" to recipientUid.take(128),
                "recipientName" to recipientName.trim().ifBlank { "User" }.take(120),
                "recipientRole" to safeRole,
                "recipientEmail" to resolvedEmail,
                "subjectPreview" to rendered.subject.take(200),
                "summaryPreview" to summaryPreviewText,
                "status" to initialStatus,
                "deliveryMode" to deliveryMode,
                "referenceId" to referenceId?.take(128),
                "triggeredByUid" to uid.take(128),
                "sandboxMode" to settings.sandboxHoldMode,
                "errorMessage" to directError,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        db.collection("mail").document(mailId).set(payload).await()
        mailId
    }

    suspend fun adminSendTestEmail(
        toEmail: String,
        recipientName: String,
        eventType: EmailEventType,
        bypassSandboxForDirectTest: Boolean = true
    ): Result<AdminEmailDispatchOutcome> {
        val path = "mail"
        return try {
            val uid = requireUserId()
            val cleanEmail = toEmail.trim()
            require(DirectEmailSender.isValidEmail(cleanEmail)) { "Enter a valid test recipient email address." }
            val settings = fetchEmailSettingsOnce()
            val (directConfig, secret) = preferencesManager?.readDirectEmailConfigAndSecret()
                ?: (com.example.core.DirectEmailConfig() to "")
            val sendLiveDirectly = directConfig.isReadyForDirectSend && (bypassSandboxForDirectTest || !settings.sandboxHoldMode)
            val effectiveSettings = if (sendLiveDirectly) settings.copy(sandboxHoldMode = false) else settings

            val rendered = EmailNotificationEngine.buildEmail(
                settings = effectiveSettings,
                eventType = eventType,
                recipientName = recipientName.ifBlank { "Super Admin QA" },
                headline = "Live Delivery Verification (${eventType.label})",
                introLine = if (sendLiveDirectly) {
                    "This email was sent directly from the Hire Advocate Admin Console via ${directConfig.transport.label}."
                } else {
                    "This test email verifies template formatting, XSS escaping, and Firestore /mail queue schema."
                },
                details = listOf(
                    "Event Template" to eventType.label,
                    "Delivery Engine" to if (sendLiveDirectly) directConfig.transport.label else if (effectiveSettings.sandboxHoldMode) "Sandbox Outbox Hold" else "Firebase Trigger Extension",
                    "Sender Identity" to "${effectiveSettings.senderName} <${effectiveSettings.senderEmail}>",
                    "Triggered By" to currentUserEmail()
                ),
                referenceId = "TEST-${(10000..99999).random()}"
            )

            var statusEnum = if (effectiveSettings.sandboxHoldMode) {
                EmailDeliveryStatus.SANDBOX_QUEUED
            } else {
                EmailDeliveryStatus.QUEUED
            }
            var modeEnum = if (effectiveSettings.sandboxHoldMode) {
                EmailDeliveryMode.SANDBOX_OUTBOX
            } else {
                EmailDeliveryMode.TRIGGER_EMAIL_LIVE
            }
            var providerSummary = modeEnum.label
            var errorMessage: String? = null

            if (sendLiveDirectly) {
                val sendRes = DirectEmailSender.sendEmail(
                    config = directConfig,
                    secret = secret,
                    payload = DirectEmailPayload(
                        fromName = effectiveSettings.senderName,
                        fromEmail = effectiveSettings.senderEmail,
                        replyToEmail = effectiveSettings.replyToEmail,
                        toEmail = cleanEmail,
                        toName = recipientName.ifBlank { "Super Admin QA" },
                        subject = rendered.subject,
                        textBody = rendered.text,
                        htmlBody = rendered.html
                    )
                )
                providerSummary = sendRes.providerSummary
                if (sendRes.success) {
                    statusEnum = EmailDeliveryStatus.SENT
                    modeEnum = EmailDeliveryMode.TRIGGER_EMAIL_LIVE
                } else {
                    statusEnum = EmailDeliveryStatus.FAILED
                    modeEnum = EmailDeliveryMode.TRIGGER_EMAIL_LIVE
                    errorMessage = sendRes.errorDetail?.take(480)
                }
            }

            val mailId = "mail_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val payload = sanitizeMap(
                mapOf(
                    "to" to listOf(cleanEmail.take(150)),
                    "replyTo" to effectiveSettings.replyToEmail.trim().take(150),
                    "message" to mapOf(
                        "subject" to rendered.subject,
                        "text" to rendered.text,
                        "html" to rendered.html
                    ),
                    "eventType" to eventType.wireValue,
                    "recipientUid" to uid.take(128),
                    "recipientName" to recipientName.trim().ifBlank { "Test Recipient" }.take(120),
                    "recipientRole" to "ADMIN",
                    "recipientEmail" to cleanEmail.take(150),
                    "subjectPreview" to rendered.subject.take(200),
                    "summaryPreview" to "[$providerSummary] ${rendered.summaryPreview}".take(400),
                    "status" to statusEnum.wireValue,
                    "deliveryMode" to modeEnum.wireValue,
                    "referenceId" to "ADMIN_TEST",
                    "triggeredByUid" to uid.take(128),
                    "sandboxMode" to effectiveSettings.sandboxHoldMode,
                    "errorMessage" to errorMessage,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("mail").document(mailId).set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_TEST_EMAIL_${statusEnum.wireValue}",
                category = "SECURITY",
                severity = if (statusEnum == EmailDeliveryStatus.FAILED) "WARNING" else "INFO",
                targetId = mailId,
                details = "Test email (${eventType.wireValue}) to $cleanEmail -> ${statusEnum.wireValue} via $providerSummary"
            )
            Result.success(
                AdminEmailDispatchOutcome(
                    mailId = mailId,
                    finalStatus = statusEnum,
                    resolvedEmail = cleanEmail,
                    providerSummary = providerSummary,
                    errorMessage = errorMessage
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminComposeAndSendEmail(
        toEmail: String,
        recipientName: String,
        recipientUid: String?,
        recipientRole: String,
        subject: String,
        body: String,
        categoryLabel: String,
        referenceId: String?,
        queueOnly: Boolean = false
    ): Result<AdminEmailDispatchOutcome> {
        val path = "mail"
        return try {
            val uid = requireUserId()
            val cleanEmail = toEmail.trim().take(150)
            require(DirectEmailSender.isValidEmail(cleanEmail)) { "Enter a valid recipient email address." }
            val cleanSubject = subject.trim()
            require(cleanSubject.length >= 2) { "Enter a clear email subject (at least 2 characters)." }
            val cleanBody = body.trim()
            require(cleanBody.length >= 4) { "Enter the email message body before sending." }

            val settings = fetchEmailSettingsOnce()
            val rendered = EmailNotificationEngine.buildCustomAdminEmail(
                settings = settings,
                recipientName = recipientName.ifBlank { cleanEmail.substringBefore("@") },
                subject = cleanSubject,
                bodyParagraphs = cleanBody,
                categoryLabel = categoryLabel,
                referenceId = referenceId
            )

            val (directConfig, secret) = preferencesManager?.readDirectEmailConfigAndSecret()
                ?: (com.example.core.DirectEmailConfig() to "")

            var statusEnum = EmailDeliveryStatus.QUEUED
            var providerSummary = "Outbox Queue (/mail)"
            var errorMessage: String? = null

            if (!queueOnly) {
                require(directConfig.isReadyForDirectSend) {
                    "Direct SMTP or Resend/Brevo API is not configured yet. Open 'Delivery Setup' tab to add Gmail App Password or API key."
                }
                val sendRes = DirectEmailSender.sendEmail(
                    config = directConfig,
                    secret = secret,
                    payload = DirectEmailPayload(
                        fromName = settings.senderName,
                        fromEmail = settings.senderEmail,
                        replyToEmail = settings.replyToEmail,
                        toEmail = cleanEmail,
                        toName = recipientName.ifBlank { cleanEmail.substringBefore("@") },
                        subject = rendered.subject,
                        textBody = rendered.text,
                        htmlBody = rendered.html
                    )
                )
                providerSummary = sendRes.providerSummary
                if (sendRes.success) {
                    statusEnum = EmailDeliveryStatus.SENT
                } else {
                    statusEnum = EmailDeliveryStatus.FAILED
                    errorMessage = sendRes.errorDetail?.take(480)
                }
            } else if (settings.sandboxHoldMode) {
                statusEnum = EmailDeliveryStatus.SANDBOX_QUEUED
                providerSummary = EmailDeliveryMode.SANDBOX_OUTBOX.label
            }

            val safeRole = recipientRole.takeIf { it in setOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN") } ?: "CLIENT"
            val mailId = "mail_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val payload = sanitizeMap(
                mapOf(
                    "to" to listOf(cleanEmail),
                    "replyTo" to settings.replyToEmail.trim().take(150),
                    "message" to mapOf(
                        "subject" to rendered.subject,
                        "text" to rendered.text,
                        "html" to rendered.html
                    ),
                    "eventType" to "ADMIN_CUSTOM_NOTICE",
                    "recipientUid" to (recipientUid?.takeIf { it.isNotBlank() } ?: "external_${cleanEmail.hashCode().toUInt()}").take(128),
                    "recipientName" to recipientName.trim().ifBlank { cleanEmail.substringBefore("@") }.take(120),
                    "recipientRole" to safeRole,
                    "recipientEmail" to cleanEmail,
                    "subjectPreview" to rendered.subject.take(200),
                    "summaryPreview" to "[$providerSummary] ${rendered.summaryPreview}".take(400),
                    "status" to statusEnum.wireValue,
                    "deliveryMode" to EmailDeliveryMode.ADMIN_MANUAL_CLIENT.wireValue,
                    "referenceId" to referenceId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
                    "triggeredByUid" to uid.take(128),
                    "sandboxMode" to false,
                    "errorMessage" to errorMessage,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("mail").document(mailId).set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_CUSTOM_EMAIL_${statusEnum.wireValue}",
                category = "SECURITY",
                severity = if (statusEnum == EmailDeliveryStatus.FAILED) "WARNING" else "INFO",
                targetId = mailId,
                details = "Admin composed email '$cleanSubject' to $cleanEmail -> ${statusEnum.wireValue} ($providerSummary)"
            )
            Result.success(
                AdminEmailDispatchOutcome(
                    mailId = mailId,
                    finalStatus = statusEnum,
                    resolvedEmail = cleanEmail,
                    providerSummary = providerSummary,
                    errorMessage = errorMessage
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDispatchOutboxRecord(
        record: EmailOutboxRecord,
        overrideEmail: String? = null
    ): Result<AdminEmailDispatchOutcome> {
        val path = "mail/${record.id}"
        return try {
            requireUserId()
            val candidateEmail = overrideEmail?.trim()?.takeIf { DirectEmailSender.isValidEmail(it) }
                ?: record.recipientEmail?.trim()?.takeIf { DirectEmailSender.isValidEmail(it) }
                ?: record.to.firstOrNull()?.trim()?.takeIf { DirectEmailSender.isValidEmail(it) }
                ?: runCatching {
                    if (record.recipientUid.isNotBlank() && !record.recipientUid.startsWith("external_")) {
                        db.collection("users").document(record.recipientUid).get().await()
                            .getString("email")?.trim()?.takeIf { DirectEmailSender.isValidEmail(it) }
                    } else null
                }.getOrNull()

            require(!candidateEmail.isNullOrBlank()) {
                "No verified recipient email found for ${record.recipientName}. Enter an email address to dispatch."
            }

            val settings = fetchEmailSettingsOnce()
            val (directConfig, secret) = preferencesManager?.readDirectEmailConfigAndSecret()
                ?: (com.example.core.DirectEmailConfig() to "")
            require(directConfig.isReadyForDirectSend) {
                "Direct SMTP / Resend / Brevo is not configured yet. Open 'Delivery Setup' tab to enable direct sending."
            }

            val cleanSubject = record.messageSubject.ifBlank { "Notification from ${settings.senderName}" }
            val cleanText = record.messageText.ifBlank { record.summaryPreview.orEmpty().ifBlank { cleanSubject } }
            val cleanHtml = record.messageHtml.ifBlank {
                "<html><body><p>${EmailNotificationEngine.escapeHtml(cleanText)}</p></body></html>"
            }

            val sendRes = DirectEmailSender.sendEmail(
                config = directConfig,
                secret = secret,
                payload = DirectEmailPayload(
                    fromName = settings.senderName,
                    fromEmail = settings.senderEmail,
                    replyToEmail = settings.replyToEmail,
                    toEmail = candidateEmail,
                    toName = record.recipientName,
                    subject = cleanSubject,
                    textBody = cleanText,
                    htmlBody = cleanHtml
                )
            )

            val nextStatus = if (sendRes.success) EmailDeliveryStatus.SENT else EmailDeliveryStatus.FAILED
            val errMsg = if (sendRes.success) "" else (sendRes.errorDetail ?: "Direct dispatch failed.").take(480)
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = nextStatus.wireValue
            updates["to"] = listOf(candidateEmail.take(150))
            updates["recipientEmail"] = candidateEmail.take(150)
            updates["deliveryMode"] = EmailDeliveryMode.TRIGGER_EMAIL_LIVE.wireValue
            updates["errorMessage"] = errMsg
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("mail").document(record.id).update(updates).await()

            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_EMAIL_DIRECT_${nextStatus.wireValue}",
                category = "SECURITY",
                severity = if (sendRes.success) "INFO" else "WARNING",
                targetId = record.id,
                details = "Direct send ${record.id} to $candidateEmail -> ${nextStatus.wireValue} via ${sendRes.providerSummary}"
            )

            Result.success(
                AdminEmailDispatchOutcome(
                    mailId = record.id,
                    finalStatus = nextStatus,
                    resolvedEmail = candidateEmail,
                    providerSummary = sendRes.providerSummary,
                    errorMessage = if (sendRes.success) null else errMsg
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDispatchPendingQueue(
        records: List<EmailOutboxRecord>,
        usersByUid: Map<String, UserProfile>
    ): Result<BulkEmailDispatchSummary> {
        return try {
            requireUserId()
            val (directConfig, _) = preferencesManager?.readDirectEmailConfigAndSecret()
                ?: (com.example.core.DirectEmailConfig() to "")
            require(directConfig.isReadyForDirectSend) {
                "Configure Direct SMTP or Resend/Brevo API in Delivery Setup first."
            }

            val targets = records.filter {
                it.status == EmailDeliveryStatus.QUEUED.wireValue ||
                    it.status == EmailDeliveryStatus.PENDING_RELAY.wireValue
            }
            var sent = 0
            var failed = 0
            var skipped = 0
            var lastErr: String? = null

            for (rec in targets) {
                val hintEmail = rec.recipientEmail?.takeIf { DirectEmailSender.isValidEmail(it) }
                    ?: rec.to.firstOrNull()?.takeIf { DirectEmailSender.isValidEmail(it) }
                    ?: usersByUid[rec.recipientUid]?.email?.takeIf { DirectEmailSender.isValidEmail(it) }
                val res = adminDispatchOutboxRecord(rec, hintEmail)
                res.onSuccess { outcome ->
                    if (outcome.finalStatus == EmailDeliveryStatus.SENT) sent++ else {
                        failed++
                        if (lastErr == null) lastErr = outcome.errorMessage
                    }
                }.onFailure { err ->
                    val msg = err.localizedMessage.orEmpty()
                    if (msg.contains("No verified recipient email", ignoreCase = true)) skipped++ else {
                        failed++
                        if (lastErr == null) lastErr = msg
                    }
                }
            }

            Result.success(
                BulkEmailDispatchSummary(
                    attempted = targets.size,
                    sentCount = sent,
                    failedCount = failed,
                    skippedNoEmailCount = skipped,
                    lastError = lastErr
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun adminUpdateEmailRecord(
        record: EmailOutboxRecord,
        nextStatus: EmailDeliveryStatus,
        resolvedEmail: String? = null,
        deliveryMode: EmailDeliveryMode? = null,
        errorMessage: String? = null
    ): Result<Unit> {
        val path = "mail/${record.id}"
        return try {
            requireUserId()
            val finalEmail = resolvedEmail?.trim()?.takeIf { it.contains("@") }?.take(150)
                ?: record.recipientEmail?.trim()?.takeIf { it.contains("@") }?.take(150)
                ?: record.to.firstOrNull()?.trim()?.takeIf { it.contains("@") }?.take(150)
            val updates = LinkedHashMap<String, Any>()
            updates["status"] = nextStatus.wireValue
            if (finalEmail != null) {
                updates["to"] = listOf(finalEmail)
                updates["recipientEmail"] = finalEmail
            }
            if (deliveryMode != null) {
                updates["deliveryMode"] = deliveryMode.wireValue
            }
            if (errorMessage != null) {
                updates["errorMessage"] = errorMessage.trim().take(500)
            }
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("mail").document(record.id).update(updates).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_EMAIL_STATUS_${nextStatus.wireValue}",
                category = "SECURITY",
                targetId = record.id,
                details = "Updated email ${record.id} (${record.eventType}) -> ${nextStatus.label} [to=${finalEmail ?: "unresolved"}]"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteEmailRecord(mailId: String): Result<Unit> {
        val path = "mail/$mailId"
        return try {
            requireUserId()
            db.collection("mail").document(mailId).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_EMAIL_RECORD_DELETED",
                category = "SECURITY",
                targetId = mailId,
                details = "Deleted email outbox record $mailId"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== CASE MARKETPLACE: REQUIREMENT POSTING & ADVOCATE BIDDING ====================

    fun observeOpenCaseRequirements(
        limit: Long = StorageScaleHelper.MARKET_PAGE_SIZE
    ): Flow<List<CaseRequirement>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "case_requirements"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", RequirementStatus.OPEN.wireValue)
                .limit(limit.coerceIn(10L, StorageScaleHelper.MARKET_MAX_WINDOW))
                .snapshots()
                .map { snap ->
                    snap.toObjects(CaseRequirement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyCaseRequirements(userId: String): Flow<List<CaseRequirement>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "case_requirements"
        emitAll(
            db.collection(path)
                .whereEqualTo("clientId", userId)
                .limit(StorageScaleHelper.ENQUIRIES_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CaseRequirement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAllCaseRequirementsForAdmin(): Flow<List<CaseRequirement>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "case_requirements"
        emitAll(
            db.collection(path)
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CaseRequirement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeBidsForRequirement(
        requirementId: String,
        ownerClientId: String,
        isAdmin: Boolean
    ): Flow<List<CaseBid>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || requirementId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "case_bids"
        val query = (if (isAdmin) {
            db.collection(path).whereEqualTo("requirementId", requirementId)
        } else {
            db.collection(path)
                .whereEqualTo("requirementId", requirementId)
                .whereEqualTo("clientId", ownerClientId)
        }).limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CaseBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyBids(advocateId: String): Flow<List<CaseBid>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || advocateId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "case_bids"
        emitAll(
            db.collection(path)
                .whereEqualTo("advocateId", advocateId)
                .limit(StorageScaleHelper.ENQUIRIES_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CaseBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAllBidsForAdmin(): Flow<List<CaseBid>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "case_bids"
        emitAll(
            db.collection(path)
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CaseBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun postOrUpdateCaseRequirement(
        editingRequirementId: String? = null,
        posterProfile: UserProfile?,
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
        complianceConfig: PlatformComplianceConfig
    ): Result<String> {
        val cleanTitle = title.trim().take(160)
        val cleanDesc = description.trim().take(3000)
        if (cleanTitle.length < 4) return Result.failure(IllegalArgumentException("Title must be at least 4 characters."))
        if (cleanDesc.length < 10) return Result.failure(IllegalArgumentException("Please describe your case requirement (min 10 characters)."))
        if (!complianceConfig.caseMarketEnabled) {
            return Result.failure(IllegalStateException("Case Market is currently paused by Super Admin."))
        }
        val safeMin = budgetMinInr.coerceIn(500L, 50_000_000L)
        val safeMax = if (budgetType == RequirementBudgetType.FIXED) safeMin else budgetMaxInr.coerceIn(safeMin, 50_000_000L)
        val cleanArea = practiceArea.trim().let { if (it.length < 2) "Civil" else it }.take(80)
        val cleanCity = city.trim().let { if (it.length < 2) "Surat" else it }.take(80)
        val cleanDistrict = district.trim().let { if (it.length < 2) cleanCity else it }.take(80)
        val cleanState = state.trim().let { if (it.length < 2) "Gujarat" else it }.take(80)
        val (safeLat, safeLon) = if (latitude == 0.0 && longitude == 0.0) {
            IndiaLegalDirectoryData.resolveCityCoords(cleanCity, cleanState)
        } else {
            latitude.coerceIn(-90.0, 90.0) to longitude.coerceIn(-180.0, 180.0)
        }
        val reqId = editingRequirementId?.takeIf { it.isNotBlank() }
            ?: "req_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "case_requirements/$reqId"
        return try {
            val uid = requireUserId()
            val roleStr = if (posterProfile?.role == UserRole.AGENT.wireValue) UserRole.AGENT.wireValue else UserRole.CLIENT.wireValue
            val displayName = posterProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: "Verified Client"

            if (editingRequirementId.isNullOrBlank()) {
                val existingOpenCount = db.collection("case_requirements")
                    .whereEqualTo("clientId", uid)
                    .get()
                    .await()
                    .documents
                    .count { it.getString("status") == RequirementStatus.OPEN.wireValue }
                val cap = complianceConfig.maxOpenRequirementsPerClient.coerceIn(1L, 50L)
                if (existingOpenCount >= cap) {
                    return Result.failure(IllegalStateException("Open requirement limit reached ($cap). Close or award an existing brief first."))
                }

                val payload = sanitizeMap(
                    mapOf(
                        "clientId" to uid,
                        "clientDisplayName" to displayName.take(120),
                        "postedByRole" to roleStr,
                        "agentId" to if (roleStr == UserRole.AGENT.wireValue) uid else null,
                        "agentName" to if (roleStr == UserRole.AGENT.wireValue) (posterProfile?.agencyName?.takeIf { it.isNotBlank() } ?: displayName).take(120) else null,
                        "title" to cleanTitle,
                        "practiceArea" to cleanArea,
                        "courtType" to courtType?.trim()?.takeIf { it.isNotBlank() }?.take(140),
                        "description" to cleanDesc,
                        "urgency" to urgency.wireValue,
                        "budgetType" to budgetType.wireValue,
                        "budgetMinInr" to safeMin,
                        "budgetMaxInr" to safeMax,
                        "city" to cleanCity,
                        "district" to cleanDistrict,
                        "state" to cleanState,
                        "latitude" to safeLat,
                        "longitude" to safeLon,
                        "sealAllBids" to (sealAllBids && complianceConfig.sealedBidsEnabled),
                        "status" to RequirementStatus.OPEN.wireValue,
                        "bidCount" to 0L,
                        "closingAtMillis" to closingAtMillis,
                        "platformPostingFeeInr" to complianceConfig.caseMarketPostingFeeInr.coerceIn(0L, 50_000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                db.collection("case_requirements").document(reqId).set(payload).await()
                sendNotification(
                    recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                    recipientRole = "ADMIN",
                    category = NotificationCategory.CASE_MARKET,
                    title = "New Case Requirement Posted",
                    body = "$cleanTitle ($cleanArea) posted from $cleanCity, $cleanState.",
                    senderNameOverride = displayName,
                    requirementId = reqId
                )
                queueTransactionalEmail(
                    eventType = EmailEventType.CASE_REQUIREMENT_POSTED,
                    recipientUid = uid,
                    recipientName = displayName,
                    recipientRole = roleStr,
                    headline = "Case Requirement Published: $cleanTitle",
                    introLine = "Your legal brief is now open on Case Market for verified Advocates to submit proposals. Platform posting fee: Rs. ${complianceConfig.caseMarketPostingFeeInr}.",
                    details = listOf(
                        "Requirement Title" to cleanTitle,
                        "Practice Area" to cleanArea,
                        "Jurisdiction" to "$cleanCity, $cleanState",
                        "Estimated Fee" to if (safeMin == safeMax) "Rs. $safeMin" else "Rs. $safeMin - Rs. $safeMax",
                        "Bid Privacy" to if (sealAllBids) "Sealed Bids Enabled" else "Open Merit Proposals"
                    ),
                    referenceId = reqId
                )
                recordAuditLog(
                    actorRole = roleStr,
                    action = "CASE_REQUIREMENT_POSTED",
                    category = "CASE_MARKET",
                    targetId = reqId,
                    details = "Published Case Market brief '$cleanTitle' ($cleanArea, $cleanCity)"
                )
            } else {
                val updates = sanitizeMap(
                    mapOf(
                        "title" to cleanTitle,
                        "practiceArea" to cleanArea,
                        "courtType" to courtType?.trim()?.takeIf { it.isNotBlank() }?.take(140),
                        "description" to cleanDesc,
                        "urgency" to urgency.wireValue,
                        "budgetType" to budgetType.wireValue,
                        "budgetMinInr" to safeMin,
                        "budgetMaxInr" to safeMax,
                        "city" to cleanCity,
                        "district" to cleanDistrict,
                        "state" to cleanState,
                        "latitude" to safeLat,
                        "longitude" to safeLon,
                        "sealAllBids" to (sealAllBids && complianceConfig.sealedBidsEnabled),
                        "closingAtMillis" to closingAtMillis,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                db.collection("case_requirements").document(reqId).update(updates).await()
                recordAuditLog(
                    actorRole = roleStr,
                    action = "CASE_REQUIREMENT_UPDATED",
                    category = "CASE_MARKET",
                    targetId = reqId,
                    details = "Updated open requirement '$cleanTitle'"
                )
            }
            Result.success(reqId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCaseRequirementStatus(
        requirement: CaseRequirement,
        nextStatus: RequirementStatus
    ): Result<Unit> {
        val path = "case_requirements/${requirement.id}"
        return try {
            requireUserId()
            db.collection("case_requirements").document(requirement.id).update(
                mapOf(
                    "status" to nextStatus.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            try {
                recordAuditLog(
                    actorRole = requirement.postedByRole,
                    action = "CASE_REQUIREMENT_${nextStatus.wireValue}",
                    category = "CASE_MARKET",
                    targetId = requirement.id,
                    details = "Changed requirement '${requirement.title}' status to ${nextStatus.label}"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "audit_logs")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCaseRequirementById(requirementId: String): Result<CaseRequirement?> {
        val cleanId = requirementId.trim()
        if (cleanId.isBlank()) return Result.success(null)
        val path = "case_requirements/$cleanId"
        return try {
            requireUserId()
            val snap = db.collection("case_requirements").document(cleanId).get().await()
            val req = if (snap.exists()) snap.toObject(CaseRequirement::class.java)?.copy(id = snap.id) else null
            Result.success(req)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun submitOrUpdateCaseBid(
        requirement: CaseRequirement,
        advocateProfile: AdvocateProfile?,
        userProfile: UserProfile?,
        advocateRating: Double,
        advocateReviewCount: Int,
        proposedFeeInr: Long,
        estimatedDays: Long,
        proposalSummary: String,
        proposedMilestones: List<ProposedBidMilestone>,
        isSealed: Boolean,
        complianceConfig: PlatformComplianceConfig
    ): Result<String> {
        val cleanSummary = proposalSummary.trim().take(2500)
        if (cleanSummary.length < 10) {
            return Result.failure(IllegalArgumentException("Proposal strategy summary must be at least 10 characters."))
        }
        val safeFee = proposedFeeInr.coerceIn(500L, 50_000_000L)
        val safeDays = estimatedDays.coerceIn(1L, 1825L)
        val path = "case_bids"
        return try {
            val uid = requireUserId()
            if (!complianceConfig.caseMarketEnabled) {
                return Result.failure(IllegalStateException("Case Market bidding is currently paused by Super Admin."))
            }
            if (requirement.status != RequirementStatus.OPEN.wireValue) {
                return Result.failure(IllegalStateException("This case requirement is no longer open for bidding."))
            }
            if (requirement.clientId == uid) {
                return Result.failure(IllegalStateException("You cannot bid on your own case requirement."))
            }
            val adv = advocateProfile
                ?: return Result.failure(IllegalStateException("Create your Advocate Directory Profile before placing bids."))
            val isVerified = VerificationStatus.fromWire(adv.verificationStatus) == VerificationStatus.VERIFIED
            if (complianceConfig.requireVerifiedAdvocateToBid && !isVerified) {
                return Result.failure(
                    IllegalStateException("Only Admin-verified Advocates can bid right now. Submit your Bar Council enrollment documents first.")
                )
            }

            val existingSnap = db.collection("case_bids")
                .whereEqualTo("advocateId", uid)
                .get()
                .await()
            val activeBidsCount = existingSnap.documents.count { doc ->
                val st = doc.getString("status")
                st == BidStatus.PENDING.wireValue || st == BidStatus.SHORTLISTED.wireValue
            }
            val matchingDoc = existingSnap.documents.firstOrNull {
                it.getString("requirementId") == requirement.id
            }
            val isNewCountedBid = matchingDoc == null ||
                matchingDoc.getString("status") == BidStatus.WITHDRAWN.wireValue
            val maxActive = complianceConfig.maxActiveBidsPerAdvocate.coerceIn(1L, 100L)
            if (isNewCountedBid && activeBidsCount >= maxActive) {
                return Result.failure(IllegalStateException("Active bid cap reached ($maxActive). Withdraw an older proposal first."))
            }

            val bidId = matchingDoc?.id
                ?: "bid_${UUID.randomUUID().toString().replace("-", "").take(18)}"

            val distanceKm = IndiaLegalDirectoryData.calculateDistanceKm(
                requirement.latitude,
                requirement.longitude,
                adv.latitude,
                adv.longitude
            )
            val chamberAddress = listOfNotNull(
                adv.chamberAddress?.trim()?.takeIf { it.isNotBlank() },
                adv.officeAddress.trim().takeIf { it.isNotBlank() },
                "${adv.city}, ${adv.district}, ${adv.state} ${adv.pinCode}".trim()
            ).distinct().joinToString(" • ").take(320).ifBlank { "${adv.city}, ${adv.state}" }

            val rawContact = adv.professionalContact?.trim()?.takeIf { it.isNotBlank() }
            val contactPhone = userProfile?.phone?.trim()?.takeIf { it.isNotBlank() }
                ?: rawContact?.takeUnless { it.contains("@") }
            val contactEmail = rawContact?.takeIf { it.contains("@") }
                ?: auth.currentUser?.email?.trim()?.takeIf { it.contains("@") }
                ?: userProfile?.email?.trim()?.takeIf { it.contains("@") }

            val normalizedMilestones = (if (proposedMilestones.isEmpty()) {
                listOf(
                    ProposedBidMilestone(
                        orderIndex = 1L,
                        title = "Complete Matter Engagement",
                        scopeDescription = cleanSummary.take(400),
                        amountInr = safeFee,
                        dueLabel = "$safeDays days"
                    )
                )
            } else {
                proposedMilestones.take(8)
            }).mapIndexed { index, m ->
                val cleanMsTitle = m.title.trim().let { if (it.length < 3) "Stage ${index + 1} Deliverable" else it }.take(120)
                val cleanMsScope = m.scopeDescription.trim().let { if (it.length < 5) cleanSummary.take(300) else it }.take(500)
                sanitizeMap(
                    mapOf(
                        "orderIndex" to (index + 1L),
                        "title" to cleanMsTitle,
                        "scopeDescription" to cleanMsScope,
                        "amountInr" to m.amountInr.coerceIn(500L, 50_000_000L),
                        "dueLabel" to m.dueLabel?.trim()?.takeIf { it.isNotBlank() }?.take(60)
                    )
                )
            }

            val safeAdvName = adv.fullName.trim().let { if (it.length < 2) "Enrolled Advocate" else it }.take(120)
            val safeChamber = chamberAddress.trim().let { if (it.length < 2) "${adv.city}, ${adv.state}" else it }.take(320)
            val sealedFinal = complianceConfig.sealedBidsEnabled && (isSealed || requirement.sealAllBids)
            val reqRef = db.collection("case_requirements").document(requirement.id)
            val bidRef = db.collection("case_bids").document(bidId)

            val safeAdvPhoto = adv.photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(StorageScaleHelper.MAX_INLINE_PHOTO_URL_CHARS)
            var bidOutcomeAction = "CASE_BID_SUBMITTED"
            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                // Only read bidRef when updating an existing bid owned by this advocate.
                // Reading a non-existent case_bids doc violates strict resource != null sealed-bid get rules (PERMISSION_DENIED).
                val liveBidSnap = if (matchingDoc != null) tx.get(bidRef) else null
                val currentStatus = reqSnap.getString("status") ?: RequirementStatus.CLOSED.wireValue
                if (currentStatus != RequirementStatus.OPEN.wireValue) {
                    throw IllegalStateException("This case requirement is already awarded or closed and can no longer accept bid changes.")
                }
                val currentBidCount = (reqSnap.getLong("bidCount") ?: 0L).coerceAtLeast(0L)
                val bidExistsInTx = liveBidSnap?.exists() == true
                val liveBidStatus = liveBidSnap?.getString("status")
                if (bidExistsInTx && (
                        liveBidStatus == BidStatus.AWARDED.wireValue ||
                            liveBidStatus == BidStatus.NOT_SELECTED.wireValue ||
                            liveBidStatus == BidStatus.MODERATED_REMOVED.wireValue
                        )
                ) {
                    throw IllegalStateException("This bid is already finalized (${BidStatus.fromWire(liveBidStatus).label}) and cannot be edited.")
                }
                val shouldIncrementCount = !bidExistsInTx || liveBidStatus == BidStatus.WITHDRAWN.wireValue
                val nextBidStatus = if (bidExistsInTx && liveBidStatus == BidStatus.SHORTLISTED.wireValue) {
                    BidStatus.SHORTLISTED.wireValue
                } else {
                    BidStatus.PENDING.wireValue
                }
                bidOutcomeAction = when {
                    !bidExistsInTx -> "CASE_BID_SUBMITTED"
                    liveBidStatus == BidStatus.WITHDRAWN.wireValue -> "CASE_BID_RESUBMITTED"
                    else -> "CASE_BID_UPDATED"
                }

                if (!bidExistsInTx) {
                    val createPayload = sanitizeMap(
                        mapOf(
                            "requirementId" to requirement.id,
                            "clientId" to requirement.clientId,
                            "advocateId" to uid,
                            "advocateName" to safeAdvName,
                            "advocatePhotoUrl" to safeAdvPhoto,
                            "advocateEnrollmentNumber" to adv.enrollmentNumber.trim().ifBlank { "PENDING" }.take(60),
                            "advocateRating" to advocateRating.coerceIn(0.0, 5.0),
                            "advocateTotalReviews" to advocateReviewCount.toLong().coerceAtLeast(0L),
                            "advocateVerified" to isVerified,
                            "advocateChamberAddress" to safeChamber,
                            "advocateCity" to adv.city.trim().ifBlank { "Surat" }.take(80),
                            "advocateDistrict" to adv.district.trim().ifBlank { "Surat" }.take(80),
                            "advocateState" to adv.state.trim().ifBlank { "Gujarat" }.take(80),
                            "advocateLatitude" to adv.latitude.coerceIn(-90.0, 90.0),
                            "advocateLongitude" to adv.longitude.coerceIn(-180.0, 180.0),
                            "advocateContactPhone" to contactPhone?.take(40),
                            "advocateContactEmail" to contactEmail?.take(150),
                            "distanceKmSnapshot" to distanceKm.coerceIn(0.0, 10000.0),
                            "proposedFeeInr" to safeFee,
                            "estimatedDays" to safeDays,
                            "proposalSummary" to cleanSummary,
                            "proposedMilestones" to normalizedMilestones,
                            "isSealed" to sealedFinal,
                            "status" to BidStatus.PENDING.wireValue,
                            "platformBidFeeInr" to complianceConfig.caseMarketBidFeeInr.coerceIn(0L, 50_000L),
                            "platformFeePercentSnapshot" to complianceConfig.caseMarketPlatformFeePercent.coerceIn(0.0, 25.0),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(bidRef, createPayload)
                } else {
                    val updatePayload = sanitizeMap(
                        mapOf(
                            "advocateName" to safeAdvName,
                            "advocatePhotoUrl" to safeAdvPhoto,
                            "advocateRating" to advocateRating.coerceIn(0.0, 5.0),
                            "advocateTotalReviews" to advocateReviewCount.toLong().coerceAtLeast(0L),
                            "advocateVerified" to isVerified,
                            "advocateChamberAddress" to safeChamber,
                            "advocateCity" to adv.city.trim().ifBlank { "Surat" }.take(80),
                            "advocateDistrict" to adv.district.trim().ifBlank { "Surat" }.take(80),
                            "advocateState" to adv.state.trim().ifBlank { "Gujarat" }.take(80),
                            "advocateLatitude" to adv.latitude.coerceIn(-90.0, 90.0),
                            "advocateLongitude" to adv.longitude.coerceIn(-180.0, 180.0),
                            "advocateContactPhone" to contactPhone?.take(40),
                            "advocateContactEmail" to contactEmail?.take(150),
                            "distanceKmSnapshot" to distanceKm.coerceIn(0.0, 10000.0),
                            "proposedFeeInr" to safeFee,
                            "estimatedDays" to safeDays,
                            "proposalSummary" to cleanSummary,
                            "proposedMilestones" to normalizedMilestones,
                            "isSealed" to sealedFinal,
                            "status" to nextBidStatus,
                            "platformBidFeeInr" to complianceConfig.caseMarketBidFeeInr.coerceIn(0L, 50_000L),
                            "platformFeePercentSnapshot" to complianceConfig.caseMarketPlatformFeePercent.coerceIn(0.0, 25.0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(bidRef, updatePayload)
                }

                if (shouldIncrementCount) {
                    tx.update(
                        reqRef,
                        mapOf(
                            "bidCount" to (currentBidCount + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            // Post-commit side effects must never roll back or misreport a committed bid
            try {
                val notifTitle = when (bidOutcomeAction) {
                    "CASE_BID_RESUBMITTED" -> "Re-Submitted Bid on '${requirement.title.take(36)}'"
                    "CASE_BID_UPDATED" -> "Updated Bid on '${requirement.title.take(38)}'"
                    else -> "New Bid on '${requirement.title.take(40)}'"
                }
                sendNotification(
                    recipientId = requirement.clientId,
                    recipientRole = requirement.postedByRole,
                    category = NotificationCategory.CASE_MARKET,
                    title = notifTitle,
                    body = "${adv.fullName} submitted a Rs. $safeFee proposal ($safeDays days • ${String.format("%.1f", distanceKm)} km away).",
                    senderNameOverride = adv.fullName,
                    requirementId = requirement.id,
                    bidId = bidId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "notifications")
            }
            try {
                queueTransactionalEmail(
                    eventType = EmailEventType.CASE_BID_RECEIVED,
                    recipientUid = requirement.clientId,
                    recipientName = requirement.clientDisplayName,
                    recipientRole = requirement.postedByRole,
                    headline = "New Advocate Proposal: Rs. $safeFee (${adv.fullName})",
                    introLine = "${adv.fullName} submitted a bid for your Case Market requirement '${requirement.title}'.",
                    details = listOf(
                        "Advocate" to adv.fullName,
                        "Proposed Fee" to "Rs. $safeFee",
                        "Estimated Timeline" to "$safeDays day(s)",
                        "Map Distance" to "${String.format("%.1f", distanceKm)} km",
                        "Chamber Location" to chamberAddress
                    ),
                    referenceId = bidId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "mail")
            }
            try {
                recordAuditLog(
                    actorRole = "ADVOCATE",
                    action = bidOutcomeAction,
                    category = "CASE_MARKET",
                    targetId = bidId,
                    details = "Bid Rs. $safeFee on req=${requirement.id} (sealed=$sealedFinal)"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "audit_logs")
            }
            Result.success(bidId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun withdrawCaseBid(
        bid: CaseBid,
        requirement: CaseRequirement?
    ): Result<Unit> {
        val path = "case_bids/${bid.id}"
        return try {
            requireUserId()
            val bidRef = db.collection("case_bids").document(bid.id)
            val reqRef = db.collection("case_requirements").document(bid.requirementId)
            var resolvedReqTitle = requirement?.title ?: bid.requirementId
            var resolvedClientId = requirement?.clientId ?: bid.clientId
            var resolvedClientRole = requirement?.postedByRole ?: "CLIENT"
            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                val bidSnap = tx.get(bidRef)
                if (!bidSnap.exists()) {
                    throw IllegalStateException("This bid could not be found.")
                }
                val bidStatus = BidStatus.fromWire(bidSnap.getString("status"))
                val reqStatus = RequirementStatus.fromWire(reqSnap.getString("status"))
                resolvedReqTitle = reqSnap.getString("title")?.takeIf { it.isNotBlank() } ?: resolvedReqTitle
                resolvedClientId = reqSnap.getString("clientId")?.takeIf { it.isNotBlank() } ?: resolvedClientId
                resolvedClientRole = reqSnap.getString("postedByRole")?.takeIf { it.isNotBlank() } ?: resolvedClientRole

                if (bidStatus == BidStatus.AWARDED || reqStatus == RequirementStatus.AWARDED) {
                    throw IllegalStateException("This case has already been awarded. Bids cannot be withdrawn after award.")
                }
                if (reqStatus != RequirementStatus.OPEN) {
                    throw IllegalStateException("This case requirement is no longer open; bids can no longer be withdrawn.")
                }
                if (bidStatus == BidStatus.WITHDRAWN) {
                    throw IllegalStateException("This bid is already withdrawn.")
                }
                if (!bidStatus.isActive()) {
                    throw IllegalStateException("This bid is already ${bidStatus.label} and cannot be withdrawn.")
                }

                val currentCount = (reqSnap.getLong("bidCount") ?: 0L).coerceAtLeast(0L)
                tx.update(
                    bidRef,
                    mapOf(
                        "status" to BidStatus.WITHDRAWN.wireValue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (currentCount > 0L) {
                    tx.update(
                        reqRef,
                        mapOf(
                            "bidCount" to (currentCount - 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            if (resolvedClientId.isNotBlank()) {
                try {
                    sendNotification(
                        recipientId = resolvedClientId,
                        recipientRole = resolvedClientRole,
                        category = NotificationCategory.CASE_MARKET,
                        title = "Bid Withdrawn on '${resolvedReqTitle.take(36)}'",
                        body = "${bid.advocateName.ifBlank { "An Advocate" }} withdrew their Rs. ${bid.proposedFeeInr} proposal.",
                        senderNameOverride = bid.advocateName,
                        requirementId = bid.requirementId,
                        bidId = bid.id
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, "notifications")
                }
            }
            try {
                recordAuditLog(
                    actorRole = "ADVOCATE",
                    action = "CASE_BID_WITHDRAWN",
                    category = "CASE_MARKET",
                    targetId = bid.id,
                    details = "Withdrew bid on '$resolvedReqTitle'"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "audit_logs")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declineCaseBid(
        bid: CaseBid,
        requirement: CaseRequirement,
        clientNote: String? = null
    ): Result<Unit> {
        val path = "case_bids/${bid.id}"
        return try {
            requireUserId()
            val bidStatus = BidStatus.fromWire(bid.status)
            if (bidStatus == BidStatus.AWARDED) {
                return Result.failure(IllegalStateException("Cannot decline an already awarded bid."))
            }
            if (!bidStatus.isActive()) {
                return Result.failure(IllegalStateException("Only active bids can be declined."))
            }
            val cleanNote = clientNote?.trim()?.takeIf { it.isNotBlank() }?.take(600)
            val updates = sanitizeMap(
                mapOf(
                    "status" to BidStatus.NOT_SELECTED.wireValue,
                    "clientNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("case_bids").document(bid.id).update(updates).await()
            try {
                val bodyNote = cleanNote?.let { " Note: $it" }.orEmpty()
                sendNotification(
                    recipientId = bid.advocateId,
                    recipientRole = "ADVOCATE",
                    category = NotificationCategory.CASE_MARKET,
                    title = "Proposal Not Selected",
                    body = "${requirement.clientDisplayName} declined your bid on '${requirement.title}'.${bodyNote}",
                    senderNameOverride = requirement.clientDisplayName,
                    requirementId = requirement.id,
                    bidId = bid.id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "notifications")
            }
            try {
                recordAuditLog(
                    actorRole = requirement.postedByRole,
                    action = "CASE_BID_DECLINED",
                    category = "CASE_MARKET",
                    targetId = bid.id,
                    details = "Declined bid by ${bid.advocateName} on '${requirement.title}'"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "audit_logs")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun shortlistCaseBid(
        bid: CaseBid,
        requirement: CaseRequirement,
        shortlist: Boolean,
        clientNote: String? = null
    ): Result<Unit> {
        val path = "case_bids/${bid.id}"
        return try {
            requireUserId()
            val nextStatus = if (shortlist) BidStatus.SHORTLISTED.wireValue else BidStatus.PENDING.wireValue
            val updates = sanitizeMap(
                mapOf(
                    "status" to nextStatus,
                    "clientNote" to clientNote?.trim()?.takeIf { it.isNotBlank() }?.take(600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("case_bids").document(bid.id).update(updates).await()
            if (shortlist) {
                try {
                    sendNotification(
                        recipientId = bid.advocateId,
                        recipientRole = "ADVOCATE",
                        category = NotificationCategory.CASE_MARKET,
                        title = "Bid Shortlisted!",
                        body = "${requirement.clientDisplayName} shortlisted your proposal for '${requirement.title}'.",
                        senderNameOverride = requirement.clientDisplayName,
                        requirementId = requirement.id,
                        bidId = bid.id
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, "notifications")
                }
                try {
                    queueTransactionalEmail(
                        eventType = EmailEventType.CASE_BID_SHORTLISTED,
                        recipientUid = bid.advocateId,
                        recipientName = bid.advocateName,
                        recipientRole = "ADVOCATE",
                        headline = "Your Bid Was Shortlisted: ${requirement.title}",
                        introLine = "${requirement.clientDisplayName} has shortlisted your proposal for final evaluation.",
                        details = listOf(
                            "Case Brief" to requirement.title,
                            "Your Proposed Fee" to "Rs. ${bid.proposedFeeInr}",
                            "Jurisdiction" to "${requirement.city}, ${requirement.state}"
                        ),
                        referenceId = bid.id,
                        explicitEmailOverride = bid.advocateContactEmail
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, "mail")
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically awards a winning Advocate's bid on Case Market:
     * 1. Creates a CONFIRMED LegalEnquiry with sourceRequirementId & sourceBidId.
     * 2. Pre-populates PROPOSED EngagementMilestones from the bid's milestone plan.
     * 3. Marks winning bid AWARDED & competing active bids NOT_SELECTED.
     * 4. Marks CaseRequirement AWARDED with linkedEnquiryId.
     */
    suspend fun awardCaseBidAndCreateWorkspace(
        requirement: CaseRequirement,
        winningBid: CaseBid,
        allRequirementBids: List<CaseBid>,
        actorProfile: UserProfile?
    ): Result<String> {
        val enquiryId = "enq_mkt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "case_requirements/${requirement.id}"
        return try {
            val uid = requireUserId()
            if (requirement.status != RequirementStatus.OPEN.wireValue) {
                return Result.failure(IllegalStateException("This case requirement is already closed or awarded."))
            }
            val participantList = listOfNotNull(
                requirement.clientId.takeIf { it.isNotBlank() },
                winningBid.advocateId.takeIf { it.isNotBlank() },
                requirement.agentId?.takeIf { it.isNotBlank() }
            ).distinct()

            val effectiveMilestones = if (winningBid.proposedMilestones.isNotEmpty()) {
                winningBid.proposedMilestones
            } else {
                listOf(
                    ProposedBidMilestone(
                        orderIndex = 1L,
                        title = "Retainer & Legal Execution",
                        scopeDescription = winningBid.proposalSummary.take(400),
                        amountInr = winningBid.proposedFeeInr.coerceAtLeast(500L),
                        dueLabel = "${winningBid.estimatedDays} days"
                    )
                )
            }
            val milestoneSummaryText = "${effectiveMilestones.size} milestone(s) scheduled • Est. ${winningBid.estimatedDays} days (Case Market Award)".take(800)

            val safeEnqSubject = requirement.title.trim().let { if (it.length < 3) "Case Market Engagement" else it }.take(180)
            val safeEnqArea = requirement.practiceArea.trim().let { if (it.length < 2) "Civil" else it }.take(80)
            val safeEnqState = requirement.state.trim().let { if (it.length < 2) "Gujarat" else it }.take(80)
            val safeEnqDistrict = requirement.district.trim().let { if (it.length < 2) requirement.city.trim().let { c -> if (c.length < 2) "Surat" else c } else it }.take(80)

            val batch = db.batch()
            val enqPayload = sanitizeMap(
                mapOf(
                    "clientId" to requirement.clientId,
                    "clientName" to requirement.clientDisplayName.ifBlank { actorProfile?.displayName ?: "Client" }.take(120),
                    "clientPhotoUrl" to actorProfile?.photoUrl?.takeIf { it.isNotBlank() },
                    "advocateId" to winningBid.advocateId,
                    "advocateName" to winningBid.advocateName.ifBlank { "Advocate" }.take(120),
                    "advocatePhotoUrl" to winningBid.advocatePhotoUrl?.takeIf { it.isNotBlank() },
                    "agentId" to requirement.agentId?.takeIf { it.isNotBlank() },
                    "agentName" to requirement.agentName?.takeIf { it.isNotBlank() },
                    "subject" to safeEnqSubject,
                    "practiceArea" to safeEnqArea,
                    "description" to "${requirement.description}\n\n[Awarded Proposal Summary]\n${winningBid.proposalSummary}".take(2500),
                    "state" to safeEnqState,
                    "district" to safeEnqDistrict,
                    "courtName" to requirement.courtType?.takeIf { it.isNotBlank() }?.take(150),
                    "preferredChannel" to "IN_APP_CHAT",
                    "status" to EnquiryStatus.CONFIRMED.wireValue,
                    "advocateResponse" to winningBid.proposalSummary.take(1500),
                    "milestoneSummary" to milestoneSummaryText,
                    "feeEstimateInr" to winningBid.proposedFeeInr.coerceIn(500L, 50_000_000L),
                    "agreementStatus" to AgreementStatus.DRAFT.wireValue,
                    "agreementTerms" to "DIGITAL LEGAL ENGAGEMENT AGREEMENT (IT Act 2000 & BCI Rule 36)\nMatter: $safeEnqSubject\nClient: ${requirement.clientDisplayName}\nAdvocate: ${winningBid.advocateName} (${winningBid.advocateEnrollmentNumber})\nAgreed Total Estimate: Rs. ${winningBid.proposedFeeInr} across ${effectiveMilestones.size} milestone(s).",
                    "maxRevisions" to 2L,
                    "consentDeclared" to true,
                    "participantUids" to participantList,
                    "sourceRequirementId" to requirement.id,
                    "sourceBidId" to winningBid.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val enqRef = db.collection("enquiries").document(enquiryId)
            batch.set(enqRef, enqPayload)

            effectiveMilestones.take(8).forEachIndexed { idx, m ->
                val msId = "ms_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val msRef = enqRef.collection("milestones").document(msId)
                val safeMsTitle = m.title.trim().let { if (it.length < 3) "Stage ${idx + 1} Deliverable" else it }.take(140)
                val safeMsScope = m.scopeDescription.trim().let {
                    if (it.length < 5) winningBid.proposalSummary.trim().let { s -> if (s.length < 5) "Legal milestone execution deliverable" else s }.take(400) else it
                }.take(1500)
                val msPayload = sanitizeMap(
                    mapOf(
                        "enquiryId" to enquiryId,
                        "clientId" to requirement.clientId,
                        "advocateId" to winningBid.advocateId,
                        "orderIndex" to (idx + 1L),
                        "title" to safeMsTitle,
                        "scopeDescription" to safeMsScope,
                        "amountInr" to m.amountInr.coerceIn(500L, 50_000_000L),
                        "dueLabel" to m.dueLabel?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                        "status" to MilestoneStatus.PROPOSED.wireValue,
                        "revisionsUsed" to 0L,
                        "maxRevisions" to 2L,
                        "participantUids" to participantList,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(msRef, msPayload)
            }

            batch.update(
                db.collection("case_bids").document(winningBid.id),
                mapOf(
                    "status" to BidStatus.AWARDED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            allRequirementBids
                .filter { it.id != winningBid.id && BidStatus.fromWire(it.status).isActive() }
                .forEach { otherBid ->
                    batch.update(
                        db.collection("case_bids").document(otherBid.id),
                        mapOf(
                            "status" to BidStatus.NOT_SELECTED.wireValue,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

            batch.update(
                db.collection("case_requirements").document(requirement.id),
                mapOf(
                    "status" to RequirementStatus.AWARDED.wireValue,
                    "awardedBidId" to winningBid.id,
                    "awardedAdvocateId" to winningBid.advocateId,
                    "linkedEnquiryId" to enquiryId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            sendNotification(
                recipientId = winningBid.advocateId,
                recipientRole = "ADVOCATE",
                category = NotificationCategory.CASE_MARKET,
                title = "Congratulations! Case Awarded",
                body = "${requirement.clientDisplayName} awarded you '${requirement.title}' (Rs. ${winningBid.proposedFeeInr}). Matter Workspace is ready.",
                senderNameOverride = requirement.clientDisplayName,
                enquiryId = enquiryId,
                requirementId = requirement.id,
                bidId = winningBid.id
            )
            sendNotification(
                recipientId = ADMIN_NOTIFICATION_RECIPIENT,
                recipientRole = "ADMIN",
                category = NotificationCategory.CASE_MARKET,
                title = "Case Market Bid Awarded",
                body = "${requirement.title} awarded to ${winningBid.advocateName} (Rs. ${winningBid.proposedFeeInr}).",
                enquiryId = enquiryId,
                requirementId = requirement.id,
                bidId = winningBid.id
            )
            allRequirementBids
                .filter { it.id != winningBid.id && BidStatus.fromWire(it.status).isActive() }
                .forEach { loser ->
                    sendNotification(
                        recipientId = loser.advocateId,
                        recipientRole = "ADVOCATE",
                        category = NotificationCategory.CASE_MARKET,
                        title = "Case Requirement Awarded",
                        body = "'${requirement.title}' has been awarded to another Advocate. Your bid was not selected.",
                        requirementId = requirement.id,
                        bidId = loser.id
                    )
                }

            queueTransactionalEmail(
                eventType = EmailEventType.CASE_BID_AWARDED,
                recipientUid = winningBid.advocateId,
                recipientName = winningBid.advocateName,
                recipientRole = "ADVOCATE",
                headline = "Bid Awarded & Workspace Created: ${requirement.title}",
                introLine = "You have been awarded this legal matter. Please sign the Draft Digital Engagement Agreement and begin Milestone 1.",
                details = listOf(
                    "Matter Title" to requirement.title,
                    "Client" to requirement.clientDisplayName,
                    "Agreed Fee" to "Rs. ${winningBid.proposedFeeInr}",
                    "Auto-Created Milestones" to "${effectiveMilestones.size}",
                    "Workspace ID" to enquiryId
                ),
                referenceId = enquiryId,
                explicitEmailOverride = winningBid.advocateContactEmail
            )
            queueTransactionalEmail(
                eventType = EmailEventType.CASE_BID_AWARDED,
                recipientUid = uid,
                recipientName = requirement.clientDisplayName,
                recipientRole = requirement.postedByRole,
                headline = "Advocate Selected & Workspace Ready: ${winningBid.advocateName}",
                introLine = "Your Case Market brief has transitioned to an active Matter Workspace with pre-scheduled milestones.",
                details = listOf(
                    "Matter Title" to requirement.title,
                    "Selected Advocate" to winningBid.advocateName,
                    "Agreed Fee" to "Rs. ${winningBid.proposedFeeInr}",
                    "Chamber Address" to winningBid.advocateChamberAddress
                ),
                referenceId = enquiryId
            )
            recordAuditLog(
                actorRole = requirement.postedByRole,
                action = "CASE_BID_AWARDED",
                category = "CASE_MARKET",
                severity = "INFO",
                targetId = enquiryId,
                details = "Awarded req=${requirement.id} bid=${winningBid.id} to ${winningBid.advocateName} (Rs. ${winningBid.proposedFeeInr}); created workspace=$enquiryId"
            )
            Result.success(enquiryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminModerateCaseRequirement(
        requirement: CaseRequirement,
        newStatus: RequirementStatus,
        reason: String
    ): Result<Unit> {
        val path = "case_requirements/${requirement.id}"
        return try {
            requireUserId()
            val cleanReason = reason.trim().ifBlank { "Moderated by Super Admin under Case Market policy." }.take(600)
            db.collection("case_requirements").document(requirement.id).update(
                mapOf(
                    "status" to newStatus.wireValue,
                    "moderationReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (newStatus == RequirementStatus.MODERATED_REMOVED || newStatus == RequirementStatus.OPEN) {
                val bidSnap = db.collection("case_bids")
                    .whereEqualTo("requirementId", requirement.id)
                    .get()
                    .await()
                val batch = db.batch()
                var changedBids = 0
                bidSnap.documents.forEach { doc ->
                    val curBidSt = doc.getString("status")
                    if (newStatus == RequirementStatus.MODERATED_REMOVED &&
                        (curBidSt == BidStatus.PENDING.wireValue || curBidSt == BidStatus.SHORTLISTED.wireValue)
                    ) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "status" to BidStatus.MODERATED_REMOVED.wireValue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        changedBids++
                    } else if (newStatus == RequirementStatus.OPEN &&
                        curBidSt == BidStatus.MODERATED_REMOVED.wireValue
                    ) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "status" to BidStatus.PENDING.wireValue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        changedBids++
                    }
                }
                if (changedBids > 0) {
                    batch.commit().await()
                }
            }
            sendNotification(
                recipientId = requirement.clientId,
                recipientRole = requirement.postedByRole,
                category = NotificationCategory.CASE_MARKET,
                title = "Case Market Brief ${newStatus.label}",
                body = "Your brief '${requirement.title}' status was updated by Super Admin: $cleanReason",
                senderNameOverride = "Super Admin Compliance Desk",
                requirementId = requirement.id
            )
            queueTransactionalEmail(
                eventType = EmailEventType.CASE_REQUIREMENT_MODERATED,
                recipientUid = requirement.clientId,
                recipientName = requirement.clientDisplayName,
                recipientRole = requirement.postedByRole,
                headline = "Case Requirement Status Updated (${newStatus.label})",
                introLine = "A Super Admin moderation action was applied to your Case Market brief '${requirement.title}'.",
                details = listOf(
                    "Requirement Title" to requirement.title,
                    "New Status" to newStatus.label,
                    "Admin Note / Reason" to cleanReason
                ),
                referenceId = requirement.id
            )
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_MODERATED_CASE_REQUIREMENT",
                category = "CASE_MARKET",
                severity = "HIGH",
                targetId = requirement.id,
                details = "Set req=${requirement.id} -> ${newStatus.wireValue}: $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteCaseRequirementAndBids(requirement: CaseRequirement): Result<Unit> {
        val path = "case_requirements/${requirement.id}"
        return try {
            requireUserId()
            val bidDocs = db.collection("case_bids")
                .whereEqualTo("requirementId", requirement.id)
                .get()
                .await()
                .documents
                .map { it.reference }
            if (bidDocs.isNotEmpty()) {
                deleteDocumentRefsInChunks(bidDocs)
            }
            db.collection("case_requirements").document(requirement.id).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_DELETED_CASE_REQUIREMENT",
                category = "CASE_MARKET",
                severity = "HIGH",
                targetId = requirement.id,
                details = "Deleted requirement '${requirement.title}' + ${bidDocs.size} linked bid(s)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== ADMIN PROFILE, ROLE PROMOTION & USER/ADMIN PROVISIONING ====================

    fun observeMyAdminProfile(uid: String): Flow<AdminRoleDoc?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-admin profile stream." }
        val path = "admins/$uid"
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AdminRoleDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logFirestoreErrors(currentUid, OperationType.GET, path)
        )
    }

    fun observeAllAdmins(): Flow<List<AdminRoleDoc>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("admins")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminRoleDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<AdminRoleDoc> { it.isPrimary }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "admins")
        )
    }

    fun observeAdminInvites(): Flow<List<AdminInviteRecord>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("admin_invites")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminInviteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "admin_invites")
        )
    }

    fun observePreRegisteredUsers(): Flow<List<PreRegisteredUserRecord>> = flow {
        val currentUid = requireUserId()
        emitAll(
            db.collection("pre_registered_users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PreRegisteredUserRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "pre_registered_users")
        )
    }

    /**
     * Runs once after login to claim any verified-email Admin Invite or Pre-Registered User
     * profile provisioned by an Admin, and to sync verified Firebase Auth email changes.
     */
    suspend fun claimPendingOnboardingAndSyncEmail(): Result<String?> {
        val initialUser = auth.currentUser ?: return Result.success(null)
        val prevEmail = initialUser.email?.trim()?.lowercase().orEmpty()
        val prevVerified = initialUser.isEmailVerified
        try {
            initialUser.reload().await()
            val reloaded = auth.currentUser
            if (reloaded != null) {
                val newEmail = reloaded.email?.trim()?.lowercase().orEmpty()
                val claimsChanged = newEmail != prevEmail || reloaded.isEmailVerified != prevVerified
                // Only force-rotate the JWT when claims changed or cached token is missing/near expiry
                val tokenResult = runCatching { reloaded.getIdToken(false).await() }.getOrNull()
                val expSeconds = tokenResult?.expirationTimestamp ?: 0L
                val nowSeconds = System.currentTimeMillis() / 1000L
                val needsForceRefresh = claimsChanged || tokenResult == null || (expSeconds - nowSeconds) < 300L
                if (needsForceRefresh) {
                    reloaded.getIdToken(true).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Continue safely if offline; Firestore rules still validate verified JWT claims server-side
        }
        val user = auth.currentUser ?: return Result.success(null)
        val uid = user.uid
        val normalizedEmail = user.email?.trim()?.lowercase().orEmpty()
        if (normalizedEmail.isBlank()) return Result.success(null)
        val activationNotes = mutableListOf<String>()

        return try {
            // 1. Sync verified auth email into existing /admins/{uid} and /users/{uid}
            if (user.isEmailVerified) {
                runCatching {
                    val adminRef = db.collection("admins").document(uid)
                    val adminSnap = adminRef.get().await()
                    if (adminSnap.exists()) {
                        val stored = adminSnap.getString("email").orEmpty()
                        if (!stored.equals(normalizedEmail, ignoreCase = true)) {
                            adminRef.update(
                                mapOf(
                                    "email" to normalizedEmail.take(150),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
                runCatching {
                    val userRef = db.collection("users").document(uid)
                    val userSnap = userRef.get().await()
                    if (userSnap.exists()) {
                        val stored = userSnap.getString("email").orEmpty()
                        if (!stored.equals(normalizedEmail, ignoreCase = true)) {
                            userRef.update(
                                mapOf(
                                    "email" to normalizedEmail.take(150),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }

                // 2. Claim PENDING Super Admin Invite matching verified email
                val pendingInvites = runCatching {
                    db.collection("admin_invites")
                        .whereEqualTo("email", normalizedEmail)
                        .get()
                        .await()
                        .toObjects(AdminInviteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "PENDING" }
                }.getOrDefault(emptyList())

                val activeInvite = pendingInvites.firstOrNull()
                if (activeInvite != null) {
                    val adminRef = db.collection("admins").document(uid)
                    val adminExists = runCatching { adminRef.get().await().exists() }.getOrDefault(false)
                    if (!adminExists) {
                        val adminPayload = sanitizeMap(
                            mapOf(
                                "userId" to uid,
                                "email" to normalizedEmail.take(150),
                                "displayName" to activeInvite.displayName.ifBlank { user.displayName ?: "Super Admin" }.take(100),
                                "phone" to activeInvite.phone?.take(25),
                                "designation" to activeInvite.designation.ifBlank { "Super Administrator" }.take(100),
                                "alertEmail" to normalizedEmail.take(150),
                                "city" to activeInvite.city?.take(80),
                                "district" to activeInvite.district?.take(80),
                                "state" to activeInvite.state?.take(80),
                                "grantedBy" to activeInvite.grantedByEmail.take(150),
                                "inviteId" to activeInvite.id,
                                "isPrimary" to false,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        adminRef.set(adminPayload).await()
                    }
                    db.collection("admin_invites").document(activeInvite.id).update(
                        mapOf(
                            "status" to "CLAIMED",
                            "claimedUid" to uid,
                            "claimedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    activationNotes += "Super Admin privileges activated for $normalizedEmail."
                }

                // 3. Claim PENDING Pre-Registered User profile matching verified email
                val pendingPreRegs = runCatching {
                    db.collection("pre_registered_users")
                        .whereEqualTo("email", normalizedEmail)
                        .get()
                        .await()
                        .toObjects(PreRegisteredUserRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "PENDING" }
                }.getOrDefault(emptyList())

                val activePreReg = pendingPreRegs.firstOrNull()
                if (activePreReg != null) {
                    val userRef = db.collection("users").document(uid)
                    val userSnap = userRef.get().await()
                    val isNowAdmin = runCatching { db.collection("admins").document(uid).get().await().exists() }.getOrDefault(false) ||
                        normalizedEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                    val safeRole = if (activePreReg.role == "ADMIN" && isNowAdmin) "ADMIN"
                    else activePreReg.role.takeIf { it in listOf("CLIENT", "ADVOCATE", "AGENT") } ?: "CLIENT"

                    if (!userSnap.exists()) {
                        val userPayload = sanitizeMap(
                            mapOf(
                                "userId" to uid,
                                "displayName" to activePreReg.displayName.ifBlank { user.displayName ?: "Hire Advocate User" }.take(100),
                                "email" to normalizedEmail.take(150),
                                "phone" to activePreReg.phone?.take(25),
                                "role" to safeRole,
                                "accountStatus" to activePreReg.accountStatus.takeIf { it in listOf("ACTIVE", "SUSPENDED") }.orEmpty().ifBlank { "ACTIVE" },
                                "preferredLanguage" to activePreReg.preferredLanguage.takeIf { it in listOf("EN", "GU", "HI") }.orEmpty().ifBlank { "EN" },
                                "city" to activePreReg.city?.take(80),
                                "district" to activePreReg.district?.take(80),
                                "state" to activePreReg.state?.take(80),
                                "photoUrl" to user.photoUrl?.toString()?.take(140000),
                                "consentAccepted" to true,
                                "blockedUserIds" to emptyList<String>(),
                                "favoriteAdvocateIds" to emptyList<String>(),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        userRef.set(userPayload).await()
                    }
                    db.collection("pre_registered_users").document(activePreReg.id).update(
                        mapOf(
                            "status" to "CLAIMED",
                            "claimedUid" to uid,
                            "claimedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    activationNotes += "Pre-registered $safeRole profile linked to your account."
                }
            }
            Result.success(activationNotes.takeIf { it.isNotEmpty() }?.joinToString(" "))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveMyAdminProfile(
        displayName: String,
        phone: String?,
        designation: String,
        bio: String?,
        alertEmail: String?,
        city: String?,
        district: String?,
        state: String?,
        photoUrl: String?,
        preferredLanguage: String = "EN"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "admins/$uid"
        return try {
            val cleanName = displayName.trim()
            require(cleanName.length in 1..100) { "Admin display name is required (1–100 chars)." }
            val cleanDesignation = designation.trim().ifBlank { "Super Administrator" }.take(100)
            val cleanAlertEmail = alertEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            if (cleanAlertEmail != null) {
                require(isValidEmailAddress(cleanAlertEmail)) {
                    "Operational alert email must be a valid email address."
                }
            }

            // Update Firebase Auth displayName
            updateAuthDisplayName(cleanName)

            val authUser = auth.currentUser
            val authEmail = currentUserEmail().trim().lowercase().take(150)
            val isVerifiedSession = authUser?.isEmailVerified == true
            val cleanPhone = phone?.trim()?.takeIf { it.isNotBlank() }?.take(25)
            val cleanBio = bio?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val cleanCity = city?.trim()?.takeIf { it.isNotBlank() }?.take(80)
            val cleanDistrict = district?.trim()?.takeIf { it.isNotBlank() }?.take(80)
            val cleanState = state?.trim()?.takeIf { it.isNotBlank() }?.take(80)
            val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(140000)

            val adminRef = db.collection("admins").document(uid)
            val adminSnap = adminRef.get().await()
            if (adminSnap.exists()) {
                val updates = LinkedHashMap<String, Any>()
                val existingDocEmail = adminSnap.getString("email").orEmpty()
                updates["displayName"] = cleanName.take(100)
                if (isVerifiedSession || existingDocEmail.isBlank()) {
                    updates["email"] = authEmail
                }
                updates["designation"] = cleanDesignation
                if (cleanPhone != null) updates["phone"] = cleanPhone else if (adminSnap.contains("phone")) updates["phone"] = FieldValue.delete()
                if (cleanBio != null) updates["bio"] = cleanBio else if (adminSnap.contains("bio")) updates["bio"] = FieldValue.delete()
                if (cleanAlertEmail != null) updates["alertEmail"] = cleanAlertEmail else if (adminSnap.contains("alertEmail")) updates["alertEmail"] = FieldValue.delete()
                if (cleanCity != null) updates["city"] = cleanCity else if (adminSnap.contains("city")) updates["city"] = FieldValue.delete()
                if (cleanDistrict != null) updates["district"] = cleanDistrict else if (adminSnap.contains("district")) updates["district"] = FieldValue.delete()
                if (cleanState != null) updates["state"] = cleanState else if (adminSnap.contains("state")) updates["state"] = FieldValue.delete()
                if (cleanPhoto != null) updates["photoUrl"] = cleanPhoto else if (adminSnap.contains("photoUrl")) updates["photoUrl"] = FieldValue.delete()
                updates["updatedAt"] = FieldValue.serverTimestamp()
                adminRef.update(updates).await()
            } else {
                val isPrimary = authEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                val payload = sanitizeMap(
                    mapOf(
                        "userId" to uid,
                        "email" to authEmail,
                        "displayName" to cleanName.take(100),
                        "phone" to cleanPhone,
                        "designation" to cleanDesignation,
                        "bio" to cleanBio,
                        "alertEmail" to (cleanAlertEmail ?: authEmail),
                        "city" to cleanCity,
                        "district" to cleanDistrict,
                        "state" to cleanState,
                        "photoUrl" to cleanPhoto,
                        "grantedBy" to BOOTSTRAPPED_ADMIN_EMAIL,
                        "isPrimary" to isPrimary,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                adminRef.set(payload).await()
            }

            // Mirror shared profile details onto /users/{uid} for seamless User View parity
            runCatching {
                val userRef = db.collection("users").document(uid)
                val userSnap = userRef.get().await()
                val safeLang = preferredLanguage.takeIf { it in listOf("EN", "GU", "HI") } ?: "EN"
                if (userSnap.exists()) {
                    val userUpdates = LinkedHashMap<String, Any>()
                    val existingUserEmail = userSnap.getString("email").orEmpty()
                    userUpdates["displayName"] = cleanName.take(100)
                    if (isVerifiedSession || existingUserEmail.isBlank()) {
                        userUpdates["email"] = authEmail
                    }
                    userUpdates["preferredLanguage"] = safeLang
                    if (cleanPhone != null) userUpdates["phone"] = cleanPhone else if (userSnap.contains("phone")) userUpdates["phone"] = FieldValue.delete()
                    if (cleanCity != null) userUpdates["city"] = cleanCity else if (userSnap.contains("city")) userUpdates["city"] = FieldValue.delete()
                    if (cleanDistrict != null) userUpdates["district"] = cleanDistrict else if (userSnap.contains("district")) userUpdates["district"] = FieldValue.delete()
                    if (cleanState != null) userUpdates["state"] = cleanState else if (userSnap.contains("state")) userUpdates["state"] = FieldValue.delete()
                    if (cleanPhoto != null) userUpdates["photoUrl"] = cleanPhoto else if (userSnap.contains("photoUrl")) userUpdates["photoUrl"] = FieldValue.delete()
                    userUpdates["updatedAt"] = FieldValue.serverTimestamp()
                    userRef.update(userUpdates).await()
                } else {
                    userRef.set(
                        sanitizeMap(
                            mapOf(
                                "userId" to uid,
                                "displayName" to cleanName.take(100),
                                "email" to authEmail,
                                "phone" to cleanPhone,
                                "role" to "ADMIN",
                                "accountStatus" to "ACTIVE",
                                "preferredLanguage" to safeLang,
                                "city" to cleanCity,
                                "district" to cleanDistrict,
                                "state" to cleanState,
                                "photoUrl" to cleanPhoto,
                                "consentAccepted" to true,
                                "blockedUserIds" to emptyList<String>(),
                                "favoriteAdvocateIds" to emptyList<String>(),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    ).await()
                }
            }

            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_PROFILE_UPDATED",
                category = "SECURITY",
                targetId = uid,
                details = "Admin updated profile '$cleanName' ($cleanDesignation)."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncVerifiedAuthEmailToProfile(expectedPendingEmail: String? = null): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        val uid = user.uid
        return try {
            try {
                user.reload().await()
                val current = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
                current.getIdToken(true).await()
            } catch (e: CancellationException) {
                throw e
            } catch (authErr: Exception) {
                if (isTokenInvalidatedAuthException(authErr)) {
                    return Result.failure(
                        SessionExpiredAfterSecurityChangeException(
                            "Firebase verified your email change and expired the old session token. Sign out and sign back in with your new email address."
                        )
                    )
                }
                return Result.failure(
                    IllegalStateException(mapFirebaseAuthException(authErr, "Failed to reload Firebase Auth session."), authErr)
                )
            }

            val refreshed = auth.currentUser ?: user
            val latestEmail = refreshed.email?.trim()?.lowercase().orEmpty()
            require(isValidEmailAddress(latestEmail)) { "No valid email found on current session." }
            val cleanExpected = expectedPendingEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }

            if (!refreshed.isEmailVerified) {
                return Result.failure(
                    IllegalStateException(
                        "Email '$latestEmail' is not verified yet. Open the verification link sent to your inbox (check Spam/Promotions), then tap 'Verify & Sync'."
                    )
                )
            }
            if (cleanExpected != null && !latestEmail.equals(cleanExpected, ignoreCase = true)) {
                return Result.failure(
                    IllegalStateException(
                        "Verification pending for '$cleanExpected' — active email is still '$latestEmail'. Click the link in '$cleanExpected' first, then tap 'Verify & Sync Now'."
                    )
                )
            }

            val adminRef = db.collection("admins").document(uid)
            val adminSnap = adminRef.get().await()
            if (adminSnap.exists() && !adminSnap.getString("email").orEmpty().equals(latestEmail, ignoreCase = true)) {
                adminRef.update(
                    mapOf(
                        "email" to latestEmail.take(150),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists() && !userSnap.getString("email").orEmpty().equals(latestEmail, ignoreCase = true)) {
                userRef.update(
                    mapOf(
                        "email" to latestEmail.take(150),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_EMAIL_SYNCED",
                category = "SECURITY",
                severity = "HIGH",
                targetId = uid,
                details = "Synced verified Auth email ($latestEmail) to Admin & User profiles."
            )
            Result.success(latestEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "admins/$uid")
            Result.failure(e)
        }
    }

    suspend fun adminCreateUserOrAdmin(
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
        temporaryPassword: String?
    ): Result<String> {
        val actorUid = requireUserId()
        val actorEmail = currentUserEmail().trim().lowercase()
        val cleanName = displayName.trim()
        val cleanEmail = email.trim().lowercase()
        val safeStatus = accountStatus.uppercase().takeIf { it in listOf("ACTIVE", "SUSPENDED") } ?: "ACTIVE"
        val safeLang = preferredLanguage.uppercase().takeIf { it in listOf("EN", "GU", "HI") } ?: "EN"

        return try {
            require(cleanName.length in 1..100) { "Full name is required (1–100 chars)." }
            require(cleanEmail.length in 3..150 && cleanEmail.contains("@")) { "Valid email address is required." }

            if (onboardingMode == AdminAccountOnboardingMode.TEMP_PASSWORD) {
                val pwd = temporaryPassword?.trim().orEmpty()
                require(pwd.length >= 8) { "Temporary password must be at least 8 characters." }
                val authCreateResult = provisionUserLoginViaSecondaryApp(
                    context = context,
                    email = cleanEmail,
                    temporaryPassword = pwd,
                    displayName = cleanName
                )
                val newUid = authCreateResult.getOrElse { return Result.failure(it) }
                val userPayload = sanitizeMap(
                    mapOf(
                        "userId" to newUid,
                        "displayName" to cleanName.take(100),
                        "email" to cleanEmail.take(150),
                        "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                        "role" to role.wireValue,
                        "accountStatus" to safeStatus,
                        "preferredLanguage" to safeLang,
                        "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                        "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                        "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                        "consentAccepted" to true,
                        "blockedUserIds" to emptyList<String>(),
                        "favoriteAdvocateIds" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                db.collection("users").document(newUid).set(userPayload).await()

                if (role == ProvisionableRole.ADMIN) {
                    val adminPayload = sanitizeMap(
                        mapOf(
                            "userId" to newUid,
                            "email" to cleanEmail.take(150),
                            "displayName" to cleanName.take(100),
                            "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                            "designation" to designation?.trim()?.takeIf { it.isNotBlank() }?.take(100).orEmpty().ifBlank { "Super Administrator" },
                            "alertEmail" to cleanEmail.take(150),
                            "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "grantedBy" to actorEmail.take(150),
                            "isPrimary" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    db.collection("admins").document(newUid).set(adminPayload).await()
                }

                queueTransactionalEmail(
                    eventType = EmailEventType.SECURITY_ALERT,
                    recipientUid = newUid,
                    recipientName = cleanName,
                    recipientRole = role.wireValue,
                    explicitEmailOverride = cleanEmail,
                    headline = "New ${role.label} Account Provisioned",
                    introLine = "A Super Admin created your Hire Advocate login ($cleanEmail) with role ${role.label}. Sign in with your email and temporary password, then update your password in Profile.",
                    details = listOf(
                        "Account Email" to cleanEmail,
                        "Assigned Role" to role.label,
                        "Status" to safeStatus,
                        "Provisioned By" to actorEmail
                    ),
                    referenceId = newUid
                )
                recordAuditLog(
                    actorRole = "ADMIN",
                    action = if (role == ProvisionableRole.ADMIN) "ADMIN_CREATED_NEW_ADMIN_AUTH" else "ADMIN_CREATED_USER_AUTH",
                    category = "SECURITY",
                    severity = if (role == ProvisionableRole.ADMIN) "HIGH" else "INFO",
                    targetId = newUid,
                    details = "Provisioned Firebase Auth + Firestore ${role.wireValue} account for $cleanEmail."
                )
                Result.success("Created ${role.label} login for $cleanEmail (UID: ${newUid.take(10)}...).")
            } else {
                // GOOGLE_PRE_REG: check if real UID already exists in users by matching email
                val existingMatches = db.collection("users")
                    .whereEqualTo("email", cleanEmail)
                    .get()
                    .await()
                    .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val existingRealUser = existingMatches.firstOrNull { !it.userId.startsWith("usr_") && it.userId.isNotBlank() }
                if (existingRealUser != null) {
                    val targetUid = existingRealUser.id.ifBlank { existingRealUser.userId }
                    adminUpdateUser(
                        user = existingRealUser,
                        displayName = cleanName,
                        phone = phone,
                        role = role.wireValue,
                        accountStatus = safeStatus,
                        city = city,
                        district = district,
                        state = state
                    ).getOrElse { return Result.failure(it) }
                    if (role == ProvisionableRole.ADMIN) {
                        val cleanDesig = designation?.trim()?.takeIf { it.isNotBlank() }?.take(100) ?: "Super Administrator"
                        val adminRef = db.collection("admins").document(targetUid)
                        val existingAdminSnap = adminRef.get().await()
                        if (existingAdminSnap.exists()) {
                            val adminUpdates = LinkedHashMap<String, Any>()
                            adminUpdates["displayName"] = cleanName.take(100)
                            adminUpdates["designation"] = cleanDesig
                            phone?.trim()?.takeIf { it.isNotBlank() }?.let { adminUpdates["phone"] = it.take(25) }
                            city?.trim()?.takeIf { it.isNotBlank() }?.let { adminUpdates["city"] = it.take(80) }
                            district?.trim()?.takeIf { it.isNotBlank() }?.let { adminUpdates["district"] = it.take(80) }
                            state?.trim()?.takeIf { it.isNotBlank() }?.let { adminUpdates["state"] = it.take(80) }
                            adminUpdates["updatedAt"] = FieldValue.serverTimestamp()
                            adminRef.update(adminUpdates).await()
                        } else {
                            adminRef.set(
                                sanitizeMap(
                                    mapOf(
                                        "userId" to targetUid,
                                        "email" to cleanEmail.take(150),
                                        "displayName" to cleanName.take(100),
                                        "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                                        "designation" to cleanDesig,
                                        "alertEmail" to cleanEmail.take(150),
                                        "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                        "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                        "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                        "grantedBy" to actorEmail.take(150),
                                        "isPrimary" to cleanEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true),
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            ).await()
                        }
                    } else {
                        runCatching {
                            val pendingInvites = db.collection("admin_invites")
                                .whereEqualTo("email", cleanEmail)
                                .get()
                                .await()
                                .documents
                                .filter { it.getString("status") == "PENDING" }
                            pendingInvites.forEach { doc ->
                                doc.reference.update(
                                    mapOf("status" to "REVOKED", "updatedAt" to FieldValue.serverTimestamp())
                                ).await()
                            }
                        }
                    }
                    return Result.success("Updated existing account ($cleanEmail) with role ${role.label}.")
                }

                val duplicatePendingPreReg = db.collection("pre_registered_users")
                    .whereEqualTo("email", cleanEmail)
                    .get()
                    .await()
                    .documents
                    .any { it.getString("status") == "PENDING" }
                if (duplicatePendingPreReg) {
                    return Result.failure(IllegalArgumentException("A pending pre-registration already exists for $cleanEmail."))
                }
                if (role == ProvisionableRole.ADMIN) {
                    val duplicatePendingInvite = db.collection("admin_invites")
                        .whereEqualTo("email", cleanEmail)
                        .get()
                        .await()
                        .documents
                        .any { it.getString("status") == "PENDING" }
                    if (duplicatePendingInvite) {
                        return Result.failure(IllegalArgumentException("A pending Super Admin invitation already exists for $cleanEmail."))
                    }
                }

                val preRegId = "pre_${UUID.randomUUID().toString().replace("-", "").take(18)}"
                db.collection("pre_registered_users").document(preRegId).set(
                    sanitizeMap(
                        mapOf(
                            "email" to cleanEmail.take(150),
                            "displayName" to cleanName.take(100),
                            "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                            "role" to role.wireValue,
                            "accountStatus" to safeStatus,
                            "preferredLanguage" to safeLang,
                            "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                            "onboardingMode" to AdminAccountOnboardingMode.GOOGLE_PRE_REG.wireValue,
                            "status" to "PENDING",
                            "createdByUid" to actorUid,
                            "createdByEmail" to actorEmail.take(150),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()

                if (role == ProvisionableRole.ADMIN) {
                    val inviteId = "inv_${UUID.randomUUID().toString().replace("-", "").take(18)}"
                    db.collection("admin_invites").document(inviteId).set(
                        sanitizeMap(
                            mapOf(
                                "email" to cleanEmail.take(150),
                                "displayName" to cleanName.take(100),
                                "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(25),
                                "designation" to designation?.trim()?.takeIf { it.isNotBlank() }?.take(100).orEmpty().ifBlank { "Super Administrator" },
                                "city" to city?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                "district" to district?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                "state" to state?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                                "onboardingMode" to AdminAccountOnboardingMode.GOOGLE_PRE_REG.wireValue,
                                "status" to "PENDING",
                                "grantedByUid" to actorUid,
                                "grantedByEmail" to actorEmail.take(150),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    ).await()
                }

                queueTransactionalEmail(
                    eventType = EmailEventType.SECURITY_ALERT,
                    recipientUid = preRegId,
                    recipientName = cleanName,
                    recipientRole = role.wireValue,
                    explicitEmailOverride = cleanEmail,
                    headline = "You Have Been Pre-Registered as ${role.label}",
                    introLine = "A Super Admin pre-registered $cleanEmail on Hire Advocate as ${role.label}. Sign in with Google using $cleanEmail to activate your profile automatically.",
                    details = listOf(
                        "Invited Email" to cleanEmail,
                        "Assigned Role" to role.label,
                        "Invited By" to actorEmail
                    ),
                    referenceId = preRegId
                )
                recordAuditLog(
                    actorRole = "ADMIN",
                    action = if (role == ProvisionableRole.ADMIN) "ADMIN_INVITED_NEW_ADMIN" else "ADMIN_PRE_REGISTERED_USER",
                    category = "SECURITY",
                    severity = if (role == ProvisionableRole.ADMIN) "HIGH" else "INFO",
                    targetId = preRegId,
                    details = "Pre-registered $cleanEmail as ${role.wireValue} for verified Google Sign-In auto-link."
                )
                Result.success("Pre-registered $cleanEmail as ${role.label}. Role activates automatically on first verified Google Sign-In.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "pre_registered_users")
            Result.failure(e)
        }
    }

    suspend fun adminPromoteUserToAdmin(
        user: UserProfile,
        designation: String = "Super Administrator"
    ): Result<String> {
        val actorUid = requireUserId()
        val actorEmail = currentUserEmail().trim().lowercase()
        val targetId = user.id.ifBlank { user.userId }
        val cleanEmail = user.email.trim().lowercase()
        return try {
            require(cleanEmail.contains("@")) { "Target user does not have a valid email address." }
            if (!targetId.startsWith("usr_")) {
                val payload = sanitizeMap(
                    mapOf(
                        "userId" to targetId,
                        "email" to cleanEmail.take(150),
                        "displayName" to user.displayName.ifBlank { "Super Admin" }.take(100),
                        "phone" to user.phone?.take(25),
                        "designation" to designation.trim().ifBlank { "Super Administrator" }.take(100),
                        "alertEmail" to cleanEmail.take(150),
                        "city" to user.city?.take(80),
                        "district" to user.district?.take(80),
                        "state" to user.state?.take(80),
                        "grantedBy" to actorEmail.take(150),
                        "isPrimary" to cleanEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                db.collection("admins").document(targetId).set(payload).await()
                db.collection("users").document(targetId).update(
                    mapOf("role" to "ADMIN", "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                sendNotification(
                    recipientId = targetId,
                    recipientRole = "ADMIN",
                    category = NotificationCategory.ACCOUNT,
                    title = "Super Admin Access Granted",
                    body = "Your account has been granted full Super Admin access by $actorEmail.",
                    senderNameOverride = "Primary Security Desk"
                )
                queueTransactionalEmail(
                    eventType = EmailEventType.SECURITY_ALERT,
                    recipientUid = targetId,
                    recipientName = user.displayName,
                    recipientRole = "ADMIN",
                    explicitEmailOverride = cleanEmail,
                    headline = "Super Admin Access Granted",
                    introLine = "Your Hire Advocate account has been promoted to Super Admin by $actorEmail.",
                    details = listOf(
                        "Account" to cleanEmail,
                        "Designation" to designation.ifBlank { "Super Administrator" },
                        "Granted By" to actorEmail
                    ),
                    referenceId = targetId
                )
                recordAuditLog(
                    actorRole = "ADMIN",
                    action = "ADMIN_GRANTED_ROLE",
                    category = "SECURITY",
                    severity = "HIGH",
                    targetId = targetId,
                    details = "Promoted ${user.displayName} ($cleanEmail) to Super Admin."
                )
                Result.success("${user.displayName} is now a Super Admin.")
            } else {
                val inviteId = "inv_${UUID.randomUUID().toString().replace("-", "").take(18)}"
                db.collection("admin_invites").document(inviteId).set(
                    sanitizeMap(
                        mapOf(
                            "email" to cleanEmail.take(150),
                            "displayName" to user.displayName.ifBlank { "Super Admin" }.take(100),
                            "phone" to user.phone?.take(25),
                            "designation" to designation.trim().ifBlank { "Super Administrator" }.take(100),
                            "city" to user.city?.take(80),
                            "district" to user.district?.take(80),
                            "state" to user.state?.take(80),
                            "onboardingMode" to AdminAccountOnboardingMode.GOOGLE_PRE_REG.wireValue,
                            "status" to "PENDING",
                            "grantedByUid" to actorUid,
                            "grantedByEmail" to actorEmail.take(150),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
                db.collection("users").document(targetId).update(
                    mapOf("role" to "ADMIN", "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                recordAuditLog(
                    actorRole = "ADMIN",
                    action = "ADMIN_INVITE_FROM_USER",
                    category = "SECURITY",
                    severity = "HIGH",
                    targetId = inviteId,
                    details = "Created verified-email Super Admin invite for ${user.displayName} ($cleanEmail)."
                )
                Result.success("Created verified-email Super Admin invite for $cleanEmail. Access activates on first sign-in.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "admins/$targetId")
            Result.failure(e)
        }
    }

    suspend fun adminRevokeAdminAccess(
        adminDoc: AdminRoleDoc,
        fallbackRole: String = "CLIENT"
    ): Result<Unit> {
        val actorUid = requireUserId()
        val actorEmail = currentUserEmail().trim().lowercase()
        val targetId = adminDoc.id.ifBlank { adminDoc.userId }
        val targetEmail = adminDoc.email.trim().lowercase()
        return try {
            if (adminDoc.isPrimary || targetEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("Primary Super Admin account is permanently protected and cannot be revoked."))
            }
            if (targetId == actorUid) {
                return Result.failure(IllegalArgumentException("You cannot revoke your own active Super Admin session."))
            }
            val safeFallback = fallbackRole.uppercase().takeIf { it in listOf("CLIENT", "ADVOCATE", "AGENT") } ?: "CLIENT"
            db.collection("admins").document(targetId).delete().await()
            runCatching {
                val userRef = db.collection("users").document(targetId)
                if (userRef.get().await().exists()) {
                    userRef.update(
                        mapOf(
                            "role" to safeFallback,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            if (targetEmail.isNotBlank()) {
                runCatching {
                    val leftoverInvites = db.collection("admin_invites")
                        .whereEqualTo("email", targetEmail)
                        .get()
                        .await()
                        .documents
                        .filter { it.getString("status") == "PENDING" }
                    leftoverInvites.forEach { doc ->
                        doc.reference.update(
                            mapOf("status" to "REVOKED", "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                }
            }
            sendNotification(
                recipientId = targetId,
                recipientRole = safeFallback,
                category = NotificationCategory.ACCOUNT,
                title = "Super Admin Access Revoked",
                body = "Your Super Admin privileges were revoked by $actorEmail. Account role is now $safeFallback.",
                senderNameOverride = "Primary Security Desk"
            )
            queueTransactionalEmail(
                eventType = EmailEventType.SECURITY_ALERT,
                recipientUid = targetId,
                recipientName = adminDoc.displayName,
                recipientRole = safeFallback,
                explicitEmailOverride = targetEmail,
                headline = "Super Admin Privileges Revoked",
                introLine = "Your Super Admin access on Hire Advocate was revoked by $actorEmail.",
                details = listOf(
                    "Account" to targetEmail,
                    "Updated Role" to safeFallback,
                    "Revoked By" to actorEmail
                ),
                referenceId = targetId
            )
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_REVOKED_ROLE",
                category = "SECURITY",
                severity = "HIGH",
                targetId = targetId,
                details = "Revoked Super Admin rights from ${adminDoc.displayName} ($targetEmail); role set to $safeFallback."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "admins/$targetId")
            Result.failure(e)
        }
    }

    suspend fun adminRevokeInvite(inviteId: String, email: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("admin_invites").document(inviteId).update(
                mapOf(
                    "status" to "REVOKED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_INVITE_REVOKED",
                category = "SECURITY",
                severity = "WARNING",
                targetId = inviteId,
                details = "Revoked pending Super Admin invite for $email."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "admin_invites/$inviteId")
            Result.failure(e)
        }
    }

    suspend fun adminCancelPreRegistration(preRegId: String, email: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("pre_registered_users").document(preRegId).update(
                mapOf(
                    "status" to "CANCELLED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_PRE_REG_CANCELLED",
                category = "USER",
                targetId = preRegId,
                details = "Cancelled pending pre-registration for $email."
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "pre_registered_users/$preRegId")
            Result.failure(e)
        }
    }

    // ==================== PRIVATE ADVOCATE eCOURTS CASE DIARY ====================

    fun observeCaseDiary(advocateId: String): Flow<List<CaseDiaryEntry>> = flow {
        val uid = requireUserId()
        check(uid == advocateId) { "Refusing cross-advocate case diary stream." }
        val path = "case_diary"
        emitAll(
            db.collection("case_diary")
                .whereEqualTo("advocateId", advocateId)
                .limit(StorageScaleHelper.CASE_DIARY_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CaseDiaryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.nextHearingDate?.takeIf { d -> d.isNotBlank() } ?: "9999-12-31" }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    private fun buildCaseDiaryPayload(
        uid: String,
        entry: CaseDiaryEntry,
        isCreate: Boolean
    ): Map<String, Any> {
        val map = HashMap<String, Any>()
        map["advocateId"] = uid
        entry.linkedEnquiryId?.trim()?.takeIf { it.isNotBlank() }?.take(128)?.let { map["linkedEnquiryId"] = it }
        map["sourceType"] = DiarySourceType.fromWire(entry.sourceType).wire
        map["caseTitle"] = entry.caseTitle.trim().take(200).ifBlank { "Untitled Case" }
        map["petitioner"] = entry.petitioner.trim().take(140)
        map["respondent"] = entry.respondent.trim().take(140)
        entry.clientContactName?.trim()?.takeIf { it.isNotBlank() }?.take(120)?.let { map["clientContactName"] = it }
        entry.clientContactPhone?.trim()?.takeIf { it.isNotBlank() }?.take(32)?.let { map["clientContactPhone"] = it }
        entry.cnrNumber?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.take(20)?.let { map["cnrNumber"] = it }
        map["practiceArea"] = entry.practiceArea.trim().take(80)
        entry.filingNumber?.trim()?.takeIf { it.isNotBlank() }?.take(40)?.let { map["filingNumber"] = it }
        entry.filingYear?.trim()?.takeIf { it.isNotBlank() }?.take(8)?.let { map["filingYear"] = it }
        entry.registrationNumber?.trim()?.takeIf { it.isNotBlank() }?.take(40)?.let { map["registrationNumber"] = it }
        entry.registrationYear?.trim()?.takeIf { it.isNotBlank() }?.take(8)?.let { map["registrationYear"] = it }
        map["state"] = entry.state.trim().take(80)
        map["district"] = entry.district.trim().take(80)
        map["courtComplex"] = entry.courtComplex.trim().take(160)
        entry.courtHall?.trim()?.takeIf { it.isNotBlank() }?.take(60)?.let { map["courtHall"] = it }
        entry.judgeName?.trim()?.takeIf { it.isNotBlank() }?.take(120)?.let { map["judgeName"] = it }
        entry.itemNumber?.trim()?.takeIf { it.isNotBlank() }?.take(20)?.let { map["itemNumber"] = it }
        entry.subordinateCourt?.trim()?.takeIf { it.isNotBlank() }?.take(160)?.let { map["subordinateCourt"] = it }
        entry.iaStatus?.trim()?.takeIf { it.isNotBlank() }?.take(160)?.let { map["iaStatus"] = it }
        entry.sciCategoryCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.take(16)?.let { map["sciCategoryCode"] = it }
        map["pilMatter"] = entry.pilMatter
        entry.policeStation?.trim()?.takeIf { it.isNotBlank() }?.take(120)?.let { map["policeStation"] = it }
        entry.firNumber?.trim()?.takeIf { it.isNotBlank() }?.take(40)?.let { map["firNumber"] = it }
        entry.firYear?.trim()?.takeIf { it.isNotBlank() }?.take(8)?.let { map["firYear"] = it }
        entry.actsAndSections?.trim()?.takeIf { it.isNotBlank() }?.take(400)?.let { map["actsAndSections"] = it }
        map["caseStatus"] = DiaryCaseStatus.fromWire(entry.caseStatus).wire
        map["caseStage"] = entry.caseStage.trim().take(80)
        entry.firstHearingDate?.trim()?.takeIf { it.isNotBlank() }?.take(12)?.let { map["firstHearingDate"] = it }
        entry.nextHearingDate?.trim()?.takeIf { it.isNotBlank() }?.take(12)?.let { map["nextHearingDate"] = it }
        entry.nextHearingTime?.trim()?.takeIf { it.isNotBlank() }?.take(32)?.let { map["nextHearingTime"] = it }
        entry.decisionDate?.trim()?.takeIf { it.isNotBlank() }?.take(12)?.let { map["decisionDate"] = it }
        entry.nextPurpose?.trim()?.takeIf { it.isNotBlank() }?.take(240)?.let { map["nextPurpose"] = it }
        val orderList = entry.orderLinks.take(40).map { ol ->
            mapOf(
                "title" to ol.title.trim().take(120),
                "orderDate" to ol.orderDate.trim().take(12),
                "url" to ol.url.trim().take(600)
            )
        }
        map["orderLinks"] = orderList
        entry.privateNotes?.trim()?.takeIf { it.isNotBlank() }?.take(4000)?.let { map["privateNotes"] = it }
        val histList = entry.hearingHistory.take(100).map { hr ->
            buildMap<String, Any> {
                put("hearingDate", hr.hearingDate.trim().take(12))
                put("businessOnDate", hr.businessOnDate.trim().take(400))
                hr.stage?.trim()?.takeIf { it.isNotBlank() }?.take(80)?.let { put("stage", it) }
                hr.courtHall?.trim()?.takeIf { it.isNotBlank() }?.take(60)?.let { put("courtHall", it) }
                hr.judgeName?.trim()?.takeIf { it.isNotBlank() }?.take(120)?.let { put("judgeName", it) }
                hr.itemNumber?.trim()?.takeIf { it.isNotBlank() }?.take(20)?.let { put("itemNumber", it) }
                hr.orderUrl?.trim()?.takeIf { it.isNotBlank() }?.take(600)?.let { put("orderUrl", it) }
                hr.nextDateSet?.trim()?.takeIf { it.isNotBlank() }?.take(12)?.let { put("nextDateSet", it) }
            }
        }
        map["hearingHistory"] = histList
        if (isCreate) {
            map["createdAt"] = FieldValue.serverTimestamp()
        } else if (entry.createdAt != null) {
            map["createdAt"] = entry.createdAt
        }
        map["updatedAt"] = FieldValue.serverTimestamp()
        return map
    }

    private suspend fun syncNextHearingDateToEnquirySafely(
        enquiryId: String,
        nextDate: String?,
        stage: String?,
        itemNo: String?
    ) {
        runCatching {
            val updates = HashMap<String, Any>()
            val cleanDate = nextDate?.trim()?.takeIf { it.isNotBlank() }?.take(12)
            val cleanStage = stage?.trim()?.takeIf { it.isNotBlank() }?.take(80)
            val cleanItem = itemNo?.trim()?.takeIf { it.isNotBlank() }?.take(20)
            if (cleanDate != null) updates["nextHearingDate"] = cleanDate else updates["nextHearingDate"] = FieldValue.delete()
            if (cleanStage != null) updates["nextHearingStage"] = cleanStage else updates["nextHearingStage"] = FieldValue.delete()
            if (cleanItem != null) updates["nextHearingItemNo"] = cleanItem else updates["nextHearingItemNo"] = FieldValue.delete()
            updates["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("enquiries").document(enquiryId).update(updates).await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            android.util.Log.w("HireAdvocateRepo", "Optional client next-hearing sync skipped for enquiry=$enquiryId", e)
        }
    }

    suspend fun saveCaseDiaryEntry(
        entry: CaseDiaryEntry,
        syncLinkedEnquiryDate: Boolean = true
    ): Result<String> {
        val isCreate = entry.id.isBlank()
        val docRef = if (isCreate) db.collection("case_diary").document() else db.collection("case_diary").document(entry.id)
        val path = "case_diary/${docRef.id}"
        return try {
            val uid = requireUserId()
            require(entry.caseTitle.trim().length >= 2) { "Case title must be at least 2 characters." }
            val payload = buildCaseDiaryPayload(uid, entry, isCreate = isCreate)
            if (isCreate) {
                docRef.set(payload).await()
            } else {
                // Ensure createdAt is preserved cleanly even if entry.createdAt was null locally
                val finalMap = HashMap(payload)
                if (!finalMap.containsKey("createdAt")) {
                    val existingSnap = docRef.get().await()
                    val existingCreated = existingSnap.getTimestamp("createdAt")
                    if (existingCreated != null) {
                        finalMap["createdAt"] = existingCreated
                    } else {
                        finalMap["createdAt"] = FieldValue.serverTimestamp()
                    }
                }
                docRef.set(finalMap).await()
            }
            if (syncLinkedEnquiryDate && !entry.linkedEnquiryId.isNullOrBlank()) {
                syncNextHearingDateToEnquirySafely(
                    enquiryId = entry.linkedEnquiryId,
                    nextDate = entry.nextHearingDate,
                    stage = entry.caseStage,
                    itemNo = entry.itemNumber
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logDiaryHearing(
        entry: CaseDiaryEntry,
        record: DiaryHearingRecord,
        nextStage: String,
        nextHearingDate: String?,
        nextPurpose: String?,
        nextItemNo: String?,
        markDisposed: Boolean = false,
        syncNextDateToClient: Boolean = true
    ): Result<Unit> {
        return try {
            val updatedHistory = (listOf(record) + entry.hearingHistory).take(100)
            val updatedOrders = if (!record.orderUrl.isNullOrBlank() &&
                entry.orderLinks.none { it.url.equals(record.orderUrl.trim(), ignoreCase = true) }
            ) {
                (listOf(
                    DiaryOrderLink(
                        title = "Order (${record.hearingDate})",
                        orderDate = record.hearingDate,
                        url = record.orderUrl.trim()
                    )
                ) + entry.orderLinks).take(40)
            } else {
                entry.orderLinks
            }
            val updatedEntry = entry.copy(
                hearingHistory = updatedHistory,
                orderLinks = updatedOrders,
                caseStage = nextStage.trim().ifBlank { entry.caseStage },
                nextHearingDate = if (markDisposed) null else nextHearingDate?.trim()?.takeIf { it.isNotBlank() },
                nextPurpose = nextPurpose?.trim()?.takeIf { it.isNotBlank() },
                itemNumber = nextItemNo?.trim()?.takeIf { it.isNotBlank() } ?: entry.itemNumber,
                caseStatus = if (markDisposed) DiaryCaseStatus.DISPOSED.wire else entry.caseStatus,
                decisionDate = if (markDisposed) record.hearingDate else entry.decisionDate,
                firstHearingDate = entry.firstHearingDate?.takeIf { it.isNotBlank() } ?: record.hearingDate
            )
            saveCaseDiaryEntry(updatedEntry, syncLinkedEnquiryDate = syncNextDateToClient).map { Unit }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCaseDiaryEntry(diaryId: String): Result<Unit> {
        val path = "case_diary/$diaryId"
        return try {
            requireUserId()
            db.collection("case_diary").document(diaryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== ADMIN PERSONAL WALLET & TREASURY LEDGER ====================

    fun observeAdminWalletTransactions(): Flow<List<AdminWalletEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("admin_wallet_transactions")
                .limit(StorageScaleHelper.ADMIN_LIST_LIMIT)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(AdminWalletEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                        }.getOrNull()
                    }.sortedByDescending { it.createdAt?.seconds ?: it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "admin_wallet_transactions")
        )
    }

    suspend fun addAdminWalletTransaction(
        entryType: AdminWalletEntryType,
        direction: AdminWalletDirection,
        amountInr: Long,
        feeCategory: AdminWalletFeeCategory?,
        bankAccountId: String?,
        bankAccountLabel: String?,
        referenceUtr: String?,
        note: String?,
        status: AdminWalletStatus,
        actorName: String,
        currentAvailableBalanceInr: Long,
        previousLedgerHash: String?
    ): Result<String> {
        val entryId = "aw_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "admin_wallet_transactions/$entryId"
        return try {
            val uid = requireUserId()
            require(amountInr in 1L..100_000_000L) { "Amount must be between ₹1 and ₹10,00,00,000." }
            if (direction == AdminWalletDirection.DEBIT && status != AdminWalletStatus.CANCELLED) {
                require(amountInr <= currentAvailableBalanceInr) {
                    "Insufficient wallet balance (Available: ₹$currentAvailableBalanceInr)."
                }
            }
            val cleanUtr = referenceUtr?.trim()?.take(80)?.takeIf { it.isNotBlank() }
            val cleanNote = note?.trim()?.take(500)?.takeIf { it.isNotBlank() }
            val cleanBankId = bankAccountId?.trim()?.take(128)?.takeIf { it.isNotBlank() }
            val cleanBankLabel = bankAccountLabel?.trim()?.take(180)?.takeIf { it.isNotBlank() }
            val cleanActorName = actorName.trim().take(120).ifBlank { "Super Admin" }
            val catWire = feeCategory?.wireValue
            val prevHash = previousLedgerHash?.takeIf { Regex("^[a-fA-F0-9]{64}$").matches(it) }

            val ledgerHash = SecurityEngine.computeAdminWalletLedgerHash(
                entryId = entryId,
                entryType = entryType.wireValue,
                direction = direction.wireValue,
                amountInr = amountInr,
                feeCategory = catWire,
                bankAccountId = cleanBankId,
                referenceUtr = cleanUtr,
                status = status.wireValue,
                actorUid = uid,
                previousHash = prevHash
            )

            val payload = sanitizeMap(
                buildMap {
                    put("entryType", entryType.wireValue)
                    put("direction", direction.wireValue)
                    put("amountInr", amountInr)
                    if (catWire != null) put("feeCategory", catWire)
                    if (cleanBankId != null) put("bankAccountId", cleanBankId)
                    if (cleanBankLabel != null) put("bankAccountLabel", cleanBankLabel)
                    if (cleanUtr != null) put("referenceUtr", cleanUtr)
                    if (cleanNote != null) put("note", cleanNote)
                    put("status", status.wireValue)
                    put("actorUid", uid)
                    put("actorName", cleanActorName)
                    put("sandboxMode", true)
                    put("ledgerHash", ledgerHash)
                    if (prevHash != null) put("previousLedgerHash", prevHash)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            )
            db.collection("admin_wallet_transactions").document(entryId).set(payload).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_WALLET_${entryType.wireValue}",
                category = "PAYMENT",
                targetId = entryId,
                details = "Admin Wallet ${direction.wireValue} ₹$amountInr (${entryType.label}, status=${status.wireValue}${cleanUtr?.let { ", utr=$it" }.orEmpty()})"
            )
            Result.success(entryId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAdminWalletTransactionStatus(
        entry: AdminWalletEntry,
        newStatus: AdminWalletStatus,
        referenceUtr: String?,
        note: String?
    ): Result<Unit> {
        val path = "admin_wallet_transactions/${entry.id}"
        return try {
            requireUserId()
            require(entry.resolvedStatus == AdminWalletStatus.PENDING || newStatus == entry.resolvedStatus) {
                "Only pending wallet transactions can change status."
            }
            val cleanUtr = referenceUtr?.trim()?.take(80)?.takeIf { it.isNotBlank() }
            val cleanNote = note?.trim()?.take(500)?.takeIf { it.isNotBlank() }
            val updates = buildMap<String, Any> {
                put("status", newStatus.wireValue)
                if (cleanUtr != null) put("referenceUtr", cleanUtr)
                if (cleanNote != null) put("note", cleanNote)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("admin_wallet_transactions").document(entry.id).update(updates).await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_WALLET_STATUS_${newStatus.wireValue}",
                category = "PAYMENT",
                targetId = entry.id,
                details = "Updated Admin Wallet entry ${entry.id} -> ${newStatus.wireValue}${cleanUtr?.let { " (UTR=$it)" }.orEmpty()}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAdminWalletTransaction(entry: AdminWalletEntry): Result<Unit> {
        val path = "admin_wallet_transactions/${entry.id}"
        return try {
            requireUserId()
            db.collection("admin_wallet_transactions").document(entry.id).delete().await()
            recordAuditLog(
                actorRole = "ADMIN",
                action = "ADMIN_WALLET_ENTRY_DELETED",
                category = "PAYMENT",
                targetId = entry.id,
                details = "Deleted Admin Wallet entry ${entry.id} (₹${entry.amountInr}, ${entry.entryType}, ${entry.status})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}


