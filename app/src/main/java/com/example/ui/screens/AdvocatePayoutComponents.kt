package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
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
import com.example.data.PayoutVerificationStatus
import com.example.data.PayoutWithdrawal
import com.example.data.UserRole
import com.example.data.WithdrawalStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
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
    val semantic = MaterialTheme.appColors
    var showClearingDetails by remember { mutableStateOf(false) }
    val pendingItems = wallet.clearingItems.filter { !it.cleared }
    val canWithdrawNow = wallet.availableToWithdrawInr >= PAYOUT_MIN_AMOUNT_INR && payoutMethods.isNotEmpty()

    PremiumHeroCard(goldBorderAlpha = 0.65f, contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = semantic.goldBright)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Advocate Payout Wallet",
                            style = MaterialTheme.typography.titleMedium,
                            color = semantic.onHero,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "3-Day Clearing • Min ₹$PAYOUT_MIN_AMOUNT_INR • ₹0 Commission (BCI Safe)",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.goldBright
                        )
                    }
                }
            }

            // Primary Available to Withdraw Highlight
            Surface(
                color = semantic.onHero.copy(alpha = 0.11f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, semantic.escrow.copy(alpha = 0.6f)),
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
                        color = semantic.onHero,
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
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.escrow,
                                contentColor = Color.White,
                                disabledContainerColor = semantic.onHero.copy(alpha = 0.18f),
                                disabledContentColor = semantic.onHero.copy(alpha = 0.6f)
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
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.goldBright),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("advocate_manage_bank_upi_button")
                        ) {
                            Text(
                                text = if (payoutMethods.isEmpty()) "+ Bank/UPI" else "Bank/UPI (${payoutMethods.size})",
                                color = semantic.goldBright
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
                            color = semantic.onHeroMuted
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
                    accent = semantic.goldBright,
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
                    color = semantic.onHero.copy(alpha = 0.08f),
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
                                Icon(Icons.Filled.HourglassBottom, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${pendingItems.size} Released Payment(s) in 3-Day Clearing",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = if (showClearingDetails) "Hide" else "Schedule",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.goldBright
                            )
                        }
                        AnimatedVisibility(visible = showClearingDetails) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(color = semantic.onHero.copy(alpha = 0.15f))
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
                                                color = semantic.onHero
                                            )
                                            Text(
                                                text = "Unlocks ${formatUnlockDate(item.unlockAtMillis)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.onHeroMuted
                                            )
                                        }
                                        Surface(
                                            color = semantic.gold.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = formatClearingCountdown(item.remainingMillis),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.goldBright,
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
internal fun WalletMiniBucket(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Surface(
        color = semantic.onHero.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun RolePaymentMethodsHeroCard(
    role: UserRole,
    payoutMethods: List<PayoutMethod>,
    onClickAdd: () -> Unit,
    titleOverride: String? = null,
    subtitleOverride: String? = null
) {
    val semantic = MaterialTheme.appColors
    val verifiedCount = payoutMethods.count { it.resolvedVerificationStatus == PayoutVerificationStatus.VERIFIED }
    val pendingCount = payoutMethods.count { it.resolvedVerificationStatus == PayoutVerificationStatus.PENDING }
    val defaultMethod = payoutMethods.firstOrNull { it.defaultMethod } ?: payoutMethods.firstOrNull()
    val title = titleOverride ?: when (role) {
        UserRole.CLIENT -> "Payment & Refund Vault"
        UserRole.AGENT -> "Agency Bank & UPI Vault"
        else -> "Bank & UPI Vault"
    }
    val subtitle = subtitleOverride ?: when (role) {
        UserRole.CLIENT -> "Saved UPI / Bank for Escrow Funding & Instant Refunds"
        UserRole.AGENT -> "Verified Bank / UPI for Agency Settlements & Refunds"
        else -> "Masked storage • SHA-256 tamper-evident seal"
    }

    PremiumHeroCard(goldBorderAlpha = 0.65f, contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.goldBright)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = semantic.onHero, fontWeight = FontWeight.Bold)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WalletMiniBucket(
                    label = "Linked",
                    value = "${payoutMethods.size}",
                    accent = semantic.onHero,
                    modifier = Modifier.weight(1f)
                )
                WalletMiniBucket(
                    label = "Verified",
                    value = "$verifiedCount",
                    accent = Color(0xFF9AF0C2),
                    modifier = Modifier.weight(1f)
                )
                WalletMiniBucket(
                    label = "Pending",
                    value = "$pendingCount",
                    accent = semantic.goldBright,
                    modifier = Modifier.weight(1f)
                )
            }
            if (defaultMethod != null) {
                Surface(
                    color = semantic.onHero.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Default: ${defaultMethod.destinationLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.onHero,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Button(
                onClick = onClickAdd,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("role_vault_add_bank_upi_btn")
            ) {
                Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add Bank Account (IFSC) or UPI ID", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PayoutMethodCard(
    method: PayoutMethod,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val isUpi = PayoutMethodType.fromWire(method.methodType) == PayoutMethodType.UPI
    val vStatus = method.resolvedVerificationStatus
    val sealOk = remember(method) { method.hasValidSecuritySeal() }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    PremiumSurfaceCard(
        accentBorder = when {
            !sealOk -> semantic.error
            vStatus == PayoutVerificationStatus.REJECTED -> semantic.error.copy(alpha = 0.7f)
            method.defaultMethod -> semantic.escrow
            else -> null
        },
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isUpi) Icons.Filled.QrCode2 else Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = if (isUpi) semantic.teal else MaterialTheme.colorScheme.primary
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
                    PremiumStatusPill(
                        label = "Default",
                        foreground = semantic.escrow,
                        background = semantic.escrowBg,
                        icon = Icons.Filled.Star
                    )
                }
            }

            if (!isUpi && !method.accountNumberMasked.isNullOrBlank()) {
                Text(
                    text = "A/C: ${method.accountNumberMasked}  |  IFSC: ${method.ifscCode.orEmpty()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Verification status & SHA-256 vault integrity pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (vStatus) {
                    PayoutVerificationStatus.VERIFIED -> PremiumStatusPill(
                        label = "Admin Verified",
                        foreground = semantic.escrow,
                        background = semantic.escrowBg,
                        icon = Icons.Filled.Verified
                    )
                    PayoutVerificationStatus.PENDING -> PremiumStatusPill(
                        label = "Pending Review",
                        foreground = semantic.warning,
                        background = semantic.warningBg,
                        icon = Icons.Filled.HourglassBottom
                    )
                    PayoutVerificationStatus.REJECTED -> PremiumStatusPill(
                        label = "Rejected",
                        foreground = semantic.error,
                        background = semantic.errorBg,
                        icon = Icons.Filled.Warning
                    )
                }
                Surface(
                    color = if (sealOk) semantic.tealBg else semantic.errorBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (sealOk) "SHA-256 ✓" else "SEAL ALERT",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = if (sealOk) semantic.teal else semantic.error,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            if (vStatus == PayoutVerificationStatus.REJECTED && !method.rejectionReason.isNullOrBlank()) {
                Surface(
                    color = semantic.errorBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Reason: ${method.rejectionReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.error,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("resubmit_payout_${method.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = semantic.error)
                            Spacer(Modifier.width(4.dp))
                            Text("Edit & Resubmit", color = semantic.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!method.defaultMethod) {
                    TextButton(
                        onClick = onSetDefault,
                        modifier = Modifier.testTag("set_default_payout_${method.id}")
                    ) {
                        Text("Set Default")
                    }
                } else {
                    Text(
                        text = "Primary Vault Method",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.escrow
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_payout_${method.id}")
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "Edit bank or UPI method",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_payout_${method.id}")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Remove bank or UPI method",
                            tint = semantic.error
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = semantic.error) },
            title = { Text("Remove Bank / UPI Method?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Are you sure you want to remove ${method.destinationLabel} from your secure vault? You cannot delete an account tied to an active withdrawal."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_payout_${method.id}")
                ) {
                    Text("Remove Securely")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun WithdrawalHistoryCard(
    withdrawal: PayoutWithdrawal,
    onCancelRequest: () -> Unit,
    onViewReceipt: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val status = WithdrawalStatus.fromWire(withdrawal.status)
    val (bg, fg) = when (status) {
        WithdrawalStatus.SETTLED -> semantic.escrowBg to semantic.escrow
        WithdrawalStatus.PROCESSING -> semantic.infoBg to semantic.info
        WithdrawalStatus.REQUESTED -> semantic.warningBg to semantic.warning
        WithdrawalStatus.REJECTED -> semantic.errorBg to semantic.error
        WithdrawalStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val hashValid = remember(withdrawal) { withdrawal.verifyLedgerIntegrity() }

    PremiumSurfaceCard(
        accentBorder = fg.copy(alpha = 0.35f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                PremiumStatusPill(
                    label = status.label,
                    foreground = fg,
                    background = bg
                )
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
                Surface(color = semantic.escrowBg.copy(alpha = 0.8f), shape = RoundedCornerShape(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "UTR Ref: ${withdrawal.utrNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = semantic.escrow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!withdrawal.rejectionReason.isNullOrBlank()) {
                Surface(color = semantic.errorBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "Rejected: ${withdrawal.rejectionReason} (Balance restored to Available Wallet)",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.error,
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
                    color = if (hashValid) semantic.tealBg else semantic.goldBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (hashValid) "SHA-256 ✓" else "SEALED",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = if (hashValid) semantic.teal else semantic.onGoldBg,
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
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.weight(1f).testTag("view_payout_receipt_${withdrawal.id}")
                ) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Payout Receipt")
                }
                if (status == WithdrawalStatus.REQUESTED) {
                    OutlinedButton(
                        onClick = onCancelRequest,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.error),
                        modifier = Modifier.testTag("cancel_payout_${withdrawal.id}")
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = null, tint = semantic.error, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", color = semantic.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun PayoutStepPill(label: String, active: Boolean, modifier: Modifier = Modifier) {
    val semantic = MaterialTheme.appColors
    Surface(
        color = if (active) semantic.escrowBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) semantic.escrow else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun AddPayoutMethodDialog(
    defaultHolderName: String,
    isFirstMethod: Boolean,
    editingMethod: PayoutMethod? = null,
    roleTitle: String = "Add Bank Account or UPI ID",
    purposeNote: String = "Stored securely in your private vault (only last 4 digits + SHA-256 fingerprint). Admin verifies before live payouts/refunds.",
    onAddBank: (holder: String, bankName: String, accountNumber: String, ifsc: String, accountType: String, setDefault: Boolean) -> Unit,
    onAddUpi: (holder: String, upiId: String, setDefault: Boolean) -> Unit,
    onUpdateBank: (existing: PayoutMethod, holder: String, bankName: String, accountNumber: String, ifsc: String, accountType: String, setDefault: Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdateUpi: (existing: PayoutMethod, holder: String, upiId: String, setDefault: Boolean) -> Unit = { _, _, _, _ -> },
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val isEditing = editingMethod != null
    var selectedType by remember(editingMethod?.id) {
        mutableStateOf(
            if (editingMethod != null) PayoutMethodType.fromWire(editingMethod.methodType)
            else PayoutMethodType.BANK_ACCOUNT
        )
    }
    var holderName by remember(editingMethod?.id) {
        mutableStateOf(editingMethod?.accountHolderName?.ifBlank { defaultHolderName } ?: defaultHolderName)
    }
    var bankName by remember(editingMethod?.id) { mutableStateOf(editingMethod?.bankName.orEmpty()) }
    var accountNumber by remember(editingMethod?.id) { mutableStateOf("") }
    var confirmAccountNumber by remember(editingMethod?.id) { mutableStateOf("") }
    var ifscCode by remember(editingMethod?.id) { mutableStateOf(editingMethod?.ifscCode.orEmpty()) }
    var accountType by remember(editingMethod?.id) { mutableStateOf(editingMethod?.accountType ?: "SAVINGS") }
    var upiId by remember(editingMethod?.id) { mutableStateOf(editingMethod?.upiId.orEmpty()) }
    var setAsDefault by remember(editingMethod?.id) { mutableStateOf(editingMethod?.defaultMethod ?: isFirstMethod) }

    val cleanIfsc = ifscCode.trim().uppercase()
    val ifscValid = Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(cleanIfsc)
    val cleanAcc = accountNumber.filter { it.isDigit() }
    val accValid = cleanAcc.length in 9..18 && cleanAcc == confirmAccountNumber.filter { it.isDigit() }
    val cleanUpi = upiId.trim()
    val upiValid = Regex("^[A-Za-z0-9._-]{2,64}@[A-Za-z]{2,32}$").matches(cleanUpi) &&
        !cleanUpi.contains("..") &&
        !cleanUpi.endsWith(".") &&
        !cleanUpi.endsWith("-")

    val formValid = holderName.trim().length >= 2 && when (selectedType) {
        PayoutMethodType.BANK_ACCOUNT -> bankName.trim().length >= 2 && accValid && ifscValid
        PayoutMethodType.UPI -> upiValid
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.gold) },
        title = {
            Text(
                if (isEditing) "Edit & Re-Verify Account" else roleTitle,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEditing) {
                    Surface(
                        color = semantic.warningBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Security Rule: Saving changes resets Admin verification to Pending until re-reviewed.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                } else {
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
                }

                OutlinedTextField(
                    value = holderName,
                    onValueChange = { holderName = it },
                    label = { Text("Account Holder Name *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("payout_holder_name_input")
                )

                if (selectedType == PayoutMethodType.BANK_ACCOUNT) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank Name (e.g., HDFC Bank, SBI) *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("payout_bank_name_input")
                    )
                    OutlinedTextField(
                        value = accountNumber,
                        onValueChange = { accountNumber = it.filter { ch -> ch.isDigit() }.take(18) },
                        label = {
                            Text(
                                if (isEditing && !editingMethod?.accountNumberLast4.isNullOrBlank()) {
                                    "Re-enter Account Number (prev •••• ${editingMethod?.accountNumberLast4}) *"
                                } else {
                                    "Account Number (9–18 digits) *"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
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
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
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
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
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
                        label = { Text("UPI ID (e.g., yourname@okicici) *") },
                        isError = upiId.isNotEmpty() && !upiValid,
                        supportingText = {
                            if (upiId.isNotEmpty() && !upiValid) {
                                Text("Enter a valid UPI VPA such as yourname@okhdfcbank.")
                            }
                        },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("payout_upi_id_input")
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = setAsDefault, onCheckedChange = { setAsDefault = it })
                    Text("Set as default Bank/UPI method", style = MaterialTheme.typography.bodySmall)
                }

                Text(
                    text = purposeNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (editingMethod != null) {
                        if (selectedType == PayoutMethodType.BANK_ACCOUNT) {
                            onUpdateBank(editingMethod, holderName, bankName, cleanAcc, cleanIfsc, accountType, setAsDefault)
                        } else {
                            onUpdateUpi(editingMethod, holderName, upiId, setAsDefault)
                        }
                    } else {
                        if (selectedType == PayoutMethodType.BANK_ACCOUNT) {
                            onAddBank(holderName, bankName, cleanAcc, cleanIfsc, accountType, setAsDefault)
                        } else {
                            onAddUpi(holderName, upiId, setAsDefault)
                        }
                    }
                    onDismiss()
                },
                enabled = formValid,
                modifier = Modifier.testTag("save_payout_method_confirm_button")
            ) {
                Text(if (isEditing) "Update & Re-Verify" else "Save Securely")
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
    val semantic = MaterialTheme.appColors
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
                Surface(color = semantic.escrowBg, shape = RoundedCornerShape(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Available to Withdraw", style = MaterialTheme.typography.labelMedium, color = semantic.escrow)
                        Text("₹$availableBalanceInr", style = MaterialTheme.typography.titleSmall, color = semantic.escrow, fontWeight = FontWeight.Bold)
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
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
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
                colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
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
    val semantic = MaterialTheme.appColors
    val hashValid = remember(withdrawal) { withdrawal.verifyLedgerIntegrity() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = semantic.escrow)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Payout Advice Receipt", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(color = semantic.goldBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = if (withdrawal.sandboxMode) "SANDBOX PAYOUT ADVICE — TEST MODE (₹0 REAL MONEY MOVED)" else "VERIFIED PAYOUT ADVICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onGoldBg,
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
                    Text("Rejection Reason: ${withdrawal.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = semantic.error)
                }
                Surface(
                    color = if (hashValid) semantic.tealBg else semantic.goldBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (hashValid) "SHA-256 Ledger Seal Verified ✓" else "SHA-256 Ledger Seal Recorded",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hashValid) semantic.teal else semantic.onGoldBg,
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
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
