package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.core.CERT_IN_REPORTING_WINDOW
import com.example.core.GRIEVANCE_OFFICER_NAME
import com.example.core.IndiaLegalDocuments
import com.example.core.ProDocumentPrintEngine
import com.example.data.AdminAccountOnboardingMode
import com.example.data.AdminAuthSecurityState
import com.example.data.AdminDatabaseTable
import com.example.data.AdminInviteRecord
import com.example.data.AdminRoleDoc
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.AuditLog
import com.example.data.BackupScheduleConfig
import com.example.data.BackupSnapshotRecord
import com.example.data.BackupTableOption
import com.example.data.BackupType
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.ComplaintRecord
import com.example.data.ComplaintStatus
import com.example.data.DisputeEntry
import com.example.data.DisputeStage
import com.example.data.EmailDeliveryMode
import com.example.data.EmailDeliveryStatus
import com.example.data.EmailEventType
import com.example.data.EmailOutboxRecord
import com.example.data.EmailSettings
import com.example.data.EnquiryStatus
import com.example.data.EscrowDispute
import com.example.data.GrievanceTrack
import com.example.data.LedgerIntegrityAuditResult
import com.example.data.LegalEnquiry
import com.example.data.PaymentGatewayProvider
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.PlatformComplianceConfig
import com.example.data.PreRegisteredUserRecord
import com.example.data.ProvisionableRole
import com.example.data.RequirementStatus
import com.example.data.UserProfile
import com.example.data.VerificationStatus
import com.example.data.WithdrawalStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

enum class AdminSection(val label: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Filled.AdminPanelSettings),
    PROFILE("My Profile", Icons.Filled.AccountCircle),
    DATA_MANAGER("Data CRUD", Icons.Filled.Storage),
    BACKUP("Backup", Icons.Filled.CloudUpload),
    REPORTS("Reports", Icons.Filled.Assessment),
    USERS("Users", Icons.Filled.People),
    VERIFICATIONS("Advocates", Icons.Filled.VerifiedUser),
    PAYMENTS("Payments & Security", Icons.Filled.Payments),
    DISPUTES("Disputes", Icons.Filled.Gavel),
    CASE_MARKET("Case Market", Icons.Filled.Storefront),
    PAYOUTS("Payouts", Icons.Filled.AccountBalance),
    EMAIL("Email", Icons.Filled.Email),
    COMPLAINTS("Complaints", Icons.Filled.Report),
    AUDIT_LOGS("Audit Logs", Icons.Filled.History),
    DB_RESET("DB Reset", Icons.Filled.CleaningServices),
    COMPLIANCE("BCI Rules", Icons.Filled.Policy)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminConsoleScreen(
    adminEmail: String,
    currentAdminUid: String = "",
    adminDisplayName: String = "Super Admin",
    usersState: UiState<List<UserProfile>>,
    advocatesState: UiState<List<AdvocateProfile>>,
    enquiriesState: UiState<List<LegalEnquiry>>,
    paymentsState: UiState<List<PaymentRecord>>,
    complaintsState: UiState<List<ComplaintRecord>>,
    auditLogsState: UiState<List<AuditLog>>,
    reviews: List<AdvocateReview> = emptyList(),
    complianceConfig: PlatformComplianceConfig,
    onToggleUserStatus: (UserProfile) -> Unit,
    onVerifyAdvocate: (AdvocateProfile, VerificationStatus, String) -> Unit,
    onOnboardAdvocate: (AdvocateProfile) -> Unit,
    onResolvePayment: (payment: PaymentRecord, status: PaymentStatus, note: String, refundAmountInr: Long?) -> Unit,
    onUpdateComplaint: (complaintId: String, status: ComplaintStatus, note: String, actionTaken: String?, assignedOfficer: String?) -> Unit,
    onSaveCompliance: (PlatformComplianceConfig) -> Unit,
    onOpenLegalCenter: () -> Unit = {},
    adminUnreadCount: Int = 0,
    onOpenAdminNotifications: () -> Unit = {},
    onOpenUserManual: () -> Unit = {},
    withdrawalsState: UiState<List<PayoutWithdrawal>> = UiState.Success(emptyList()),
    onAdminUpdateWithdrawal: (
        withdrawal: PayoutWithdrawal,
        nextStatus: WithdrawalStatus,
        utrNumber: String?,
        adminNote: String?,
        rejectionReason: String?
    ) -> Unit = { _, _, _, _, _ -> },
    onAdminFastForwardClearing: (PaymentRecord) -> Unit = {},
    // Pro Data CRUD callbacks
    onAdminSetUserSuspended: (UserProfile, Boolean) -> Unit = { u, _ -> onToggleUserStatus(u) },
    onAdminInsertUser: (name: String, email: String, phone: String?, role: String, status: String, city: String?, district: String?, state: String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAdminUpdateUser: (user: UserProfile, name: String, phone: String?, role: String, status: String, city: String?, district: String?, state: String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAdminDeleteUser: (UserProfile) -> Unit = {},
    onAdminUpdateAdvocate: (advocateId: String, profile: AdvocateProfile) -> Unit = { _, _ -> },
    onAdminDeleteAdvocate: (AdvocateProfile) -> Unit = {},
    onAdminInsertEnquiry: (client: UserProfile, advocate: AdvocateProfile, subject: String, practiceArea: String, description: String, state: String, district: String, courtName: String?, feeEstimateInr: Long?) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAdminUpdateEnquiry: (enquiry: LegalEnquiry, subject: String, practiceArea: String, description: String, state: String, district: String, courtName: String?, status: EnquiryStatus, feeEstimateInr: Long?) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAdminDeleteEnquiry: (LegalEnquiry) -> Unit = {},
    onAdminInsertPayment: (enquiry: LegalEnquiry, baseAmountInr: Long, description: String, applyGst18: Boolean, status: PaymentStatus) -> Unit = { _, _, _, _, _ -> },
    onAdminUpdatePayment: (payment: PaymentRecord, description: String, baseAmountInr: Long, applyGst18: Boolean, status: PaymentStatus, reference: String?, adminNote: String?) -> Unit = { _, _, _, _, _, _, _ -> },
    onAdminDeletePayment: (PaymentRecord) -> Unit = {},
    onAdminDeleteWithdrawal: (PayoutWithdrawal) -> Unit = {},
    onAdminDeleteComplaint: (ComplaintRecord) -> Unit = {},
    onAdminDeleteReview: (AdvocateReview) -> Unit = {},
    // Dynamic DB Reset callbacks
    adminDbUsersCount: Int = 0,
    adminDbTableCounts: Map<AdminDatabaseTable, Int> = emptyMap(),
    adminDbCountsLoading: Boolean = false,
    adminDbTruncating: Boolean = false,
    onRefreshAdminTableCounts: () -> Unit = {},
    onTruncateSelectedTables: (Set<AdminDatabaseTable>) -> Unit = {},
    // Enterprise Backup & Payment Audit callbacks
    backupSchedule: BackupScheduleConfig = BackupScheduleConfig(),
    backupSnapshots: List<BackupSnapshotRecord> = emptyList(),
    backupBusy: Boolean = false,
    lastBackupExportJson: String? = null,
    ledgerAuditResult: LedgerIntegrityAuditResult? = null,
    onRunLedgerIntegrityAudit: () -> Unit = {},
    onCreateBackup: (
        selectedTables: Set<BackupTableOption>,
        label: String,
        backupType: BackupType,
        saveLocalCopy: Boolean,
        passphrase: String?,
        retentionCount: Int,
        onReadyForExport: ((String, String) -> Unit)?
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onSaveBackupSchedule: (BackupScheduleConfig) -> Unit = {},
    onVerifyBackupSnapshot: (BackupSnapshotRecord, String?, String?) -> Unit = { _, _, _ -> },
    onRestoreBackupJson: (String, String?, Set<BackupTableOption>, String?) -> Unit = { _, _, _, _ -> },
    onDeleteBackupSnapshot: (String) -> Unit = {},
    // 4-Stage Escrow Dispute Desk callbacks
    disputesState: UiState<List<EscrowDispute>> = UiState.Success(emptyList()),
    selectedDisputeEntries: List<DisputeEntry> = emptyList(),
    onSelectDispute: (String?) -> Unit = {},
    onAdminIssueDisputeDetermination: (EscrowDispute, PaymentRecord?, Long, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onAdminToggleDisputeChargebackHold: (EscrowDispute, Boolean, String) -> Unit = { _, _, _ -> },
    // Super Admin Email Management callbacks
    emailSettings: EmailSettings = EmailSettings(),
    directEmailConfig: com.example.core.DirectEmailConfig = com.example.core.DirectEmailConfig(),
    emailOutboxState: UiState<List<EmailOutboxRecord>> = UiState.Success(emptyList()),
    emailBusy: Boolean = false,
    emailDispatchFeedback: Pair<Boolean, String>? = null,
    onClearEmailFeedback: () -> Unit = {},
    onSaveEmailSettings: (EmailSettings) -> Unit = {},
    onSaveDirectEmailConfig: (com.example.core.DirectEmailConfig, String?, Boolean) -> Unit = { _, _, _ -> },
    onTestDirectEmailConnection: (com.example.core.DirectEmailConfig, String?) -> Unit = { _, _ -> },
    onSendTestEmail: (toEmail: String, recipientName: String, eventType: EmailEventType, bypassSandbox: Boolean) -> Unit = { _, _, _, _ -> },
    onComposeAndSendEmail: (
        toEmail: String,
        recipientName: String,
        recipientUid: String?,
        recipientRole: String,
        subject: String,
        body: String,
        categoryLabel: String,
        referenceId: String?,
        queueOnly: Boolean,
        onComplete: (Boolean) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onDispatchOutboxRecord: (EmailOutboxRecord, String?) -> Unit = { _, _ -> },
    onDispatchPendingQueue: () -> Unit = {},
    onUpdateEmailRecord: (EmailOutboxRecord, EmailDeliveryStatus, String?, EmailDeliveryMode?, String?) -> Unit = { _, _, _, _, _ -> },
    onDeleteEmailRecord: (String) -> Unit = {},
    // Case Market Governance & Moderation callbacks
    caseRequirementsState: UiState<List<CaseRequirement>> = UiState.Success(emptyList()),
    caseBidsState: UiState<List<CaseBid>> = UiState.Success(emptyList()),
    onAdminModerateRequirement: (CaseRequirement, RequirementStatus, String) -> Unit = { _, _, _ -> },
    onAdminDeleteRequirement: (CaseRequirement) -> Unit = {},
    // Admin Profile, Credential Security & User/Admin Provisioning callbacks
    myAdminProfileState: UiState<AdminRoleDoc?> = UiState.Success(null),
    currentUserProfile: UserProfile? = null,
    adminAuthSecurityState: AdminAuthSecurityState = AdminAuthSecurityState(),
    adminTeamListState: UiState<List<AdminRoleDoc>> = UiState.Success(emptyList()),
    adminInvitesState: UiState<List<AdminInviteRecord>> = UiState.Success(emptyList()),
    preRegisteredUsersState: UiState<List<PreRegisteredUserRecord>> = UiState.Success(emptyList()),
    adminProfileBusy: Boolean = false,
    adminSecurityFeedback: Pair<Boolean, String>? = null,
    pendingReauthReason: String? = null,
    pendingReauthError: String? = null,
    pendingEmailChangeTarget: String? = null,
    sessionReloginRequiredMessage: String? = null,
    onClearAdminSecurityFeedback: () -> Unit = {},
    onSaveAdminProfile: (
        displayName: String,
        phone: String?,
        designation: String,
        bio: String?,
        alertEmail: String?,
        city: String?,
        district: String?,
        state: String?,
        photoUrl: String?,
        preferredLanguage: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onRefreshAdminAuthSecurity: (syncEmailToFirestore: Boolean) -> Unit = {},
    onSendCurrentAdminEmailVerification: () -> Unit = {},
    onClearPendingEmailChange: () -> Unit = {},
    onSignOutAndRelogin: () -> Unit = {},
    onRequestAdminLoginEmailChange: (newEmail: String, currentPassword: String?, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onLinkAdminPasswordCredential: (newPassword: String, onSuccess: () -> Unit) -> Unit = { _, _ -> },
    onChangeAdminPassword: (currentPassword: String, newPassword: String, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onSendAdminPasswordReset: (targetEmail: String) -> Unit = {},
    onClearPendingReauthError: () -> Unit = {},
    onReauthenticateAdminWithPassword: (String) -> Unit = {},
    onReauthenticateAdminWithGoogle: () -> Unit = {},
    onDismissAdminReauthPrompt: () -> Unit = {},
    onAdminCreateUserOrAdmin: (
        displayName: String,
        email: String,
        phone: String?,
        role: ProvisionableRole,
        accountStatus: String,
        designation: String?,
        city: String?,
        district: String?,
        state: String?,
        preferredLanguage: String,
        onboardingMode: AdminAccountOnboardingMode,
        temporaryPassword: String?,
        onSuccessNotice: ((String) -> Unit)?,
        onErrorNotice: ((String) -> Unit)?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onAdminPromoteUserToAdmin: (UserProfile) -> Unit = {},
    onAdminRevokeAdminAccess: (AdminRoleDoc, fallbackRole: String) -> Unit = { _, _ -> },
    onAdminRevokeInvite: (AdminInviteRecord) -> Unit = {},
    onAdminCancelPreRegistration: (PreRegisteredUserRecord) -> Unit = {},
    requestedSection: AdminSection? = null,
    onConsumeRequestedSection: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onExitAdminConsole: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var selectedSection by remember { mutableStateOf(AdminSection.OVERVIEW) }
    LaunchedEffect(requestedSection) {
        if (requestedSection != null) {
            selectedSection = requestedSection
            onConsumeRequestedSection()
        }
    }
    var showOnboardForm by remember { mutableStateOf(false) }
    var editingAdvocate by remember { mutableStateOf<AdvocateProfile?>(null) }
    var showCreateUserDialog by remember { mutableStateOf(false) }
    var createUserInitialRole by remember { mutableStateOf(ProvisionableRole.CLIENT) }
    var createUserDialogError by remember { mutableStateOf<String?>(null) }
    var createdNoticeSummary by remember { mutableStateOf<Triple<String, String, String?>?>(null) } // title, email, tempPassword?
    var createdNoticeMessage by remember { mutableStateOf("") }

    BackHandler {
        if (editingAdvocate != null) {
            editingAdvocate = null
        } else if (showOnboardForm) {
            showOnboardForm = false
        } else if (selectedSection != AdminSection.OVERVIEW) {
            selectedSection = AdminSection.OVERVIEW
        } else {
            onExitAdminConsole()
        }
    }

    if (showOnboardForm || editingAdvocate != null) {
        val targetEdit = editingAdvocate
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
            topBar = {
                PremiumSubScreenTopBar(
                    title = if (targetEdit != null) "Edit Advocate Profile" else "Onboard Verified Advocate",
                    subtitle = "Bar Council Directory Management",
                    onBack = {
                        showOnboardForm = false
                        editingAdvocate = null
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = Modifier.fillMaxSize().widthIn(max = AppDesignTokens.MaxContentWidth)) {
                    AdvocateProfileFormScreen(
                        existing = targetEdit,
                        defaultName = targetEdit?.fullName.orEmpty(),
                        isAdminOnboarding = true,
                        onSave = { profile ->
                            if (targetEdit != null) {
                                onAdminUpdateAdvocate(targetEdit.id.ifBlank { targetEdit.userId }, profile)
                                editingAdvocate = null
                            } else {
                                onOnboardAdvocate(profile)
                                showOnboardForm = false
                            }
                        },
                        onCancel = {
                            showOnboardForm = false
                            editingAdvocate = null
                        }
                    )
                }
            }
        }
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Super Admin Console",
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.onHero,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = adminEmail,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.goldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { selectedSection = AdminSection.PROFILE },
                            modifier = Modifier.testTag("admin_topbar_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = "Open Admin Profile & Account Settings",
                                tint = if (selectedSection == AdminSection.PROFILE) semantic.goldBright else semantic.onHero
                            )
                        }
                        IconButton(
                            onClick = onOpenAdminNotifications,
                            modifier = Modifier.testTag("admin_topbar_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (adminUnreadCount > 0) {
                                        Badge(
                                            containerColor = semantic.error,
                                            contentColor = Color.White
                                        ) {
                                            Text(if (adminUnreadCount > 99) "99+" else adminUnreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = "Open Super Admin Notifications ($adminUnreadCount unread)",
                                    tint = if (adminUnreadCount > 0) semantic.goldBright else semantic.onHero
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenUserManual,
                            modifier = Modifier.testTag("admin_topbar_manual_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoStories,
                                contentDescription = "Open Trilingual User Manual & App Flow",
                                tint = semantic.onHero
                            )
                        }
                        TextButton(
                            onClick = onExitAdminConsole,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("exit_admin_console_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Exit Admin Console",
                                tint = semantic.goldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("User View", color = semantic.goldBright, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = semantic.heroMid)
                )
                HorizontalDivider(thickness = 1.dp, color = semantic.gold.copy(alpha = 0.35f))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Section Navigation Strip
            Surface(
                color = semantic.cardSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminSection.entries.forEach { section ->
                            FilterChip(
                                selected = selectedSection == section,
                                onClick = { selectedSection = section },
                                label = { Text(section.label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = section.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("admin_tab_${section.name.lowercase()}")
                            )
                        }
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                }
            }

            val usersList = (usersState as? UiState.Success)?.data.orEmpty()
            val advocatesList = (advocatesState as? UiState.Success)?.data.orEmpty()
            val enquiriesList = (enquiriesState as? UiState.Success)?.data.orEmpty()
            val paymentsList = (paymentsState as? UiState.Success)?.data.orEmpty()
            val withdrawalsList = (withdrawalsState as? UiState.Success)?.data.orEmpty()
            val complaintsList = (complaintsState as? UiState.Success)?.data.orEmpty()
            val auditLogsList = (auditLogsState as? UiState.Success)?.data.orEmpty()
            val disputesList = (disputesState as? UiState.Success)?.data.orEmpty()
            val emailOutboxList = (emailOutboxState as? UiState.Success)?.data.orEmpty()
            val caseReqsList = (caseRequirementsState as? UiState.Success)?.data.orEmpty()
            val caseBidsList = (caseBidsState as? UiState.Success)?.data.orEmpty()

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = Modifier.fillMaxSize().widthIn(max = AppDesignTokens.MaxContentWidth)) {
                    when (selectedSection) {
                        AdminSection.OVERVIEW -> AdminOverviewTab(
                            usersState = usersState,
                            advocatesState = advocatesState,
                            enquiriesState = enquiriesState,
                            paymentsState = paymentsState,
                            withdrawalsState = withdrawalsState,
                            complaintsState = complaintsState,
                            auditLogsState = auditLogsState,
                            disputes = disputesList,
                            caseRequirements = caseReqsList,
                            caseBids = caseBidsList,
                            onJumpTo = { selectedSection = it },
                            onOpenOnboard = { showOnboardForm = true }
                        )

                        AdminSection.PROFILE -> AdminProfileTab(
                            currentAdminUid = currentAdminUid,
                            currentAdminEmail = adminEmail,
                            myAdminProfileState = myAdminProfileState,
                            userProfile = currentUserProfile,
                            authSecurityState = adminAuthSecurityState,
                            adminTeamState = adminTeamListState,
                            adminInvitesState = adminInvitesState,
                            preRegisteredUsersState = preRegisteredUsersState,
                            isBusy = adminProfileBusy,
                            feedback = adminSecurityFeedback,
                            pendingReauthReason = pendingReauthReason,
                            pendingReauthError = pendingReauthError,
                            pendingEmailChangeTarget = pendingEmailChangeTarget,
                            sessionReloginRequiredMessage = sessionReloginRequiredMessage,
                            onClearFeedback = onClearAdminSecurityFeedback,
                            onSaveProfile = onSaveAdminProfile,
                            onRefreshSecurity = onRefreshAdminAuthSecurity,
                            onSendCurrentEmailVerification = onSendCurrentAdminEmailVerification,
                            onClearPendingEmailChange = onClearPendingEmailChange,
                            onSignOutAndRelogin = onSignOutAndRelogin,
                            onRequestEmailChange = onRequestAdminLoginEmailChange,
                            onLinkPassword = onLinkAdminPasswordCredential,
                            onChangePassword = onChangeAdminPassword,
                            onSendPasswordReset = onSendAdminPasswordReset,
                            onClearReauthError = onClearPendingReauthError,
                            onReauthWithPassword = onReauthenticateAdminWithPassword,
                            onReauthWithGoogle = onReauthenticateAdminWithGoogle,
                            onDismissReauth = onDismissAdminReauthPrompt,
                            onOpenCreateUserOrAdmin = { role ->
                                createUserInitialRole = role
                                createUserDialogError = null
                                showCreateUserDialog = true
                            },
                            onRevokeAdmin = onAdminRevokeAdminAccess,
                            onRevokeInvite = onAdminRevokeInvite,
                            onCancelPreReg = onAdminCancelPreRegistration,
                            onShowMessage = onShowMessage
                        )

                        AdminSection.DATA_MANAGER -> AdminDataManagerTab(
                            currentAdminUid = currentAdminUid,
                            users = usersList,
                            advocates = advocatesList,
                            enquiries = enquiriesList,
                            payments = paymentsList,
                            withdrawals = withdrawalsList,
                            complaints = complaintsList,
                            reviews = reviews,
                            onOpenOnboardAdvocate = { showOnboardForm = true },
                            onOpenCreateAuthUser = {
                                createUserInitialRole = ProvisionableRole.CLIENT
                                createUserDialogError = null
                                showCreateUserDialog = true
                            },
                            onEditAdvocate = { adv -> editingAdvocate = adv },
                            onToggleUserStatus = onAdminSetUserSuspended,
                            onInsertUser = onAdminInsertUser,
                            onUpdateUser = onAdminUpdateUser,
                            onDeleteUser = onAdminDeleteUser,
                            onDeleteAdvocate = onAdminDeleteAdvocate,
                            onInsertEnquiry = onAdminInsertEnquiry,
                            onUpdateEnquiry = onAdminUpdateEnquiry,
                            onDeleteEnquiry = onAdminDeleteEnquiry,
                            onInsertPayment = onAdminInsertPayment,
                            onUpdatePayment = onAdminUpdatePayment,
                            onDeletePayment = onAdminDeletePayment,
                            onDeleteWithdrawal = onAdminDeleteWithdrawal,
                            onUpdateComplaintStatus = { id, statusStr, note ->
                                val parsed = ComplaintStatus.entries.firstOrNull { it.name.equals(statusStr, true) }
                                    ?: ComplaintStatus.INVESTIGATING
                                onUpdateComplaint(id, parsed, note, null, null)
                            },
                            onDeleteComplaint = onAdminDeleteComplaint,
                            onDeleteReview = onAdminDeleteReview,
                            onShowMessage = onShowMessage
                        )

                        AdminSection.BACKUP -> AdminBackupTab(
                            scheduleConfig = backupSchedule,
                            snapshots = backupSnapshots,
                            isBusy = backupBusy,
                            lastExportPayloadJson = lastBackupExportJson,
                            onCreateBackup = onCreateBackup,
                            onSaveSchedule = onSaveBackupSchedule,
                            onVerifySnapshot = onVerifyBackupSnapshot,
                            onRestoreBackupJson = onRestoreBackupJson,
                            onDeleteSnapshot = onDeleteBackupSnapshot,
                            onShowMessage = onShowMessage
                        )

                        AdminSection.REPORTS -> AdminReportsTab(
                            adminDisplayName = adminDisplayName.ifBlank { adminEmail },
                            users = usersList,
                            advocates = advocatesList,
                            enquiries = enquiriesList,
                            payments = paymentsList,
                            withdrawals = withdrawalsList,
                            complaints = complaintsList,
                            auditLogs = auditLogsList,
                            caseRequirements = caseReqsList,
                            caseBids = caseBidsList,
                            disputes = disputesList,
                            reviews = reviews,
                            emailOutbox = emailOutboxList,
                            isSyncing = listOf(
                                usersState, advocatesState, enquiriesState, paymentsState,
                                withdrawalsState, complaintsState, auditLogsState, disputesState
                            ).any { it is UiState.Loading },
                            onShowMessage = onShowMessage
                        )

                        AdminSection.USERS -> AdminUsersTab(
                            currentAdminUid = currentAdminUid,
                            usersState = usersState,
                            onToggleUserStatus = onToggleUserStatus,
                            onOpenCreateUserOrAdmin = { role ->
                                createUserInitialRole = role
                                createUserDialogError = null
                                showCreateUserDialog = true
                            }
                        )

                        AdminSection.VERIFICATIONS -> AdminVerificationsTab(
                            advocatesState = advocatesState,
                            onVerifyAdvocate = onVerifyAdvocate,
                            onOpenOnboard = { showOnboardForm = true }
                        )

                        AdminSection.PAYMENTS -> AdminPaymentsTab(
                            paymentsState = paymentsState,
                            complianceConfig = complianceConfig,
                            ledgerAuditResult = ledgerAuditResult,
                            onRunLedgerAudit = onRunLedgerIntegrityAudit,
                            onSaveGatewayConfig = onSaveCompliance,
                            onResolvePayment = onResolvePayment,
                            onShowMessage = onShowMessage
                        )

                        AdminSection.DISPUTES -> AdminDisputesTab(
                            disputes = disputesList,
                            payments = paymentsList,
                            selectedDisputeEntries = selectedDisputeEntries,
                            onSelectDispute = onSelectDispute,
                            onIssueDetermination = onAdminIssueDisputeDetermination,
                            onToggleChargebackHold = onAdminToggleDisputeChargebackHold,
                            onNotify = onShowMessage
                        )

                        AdminSection.CASE_MARKET -> AdminCaseMarketTab(
                            requirements = caseReqsList,
                            allBids = caseBidsList,
                            advocates = advocatesList,
                            reviews = reviews,
                            complianceConfig = complianceConfig,
                            onSaveCompliance = onSaveCompliance,
                            onModerateRequirement = onAdminModerateRequirement,
                            onDeleteRequirement = onAdminDeleteRequirement,
                            onShowMessage = onShowMessage
                        )

                        AdminSection.PAYOUTS -> AdminPayoutsTab(
                            withdrawalsState = withdrawalsState,
                            paymentsState = paymentsState,
                            onAdminUpdateWithdrawal = onAdminUpdateWithdrawal,
                            onAdminFastForwardClearing = onAdminFastForwardClearing
                        )

                        AdminSection.EMAIL -> AdminEmailTab(
                            adminEmail = adminEmail,
                            emailSettings = emailSettings,
                            directEmailConfig = directEmailConfig,
                            outbox = emailOutboxList,
                            users = usersList,
                            emailBusy = emailBusy,
                            feedback = emailDispatchFeedback,
                            onClearFeedback = onClearEmailFeedback,
                            onSaveSettings = onSaveEmailSettings,
                            onSaveDirectEmailConfig = onSaveDirectEmailConfig,
                            onTestDirectConnection = onTestDirectEmailConnection,
                            onSendTestEmail = onSendTestEmail,
                            onComposeAndSendEmail = onComposeAndSendEmail,
                            onDispatchRecord = onDispatchOutboxRecord,
                            onDispatchPendingQueue = onDispatchPendingQueue,
                            onUpdateRecord = onUpdateEmailRecord,
                            onDeleteRecord = onDeleteEmailRecord,
                            onShowMessage = onShowMessage
                        )

                        AdminSection.COMPLAINTS -> AdminComplaintsTab(
                            complaintsState = complaintsState,
                            onUpdateComplaint = onUpdateComplaint
                        )

                        AdminSection.AUDIT_LOGS -> AdminAuditLogsTab(
                            auditLogsState = auditLogsState
                        )

                        AdminSection.DB_RESET -> AdminDatabaseResetTab(
                            usersCount = if (adminDbUsersCount > 0) adminDbUsersCount else usersList.size,
                            tableCounts = adminDbTableCounts,
                            isLoadingCounts = adminDbCountsLoading,
                            isTruncating = adminDbTruncating,
                            autoBackupBeforeReset = backupSchedule.autoBackupBeforeReset,
                            isBackupBusy = backupBusy,
                            onTakePreResetBackup = {
                                onCreateBackup(
                                    BackupTableOption.entries.toSet(),
                                    "Pre-Reset Safety Backup",
                                    BackupType.PRE_RESET_SAFETY,
                                    true,
                                    null,
                                    backupSchedule.retentionCount.toInt().coerceIn(1, 30),
                                    null
                                )
                            },
                            onRefreshCounts = onRefreshAdminTableCounts,
                            onTruncateSelectedTables = onTruncateSelectedTables
                        )

                        AdminSection.COMPLIANCE -> AdminComplianceTab(
                            complianceConfig = complianceConfig,
                            onSaveCompliance = onSaveCompliance,
                            onOpenLegalCenter = onOpenLegalCenter
                        )
                    }
                }
            }
        }
    }

    if (showCreateUserDialog) {
        AdminCreateUserOrAdminDialog(
            initialRole = createUserInitialRole,
            isBusy = adminProfileBusy,
            errorMessage = createUserDialogError,
            onClearError = { createUserDialogError = null },
            onDismiss = {
                createUserDialogError = null
                showCreateUserDialog = false
            },
            onSubmit = { displayName, email, phone, role, status, designation, city, district, state, lang, mode, tempPass ->
                createUserDialogError = null
                onAdminCreateUserOrAdmin(
                    displayName, email, phone, role, status, designation, city, district, state, lang, mode, tempPass,
                    { noticeMsg ->
                        createUserDialogError = null
                        showCreateUserDialog = false
                        createdNoticeMessage = noticeMsg
                        createdNoticeSummary = Triple(
                            if (role == ProvisionableRole.ADMIN) "Super Admin Provisioned" else "Account Created",
                            email,
                            tempPass
                        )
                    },
                    { errMsg ->
                        createUserDialogError = errMsg
                    }
                )
            }
        )
    }

    createdNoticeSummary?.let { (title, createdEmail, tempPass) ->
        AdminProvisionedCredentialDialog(
            summaryTitle = title,
            summaryMessage = createdNoticeMessage,
            email = createdEmail,
            tempPassword = tempPass,
            onDismiss = { createdNoticeSummary = null },
            onCopied = {
                onShowMessage("Login credentials copied to clipboard.")
                createdNoticeSummary = null
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    usersState: UiState<List<UserProfile>>,
    advocatesState: UiState<List<AdvocateProfile>>,
    enquiriesState: UiState<List<LegalEnquiry>>,
    paymentsState: UiState<List<PaymentRecord>>,
    withdrawalsState: UiState<List<PayoutWithdrawal>>,
    complaintsState: UiState<List<ComplaintRecord>>,
    auditLogsState: UiState<List<AuditLog>>,
    disputes: List<EscrowDispute> = emptyList(),
    caseRequirements: List<CaseRequirement> = emptyList(),
    caseBids: List<CaseBid> = emptyList(),
    onJumpTo: (AdminSection) -> Unit,
    onOpenOnboard: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val advocates = (advocatesState as? UiState.Success)?.data ?: emptyList()
    val enquiries = (enquiriesState as? UiState.Success)?.data ?: emptyList()
    val payments = (paymentsState as? UiState.Success)?.data ?: emptyList()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data ?: emptyList()
    val complaints = (complaintsState as? UiState.Success)?.data ?: emptyList()
    val logs = (auditLogsState as? UiState.Success)?.data ?: emptyList()

    val pendingVerifications = advocates.count { it.verificationStatus == "PENDING" }
    val paymentIssues = payments.count { it.status in listOf("DISPUTED", "REFUND_REQUESTED") }
    val stage4Disputes = disputes.count { DisputeStage.fromWire(it.stage) == DisputeStage.STAGE_4_ESCROW_REVIEW }
    val activeDisputes = disputes.count { !DisputeStage.fromWire(it.stage).isClosed }
    val pendingPayouts = withdrawals.count { it.status in listOf("REQUESTED", "PROCESSING") }
    val pendingPayoutInr = withdrawals.filter { it.status in listOf("REQUESTED", "PROCESSING") }.sumOf { it.amountInr }
    val openComplaints = complaints.count { it.status in listOf("OPEN", "INVESTIGATING") }
    val highSeverityLogs = logs.count { it.severity == "HIGH" || it.severity == "WARNING" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
    ) {
        item {
            PremiumHeroCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = semantic.goldBright)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Security, Governance & Operational Oversight",
                            style = MaterialTheme.typography.titleMedium,
                            color = semantic.onHero,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Live Firestore monitoring for user accounts, Bar Council enrollment checks, payment disputes, complaints, and immutable activity audit logs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onHeroMuted
                    )
                    PremiumPrimaryButton(
                        text = "Onboard Verified Advocate to Directory",
                        onClick = onOpenOnboard,
                        icon = Icons.Filled.Add,
                        containerColor = semantic.gold,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_onboard_advocate_quick_button")
                    )
                }
            }
        }

        // KPI Grid Rows
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(
                    title = "Total Users",
                    value = "${users.size}",
                    subtitle = "${users.count { it.accountStatus == "SUSPENDED" }} suspended",
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { onJumpTo(AdminSection.USERS) },
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Advocates",
                    value = "${advocates.size}",
                    subtitle = "$pendingVerifications pending check",
                    accentColor = if (pendingVerifications > 0) semantic.warning else semantic.success,
                    onClick = { onJumpTo(AdminSection.VERIFICATIONS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(
                    title = "Payment Issues",
                    value = "$paymentIssues",
                    subtitle = "${payments.size} total invoices",
                    accentColor = if (paymentIssues > 0) semantic.error else semantic.success,
                    onClick = { onJumpTo(AdminSection.PAYMENTS) },
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Open Complaints",
                    value = "$openComplaints",
                    subtitle = "${complaints.size} total reports",
                    accentColor = if (openComplaints > 0) semantic.error else semantic.success,
                    onClick = { onJumpTo(AdminSection.COMPLAINTS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(
                    title = "Payout Queue",
                    value = "$pendingPayouts",
                    subtitle = "₹$pendingPayoutInr pending UTR",
                    accentColor = if (pendingPayouts > 0) semantic.warning else semantic.success,
                    onClick = { onJumpTo(AdminSection.PAYOUTS) },
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Legal Enquiries",
                    value = "${enquiries.size}",
                    subtitle = "${enquiries.count { it.status !in listOf("COMPLETED", "CLOSED") }} active matters",
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { onJumpTo(AdminSection.AUDIT_LOGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(
                    title = "Audit Events",
                    value = "${logs.size}",
                    subtitle = "$highSeverityLogs alerts/warnings",
                    accentColor = if (highSeverityLogs > 0) semantic.warning else MaterialTheme.colorScheme.primary,
                    onClick = { onJumpTo(AdminSection.AUDIT_LOGS) },
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Escrow Disputes",
                    value = "$activeDisputes",
                    subtitle = "$stage4Disputes awaiting Stage 4",
                    accentColor = if (stage4Disputes > 0) semantic.error else semantic.success,
                    onClick = { onJumpTo(AdminSection.DISPUTES) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(
                    title = "Case Market",
                    value = "${caseRequirements.count { it.status == "OPEN" }} Open",
                    subtitle = "${caseBids.size} bids • ${caseRequirements.count { it.status == "AWARDED" }} awarded",
                    accentColor = semantic.escrow,
                    onClick = { onJumpTo(AdminSection.CASE_MARKET) },
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Pro Reports",
                    value = "8 PDFs",
                    subtitle = "Print & Export Executive Reports",
                    accentColor = semantic.success,
                    onClick = { onJumpTo(AdminSection.REPORTS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiCard(
                    title = "Data CRUD",
                    value = "7 Tables",
                    subtitle = "Insert • Edit • Delete • Search",
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { onJumpTo(AdminSection.DATA_MANAGER) },
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "DB Reset",
                    value = "Safe Purge",
                    subtitle = "Clear tables • Users kept intact",
                    accentColor = semantic.error,
                    onClick = { onJumpTo(AdminSection.DB_RESET) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            PremiumSectionHeader(
                title = "Recent Activity & Security Events",
                trailing = {
                    TextButton(
                        onClick = { onJumpTo(AdminSection.AUDIT_LOGS) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("View All", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }

        if (logs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "No audit logs recorded yet",
                    subtitle = "Security, verification, payment, and compliance actions automatically log here in real time.",
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                )
            }
        } else {
            items(logs.take(5), key = { it.id }) { log ->
                AuditLogCard(log = log)
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = AppDesignTokens.CardShape,
        color = semantic.cardSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        shadowElevation = if (semantic.isDark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accentColor, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AdminUsersTab(
    currentAdminUid: String,
    usersState: UiState<List<UserProfile>>,
    onToggleUserStatus: (UserProfile) -> Unit,
    onOpenCreateUserOrAdmin: (ProvisionableRole) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var search by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("ALL") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PremiumPrimaryButton(
                text = "Create User",
                onClick = { onOpenCreateUserOrAdmin(ProvisionableRole.CLIENT) },
                icon = Icons.Filled.PersonAdd,
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_users_create_user_btn")
            )
            Button(
                onClick = { onOpenCreateUserOrAdmin(ProvisionableRole.ADMIN) },
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantic.gold,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("admin_users_create_admin_btn")
            ) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Admin", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search user name, email, city...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = AppDesignTokens.InputShape,
            colors = AppDesignTokens.outlinedTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("ALL", "CLIENT", "ADVOCATE", "AGENT", "ADMIN", "SUSPENDED").forEach { filter ->
                FilterChip(
                    selected = roleFilter == filter,
                    onClick = { roleFilter = filter },
                    label = { Text(filter) }
                )
            }
        }

        when (usersState) {
            is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
            is UiState.Error -> EmptyStateCard(
                title = "Users unavailable",
                subtitle = usersState.message,
                illustrationRes = R.drawable.img_empty_chambers_1797421712140
            )
            is UiState.Success -> {
                val q = search.trim().lowercase()
                val filtered = usersState.data.filter { user ->
                    val matchesRole = when (roleFilter) {
                        "ALL" -> true
                        "SUSPENDED" -> user.accountStatus == "SUSPENDED"
                        else -> user.role == roleFilter
                    }
                    val matchesSearch = q.isEmpty() ||
                        user.displayName.lowercase().contains(q) ||
                        user.email.lowercase().contains(q) ||
                        (user.city?.lowercase()?.contains(q) == true)
                    matchesRole && matchesSearch
                }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.People,
                        title = "No matching users",
                        subtitle = "Registered clients, advocates, agents, and admins appear here in real time.",
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id.ifBlank { it.userId } }) { user ->
                            val uid = user.id.ifBlank { user.userId }
                            val isSuspended = user.accountStatus == "SUSPENDED"
                            val isSelf = uid == currentAdminUid
                            val isPrimaryEmail = user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                            val canSuspendToggle = !isSelf && !isPrimaryEmail
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.displayName + if (isSelf) " (You)" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        PremiumStatusPill(
                                            label = user.accountStatus,
                                            foreground = if (isSuspended) semantic.error else semantic.success,
                                            background = if (isSuspended) semantic.errorBg else semantic.successBg
                                        )
                                    }
                                    Text(
                                        text = "Role: ${user.role} • ${user.city ?: "India"}, ${user.state ?: ""} • Joined ${formatShortDate(user.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!user.phone.isNullOrBlank()) {
                                        Text("Phone: ${user.phone}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (!user.agencyName.isNullOrBlank()) {
                                        Text("Agency: ${user.agencyName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (canSuspendToggle || isPrimaryEmail) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                                        ) {
                                            if (canSuspendToggle) {
                                                OutlinedButton(
                                                    onClick = { onToggleUserStatus(user) },
                                                    shape = AppDesignTokens.InputShape,
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = if (isSuspended) semantic.success else semantic.error
                                                    ),
                                                    border = BorderStroke(1.dp, (if (isSuspended) semantic.success else semantic.error).copy(alpha = 0.5f)),
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Text(if (isSuspended) "Reactivate Account" else "Suspend Account", fontWeight = FontWeight.SemiBold)
                                                }
                                            } else if (isPrimaryEmail) {
                                                PremiumStatusPill(label = "Primary Admin", foreground = semantic.gold, background = semantic.goldBg)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminVerificationsTab(
    advocatesState: UiState<List<AdvocateProfile>>,
    onVerifyAdvocate: (AdvocateProfile, VerificationStatus, String) -> Unit,
    onOpenOnboard: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    var reviewTarget by remember { mutableStateOf<AdvocateProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        PremiumPrimaryButton(
            text = "Onboard Verified Advocate",
            onClick = onOpenOnboard,
            icon = Icons.Filled.Add,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_onboard_advocate_button")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("ALL", "PENDING", "VERIFIED", "REJECTED").forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text(st) }
                )
            }
        }

        when (advocatesState) {
            is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
            is UiState.Error -> EmptyStateCard(
                title = "Advocate queue unavailable",
                subtitle = advocatesState.message,
                illustrationRes = R.drawable.img_empty_chambers_1797421712140
            )
            is UiState.Success -> {
                val filtered = advocatesState.data.filter {
                    statusFilter == "ALL" || it.verificationStatus == statusFilter
                }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Gavel,
                        title = "No advocates in this queue",
                        subtitle = "Use 'Onboard Verified Advocate' above or wait for advocate registrations.",
                        actionLabel = "Onboard Advocate",
                        onAction = onOpenOnboard,
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { adv ->
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(adv.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Spacer(Modifier.width(8.dp))
                                        VerificationBadgeChip(adv.verificationStatus)
                                    }
                                    Text(
                                        text = "Enrollment: ${adv.enrollmentNumber} (${adv.enrollmentDate}) • ${adv.stateBarCouncil}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "${adv.city}, ${adv.district}, ${adv.state} - ${adv.pinCode} • ${adv.practiceAreas.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!adv.verificationNote.isNullOrBlank()) {
                                        Text(
                                            text = "Admin Note: ${adv.verificationNote}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onVerifyAdvocate(adv, VerificationStatus.VERIFIED, "State Bar enrollment details reviewed and approved by Super Admin.") },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Verify", fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { reviewTarget = adv },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text("Review / Reject")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reviewTarget?.let { adv ->
        var selectedStatus by remember { mutableStateOf(VerificationStatus.fromWire(adv.verificationStatus)) }
        var remark by remember { mutableStateOf(adv.verificationNote ?: "") }
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("Verification Review: ${adv.fullName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enrollment: ${adv.enrollmentNumber} • ${adv.stateBarCouncil}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VerificationStatus.entries.forEach { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = { selectedStatus = st },
                                label = { Text(st.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = remark,
                        onValueChange = { remark = it },
                        label = { Text("Admin Verification Remark") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    shape = AppDesignTokens.InputShape,
                    onClick = {
                        onVerifyAdvocate(adv, selectedStatus, remark.trim().ifBlank { "Updated by Super Admin." })
                        reviewTarget = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save Decision", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { reviewTarget = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminPaymentsTab(
    paymentsState: UiState<List<PaymentRecord>>,
    complianceConfig: PlatformComplianceConfig,
    ledgerAuditResult: LedgerIntegrityAuditResult?,
    onRunLedgerAudit: () -> Unit,
    onSaveGatewayConfig: (PlatformComplianceConfig) -> Unit,
    onResolvePayment: (payment: PaymentRecord, status: PaymentStatus, note: String, refundAmountInr: Long?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var filter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var resolveTarget by remember { mutableStateOf<PaymentRecord?>(null) }

    val selectedProvider = PaymentGatewayProvider.fromWire(complianceConfig.paymentGatewayProvider)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
    ) {
        // 1. Sovereign Navy Payment Gateway Readiness & Security Audit Console
        item {
            PremiumHeroCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(22.dp))
                            Column {
                                Text("Pro Payment Gateway & Security Desk", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = semantic.onHero)
                                Text("Plug-and-Play Architecture • Future Live Ready", style = MaterialTheme.typography.labelSmall, color = semantic.goldBright)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        PremiumStatusPill(
                            label = "SANDBOX ONLY",
                            foreground = Color.White,
                            background = semantic.warning
                        )
                    }

                    Surface(shape = AppDesignTokens.InputShape, color = semantic.onHero.copy(alpha = 0.08f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Science, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Real payment testing is LOCKED (₹0 real charge). All checkout & refund flows route safely through Sandbox Adapter with Order IDs, Idempotency Keys & SHA-256 seals.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onHeroMuted
                            )
                        }
                    }

                    Text("Future Gateway Integration Slot (Sandbox Emulated):", style = MaterialTheme.typography.labelSmall, color = semantic.goldBright, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentGatewayProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = selectedProvider == provider,
                                onClick = {
                                    onSaveGatewayConfig(
                                        complianceConfig.copy(
                                            paymentEnvironment = "SANDBOX_TESTING",
                                            paymentGatewayProvider = provider.wireValue
                                        )
                                    )
                                },
                                label = {
                                    Text(
                                        text = when (provider) {
                                            PaymentGatewayProvider.SANDBOX_SIMULATOR -> "Sandbox Vault"
                                            PaymentGatewayProvider.RAZORPAY -> "Razorpay (Future)"
                                            PaymentGatewayProvider.CASHFREE -> "Cashfree (Future)"
                                            PaymentGatewayProvider.PHONEPE_PG -> "PhonePe (Future)"
                                            PaymentGatewayProvider.STRIPE_INDIA -> "Stripe IN (Future)"
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("admin_gateway_slot_${provider.wireValue}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Mandatory Payment PIN / Biometric Gate", style = MaterialTheme.typography.labelMedium, color = semantic.onHero, fontWeight = FontWeight.SemiBold)
                            Text("Require PBKDF2 PIN before every escrow lock, release & refund", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                        }
                        Switch(
                            checked = complianceConfig.requirePaymentPinForAll,
                            onCheckedChange = { enabled ->
                                onSaveGatewayConfig(complianceConfig.copy(requirePaymentPinForAll = enabled))
                            }
                        )
                    }

                    Button(
                        onClick = onRunLedgerAudit,
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.gold, contentColor = MaterialTheme.colorScheme.onSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_run_ledger_audit_btn")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Full SHA-256 Ledger Integrity Audit", fontWeight = FontWeight.Bold)
                    }

                    ledgerAuditResult?.let { audit ->
                        val allClean = audit.tamperedPayments == 0 && audit.flaggedIds.isEmpty()
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = if (allClean) semantic.escrowBg else semantic.errorBg,
                            border = BorderStroke(0.8.dp, (if (allClean) semantic.escrow else semantic.error).copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (allClean) "LEDGER AUDIT PASSED — ZERO TAMPERING DETECTED" else "ATTENTION: ${audit.flaggedIds.size} RECORD(S) FLAGGED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (allClean) semantic.escrow else semantic.error
                                )
                                Text(
                                    text = "Payments: ${audit.verifiedPayments}/${audit.totalPaymentsChecked} SHA-256 verified (${audit.unsealedOrLegacyPayments} legacy) • Withdrawals: ${audit.verifiedWithdrawals}/${audit.totalWithdrawalsChecked} verified",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (audit.flaggedIds.isNotEmpty()) {
                                    Text(
                                        text = "Flagged: ${audit.flaggedIds.take(4).joinToString(", ")}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Search Bar & Filter Chips
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search invoice #, order ID, client, advocate...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("admin_payments_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "All Records",
                    "ISSUES" to "Disputes / Refunds",
                    "ESCROW" to "In Escrow",
                    "RELEASED" to "Released / Paid",
                    "RESOLVED" to "Refunded / Resolved"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        when (paymentsState) {
            is UiState.Loading -> item {
                PremiumShimmerLoadingList(itemCount = 3)
            }
            is UiState.Error -> item {
                EmptyStateCard(
                    title = "Payments unavailable",
                    subtitle = paymentsState.message,
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                )
            }
            is UiState.Success -> {
                val q = searchQuery.trim().lowercase()
                val filtered = paymentsState.data.filter { pay ->
                    val statusMatch = when (filter) {
                        "ISSUES" -> pay.status in listOf("DISPUTED", "REFUND_REQUESTED")
                        "ESCROW" -> pay.status == "ESCROW_FUNDED"
                        "ALL" -> true
                        "RELEASED" -> pay.status in listOf("RELEASED", "PAID")
                        "RESOLVED" -> pay.status in listOf("RESOLVED", "REFUNDED", "PARTIALLY_REFUNDED")
                        else -> pay.status == filter
                    }
                    val queryMatch = q.isBlank() ||
                        pay.invoiceNumber.lowercase().contains(q) ||
                        pay.clientName.lowercase().contains(q) ||
                        pay.advocateName.lowercase().contains(q) ||
                        pay.description.lowercase().contains(q) ||
                        (pay.gatewayOrderId?.lowercase()?.contains(q) == true) ||
                        (pay.paymentReference?.lowercase()?.contains(q) == true)
                    statusMatch && queryMatch
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Payments,
                            title = "No payment records in this view",
                            subtitle = "Escrow vaults, disputed invoices, refund requests, and credit notes appear here for Super Admin arbitration.",
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { pay ->
                        val st = PaymentStatus.fromWire(pay.status)
                        val isIssue = st == PaymentStatus.DISPUTED || st == PaymentStatus.REFUND_REQUESTED
                        val sealValid = remember(pay) { pay.verifyLedgerIntegrity() }
                        PremiumSurfaceCard(
                            accentBorder = if (isIssue) semantic.error.copy(alpha = 0.6f) else semantic.cardBorder
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${pay.invoiceNumber} • ₹${pay.effectiveTotalInr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        PremiumStatusPill(
                                            label = st.label,
                                            foreground = if (isIssue) semantic.error else semantic.success,
                                            background = if (isIssue) semantic.errorBg else semantic.successBg
                                        )
                                        IconButton(
                                            onClick = {
                                                ProDocumentPrintEngine.printPaymentReceipt(context, pay) { err ->
                                                    onShowMessage(err)
                                                }
                                            }
                                        ) {
                                            Icon(
                                                Icons.Filled.Print,
                                                contentDescription = "Print Receipt",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Text("Client: ${pay.clientName} ↔ Advocate: ${pay.advocateName}", style = MaterialTheme.typography.bodySmall)
                                Text(pay.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!pay.gatewayOrderId.isNullOrBlank()) {
                                    Text(
                                        text = "Gateway: ${pay.gatewayProvider ?: "SANDBOX"} • Order: ${pay.gatewayOrderId}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.teal
                                    )
                                }
                                if (pay.effectiveRefundedInr > 0L) {
                                    Text(
                                        "Refunded to Client: ₹${pay.effectiveRefundedInr} (${pay.creditNoteNumber ?: "Credit Note"})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (!pay.paymentReference.isNullOrBlank()) {
                                    Text("Sandbox Ref: ${pay.paymentReference}", style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    text = if (sealValid) "SHA-256 Ledger Verified" else "Pre-V2 / Unsealed Record",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sealValid) semantic.success else semantic.warning
                                )
                                if (!pay.issueNote.isNullOrBlank()) {
                                    Surface(
                                        color = semantic.errorBg,
                                        shape = AppDesignTokens.InputShape,
                                        border = BorderStroke(0.8.dp, semantic.error.copy(alpha = 0.28f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Reported Issue: ${pay.issueNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.error,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                                if (!pay.adminResolutionNote.isNullOrBlank()) {
                                    Text("Admin Arbitration: ${pay.adminResolutionNote}", style = MaterialTheme.typography.labelSmall, color = semantic.success)
                                }
                                Text(formatTimestamp(pay.updatedAt ?: pay.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(
                                    onClick = { resolveTarget = pay },
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Arbitrate Escrow / Update Status", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    resolveTarget?.let { pay ->
        var nextStatus by remember { mutableStateOf(PaymentStatus.RESOLVED) }
        var partialRefundText by remember { mutableStateOf((pay.effectiveTotalInr / 2L).coerceAtLeast(1L).toString()) }
        var note by remember { mutableStateOf(pay.adminResolutionNote ?: "") }
        AlertDialog(
            onDismissRequest = { resolveTarget = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("Arbitrate Escrow (${pay.invoiceNumber})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Gross Total: ₹${pay.effectiveTotalInr} • Client: ${pay.clientName} ↔ Advocate: ${pay.advocateName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            PaymentStatus.RELEASED to "Release to Adv",
                            PaymentStatus.REFUNDED to "Full Refund",
                            PaymentStatus.PARTIALLY_REFUNDED to "Split Refund",
                            PaymentStatus.RESOLVED to "Resolved"
                        ).forEach { (st, lbl) ->
                            FilterChip(
                                selected = nextStatus == st,
                                onClick = { nextStatus = st },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    if (nextStatus == PaymentStatus.PARTIALLY_REFUNDED) {
                        OutlinedTextField(
                            value = partialRefundText,
                            onValueChange = { partialRefundText = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("Client Refund Share (₹1..₹${pay.effectiveTotalInr})") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Binding Arbitration Order *") },
                        minLines = 3,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    shape = AppDesignTokens.InputShape,
                    onClick = {
                        val splitAmt = if (nextStatus == PaymentStatus.PARTIALLY_REFUNDED) partialRefundText.toLongOrNull() else null
                        onResolvePayment(pay, nextStatus, note.trim().ifBlank { "Reviewed and arbitrated by Super Admin." }, splitAmt)
                        resolveTarget = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Seal Arbitration", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { resolveTarget = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminComplaintsTab(
    complaintsState: UiState<List<ComplaintRecord>>,
    onUpdateComplaint: (complaintId: String, status: ComplaintStatus, note: String, actionTaken: String?, assignedOfficer: String?) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var filter by remember { mutableStateOf("ALL") }
    var trackFilter by remember { mutableStateOf("ALL") }
    var activeComplaint by remember { mutableStateOf<ComplaintRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("ALL", "OPEN", "INVESTIGATING", "RESOLVED", "DISMISSED").forEach { st ->
                FilterChip(selected = filter == st, onClick = { filter = st }, label = { Text(st) })
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to "All Tracks",
                GrievanceTrack.CLIENT_COMPLAINT.wireValue to "Client",
                GrievanceTrack.ADVOCATE_COMPLAINT.wireValue to "Advocate",
                GrievanceTrack.DATA_PRIVACY_SECURITY.wireValue to "DPDP / Security"
            ).forEach { (key, lbl) ->
                FilterChip(selected = trackFilter == key, onClick = { trackFilter = key }, label = { Text(lbl) })
            }
        }

        when (complaintsState) {
            is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
            is UiState.Error -> EmptyStateCard(
                title = "Grievances unavailable",
                subtitle = complaintsState.message,
                illustrationRes = R.drawable.img_empty_chambers_1797421712140
            )
            is UiState.Success -> {
                val filtered = complaintsState.data.filter { item ->
                    val matchesStatus = filter == "ALL" || item.status == filter
                    val matchesTrack = trackFilter == "ALL" || (item.grievanceTrack ?: GrievanceTrack.CLIENT_COMPLAINT.wireValue) == trackFilter
                    matchesStatus && matchesTrack
                }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Report,
                        title = "No grievances in this queue",
                        subtitle = "Client, Advocate, and DPDP Privacy/Security tickets appear here with IT Rules 24h/7d & E-Commerce 48h/30d SLAs.",
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            val st = ComplaintStatus.fromWire(item.status)
                            val track = GrievanceTrack.fromWire(item.grievanceTrack)
                            val (fg, bg) = when (st) {
                                ComplaintStatus.OPEN -> semantic.error to semantic.errorBg
                                ComplaintStatus.RESOLVED -> semantic.success to semantic.successBg
                                else -> semantic.info to semantic.infoBg
                            }
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Ticket #${item.id}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${track.label} • ${item.category.replace("_", " ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        PremiumStatusPill(
                                            label = st.label,
                                            foreground = fg,
                                            background = bg
                                        )
                                    }
                                    Text("Reporter: ${item.reporterName} • Subject: ${item.targetName}", style = MaterialTheme.typography.bodySmall)
                                    Text(item.description, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "Officer: ${item.assignedOfficer ?: GRIEVANCE_OFFICER_NAME} • SLA: Ack ${item.slaAcknowledgementTarget ?: track.ackSla} / Resolve ${item.slaResolutionTarget ?: track.resolutionSla}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!item.actionTaken.isNullOrBlank()) {
                                        Text("Action Taken: ${item.actionTaken}", style = MaterialTheme.typography.labelSmall, color = semantic.success)
                                    }
                                    if (!item.adminNote.isNullOrBlank()) {
                                        Text("Officer Note: ${item.adminNote}", style = MaterialTheme.typography.labelSmall, color = semantic.success)
                                    }
                                    Text(
                                        text = "Submitted: ${formatTimestamp(item.createdAt)}" +
                                            (if (item.resolvedAt != null) " • Resolved: ${formatTimestamp(item.resolvedAt)}" else ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = { activeComplaint = item },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("Acknowledge / Record Grievance Action")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeComplaint?.let { item ->
        var nextStatus by remember { mutableStateOf(ComplaintStatus.INVESTIGATING) }
        var officer by remember { mutableStateOf(item.assignedOfficer ?: GRIEVANCE_OFFICER_NAME) }
        var actionTaken by remember { mutableStateOf(item.actionTaken ?: "") }
        var note by remember { mutableStateOf(item.adminNote ?: "") }
        AlertDialog(
            onDismissRequest = { activeComplaint = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("Grievance Officer Action (#${item.id})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ComplaintStatus.INVESTIGATING, ComplaintStatus.RESOLVED, ComplaintStatus.DISMISSED).forEach { st ->
                            FilterChip(selected = nextStatus == st, onClick = { nextStatus = st }, label = { Text(st.name) })
                        }
                    }
                    OutlinedTextField(
                        value = officer,
                        onValueChange = { officer = it },
                        label = { Text("Assigned Grievance Officer") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = actionTaken,
                        onValueChange = { actionTaken = it },
                        label = { Text("Statutory Action Taken") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Resolution / Moderation Note") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    shape = AppDesignTokens.InputShape,
                    onClick = {
                        onUpdateComplaint(
                            item.id,
                            nextStatus,
                            note.trim().ifBlank { "Reviewed by Grievance Officer." },
                            actionTaken.trim().ifBlank { null },
                            officer.trim().ifBlank { GRIEVANCE_OFFICER_NAME }
                        )
                        activeComplaint = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save & Audit", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { activeComplaint = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminAuditLogsTab(
    auditLogsState: UiState<List<AuditLog>>
) {
    var categoryFilter by remember { mutableStateOf("ALL") }
    var severityFilter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Filter by actor email, action, or details...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = AppDesignTokens.InputShape,
            colors = AppDesignTokens.outlinedTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL", "CASE_MARKET", "SECURITY", "AUTH", "USER", "VERIFICATION", "ENQUIRY", "PAYMENT", "COMPLAINT", "COMPLIANCE").forEach { cat ->
                FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat) })
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ALL", "INFO", "WARNING", "HIGH").forEach { sev ->
                FilterChip(selected = severityFilter == sev, onClick = { severityFilter = sev }, label = { Text("Severity: $sev") })
            }
        }

        when (auditLogsState) {
            is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
            is UiState.Error -> EmptyStateCard(
                title = "Audit logs unavailable",
                subtitle = auditLogsState.message,
                illustrationRes = R.drawable.img_empty_chambers_1797421712140
            )
            is UiState.Success -> {
                val q = search.trim().lowercase()
                val filtered = auditLogsState.data.filter { log ->
                    val matchesCat = categoryFilter == "ALL" || log.category == categoryFilter
                    val matchesSev = severityFilter == "ALL" || log.severity == severityFilter
                    val matchesSearch = q.isEmpty() ||
                        log.actorEmail.lowercase().contains(q) ||
                        log.action.lowercase().contains(q) ||
                        log.details.lowercase().contains(q)
                    matchesCat && matchesSev && matchesSearch
                }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "No matching audit logs",
                        subtitle = "All security, user, verification, enquiry, and payment operations are recorded immutably.",
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { log ->
                            AuditLogCard(log = log)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditLogCard(log: AuditLog) {
    val semantic = MaterialTheme.appColors
    val (bg, fg) = when (log.severity) {
        "HIGH" -> semantic.errorBg to semantic.error
        "WARNING" -> semantic.warningBg to semantic.warning
        else -> semantic.infoBg to semantic.info
    }
    PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (log.severity == "HIGH" || log.severity == "WARNING") {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = log.severity,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = log.action,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                PremiumStatusPill(
                    label = "${log.category} • ${log.severity}",
                    foreground = fg,
                    background = bg
                )
            }
            Text(log.details, style = MaterialTheme.typography.bodySmall)
            Text(
                text = "Actor: ${log.actorEmail} (${log.actorRole}) • ${formatTimestamp(log.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminComplianceTab(
    complianceConfig: PlatformComplianceConfig,
    onSaveCompliance: (PlatformComplianceConfig) -> Unit,
    onOpenLegalCenter: () -> Unit = {}
) {
    val semantic = MaterialTheme.appColors
    var proposals by remember(complianceConfig) { mutableStateOf(complianceConfig.marketplaceProposalsEnabled) }
    var payments by remember(complianceConfig) { mutableStateOf(complianceConfig.paymentsModuleEnabled) }
    var paidRanking by remember(complianceConfig) { mutableStateOf(complianceConfig.paidRankingEnabled) }
    var publicRatings by remember(complianceConfig) { mutableStateOf(complianceConfig.publicRatingsEnabled) }
    var agentCommission by remember(complianceConfig) { mutableStateOf(complianceConfig.agentCommissionEnabled) }
    var photosPublic by remember(complianceConfig) { mutableStateOf(complianceConfig.advocatePhotosPublic) }
    var notice by remember(complianceConfig) { mutableStateOf(complianceConfig.complianceNotice) }

    val implementedCount = IndiaLegalDocuments.masterComplianceAudit.count { it.implementedInApp }
    val totalAuditCount = IndiaLegalDocuments.masterComplianceAudit.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        BciComplianceBanner(
            notice = "India Compliance Controls: BCI Rule 36, DPDP Act 2023 (phased through 13 May 2027), RBI PA Directions, and CERT-In 6-hour incident readiness. Keep paid promotion, solicitation, public ratings, and commissions OFF unless cleared by written legal opinion."
        )

        // Pre-Launch India Compliance Readiness Summary Card
        PremiumHeroCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "India Pre-Launch Audit: $implementedCount / $totalAuditCount In-App Controls Active",
                    style = MaterialTheme.typography.titleSmall,
                    color = semantic.onHero,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "CERT-In Readiness: $CERT_IN_REPORTING_WINDOW. Private client–advocate chats & case documents are blocked from default Admin reads in Firestore Rules (BSA s.132).",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.goldBright
                )
                OutlinedButton(
                    onClick = onOpenLegalCenter,
                    shape = AppDesignTokens.InputShape,
                    border = BorderStroke(1.dp, semantic.gold),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("View & Export All 12 Legal Policies", color = semantic.goldBright, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        ComplianceSwitchRow(
            title = "Legal Enquiry & Structured Proposals",
            subtitle = "Allows clients to submit enquiries and receive factual scope responses.",
            checked = proposals,
            onCheckedChange = { proposals = it }
        )
        ComplianceSwitchRow(
            title = "Engagement Fee & Invoice Tracking (Sandbox)",
            subtitle = "Enables sandbox fee invoices, GST SAC 998211 records, and dispute escalation.",
            checked = payments,
            onCheckedChange = { payments = it }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ComplianceSwitchRow(
            title = "Paid Advocate Ranking / Sponsored Listings",
            subtitle = "PROHIBITED under BCI Rule 36 — keep OFF.",
            checked = paidRanking,
            onCheckedChange = { paidRanking = it }
        )
        ComplianceSwitchRow(
            title = "Public Star Ratings & Testimonials",
            subtitle = "RESTRICTED under BCI Rule 36 — keep OFF unless cleared by legal counsel.",
            checked = publicRatings,
            onCheckedChange = { publicRatings = it }
        )
        ComplianceSwitchRow(
            title = "Agent Referral Commissions",
            subtitle = "PROHIBITED under BCI Rule 36 — keep OFF.",
            checked = agentCommission,
            onCheckedChange = { agentCommission = it }
        )
        ComplianceSwitchRow(
            title = "Public Advocate Profile Photos",
            subtitle = "Optional privacy toggle; initials monogram used when disabled.",
            checked = photosPublic,
            onCheckedChange = { photosPublic = it }
        )

        OutlinedTextField(
            value = notice,
            onValueChange = { notice = it },
            label = { Text("Platform Compliance Banner Text") },
            minLines = 3,
            shape = AppDesignTokens.InputShape,
            colors = AppDesignTokens.outlinedTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onSaveCompliance(
                    complianceConfig.copy(
                        marketplaceProposalsEnabled = proposals,
                        paymentsModuleEnabled = payments,
                        paidRankingEnabled = paidRanking,
                        publicRatingsEnabled = publicRatings,
                        agentCommissionEnabled = agentCommission,
                        advocatePhotosPublic = photosPublic,
                        complianceNotice = notice.trim()
                    )
                )
            },
            shape = AppDesignTokens.InputShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDesignTokens.ButtonHeight)
                .testTag("save_compliance_config_button")
        ) {
            Text("Save & Audit Compliance Settings", fontWeight = FontWeight.Bold)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PremiumSectionHeader(title = "6-Phase Launch Blocker & Audit Checklist")
        IndiaLegalDocuments.masterComplianceAudit.forEach { item ->
            PremiumSurfaceCard(
                accentBorder = if (item.implementedInApp) semantic.success.copy(alpha = 0.45f) else semantic.warning.copy(alpha = 0.55f),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.phase, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        PremiumStatusPill(
                            label = if (item.implementedInApp) "${item.priority} • IN-APP READY" else "${item.priority} • EXTERNAL ACTION",
                            foreground = if (item.implementedInApp) semantic.success else semantic.warning,
                            background = if (item.implementedInApp) semantic.successBg else semantic.warningBg
                        )
                    }
                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(item.guidance, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun ComplianceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    PremiumSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
