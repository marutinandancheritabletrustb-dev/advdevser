package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DisputeEngine
import com.example.core.ProDocumentPrintEngine
import com.example.core.SecurityEngine
import com.example.data.DisputeStage
import com.example.data.EscrowDispute
import com.example.data.PaymentGatewayProvider
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.SandboxPaymentMethod
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

@Composable
internal fun PaymentForensicDialog(
    inspection: PaymentForensicInspection,
    linkedDisputes: List<EscrowDispute>,
    onDismiss: () -> Unit,
    onOpenArbitrate: () -> Unit,
    onFastForwardClearing: (PaymentRecord) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    val pay = inspection.payment
    val status = inspection.status
    val gstRate = pay.gstRatePercent ?: if (pay.effectiveGstInr > 0L) 18L else 0L
    val halfGst = pay.effectiveGstInr / 2L
    val openDispute = linkedDisputes.firstOrNull { !DisputeStage.fromWire(it.stage).isClosed }
    val provider = PaymentGatewayProvider.fromWire(pay.gatewayProvider)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = if (inspection.isFlagged) semantic.error else MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Payment Forensics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${pay.invoiceNumber} • ${status.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Cryptographic & Math Verification Banner
                val bannerFg = when {
                    inspection.isFlagged -> semantic.error
                    inspection.sealState == SealVerificationState.VERIFIED -> semantic.success
                    else -> semantic.warning
                }
                val bannerBg = when {
                    inspection.isFlagged -> semantic.errorBg
                    inspection.sealState == SealVerificationState.VERIFIED -> semantic.successBg
                    else -> semantic.warningBg
                }
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = bannerBg,
                    border = BorderStroke(0.8.dp, bannerFg.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = inspection.anomalyReason ?: inspection.sealState.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = bannerFg
                        )
                        ForensicCheckRow("GST & Total Math", inspection.gstAndMathValid, "Valid", "Mismatch")
                        ForensicCheckRow(
                            "SHA-256 Ledger Seal",
                            inspection.sealState == SealVerificationState.VERIFIED,
                            "Verified",
                            if (inspection.sealState == SealVerificationState.UNSEALED) "Legacy Unsealed" else "Tamper Alert"
                        )
                        ForensicCheckRow(
                            "Gateway Signature",
                            inspection.gatewaySignatureValid != false,
                            if (inspection.gatewaySignatureValid == true) "HMAC/SHA-256 Verified" else "Not Present (Direct/Unfunded)",
                            "Signature Mismatch"
                        )
                    }
                }

                // 2. Invoice & 18% GST Ledger Breakdown (SAC 998211)
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.cardElevated,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("Tax & Escrow Accounting (SAC 998211)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        ForensicKeyVal("Client ↔ Advocate", "${pay.clientName} ↔ ${pay.advocateName}")
                        ForensicKeyVal("Base Legal Fee", "₹${pay.effectiveBaseInr}")
                        if (gstRate > 0L) {
                            ForensicKeyVal("CGST (9%) + SGST (9%)", "₹$halfGst + ₹${pay.effectiveGstInr - halfGst} = ₹${pay.effectiveGstInr}")
                        } else {
                            ForensicKeyVal("GST (SAC 998211)", "Exempt / 0% (₹0)")
                        }
                        ForensicKeyVal("Gross Invoice Total", "₹${pay.effectiveTotalInr}", bold = true)
                        if (pay.effectiveRefundedInr > 0L) {
                            val refundGst = DisputeEngine.computeRefundGstPreview(
                                disputedTotalInr = pay.effectiveTotalInr,
                                disputedGstInr = pay.effectiveGstInr,
                                clientRefundInr = pay.effectiveRefundedInr
                            ).second
                            ForensicKeyVal("Client Refunded", "₹${pay.effectiveRefundedInr} (GST Credit ~₹$refundGst)")
                            pay.creditNoteNumber?.takeIf { it.isNotBlank() }?.let {
                                ForensicKeyVal("Credit Note #", it, mono = true)
                            }
                        }
                        ForensicKeyVal("Net Advocate Share", "₹${pay.netReleasedInr}", bold = true)
                    }
                }

                // 3. Gateway & Idempotency Metadata
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.cardElevated,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp), tint = semantic.teal)
                            Text("Gateway & Audit Chain", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        ForensicKeyVal("Environment", if (pay.sandboxMode != false) "Sandbox Testing (₹0 Charge)" else "Live")
                        ForensicKeyVal("Gateway Slot", provider.displayName)
                        pay.paymentMethod?.takeIf { it.isNotBlank() }?.let {
                            ForensicKeyVal("Payment Rail", SandboxPaymentMethod.fromWire(it).label)
                        }
                        pay.gatewayOrderId?.takeIf { it.isNotBlank() }?.let {
                            ForensicKeyVal("Order ID", it, mono = true)
                        }
                        pay.gatewayTransactionId?.takeIf { it.isNotBlank() }?.let {
                            ForensicKeyVal("Transaction ID", it, mono = true)
                        }
                        pay.idempotencyKey?.takeIf { it.isNotBlank() }?.let {
                            ForensicKeyVal("Idempotency Key", it, mono = true)
                        }
                        pay.paymentReference?.takeIf { it.isNotBlank() }?.let {
                            ForensicKeyVal("Reference", it, mono = true)
                        }
                        ForensicKeyVal("Previous Seal", SecurityEngine.shortHash(pay.previousLedgerHash), mono = true)
                        ForensicKeyVal("Current Seal", SecurityEngine.shortHash(pay.ledgerHash), mono = true)
                        ForensicKeyVal("Last Actor UID", pay.lastActorUid?.take(18) ?: "Legacy / None", mono = true)
                        ForensicKeyVal("Updated", formatTimestamp(pay.updatedAt ?: pay.createdAt))
                    }
                }

                // 4. Linked Dispute / Clearing Status
                if (openDispute != null) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.warningBg,
                        border = BorderStroke(0.8.dp, semantic.warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "Linked Active Dispute: ${openDispute.caseNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.warning
                            )
                            Text(
                                text = "${DisputeStage.fromWire(openDispute.stage).label} • Proposed Client ₹${openDispute.proposedClientRefundInr}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                if (inspection.inClearingWindow) {
                    OutlinedButton(
                        onClick = {
                            onFastForwardClearing(pay)
                            onDismiss()
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("forensic_unlock_clearing_btn")
                    ) {
                        Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Unlock 72h Clearing (${AdminPaymentsLogic.formatClearingRemaining(inspection.clearingRemainingMillis)})",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        ProDocumentPrintEngine.printPaymentReceipt(context, pay) { err ->
                            onShowMessage(err)
                        }
                    },
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("forensic_print_receipt_btn")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Print GST Invoice / Credit Note PDF", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenArbitrate,
                shape = AppDesignTokens.InputShape,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("forensic_arbitrate_btn")
            ) {
                Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Arbitrate Escrow", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) { Text("Close") }
        }
    )
}

@Composable
internal fun PaymentArbitrationDialog(
    payment: PaymentRecord,
    openDispute: EscrowDispute?,
    onDismiss: () -> Unit,
    onConfirmArbitration: (nextStatus: PaymentStatus, note: String, refundAmountInr: Long?) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val currentStatus = PaymentStatus.fromWire(payment.status)
    val allowedStatuses = remember(currentStatus) { AdminPaymentsLogic.availableArbitrationStatuses(currentStatus) }
    var nextStatus by remember(payment.id) {
        mutableStateOf(AdminPaymentsLogic.defaultArbitrationStatus(currentStatus))
    }
    var partialRefundText by remember(payment.id) {
        val suggested = (payment.effectiveTotalInr / 2L).coerceIn(1L, (payment.effectiveTotalInr - 1L).coerceAtLeast(1L))
        mutableStateOf(suggested.toString())
    }
    var note by remember(payment.id) {
        mutableStateOf(payment.adminResolutionNote ?: "")
    }
    val validation = remember(payment, nextStatus, partialRefundText, note) {
        AdminPaymentsLogic.validateArbitrationInput(payment, nextStatus, partialRefundText, note)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Super Admin Escrow Arbitration", fontWeight = FontWeight.Bold)
                Text(
                    "${payment.invoiceNumber} • Current: ${currentStatus.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.cardElevated,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            "Gross Invoice: ₹${payment.effectiveTotalInr} (Base ₹${payment.effectiveBaseInr} + GST ₹${payment.effectiveGstInr})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Client: ${payment.clientName} ↔ Advocate: ${payment.advocateName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (openDispute != null) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.warningBg,
                        border = BorderStroke(0.8.dp, semantic.warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Active dispute ${openDispute.caseNumber} (${DisputeStage.fromWire(openDispute.stage).shortLabel}). Direct arbitration overrides escrow payment status and logs a binding SHA-256 audit entry.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning
                            )
                        }
                    }
                }

                if (currentStatus == PaymentStatus.PENDING) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.infoBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "This invoice is awaiting client funding (₹0 captured). Refunds are disabled until funded.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.info,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text("Select Arbitration Decision", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allowedStatuses.forEach { st ->
                        val chipLabel = when (st) {
                            PaymentStatus.RELEASED -> "Release to Advocate"
                            PaymentStatus.REFUNDED -> "Full Refund (100%)"
                            PaymentStatus.PARTIALLY_REFUNDED -> "Split Refund"
                            PaymentStatus.PAID -> "Mark Paid (Direct)"
                            PaymentStatus.RESOLVED -> if (currentStatus == PaymentStatus.PENDING) "Close Unfunded" else "Resolved"
                            else -> st.label
                        }
                        FilterChip(
                            selected = nextStatus == st,
                            onClick = { nextStatus = st },
                            label = { Text(chipLabel) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("arbitrate_chip_${st.wireValue}")
                        )
                    }
                }

                Text(
                    text = AdminPaymentsLogic.statusSummaryNote(nextStatus),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (nextStatus == PaymentStatus.PARTIALLY_REFUNDED) {
                    val maxSplit = (payment.effectiveTotalInr - 1L).coerceAtLeast(1L)
                    OutlinedTextField(
                        value = partialRefundText,
                        onValueChange = { partialRefundText = it.filter { ch -> ch.isDigit() }.take(8) },
                        label = { Text("Client Refund Share (₹1 to ₹$maxSplit) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = partialRefundText.toLongOrNull()?.let { it !in 1L..maxSplit } ?: true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("arbitrate_split_refund_input")
                    )

                    if (validation.finalRefundInr in 1L..maxSplit) {
                        val splitGst = DisputeEngine.computeRefundGstPreview(
                            disputedTotalInr = payment.effectiveTotalInr,
                            disputedGstInr = payment.effectiveGstInr,
                            clientRefundInr = validation.finalRefundInr
                        ).second
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.goldBg.copy(alpha = 0.7f),
                            border = BorderStroke(0.8.dp, semantic.goldBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Client Credit Note: ₹${validation.finalRefundInr} (incl. ~₹$splitGst GST reversal)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onGoldBg
                                )
                                Text(
                                    "Advocate Undisputed Release: ₹${validation.advocateShareInr} (₹0 platform commission)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onGoldBg
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(600) },
                    label = { Text("Binding Arbitration Order * (min 5 chars)") },
                    placeholder = { Text("State clear factual & escrow settlement rationale...") },
                    minLines = 3,
                    isError = note.trim().isNotEmpty() && note.trim().length < 5,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("arbitrate_order_note_input")
                )

                validation.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.error,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("arbitrate_validation_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = validation.valid,
                shape = AppDesignTokens.InputShape,
                onClick = {
                    val splitArg = if (nextStatus == PaymentStatus.PARTIALLY_REFUNDED) validation.finalRefundInr else null
                    onConfirmArbitration(nextStatus, note.trim(), splitArg)
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("arbitrate_seal_confirm_btn")
            ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Seal Arbitration", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) { Text("Cancel") }
        }
    )
}

@Composable
private fun ForensicCheckRow(
    label: String,
    passed: Boolean,
    passText: String,
    failText: String
) {
    val semantic = MaterialTheme.appColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = if (passed) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (passed) semantic.success else semantic.error,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (passed) passText else failText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (passed) semantic.success else semantic.error
            )
        }
    }
}

@Composable
private fun ForensicKeyVal(
    label: String,
    value: String,
    bold: Boolean = false,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = if (mono) MonoFontFamily else null,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.56f)
        )
    }
}
