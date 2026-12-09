package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.core.DisputeEngine
import com.example.core.ProDocumentPrintEngine
import com.example.core.SecurityEngine
import com.example.data.DisputeEntry
import com.example.data.DisputeReasonCategory
import com.example.data.DisputeStage
import com.example.data.EscrowDispute
import com.example.data.PaymentRecord
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.IntegrityTeal
import com.example.ui.theme.IntegrityTealBg
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // BSA s.132 Privacy Shield Banner
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = IntegrityTealBg,
                border = BorderStroke(1.dp, IntegrityTeal.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = IntegrityTeal)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "Stage 4 Escrow Review Desk • BSA 2023 s.132 Privilege Safe",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = IntegrityTeal
                        )
                        Text(
                            "Admin inspects ONLY the party-redacted Dispute Evidence Vault. Private attorney-client chats & case files are strictly isolated. Arbitration Fee: ₹0 (BCI Rule 36).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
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
                AdminDisputeMiniKpi("Stage 4 Queue", "$stage4Count", ErrorCrimson, ErrorCrimsonBg, Modifier.weight(1f))
                AdminDisputeMiniKpi("Active", "$activeCount", WarningAmber, WarningAmberBg, Modifier.weight(1f))
                AdminDisputeMiniKpi("Chargebacks", "$chargebackCount", NavyPrimary, InfoBlueBg, Modifier.weight(1f))
                AdminDisputeMiniKpi("Resolved", "$resolvedCount", VerifiedGreen, VerifiedGreenBg, Modifier.weight(1f))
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
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = VerifiedGreen, modifier = Modifier.size(36.dp))
                        Text("No Disputes Matching Filter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Stage 4 escalated disputes and chargeback holds will appear here for Escrow Desk review.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { dispute ->
                val stage = DisputeStage.fromWire(dispute.stage)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (stage == DisputeStage.STAGE_4_ESCROW_REVIEW || dispute.chargebackHold) 1.5.dp else 1.dp,
                        color = when {
                            dispute.chargebackHold -> ErrorCrimson
                            stage == DisputeStage.STAGE_4_ESCROW_REVIEW -> GoldAccent
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { inspectingDisputeId = dispute.id }
                        .testTag("admin_dispute_card_${dispute.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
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
                                color = NavyPrimary
                            )
                            StageBadgeChip(stage)
                        }
                        Text(
                            dispute.matterTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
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
                                Text(
                                    "CHARGEBACK HOLD ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ErrorCrimson
                                )
                            } else {
                                Text(
                                    "Proposed: Client ₹${dispute.proposedClientRefundInr} / Adv ₹${dispute.proposedAdvocateReleaseInr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EscrowEmerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                "Inspect Vault ->",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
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
        shape = RoundedCornerShape(12.dp),
        color = bg,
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
    val stage = DisputeStage.fromWire(dispute.stage)
    val reason = DisputeReasonCategory.fromWire(dispute.reasonCategory)
    var showDeterminationDialog by remember { mutableStateOf(false) }
    var showChargebackDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_dispute_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Disputes")
                    }
                    Column {
                        Text(dispute.caseNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(reason.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StageBadgeChip(stage)
            }
        }

        // Case Summary & Admin Controls
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(dispute.matterTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                        color = IntegrityTeal
                    )

                    if (dispute.chargebackHold) {
                        Surface(shape = RoundedCornerShape(10.dp), color = ErrorCrimsonBg, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                                Text(
                                    "CHARGEBACK HOLD ACTIVE — Advocate withdrawal clearing is frozen on this payment.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ErrorCrimson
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
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_issue_determination_button")
                        ) {
                            Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (stage.isClosed) "Amend Order" else "Issue Stage 4 Order", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showChargebackDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (dispute.chargebackHold) VerifiedGreen else ErrorCrimson
                            ),
                            border = BorderStroke(1.dp, if (dispute.chargebackHold) VerifiedGreen else ErrorCrimson),
                            modifier = Modifier.testTag("admin_toggle_chargeback_button")
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (dispute.chargebackHold) "Lift Hold" else "Chargeback")
                        }
                    }

                    OutlinedButton(
                        onClick = onPrintOrder,
                        modifier = Modifier
                            .fillMaxWidth()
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
            Text(
                "Redacted Evidence Vault & Timeline (${entries.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (entries.isEmpty()) {
            item {
                Text(
                    "No redacted evidence entries submitted yet.",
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

    // Stage 4 Determination Order Dialog
    if (showDeterminationDialog) {
        val total = dispute.disputedTotalInr.coerceAtLeast(1L)
        var refundInr by remember { mutableLongStateOf(dispute.proposedClientRefundInr) }
        var refundText by remember { mutableStateOf(dispute.proposedClientRefundInr.toString()) }
        var orderNote by remember { mutableStateOf("") }
        var holdChargeback by remember { mutableStateOf(dispute.chargebackHold) }
        var nonWaiverAck by remember { mutableStateOf(true) }
        val (clampedRefund, clampedRelease) = DisputeEngine.computeSplit(total, refundInr)
        val gstPreview = DisputeEngine.computeRefundGstPreview(total, dispute.disputedGstInr, clampedRefund)

        AlertDialog(
            onDismissRequest = { showDeterminationDialog = false },
            title = { Text("Issue Stage 4 Contractual Escrow Order") },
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
                    Surface(shape = RoundedCornerShape(10.dp), color = GoldContainer) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Client Refund: ₹$clampedRefund (Pro-rata GST Credit: ₹${gstPreview.second})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = OnGoldContainer)
                            Text("Advocate Escrow Release: ₹$clampedRelease", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EscrowEmerald)
                            Text(
                                if (holdChargeback) "Payment ledger sync PAUSED while Chargeback Hold is active."
                                else "Updates /payments ledger automatically with auto GST Credit Note & 24h cooling-off.",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnGoldContainer
                            )
                        }
                    }
                    OutlinedTextField(
                        value = orderNote,
                        onValueChange = { orderNote = it },
                        label = { Text("Reasoned Determination Summary (Min 15 chars)") },
                        placeholder = { Text("State objective milestone/delivery findings based strictly on the redacted Evidence Vault...") },
                        minLines = 3,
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
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier.testTag("admin_confirm_stage4_order_button")
                ) {
                    Text("Issue Order")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeterminationDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Chargeback Hold Dialog
    if (showChargebackDialog) {
        var note by remember { mutableStateOf("") }
        val targetHold = !dispute.chargebackHold
        AlertDialog(
            onDismissRequest = { showChargebackDialog = false },
            title = { Text(if (targetHold) "Activate Bank Chargeback Hold?" else "Lift Chargeback Hold?") },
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
                    colors = ButtonDefaults.buttonColors(containerColor = if (targetHold) ErrorCrimson else VerifiedGreen),
                    modifier = Modifier.testTag("admin_confirm_chargeback_button")
                ) {
                    Text(if (targetHold) "Freeze Payout" else "Lift Hold")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChargebackDialog = false }) { Text("Cancel") }
            }
        )
    }
}
