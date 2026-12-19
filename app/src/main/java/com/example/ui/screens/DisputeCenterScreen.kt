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
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import com.example.R
import com.example.core.DisputeEngine
import com.example.core.ProDocumentPrintEngine
import com.example.core.SecurityEngine
import com.example.data.DisputeEntry
import com.example.data.DisputeEvidenceCategory
import com.example.data.DisputeReasonCategory
import com.example.data.DisputeStage
import com.example.data.EscrowDispute
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

private fun formatDisputeTimestamp(ts: Timestamp?): String {
    if (ts == null) return "Just now"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(ts.toDate())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisputeCenterScreen(
    currentUserId: String,
    disputes: List<EscrowDispute>,
    payments: List<PaymentRecord>,
    selectedDisputeEntries: List<DisputeEntry>,
    initialDisputeId: String? = null,
    initialPaymentId: String? = null,
    onSelectDispute: (String?) -> Unit,
    onOpenDispute: (PaymentRecord, DisputeReasonCategory, String, Long, (String) -> Unit) -> Unit,
    onSubmitCounterOffer: (EscrowDispute, Long, String) -> Unit,
    onSubmitEvidence: (EscrowDispute, DisputeEvidenceCategory, String, String, String?, Boolean) -> Unit,
    onRequestAdjournment: (EscrowDispute, String) -> Unit,
    onEscalateStage: (EscrowDispute, String) -> Unit,
    onAcceptOffer: (EscrowDispute, PaymentRecord?) -> Unit,
    onWithdrawDispute: (EscrowDispute, String) -> Unit,
    onOpenGrievanceCenter: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var activeDisputeId by remember { mutableStateOf(initialDisputeId) }
    var paymentForNewDispute by remember { mutableStateOf<PaymentRecord?>(null) }
    var stageFilter by remember { mutableStateOf("ALL") }

    // Sync initialDisputeId / initialPaymentId on entry
    LaunchedEffect(initialDisputeId, initialPaymentId, disputes, payments) {
        if (!initialDisputeId.isNullOrBlank() && activeDisputeId == null) {
            activeDisputeId = initialDisputeId
        } else if (!initialPaymentId.isNullOrBlank() && activeDisputeId == null && paymentForNewDispute == null) {
            val existing = disputes.firstOrNull { it.paymentId == initialPaymentId }
            if (existing != null) {
                activeDisputeId = existing.id
            } else {
                paymentForNewDispute = payments.firstOrNull { it.id == initialPaymentId }
            }
        }
    }

    LaunchedEffect(activeDisputeId) {
        onSelectDispute(activeDisputeId)
    }

    DisposableEffect(Unit) {
        onDispose { onSelectDispute(null) }
    }

    val activeDispute = remember(activeDisputeId, disputes) {
        disputes.firstOrNull { it.id == activeDisputeId }
    }

    BackHandler {
        if (activeDispute != null) {
            activeDisputeId = null
        } else {
            onBack()
        }
    }

    val activePaymentById = remember(payments) { payments.associateBy { it.id } }
    val disputedPaymentIds = remember(disputes) {
        disputes.filter { !DisputeStage.fromWire(it.stage).isClosed }.map { it.paymentId }.toSet()
    }
    val eligiblePaymentsForNewDispute = remember(payments, disputedPaymentIds) {
        payments.filter { pay ->
            val st = PaymentStatus.fromWire(pay.status)
            st in listOf(
                PaymentStatus.ESCROW_FUNDED,
                PaymentStatus.RELEASED,
                PaymentStatus.PAID,
                PaymentStatus.PARTIALLY_REFUNDED,
                PaymentStatus.DISPUTED,
                PaymentStatus.REFUND_REQUESTED
            ) && pay.effectiveTotalInr > 0L && pay.id !in disputedPaymentIds
        }
    }

    val filteredDisputes = remember(disputes, stageFilter) {
        disputes.filter { d ->
            val st = DisputeStage.fromWire(d.stage)
            when (stageFilter) {
                "ACTIVE" -> !st.isClosed
                "STAGE4" -> st == DisputeStage.STAGE_4_ESCROW_REVIEW
                "RESOLVED" -> st.isClosed
                else -> true
            }
        }
    }

    val semantic = MaterialTheme.appColors

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            PremiumSubScreenTopBar(
                title = if (activeDispute != null) activeDispute.caseNumber else "Escrow Dispute Center",
                subtitle = if (activeDispute != null) {
                    DisputeStage.fromWire(activeDispute.stage).label
                } else {
                    "4-Stage Privilege-Safe Resolution • ₹0 Fee"
                },
                onBack = {
                    if (activeDispute != null) activeDisputeId = null else onBack()
                },
                backTestTag = "dispute_center_back_button",
                actions = {
                    if (activeDispute != null) {
                        IconButton(
                            onClick = {
                                ProDocumentPrintEngine.printDisputeResolutionOrder(
                                    context = context,
                                    dispute = activeDispute,
                                    entries = selectedDisputeEntries,
                                    onError = onNotify
                                )
                            },
                            modifier = Modifier.testTag("dispute_print_order_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = "Print Official Dispute Order PDF",
                                tint = semantic.goldBright
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            if (activeDispute != null) {
                DisputeCaseRoomContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = AppDesignTokens.MaxContentWidth),
                    currentUserId = currentUserId,
                    dispute = activeDispute,
                    linkedPayment = activePaymentById[activeDispute.paymentId],
                    entries = selectedDisputeEntries,
                    onSubmitCounterOffer = onSubmitCounterOffer,
                    onSubmitEvidence = onSubmitEvidence,
                    onRequestAdjournment = onRequestAdjournment,
                    onEscalateStage = onEscalateStage,
                    onAcceptOffer = onAcceptOffer,
                    onWithdrawDispute = onWithdrawDispute,
                    onOpenGrievanceCenter = onOpenGrievanceCenter,
                    onPrintOrder = {
                        ProDocumentPrintEngine.printDisputeResolutionOrder(
                            context = context,
                            dispute = activeDispute,
                            entries = selectedDisputeEntries,
                            onError = onNotify
                        )
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = AppDesignTokens.MaxContentWidth),
                    contentPadding = PaddingValues(AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    // Hero Compliance Banner
                    item {
                        PremiumHeroCard(contentPadding = PaddingValues(AppSpacing.md)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = semantic.gold.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.55f)),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.Gavel,
                                                contentDescription = null,
                                                tint = semantic.goldBright,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "India Legal 4-Stage Escrow Dispute Center",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.onHero
                                        )
                                        Text(
                                            "Structured negotiation, redacted evidence vault & neutral escrow release",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.onHeroMuted
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DisputeCompliancePill(
                                        text = "₹0 Fee (BCI Rule 36)",
                                        modifier = Modifier.weight(1f)
                                    )
                                    DisputeCompliancePill(
                                        text = "BSA s.132 Privilege Safe",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DisputeCompliancePill(
                                        text = "7d + 3d Court SLA",
                                        modifier = Modifier.weight(1f)
                                    )
                                    DisputeCompliancePill(
                                        text = "Statutory Rights Kept",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Eligible Funded Payments Quick-File Card
                    if (eligiblePaymentsForNewDispute.isNotEmpty()) {
                        item {
                            PremiumSurfaceCard(
                                elevated = true,
                                accentBorder = semantic.goldBorder,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, tint = semantic.gold)
                                        Text(
                                            "Open New Escrow Dispute (${eligiblePaymentsForNewDispute.size} Eligible)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        "Select a funded escrow payment below to open a structured Stage 1 dispute with exact rupee split proposals (₹0 platform fee).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    eligiblePaymentsForNewDispute.take(15).forEach { pay ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = semantic.cardSurface,
                                            border = BorderStroke(1.dp, semantic.cardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { paymentForNewDispute = pay }
                                                .testTag("open_dispute_for_${pay.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        pay.milestoneTitle?.takeIf { it.isNotBlank() } ?: pay.description.ifBlank { "Legal Milestone Escrow" },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${pay.invoiceNumber} • ₹${pay.effectiveTotalInr} • ${PaymentStatus.fromWire(pay.status).label}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = semantic.heroMid
                                                ) {
                                                    Text(
                                                        "File",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = semantic.onHero,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Filter Chips
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chips = listOf(
                                "ALL" to "All (${disputes.size})",
                                "ACTIVE" to "Active (${disputes.count { !DisputeStage.fromWire(it.stage).isClosed }})",
                                "STAGE4" to "Stage 4 (${disputes.count { DisputeStage.fromWire(it.stage) == DisputeStage.STAGE_4_ESCROW_REVIEW }})",
                                "RESOLVED" to "Resolved (${disputes.count { DisputeStage.fromWire(it.stage).isClosed }})"
                            )
                            items(chips) { (key, label) ->
                                FilterChip(
                                    selected = stageFilter == key,
                                    onClick = { stageFilter = key },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("dispute_filter_$key")
                                )
                            }
                        }
                    }

                    if (filteredDisputes.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.VerifiedUser,
                                title = "No Escrow Disputes in This View",
                                subtitle = "All funded escrow payments are eligible for 4-stage resolution with zero arbitration fees and full BSA s.132 privilege protection.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filteredDisputes, key = { it.id }) { dispute ->
                            DisputeSummaryCard(
                                dispute = dispute,
                                currentUserId = currentUserId,
                                onClick = { activeDisputeId = dispute.id }
                            )
                        }
                    }

                    // 3-Track Statutory Routing Card
                    item {
                        PremiumSurfaceCard(
                            accentBorder = semantic.info.copy(alpha = 0.35f),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = semantic.info)
                                    Text(
                                        "3-Track Indian Legal Routing",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.info
                                    )
                                }
                                Text(
                                    "• Track 1 (Here): Milestone / Escrow fee release & partial refunds (₹0 fee).\n" +
                                        "• Track 2 (State Bar Council): Professional misconduct complaints belong solely before the State Bar Council under Advocates Act 1961 s.35.\n" +
                                        "• Track 3 (Grievance Officer): Privacy (DPDP 2023), BCI solicitation, or platform issues go to our Grievance Center.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = onOpenGrievanceCenter,
                                    modifier = Modifier.testTag("dispute_route_grievance_button")
                                ) {
                                    Text("Open Statutory Grievance Center ->", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Open New Dispute Dialog
    paymentForNewDispute?.let { pay ->
        OpenEscrowDisputeDialog(
            payment = pay,
            isAdvocate = currentUserId == pay.advocateId,
            onDismiss = { paymentForNewDispute = null },
            onConfirm = { reason, summary, proposedRefund ->
                onOpenDispute(pay, reason, summary, proposedRefund) { createdId ->
                    paymentForNewDispute = null
                    activeDisputeId = createdId
                }
            }
        )
    }
}

@Composable
private fun DisputeCompliancePill(text: String, modifier: Modifier = Modifier) {
    val semantic = MaterialTheme.appColors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = semantic.onHero.copy(alpha = 0.13f),
        border = BorderStroke(0.8.dp, semantic.gold.copy(alpha = 0.48f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = semantic.onHero,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DisputeSummaryCard(
    dispute: EscrowDispute,
    currentUserId: String,
    onClick: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val stage = DisputeStage.fromWire(dispute.stage)
    val reason = DisputeReasonCategory.fromWire(dispute.reasonCategory)
    val deadline = DisputeEngine.activeDeadlineMillis(dispute)
    val isYourTurn = !stage.isClosed &&
        stage != DisputeStage.STAGE_4_ESCROW_REVIEW &&
        dispute.lastOfferByUid != currentUserId

    PremiumSurfaceCard(
        elevated = isYourTurn,
        accentBorder = when {
            dispute.chargebackHold -> semantic.error
            isYourTurn -> semantic.gold
            else -> semantic.cardBorder
        },
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("dispute_card_${dispute.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dispute.caseNumber,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                StageBadgeChip(stage = stage)
            }
            Text(
                text = dispute.matterTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${reason.label} • Client: ${dispute.clientName} vs Adv. ${dispute.advocateName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Split & SLA bar
            val refundShown = if (stage.isClosed && stage != DisputeStage.WITHDRAWN) dispute.finalClientRefundInr else dispute.proposedClientRefundInr
            val releaseShown = if (stage.isClosed && stage != DisputeStage.WITHDRAWN) dispute.finalAdvocateReleaseInr else dispute.proposedAdvocateReleaseInr
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Disputed Escrow", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${dispute.disputedTotalInr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            if (stage.isClosed) "Final Split" else "Active Proposal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Client ₹$refundShown • Adv ₹$releaseShown",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.escrow
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dispute.chargebackHold) {
                    Text(
                        "CHARGEBACK HOLD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = semantic.error
                    )
                } else if (isYourTurn) {
                    Text(
                        "Action Needed: Accept or Counter",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = semantic.warning
                    )
                } else if (deadline > 0L) {
                    Text(
                        DisputeEngine.formatCountdownLabel(deadline),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.teal,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        "₹0 Fee • ${if (dispute.sandboxMode) "Sandbox" else "Live"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Open Case Room ->",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun StageBadgeChip(stage: DisputeStage) {
    val semantic = MaterialTheme.appColors
    val (bg, fg) = when (stage) {
        DisputeStage.STAGE_1_FILED -> semantic.infoBg to semantic.info
        DisputeStage.STAGE_2_NEGOTIATION -> semantic.warningBg to semantic.warning
        DisputeStage.STAGE_3_FINAL_EVIDENCE -> semantic.goldBg to semantic.onGoldBg
        DisputeStage.STAGE_4_ESCROW_REVIEW -> semantic.errorBg to semantic.error
        DisputeStage.RESOLVED_MUTUAL, DisputeStage.RESOLVED_ESCROW_ORDER -> semantic.successBg to semantic.success
        DisputeStage.WITHDRAWN -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    PremiumStatusPill(
        label = stage.shortLabel,
        foreground = fg,
        background = bg
    )
}

@Composable
private fun DisputeCaseRoomContent(
    modifier: Modifier,
    currentUserId: String,
    dispute: EscrowDispute,
    linkedPayment: PaymentRecord?,
    entries: List<DisputeEntry>,
    onSubmitCounterOffer: (EscrowDispute, Long, String) -> Unit,
    onSubmitEvidence: (EscrowDispute, DisputeEvidenceCategory, String, String, String?, Boolean) -> Unit,
    onRequestAdjournment: (EscrowDispute, String) -> Unit,
    onEscalateStage: (EscrowDispute, String) -> Unit,
    onAcceptOffer: (EscrowDispute, PaymentRecord?) -> Unit,
    onWithdrawDispute: (EscrowDispute, String) -> Unit,
    onOpenGrievanceCenter: () -> Unit,
    onPrintOrder: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val stage = DisputeStage.fromWire(dispute.stage)
    val reason = DisputeReasonCategory.fromWire(dispute.reasonCategory)
    val canNegotiate = !stage.isClosed && stage != DisputeStage.STAGE_4_ESCROW_REVIEW
    val canAcceptCurrentOffer = canNegotiate && dispute.lastOfferByUid != currentUserId
    val canWithdraw = canNegotiate && dispute.filedByUid == currentUserId
    val deadlineMs = DisputeEngine.activeDeadlineMillis(dispute)
    val coolingOffActive = DisputeEngine.isCoolingOffActive(dispute)

    var showCounterDialog by remember { mutableStateOf(false) }
    var showAcceptModal by remember { mutableStateOf(false) }
    var showEvidenceDialog by remember { mutableStateOf(false) }
    var showAdjournDialog by remember { mutableStateOf(false) }
    var showEscalateDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        // 4-Stage Stepper Card
        item {
            PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "4-Stage Resolution Progress",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        StageBadgeChip(stage)
                    }

                    // 4 visual stage nodes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val steps = listOf(
                            1 to "1. Filed\n(7d SLA)",
                            2 to "2. Offers\n(Split)",
                            3 to "3. Vault\n(5d Final)",
                            4 to "4. Order\n(₹0 Fee)"
                        )
                        steps.forEach { (num, lbl) ->
                            val reached = stage.stepNumber >= num
                            val current = stage.stepNumber == num && !stage.isClosed
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        stage.isClosed && stage != DisputeStage.WITHDRAWN -> semantic.success
                                        current -> semantic.gold
                                        reached -> semantic.heroMid
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            "$num",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (reached || stage.isClosed) semantic.onHero else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (deadlineMs > 0L) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.tealBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = semantic.teal, modifier = Modifier.size(18.dp))
                                Text(
                                    "${DisputeEngine.formatCountdownLabel(deadlineMs)}${if (dispute.adjournmentUsed) " (Includes +3d Court Adjournment)" else ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.teal
                                )
                            }
                        }
                    }

                    if (dispute.chargebackHold) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.errorBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.error, modifier = Modifier.size(18.dp))
                                Text(
                                    "BANK / CARD CHARGEBACK HOLD ACTIVE — Escrow payout is frozen pending bank reconciliation.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.error
                                )
                            }
                        }
                    }

                    if (coolingOffActive) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.warningBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(18.dp))
                                Text(
                                    "24-Hour Cooling-Off Notice active (${DisputeEngine.formatCountdownLabel(dispute.coolingOffUntilMillis)}) before cleared payout withdrawal unlocks.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.warning
                                )
                            }
                        }
                    }
                }
            }
        }

        // Escrow Split & GST Credit Note Card
        item {
            val shownRefund = if (stage.isClosed && stage != DisputeStage.WITHDRAWN) dispute.finalClientRefundInr else dispute.proposedClientRefundInr
            val shownRelease = if (stage.isClosed && stage != DisputeStage.WITHDRAWN) dispute.finalAdvocateReleaseInr else dispute.proposedAdvocateReleaseInr
            val gstPreview = DisputeEngine.computeRefundGstPreview(
                disputedTotalInr = dispute.disputedTotalInr,
                disputedGstInr = dispute.disputedGstInr,
                clientRefundInr = shownRefund
            )

            PremiumSurfaceCard(
                accentBorder = semantic.goldBorder,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (stage.isClosed) "Final Escrow Allocation" else "Current Settlement Proposal (#${dispute.offerCount})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        PremiumStatusPill(
                            label = "Fee: ₹0",
                            foreground = semantic.success,
                            background = semantic.successBg
                        )
                    }

                    Text(
                        "${dispute.matterTitle} • ${reason.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Total Disputed Escrow: ₹${dispute.disputedTotalInr} (Base ₹${dispute.disputedBaseFeeInr} + 18% GST ₹${dispute.disputedGstInr})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.infoBg,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Client Refund", style = MaterialTheme.typography.labelSmall, color = semantic.info)
                                Text("₹$shownRefund", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantic.info)
                                if (shownRefund > 0L) {
                                    Text(
                                        "Est. GST Credit: ₹${gstPreview.second}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.info.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.escrowBg,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Advocate Release", style = MaterialTheme.typography.labelSmall, color = semantic.escrow)
                                Text("₹$shownRelease", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantic.escrow)
                                Text(
                                    "0% Platform Cut",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.escrow.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    if (!dispute.creditNoteNumber.isNullOrBlank()) {
                        Text(
                            "Auto GST Credit Note: ${dispute.creditNoteNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = semantic.success
                        )
                    }
                    if (!dispute.lastOfferNote.isNullOrBlank() && !stage.isClosed) {
                        Text(
                            "Latest note (${dispute.lastOfferByRole ?: "Party"}): ${dispute.lastOfferNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!dispute.resolutionSummary.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.successBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    "Resolution Summary (${dispute.resolvedByRole ?: "Resolved"})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.success
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    dispute.resolutionSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Deck (Stages 1–3)
        if (canNegotiate) {
            item {
                PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Dispute Actions (${stage.shortLabel})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        // Primary Accept vs Counter row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showCounterDialog = true },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.heroMid, contentColor = semantic.onHero),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(AppDesignTokens.ButtonHeight)
                                    .testTag("dispute_counter_offer_button")
                            ) {
                                Icon(Icons.Filled.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Counter Split", maxLines = 1)
                            }
                            Button(
                                onClick = { showAcceptModal = true },
                                enabled = canAcceptCurrentOffer,
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.success, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(AppDesignTokens.ButtonHeight)
                                    .testTag("dispute_accept_offer_button")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Accept Split", maxLines = 1)
                            }
                        }
                        if (!canAcceptCurrentOffer) {
                            Text(
                                "You submitted the latest split proposal — waiting for the other party to accept or counter.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Evidence + Court Adjournment row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showEvidenceDialog = true },
                                enabled = !dispute.evidenceLocked,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dispute_add_evidence_button")
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Evidence", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showAdjournDialog = true },
                                enabled = !dispute.adjournmentUsed,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dispute_adjournment_button")
                            ) {
                                Icon(Icons.Filled.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (dispute.adjournmentUsed) "Adjourned" else "+3d Court", maxLines = 1)
                            }
                        }

                        // Escalation + Withdraw row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val escalateLabel = if (stage == DisputeStage.STAGE_3_FINAL_EVIDENCE) {
                                "Escalate Stage 4 (₹0)"
                            } else {
                                "Move to Stage 3 (₹0)"
                            }
                            OutlinedButton(
                                onClick = { showEscalateDialog = true },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.warning),
                                border = BorderStroke(1.dp, semantic.warning),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dispute_escalate_button")
                            ) {
                                Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(escalateLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (canWithdraw) {
                                OutlinedButton(
                                    onClick = { showWithdrawDialog = true },
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
                                    border = BorderStroke(1.dp, semantic.error),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("dispute_withdraw_button")
                                ) {
                                    Text("Withdraw")
                                }
                            }
                        }
                    }
                }
            }
        } else if (stage == DisputeStage.STAGE_4_ESCROW_REVIEW) {
            item {
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = semantic.goldBg,
                    border = BorderStroke(1.dp, semantic.goldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.onGoldBg)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Stage 4 Escrow Review — Evidence Vault Locked",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onGoldBg
                            )
                            Text(
                                "The Escrow Desk is reviewing ONLY the redacted submissions in this vault (zero access to private chats/case files per BSA s.132). Arbitration fee: ₹0.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onGoldBg.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }

        // Legal Protections & Print PDF Card
        item {
            PremiumSurfaceCard(elevated = true, contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.teal, modifier = Modifier.size(18.dp))
                        Text(
                            "BSA s.132 Privilege & Statutory Non-Waiver",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        DisputeEngine.STATUTORY_NON_WAIVER_NOTICE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "SHA-256 Ledger Seal: ${SecurityEngine.shortHash(dispute.ledgerHash)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = semantic.success
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPrintOrder,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dispute_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print / PDF Order")
                        }
                        TextButton(
                            onClick = onOpenGrievanceCenter,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Report Misconduct")
                        }
                    }
                }
            }
        }

        // Redacted Audit Trail Header
        item {
            PremiumSectionHeader(
                title = "Redacted Evidence & Audit Timeline (${entries.size})",
                trailing = if (dispute.evidenceLocked) {
                    {
                        PremiumStatusPill(
                            label = "VAULT LOCKED",
                            foreground = semantic.error,
                            background = semantic.errorBg
                        )
                    }
                } else null
            )
        }

        if (entries.isEmpty()) {
            item {
                Text(
                    "No timeline entries recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                DisputeTimelineEntryCard(entry = entry)
            }
        }
    }

    // 1. Counter-Offer Dialog
    if (showCounterDialog) {
        CounterOfferDialog(
            dispute = dispute,
            onDismiss = { showCounterDialog = false },
            onSubmit = { refundInr, note ->
                showCounterDialog = false
                onSubmitCounterOffer(dispute, refundInr, note)
            }
        )
    }

    // 2. Two-Step Confirmed Accept Modal (fixes Freelancer's 1-click accidental forfeiture!)
    if (showAcceptModal) {
        TwoStepAcceptSettlementDialog(
            dispute = dispute,
            onDismiss = { showAcceptModal = false },
            onConfirm = {
                showAcceptModal = false
                onAcceptOffer(dispute, linkedPayment)
            }
        )
    }

    // 3. Redacted Evidence Submission Dialog (with mandatory BSA s.132 attestation)
    if (showEvidenceDialog) {
        SubmitRedactedEvidenceDialog(
            onDismiss = { showEvidenceDialog = false },
            onSubmit = { category, title, body, ref, confirmed ->
                showEvidenceDialog = false
                onSubmitEvidence(dispute, category, title, body, ref, confirmed)
            }
        )
    }

    // 4. 1-Time +3d Court Adjournment Dialog
    if (showAdjournDialog) {
        var courtReason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdjournDialog = false },
            title = { Text("1-Time Court Engagement Adjournment (+3 Days)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Designed for Indian litigation schedules: invoke a 1-time 3-day SLA extension if you are engaged in court hearings, filing deadlines, or travel.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = courtReason,
                        onValueChange = { courtReason = it },
                        label = { Text("Court Hearing / Adjournment Reason") },
                        placeholder = { Text("e.g., Listed before Hon'ble High Court Bench (Item #14)") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAdjournDialog = false
                        onRequestAdjournment(dispute, courtReason)
                    },
                    enabled = courtReason.trim().length >= 8,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.testTag("confirm_adjournment_button")
                ) {
                    Text("Apply +3 Days")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdjournDialog = false }) { Text("Cancel") }
            }
        )
    }

    // 5. Escalation Dialog (Stage 3 or Stage 4 — ₹0 BCI Rule 36 Fee)
    if (showEscalateDialog) {
        val toStage4 = stage == DisputeStage.STAGE_3_FINAL_EVIDENCE
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEscalateDialog = false },
            title = {
                Text(if (toStage4) "Escalate to Stage 4 Escrow Review (₹0 Fee)" else "Advance to Stage 3 Final Evidence (₹0 Fee)")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (toStage4) {
                            "Escalating to Stage 4 locks the Evidence Vault permanently so the Escrow Review Desk can issue a neutral Contractual Escrow Release Determination. Platform arbitration fee is ₹0 (BCI Rule 36 compliant)."
                        } else {
                            "Stage 3 opens a formal 5-day Final Evidence & Offer window for both parties to submit redacted deliverables, scope terms, or cause-list records before Stage 4 review. Platform fee: ₹0."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Escalation Note (Optional)") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEscalateDialog = false
                        onEscalateStage(dispute, note)
                    },
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.warning, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_escalate_button")
                ) {
                    Text(if (toStage4) "Lock Vault & Escalate" else "Move to Stage 3")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEscalateDialog = false }) { Text("Cancel") }
            }
        )
    }

    // 6. Withdraw Dispute Dialog
    if (showWithdrawDialog) {
        var withdrawReason by remember { mutableStateOf("") }
        var confirmChecked by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showWithdrawDialog = false },
            title = { Text("Withdraw Escrow Dispute?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Withdrawing closes ${dispute.caseNumber} and restores normal escrow terms. You will not be able to re-open this exact dispute ticket.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = withdrawReason,
                        onValueChange = { withdrawReason = it },
                        label = { Text("Reason for Withdrawal") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmChecked, onCheckedChange = { confirmChecked = it })
                        Text(
                            "I understand withdrawing closes this dispute permanently.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWithdrawDialog = false
                        onWithdrawDispute(dispute, withdrawReason)
                    },
                    enabled = confirmChecked,
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_withdraw_button")
                ) {
                    Text("Withdraw Dispute")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWithdrawDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DisputeTimelineEntryCard(entry: DisputeEntry) {
    val semantic = MaterialTheme.appColors
    val (accentColor, badgeBg) = when (entry.entryType) {
        "ESCROW_DETERMINATION", "ACCEPTANCE" -> semantic.success to semantic.successBg
        "CHARGEBACK_HOLD", "WITHDRAWAL" -> semantic.error to semantic.errorBg
        "COUNTER_OFFER" -> semantic.info to semantic.infoBg
        "EVIDENCE" -> semantic.teal to semantic.tealBg
        "ADJOURNMENT", "STAGE_ESCALATION" -> semantic.warning to semantic.warningBg
        else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
    }

    PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PremiumStatusPill(
                    label = entry.entryType.replace("_", " "),
                    foreground = accentColor,
                    background = badgeBg
                )
                Text(
                    text = formatDisputeTimestamp(entry.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = entry.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entry.proposedClientRefundInr != null && entry.proposedAdvocateReleaseInr != null) {
                Text(
                    text = "Split: Client Refund ₹${entry.proposedClientRefundInr} • Advocate Release ₹${entry.proposedAdvocateReleaseInr}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = semantic.escrow
                )
            }
            if (!entry.referenceCode.isNullOrBlank()) {
                Text(
                    text = "Ref / Credit Note: ${entry.referenceCode}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            HorizontalDivider(color = semantic.cardBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${entry.authorName} (${entry.authorRole})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.privilegeRedactionConfirmed) {
                    Text(
                        text = "BSA s.132 Redacted",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.teal,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenEscrowDisputeDialog(
    payment: PaymentRecord,
    isAdvocate: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (DisputeReasonCategory, String, Long) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val total = payment.effectiveTotalInr.coerceAtLeast(1L)
    var selectedReason by remember {
        mutableStateOf(
            if (isAdvocate) DisputeReasonCategory.CLIENT_NON_RESPONSE
            else DisputeReasonCategory.DELIVERABLE_NOT_RECEIVED
        )
    }
    var summary by remember { mutableStateOf("") }
    var refundInr by remember { mutableLongStateOf(if (isAdvocate) 0L else total) }
    var privilegeConfirmed by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open Stage 1 Escrow Dispute (₹0 Fee)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val paymentTitle = payment.milestoneTitle?.takeIf { it.isNotBlank() } ?: payment.description.ifBlank { "Legal Milestone Escrow" }
                Text(
                    "$paymentTitle • ${payment.invoiceNumber} (₹$total)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text("Select Dispute Reason:", style = MaterialTheme.typography.labelMedium)
                DisputeReasonCategory.entries.forEach { cat ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = cat }
                            .padding(vertical = 2.dp)
                    ) {
                        RadioButton(
                            selected = selectedReason == cat,
                            onClick = { selectedReason = cat }
                        )
                        Text(cat.label, style = MaterialTheme.typography.bodySmall)
                    }
                }

                val (clampedRefund, clampedRelease) = DisputeEngine.computeSplit(total, refundInr)
                Text(
                    "Opening Split Proposal: Client ₹$clampedRefund / Advocate ₹$clampedRelease",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = clampedRefund.toFloat(),
                    onValueChange = { refundInr = it.toLong() },
                    valueRange = 0f..total.toFloat()
                )

                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Redacted Dispute Summary (Min 15 chars)") },
                    placeholder = { Text("Describe milestone/fee issue WITHOUT confidential client secrets...") },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_dispute_summary_input")
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.tealBg
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = privilegeConfirmed,
                            onCheckedChange = { privilegeConfirmed = it },
                            modifier = Modifier.testTag("open_dispute_privilege_checkbox")
                        )
                        Text(
                            "I confirm this summary excludes confidential attorney-client legal advice (BSA 2023 s.132).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedReason, summary, refundInr) },
                enabled = summary.trim().length >= 15 && privilegeConfirmed,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.heroMid, contentColor = semantic.onHero),
                modifier = Modifier.testTag("open_dispute_submit_button")
            ) {
                Text("Open Dispute")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CounterOfferDialog(
    dispute: EscrowDispute,
    onDismiss: () -> Unit,
    onSubmit: (Long, String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val total = dispute.disputedTotalInr.coerceAtLeast(1L)
    var refundText by remember { mutableStateOf(dispute.proposedClientRefundInr.toString()) }
    var refundInr by remember { mutableLongStateOf(dispute.proposedClientRefundInr) }
    var note by remember { mutableStateOf("") }
    val (clampedRefund, clampedRelease) = DisputeEngine.computeSplit(total, refundInr)
    val gstPreview = DisputeEngine.computeRefundGstPreview(total, dispute.disputedGstInr, clampedRefund)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit Exact Rupee Counter-Offer") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Total Disputed Escrow: ₹$total",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = refundText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        refundText = digits
                        refundInr = (digits.toLongOrNull() ?: 0L).coerceIn(0L, total)
                    },
                    label = { Text("Client Refund Amount (₹0 – ₹$total)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Slider(
                    value = clampedRefund.toFloat(),
                    onValueChange = {
                        refundInr = it.toLong()
                        refundText = refundInr.toString()
                    },
                    valueRange = 0f..total.toFloat()
                )
                Surface(shape = RoundedCornerShape(10.dp), color = semantic.escrowBg) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Client Refund: ₹$clampedRefund (Est. GST Credit ₹${gstPreview.second})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = semantic.info)
                        Text("Advocate Release: ₹$clampedRelease (₹0 Fee)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = semantic.escrow)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Settlement Rationale (Min 5 chars)") },
                    minLines = 2,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(clampedRefund, note) },
                enabled = note.trim().length >= 5,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.heroMid, contentColor = semantic.onHero),
                modifier = Modifier.testTag("submit_counter_offer_confirm")
            ) {
                Text("Send Proposal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TwoStepAcceptSettlementDialog(
    dispute: EscrowDispute,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var ackChecked by remember { mutableStateOf(false) }
    var typedConfirm by remember { mutableStateOf("") }
    val isReady = ackChecked && typedConfirm.trim().equals("CONFIRM", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.success)
                Text("Two-Step Settlement Confirmation")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "To prevent accidental 1-click acceptance, please verify the exact rupee split below:",
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(shape = RoundedCornerShape(12.dp), color = semantic.goldBg) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Client Refund: ₹${dispute.proposedClientRefundInr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.onGoldBg)
                        Text("Advocate Release: ₹${dispute.proposedAdvocateReleaseInr}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.onGoldBg)
                        Text("Dispute Fee: ₹0 (BCI Rule 36 Compliant) • 24h Cooling-Off Applies", style = MaterialTheme.typography.labelSmall, color = semantic.onGoldBg)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = ackChecked,
                        onCheckedChange = { ackChecked = it },
                        modifier = Modifier.testTag("accept_offer_checkbox")
                    )
                    Text(
                        "I irrevocably confirm this mutual escrow split for ${dispute.caseNumber}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = typedConfirm,
                    onValueChange = { typedConfirm = it },
                    label = { Text("Type CONFIRM to finalize") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accept_offer_confirm_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = isReady,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.success, contentColor = Color.White),
                modifier = Modifier.testTag("accept_offer_final_button")
            ) {
                Text("Finalize Settlement")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SubmitRedactedEvidenceDialog(
    onDismiss: () -> Unit,
    onSubmit: (DisputeEvidenceCategory, String, String, String?, Boolean) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var category by remember { mutableStateOf(DisputeEvidenceCategory.MILESTONE_DELIVERY_PROOF) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var refCode by remember { mutableStateOf("") }
    var redactionChecked by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Redacted Dispute Evidence") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = semantic.tealBg) {
                    Text(
                        DisputeEngine.BSA_PRIVILEGE_NOTICE,
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.teal,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text("Evidence Category:", style = MaterialTheme.typography.labelMedium)
                DisputeEvidenceCategory.entries.forEach { cat ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { category = cat }
                    ) {
                        RadioButton(selected = category == cat, onClick = { category = cat })
                        Text(cat.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Evidence Title (Min 4 chars)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Redacted Fact Summary (Min 10 chars)") },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = refCode,
                    onValueChange = { refCode = it },
                    label = { Text("Reference / CNR / Invoice No. (Optional)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = redactionChecked,
                        onCheckedChange = { redactionChecked = it },
                        modifier = Modifier.testTag("evidence_redaction_checkbox")
                    )
                    Text(
                        "BSA 2023 s.132 Attestation: All privileged legal advice and third-party secrets have been redacted.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(category, title, body, refCode.ifBlank { null }, redactionChecked) },
                enabled = title.trim().length >= 4 && body.trim().length >= 10 && redactionChecked,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.teal, contentColor = Color.White),
                modifier = Modifier.testTag("submit_evidence_confirm")
            ) {
                Text("Upload to Vault")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
