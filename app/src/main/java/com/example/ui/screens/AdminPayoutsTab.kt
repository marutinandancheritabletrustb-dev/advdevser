package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminPayoutFilter
import com.example.core.AdminPayoutMethodFilter
import com.example.core.AdminPayoutSortOption
import com.example.core.AdminPayoutSourceFilter
import com.example.core.AdminPayoutsHelper
import com.example.core.ProDocumentPrintEngine
import com.example.data.PAYOUT_CLEARING_MILLIS
import com.example.data.PaymentRecord
import com.example.data.PayoutMethod
import com.example.data.PayoutVerificationStatus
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
import kotlinx.coroutines.delay

private enum class AdminPayoutsDeskMode {
    WITHDRAWALS,
    BANK_UPI_VERIFY
}

@Composable
internal fun AdminPayoutsTab(
    withdrawalsState: UiState<List<PayoutWithdrawal>>,
    paymentsState: UiState<List<PaymentRecord>>,
    payoutMethodsState: UiState<List<PayoutMethod>> = UiState.Success(emptyList()),
    adminDisplayName: String = "Super Admin",
    onAdminUpdateWithdrawal: (
        withdrawal: PayoutWithdrawal,
        nextStatus: WithdrawalStatus,
        utrNumber: String?,
        adminNote: String?,
        rejectionReason: String?
    ) -> Unit,
    onAdminFastForwardClearing: (PaymentRecord) -> Unit,
    onAdminReviewPayoutMethod: (PayoutMethod, PayoutVerificationStatus, String?) -> Unit = { _, _, _ -> },
    onAdminDeletePayoutMethod: (PayoutMethod) -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors

    var deskMode by remember { mutableStateOf(AdminPayoutsDeskMode.WITHDRAWALS) }
    var methodRoleFilter by remember { mutableStateOf(AdminMethodRoleFilter.ALL) }
    var methodStatusFilter by remember { mutableStateOf(AdminMethodStatusFilter.PENDING) }
    var methodSearchQuery by remember { mutableStateOf("") }
    var rejectMethodTarget by remember { mutableStateOf<PayoutMethod?>(null) }
    var revokeMethodTarget by remember { mutableStateOf<PayoutMethod?>(null) }
    var deleteMethodTarget by remember { mutableStateOf<PayoutMethod?>(null) }

    var selectedFilter by remember { mutableStateOf(AdminPayoutFilter.PENDING) }
    var methodFilter by remember { mutableStateOf(AdminPayoutMethodFilter.ALL) }
    var sourceFilter by remember { mutableStateOf(AdminPayoutSourceFilter.ALL) }
    var sortOption by remember { mutableStateOf(AdminPayoutSortOption.NEWEST) }
    var searchQuery by remember { mutableStateOf("") }
    var showClearingHelper by remember { mutableStateOf(false) }

    var settleTarget by remember { mutableStateOf<PayoutWithdrawal?>(null) }
    var rejectTarget by remember { mutableStateOf<PayoutWithdrawal?>(null) }
    var integrityTarget by remember { mutableStateOf<PayoutWithdrawal?>(null) }
    var busyWithdrawalSnapshots by remember { mutableStateOf(mapOf<String, String>()) }
    var busyPaymentIds by remember { mutableStateOf(setOf<String>()) }

    val allWithdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()
    val allPayments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val allPayoutMethods = remember(payoutMethodsState) {
        (payoutMethodsState as? UiState.Success)?.data.orEmpty()
            .filter { it.resolvedOwnerRole != "ADMIN" }
    }
    val pendingMethodCount = remember(allPayoutMethods) {
        allPayoutMethods.count { it.resolvedVerificationStatus == PayoutVerificationStatus.PENDING }
    }
    val duplicateFingerprints = remember(allPayoutMethods) {
        computeDuplicateFingerprints(allPayoutMethods)
    }

    // Live clock tick every 60s so 72-hour clearing countdowns stay accurate
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(allPayments.isNotEmpty()) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    // Release in-flight button locks once Firestore snapshot reflects the status change
    LaunchedEffect(allWithdrawals) {
        if (busyWithdrawalSnapshots.isNotEmpty()) {
            busyWithdrawalSnapshots = busyWithdrawalSnapshots.filter { (id, prevStatus) ->
                val match = allWithdrawals.firstOrNull { it.id == id }
                match != null && match.status == prevStatus
            }
        }
    }
    LaunchedEffect(busyWithdrawalSnapshots) {
        if (busyWithdrawalSnapshots.isNotEmpty()) {
            delay(4_500L)
            busyWithdrawalSnapshots = emptyMap()
        }
    }
    LaunchedEffect(allPayments) {
        if (busyPaymentIds.isNotEmpty()) {
            busyPaymentIds = busyPaymentIds.filter { id ->
                allPayments.firstOrNull { it.id == id }?.clearingReleasedEarly != true
            }.toSet()
        }
    }
    LaunchedEffect(busyPaymentIds) {
        if (busyPaymentIds.isNotEmpty()) {
            delay(4_500L)
            busyPaymentIds = emptySet()
        }
    }

    val clearingPayments = remember(allPayments, nowMillis) {
        AdminPayoutsHelper.clearingPayments(allPayments, nowMillis)
    }

    val summary = remember(allWithdrawals, clearingPayments) {
        AdminPayoutsHelper.computeSummary(allWithdrawals, clearingPayments)
    }

    val filteredWithdrawals = remember(allWithdrawals, selectedFilter, methodFilter, sourceFilter, searchQuery, sortOption) {
        AdminPayoutsHelper.filterAndSort(
            withdrawals = allWithdrawals,
            statusFilter = selectedFilter,
            methodFilter = methodFilter,
            searchQuery = searchQuery,
            sortOption = sortOption,
            sourceFilter = sourceFilter
        )
    }

    val hasActiveExtraFilter = searchQuery.isNotBlank() ||
        methodFilter != AdminPayoutMethodFilter.ALL ||
        sourceFilter != AdminPayoutSourceFilter.ALL ||
        sortOption != AdminPayoutSortOption.NEWEST

    fun copyToClipboard(label: String, value: String) {
        runCatching {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cb?.setPrimaryClip(ClipData.newPlainText(label, value))
            onShowMessage("$label copied to clipboard.")
        }.onFailure {
            onShowMessage("Unable to copy $label.")
        }
    }

    fun dispatchWithdrawalUpdate(
        wd: PayoutWithdrawal,
        nextStatus: WithdrawalStatus,
        utr: String?,
        note: String?,
        reason: String?
    ) {
        val current = WithdrawalStatus.fromWire(wd.status)
        if (!AdminPayoutsHelper.isValidTransition(current, nextStatus)) {
            onShowMessage("Cannot change payout from ${current.label} to ${nextStatus.label}.")
            return
        }
        if (wd.id in busyWithdrawalSnapshots) return
        busyWithdrawalSnapshots = busyWithdrawalSnapshots + (wd.id to wd.status)
        onAdminUpdateWithdrawal(wd, nextStatus, utr, note, reason)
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
            // 1. Executive Settlement Desk Hero Card
            item(key = "payouts_hero") {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(semantic.gold.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = semantic.goldBright,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Payout & Refund Settlement Desk",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onHero
                                )
                                Text(
                                    text = "Advocate Earnings & Client/Agent Refunds • ₹0 Fee (BCI Rule 36)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                            if (summary.integrityAlertCount > 0) {
                                PremiumStatusPill(
                                    label = "${summary.integrityAlertCount} ALERT",
                                    foreground = Color.White,
                                    background = semantic.error
                                )
                            }
                        }

                        // Accurate 2x2 KPI Scorecard (separated Requested vs Processing!)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminPayoutStatTile(
                                    label = "Requested (${summary.requestedCount})",
                                    value = AdminPayoutsHelper.formatInr(summary.requestedInr),
                                    fg = semantic.warning,
                                    bg = semantic.warningBg,
                                    modifier = Modifier.weight(1f)
                                )
                                AdminPayoutStatTile(
                                    label = "Processing (${summary.processingCount})",
                                    value = AdminPayoutsHelper.formatInr(summary.processingInr),
                                    fg = semantic.info,
                                    bg = semantic.infoBg,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminPayoutStatTile(
                                    label = "Settled (${summary.settledCount})",
                                    value = AdminPayoutsHelper.formatInr(summary.settledInr),
                                    fg = semantic.escrow,
                                    bg = semantic.escrowBg,
                                    modifier = Modifier.weight(1f)
                                )
                                AdminPayoutStatTile(
                                    label = "Rejected (${summary.rejectedCount})",
                                    value = AdminPayoutsHelper.formatInr(summary.rejectedInr),
                                    fg = semantic.error,
                                    bg = semantic.errorBg,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Export CSV & Share Summary Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val csv = AdminPayoutsHelper.buildCsvExport(
                                        withdrawals = filteredWithdrawals,
                                        filterLabel = "${selectedFilter.label} • ${methodFilter.label}",
                                        generatedBy = adminDisplayName
                                    )
                                    runCatching {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/csv"
                                            putExtra(Intent.EXTRA_SUBJECT, "Advocate Payout Register (${selectedFilter.label})")
                                            putExtra(Intent.EXTRA_TEXT, csv)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Payout CSV"))
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Unable to export payout CSV.")
                                    }
                                },
                                enabled = filteredWithdrawals.isNotEmpty(),
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_payouts_export_csv_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export CSV", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val text = AdminPayoutsHelper.buildShareSummary(summary, selectedFilter.label)
                                    runCatching {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Advocate Payout Summary")
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Payout Summary"))
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Unable to share summary.")
                                    }
                                },
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_payouts_share_summary_btn")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share Summary", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 1B. Sub-mode Toggle: Withdrawal Desk | Bank & UPI Verification
            item(key = "payouts_desk_mode_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = deskMode == AdminPayoutsDeskMode.WITHDRAWALS,
                        onClick = { deskMode = AdminPayoutsDeskMode.WITHDRAWALS },
                        label = {
                            Text(
                                "Withdrawal Desk (${summary.requestedCount + summary.processingCount})",
                                fontWeight = if (deskMode == AdminPayoutsDeskMode.WITHDRAWALS) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_payouts_mode_withdrawals")
                    )
                    FilterChip(
                        selected = deskMode == AdminPayoutsDeskMode.BANK_UPI_VERIFY,
                        onClick = { deskMode = AdminPayoutsDeskMode.BANK_UPI_VERIFY },
                        label = {
                            Text(
                                "Bank & UPI Verification ($pendingMethodCount pending)",
                                fontWeight = if (deskMode == AdminPayoutsDeskMode.BANK_UPI_VERIFY) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_payouts_mode_bank_upi")
                    )
                }
            }

            if (deskMode == AdminPayoutsDeskMode.BANK_UPI_VERIFY) {
                adminBankUpiVerificationItems(
                    payoutMethodsState = payoutMethodsState,
                    allMethods = allPayoutMethods,
                    duplicateFingerprints = duplicateFingerprints,
                    roleFilter = methodRoleFilter,
                    onRoleFilterChange = { methodRoleFilter = it },
                    statusFilter = methodStatusFilter,
                    onStatusFilterChange = { methodStatusFilter = it },
                    searchQuery = methodSearchQuery,
                    onSearchQueryChange = { methodSearchQuery = it },
                    onCopy = ::copyToClipboard,
                    onVerify = { method ->
                        onAdminReviewPayoutMethod(method, PayoutVerificationStatus.VERIFIED, null)
                    },
                    onRequestReject = { method -> rejectMethodTarget = method },
                    onRequestRevoke = { method -> revokeMethodTarget = method },
                    onRequestDelete = { method -> deleteMethodTarget = method }
                )
            } else {

            // 2. Sandbox 72-Hour Clearing Helper
            item(key = "payouts_clearing_helper") {
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = semantic.warningBg,
                    border = BorderStroke(1.dp, semantic.goldBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showClearingHelper = !showClearingHelper },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Science, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = "Sandbox 72h Clearing Hold (${clearingPayments.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.warning
                                    )
                                    Text(
                                        text = if (clearingPayments.isEmpty()) "No escrow releases awaiting clearing"
                                        else "${AdminPayoutsHelper.formatInr(summary.clearingHoldInr)} held • Tap to unlock early for testing",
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

                        AnimatedVisibility(visible = showClearingHelper) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (clearingPayments.isEmpty()) {
                                    Text(
                                        text = "All released payments have already cleared the 3-day waiting period.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    clearingPayments.forEach { pay ->
                                        val relMs = (pay.releasedAt ?: pay.updatedAt ?: pay.createdAt)?.toDate()?.time ?: nowMillis
                                        val remainingMs = (relMs + PAYOUT_CLEARING_MILLIS - nowMillis).coerceAtLeast(0L)
                                        val isUnlocking = pay.id in busyPaymentIds
                                        Surface(
                                            shape = AppDesignTokens.InputShape,
                                            color = semantic.cardSurface,
                                            border = BorderStroke(1.dp, semantic.cardBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${pay.advocateName} • ${AdminPayoutsHelper.formatInr(pay.netReleasedInr)}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${pay.invoiceNumber} • ${formatClearingCountdown(remainingMs)}",
                                                        fontFamily = MonoFontFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Button(
                                                    enabled = !isUnlocking,
                                                    onClick = {
                                                        busyPaymentIds = busyPaymentIds + pay.id
                                                        onAdminFastForwardClearing(pay)
                                                    },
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
                                                    if (isUnlocking) {
                                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                    } else {
                                                        Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Unlock", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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

            // 3. Search, Status Counts, Method & Sort Toolbar
            item(key = "payouts_filters") {
                PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search advocate, UTR, IFSC, UPI, holder or ₹...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("admin_payouts_clear_search_btn")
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
                                .testTag("admin_payouts_search_input")
                        )

                        // Status Filter Chips with Live Counts
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AdminPayoutFilter.entries.forEach { f ->
                                val count = summary.countFor(f)
                                FilterChip(
                                    selected = selectedFilter == f,
                                    onClick = { selectedFilter = f },
                                    label = { Text("${f.label} ($count)") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_payout_filter_${f.name.lowercase()}")
                                )
                            }
                        }

                        // Source Filter Chips (All / Advocate Earnings / Client & Agent Refunds)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AdminPayoutSourceFilter.entries.forEach { sf ->
                                FilterChip(
                                    selected = sourceFilter == sf,
                                    onClick = { sourceFilter = sf },
                                    label = { Text(sf.label) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_payout_source_${sf.name.lowercase()}")
                                )
                            }
                        }

                        // Method & Sort Controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AdminPayoutMethodFilter.entries.forEach { mf ->
                                FilterChip(
                                    selected = methodFilter == mf,
                                    onClick = { methodFilter = mf },
                                    label = { Text(mf.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            TextButton(
                                onClick = {
                                    val values = AdminPayoutSortOption.entries
                                    sortOption = values[(values.indexOf(sortOption) + 1) % values.size]
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_payouts_sort_btn")
                            ) {
                                Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(sortOption.label, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 4. Withdrawal Queue List
            when (withdrawalsState) {
                is UiState.Loading -> item(key = "payouts_loading") {
                    PremiumShimmerLoadingList(itemCount = 3)
                }

                is UiState.Error -> item(key = "payouts_error") {
                    EmptyStateCard(
                        icon = Icons.Filled.Warning,
                        title = "Payout queue unavailable",
                        subtitle = withdrawalsState.message.ifBlank { "Unable to load withdrawals. Check your connection and try again." },
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }

                is UiState.Success -> {
                    if (filteredWithdrawals.isEmpty()) {
                        item(key = "payouts_empty") {
                            EmptyStateCard(
                                icon = Icons.Filled.AccountBalance,
                                title = "No ${selectedFilter.label.lowercase()} payout requests",
                                subtitle = if (hasActiveExtraFilter) {
                                    "No payouts matched your search or method filter. Reset filters to view all records."
                                } else {
                                    "When Advocates request Bank (IFSC) or UPI withdrawals, they appear here for Sandbox UTR settlement."
                                },
                                actionLabel = if (hasActiveExtraFilter || selectedFilter != AdminPayoutFilter.ALL) "Show All Payouts" else null,
                                onAction = if (hasActiveExtraFilter || selectedFilter != AdminPayoutFilter.ALL) {
                                    {
                                        searchQuery = ""
                                        methodFilter = AdminPayoutMethodFilter.ALL
                                        sourceFilter = AdminPayoutSourceFilter.ALL
                                        sortOption = AdminPayoutSortOption.NEWEST
                                        selectedFilter = AdminPayoutFilter.ALL
                                    }
                                } else null,
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        itemsIndexed(
                            filteredWithdrawals,
                            key = { idx, wd -> wd.id.ifBlank { "wd_idx_$idx" } }
                        ) { _, wd ->
                            AdminWithdrawalCard(
                                withdrawal = wd,
                                isBusy = wd.id in busyWithdrawalSnapshots,
                                onCopy = ::copyToClipboard,
                                onInspectIntegrity = { integrityTarget = wd },
                                onPrintError = onShowMessage,
                                onMarkProcessing = {
                                    dispatchWithdrawalUpdate(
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
    }

    settleTarget?.let { wd ->
        AdminSettlePayoutDialog(
            withdrawal = wd,
            allWithdrawals = allWithdrawals,
            onCopy = ::copyToClipboard,
            onConfirm = { utr, note ->
                dispatchWithdrawalUpdate(wd, WithdrawalStatus.SETTLED, utr, note, null)
                settleTarget = null
            },
            onDismiss = { settleTarget = null }
        )
    }

    rejectTarget?.let { wd ->
        AdminRejectPayoutDialog(
            withdrawal = wd,
            onConfirm = { reason ->
                dispatchWithdrawalUpdate(
                    wd,
                    WithdrawalStatus.REJECTED,
                    null,
                    "Rejected by Super Admin; balance auto-restored.",
                    reason
                )
                rejectTarget = null
            },
            onDismiss = { rejectTarget = null }
        )
    }

    integrityTarget?.let { wd ->
        AdminIntegrityDetailsDialog(
            withdrawal = wd,
            onDismiss = { integrityTarget = null }
        )
    }

    rejectMethodTarget?.let { method ->
        AdminRejectPayoutMethodDialog(
            method = method,
            isRevoke = false,
            onConfirm = { reason ->
                onAdminReviewPayoutMethod(method, PayoutVerificationStatus.REJECTED, reason)
                rejectMethodTarget = null
            },
            onDismiss = { rejectMethodTarget = null }
        )
    }

    revokeMethodTarget?.let { method ->
        AdminRejectPayoutMethodDialog(
            method = method,
            isRevoke = true,
            onConfirm = { reason ->
                onAdminReviewPayoutMethod(method, PayoutVerificationStatus.PENDING, reason.ifBlank { null })
                revokeMethodTarget = null
            },
            onDismiss = { revokeMethodTarget = null }
        )
    }

    deleteMethodTarget?.let { method ->
        AdminDeletePayoutMethodDialog(
            method = method,
            onConfirm = {
                onAdminDeletePayoutMethod(method)
                deleteMethodTarget = null
            },
            onDismiss = { deleteMethodTarget = null }
        )
    }
}

@Composable
private fun AdminPayoutStatTile(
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
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminWithdrawalCard(
    withdrawal: PayoutWithdrawal,
    isBusy: Boolean,
    onCopy: (label: String, value: String) -> Unit,
    onInspectIntegrity: () -> Unit,
    onPrintError: (String) -> Unit,
    onMarkProcessing: () -> Unit,
    onOpenSettle: () -> Unit,
    onOpenReject: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val cardCtx = LocalContext.current
    val st = WithdrawalStatus.fromWire(withdrawal.status)
    val (bg, fg) = when (st) {
        WithdrawalStatus.REQUESTED -> semantic.warningBg to semantic.warning
        WithdrawalStatus.PROCESSING -> semantic.infoBg to semantic.info
        WithdrawalStatus.SETTLED -> semantic.escrowBg to semantic.escrow
        WithdrawalStatus.REJECTED, WithdrawalStatus.CANCELLED -> semantic.errorBg to semantic.error
    }
    val hashValid = remember(withdrawal) { withdrawal.verifyLedgerIntegrity() }
    val methodLabel = if (withdrawal.methodType == "UPI") "UPI" else "BANK"

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top Row: Formatted Amount + Advocate + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = AdminPayoutsHelper.formatInr(withdrawal.amountInr),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = methodLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isRefund = withdrawal.isRefundWithdrawal
                        Text(
                            text = withdrawal.advocateName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = withdrawal.resolvedOwnerRole,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isRefund) semantic.infoBg else semantic.goldBg
                        ) {
                            Text(
                                text = if (isRefund) "DISPUTE REFUND" else "FEE EARNINGS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isRefund) semantic.info else semantic.onGoldBg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Holder: ${withdrawal.accountHolderName} • ₹0 Fee",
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

            // Destination + Copy Row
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = withdrawal.destinationLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val detail = withdrawal.ifscCode?.takeIf { it.isNotBlank() }?.let { "IFSC: $it" }
                            ?: withdrawal.upiId?.takeIf { it.isNotBlank() }?.let { "UPI: $it" }
                        if (detail != null) {
                            Text(
                                text = detail,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val copyVal = withdrawal.ifscCode?.takeIf { it.isNotBlank() }
                        ?: withdrawal.upiId?.takeIf { it.isNotBlank() }
                        ?: withdrawal.destinationLabel
                    IconButton(
                        onClick = { onCopy(if (!withdrawal.ifscCode.isNullOrBlank()) "IFSC" else "Destination", copyVal) }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy bank or UPI detail", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // UTR Reference Row (with copy button!)
            if (!withdrawal.utrNumber.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "UTR: ${withdrawal.utrNumber}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = semantic.success,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onCopy("UTR", withdrawal.utrNumber) }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UTR", tint = semantic.success, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Admin Note / Rejection Reason
            if (!withdrawal.rejectionReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.errorBg
                ) {
                    Text(
                        text = "Rejection Reason: ${withdrawal.rejectionReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            } else if (!withdrawal.adminNote.isNullOrBlank()) {
                Text(
                    text = "Note: ${withdrawal.adminNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Timestamps + Integrity + PDF Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Req: ${formatTimestamp(withdrawal.requestedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (withdrawal.settledAt != null) {
                        Text(
                            text = "Settled: ${formatTimestamp(withdrawal.settledAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.success
                        )
                    } else if (withdrawal.processedAt != null) {
                        Text(
                            text = "Queued: ${formatTimestamp(withdrawal.processedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.info
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (hashValid) semantic.teal.copy(alpha = 0.12f) else semantic.errorBg,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onInspectIntegrity)
                            .testTag("admin_wd_integrity_${withdrawal.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (hashValid) Icons.Filled.Verified else Icons.Filled.Warning,
                                contentDescription = "Inspect SHA-256 seal",
                                tint = if (hashValid) semantic.teal else semantic.error,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (hashValid) "SHA-256" else "Alert",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hashValid) semantic.teal else semantic.error
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            ProDocumentPrintEngine.printPayoutAdvice(
                                context = cardCtx,
                                withdrawal = withdrawal,
                                onError = onPrintError
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_wd_print_${withdrawal.id}")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = "Print Payout Voucher", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Clean 2-tier non-crowded action buttons (48dp+ touch targets, no text wrapping)
            if (st == WithdrawalStatus.REQUESTED || st == WithdrawalStatus.PROCESSING) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (st == WithdrawalStatus.REQUESTED) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !isBusy,
                            onClick = onOpenSettle,
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.success, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_wd_settle_${withdrawal.id}")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("Updating...")
                            } else {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Settle with Bank / UPI UTR", fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = onMarkProcessing,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_wd_process_${withdrawal.id}")
                            ) {
                                Icon(Icons.Filled.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Mark Processing", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = onOpenReject,
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_wd_reject_${withdrawal.id}")
                            ) {
                                Text("Reject & Restore", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isBusy,
                            onClick = onOpenSettle,
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.success, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("admin_wd_settle_${withdrawal.id}")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Settle UTR", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = onOpenReject,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
                            modifier = Modifier
                                .weight(1f)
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
}
