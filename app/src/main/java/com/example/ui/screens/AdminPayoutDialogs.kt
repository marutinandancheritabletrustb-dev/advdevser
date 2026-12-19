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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AdminPayoutsHelper
import com.example.data.PayoutWithdrawal
import com.example.ui.components.AppDesignTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

@Composable
internal fun AdminSettlePayoutDialog(
    withdrawal: PayoutWithdrawal,
    allWithdrawals: List<PayoutWithdrawal>,
    onCopy: (label: String, value: String) -> Unit,
    onConfirm: (utr: String, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    // Keyed strictly by withdrawal.id so stale UTR/notes never leak across payouts
    var utrText by remember(withdrawal.id) { mutableStateOf(AdminPayoutsHelper.generateSandboxUtr()) }
    var noteText by remember(withdrawal.id) { mutableStateOf("Settled via Sandbox Bank/UPI transfer (₹0 fee).") }
    val validation = remember(utrText, allWithdrawals, withdrawal.id) {
        AdminPayoutsHelper.validateUtr(utrText, allWithdrawals, withdrawal.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = semantic.success
            )
        },
        title = {
            Text(
                text = "Settle Payout • ${AdminPayoutsHelper.formatInr(withdrawal.amountInr)}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(0.8.dp, semantic.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = withdrawal.advocateName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Holder: ${withdrawal.accountHolderName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = withdrawal.destinationLabel,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onCopy("Destination", withdrawal.destinationLabel) },
                                modifier = Modifier.testTag("admin_settle_copy_dest_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy destination",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        val secondaryCode = withdrawal.ifscCode?.takeIf { it.isNotBlank() }?.let { "IFSC" to it }
                            ?: withdrawal.upiId?.takeIf { it.isNotBlank() }?.let { "UPI ID" to it }
                        if (secondaryCode != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${secondaryCode.first}: ${secondaryCode.second}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onCopy(secondaryCode.first, secondaryCode.second) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy ${secondaryCode.first}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = utrText,
                    onValueChange = { utrText = AdminPayoutsHelper.normalizeUtrInput(it) },
                    label = { Text("Bank / UPI UTR Reference *") },
                    singleLine = true,
                    isError = !validation.isValid,
                    supportingText = {
                        Text(
                            text = validation.errorMessage ?: "4–40 alphanumeric chars (no spaces). Sent to Advocate receipt.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_settle_utr_input")
                )

                if (validation.duplicateWarning != null) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.warningBg,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = semantic.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = validation.duplicateWarning,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                TextButton(
                    onClick = { utrText = AdminPayoutsHelper.generateSandboxUtr() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_generate_sandbox_utr_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate New Sandbox UTR")
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(200) },
                    label = { Text("Settlement Note (Optional)") },
                    supportingText = {
                        Text("${noteText.length}/200", style = MaterialTheme.typography.labelSmall)
                    },
                    minLines = 2,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = validation.isValid,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.success, contentColor = Color.White),
                onClick = { onConfirm(utrText.trim(), noteText.trim().ifBlank { null }) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("admin_confirm_settle_btn")
            ) {
                Text("Confirm Settled", fontWeight = FontWeight.Bold)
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
internal fun AdminRejectPayoutDialog(
    withdrawal: PayoutWithdrawal,
    onConfirm: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var reasonText by remember(withdrawal.id) { mutableStateOf("") }
    var touched by remember(withdrawal.id) { mutableStateOf(false) }
    val errorMsg = remember(reasonText) { AdminPayoutsHelper.validateRejectionReason(reasonText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        icon = {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = semantic.error
            )
        },
        title = {
            Text(
                text = "Reject Payout • ${AdminPayoutsHelper.formatInr(withdrawal.amountInr)}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.errorBg,
                    border = BorderStroke(0.8.dp, semantic.error.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Rejecting immediately restores ${AdminPayoutsHelper.formatInr(withdrawal.amountInr)} back to ${withdrawal.advocateName}'s Available to Withdraw balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.error,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = "Quick Reason Presets",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminPayoutsHelper.quickRejectionReasons.forEach { preset ->
                        AssistChip(
                            onClick = {
                                reasonText = preset
                                touched = true
                            },
                            label = { Text(preset.take(28), maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = {
                        reasonText = it.take(240)
                        touched = true
                    },
                    label = { Text("Rejection Reason (min 5 chars) *") },
                    placeholder = { Text("e.g., Bank IFSC mismatch / holder name differs") },
                    isError = touched && errorMsg != null,
                    supportingText = {
                        Text(
                            text = if (touched && errorMsg != null) errorMsg else "${reasonText.length}/240 characters",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = errorMsg == null,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                onClick = { onConfirm(reasonText.trim()) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("admin_confirm_reject_btn")
            ) {
                Text("Reject & Restore", fontWeight = FontWeight.Bold)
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
internal fun AdminIntegrityDetailsDialog(
    withdrawal: PayoutWithdrawal,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val hashValid = remember(withdrawal) { withdrawal.verifyLedgerIntegrity() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = if (hashValid) semantic.teal else semantic.error
            )
        },
        title = {
            Text(
                text = if (hashValid) "SHA-256 Seal Verified" else "Ledger Integrity Alert",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (hashValid) {
                        "This payout record's cryptographic SHA-256 chain matches its exact amount, status, UTR, and actor."
                    } else {
                        "Hash mismatch or missing seal detected. Review audit logs and verify payout details before settling."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hashValid) MaterialTheme.colorScheme.onSurfaceVariant else semantic.error
                )
                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))
                Text("ID: ${withdrawal.id.ifBlank { "—" }}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
                Text("Status: ${withdrawal.status}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
                Text("Actor UID: ${withdrawal.lastActorUid ?: "Missing"}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
                Text("Hash: ${withdrawal.ledgerHash?.take(28)?.plus("…") ?: "Missing"}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
                Text("Prev: ${withdrawal.previousLedgerHash?.take(28)?.plus("…") ?: "GENESIS"}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) { Text("Close") }
        }
    )
}
