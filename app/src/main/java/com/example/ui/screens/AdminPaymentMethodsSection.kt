package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.SecurityEngine
import com.example.data.PayoutMethod
import com.example.data.PayoutMethodType
import com.example.data.PayoutVerificationStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

enum class AdminMethodRoleFilter(val label: String) {
    ALL("All Roles"),
    ADVOCATE("Advocate"),
    CLIENT("Client"),
    AGENT("Agent")
}

enum class AdminMethodStatusFilter(val label: String) {
    PENDING("Pending"),
    VERIFIED("Verified"),
    REJECTED("Rejected"),
    ALL("All")
}

internal fun computeDuplicateFingerprints(methods: List<PayoutMethod>): Set<String> {
    val ownersByFingerprint = mutableMapOf<String, MutableSet<String>>()
    methods.forEach { method ->
        val fp = method.accountFingerprint?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return@forEach
        ownersByFingerprint.getOrPut(fp) { mutableSetOf() }.add(method.advocateId)
    }
    return ownersByFingerprint.filterValues { it.size > 1 }.keys
}

internal fun LazyListScope.adminBankUpiVerificationItems(
    payoutMethodsState: UiState<List<PayoutMethod>>,
    allMethods: List<PayoutMethod>,
    duplicateFingerprints: Set<String>,
    roleFilter: AdminMethodRoleFilter,
    onRoleFilterChange: (AdminMethodRoleFilter) -> Unit,
    statusFilter: AdminMethodStatusFilter,
    onStatusFilterChange: (AdminMethodStatusFilter) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    onVerify: (PayoutMethod) -> Unit,
    onRequestReject: (PayoutMethod) -> Unit,
    onRequestRevoke: (PayoutMethod) -> Unit,
    onRequestDelete: (PayoutMethod) -> Unit
) {
    val pendingCount = allMethods.count { it.resolvedVerificationStatus == PayoutVerificationStatus.PENDING }
    val verifiedCount = allMethods.count { it.resolvedVerificationStatus == PayoutVerificationStatus.VERIFIED }
    val rejectedCount = allMethods.count { it.resolvedVerificationStatus == PayoutVerificationStatus.REJECTED }
    val duplicateAlertCount = allMethods.count {
        val fp = it.accountFingerprint?.trim()?.lowercase()
        fp != null && fp in duplicateFingerprints
    }
    val sealAlertCount = allMethods.count { !it.hasValidSecuritySeal() }

    val q = searchQuery.trim().lowercase()
    val filtered = allMethods.filter { method ->
        val roleOk = roleFilter == AdminMethodRoleFilter.ALL || method.resolvedOwnerRole == roleFilter.name
        val statusOk = when (statusFilter) {
            AdminMethodStatusFilter.ALL -> true
            AdminMethodStatusFilter.PENDING -> method.resolvedVerificationStatus == PayoutVerificationStatus.PENDING
            AdminMethodStatusFilter.VERIFIED -> method.resolvedVerificationStatus == PayoutVerificationStatus.VERIFIED
            AdminMethodStatusFilter.REJECTED -> method.resolvedVerificationStatus == PayoutVerificationStatus.REJECTED
        }
        val queryOk = q.isBlank() ||
            method.ownerName.orEmpty().lowercase().contains(q) ||
            method.accountHolderName.lowercase().contains(q) ||
            method.bankName.orEmpty().lowercase().contains(q) ||
            method.ifscCode.orEmpty().lowercase().contains(q) ||
            method.upiId.orEmpty().lowercase().contains(q) ||
            method.accountNumberLast4.orEmpty().lowercase().contains(q) ||
            method.resolvedOwnerRole.lowercase().contains(q)
        roleOk && statusOk && queryOk
    }

    // 1. Summary Pills & Risk Alerts
    item(key = "bank_upi_kpi_card") {
        val semantic = MaterialTheme.appColors
        PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bank & UPI Verification Queue",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Cross-role Vault • Duplicate Fingerprint & SHA-256 Seal Monitor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminVerifyCountPill("Pending", pendingCount, semantic.warning, semantic.warningBg, Modifier.weight(1f))
                    AdminVerifyCountPill("Verified", verifiedCount, semantic.escrow, semantic.escrowBg, Modifier.weight(1f))
                    AdminVerifyCountPill("Rejected", rejectedCount, semantic.error, semantic.errorBg, Modifier.weight(1f))
                }
                if (duplicateAlertCount > 0 || sealAlertCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.errorBg,
                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.error, modifier = Modifier.size(18.dp))
                            Text(
                                text = buildString {
                                    if (duplicateAlertCount > 0) append("$duplicateAlertCount shared fingerprint account(s) across users. ")
                                    if (sealAlertCount > 0) append("$sealAlertCount SHA-256 seal mismatch alert(s).")
                                }.trim(),
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    // 2. Search + Status Filter + Role Filter
    item(key = "bank_upi_filters") {
        PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search owner, holder, bank, IFSC, UPI or last-4...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("admin_bank_upi_clear_search_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_bank_upi_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminMethodStatusFilter.entries.forEach { sf ->
                        val count = when (sf) {
                            AdminMethodStatusFilter.PENDING -> pendingCount
                            AdminMethodStatusFilter.VERIFIED -> verifiedCount
                            AdminMethodStatusFilter.REJECTED -> rejectedCount
                            AdminMethodStatusFilter.ALL -> allMethods.size
                        }
                        FilterChip(
                            selected = statusFilter == sf,
                            onClick = { onStatusFilterChange(sf) },
                            label = { Text("${sf.label} ($count)") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_bank_status_${sf.name.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminMethodRoleFilter.entries.forEach { rf ->
                        val count = if (rf == AdminMethodRoleFilter.ALL) {
                            allMethods.size
                        } else {
                            allMethods.count { it.resolvedOwnerRole == rf.name }
                        }
                        FilterChip(
                            selected = roleFilter == rf,
                            onClick = { onRoleFilterChange(rf) },
                            label = { Text("${rf.label} ($count)") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_bank_role_${rf.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }

    // 3. Method Cards List
    when (payoutMethodsState) {
        is UiState.Loading -> item(key = "bank_upi_loading") {
            PremiumShimmerLoadingList(itemCount = 3)
        }

        is UiState.Error -> item(key = "bank_upi_error") {
            EmptyStateCard(
                icon = Icons.Filled.Warning,
                title = "Bank & UPI vault unavailable",
                subtitle = payoutMethodsState.message.ifBlank { "Unable to load payment methods." },
                illustrationRes = R.drawable.img_empty_chambers_1797421712140
            )
        }

        is UiState.Success -> {
            if (filtered.isEmpty()) {
                val hasFilters = searchQuery.isNotBlank() ||
                    roleFilter != AdminMethodRoleFilter.ALL ||
                    statusFilter != AdminMethodStatusFilter.ALL
                item(key = "bank_upi_empty") {
                    EmptyStateCard(
                        icon = Icons.Filled.AccountBalance,
                        title = "No matching Bank / UPI accounts",
                        subtitle = if (hasFilters) {
                            "No accounts match the selected role, status, or search filter."
                        } else {
                            "When Advocates, Clients, or Agents add Bank (IFSC) or UPI IDs, they appear here for verification."
                        },
                        actionLabel = if (hasFilters) "Show All Accounts" else null,
                        onAction = if (hasFilters) {
                            {
                                onSearchQueryChange("")
                                onRoleFilterChange(AdminMethodRoleFilter.ALL)
                                onStatusFilterChange(AdminMethodStatusFilter.ALL)
                            }
                        } else null,
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }
            } else {
                itemsIndexed(
                    filtered,
                    key = { idx, method -> method.id.ifBlank { "pm_idx_$idx" } }
                ) { _, method ->
                    val fp = method.accountFingerprint?.trim()?.lowercase()
                    val isDuplicateAcrossUsers = fp != null && fp in duplicateFingerprints
                    AdminPayoutMethodCard(
                        method = method,
                        isDuplicateAcrossUsers = isDuplicateAcrossUsers,
                        onCopy = onCopy,
                        onVerify = { onVerify(method) },
                        onReject = { onRequestReject(method) },
                        onRevoke = { onRequestRevoke(method) },
                        onDelete = { onRequestDelete(method) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminVerifyCountPill(
    label: String,
    count: Int,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = AppDesignTokens.InputShape,
        color = bg,
        border = BorderStroke(0.8.dp, fg.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
            Text(
                text = "$count",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = fg
            )
        }
    }
}

@Composable
private fun AdminPayoutMethodCard(
    method: PayoutMethod,
    isDuplicateAcrossUsers: Boolean,
    onCopy: (label: String, value: String) -> Unit,
    onVerify: () -> Unit,
    onReject: () -> Unit,
    onRevoke: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val isUpi = PayoutMethodType.fromWire(method.methodType) == PayoutMethodType.UPI
    val status = method.resolvedVerificationStatus
    val sealOk = remember(method) { method.hasValidSecuritySeal() }
    val role = method.resolvedOwnerRole
    val (roleBg, roleFg) = when (role) {
        "CLIENT" -> semantic.infoBg to semantic.info
        "AGENT" -> semantic.goldBg to semantic.onGoldBg
        else -> semantic.tealBg to semantic.teal
    }

    PremiumSurfaceCard(
        accentBorder = when {
            !sealOk || isDuplicateAcrossUsers -> semantic.error
            status == PayoutVerificationStatus.REJECTED -> semantic.error.copy(alpha = 0.6f)
            status == PayoutVerificationStatus.VERIFIED -> semantic.escrow.copy(alpha = 0.55f)
            else -> semantic.warning.copy(alpha = 0.5f)
        },
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Owner + Role + Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isUpi) Icons.Filled.QrCode2 else Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = if (isUpi) semantic.teal else MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = method.ownerName?.takeIf { it.isNotBlank() } ?: method.accountHolderName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(6.dp), color = roleBg) {
                                Text(
                                    text = role,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = roleFg,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (method.defaultMethod) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "Default method",
                                    tint = semantic.gold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                when (status) {
                    PayoutVerificationStatus.VERIFIED -> PremiumStatusPill(
                        label = "Verified",
                        foreground = semantic.escrow,
                        background = semantic.escrowBg,
                        icon = Icons.Filled.Verified
                    )
                    PayoutVerificationStatus.PENDING -> PremiumStatusPill(
                        label = "Pending",
                        foreground = semantic.warning,
                        background = semantic.warningBg,
                        icon = Icons.Filled.HourglassBottom
                    )
                    PayoutVerificationStatus.REJECTED -> PremiumStatusPill(
                        label = "Rejected",
                        foreground = semantic.error,
                        background = semantic.errorBg,
                        icon = Icons.Filled.Cancel
                    )
                }
            }

            // Account Details + Copy
            Surface(
                shape = AppDesignTokens.InputShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = method.destinationLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Holder: ${method.accountHolderName} • ${if (isUpi) "UPI" else (method.accountType ?: "SAVINGS")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isUpi && !method.accountNumberMasked.isNullOrBlank()) {
                            Text(
                                text = "A/C: ${method.accountNumberMasked}  |  IFSC: ${method.ifscCode.orEmpty()}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val copyValue = if (isUpi) method.upiId.orEmpty() else method.ifscCode.orEmpty().ifBlank { method.destinationLabel }
                    IconButton(
                        onClick = { onCopy(if (isUpi) "UPI ID" else "IFSC", copyValue) }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UPI or IFSC", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Security Seal & Duplicate Fingerprint Warnings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (sealOk) semantic.tealBg else semantic.errorBg
                ) {
                    Text(
                        text = if (sealOk) "SHA-256 Seal ✓" else "SEAL TAMPER ALERT",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (sealOk) semantic.teal else semantic.error,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
                if (!method.accountFingerprint.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDuplicateAcrossUsers) semantic.errorBg else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "FP: ${SecurityEngine.shortHash(method.accountFingerprint)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDuplicateAcrossUsers) semantic.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (isDuplicateAcrossUsers) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.errorBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Risk Warning: Same Bank/UPI fingerprint is linked to another user account. Confirm ownership before verifying.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.error,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (!method.rejectionReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.errorBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Note / Reason: ${method.rejectionReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.error,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            // Timestamps
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Updated: ${formatTimestamp(method.updatedAt ?: method.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (method.verifiedAt != null && status == PayoutVerificationStatus.VERIFIED) {
                        Text(
                            text = "Verified by ${method.verifiedByName ?: "Admin"} • ${formatTimestamp(method.verifiedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.escrow
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("admin_pm_delete_${method.id}")
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete account",
                        tint = semantic.error
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Admin Verification Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status != PayoutVerificationStatus.VERIFIED) {
                    Button(
                        onClick = onVerify,
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_pm_verify_${method.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Verify", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onRevoke,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.warning),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_pm_revoke_${method.id}")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Revoke", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                if (status != PayoutVerificationStatus.REJECTED) {
                    OutlinedButton(
                        onClick = onReject,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_pm_reject_${method.id}")
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminRejectPayoutMethodDialog(
    method: PayoutMethod,
    isRevoke: Boolean,
    onConfirm: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var reason by remember(method.id) { mutableStateOf("") }
    val cleanReason = reason.trim()
    val valid = if (isRevoke) true else cleanReason.length >= 4

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isRevoke) Icons.Filled.Refresh else Icons.Filled.Cancel,
                contentDescription = null,
                tint = if (isRevoke) semantic.warning else semantic.error
            )
        },
        title = {
            Text(
                if (isRevoke) "Revoke Verification?" else "Reject Bank / UPI Account",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${method.ownerName ?: method.accountHolderName} (${method.resolvedOwnerRole})\n${method.destinationLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text(if (isRevoke) "Reason (optional)" else "Rejection Reason (min 4 chars) *") },
                    isError = !isRevoke && reason.isNotEmpty() && !valid,
                    minLines = 2,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_pm_reject_reason_input")
                )
                if (!isRevoke) {
                    Text(
                        text = "The owner will be notified immediately and can edit & resubmit for verification.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { onConfirm(cleanReason) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRevoke) semantic.warning else semantic.error,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("admin_pm_confirm_reject_btn")
            ) {
                Text(if (isRevoke) "Reset to Pending" else "Reject Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun AdminDeletePayoutMethodDialog(
    method: PayoutMethod,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = semantic.error) },
        title = { Text("Delete Saved Account?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Permanently remove ${method.destinationLabel} belonging to ${method.ownerName ?: method.accountHolderName} (${method.resolvedOwnerRole})?"
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                modifier = Modifier.testTag("admin_pm_confirm_delete_btn")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
