package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DisputeEngine
import com.example.core.ProDocumentPrintEngine
import com.example.core.SecurityEngine
import com.example.data.DisputeEntry
import com.example.data.DisputeReasonCategory
import com.example.data.DisputeStage
import com.example.data.EscrowDispute
import com.example.data.PaymentRecord
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors

@Composable
fun AdminDisputesTab(
    disputes: List<EscrowDispute>,
    payments: List<PaymentRecord>,
    selectedDisputeEntries: List<DisputeEntry>,
    onSelectDispute: (String?) -> Unit,
    onIssueDetermination: (EscrowDispute, PaymentRecord?, Long, String, Boolean) -> Unit,
    onToggleChargebackHold: (EscrowDispute, Boolean, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var filter by remember { mutableStateOf("ALL") }
    var inspectingDisputeId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(inspectingDisputeId) {
        onSelectDispute(inspectingDisputeId)
    }
    DisposableEffect(Unit) {
        onDispose { onSelectDispute(null) }
    }

    val inspectingDispute = remember(inspectingDisputeId, disputes) {
        disputes.firstOrNull { it.id == inspectingDisputeId }
    }
    val paymentsById = remember(payments) { payments.associateBy { it.id } }

    if (inspectingDispute != null) {
        BackHandler { inspectingDisputeId = null }
        AdminDisputeCaseInspector(
            dispute = inspectingDispute,
            linkedPayment = paymentsById[inspectingDispute.paymentId],
            entries = selectedDisputeEntries,
            onBack = { inspectingDisputeId = null },
            onIssueDetermination = onIssueDetermination,
            onToggleChargebackHold = onToggleChargebackHold,
            onPrintOrder = {
                ProDocumentPrintEngine.printDisputeResolutionOrder(
                    context = context,
                    dispute = inspectingDispute,
                    entries = selectedDisputeEntries,
                    onError = onNotify
                )
            }
        )
        return
    }

    val stage4Count = disputes.count { DisputeStage.fromWire(it.stage) == DisputeStage.STAGE_4_ESCROW_REVIEW }
    val activeCount = disputes.count { !DisputeStage.fromWire(it.stage).isClosed }
    val chargebackCount = disputes.count { it.chargebackHold }
    val resolvedCount = disputes.count { DisputeStage.fromWire(it.stage).isClosed }

    val filtered = remember(disputes, filter) {
        disputes.filter { d ->
            val st = DisputeStage.fromWire(d.stage)
            when (filter) {
                "STAGE4" -> st == DisputeStage.STAGE_4_ESCROW_REVIEW
                "ACTIVE" -> !st.isClosed
                "CHARGEBACK" -> d.chargebackHold
                "RESOLVED" -> st.isClosed
                else -> true
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth),
            contentPadding = PaddingValues(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            // BSA s.132 Privacy Shield Hero Banner
            item {
                PremiumHeroCard {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.goldBright)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Stage 4 Escrow Review Desk • BSA 2023 s.132 Privilege Safe",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onHero
                            )
                            Text(
                                "Admin inspects ONLY the party-redacted Dispute Evidence Vault. Private attorney-client chats & case files are strictly isolated. Arbitration Fee: ₹0 (BCI Rule 36).",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onHeroMuted
                            )
                        }
                    }
                }
            }

            // KPI Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminDisputeMiniKpi("Stage 4 Queue", "$stage4Count", semantic.error, semantic.errorBg, Modifier.weight(1f))
                    AdminDisputeMiniKpi("Active", "$activeCount", semantic.warning, semantic.warningBg, Modifier.weight(1f))
                    AdminDisputeMiniKpi("Chargebacks", "$chargebackCount", semantic.info, semantic.infoBg, Modifier.weight(1f))
                    AdminDisputeMiniKpi("Resolved", "$resolvedCount", semantic.success, semantic.successBg, Modifier.weight(1f))
                }
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val options = listOf(
                        "ALL" to "All (${disputes.size})",
                        "STAGE4" to "Stage 4 Queue ($stage4Count)",
                        "ACTIVE" to "Active ($activeCount)",
                        "CHARGEBACK" to "Chargeback Hold ($chargebackCount)",
                        "RESOLVED" to "Resolved ($resolvedCount)"
                    )
                    items(options) { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("admin_dispute_filter_$key")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.VerifiedUser,
                        title = "No Disputes Matching Filter",
                        subtitle = "Stage 4 escalated disputes and chargeback holds will appear here for Escrow Desk review.",
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }
            } else {
                items(filtered, key = { it.id }) { dispute ->
                    val stage = DisputeStage.fromWire(dispute.stage)
                    val borderColor = when {
                        dispute.chargebackHold -> semantic.error
                        stage == DisputeStage.STAGE_4_ESCROW_REVIEW -> semantic.goldBorder
                        else -> semantic.cardBorder
                    }
                    Surface(
                        shape = AppDesignTokens.CardShape,
                        color = semantic.cardSurface,
                        border = BorderStroke(
                            width = if (stage == DisputeStage.STAGE_4_ESCROW_REVIEW || dispute.chargebackHold) 1.5.dp else 1.dp,
                            color = borderColor
                        ),
                        shadowElevation = if (semantic.isDark) 0.dp else 1.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectingDisputeId = dispute.id }
                            .testTag("admin_dispute_card_${dispute.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(AppSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    dispute.caseNumber,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StageBadgeChip(stage)
                            }
                            Text(
                                dispute.matterTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Client: ${dispute.clientName} • Adv: ${dispute.advocateName} • ₹${dispute.disputedTotalInr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (dispute.chargebackHold) {
                                    PremiumStatusPill(
                                        label = "CHARGEBACK HOLD",
                                        foreground = semantic.error,
                                        background = semantic.errorBg
                                    )
                                } else {
                                    Text(
                                        "Proposed: Client ₹${dispute.proposedClientRefundInr} / Adv ₹${dispute.proposedAdvocateReleaseInr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.escrow,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    "Inspect Vault ->",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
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
private fun AdminDisputeMiniKpi(
    label: String,
    value: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = AppDesignTokens.InputShape,
        color = bg,
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fg)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AdminDisputeCaseInspector(
    dispute: EscrowDispute,
    linkedPayment: PaymentRecord?,
    entries: List<DisputeEntry>,
    onBack: () -> Unit,
    onIssueDetermination: (EscrowDispute, PaymentRecord?, Long, String, Boolean) -> Unit,
    onToggleChargebackHold: (EscrowDispute, Boolean, String) -> Unit,
    onPrintOrder: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val stage = DisputeStage.fromWire(dispute.stage)
    val reason = DisputeReasonCategory.fromWire(dispute.reasonCategory)
    var showDeterminationDialog by remember { mutableStateOf(false) }
    var showChargebackDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth),
            contentPadding = PaddingValues(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("admin_dispute_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Disputes")
                        }
                        Column {
                            Text(
                                dispute.caseNumber,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(reason.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StageBadgeChip(stage)
                }
            }

            // Case Summary & Admin Controls
            item {
                PremiumSurfaceCard(accentBorder = semantic.goldBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            dispute.matterTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Client: ${dispute.clientName} • Advocate: ${dispute.advocateName}\n" +
                                "Payment ID: ${dispute.paymentId} • Disputed Escrow: ₹${dispute.disputedTotalInr} (Base ₹${dispute.disputedBaseFeeInr} + GST ₹${dispute.disputedGstInr})\n" +
                                "Filed by ${dispute.filedByName} (${dispute.filedByRole}) • Arbitration Fee: ₹0",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Ledger Seal: ${SecurityEngine.shortHash(dispute.ledgerHash)} • ${if (dispute.evidenceLocked) "Evidence Locked" else "Evidence Open"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = semantic.teal
                        )

                        if (dispute.chargebackHold) {
                            Surface(
                                shape = AppDesignTokens.InputShape,
                                color = semantic.errorBg,
                                border = BorderStroke(0.8.dp, semantic.error.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.error, modifier = Modifier.size(18.dp))
                                    Text(
                                        "CHARGEBACK HOLD ACTIVE — Advocate withdrawal clearing is frozen on this payment.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.error
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showDeterminationDialog = true },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_issue_determination_button")
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (stage.isClosed) "Amend Order" else "Issue Stage 4 Order", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showChargebackDialog = true },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = if (dispute.chargebackHold) semantic.success else semantic.error
                                ),
                                border = BorderStroke(1.dp, if (dispute.chargebackHold) semantic.success else semantic.error),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_toggle_chargeback_button")
                            ) {
                                Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (dispute.chargebackHold) "Lift Hold" else "Chargeback")
                            }
                        }

                        OutlinedButton(
                            onClick = onPrintOrder,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.goldBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_dispute_print_pdf_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print / Save Official Determination Order (PDF)")
                        }
                    }
                }
            }

            item {
                PremiumSectionHeader(
                    title = "Redacted Evidence Vault & Timeline (${entries.size})"
                )
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Gavel,
                        title = "No redacted evidence entries yet",
                        subtitle = "Party submissions & audit milestones appear here chronologically.",
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    DisputeTimelineEntryCard(entry = entry)
                }
            }
        }
    }

    // Stage 4 Determination Order Dialog
    if (showDeterminationDialog) {
        val total = (linkedPayment?.effectiveTotalInr ?: dispute.disputedTotalInr).coerceAtLeast(1L)
        var refundInr by remember(total) { mutableLongStateOf(dispute.proposedClientRefundInr.coerceIn(0L, total)) }
        var refundText by remember(total) { mutableStateOf(dispute.proposedClientRefundInr.coerceIn(0L, total).toString()) }
        var orderNote by remember { mutableStateOf("") }
        var holdChargeback by remember { mutableStateOf(dispute.chargebackHold) }
        var nonWaiverAck by remember { mutableStateOf(true) }
        val (clampedRefund, clampedRelease) = DisputeEngine.computeSplit(total, refundInr)
        val gstPreview = DisputeEngine.computeRefundGstPreview(total, linkedPayment?.effectiveGstInr ?: dispute.disputedGstInr, clampedRefund)
        val baseReversed = (clampedRefund - gstPreview.second).coerceAtLeast(0L)

        AlertDialog(
            onDismissRequest = { showDeterminationDialog = false },
            shape = AppDesignTokens.CardShape,
            title = { Text("Issue Stage 4 Contractual Escrow Order", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Total Disputed Escrow: ₹$total • Fee: ₹0 (BCI Rule 36)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = refundText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            refundText = digits
                            refundInr = (digits.toLongOrNull() ?: 0L).coerceIn(0L, total)
                        },
                        label = { Text("Client Refund Allocation (₹0 – ₹$total)") },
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
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.goldBg,
                        border = BorderStroke(0.8.dp, semantic.goldBorder)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "Client/Agent Refund Wallet Credit: ₹$clampedRefund",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onGoldBg
                            )
                            Text(
                                "Credit Note Reversal: Base ₹$baseReversed • GST ₹${gstPreview.second}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onGoldBg
                            )
                            Text(
                                "Advocate 3-Day Clearing Share: ₹$clampedRelease",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.escrow
                            )
                            Text(
                                if (holdChargeback) "Payment ledger sync PAUSED while Chargeback Hold is active."
                                else "Client share is withdrawable via verified Bank/UPI; Advocate share enters 3-day clearing + 24h cooling-off.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onGoldBg
                            )
                        }
                    }
                    OutlinedTextField(
                        value = orderNote,
                        onValueChange = { orderNote = it },
                        label = { Text("Reasoned Determination Summary (Min 15 chars)") },
                        placeholder = { Text("State objective milestone/delivery findings based strictly on the redacted Evidence Vault...") },
                        minLines = 3,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = holdChargeback, onCheckedChange = { holdChargeback = it })
                        Text("Keep Chargeback Hold active (freeze payout)", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = nonWaiverAck, onCheckedChange = { nonWaiverAck = it })
                        Text(
                            "Include Indian Contract Act s.28 / Advocates Act s.35 / CPA 2019 statutory non-waiver clause.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeterminationDialog = false
                        onIssueDetermination(dispute, linkedPayment, clampedRefund, orderNote, holdChargeback)
                    },
                    enabled = orderNote.trim().length >= 15 && nonWaiverAck,
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_confirm_stage4_order_button")
                ) {
                    Text("Issue Order", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeterminationDialog = false },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }

    // Chargeback Hold Dialog
    if (showChargebackDialog) {
        var note by remember { mutableStateOf("") }
        val targetHold = !dispute.chargebackHold
        AlertDialog(
            onDismissRequest = { showChargebackDialog = false },
            shape = AppDesignTokens.CardShape,
            title = { Text(if (targetHold) "Activate Bank Chargeback Hold?" else "Lift Chargeback Hold?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (targetHold) "Freezes advocate withdrawal clearing on this payment until bank/card chargeback reconciliation completes."
                        else "Restores normal escrow clearing eligibility for this payment.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Bank Reference / Admin Note") },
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
                        showChargebackDialog = false
                        onToggleChargebackHold(dispute, targetHold, note)
                    },
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (targetHold) semantic.error else semantic.success,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_confirm_chargeback_button")
                ) {
                    Text(if (targetHold) "Freeze Payout" else "Lift Hold", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showChargebackDialog = false },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}
