package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.ReportRangeOption
import com.example.core.SecurityEngine
import com.example.core.WalletReportExporter
import com.example.data.AdminIncomeSummary
import com.example.data.AdminWalletDirection
import com.example.data.AdminWalletEntry
import com.example.data.AdminWalletEntryType
import com.example.data.AdminWalletFeeCategory
import com.example.data.AdminWalletReportType
import com.example.data.AdminWalletStatus
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.PaymentRecord
import com.example.data.PayoutMethod
import com.example.data.PayoutVerificationStatus
import com.example.data.PayoutWithdrawal
import com.example.data.PlatformComplianceConfig
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

private enum class AdminWalletTab(val label: String) {
    INCOME("Income"),
    LEDGER("Transactions"),
    BANK_UPI("My Bank/UPI"),
    REPORTS("Reports")
}

@Composable
internal fun AdminPersonalWalletScreen(
    adminEmail: String,
    adminDisplayName: String,
    walletEntriesState: UiState<List<AdminWalletEntry>>,
    payoutMethodsState: UiState<List<PayoutMethod>>,
    requirementsState: UiState<List<CaseRequirement>>,
    bidsState: UiState<List<CaseBid>>,
    paymentsState: UiState<List<PaymentRecord>>,
    withdrawalsState: UiState<List<PayoutWithdrawal>>,
    complianceConfig: PlatformComplianceConfig,
    onRequirePaymentPin: (actionLabel: String, onSuccess: () -> Unit) -> Unit,
    onAddMoney: (amountInr: Long, bank: PayoutMethod?, utr: String?, note: String?, availableBalanceInr: Long) -> Unit,
    onWithdrawMoney: (amountInr: Long, bank: PayoutMethod, utr: String?, completeNow: Boolean, note: String?, availableBalanceInr: Long) -> Unit,
    onSettleFees: (amountInr: Long, category: AdminWalletFeeCategory, note: String?, availableBalanceInr: Long) -> Unit,
    onUpdateEntryStatus: (entry: AdminWalletEntry, newStatus: AdminWalletStatus, utr: String?, note: String?) -> Unit,
    onDeleteEntry: (entry: AdminWalletEntry) -> Unit,
    onAddTreasuryBank: (holder: String, bankName: String, accountNumber: String, ifsc: String, accountType: String, setDefault: Boolean) -> Unit,
    onAddTreasuryUpi: (holder: String, upiId: String, setDefault: Boolean) -> Unit,
    onUpdateTreasuryBank: (existing: PayoutMethod, holder: String, bankName: String, accountNumber: String, ifsc: String, accountType: String, setDefault: Boolean) -> Unit,
    onUpdateTreasuryUpi: (existing: PayoutMethod, holder: String, upiId: String, setDefault: Boolean) -> Unit,
    onSetDefaultTreasuryMethod: (methodId: String) -> Unit,
    onVerifyTreasuryMethod: (method: PayoutMethod) -> Unit,
    onDeleteTreasuryMethod: (method: PayoutMethod) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors

    var selectedTab by remember { mutableStateOf(AdminWalletTab.INCOME) }
    var selectedRange by remember { mutableStateOf(ReportRangeOption.ALL) }
    var ledgerSearch by remember { mutableStateOf("") }
    var ledgerTypeFilter by remember { mutableStateOf<AdminWalletEntryType?>(null) }

    var showAddMoneyDialog by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }
    var showSettleFeesDialog by remember { mutableStateOf(false) }
    var showBankDialog by remember { mutableStateOf(false) }
    var editingBankMethod by remember { mutableStateOf<PayoutMethod?>(null) }
    var completeEntryTarget by remember { mutableStateOf<AdminWalletEntry?>(null) }
    var deleteEntryTarget by remember { mutableStateOf<AdminWalletEntry?>(null) }

    val walletEntries = (walletEntriesState as? UiState.Success)?.data.orEmpty()
    val allPayoutMethods = (payoutMethodsState as? UiState.Success)?.data.orEmpty()
    val adminBankAccounts = remember(allPayoutMethods) {
        allPayoutMethods.filter { it.resolvedOwnerRole == "ADMIN" }
    }
    val requirements = (requirementsState as? UiState.Success)?.data.orEmpty()
    val bids = (bidsState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()

    val summary = remember(requirements, bids, payments, withdrawals, walletEntries, complianceConfig, selectedRange) {
        WalletReportExporter.computeAdminIncomeSummary(
            requirements = requirements,
            bids = bids,
            payments = payments,
            withdrawals = withdrawals,
            walletEntries = walletEntries,
            complianceConfig = complianceConfig,
            range = selectedRange
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Executive Treasury Hero Card
        item {
            AdminWalletHeroCard(
                summary = summary,
                adminBankCount = adminBankAccounts.size,
                onAddMoney = { showAddMoneyDialog = true },
                onWithdraw = { showWithdrawDialog = true },
                onSettleFees = { showSettleFeesDialog = true },
                onQuickBankTab = { selectedTab = AdminWalletTab.BANK_UPI }
            )
        }

        // 2. Date Range Filter Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportRangeOption.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { selectedRange = range },
                        label = { Text(range.label) },
                        modifier = Modifier.testTag("admin_wallet_range_${range.name.lowercase()}")
                    )
                }
            }
        }

        // 3. Sub-navigation Tabs
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                TabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = Color.Transparent
                ) {
                    AdminWalletTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("admin_wallet_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            AdminWalletTab.INCOME -> {
                item { AdminIncomeBreakdownCard(summary = summary, complianceConfig = complianceConfig) }
                item { AdminGstAndBciCard(summary = summary) }
                item { AdminMonthlyPlCard(summary = summary) }
                item {
                    OutlinedButton(
                        onClick = { selectedTab = AdminWalletTab.REPORTS },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download PDF / Excel / CSV Income Reports", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            AdminWalletTab.LEDGER -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ledgerSearch,
                            onValueChange = { ledgerSearch = it },
                            placeholder = { Text("Search UTR, note, bank/UPI...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = ledgerTypeFilter == null,
                                onClick = { ledgerTypeFilter = null },
                                label = { Text("All (${walletEntries.size})") }
                            )
                            AdminWalletEntryType.entries.forEach { t ->
                                val c = walletEntries.count { it.resolvedType == t }
                                FilterChip(
                                    selected = ledgerTypeFilter == t,
                                    onClick = { ledgerTypeFilter = if (ledgerTypeFilter == t) null else t },
                                    label = { Text("${t.wireValue.replace('_', ' ')} ($c)") }
                                )
                            }
                        }
                    }
                }
                val filtered = walletEntries.filter { e ->
                    val inRange = WalletReportExporter.isInRange(e.createdAt, selectedRange)
                    val typeOk = ledgerTypeFilter == null || e.resolvedType == ledgerTypeFilter
                    val q = ledgerSearch.trim().lowercase()
                    val queryOk = q.isBlank() ||
                        e.referenceUtr.orEmpty().lowercase().contains(q) ||
                        e.note.orEmpty().lowercase().contains(q) ||
                        e.bankAccountLabel.orEmpty().lowercase().contains(q) ||
                        e.resolvedType.label.lowercase().contains(q)
                    inRange && typeOk && queryOk
                }
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.AccountBalanceWallet,
                            title = "No wallet entries yet",
                            subtitle = "Use Add Money, Settle Platform Fees, or Withdraw to record your first SHA-256 verified treasury transaction."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { entry ->
                        AdminWalletEntryCard(
                            entry = entry,
                            onUpdatePending = { completeEntryTarget = entry },
                            onDelete = { deleteEntryTarget = entry }
                        )
                    }
                }
            }

            AdminWalletTab.BANK_UPI -> {
                item {
                    RolePaymentMethodsHeroCard(
                        role = com.example.data.UserRole.ADVOCATE,
                        titleOverride = "Admin Treasury Bank & UPI Vault",
                        subtitleOverride = "Manage Bank Accounts (IFSC) & UPI IDs for fee withdrawals and deposits. Masked & SHA-256 sealed.",
                        payoutMethods = adminBankAccounts,
                        onClickAdd = {
                            onRequirePaymentPin("Add Admin Bank / UPI") {
                                editingBankMethod = null
                                showBankDialog = true
                            }
                        }
                    )
                }
                if (adminBankAccounts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.AccountBalance,
                            title = "No Admin Bank or UPI saved",
                            subtitle = "Add your Bank Account (IFSC) or UPI ID to enable Admin wallet withdrawals and deposit tracking."
                        )
                    }
                } else {
                    items(adminBankAccounts, key = { it.id }) { method ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PayoutMethodCard(
                                method = method,
                                onSetDefault = {
                                    onRequirePaymentPin("Change Default Admin Bank/UPI") {
                                        onSetDefaultTreasuryMethod(method.id)
                                    }
                                },
                                onEdit = {
                                    onRequirePaymentPin("Edit Admin Bank/UPI") {
                                        editingBankMethod = method
                                        showBankDialog = true
                                    }
                                },
                                onDelete = {
                                    onRequirePaymentPin("Delete Admin Bank/UPI") {
                                        onDeleteTreasuryMethod(method)
                                    }
                                }
                            )
                            if (method.resolvedVerificationStatus != PayoutVerificationStatus.VERIFIED) {
                                OutlinedButton(
                                    onClick = {
                                        onRequirePaymentPin("Verify Treasury Account") {
                                            onVerifyTreasuryMethod(method)
                                        }
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Re-Verify Treasury Account", color = semantic.escrow, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            AdminWalletTab.REPORTS -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.infoBg,
                        border = BorderStroke(1.dp, semantic.info.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = semantic.info, modifier = Modifier.size(20.dp))
                            Text(
                                text = "All reports reflect ${selectedRange.label}. Excel (.xls) exports multi-sheet styled workbooks; CSV uses UTF-8 BOM + formula protection; PDF uses A4 Print/Save.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                items(AdminWalletReportType.entries, key = { it.name }) { reportType ->
                    val reportData = remember(
                        reportType, selectedRange, summary, requirements, bids, payments, withdrawals, walletEntries, adminBankAccounts, complianceConfig
                    ) {
                        WalletReportExporter.buildAdminWalletReport(
                            reportType = reportType,
                            adminEmail = adminEmail,
                            summary = summary,
                            requirements = requirements,
                            bids = bids,
                            payments = payments,
                            withdrawals = withdrawals,
                            walletEntries = walletEntries,
                            adminBankAccounts = adminBankAccounts,
                            complianceConfig = complianceConfig,
                            range = selectedRange
                        )
                    }
                    WalletReportExportCard(
                        title = reportType.title,
                        subtitle = reportType.subtitle,
                        rowCountLabel = "${reportData.sheets.sumOf { it.rows.size }} rows • ${reportData.sheets.size} sheet(s)",
                        testTagPrefix = "admin_report_${reportType.name.lowercase()}",
                        onPdf = {
                            WalletReportExporter.exportPdf(
                                context = context,
                                report = reportData,
                                generatedByEmail = adminEmail.ifBlank { adminDisplayName },
                                onError = onShowMessage
                            )
                        },
                        onExcel = {
                            WalletReportExporter.exportExcelXls(context, reportData)
                                .onSuccess { onShowMessage("Excel report ready: $it") }
                                .onFailure { onShowMessage(it.localizedMessage ?: "Excel export failed") }
                        },
                        onCsv = {
                            WalletReportExporter.exportCsv(context, reportData)
                                .onSuccess { onShowMessage("CSV report ready: $it") }
                                .onFailure { onShowMessage(it.localizedMessage ?: "CSV export failed") }
                        },
                        onShare = { WalletReportExporter.shareTextSummary(context, reportData) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    // ==================== PIN-GATED DIALOGS ====================
    if (showAddMoneyDialog) {
        AdminAddMoneyDialog(
            adminBankAccounts = adminBankAccounts,
            onConfirm = { amount, bank, utr, note ->
                showAddMoneyDialog = false
                onRequirePaymentPin("Add ₹$amount to Admin Wallet") {
                    onAddMoney(amount, bank, utr, note, summary.availableBalanceInr)
                }
            },
            onDismiss = { showAddMoneyDialog = false }
        )
    }

    if (showWithdrawDialog) {
        AdminWithdrawMoneyDialog(
            availableBalanceInr = summary.availableBalanceInr,
            adminBankAccounts = adminBankAccounts,
            onOpenAddBank = {
                selectedTab = AdminWalletTab.BANK_UPI
                onRequirePaymentPin("Add Admin Bank / UPI") {
                    editingBankMethod = null
                    showBankDialog = true
                }
            },
            onConfirm = { amount, bank, utr, completeNow, note ->
                showWithdrawDialog = false
                onRequirePaymentPin("Withdraw ₹$amount from Admin Wallet") {
                    onWithdrawMoney(amount, bank, utr, completeNow, note, summary.availableBalanceInr)
                }
            },
            onDismiss = { showWithdrawDialog = false }
        )
    }

    if (showSettleFeesDialog) {
        AdminSettleFeesDialog(
            unsettledFeesInr = summary.unsettledPlatformFeesInr,
            onConfirm = { amount, category, note ->
                showSettleFeesDialog = false
                onRequirePaymentPin("Settle ₹$amount Platform Fees") {
                    onSettleFees(amount, category, note, summary.availableBalanceInr)
                }
            },
            onDismiss = { showSettleFeesDialog = false }
        )
    }

    if (showBankDialog) {
        AddPayoutMethodDialog(
            defaultHolderName = adminDisplayName.ifBlank { "Super Admin" },
            isFirstMethod = adminBankAccounts.isEmpty(),
            editingMethod = editingBankMethod,
            roleTitle = if (editingBankMethod != null) "Update Admin Bank / UPI" else "Add Admin Treasury Bank / UPI",
            purposeNote = "Admin treasury accounts are masked (last 4 digits + SHA-256 fingerprint) and sealed. Editing resets verification status until re-verified.",
            onAddBank = { h, b, acc, ifsc, type, def ->
                showBankDialog = false
                onAddTreasuryBank(h, b, acc, ifsc, type, def)
            },
            onAddUpi = { h, upi, def ->
                showBankDialog = false
                onAddTreasuryUpi(h, upi, def)
            },
            onUpdateBank = { existing, h, b, acc, ifsc, type, def ->
                showBankDialog = false
                editingBankMethod = null
                onUpdateTreasuryBank(existing, h, b, acc, ifsc, type, def)
            },
            onUpdateUpi = { existing, h, upi, def ->
                showBankDialog = false
                editingBankMethod = null
                onUpdateTreasuryUpi(existing, h, upi, def)
            },
            onDismiss = {
                showBankDialog = false
                editingBankMethod = null
            }
        )
    }

    completeEntryTarget?.let { entry ->
        AdminCompleteWalletEntryDialog(
            entry = entry,
            onConfirm = { nextStatus, utr, note ->
                completeEntryTarget = null
                onRequirePaymentPin("Update Admin Wallet Entry") {
                    onUpdateEntryStatus(entry, nextStatus, utr, note)
                }
            },
            onDismiss = { completeEntryTarget = null }
        )
    }

    deleteEntryTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteEntryTarget = null },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.error) },
            title = { Text("Delete Wallet Entry?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This permanently removes the ${entry.resolvedType.label} entry of ${WalletReportExporter.formatInr(entry.amountInr)} from your Admin ledger. An audit log will be recorded.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = entry
                        deleteEntryTarget = null
                        onRequirePaymentPin("Delete Admin Wallet Entry") {
                            onDeleteEntry(target)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteEntryTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminWalletHeroCard(
    summary: AdminIncomeSummary,
    adminBankCount: Int,
    onAddMoney: () -> Unit,
    onWithdraw: () -> Unit,
    onSettleFees: () -> Unit,
    onQuickBankTab: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    PremiumHeroCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = semantic.goldBright)
                    Column {
                        Text("Admin Personal Wallet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantic.onHero)
                        Text("Platform Fees • Treasury • PIN & SHA-256 Sealed", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                    }
                }
                Surface(
                    color = if (summary.tamperedWalletEntries == 0) semantic.escrow.copy(alpha = 0.25f) else semantic.error.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Text(
                            text = if (summary.tamperedWalletEntries == 0) "CHAIN OK" else "${summary.tamperedWalletEntries} FLAG",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Surface(
                color = semantic.onHero.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, semantic.goldBright.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AVAILABLE WALLET BALANCE", style = MaterialTheme.typography.labelSmall, color = semantic.goldBright, fontWeight = FontWeight.Bold)
                    Text(
                        text = WalletReportExporter.formatInr(summary.availableBalanceInr),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = semantic.onHero
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onAddMoney,
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_wallet_add_money_btn")
                        ) {
                            Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Add Money", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onWithdraw,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.goldBright),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_wallet_withdraw_btn")
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Withdraw", color = semantic.goldBright, maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (summary.unsettledPlatformFeesInr > 0L) {
                        Button(
                            onClick = onSettleFees,
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.goldBright, contentColor = Color(0xFF102442)),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_wallet_settle_fees_btn")
                        ) {
                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Settle ${WalletReportExporter.formatInr(summary.unsettledPlatformFeesInr)} Earned Fees to Wallet", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WalletMiniBucket("Platform Fees", WalletReportExporter.formatInr(summary.totalPlatformIncomeInr), semantic.goldBright, Modifier.weight(1f))
                WalletMiniBucket("Deposited", WalletReportExporter.formatInr(summary.totalDepositedInr), Color(0xFF9AF0C2), Modifier.weight(1f))
                WalletMiniBucket("Withdrawn", WalletReportExporter.formatInr(summary.totalWithdrawnCompletedInr), semantic.onHero, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WalletMiniBucket("Pending Out", WalletReportExporter.formatInr(summary.pendingWithdrawalsInr), semantic.goldBright, Modifier.weight(1f))
                WalletMiniBucket("Unsettled", WalletReportExporter.formatInr(summary.unsettledPlatformFeesInr), semantic.onHeroMuted, Modifier.weight(1f))
                Surface(
                    onClick = onQuickBankTab,
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.onHero.copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Bank / UPI", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted, maxLines = 1)
                        Text("$adminBankCount Saved", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = semantic.goldBright, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminIncomeBreakdownCard(
    summary: AdminIncomeSummary,
    complianceConfig: PlatformComplianceConfig
) {
    val semantic = MaterialTheme.appColors
    val total = summary.totalPlatformIncomeInr.coerceAtLeast(1L).toFloat()
    PremiumSurfaceCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Platform Fee Income Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(WalletReportExporter.formatInr(summary.totalPlatformIncomeInr), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = semantic.escrow)
            }
            IncomeBarRow("Case Posting Fees", "₹${complianceConfig.caseMarketPostingFeeInr}/post • ${summary.postingFeesCount} posts", summary.postingFeesInr, summary.postingFeesInr / total, MaterialTheme.colorScheme.primary)
            IncomeBarRow("Advocate Bid Fees", "₹${complianceConfig.caseMarketBidFeeInr}/bid • ${summary.bidFeesCount} bids", summary.bidFeesInr, summary.bidFeesInr / total, semantic.teal)
            IncomeBarRow(
                label = "Sealed Bid Add-ons",
                meta = "${summary.sealedBidFeesCount} sealed • ${if (summary.sealedBidIsEstimated) "Est. from config" else "₹0 config"}",
                amount = summary.sealedBidFeesInr,
                fraction = summary.sealedBidFeesInr / total,
                color = semantic.gold
            )
            IncomeBarRow("Award Commission %", "${complianceConfig.caseMarketPlatformFeePercent}% rate • ${summary.awardedCasesCount} awarded", summary.awardCommissionInr, summary.awardCommissionInr / total, semantic.escrow)
            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Escrow / Dispute / Payout Fee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("₹0 (BCI Rule 36)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = semantic.escrow)
            }
        }
    }
}

@Composable
private fun IncomeBarRow(label: String, meta: String, amount: Long, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(WalletReportExporter.formatInr(amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            trackColor = color.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun AdminGstAndBciCard(summary: AdminIncomeSummary) {
    val semantic = MaterialTheme.appColors
    PremiumSurfaceCard(accentBorder = semantic.gold.copy(alpha = 0.45f), contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(18.dp))
                Text("Escrow & GST Separation (Not Admin Income)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallMetricTile("Escrow Volume", WalletReportExporter.formatInr(summary.escrowVolumeInr), Modifier.weight(1f))
                SmallMetricTile("Held in Escrow", WalletReportExporter.formatInr(summary.escrowHeldInr), Modifier.weight(1f))
                SmallMetricTile("Net GST Tax", WalletReportExporter.formatInr(summary.netGstLiabilityInr), Modifier.weight(1f))
            }
            Text(
                text = "Client retainer funds & 18% GST are strictly pass-through trust/tax liabilities and are excluded from Admin Platform Fee Income. Escrow fee is ₹0 (BCI Rule 36).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminMonthlyPlCard(summary: AdminIncomeSummary) {
    val semantic = MaterialTheme.appColors
    PremiumSurfaceCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Monthly P&L Snapshot", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (summary.monthlyBuckets.isEmpty()) {
                Text("No monthly records in this date range yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                summary.monthlyBuckets.take(6).forEachIndexed { idx, m ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.monthLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "In: ${WalletReportExporter.formatInr(m.depositsInr)} • Out: ${WalletReportExporter.formatInr(m.withdrawalsInr)} • Escrow: ${WalletReportExporter.formatInr(m.escrowVolumeInr)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(WalletReportExporter.formatInr(m.totalIncomeInr), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold, color = semantic.escrow)
                            Text("Fee Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AdminWalletEntryCard(
    entry: AdminWalletEntry,
    onUpdatePending: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val isCredit = entry.resolvedDirection == AdminWalletDirection.CREDIT
    val sealOk = remember(entry) { entry.verifyIntegrity() }
    val statusColor = when (entry.resolvedStatus) {
        AdminWalletStatus.COMPLETED -> semantic.escrow
        AdminWalletStatus.PENDING -> semantic.warning
        AdminWalletStatus.CANCELLED -> semantic.error
    }

    PremiumSurfaceCard(
        accentBorder = if (!sealOk) semantic.error else null,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background((if (isCredit) semantic.escrow else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCredit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                            contentDescription = null,
                            tint = if (isCredit) semantic.escrow else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(entry.resolvedType.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(WalletReportExporter.formatDate(entry.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${if (isCredit) "+" else "−"}${WalletReportExporter.formatInr(entry.amountInr)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isCredit) semantic.escrow else MaterialTheme.colorScheme.onSurface
                    )
                    PremiumStatusPill(
                        label = entry.resolvedStatus.label.uppercase(),
                        foreground = statusColor,
                        background = statusColor.copy(alpha = 0.15f)
                    )
                }
            }
            entry.bankAccountLabel?.let {
                Text("Account: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            entry.referenceUtr?.let {
                Text("UTR / Ref: $it", style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily)
            }
            entry.note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (sealOk) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (sealOk) semantic.escrow else semantic.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (sealOk) "SHA-256 ${SecurityEngine.shortHash(entry.ledgerHash)}" else "HASH MISMATCH",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = if (sealOk) semantic.escrow else semantic.error
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.resolvedStatus == AdminWalletStatus.PENDING) {
                        TextButton(onClick = onUpdatePending) { Text("Update / UTR", fontWeight = FontWeight.SemiBold) }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete wallet entry", tint = semantic.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun WalletReportExportCard(
    title: String,
    subtitle: String,
    rowCountLabel: String,
    testTagPrefix: String,
    onPdf: () -> Unit,
    onExcel: () -> Unit,
    onCsv: () -> Unit,
    onShare: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PremiumStatusPill(
                    label = rowCountLabel,
                    foreground = MaterialTheme.colorScheme.onSurfaceVariant,
                    background = MaterialTheme.colorScheme.surfaceVariant
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onPdf,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("${testTagPrefix}_pdf")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = semantic.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onExcel,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("${testTagPrefix}_excel")
                ) {
                    Icon(Icons.Filled.TableChart, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onCsv,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("${testTagPrefix}_csv")
                ) {
                    Icon(Icons.Filled.Description, contentDescription = null, tint = semantic.info, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CSV", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("${testTagPrefix}_share")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = "Share summary", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
