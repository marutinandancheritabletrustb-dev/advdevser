package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material.icons.filled.Print
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ProDocumentPrintEngine
import com.example.data.PAYOUT_CLEARING_MILLIS
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.WithdrawalStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.IntegrityTeal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDark
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.viewmodel.UiState

private enum class AdminPayoutFilter(val label: String) {
    PENDING("Pending"),
    PROCESSING("Processing"),
    SETTLED("Settled"),
    REJECTED("Rejected"),
    ALL("All")
}

@Composable
internal fun AdminPayoutsTab(
    withdrawalsState: UiState<List<PayoutWithdrawal>>,
    paymentsState: UiState<List<PaymentRecord>>,
    onAdminUpdateWithdrawal: (
        withdrawal: PayoutWithdrawal,
        nextStatus: WithdrawalStatus,
        utrNumber: String?,
        adminNote: String?,
        rejectionReason: String?
    ) -> Unit,
    onAdminFastForwardClearing: (PaymentRecord) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(AdminPayoutFilter.PENDING) }
    var settleTarget by remember { mutableStateOf<PayoutWithdrawal?>(null) }
    var rejectTarget by remember { mutableStateOf<PayoutWithdrawal?>(null) }
    var showClearingHelper by remember { mutableStateOf(false) }

    val allWithdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()
    val allPayments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val nowMillis = remember(allPayments) { System.currentTimeMillis() }

    val clearingPayments = remember(allPayments, nowMillis) {
        allPayments.filter { pay ->
            val st = PaymentStatus.fromWire(pay.status)
            val isReleased = st == PaymentStatus.RELEASED || st == PaymentStatus.PAID || st == PaymentStatus.PARTIALLY_REFUNDED
            if (!isReleased || pay.netReleasedInr <= 0L) return@filter false
            if (pay.clearingReleasedEarly == true) return@filter false
            val relMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMillis
            nowMillis < (relMs + PAYOUT_CLEARING_MILLIS)
        }
    }

    val pendingCount = allWithdrawals.count { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.REQUESTED }
    val pendingInr = allWithdrawals
        .filter { WithdrawalStatus.fromWire(it.status) in listOf(WithdrawalStatus.REQUESTED, WithdrawalStatus.PROCESSING) }
        .sumOf { it.amountInr }
    val settledInr = allWithdrawals
        .filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.SETTLED }
        .sumOf { it.amountInr }

    val filteredWithdrawals = remember(allWithdrawals, selectedFilter) {
        when (selectedFilter) {
            AdminPayoutFilter.PENDING -> allWithdrawals.filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.REQUESTED }
            AdminPayoutFilter.PROCESSING -> allWithdrawals.filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.PROCESSING }
            AdminPayoutFilter.SETTLED -> allWithdrawals.filter { WithdrawalStatus.fromWire(it.status) == WithdrawalStatus.SETTLED }
            AdminPayoutFilter.REJECTED -> allWithdrawals.filter {
                val st = WithdrawalStatus.fromWire(it.status)
                st == WithdrawalStatus.REJECTED || st == WithdrawalStatus.CANCELLED
            }
            AdminPayoutFilter.ALL -> allWithdrawals
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary KPI Card
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = GoldAccent)
                            Column {
                                Text(
                                    text = "Advocate Payout Settlement Desk",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Zero-Commission (BCI Rule 36) • Manual Sandbox Bank/UPI UTR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminPayoutStatPill(
                            label = "Pending Queue",
                            value = "$pendingCount req • ₹$pendingInr",
                            bg = WarningAmberBg,
                            fg = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                        AdminPayoutStatPill(
                            label = "Total Settled",
                            value = "₹$settledInr",
                            bg = EscrowEmeraldBg,
                            fg = EscrowEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Sandbox 3-Day Clearing Fast-Forward Helper
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = WarningAmberBg,
                border = BorderStroke(1.dp, GoldAccent)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                            Icon(Icons.Filled.Science, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    text = "Sandbox 3-Day Clearing Helper (${clearingPayments.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = WarningAmber
                                )
                                Text(
                                    text = "Unlock released Escrow early so Advocates can test withdrawals without waiting 72 hours.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnGoldContainer
                                )
                            }
                        }
                        TextButton(
                            onClick = { showClearingHelper = !showClearingHelper },
                            modifier = Modifier.testTag("admin_toggle_clearing_helper_btn")
                        ) {
                            Text(if (showClearingHelper) "Hide" else "View")
                        }
                    }

                    if (showClearingHelper) {
                        if (clearingPayments.isEmpty()) {
                            Text(
                                text = "No released payments are currently in the 3-day clearing hold.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnGoldContainer
                            )
                        } else {
                            clearingPayments.forEach { pay ->
                                val relMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMillis
                                val remainingMs = (relMs + PAYOUT_CLEARING_MILLIS - nowMillis).coerceAtLeast(0L)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${pay.advocateName} • ₹${pay.netReleasedInr}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${pay.invoiceNumber} • ${formatClearingCountdown(remainingMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = { onAdminFastForwardClearing(pay) },
                                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDark),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("admin_unlock_clearing_${pay.id}")
                                        ) {
                                            Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Unlock Now", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminPayoutFilter.entries.forEach { f ->
                    FilterChip(
                        selected = selectedFilter == f,
                        onClick = { selectedFilter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag("admin_payout_filter_${f.name.lowercase()}")
                    )
                }
            }
        }

        when (withdrawalsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> item {
                EmptyStateCard(title = "Payout queue unavailable", subtitle = withdrawalsState.message)
            }

            is UiState.Success -> {
                if (filteredWithdrawals.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.AccountBalance,
                            title = "No ${selectedFilter.label.lowercase()} payout requests",
                            subtitle = "When Advocates request Bank (IFSC) or UPI withdrawals, they appear here for Sandbox UTR settlement."
                        )
                    }
                } else {
                    items(filteredWithdrawals, key = { it.id }) { wd ->
                        AdminWithdrawalCard(
                            withdrawal = wd,
                            onMarkProcessing = {
                                onAdminUpdateWithdrawal(
                                    wd,
                                    WithdrawalStatus.PROCESSING,
                                    null,
                                    "Queued for Bank/UPI transfer by Super Admin.",
                                    null
                                )
                            },
                            onOpenSettle = { settleTarget = wd },
                            onOpenReject = { rejectTarget = wd }
                        )
                    }
                }
            }
        }
    }

    settleTarget?.let { wd ->
        var utrText by remember { mutableStateOf("SBX-UTR-${System.currentTimeMillis().toString().takeLast(8)}") }
        var noteText by remember { mutableStateOf("Settled via Sandbox Bank/UPI transfer (₹0 fee).") }
        val isUtrValid = utrText.trim().length >= 4

        AlertDialog(
            onDismissRequest = { settleTarget = null },
            title = { Text("Settle Payout • ₹${wd.amountInr}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Advocate: ${wd.advocateName}\nDestination: ${wd.destinationLabel}\nHolder: ${wd.accountHolderName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!wd.ifscCode.isNullOrBlank()) {
                        Text(
                            text = "IFSC: ${wd.ifscCode} • ${wd.destinationLabel}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = utrText,
                        onValueChange = { utrText = it.take(40) },
                        label = { Text("Bank / UPI UTR Reference *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_settle_utr_input")
                    )
                    TextButton(
                        onClick = { utrText = "SBX-UTR-${(10000000..99999999).random()}" },
                        modifier = Modifier.testTag("admin_generate_sandbox_utr_btn")
                    ) {
                        Text("Generate New Sandbox UTR")
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(200) },
                        label = { Text("Settlement Note (Optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = isUtrValid,
                    onClick = {
                        onAdminUpdateWithdrawal(
                            wd,
                            WithdrawalStatus.SETTLED,
                            utrText.trim(),
                            noteText.trim().ifBlank { null },
                            null
                        )
                        settleTarget = null
                    },
                    modifier = Modifier.testTag("admin_confirm_settle_btn")
                ) {
                    Text("Confirm Settled")
                }
            },
            dismissButton = {
                TextButton(onClick = { settleTarget = null }) { Text("Cancel") }
            }
        )
    }

    rejectTarget?.let { wd ->
        var reasonText by remember { mutableStateOf("") }
        val isReasonValid = reasonText.trim().length >= 5

        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject Withdrawal • ₹${wd.amountInr}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Rejecting this payout will immediately restore ₹${wd.amountInr} back to ${wd.advocateName}'s Available to Withdraw balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it.take(240) },
                        label = { Text("Rejection Reason (min 5 chars) *") },
                        placeholder = { Text("e.g., Bank IFSC mismatch / holder name differs") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("admin_reject_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = isReasonValid,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson, contentColor = Color.White),
                    onClick = {
                        onAdminUpdateWithdrawal(
                            wd,
                            WithdrawalStatus.REJECTED,
                            null,
                            "Rejected by Super Admin; balance auto-restored.",
                            reasonText.trim()
                        )
                        rejectTarget = null
                    },
                    modifier = Modifier.testTag("admin_confirm_reject_btn")
                ) {
                    Text("Reject & Restore Balance")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminPayoutStatPill(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

@Composable
private fun AdminWithdrawalCard(
    withdrawal: PayoutWithdrawal,
    onMarkProcessing: () -> Unit,
    onOpenSettle: () -> Unit,
    onOpenReject: () -> Unit
) {
    val st = WithdrawalStatus.fromWire(withdrawal.status)
    val (bg, fg) = when (st) {
        WithdrawalStatus.REQUESTED -> WarningAmberBg to WarningAmber
        WithdrawalStatus.PROCESSING -> InfoBlueBg to InfoBlue
        WithdrawalStatus.SETTLED -> EscrowEmeraldBg to EscrowEmerald
        WithdrawalStatus.REJECTED, WithdrawalStatus.CANCELLED -> ErrorCrimsonBg to ErrorCrimson
    }
    val hashValid = withdrawal.verifyLedgerIntegrity()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "₹${withdrawal.amountInr} • ${withdrawal.advocateName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = withdrawal.destinationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Holder: ${withdrawal.accountHolderName} • ₹0 Platform Fee (BCI Safe)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = st.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!withdrawal.ifscCode.isNullOrBlank()) {
                Text(
                    text = "Bank Transfer • IFSC: ${withdrawal.ifscCode}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!withdrawal.upiId.isNullOrBlank()) {
                Text(
                    text = "UPI ID: ${withdrawal.upiId}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!withdrawal.utrNumber.isNullOrBlank()) {
                Text(
                    text = "UTR Reference: ${withdrawal.utrNumber}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = VerifiedGreen
                )
            }

            if (!withdrawal.rejectionReason.isNullOrBlank()) {
                Text(
                    text = "Rejection Reason: ${withdrawal.rejectionReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ErrorCrimson
                )
            }

            val cardCtx = LocalContext.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Requested: ${formatTimestamp(withdrawal.requestedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Filled.Verified,
                            contentDescription = null,
                            tint = if (hashValid) IntegrityTeal else ErrorCrimson,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (hashValid) "SHA-256" else "Alert",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hashValid) IntegrityTeal else ErrorCrimson
                        )
                    }
                    TextButton(
                        onClick = {
                            ProDocumentPrintEngine.printPayoutAdvice(
                                context = cardCtx,
                                withdrawal = withdrawal
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("admin_wd_print_${withdrawal.id}")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = "Print Payout Voucher", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print PDF", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (st == WithdrawalStatus.REQUESTED || st == WithdrawalStatus.PROCESSING) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (st == WithdrawalStatus.REQUESTED) {
                        OutlinedButton(
                            onClick = onMarkProcessing,
                            modifier = Modifier.weight(1f).testTag("admin_wd_process_${withdrawal.id}")
                        ) {
                            Icon(Icons.Filled.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Process", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = onOpenSettle,
                        colors = ButtonDefaults.buttonColors(containerColor = VerifiedGreen, contentColor = Color.White),
                        modifier = Modifier.weight(1f).testTag("admin_wd_settle_${withdrawal.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Settle UTR", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onOpenReject,
                        border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                        modifier = Modifier.testTag("admin_wd_reject_${withdrawal.id}")
                    ) {
                        Text("Reject", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
