package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.WalletReportExporter
import com.example.data.AdminWalletEntry
import com.example.data.AdminWalletFeeCategory
import com.example.data.AdminWalletStatus
import com.example.data.PayoutMethod
import com.example.data.PayoutMethodType
import com.example.ui.theme.appColors

@Composable
internal fun AdminAddMoneyDialog(
    adminBankAccounts: List<PayoutMethod>,
    onConfirm: (amountInr: Long, bankMethod: PayoutMethod?, referenceUtr: String?, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var amountText by remember { mutableStateOf("") }
    var utrText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var selectedBank by remember(adminBankAccounts) {
        mutableStateOf(adminBankAccounts.firstOrNull { it.defaultMethod } ?: adminBankAccounts.firstOrNull())
    }
    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val isValid = parsedAmount in 1L..100_000_000L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AddCircle, contentDescription = null, tint = semantic.escrow) },
        title = { Text("Add Money to Admin Wallet", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Records a PIN-verified, SHA-256 hash-chained capital deposit into your Admin treasury wallet (sandbox ledger).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(9) },
                    label = { Text("Amount (INR)") },
                    prefix = { Text("₹ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_wallet_deposit_amount")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5000L, 25000L, 100000L).forEach { preset ->
                        FilterChip(
                            selected = parsedAmount == preset,
                            onClick = { amountText = preset.toString() },
                            label = { Text("₹${preset / 1000}K") }
                        )
                    }
                }
                if (adminBankAccounts.isNotEmpty()) {
                    Text(
                        "Source Bank / UPI (Optional)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    adminBankAccounts.forEach { method ->
                        val isSelected = selectedBank?.id == method.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) semantic.escrowBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) semantic.escrow else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedBank = if (isSelected) null else method }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (PayoutMethodType.fromWire(method.methodType) == PayoutMethodType.UPI) {
                                        Icons.Filled.QrCode2
                                    } else Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = if (isSelected) semantic.escrow else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = method.destinationLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = utrText,
                    onValueChange = { utrText = it.take(60) },
                    label = { Text("Reference / UTR (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(240) },
                    label = { Text("Note (Optional)") },
                    placeholder = { Text("e.g., Operating reserve top-up") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedAmount, selectedBank, utrText.ifBlank { null }, noteText.ifBlank { null }) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                modifier = Modifier.testTag("admin_wallet_deposit_confirm")
            ) {
                Text("Add ₹${if (parsedAmount > 0L) parsedAmount else 0}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun AdminWithdrawMoneyDialog(
    availableBalanceInr: Long,
    adminBankAccounts: List<PayoutMethod>,
    onOpenAddBank: () -> Unit,
    onConfirm: (amountInr: Long, bankMethod: PayoutMethod, referenceUtr: String?, completeNow: Boolean, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var amountText by remember { mutableStateOf("") }
    var utrText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var markCompleted by remember { mutableStateOf(false) }
    var selectedBank by remember(adminBankAccounts) {
        mutableStateOf(adminBankAccounts.firstOrNull { it.defaultMethod } ?: adminBankAccounts.firstOrNull())
    }
    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val overBalance = parsedAmount > availableBalanceInr
    val isValid = selectedBank != null && parsedAmount in 1L..availableBalanceInr

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Withdraw to Admin Bank / UPI", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.escrowBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Available Balance", style = MaterialTheme.typography.labelMedium, color = semantic.escrow)
                        Text(WalletReportExporter.formatInr(availableBalanceInr), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = semantic.escrow)
                    }
                }
                if (adminBankAccounts.isEmpty()) {
                    Text(
                        "Add your Admin Bank Account (IFSC) or UPI ID first before withdrawing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.error
                    )
                    OutlinedButton(onClick = { onDismiss(); onOpenAddBank() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add Admin Bank / UPI Now")
                    }
                } else {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(9) },
                        label = { Text("Withdrawal Amount (INR)") },
                        prefix = { Text("₹ ") },
                        isError = overBalance,
                        supportingText = {
                            if (overBalance) Text("Exceeds available balance (${WalletReportExporter.formatInr(availableBalanceInr)})")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_wallet_withdraw_amount")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(25, 50, 100).forEach { pct ->
                            val v = (availableBalanceInr * pct) / 100L
                            FilterChip(
                                selected = v > 0L && parsedAmount == v,
                                onClick = { if (v > 0L) amountText = v.toString() },
                                label = { Text(if (pct == 100) "Max" else "$pct%") },
                                enabled = v > 0L
                            )
                        }
                    }
                    Text(
                        "Destination Bank / UPI",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    adminBankAccounts.forEach { method ->
                        val isSelected = selectedBank?.id == method.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth().clickable { selectedBank = method }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (PayoutMethodType.fromWire(method.methodType) == PayoutMethodType.UPI) {
                                        Icons.Filled.QrCode2
                                    } else Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(method.destinationLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(method.accountHolderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { markCompleted = !markCompleted }
                    ) {
                        Checkbox(checked = markCompleted, onCheckedChange = { markCompleted = it })
                        Text("Already transferred — mark Completed with UTR", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = utrText,
                        onValueChange = { utrText = it.take(60) },
                        label = { Text(if (markCompleted) "Bank UTR / Reference *" else "UTR (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(240) },
                        label = { Text("Note (Optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (adminBankAccounts.isNotEmpty()) {
                Button(
                    onClick = {
                        selectedBank?.let { bank ->
                            onConfirm(parsedAmount, bank, utrText.ifBlank { null }, markCompleted, noteText.ifBlank { null })
                        }
                    },
                    enabled = isValid && (!markCompleted || utrText.trim().length >= 4),
                    modifier = Modifier.testTag("admin_wallet_withdraw_confirm")
                ) {
                    Text(if (markCompleted) "Record Withdrawal" else "Request Withdrawal")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun AdminSettleFeesDialog(
    unsettledFeesInr: Long,
    onConfirm: (amountInr: Long, category: AdminWalletFeeCategory, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var amountText by remember(unsettledFeesInr) { mutableStateOf(if (unsettledFeesInr > 0L) unsettledFeesInr.toString() else "") }
    var category by remember { mutableStateOf(AdminWalletFeeCategory.ALL_PLATFORM_FEES) }
    var noteText by remember { mutableStateOf("") }
    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val valid = parsedAmount in 1L..unsettledFeesInr.coerceAtLeast(1L) && unsettledFeesInr > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = semantic.gold) },
        title = { Text("Settle Platform Fees to Wallet", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Transfers earned platform fees (posting, bid, sealed add-on & award commission) into your spendable Admin Wallet balance. GST pass-through is excluded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.warningBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Unsettled Fees", style = MaterialTheme.typography.labelMedium, color = semantic.warning)
                        Text(WalletReportExporter.formatInr(unsettledFeesInr), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = semantic.warning)
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(9) },
                    label = { Text("Amount to Settle (INR)") },
                    prefix = { Text("₹ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        AdminWalletFeeCategory.ALL_PLATFORM_FEES to "All Fees",
                        AdminWalletFeeCategory.POSTING_FEE to "Posting",
                        AdminWalletFeeCategory.BID_FEE to "Bids",
                        AdminWalletFeeCategory.AWARD_COMMISSION to "Comm."
                    ).forEach { (cat, lbl) ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(lbl) }
                        )
                    }
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(240) },
                    label = { Text("Settlement Note (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedAmount, category, noteText.ifBlank { null }) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.gold, contentColor = Color.Black),
                modifier = Modifier.testTag("admin_wallet_settle_fees_confirm")
            ) {
                Text("Settle Fees")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun AdminCompleteWalletEntryDialog(
    entry: AdminWalletEntry,
    onConfirm: (newStatus: AdminWalletStatus, utr: String?, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var utrText by remember(entry.id) { mutableStateOf(entry.referenceUtr.orEmpty()) }
    var noteText by remember(entry.id) { mutableStateOf(entry.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Pending Entry", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${entry.resolvedType.label} • ${WalletReportExporter.formatInr(entry.amountInr)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                entry.bankAccountLabel?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = utrText,
                    onValueChange = { utrText = it.take(60) },
                    label = { Text("Bank UTR / Reference Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(240) },
                    label = { Text("Note") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(AdminWalletStatus.COMPLETED, utrText.ifBlank { null }, noteText.ifBlank { null }) },
                colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White)
            ) {
                Text("Mark Completed")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { onConfirm(AdminWalletStatus.CANCELLED, utrText.ifBlank { null }, noteText.ifBlank { "Cancelled by Admin" }) },
                    colors = ButtonDefaults.textButtonColors(contentColor = semantic.error)
                ) {
                    Text("Cancel Entry")
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
