package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ScrollableTabRow
import com.example.core.EncodedAttachment
import com.example.core.SecurityEngine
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
import com.example.ui.components.RateAdvocateDialog
import com.example.ui.components.UserAvatar
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.IntegrityTeal
import com.example.ui.theme.IntegrityTealBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.viewmodel.UiState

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
    onSignAgreement: (isAdvocate: Boolean, terms: String, totalFeeInr: Long, maxRevisions: Int) -> Unit,
    onUploadCaseDocument: (title: String, category: DocumentCategory, attachment: EncodedAttachment, notes: String?) -> Unit = { _, _, _, _ -> },
    onDeleteCaseDocument: (docId: String) -> Unit = {},
    onSubmitReview: (rating: Int, comment: String?) -> Unit = { _, _ -> },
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

    val milestones = (milestonesState as? UiState.Success)?.data.orEmpty()
    val caseDocs = (documentsState as? UiState.Success)?.data.orEmpty()
    val totalProposedInr = milestones.sumOf { it.amountInr }.takeIf { it > 0L } ?: (enquiry.feeEstimateInr ?: 0L)
    val agreementStatus = AgreementStatus.fromWire(enquiry.agreementStatus)
    val enquiryStatus = EnquiryStatus.fromWire(enquiry.status)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Matter Workspace",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1
                        )
                        Text(
                            text = "${enquiry.practiceArea} • ${enquiryStatus.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenChat, modifier = Modifier.testTag("workspace_chat_button")) {
                        Icon(Icons.Filled.Forum, contentDescription = "Open Confidential Chat")
                    }
                    IconButton(onClick = onOpenPaymentsHub, modifier = Modifier.testTag("workspace_payments_button")) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Open Escrow Hub")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Editorial Matter Hero Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(NavyDark, NavyPrimary, NavyElevated)))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                color = Color(0xFFFFFDF8),
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                            Text(
                                text = if (isAdvocate) "Client: ${enquiry.clientName}" else "Advocate: ${enquiry.advocateName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6E2F5)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = GoldAccent.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, GoldAccent)
                        ) {
                            Text(
                                text = "₹$totalProposedInr",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Post-completion Client Rating & Review Banner
                    if (isClient && enquiryStatus.terminal()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GoldAccent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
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
                                        tint = GoldBright,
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
                                        color = Color(0xFFFFFDF8),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = if (existingReview != null) "EDIT" else "RATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                edgePadding = 8.dp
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
            }

            when (selectedTab) {
                0 -> MilestonesTabContent(
                    milestonesState = milestonesState,
                    matterPayments = matterPayments,
                    isAdvocate = isAdvocate,
                    isClient = isClient,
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
                    onUploadDocument = onUploadCaseDocument,
                    onDeleteDocument = onDeleteCaseDocument,
                    onShowMessage = onShowMessage
                )

                2 -> DigitalAgreementTabContent(
                    enquiry = enquiry,
                    agreementStatus = agreementStatus,
                    totalFeeInr = totalProposedInr,
                    milestonesCount = milestones.size,
                    isAdvocate = isAdvocate,
                    isClient = isClient,
                    onSign = { terms, maxRev ->
                        onRequirePaymentPin(
                            "Sign Digital Engagement Agreement",
                            "Verify your PIN to apply your timestamped SHA-256 digital signature."
                        ) {
                            onSignAgreement(isAdvocate, terms, totalProposedInr, maxRev)
                        }
                    }
                )

                3 -> MatterEscrowTabContent(
                    payments = matterPayments,
                    onOpenFullHub = onOpenPaymentsHub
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
    onAddMilestone: () -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onStartWork: (EngagementMilestone) -> Unit,
    onOpenDeliverableModal: (EngagementMilestone) -> Unit,
    onOpenFundModal: (EngagementMilestone) -> Unit,
    onOpenRevisionModal: (EngagementMilestone) -> Unit,
    onApproveAndRelease: (EngagementMilestone, PaymentRecord) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isAdvocate) {
            item {
                Button(
                    onClick = onAddMilestone,
                    modifier = Modifier.fillMaxWidth().testTag("workspace_add_milestone_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Propose New Freelancing Milestone")
                }
            }
        }

        when (milestonesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> item {
                Text(milestonesState.message, color = MaterialTheme.colorScheme.error)
            }

            is UiState.Success -> {
                val list = milestonesState.data
                if (list.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AssignmentTurnedIn, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "No Milestones Proposed Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAdvocate) {
                                        "Break this legal matter into clear milestones (e.g., Research & Drafting, Filing, Hearing) with fees and revision limits."
                                    } else {
                                        "Once your Advocate proposes milestones, you can review the scope, fund each milestone into Sandbox Escrow, review deliverables, and release funds securely."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(list, key = { it.id }) { ms ->
                        val linkedPayment = matterPayments.firstOrNull { it.id == ms.paymentId || it.milestoneId == ms.id }
                        MilestoneTimelineCard(
                            milestone = ms,
                            linkedPayment = linkedPayment,
                            isAdvocate = isAdvocate,
                            isClient = isClient,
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

@Composable
private fun MilestoneTimelineCard(
    milestone: EngagementMilestone,
    linkedPayment: PaymentRecord?,
    isAdvocate: Boolean,
    isClient: Boolean,
    onDelete: () -> Unit,
    onStartWork: () -> Unit,
    onSubmitDeliverable: () -> Unit,
    onFundEscrow: () -> Unit,
    onRequestRevision: () -> Unit,
    onApproveRelease: (PaymentRecord) -> Unit
) {
    val status = MilestoneStatus.fromWire(milestone.status)
    val (badgeBg, badgeFg) = when (status) {
        MilestoneStatus.PROPOSED -> GoldContainer to OnGoldContainer
        MilestoneStatus.ESCROW_FUNDED -> IntegrityTealBg to IntegrityTeal
        MilestoneStatus.IN_PROGRESS -> InfoBlueBg to InfoBlue
        MilestoneStatus.DELIVERED -> WarningAmberBg to WarningAmber
        MilestoneStatus.REVISION_REQUESTED -> ErrorCrimsonBg to ErrorCrimson
        MilestoneStatus.APPROVED -> EscrowEmeraldBg to EscrowEmerald
        MilestoneStatus.DISPUTED, MilestoneStatus.REFUNDED -> ErrorCrimsonBg to ErrorCrimson
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Milestone #${milestone.orderIndex}",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                    fontWeight = FontWeight.Bold
                )
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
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
                    color = EscrowEmeraldBg.copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Submitted Deliverable",
                            style = MaterialTheme.typography.labelSmall,
                            color = EscrowEmerald,
                            fontWeight = FontWeight.Bold
                        )
                        Text(milestone.deliverableNote, style = MaterialTheme.typography.bodySmall)
                        if (!milestone.deliverableFileName.isNullOrBlank()) {
                            Text(
                                text = "Attachment: ${milestone.deliverableFileName}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = IntegrityTeal
                            )
                        }
                    }
                }
            }

            if (!milestone.revisionFeedback.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WarningAmberBg.copy(alpha = 0.7f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            text = "Client Revision / Review Note",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(milestone.revisionFeedback, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            // Role-Aware Freelancing Action Buttons
            if (isAdvocate) {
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
                            OutlinedButton(onClick = onStartWork, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Start Work")
                            }
                            Button(onClick = onSubmitDeliverable, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Deliver")
                            }
                        }

                        MilestoneStatus.IN_PROGRESS, MilestoneStatus.REVISION_REQUESTED -> {
                            Button(onClick = onSubmitDeliverable, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (status == MilestoneStatus.REVISION_REQUESTED) "Submit Revised Deliverable" else "Submit Deliverable for Review")
                            }
                        }

                        MilestoneStatus.DELIVERED -> {
                            Text(
                                text = "Delivered — Awaiting Client review & Escrow release.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber
                            )
                        }

                        else -> Unit
                    }
                }
            } else if (isClient) {
                when (status) {
                    MilestoneStatus.PROPOSED -> {
                        Button(
                            onClick = onFundEscrow,
                            modifier = Modifier.fillMaxWidth().testTag("milestone_fund_escrow_${milestone.orderIndex}")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Fund ₹${milestone.amountInr} into Sandbox Escrow")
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
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Revision")
                                }
                            }
                            if (linkedPayment != null && PaymentStatus.fromWire(linkedPayment.status) == PaymentStatus.ESCROW_FUNDED) {
                                Button(
                                    onClick = { onApproveRelease(linkedPayment) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EscrowEmerald),
                                    modifier = Modifier.weight(1.3f).testTag("milestone_release_escrow_${milestone.orderIndex}")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve & Release")
                                }
                            }
                        }
                    }

                    MilestoneStatus.ESCROW_FUNDED, MilestoneStatus.IN_PROGRESS -> {
                        if (linkedPayment != null && PaymentStatus.fromWire(linkedPayment.status) == PaymentStatus.ESCROW_FUNDED) {
                            OutlinedButton(
                                onClick = { onApproveRelease(linkedPayment) },
                                modifier = Modifier.fillMaxWidth()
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
    agreementStatus: AgreementStatus,
    totalFeeInr: Long,
    milestonesCount: Int,
    isAdvocate: Boolean,
    isClient: Boolean,
    onSign: (terms: String, maxRevisions: Int) -> Unit
) {
    var termsText by remember(enquiry.agreementTerms) {
        mutableStateOf(
            enquiry.agreementTerms ?: "1. Scope: Professional legal services for '${enquiry.subject}' under ${enquiry.practiceArea} (${enquiry.district}, ${enquiry.state}).\n2. Milestones & Escrow: Fees are deposited into Sandbox Escrow per milestone and released upon deliverable review.\n3. Revisions & Refunds: Bounded revision rounds apply; unused escrow milestones may be refunded in full or part by Advocate Credit Note or Super Admin arbitration.\n4. BCI Rule 36 Compliance: This engagement was initiated solely by Client enquiry without solicitation."
        )
    }
    var maxRevText by remember(enquiry.maxRevisions) {
        mutableStateOf((enquiry.maxRevisions ?: 2L).toString())
    }

    val advocateSigned = enquiry.advocateSignedAt != null ||
        agreementStatus == AgreementStatus.ADVOCATE_SIGNED ||
        agreementStatus == AgreementStatus.DUAL_SIGNED
    val clientSigned = enquiry.clientSignedAt != null ||
        agreementStatus == AgreementStatus.CLIENT_SIGNED ||
        agreementStatus == AgreementStatus.DUAL_SIGNED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, GoldAccent)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Gavel, contentDescription = null, tint = GoldAccent)
                            Text(
                                text = "Digital Engagement Agreement",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (agreementStatus == AgreementStatus.DUAL_SIGNED) EscrowEmeraldBg else GoldContainer
                        ) {
                            Text(
                                text = agreementStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (agreementStatus == AgreementStatus.DUAL_SIGNED) EscrowEmerald else OnGoldContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("CLIENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(enquiry.clientName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("ADVOCATE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(enquiry.advocateName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Milestones: $milestonesCount", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = "Total Scope: ₹$totalFeeInr",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (isAdvocate && agreementStatus != AgreementStatus.DUAL_SIGNED) {
                        OutlinedTextField(
                            value = termsText,
                            onValueChange = { termsText = it },
                            label = { Text("Engagement Terms & Scope Clauses") },
                            minLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = maxRevText,
                            onValueChange = { maxRevText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Default Max Revision Rounds (0-10)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = termsText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SignatureStatusChip(
                            role = "Advocate Signature",
                            signed = advocateSigned,
                            modifier = Modifier.weight(1f)
                        )
                        SignatureStatusChip(
                            role = "Client Signature",
                            signed = clientSigned,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (!enquiry.agreementHash.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = IntegrityTealBg
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = "Sealed", tint = IntegrityTeal, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = "SHA-256 Tamper-Evident Contract Seal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IntegrityTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = SecurityEngine.shortHash(enquiry.agreementHash),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IntegrityTeal
                                    )
                                }
                            }
                        }
                    }

                    val isClosed = EnquiryStatus.fromWire(enquiry.status).terminal()
                    val canSignNow = !isClosed && ((isAdvocate && !advocateSigned) || (isClient && !clientSigned))
                    if (isClosed) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "This matter is ${EnquiryStatus.fromWire(enquiry.status).label}. Digital agreement signatures are locked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else if (canSignNow) {
                        Button(
                            onClick = { onSign(termsText, maxRevText.toIntOrNull()?.coerceIn(0, 10) ?: 2) },
                            modifier = Modifier.fillMaxWidth().testTag("workspace_sign_agreement_button")
                        ) {
                            Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    isAdvocate && clientSigned -> "Counter-Sign Agreement as Advocate"
                                    isAdvocate -> "Sign Agreement as Advocate"
                                    advocateSigned -> "Counter-Sign Agreement as Client"
                                    else -> "Sign Agreement as Client"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignatureStatusChip(role: String, signed: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (signed) EscrowEmeraldBg else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (signed) EscrowEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (signed) "Signed & Verified" else "Awaiting Signature",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (signed) EscrowEmerald else WarningAmber
            )
        }
    }
}

@Composable
private fun MatterEscrowTabContent(
    payments: List<PaymentRecord>,
    onOpenFullHub: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedButton(
                onClick = onOpenFullHub,
                modifier = Modifier.fillMaxWidth().testTag("workspace_open_escrow_hub_button")
            ) {
                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Full Pro Escrow, Refunds & GST Invoice Hub")
            }
        }
        if (payments.isEmpty()) {
            item {
                Text(
                    text = "No escrow deposits or invoices for this matter yet. Fund a milestone from the Milestones tab or create an invoice from the Escrow Hub.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            items(payments, key = { it.id }) { pay ->
                val status = PaymentStatus.fromWire(pay.status)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = pay.invoiceNumber,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (status == PaymentStatus.RELEASED || status == PaymentStatus.PAID) VerifiedGreen else GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(pay.description, style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Total: ₹${pay.effectiveTotalInr}" + if (pay.effectiveRefundedInr > 0L) " • Refunded: ₹${pay.effectiveRefundedInr}" else "",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (pay.verifyLedgerIntegrity()) "SHA-256 Verified" else "Legacy Entry",
                                style = MaterialTheme.typography.labelSmall,
                                color = IntegrityTeal
                            )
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
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scope,
                    onValueChange = { scope = it },
                    label = { Text("Deliverable Scope *") },
                    placeholder = { Text("Exact legal drafting, filing, or representation deliverable...") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { ch -> ch.isDigit() }.take(8) },
                    label = { Text("Base Fee (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dueLabel,
                        onValueChange = { dueLabel = it },
                        label = { Text("Target Timeline") },
                        singleLine = true,
                        modifier = Modifier.weight(1.6f)
                    )
                    OutlinedTextField(
                        value = maxRev,
                        onValueChange = { maxRev = it.filter { ch -> ch.isDigit() }.take(1) },
                        label = { Text("Revisions") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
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
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("Document / Draft Reference Name") },
                    placeholder = { Text("e.g., Legal_Opinion_Draft_v1.pdf") },
                    singleLine = true,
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
                Surface(shape = RoundedCornerShape(8.dp), color = WarningAmberBg) {
                    Text(
                        text = "SANDBOX TEST MODE — ₹0 real money is charged. Tests full Escrow, Release, Refund & GST Invoice flow.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber,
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
