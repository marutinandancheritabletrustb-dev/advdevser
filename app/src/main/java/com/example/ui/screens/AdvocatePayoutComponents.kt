package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Print
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ProDocumentPrintEngine
import com.example.core.SecurityEngine
import com.example.data.AdvocateWalletSummary
import com.example.data.PAYOUT_CLEARING_DAYS
import com.example.data.PAYOUT_MIN_AMOUNT_INR
import com.example.data.PayoutMethod
import com.example.data.PayoutMethodType
import com.example.data.PayoutWithdrawal
import com.example.data.WithdrawalStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTimestamp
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
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatClearingCountdown(remainingMillis: Long): String {
    if (remainingMillis <= 0L) return "Cleared"
    val totalMinutes = remainingMillis / 60_000L
    val days = totalMinutes / (60L * 24L)
    val hours = (totalMinutes % (60L * 24L)) / 60L
    val mins = totalMinutes % 60L
    return when {
        days > 0L -> "${days}d ${hours}h left"
        hours > 0L -> "${hours}h ${mins}m left"
        else -> "${mins.coerceAtLeast(1L)}m left"
    }
}

fun formatUnlockDate(epochMillis: Long): String {
    return runCatching {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(epochMillis))
    }.getOrDefault("In $PAYOUT_CLEARING_DAYS days")
}

@Composable
fun AdvocateWalletHeroCard(
    wallet: AdvocateWalletSummary,
    payoutMethods: List<PayoutMethod>,
    onClickWithdraw: () -> Unit,
    onClickManageAccounts: () -> Unit
) {
    var showClearingDetails by remember { mutableStateOf(false) }
    val pendingItems = wallet.clearingItems.filter { !it.cleared }
    val canWithdrawNow = wallet.availableToWithdrawInr >= PAYOUT_MIN_AMOUNT_INR && payoutMethods.isNotEmpty()

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = NavyPrimary),
        border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(NavyElevated, NavyPrimary, NavyDark)))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = GoldAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Advocate Payout Wallet",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "3-Day Clearing • Min ₹$PAYOUT_MIN_AMOUNT_INR • ₹0 Commission (BCI Safe)",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldBright
                        )
                    }
                }
            }

            // Primary Available to Withdraw Highlight
            Surface(
                color = Color.White.copy(alpha = 0.11f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, EscrowEmerald.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "AVAILABLE TO WITHDRAW (CLEARED)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9AF0C2),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "₹${wallet.availableToWithdrawInr}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onClickWithdraw,
                            enabled = canWithdrawNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EscrowEmerald,
                                contentColor = Color.White,
                                disabledContainerColor = Color.White.copy(alpha = 0.18f),
                                disabledContentColor = Color.White.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("advocate_withdraw_funds_button")
                        ) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Withdraw Now", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onClickManageAccounts,
                            border = BorderStroke(1.dp, GoldAccent),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("advocate_manage_bank_upi_button")
                        ) {
                            Text(
                                text = if (payoutMethods.isEmpty()) "+ Bank/UPI" else "Bank/UPI (${payoutMethods.size})",
                                color = GoldBright
                            )
                        }
                    }
                    if (!canWithdrawNow) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when {
                                payoutMethods.isEmpty() -> "Add your Bank Account (IFSC) or UPI ID first to enable withdrawals."
                                wallet.pendingClearingInr > 0L -> "₹${wallet.pendingClearingInr} is in the 3-day clearing safety hold. Minimum ₹$PAYOUT_MIN_AMOUNT_INR cleared required."
                                else -> "Minimum cleared balance of ₹$PAYOUT_MIN_AMOUNT_INR is required to request payout."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // 3 Secondary Freelancing Buckets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WalletMiniBucket(
                    label = "3-Day Clearing",
                    value = "₹${wallet.pendingClearingInr}",
                    accent = GoldBright,
                    modifier = Modifier.weight(1f)
                )
                WalletMiniBucket(
                    label = "Processing",
                    value = "₹${wallet.inProcessingPayoutInr}",
                    accent = Color(0xFF93C5FD),
                    modifier = Modifier.weight(1f)
                )
                WalletMiniBucket(
                    label = "Withdrawn",
                    value = "₹${wallet.totalWithdrawnInr}",
                    accent = Color(0xFF9AF0C2),
                    modifier = Modifier.weight(1f)
                )
            }

            // Expandable 3-Day Clearing Countdown Schedule
            if (pendingItems.isNotEmpty()) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClearingDetails = !showClearingDetails }
                        .testTag("toggle_clearing_schedule_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.HourglassBottom, contentDescription = null, tint = GoldBright, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${pendingItems.size} Released Payment(s) in 3-Day Clearing",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = if (showClearingDetails) "Hide" else "Schedule",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldBright
                            )
                        }
                        AnimatedVisibility(visible = showClearingDetails) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                                pendingItems.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.payment.invoiceNumber} • ₹${item.netInr}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Unlocks ${formatUnlockDate(item.unlockAtMillis)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.75f)
                                            )
                                        }
                                        Surface(
                                            color = WarningAmber.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = formatClearingCountdown(item.remainingMillis),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = GoldBright,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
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
private fun WalletMiniBucket(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PayoutMethodCard(
    method: PayoutMethod,
    onSetDefault: () -> Unit,
    onDelete: () -> Unit
) {
    val isUpi = PayoutMethodType.fromWire(method.methodType) == PayoutMethodType.UPI
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (method.defaultMethod) 1.5.dp else 1.dp,
            color = if (method.defaultMethod) EscrowEmerald else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isUpi) Icons.Filled.QrCode2 else Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = if (isUpi) IntegrityTeal else NavyPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = method.destinationLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${method.accountHolderName} • ${if (isUpi) "UPI ID" else (method.accountType ?: "SAVINGS")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (method.defaultMethod) {
                    Surface(color = EscrowEmeraldBg, shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = EscrowEmerald, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Default", style = MaterialTheme.typography.labelSmall, color = EscrowEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (!isUpi && !method.accountNumberMasked.isNullOrBlank()) {
                Text(
                    text = "A/C: ${method.accountNumberMasked}  |  IFSC: ${method.ifscCode.orEmpty()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (method.verifiedByAdmin) "Admin Verified" else "Format Verified • Private Vault",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (method.verifiedByAdmin) EscrowEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!method.defaultMethod) {
                        TextButton(
                            onClick = onSetDefault,
                            modifier = Modifier.testTag("set_default_payout_${method.id}")
                        ) {
                            Text("Set Default")
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_payout_${method.id}")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove payout method", tint = ErrorCrimson)
                    }
                }
            }
        }
    }
}

@Composable
fun WithdrawalHistoryCard(
    withdrawal: PayoutWithdrawal,
    onCancelRequest: () -> Unit,
    onViewReceipt: () -> Unit
) {
    val status = WithdrawalStatus.fromWire(withdrawal.status)
    val (bg, fg) = when (status) {
        WithdrawalStatus.SETTLED -> EscrowEmeraldBg to EscrowEmerald
        WithdrawalStatus.PROCESSING -> InfoBlueBg to InfoBlue
        WithdrawalStatus.REQUESTED -> WarningAmberBg to WarningAmber
        WithdrawalStatus.REJECTED -> ErrorCrimsonBg to ErrorCrimson
        WithdrawalStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val hashValid = remember(withdrawal) { withdrawal.verifyLedgerIntegrity() }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "₹${withdrawal.netPayoutInr}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "To: ${withdrawal.destinationLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
                Surface(color = bg, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 3-Step Visual Progress Tracker (for non-cancelled/non-rejected)
            if (status != WithdrawalStatus.REJECTED && status != WithdrawalStatus.CANCELLED) {
                val stepIndex = when (status) {
                    WithdrawalStatus.REQUESTED -> 1
                    WithdrawalStatus.PROCESSING -> 2
                    WithdrawalStatus.SETTLED -> 3
                    else -> 0
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PayoutStepPill("1. Requested", stepIndex >= 1, Modifier.weight(1f))
                    PayoutStepPill("2. Processing", stepIndex >= 2, Modifier.weight(1f))
                    PayoutStepPill("3. Settled", stepIndex >= 3, Modifier.weight(1f))
                }
            }

            if (!withdrawal.utrNumber.isNullOrBlank()) {
                Surface(color = EscrowEmeraldBg.copy(alpha = 0.7f), shape = RoundedCornerShape(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EscrowEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "UTR Ref: ${withdrawal.utrNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = EscrowEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!withdrawal.rejectionReason.isNullOrBlank()) {
                Surface(color = ErrorCrimsonBg.copy(alpha = 0.7f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "Rejected: ${withdrawal.rejectionReason} (Balance restored to Available Wallet)",
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCrimson,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Requested ${formatShortDate(withdrawal.requestedAt)} • Fee ₹0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = if (hashValid) IntegrityTealBg else GoldContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (hashValid) "SHA-256 ✓" else "SEALED",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = if (hashValid) IntegrityTeal else OnGoldContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewReceipt,
                    modifier = Modifier.weight(1f).testTag("view_payout_receipt_${withdrawal.id}")
                ) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Payout Receipt")
                }
                if (status == WithdrawalStatus.REQUESTED) {
                    OutlinedButton(
                        onClick = onCancelRequest,
                        border = BorderStroke(1.dp, ErrorCrimson),
                        modifier = Modifier.testTag("cancel_payout_${withdrawal.id}")
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", color = ErrorCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun PayoutStepPill(label: String, active: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = if (active) EscrowEmeraldBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) EscrowEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun AddPayoutMethodDialog(
    defaultHolderName: String,
    isFirstMethod: Boolean,
    onAddBank: (holder: String, bankName: String, accountNumber: String, ifsc: String, accountType: String, setDefault: Boolean) -> Unit,
    onAddUpi: (holder: String, upiId: String, setDefault: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(PayoutMethodType.BANK_ACCOUNT) }
    var holderName by remember { mutableStateOf(defaultHolderName) }
    var bankName by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var confirmAccountNumber by remember { mutableStateOf("") }
    var ifscCode by remember { mutableStateOf("") }
    var accountType by remember { mutableStateOf("SAVINGS") }
    var upiId by remember { mutableStateOf("") }
    var setAsDefault by remember { mutableStateOf(isFirstMethod) }

    val cleanIfsc = ifscCode.trim().uppercase()
    val ifscValid = Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(cleanIfsc)
    val cleanAcc = accountNumber.filter { it.isDigit() }
    val accValid = cleanAcc.length in 9..18 && cleanAcc == confirmAccountNumber.filter { it.isDigit() }
    val cleanUpi = upiId.trim()
    val upiValid = Regex("^[a-zA-Z0-9._-]{2,}@[a-zA-Z0-9.-]{2,}$").matches(cleanUpi) &&
        !cleanUpi.contains("..") &&
        !cleanUpi.endsWith(".") &&
        !cleanUpi.endsWith("-")

    val formValid = holderName.trim().length >= 2 && when (selectedType) {
        PayoutMethodType.BANK_ACCOUNT -> bankName.trim().length >= 2 && accValid && ifscValid
        PayoutMethodType.UPI -> upiValid
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Bank Account or UPI ID", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == PayoutMethodType.BANK_ACCOUNT,
                        onClick = { selectedType = PayoutMethodType.BANK_ACCOUNT },
                        label = { Text("Bank (IFSC)") },
                        modifier = Modifier.testTag("payout_type_bank_chip")
                    )
                    FilterChip(
                        selected = selectedType == PayoutMethodType.UPI,
                        onClick = { selectedType = PayoutMethodType.UPI },
                        label = { Text("UPI ID") },
                        modifier = Modifier.testTag("payout_type_upi_chip")
                    )
                }

                OutlinedTextField(
                    value = holderName,
                    onValueChange = { holderName = it },
                    label = { Text("Account Holder Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payout_holder_name_input")
                )

                if (selectedType == PayoutMethodType.BANK_ACCOUNT) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank Name (e.g., HDFC Bank, SBI) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payout_bank_name_input")
                    )
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it.filter { ch -> ch.isDigit() }.take(18) },
                        label = { Text("Account Number (9–18 digits) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payout_acc_number_input")
                    )
                    OutlinedTextField(
                        value = confirmAccountNumber,
                        onValueChange = { confirmAccountNumber = it.filter { ch -> ch.isDigit() }.take(18) },
                        label = { Text("Confirm Account Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = confirmAccountNumber.isNotEmpty() && !accValid,
                        supportingText = {
                            if (confirmAccountNumber.isNotEmpty() && !accValid) {
                                Text("Account numbers must match (9–18 digits).")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payout_confirm_acc_input")
                    )
                    OutlinedTextField(
                        value = ifscCode,
                        onValueChange = { ifscCode = it.uppercase().take(11) },
                        label = { Text("IFSC Code (11 chars, e.g., HDFC0001234) *") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        isError = ifscCode.isNotEmpty() && !ifscValid,
                        supportingText = {
                            if (ifscCode.isNotEmpty() && !ifscValid) {
                                Text("Format: 4 letters + 0 + 6 alphanumeric characters.")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payout_ifsc_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = accountType == "SAVINGS",
                            onClick = { accountType = "SAVINGS" },
                            label = { Text("Savings") }
                        )
                        FilterChip(
                            selected = accountType == "CURRENT",
                            onClick = { accountType = "CURRENT" },
                            label = { Text("Current") }
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it.trim() },
                        label = { Text("UPI ID (e.g., advmeera@okicici) *") },
                        isError = upiId.isNotEmpty() && !upiValid,
                        supportingText = {
                            if (upiId.isNotEmpty() && !upiValid) {
                                Text("Enter a valid UPI VPA such as yourname@okhdfcbank.")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payout_upi_id_input")
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = setAsDefault, onCheckedChange = { setAsDefault = it })
                    Text("Set as default withdrawal destination", style = MaterialTheme.typography.bodySmall)
                }

                Text(
                    text = "Privacy: Stored securely in your private vault (only last 4 digits shown). Never visible to Clients or other Advocates.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedType == PayoutMethodType.BANK_ACCOUNT) {
                        onAddBank(holderName, bankName, cleanAcc, cleanIfsc, accountType, setAsDefault)
                    } else {
                        onAddUpi(holderName, upiId, setAsDefault)
                    }
                    onDismiss()
                },
                enabled = formValid,
                modifier = Modifier.testTag("save_payout_method_confirm_button")
            ) {
                Text("Save Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RequestWithdrawalDialog(
    availableBalanceInr: Long,
    payoutMethods: List<PayoutMethod>,
    onConfirmWithdrawal: (method: PayoutMethod, amountInr: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMethodId by remember(payoutMethods) {
        mutableStateOf(payoutMethods.firstOrNull { it.defaultMethod }?.id ?: payoutMethods.firstOrNull()?.id.orEmpty())
    }
    var amountInput by remember(availableBalanceInr) {
        mutableStateOf(availableBalanceInr.coerceAtLeast(PAYOUT_MIN_AMOUNT_INR).toString())
    }

    val amount = amountInput.toLongOrNull() ?: 0L
    val selectedMethod = payoutMethods.firstOrNull { it.id == selectedMethodId }
    val validAmount = amount in PAYOUT_MIN_AMOUNT_INR..availableBalanceInr

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw Net Released Money", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(color = EscrowEmeraldBg, shape = RoundedCornerShape(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Available to Withdraw", style = MaterialTheme.typography.labelMedium, color = EscrowEmerald)
                        Text("₹$availableBalanceInr", style = MaterialTheme.typography.titleSmall, color = EscrowEmerald, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter { ch -> ch.isDigit() }.take(8) },
                    label = { Text("Withdrawal Amount (INR) *") },
                    prefix = { Text("₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = amountInput.isNotEmpty() && !validAmount,
                    supportingText = {
                        if (amount < PAYOUT_MIN_AMOUNT_INR) {
                            Text("Minimum withdrawal is ₹$PAYOUT_MIN_AMOUNT_INR.")
                        } else if (amount > availableBalanceInr) {
                            Text("Cannot exceed your cleared balance of ₹$availableBalanceInr.")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdrawal_amount_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (availableBalanceInr >= PAYOUT_MIN_AMOUNT_INR) {
                        FilterChip(
                            selected = amount == PAYOUT_MIN_AMOUNT_INR,
                            onClick = { amountInput = PAYOUT_MIN_AMOUNT_INR.toString() },
                            label = { Text("₹$PAYOUT_MIN_AMOUNT_INR") }
                        )
                    }
                    val half = (availableBalanceInr / 2L).coerceAtLeast(PAYOUT_MIN_AMOUNT_INR)
                    if (half < availableBalanceInr) {
                        FilterChip(
                            selected = amount == half,
                            onClick = { amountInput = half.toString() },
                            label = { Text("50%") }
                        )
                    }
                    FilterChip(
                        selected = amount == availableBalanceInr,
                        onClick = { amountInput = availableBalanceInr.toString() },
                        label = { Text("Max (₹$availableBalanceInr)") }
                    )
                }

                Text("Select Payout Destination", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                payoutMethods.forEach { method ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMethodId = method.id }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedMethodId == method.id,
                            onClick = { selectedMethodId = method.id }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(method.destinationLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(method.accountHolderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PayoutSummaryRow("Requested Amount", "₹$amount")
                        PayoutSummaryRow("Platform Fee (BCI Rule 36)", "₹0 (0% Commission)")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        PayoutSummaryRow("Net Bank / UPI Transfer", "₹$amount", bold = true)
                        Text(
                            text = "Sandbox Settlement: Super Admin reviews & marks Settled with Bank/UPI UTR (typical 1–2 business days; IMPS/UPI same day).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedMethod != null && validAmount) {
                        onConfirmWithdrawal(selectedMethod, amount)
                        onDismiss()
                    }
                },
                enabled = selectedMethod != null && validAmount,
                colors = ButtonDefaults.buttonColors(containerColor = EscrowEmerald),
                modifier = Modifier.testTag("confirm_request_withdrawal_button")
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Verify PIN & Withdraw")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PayoutSummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
fun PayoutReceiptDialog(
    withdrawal: PayoutWithdrawal,
    onDismiss: () -> Unit
) {
    val hashValid = remember(withdrawal) { withdrawal.verifyLedgerIntegrity() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = EscrowEmerald)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Payout Advice Receipt", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(color = WarningAmberBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = if (withdrawal.sandboxMode) "SANDBOX PAYOUT ADVICE — TEST MODE (₹0 REAL MONEY MOVED)" else "VERIFIED PAYOUT ADVICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                PayoutSummaryRow("Payout ID", withdrawal.id)
                PayoutSummaryRow("Advocate", withdrawal.advocateName)
                PayoutSummaryRow("Account Holder", withdrawal.accountHolderName)
                PayoutSummaryRow("Destination", withdrawal.destinationLabel)
                PayoutSummaryRow("Status", WithdrawalStatus.fromWire(withdrawal.status).label, bold = true)
                HorizontalDivider()
                PayoutSummaryRow("Gross Withdrawal", "₹${withdrawal.amountInr}")
                PayoutSummaryRow("Platform Commission", "₹0 (BCI Rule 36 Safe)")
                PayoutSummaryRow("Net Payout Transferred", "₹${withdrawal.netPayoutInr}", bold = true)
                HorizontalDivider()
                if (!withdrawal.utrNumber.isNullOrBlank()) {
                    PayoutSummaryRow("Bank / UPI UTR Ref", withdrawal.utrNumber, bold = true)
                }
                PayoutSummaryRow("Requested At", formatTimestamp(withdrawal.requestedAt))
                withdrawal.settledAt?.let { PayoutSummaryRow("Settled At", formatTimestamp(it)) }
                if (!withdrawal.adminNote.isNullOrBlank()) {
                    Text("Admin Note: ${withdrawal.adminNote}", style = MaterialTheme.typography.bodySmall)
                }
                if (!withdrawal.rejectionReason.isNullOrBlank()) {
                    Text("Rejection Reason: ${withdrawal.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = ErrorCrimson)
                }
                Surface(
                    color = if (hashValid) IntegrityTealBg else GoldContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (hashValid) "SHA-256 Ledger Seal Verified ✓" else "SHA-256 Ledger Seal Recorded",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hashValid) IntegrityTeal else OnGoldContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = SecurityEngine.shortHash(withdrawal.ledgerHash),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            val ctx = LocalContext.current
            Button(
                onClick = {
                    ProDocumentPrintEngine.printPayoutAdvice(
                        context = ctx,
                        withdrawal = withdrawal
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = Color.White),
                modifier = Modifier.testTag("payout_receipt_print_pdf_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Print / Save PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
