package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DocumentAttachmentHelper
import com.example.core.EncodedAttachment
import com.example.core.ProDocumentPrintEngine
import com.example.core.SecurityEngine
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.AgreementStatus
import com.example.data.CaseDocument
import com.example.data.DocumentCategory
import com.example.data.EngagementMilestone
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.data.MilestoneStatus
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.SandboxPaymentMethod
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.RateAdvocateDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatterWorkspaceScreen(
    enquiry: LegalEnquiry,
    currentUserId: String,
    isAdmin: Boolean = false,
    milestonesState: UiState<List<EngagementMilestone>>,
    documentsState: UiState<List<CaseDocument>> = UiState.Success(emptyList()),
    existingReview: AdvocateReview? = null,
    matterPayments: List<PaymentRecord>,
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenPaymentsHub: () -> Unit,
    onCreateMilestone: (title: String, scope: String, amountInr: Long, dueLabel: String, maxRevisions: Int, orderIndex: Int) -> Unit,
    onDeleteMilestone: (milestoneId: String) -> Unit,
    onAdvocateUpdateMilestone: (milestoneId: String, nextStatus: MilestoneStatus, deliverableNote: String?, deliverableFile: String?) -> Unit,
    onClientRequestRevision: (milestone: EngagementMilestone, feedback: String) -> Unit,
    onFundMilestoneEscrow: (milestone: EngagementMilestone, applyGst18: Boolean, method: SandboxPaymentMethod) -> Unit,
    onReleaseMilestoneEscrow: (payment: PaymentRecord) -> Unit,
    onSignAgreement: (isAdvocate: Boolean, terms: String, totalFeeInr: Long, maxRevisions: Int, includeLogo: Boolean, logoUrl: String?) -> Unit,
    advocateProfile: AdvocateProfile? = null,
    onSaveAdvocateChamberLogo: (String?) -> Unit = {},
    onUpdateAgreementLogo: (logoUrl: String?, includeLogo: Boolean) -> Unit = { _, _ -> },
    onUpdateCourtTracking: (
        courtName: String?,
        cnrNumber: String?,
        stateCourtCode: String?,
        sciCategoryCode: String?,
        isPil: Boolean
    ) -> Unit = { _, _, _, _, _ -> },
    onUploadCaseDocument: (title: String, category: DocumentCategory, attachment: EncodedAttachment, notes: String?) -> Unit = { _, _, _, _ -> },
    onDeleteCaseDocument: (docId: String) -> Unit = {},
    onSubmitReview: (rating: Int, comment: String?) -> Unit = { _, _ -> },
    onClientAdvanceStatus: (EnquiryStatus) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onRequirePaymentPin: (title: String, subtitle: String, onAuthorized: () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)
    val isAdvocate = currentUserId == enquiry.advocateId
    val isClient = currentUserId == enquiry.clientId || (!enquiry.agentId.isNullOrBlank() && currentUserId == enquiry.agentId)
    var selectedTab by remember { mutableIntStateOf(0) }

    var showAddMilestoneDialog by remember { mutableStateOf(false) }
    var deliverableTarget by remember { mutableStateOf<EngagementMilestone?>(null) }
    var revisionTarget by remember { mutableStateOf<EngagementMilestone?>(null) }
    var fundTarget by remember { mutableStateOf<EngagementMilestone?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }
    var showCloseWorkDialog by remember { mutableStateOf(false) }

    val milestones = (milestonesState as? UiState.Success)?.data.orEmpty()
    val caseDocs = (documentsState as? UiState.Success)?.data.orEmpty()
    val totalProposedInr = milestones.sumOf { it.amountInr }.takeIf { it > 0L } ?: (enquiry.feeEstimateInr ?: 0L)
    val agreementStatus = AgreementStatus.fromWire(enquiry.agreementStatus)
    val enquiryStatus = EnquiryStatus.fromWire(enquiry.status)
    val isMatterClosed = enquiryStatus.terminal()
    val blockingEscrowPayment = remember(matterPayments) {
        matterPayments.firstOrNull { pay ->
            val ps = PaymentStatus.fromWire(pay.status)
            ps == PaymentStatus.ESCROW_FUNDED || ps == PaymentStatus.DISPUTED || ps == PaymentStatus.REFUND_REQUESTED
        }
    }

    val semantic = MaterialTheme.appColors

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            PremiumSubScreenTopBar(
                title = "Matter Workspace",
                subtitle = "${enquiry.practiceArea} • ${enquiryStatus.label}",
                onBack = onBack,
                backTestTag = "workspace_back_button",
                actions = {
                    IconButton(onClick = onOpenChat, modifier = Modifier.testTag("workspace_chat_button")) {
                        Icon(Icons.Filled.Forum, contentDescription = "Open Confidential Chat", tint = semantic.onHero)
                    }
                    IconButton(onClick = onOpenPaymentsHub, modifier = Modifier.testTag("workspace_payments_button")) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Open Escrow Hub", tint = semantic.onHero)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Editorial Matter Hero Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(semantic.heroEnd, semantic.heroMid, semantic.heroStart)))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = AppDesignTokens.MaxContentWidth),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = if (isAdvocate) enquiry.clientName else enquiry.advocateName,
                            photoUrl = if (isAdvocate) enquiry.clientPhotoUrl else enquiry.advocatePhotoUrl,
                            sizeDp = 42,
                            showGoldRing = !isAdvocate
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = enquiry.subject,
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.onHero,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                            Text(
                                text = if (isAdvocate) "Client: ${enquiry.clientName}" else "Advocate: ${enquiry.advocateName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onHeroMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = semantic.gold.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, semantic.gold)
                        ) {
                            Text(
                                text = "₹$totalProposedInr",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.goldBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Post-completion Client Rating & Review Banner OR Client Complete/Close Work Action Strip
                    if (isMatterClosed) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.onHero.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("workspace_archived_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Matter ${enquiryStatus.label} • Read-Only Archive (Chat, Uploads, Deletions & Edits Locked)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    } else if (isClient) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.onHero.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCloseWorkDialog = true }
                                .testTag("workspace_client_close_work_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (blockingEscrowPayment != null) {
                                            "Active escrow (${blockingEscrowPayment.invoiceNumber}) must settle before closing work"
                                        } else {
                                            "Work finished? Mark Completed or Close Matter & archive records"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.onHero,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "FINISH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.goldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (isClient && isMatterClosed) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.gold.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRateDialog = true }
                                .testTag("workspace_rate_advocate_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Rating",
                                        tint = semantic.goldBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (existingReview != null) {
                                            "Your Rating: ${existingReview.rating}/5 ★ — Tap to edit feedback"
                                        } else {
                                            "Matter Completed! Rate ${enquiry.advocateName} & add optional comment"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.onHero,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = if (existingReview != null) "EDIT" else "RATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.goldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(semantic.cardSurface),
                contentAlignment = Alignment.Center
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = semantic.cardSurface,
                    edgePadding = 8.dp,
                    modifier = Modifier.widthIn(max = AppDesignTokens.MaxContentWidth)
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Milestones (${milestones.size})") },
                        modifier = Modifier.testTag("workspace_tab_milestones")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Case Docs (${caseDocs.size})") },
                        modifier = Modifier.testTag("workspace_tab_documents")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Agreement") },
                        modifier = Modifier.testTag("workspace_tab_agreement")
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Escrow (${matterPayments.size})") },
                        modifier = Modifier.testTag("workspace_tab_escrow")
                    )
                    Tab(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        text = { Text("eCourts") },
                        modifier = Modifier.testTag("workspace_tab_ecourts")
                    )
                }
            }

            when (selectedTab) {
                0 -> MilestonesTabContent(
                    milestonesState = milestonesState,
                    matterPayments = matterPayments,
                    isAdvocate = isAdvocate,
                    isClient = isClient,
                    isMatterClosed = isMatterClosed,
                    onAddMilestone = { showAddMilestoneDialog = true },
                    onDeleteMilestone = onDeleteMilestone,
                    onStartWork = { ms ->
                        onAdvocateUpdateMilestone(ms.id, MilestoneStatus.IN_PROGRESS, null, null)
                    },
                    onOpenDeliverableModal = { deliverableTarget = it },
                    onOpenFundModal = { fundTarget = it },
                    onOpenRevisionModal = { revisionTarget = it },
                    onApproveAndRelease = { ms, linkedPay ->
                        onRequirePaymentPin(
                            "Authorize Escrow Release",
                            "Enter Payment PIN to approve '${ms.title}' and release ₹${linkedPay.effectiveTotalInr} to ${enquiry.advocateName}."
                        ) {
                            onReleaseMilestoneEscrow(linkedPay)
                        }
                    }
                )

                1 -> CaseDocumentsTabContent(
                    documentsState = documentsState,
                    currentUserId = currentUserId,
                    isAdmin = isAdmin,
                    isMatterClosed = isMatterClosed,
                    onUploadDocument = onUploadCaseDocument,
                    onDeleteDocument = onDeleteCaseDocument,
                    onShowMessage = onShowMessage
                )

                2 -> DigitalAgreementTabContent(
                    enquiry = enquiry,
                    milestones = milestones,
                    advocateProfile = advocateProfile,
                    agreementStatus = agreementStatus,
                    totalFeeInr = totalProposedInr,
                    isAdvocate = isAdvocate,
                    isClient = isClient,
                    onSaveChamberLogo = onSaveAdvocateChamberLogo,
                    onUpdateAgreementLogo = onUpdateAgreementLogo,
                    onShowMessage = onShowMessage,
                    onSign = { terms, maxRev, includeLogo, logoUrl ->
                        onRequirePaymentPin(
                            "Sign Digital Engagement Agreement",
                            "Verify your PIN to apply your timestamped SHA-256 digital signature."
                        ) {
                            onSignAgreement(isAdvocate, terms, totalProposedInr, maxRev, includeLogo, logoUrl)
                        }
                    }
                )

                3 -> MatterEscrowTabContent(
                    payments = matterPayments,
                    advocateProfile = advocateProfile,
                    onOpenFullHub = onOpenPaymentsHub,
                    onShowMessage = onShowMessage
                )

                4 -> com.example.ui.components.EcourtsTrackingTabContent(
                    enquiry = enquiry,
                    canEdit = (isAdvocate || isClient || isAdmin) && !isMatterClosed,
                    onSaveCourtTracking = onUpdateCourtTracking,
                    onShowMessage = onShowMessage
                )
            }
        }
    }

    if (showRateDialog) {
        RateAdvocateDialog(
            advocateName = enquiry.advocateName,
            advocatePhotoUrl = enquiry.advocatePhotoUrl,
            matterSubject = enquiry.subject,
            existingReview = existingReview,
            onSubmit = { rating, comment ->
                onSubmitReview(rating, comment)
            },
            onDismiss = { showRateDialog = false }
        )
    }

    if (showCloseWorkDialog) {
        AlertDialog(
            onDismissRequest = { showCloseWorkDialog = false },
            title = { Text("Finalize & Archive Work", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (blockingEscrowPayment != null) {
                        Surface(
                            color = semantic.errorBg,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Escrow Payment ${blockingEscrowPayment.invoiceNumber} is still ${PaymentStatus.fromWire(blockingEscrowPayment.status).label}. Please release escrow or resolve the dispute in the Escrow Hub before finalizing this work.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.error,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Choose how to finalize \"${enquiry.subject}\":",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Once marked Completed or Closed:\n• Confidential chat becomes Read-Only Archived\n• Case document upload & deletion are permanently disabled\n• New milestones, invoices, and agreement edits are locked\n• Both parties receive a transactional email confirmation",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (blockingEscrowPayment == null) {
                    Button(
                        onClick = {
                            showCloseWorkDialog = false
                            onClientAdvanceStatus(EnquiryStatus.COMPLETED)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                        modifier = Modifier.testTag("workspace_confirm_complete_work_button")
                    ) {
                        Text("Mark Completed")
                    }
                } else {
                    Button(
                        onClick = {
                            showCloseWorkDialog = false
                            onOpenPaymentsHub()
                        }
                    ) {
                        Text("Open Escrow Hub")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (blockingEscrowPayment == null) {
                        TextButton(
                            onClick = {
                                showCloseWorkDialog = false
                                onClientAdvanceStatus(EnquiryStatus.CLOSED)
                            },
                            modifier = Modifier.testTag("workspace_confirm_close_matter_button")
                        ) {
                            Text("Close Matter", color = semantic.error)
                        }
                    }
                    TextButton(onClick = { showCloseWorkDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (showAddMilestoneDialog) {
        AddMilestoneProposalDialog(
            nextOrder = milestones.size + 1,
            onDismiss = { showAddMilestoneDialog = false },
            onCreate = { title, scope, amt, due, maxRev ->
                onCreateMilestone(title, scope, amt, due, maxRev, milestones.size + 1)
                showAddMilestoneDialog = false
            }
        )
    }

    deliverableTarget?.let { ms ->
        SubmitDeliverableDialog(
            milestone = ms,
            onDismiss = { deliverableTarget = null },
            onSubmit = { note, fileName ->
                onAdvocateUpdateMilestone(ms.id, MilestoneStatus.DELIVERED, note, fileName)
                deliverableTarget = null
            }
        )
    }

    revisionTarget?.let { ms ->
        RequestRevisionDialog(
            milestone = ms,
            onDismiss = { revisionTarget = null },
            onSubmit = { feedback ->
                onClientRequestRevision(ms, feedback)
                revisionTarget = null
            }
        )
    }

    fundTarget?.let { ms ->
        SandboxFundMilestoneDialog(
            milestone = ms,
            onDismiss = { fundTarget = null },
            onConfirmFund = { applyGst, method ->
                fundTarget = null
                val breakdown = SecurityEngine.computeGstBreakdown(ms.amountInr, applyGst)
                onRequirePaymentPin(
                    "Confirm Sandbox Escrow Funding",
                    "Lock ₹${breakdown.totalAmountInr} (Sandbox ₹0 real charge) via ${method.label} for '${ms.title}'."
                ) {
                    onFundMilestoneEscrow(ms, applyGst, method)
                }
            }
        )
    }
}

@Composable
private fun MilestonesTabContent(
    milestonesState: UiState<List<EngagementMilestone>>,
    matterPayments: List<PaymentRecord>,
    isAdvocate: Boolean,
    isClient: Boolean,
    isMatterClosed: Boolean,
    onAddMilestone: () -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onStartWork: (EngagementMilestone) -> Unit,
    onOpenDeliverableModal: (EngagementMilestone) -> Unit,
    onOpenFundModal: (EngagementMilestone) -> Unit,
    onOpenRevisionModal: (EngagementMilestone) -> Unit,
    onApproveAndRelease: (EngagementMilestone, PaymentRecord) -> Unit
) {
    val semantic = MaterialTheme.appColors
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = AppDesignTokens.MaxContentWidth),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isMatterClosed) {
            item {
                PremiumSurfaceCard(
                    elevated = true,
                    accentBorder = semantic.goldBorder,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Milestones are locked in Read-Only Archive mode because this engagement is finalized.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (isAdvocate) {
            item {
                Button(
                    onClick = onAddMilestone,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppDesignTokens.ButtonHeight)
                        .testTag("workspace_add_milestone_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Propose New Freelancing Milestone", fontWeight = FontWeight.Bold)
                }
            }
        }

        when (milestonesState) {
            is UiState.Loading -> item {
                PremiumShimmerLoadingList(itemCount = 3)
            }

            is UiState.Error -> item {
                Text(milestonesState.message, color = semantic.error)
            }

            is UiState.Success -> {
                val list = milestonesState.data
                if (list.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.AssignmentTurnedIn,
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                            title = "No Milestones Proposed Yet",
                            subtitle = if (isAdvocate) {
                                "Break this legal matter into clear milestones (e.g., Research & Drafting, Filing, Hearing) with fees and revision limits."
                            } else {
                                "Once your Advocate proposes milestones, you can review the scope, fund each milestone into Sandbox Escrow, review deliverables, and release funds securely."
                            }
                        )
                    }
                } else {
                    items(list, key = { it.id }) { ms ->
                        val linkedPayment = matterPayments.firstOrNull { it.id == ms.paymentId || it.milestoneId == ms.id }
                        MilestoneTimelineCard(
                            milestone = ms,
                            linkedPayment = linkedPayment,
                            isAdvocate = isAdvocate,
                            isClient = isClient,
                            isMatterClosed = isMatterClosed,
                            onDelete = { onDeleteMilestone(ms.id) },
                            onStartWork = { onStartWork(ms) },
                            onSubmitDeliverable = { onOpenDeliverableModal(ms) },
                            onFundEscrow = { onOpenFundModal(ms) },
                            onRequestRevision = { onOpenRevisionModal(ms) },
                            onApproveRelease = { pay -> onApproveAndRelease(ms, pay) }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MilestoneTimelineCard(
    milestone: EngagementMilestone,
    linkedPayment: PaymentRecord?,
    isAdvocate: Boolean,
    isClient: Boolean,
    isMatterClosed: Boolean,
    onDelete: () -> Unit,
    onStartWork: () -> Unit,
    onSubmitDeliverable: () -> Unit,
    onFundEscrow: () -> Unit,
    onRequestRevision: () -> Unit,
    onApproveRelease: (PaymentRecord) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val status = MilestoneStatus.fromWire(milestone.status)
    val (badgeBg, badgeFg) = when (status) {
        MilestoneStatus.PROPOSED -> semantic.goldBg to semantic.onGoldBg
        MilestoneStatus.ESCROW_FUNDED -> semantic.tealBg to semantic.teal
        MilestoneStatus.IN_PROGRESS -> semantic.infoBg to semantic.info
        MilestoneStatus.DELIVERED -> semantic.warningBg to semantic.warning
        MilestoneStatus.REVISION_REQUESTED -> semantic.errorBg to semantic.error
        MilestoneStatus.APPROVED -> semantic.escrowBg to semantic.escrow
        MilestoneStatus.DISPUTED, MilestoneStatus.REFUNDED -> semantic.errorBg to semantic.error
    }

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Milestone #${milestone.orderIndex}",
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.gold,
                    fontWeight = FontWeight.Bold
                )
                PremiumStatusPill(
                    label = status.label,
                    foreground = badgeFg,
                    background = badgeBg
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "₹${milestone.amountInr}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = milestone.scopeDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!milestone.dueLabel.isNullOrBlank()) {
                    Text(
                        text = "Due: ${milestone.dueLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Revisions: ${milestone.revisionsUsed}/${milestone.maxRevisions}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!milestone.deliverableNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.escrowBg.copy(alpha = 0.7f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Submitted Deliverable",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.escrow,
                            fontWeight = FontWeight.Bold
                        )
                        Text(milestone.deliverableNote, style = MaterialTheme.typography.bodySmall)
                        if (!milestone.deliverableFileName.isNullOrBlank()) {
                            Text(
                                text = "Attachment: ${milestone.deliverableFileName}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.teal
                            )
                        }
                    }
                }
            }

            if (!milestone.revisionFeedback.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.warningBg.copy(alpha = 0.8f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            text = "Client Revision / Review Note",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            fontWeight = FontWeight.Bold
                        )
                        Text(milestone.revisionFeedback, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder)

            // Role-Aware Freelancing Action Buttons (disabled once matter is completed/closed)
            if (!isMatterClosed && isAdvocate) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (status) {
                        MilestoneStatus.PROPOSED -> {
                            Text(
                                text = "Awaiting Client Escrow Funding",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).align(Alignment.CenterVertically)
                            )
                            TextButton(onClick = onDelete) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove milestone", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Remove")
                            }
                        }

                        MilestoneStatus.ESCROW_FUNDED -> {
                            OutlinedButton(
                                onClick = onStartWork,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Start Work")
                            }
                            Button(
                                onClick = onSubmitDeliverable,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Deliver")
                            }
                        }

                        MilestoneStatus.IN_PROGRESS, MilestoneStatus.REVISION_REQUESTED -> {
                            Button(
                                onClick = onSubmitDeliverable,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (status == MilestoneStatus.REVISION_REQUESTED) "Submit Revised Deliverable" else "Submit Deliverable for Review")
                            }
                        }

                        MilestoneStatus.DELIVERED -> {
                            Text(
                                text = "Delivered — Awaiting Client review & Escrow release.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning
                            )
                        }

                        else -> Unit
                    }
                }
            } else if (!isMatterClosed && isClient) {
                when (status) {
                    MilestoneStatus.PROPOSED -> {
                        Button(
                            onClick = onFundEscrow,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("milestone_fund_escrow_${milestone.orderIndex}")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Fund ₹${milestone.amountInr} into Sandbox Escrow", fontWeight = FontWeight.Bold)
                        }
                    }

                    MilestoneStatus.DELIVERED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (milestone.revisionsUsed < milestone.maxRevisions) {
                                OutlinedButton(
                                    onClick = onRequestRevision,
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Revision")
                                }
                            }
                            if (linkedPayment != null && PaymentStatus.fromWire(linkedPayment.status) == PaymentStatus.ESCROW_FUNDED) {
                                Button(
                                    onClick = { onApproveRelease(linkedPayment) },
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                                    modifier = Modifier.weight(1.3f).height(48.dp).testTag("milestone_release_escrow_${milestone.orderIndex}")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve & Release", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    MilestoneStatus.ESCROW_FUNDED, MilestoneStatus.IN_PROGRESS -> {
                        if (linkedPayment != null && PaymentStatus.fromWire(linkedPayment.status) == PaymentStatus.ESCROW_FUNDED) {
                            OutlinedButton(
                                onClick = { onApproveRelease(linkedPayment) },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Release Escrow Early (₹${linkedPayment.effectiveTotalInr})")
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun DigitalAgreementTabContent(
    enquiry: LegalEnquiry,
    milestones: List<EngagementMilestone>,
    advocateProfile: AdvocateProfile?,
    agreementStatus: AgreementStatus,
    totalFeeInr: Long,
    isAdvocate: Boolean,
    isClient: Boolean,
    onSaveChamberLogo: (String?) -> Unit,
    onUpdateAgreementLogo: (logoUrl: String?, includeLogo: Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onSign: (terms: String, maxRevisions: Int, includeLogo: Boolean, logoUrl: String?) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultTerms = remember(enquiry.id, totalFeeInr) {
        "1. Scope of Representation: Counsel agrees to render diligent legal representation for '${enquiry.subject}' under ${enquiry.practiceArea} in accordance with the Advocates Act, 1961 and Bar Council of India Rules.\n" +
            "2. Fee & Escrow Schedule: Total milestone retainer is ₹$totalFeeInr, held in platform escrow and released strictly upon Client acceptance of deliverables or completed clearing window.\n" +
            "3. Confidentiality & Privilege: All case papers, briefs, and communications are strictly privileged under s.126 of the Indian Evidence Act / s.132 BSA.\n" +
            "4. Revisions & Dispute Redressal: Deliverables include bounded revision rounds; unresolved fee/quality disputes follow the 4-stage Admin Escrow Arbitration workflow."
    }
    var termsText by remember(enquiry.id, enquiry.agreementTerms) {
        mutableStateOf(enquiry.agreementTerms?.takeIf { it.isNotBlank() } ?: defaultTerms)
    }
    var maxRevText by remember(enquiry.id, enquiry.maxRevisions) {
        mutableStateOf((enquiry.maxRevisions ?: 2L).toString())
    }
    var customLogoUri by remember(enquiry.id, enquiry.agreementLogoUrl, advocateProfile?.chamberLogoUrl) {
        mutableStateOf(enquiry.agreementLogoUrl ?: advocateProfile?.chamberLogoUrl)
    }
    var includeAdvocateLogo by remember(enquiry.id, enquiry.includeAdvocateLogo, customLogoUri) {
        mutableStateOf(enquiry.includeAdvocateLogo ?: !customLogoUri.isNullOrBlank())
    }
    val isClosed = EnquiryStatus.fromWire(enquiry.status).terminal()
    val advocateSigned = enquiry.advocateSignedAt != null ||
        agreementStatus == AgreementStatus.ADVOCATE_SIGNED ||
        agreementStatus == AgreementStatus.DUAL_SIGNED
    val clientSigned = enquiry.clientSignedAt != null ||
        agreementStatus == AgreementStatus.CLIENT_SIGNED ||
        agreementStatus == AgreementStatus.DUAL_SIGNED
    val effectiveLogoUri = if (includeAdvocateLogo) customLogoUri?.takeIf { it.isNotBlank() } else null

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { encoded ->
                        customLogoUri = encoded
                        includeAdvocateLogo = true
                        onSaveChamberLogo(encoded)
                        if (!isClosed) onUpdateAgreementLogo(encoded, true)
                    }
                    .onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "Unable to read selected chamber logo.")
                    }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = AppDesignTokens.MaxContentWidth),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Print / PDF Action Banner
        item {
            PremiumHeroCard(goldBorderAlpha = 0.55f, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Formal Legal Engagement Deed",
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.onHero,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "A4 print-ready Indian format • Save as PDF or send to Printer",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.goldBright
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            ProDocumentPrintEngine.printLegalAgreement(
                                context = context,
                                enquiry = enquiry.copy(
                                    agreementTerms = termsText,
                                    maxRevisions = maxRevText.toLongOrNull() ?: 2L
                                ),
                                milestones = milestones,
                                advocateProfile = advocateProfile,
                                includeLogo = includeAdvocateLogo,
                                customLogoDataUri = customLogoUri,
                                onError = onShowMessage
                            )
                        },
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.goldBright, contentColor = semantic.heroEnd),
                        modifier = Modifier.height(48.dp).testTag("workspace_print_agreement_button")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = "Print Agreement", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print / PDF", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Advocate Chamber Logo Branding Controls (Visible to Advocate only while matter is open)
        if (isAdvocate && !isClosed) {
            item {
                PremiumSurfaceCard(accentBorder = semantic.goldBorder, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                UserAvatar(
                                    name = "CL",
                                    photoUrl = customLogoUri,
                                    sizeDp = 44,
                                    showGoldRing = includeAdvocateLogo && !customLogoUri.isNullOrBlank()
                                )
                                Column {
                                    Text(
                                        text = "Advocate Chamber Logo on Agreement",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (customLogoUri.isNullOrBlank()) "Upload your official chamber seal/logo for letterhead." else "Displays on agreement letterhead & printed PDF.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = includeAdvocateLogo,
                                onCheckedChange = { enabled ->
                                    includeAdvocateLogo = enabled
                                    if (!isClosed) {
                                        onUpdateAgreementLogo(customLogoUri, enabled)
                                    }
                                },
                                modifier = Modifier.testTag("agreement_include_logo_switch")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("agreement_upload_logo_button")
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (customLogoUri.isNullOrBlank()) "Upload Chamber Logo" else "Change Logo")
                            }
                            if (!customLogoUri.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        customLogoUri = null
                                        includeAdvocateLogo = false
                                        onSaveChamberLogo(null)
                                        if (!isClosed) onUpdateAgreementLogo(null, false)
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier.height(48.dp).testTag("agreement_remove_logo_button")
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Formal Indian Legal Engagement Agreement Sheet Card
        item {
            PremiumSurfaceCard(
                accentBorder = semantic.gold,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Letterhead Header (with optional Advocate Chamber Logo)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (effectiveLogoUri != null) {
                                UserAvatar(
                                    name = enquiry.advocateName,
                                    photoUrl = effectiveLogoUri,
                                    sizeDp = 50,
                                    showGoldRing = true
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = semantic.heroMid,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = semantic.goldBright)
                                    }
                                }
                            }
                            Column {
                                Text(
                                    text = "LEGAL ENGAGEMENT & RETAINER AGREEMENT",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Ref: AGR-${enquiry.id.take(10).uppercase()} • IT Act s.10A",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        PremiumStatusPill(
                            label = agreementStatus.label,
                            foreground = if (agreementStatus == AgreementStatus.DUAL_SIGNED) semantic.escrow else semantic.onGoldBg,
                            background = if (agreementStatus == AgreementStatus.DUAL_SIGNED) semantic.escrowBg else semantic.goldBg
                        )
                    }

                    HorizontalDivider(color = semantic.goldBorder)

                    // Parties & Jurisdiction Formal Box
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("FIRST PARTY (CLIENT)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                Text(enquiry.clientName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text("${enquiry.district}, ${enquiry.state}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("SECOND PARTY (COUNSEL)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                Text(enquiry.advocateName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = advocateProfile?.let { "Bar Reg: ${it.enrollmentNumber}" } ?: "Enrolled Advocate",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Matter & Schedule Summary Strip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.goldBg.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, semantic.goldBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "MATTER SCHEDULE: ${enquiry.subject}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onGoldBg
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Practice: ${enquiry.practiceArea}", style = MaterialTheme.typography.labelSmall)
                                Text("Milestones: ${milestones.size}", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "Retainer: ₹$totalFeeInr",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onGoldBg
                                )
                            }
                            if (milestones.isNotEmpty()) {
                                HorizontalDivider(color = semantic.goldBorder)
                                milestones.sortedBy { it.orderIndex }.forEachIndexed { idx, ms ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${ms.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "₹${ms.amountInr}",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Recitals & Operative Clauses
                    Text(
                        text = "OPERATIVE COVENANTS & TERMS OF ENGAGEMENT",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (isAdvocate && agreementStatus != AgreementStatus.DUAL_SIGNED && !isClosed) {
                        OutlinedTextField(
                            value = termsText,
                            onValueChange = { termsText = it.take(5000) },
                            label = { Text("Formal Engagement Clauses (Editable before Dual-Sign)") },
                            minLines = 6,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = maxRevText,
                            onValueChange = { maxRevText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Bounded Max Revision Rounds (0-10)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = termsText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = semantic.cardBorder)

                    // Dual Execution Signature Blocks
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SignatureStatusChip(
                            role = "Advocate Execution",
                            signed = advocateSigned,
                            signedAtLabel = enquiry.advocateSignedAt?.let { formatTimestamp(it) },
                            modifier = Modifier.weight(1f)
                        )
                        SignatureStatusChip(
                            role = "Client Execution",
                            signed = clientSigned,
                            signedAtLabel = enquiry.clientSignedAt?.let { formatTimestamp(it) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!enquiry.agreementHash.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = semantic.tealBg
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = "Sealed", tint = semantic.teal, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = "SHA-256 Tamper-Evident Contract Seal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.teal,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = SecurityEngine.shortHash(enquiry.agreementHash),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.teal
                                    )
                                }
                            }
                        }
                    }

                    val canSignNow = !isClosed && ((isAdvocate && !advocateSigned) || (isClient && !clientSigned))
                    if (isClosed) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "This matter is ${EnquiryStatus.fromWire(enquiry.status).label}. Digital agreement signatures are locked. Use Print / PDF above for your records.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else if (canSignNow) {
                        Button(
                            onClick = {
                                onSign(
                                    termsText,
                                    maxRevText.toIntOrNull()?.coerceIn(0, 10) ?: 2,
                                    includeAdvocateLogo,
                                    customLogoUri
                                )
                            },
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppDesignTokens.ButtonHeight)
                                .testTag("workspace_sign_agreement_button")
                        ) {
                            Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isAdvocate && clientSigned -> "Counter-Sign Agreement as Advocate"
                                    isAdvocate -> "Sign Agreement as Advocate"
                                    advocateSigned -> "Counter-Sign Agreement as Client"
                                    else -> "Sign Agreement as Client"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SignatureStatusChip(
    role: String,
    signed: Boolean,
    signedAtLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (signed) semantic.escrowBg else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (signed) semantic.escrow.copy(alpha = 0.5f) else semantic.cardBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (signed) "Signed & Verified" else "Awaiting Signature",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (signed) semantic.escrow else semantic.warning
            )
            if (signed && !signedAtLabel.isNullOrBlank()) {
                Text(
                    text = signedAtLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MatterEscrowTabContent(
    payments: List<PaymentRecord>,
    advocateProfile: AdvocateProfile?,
    onOpenFullHub: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val context = LocalContext.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = AppDesignTokens.MaxContentWidth),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedButton(
                onClick = onOpenFullHub,
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.goldBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppDesignTokens.ButtonHeight)
                    .testTag("workspace_open_escrow_hub_button")
            ) {
                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Full Pro Escrow, Refunds & GST Invoice Hub", fontWeight = FontWeight.SemiBold)
            }
        }
        if (payments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.AccountBalanceWallet,
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                    title = "No Escrow Records Yet",
                    subtitle = "No escrow deposits or invoices for this matter yet. Fund a milestone from the Milestones tab or create an invoice from the Escrow Hub."
                )
            }
        } else {
            items(payments, key = { it.id }) { pay ->
                val status = PaymentStatus.fromWire(pay.status)
                PremiumSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pay.invoiceNumber,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val (sBg, sFg) = if (status == PaymentStatus.RELEASED || status == PaymentStatus.PAID) {
                                semantic.successBg to semantic.success
                            } else {
                                semantic.goldBg to semantic.onGoldBg
                            }
                            PremiumStatusPill(
                                label = status.label,
                                foreground = sFg,
                                background = sBg
                            )
                        }
                        Text(pay.description, style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Total: ₹${pay.effectiveTotalInr}" + if (pay.effectiveRefundedInr > 0L) " • Refunded: ₹${pay.effectiveRefundedInr}" else "",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (pay.verifyLedgerIntegrity()) "SHA-256 Verified" else "Legacy Entry",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.teal
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    ProDocumentPrintEngine.printPaymentReceipt(
                                        context = context,
                                        payment = pay,
                                        advocateProfile = advocateProfile,
                                        onError = onShowMessage
                                    )
                                },
                                shape = AppDesignTokens.InputShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("workspace_print_pay_${pay.id}")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = "Print Receipt", modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print PDF", style = MaterialTheme.typography.labelSmall)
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
private fun AddMilestoneProposalDialog(
    nextOrder: Int,
    onDismiss: () -> Unit,
    onCreate: (title: String, scope: String, amountInr: Long, dueLabel: String, maxRevisions: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dueLabel by remember { mutableStateOf("Within 5 days of Escrow Funding") }
    var maxRev by remember { mutableStateOf("2") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Propose Milestone #$nextOrder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Milestone Title *") },
                    placeholder = { Text("e.g., Title Search & Legal Opinion Draft") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scope,
                    onValueChange = { scope = it },
                    label = { Text("Deliverable Scope *") },
                    placeholder = { Text("Exact legal drafting, filing, or representation deliverable...") },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { ch -> ch.isDigit() }.take(8) },
                    label = { Text("Base Fee (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueLabel,
                        onValueChange = { dueLabel = it },
                        label = { Text("Target Timeline") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1.6f)
                    )
                    OutlinedTextField(
                        value = maxRev,
                        onValueChange = { maxRev = it.filter { ch -> ch.isDigit() }.take(1) },
                        label = { Text("Revisions") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toLongOrNull() ?: 0L
                    if (title.trim().length >= 3 && scope.trim().length >= 5 && amt >= 1L) {
                        onCreate(title.trim(), scope.trim(), amt, dueLabel.trim(), maxRev.toIntOrNull()?.coerceIn(0, 10) ?: 2)
                    }
                },
                enabled = title.trim().length >= 3 && scope.trim().length >= 5 && (amount.toLongOrNull() ?: 0L) >= 1L
            ) {
                Text("Add Milestone")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SubmitDeliverableDialog(
    milestone: EngagementMilestone,
    onDismiss: () -> Unit,
    onSubmit: (note: String, fileName: String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Deliverable") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Milestone: ${milestone.title}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Deliverable Summary / Legal Notes *") },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("Document / Draft Reference Name") },
                    placeholder = { Text("e.g., Legal_Opinion_Draft_v1.pdf") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(note.trim(), fileName.trim()) },
                enabled = note.trim().length >= 5
            ) {
                Text("Submit for Client Review")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RequestRevisionDialog(
    milestone: EngagementMilestone,
    onDismiss: () -> Unit,
    onSubmit: (feedback: String) -> Unit
) {
    var feedback by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Revision (${milestone.revisionsUsed + 1}/${milestone.maxRevisions})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Specify the exact edits or clarifications required on '${milestone.title}'. Escrow remains safely locked during revision.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Revision Feedback *") },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(feedback.trim()) },
                enabled = feedback.trim().length >= 5
            ) {
                Text("Send Revision Request")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SandboxFundMilestoneDialog(
    milestone: EngagementMilestone,
    onDismiss: () -> Unit,
    onConfirmFund: (applyGst18: Boolean, method: SandboxPaymentMethod) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var applyGst by remember { mutableStateOf(false) }
    var selectedMethod by remember { mutableStateOf(SandboxPaymentMethod.SANDBOX_UPI) }
    val breakdown = remember(milestone.amountInr, applyGst) {
        SecurityEngine.computeGstBreakdown(milestone.amountInr, applyGst)
    }
    val rails = listOf(
        SandboxPaymentMethod.SANDBOX_UPI,
        SandboxPaymentMethod.SANDBOX_CARD,
        SandboxPaymentMethod.SANDBOX_NETBANKING
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fund Sandbox Escrow Vault") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = semantic.goldBg) {
                    Text(
                        text = "SANDBOX TEST MODE — ₹0 real money is charged. Tests full Escrow, Release, Refund & GST Invoice flow.",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onGoldBg,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "${milestone.title} • Base ₹${breakdown.baseAmountInr}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { applyGst = !applyGst }
                ) {
                    Checkbox(checked = applyGst, onCheckedChange = { applyGst = it })
                    Text("Include 18% GST (SAC 998211): +₹${if (applyGst) breakdown.gstAmountInr else (milestone.amountInr * 18L) / 100L}", style = MaterialTheme.typography.bodySmall)
                }
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total to Lock in Escrow", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "₹${breakdown.totalAmountInr}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text("Select Sandbox Rail:", style = MaterialTheme.typography.labelMedium)
                rails.forEach { rail ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { selectedMethod = rail },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedMethod == rail, onClick = { selectedMethod = rail })
                        Column {
                            Text(rail.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(rail.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmFund(applyGst, selectedMethod) }) {
                Text("Proceed to PIN Verification")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
