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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ProDocumentPrintEngine
import com.example.data.PAYOUT_CLEARING_MILLIS
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.WithdrawalStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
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
    val semantic = MaterialTheme.appColors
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .padding(horizontal = AppSpacing.md),
            contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            // Summary KPI Hero Card
            item {
                PremiumHeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = semantic.goldBright)
                        Column {
                            Text(
                                text = "Advocate Payout Settlement Desk",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onHero
                            )
                            Text(
                                text = "Zero-Commission (BCI Rule 36) • Manual Sandbox Bank/UPI UTR",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.goldBright
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminPayoutStatPill(
                            label = "Pending Queue",
                            value = "$pendingCount req • ₹$pendingInr",
                            bg = semantic.warningBg,
                            fg = semantic.warning,
                            modifier = Modifier.weight(1f)
                        )
                        AdminPayoutStatPill(
                            label = "Total Settled",
                            value = "₹$settledInr",
                            bg = semantic.escrowBg,
                            fg = semantic.escrow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Sandbox 3-Day Clearing Fast-Forward Helper
            item {
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = semantic.warningBg,
                    border = BorderStroke(1.dp, semantic.goldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                                Icon(Icons.Filled.Science, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = "Sandbox 3-Day Clearing Helper (${clearingPayments.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.warning
                                    )
                                    Text(
                                        text = "Unlock released Escrow early so Advocates can test withdrawals without waiting 72 hours.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = { showClearingHelper = !showClearingHelper },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_toggle_clearing_helper_btn")
                            ) {
                                Text(if (showClearingHelper) "Hide" else "View", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (showClearingHelper) {
                            if (clearingPayments.isEmpty()) {
                                Text(
                                    text = "No released payments are currently in the 3-day clearing hold.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                clearingPayments.forEach { pay ->
                                    val relMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMillis
                                    val remainingMs = (relMs + PAYOUT_CLEARING_MILLIS - nowMillis).coerceAtLeast(0L)
                                    Surface(
                                        shape = AppDesignTokens.InputShape,
                                        color = semantic.cardSurface,
                                        border = BorderStroke(1.dp, semantic.cardBorder)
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
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${pay.invoiceNumber} • ${formatClearingCountdown(remainingMs)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Button(
                                                onClick = { onAdminFastForwardClearing(pay) },
                                                shape = AppDesignTokens.InputShape,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = semantic.gold,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_unlock_clearing_${pay.id}")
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
                    PremiumShimmerLoadingList(itemCount = 3)
                }

                is UiState.Error -> item {
                    EmptyStateCard(
                        title = "Payout queue unavailable",
                        subtitle = withdrawalsState.message,
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }

                is UiState.Success -> {
                    if (filteredWithdrawals.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.AccountBalance,
                                title = "No ${selectedFilter.label.lowercase()} payout requests",
                                subtitle = "When Advocates request Bank (IFSC) or UPI withdrawals, they appear here for Sandbox UTR settlement.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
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
    }

    settleTarget?.let { wd ->
        var utrText by remember { mutableStateOf("SBX-UTR-${System.currentTimeMillis().toString().takeLast(8)}") }
        var noteText by remember { mutableStateOf("Settled via Sandbox Bank/UPI transfer (₹0 fee).") }
        val isUtrValid = utrText.trim().length >= 4

        AlertDialog(
            onDismissRequest = { settleTarget = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("Settle Payout • ₹${wd.amountInr}", fontWeight = FontWeight.Bold) },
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
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_settle_utr_input")
                    )
                    TextButton(
                        onClick = { utrText = "SBX-UTR-${(10000000..99999999).random()}" },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_generate_sandbox_utr_btn")
                    ) {
                        Text("Generate New Sandbox UTR")
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(200) },
                        label = { Text("Settlement Note (Optional)") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = isUtrValid,
                    shape = AppDesignTokens.InputShape,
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
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_confirm_settle_btn")
                ) {
                    Text("Confirm Settled", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { settleTarget = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }

    rejectTarget?.let { wd ->
        var reasonText by remember { mutableStateOf("") }
        val isReasonValid = reasonText.trim().length >= 5

        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("Reject Withdrawal • ₹${wd.amountInr}", fontWeight = FontWeight.Bold) },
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
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_reject_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = isReasonValid,
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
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
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_confirm_reject_btn")
                ) {
                    Text("Reject & Restore Balance", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { rejectTarget = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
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
        shape = AppDesignTokens.InputShape,
        color = bg,
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.28f))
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
    val semantic = MaterialTheme.appColors
    val st = WithdrawalStatus.fromWire(withdrawal.status)
    val (bg, fg) = when (st) {
        WithdrawalStatus.REQUESTED -> semantic.warningBg to semantic.warning
        WithdrawalStatus.PROCESSING -> semantic.infoBg to semantic.info
        WithdrawalStatus.SETTLED -> semantic.escrowBg to semantic.escrow
        WithdrawalStatus.REJECTED, WithdrawalStatus.CANCELLED -> semantic.errorBg to semantic.error
    }
    val hashValid = withdrawal.verifyLedgerIntegrity()

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "₹${withdrawal.amountInr} • ${withdrawal.advocateName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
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
                Spacer(Modifier.width(8.dp))
                PremiumStatusPill(
                    label = st.label,
                    foreground = fg,
                    background = bg
                )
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
                    color = semantic.success
                )
            }

            if (!withdrawal.rejectionReason.isNullOrBlank()) {
                Text(
                    text = "Rejection Reason: ${withdrawal.rejectionReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.error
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
                            tint = if (hashValid) semantic.teal else semantic.error,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (hashValid) "SHA-256" else "Alert",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hashValid) semantic.teal else semantic.error
                        )
                    }
                    TextButton(
                        onClick = {
                            ProDocumentPrintEngine.printPayoutAdvice(
                                context = cardCtx,
                                withdrawal = withdrawal
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_wd_print_${withdrawal.id}")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = "Print Payout Voucher", modifier = Modifier.size(16.dp))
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
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_wd_process_${withdrawal.id}")
                        ) {
                            Icon(Icons.Filled.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Process", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = onOpenSettle,
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.success, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_wd_settle_${withdrawal.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Settle UTR", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenReject,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_wd_reject_${withdrawal.id}")
                    ) {
                        Text("Reject", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
